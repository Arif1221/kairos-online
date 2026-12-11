package com.skarif.kairos.data

import android.content.Context
import com.skarif.kairos.online.isStream
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import android.util.LruCache
import com.skarif.kairos.data.db.EditedLyricsDao
import com.skarif.kairos.data.db.EditedLyricsEntity
import com.skarif.kairos.data.db.LyricsOffsetDao
import com.skarif.kairos.data.db.LyricsOffsetEntity
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.data.db.contentUri
import com.skarif.kairos.lyrics.ByteSource
import com.skarif.kairos.lyrics.EnhancedLrc
import com.skarif.kairos.lyrics.LrcParser
import com.skarif.kairos.lyrics.LyricsFound
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.lyrics.TagReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import android.net.ConnectivityManager

/**
 * Finds lyrics for a song: embedded in the file's tags, and/or a .lrc file next to it, and, only
 * if the user turned it on, from the online services they chose ([OnlineLyrics]).
 *
 * Why .lrc needs folder access: on Android 13+, READ_MEDIA_AUDIO only covers audio files, so a
 * plain .lrc file is invisible. The user grants the folder once through the system picker
 * (Settings > Lyrics), and we read the .lrc through that grant.
 */
class LyricsRepository(
    private val context: Context,
    private val offsets: LyricsOffsetDao,
    private val online: OnlineLyrics,
    private val edited: EditedLyricsDao,
) {
    private val cache = LruCache<String, LyricsResult>(30)

    data class LyricsResult(val lyrics: Lyrics?)

    suspend fun load(song: SongEntity, s: Settings): Lyrics? = withContext(Dispatchers.IO) {
        val key = "${song.id}|${s.offlineMode}|${s.readEmbeddedLyrics}|${s.readLrcFiles}|${s.lyricsPreference}|${s.lrcFolderUris.hashCode()}|${s.fetchLyricsOnline}|${s.onlineLyricsType}|${s.lyricsProviders}|${s.wordLyrics}|${s.upgradeToWordLyrics}"
        cache.get(key)?.let { return@withContext it.lyrics }
        if (song.isStream) return@withContext null // stations and podcast episodes have no lyrics
        val network = networkAllowed(s)

        // Your own edit wins over everything: it is the version you fixed by hand.
        readEdited(song)?.let { e ->
            cache.put(key, LyricsResult(e))
            return@withContext e
        }

        // Online songs have no file to read tags or a .lrc from: always ask the online services (that's
        // the point of the online build), synced if they have them, unless fetching is off.
        if (song.isOnline) {
            val pinnedType = online.pinned(song.id)
            val l = (pinnedType?.let { t -> online.saved(song.id)?.let { fromFound(it, t, s.wordLyrics) } })
                ?: withOnline(song, null, s, network)
            if (network) cache.put(key, LyricsResult(l))
            return@withContext l
        }

        // Downloaded on purpose from the lyrics page: that choice wins.
        online.pinned(song.id)?.let { type ->
            online.saved(song.id)?.let { fromFound(it, type, s.wordLyrics) }?.let { pinned ->
                cache.put(key, LyricsResult(pinned))
                return@withContext pinned
            }
        }

        val embedded = if (s.readEmbeddedLyrics) readEmbedded(song) else null
        val lrc = if (s.readLrcFiles) readLrcFile(song, s.lrcFolderUris) else null
        val pick = when {
            embedded == null || embedded.isEmpty -> lrc
            lrc == null || lrc.isEmpty -> embedded
            s.lyricsPreference == LyricsPreference.EMBEDDED -> embedded
            else -> lrc
        }?.takeUnless { it.isEmpty }
        val result = if (s.fetchLyricsOnline && !s.offlineMode) withOnline(song, pick, s, network) else pick
        // Not remembered while the network was off limits (Wi-Fi only on mobile data): the next load may ask.
        if (network || !s.fetchLyricsOnline) cache.put(key, LyricsResult(result))
        result
    }

    /** False in Offline mode, with fetching off, or on a metered network when only Wi-Fi is allowed. Saved answers are used either way. */
    private fun networkAllowed(s: Settings): Boolean {
        if (s.offlineMode || !s.fetchLyricsOnline) return false
        if (!s.fetchLyricsWifiOnly) return true
        return runCatching {
            context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered != true
        }.getOrDefault(true)
    }

    /**
     * Your own lyrics come first. The online services are asked only when the song has none, or
     * (when synced is wanted) when it only has plain text: then synced lyrics replace it. With
     * "replace with word-by-word" on, line-synced lyrics from your files are replaced too, but only
     * by lyrics that really are timed word by word.
     */
    private fun withOnline(song: SongEntity, local: Lyrics?, s: Settings, allowNetwork: Boolean): Lyrics? {
        val wantSynced = s.onlineLyricsType == OnlineLyricsType.SYNCED
        val localHasWords = local?.lines?.any { it.hasWords() } == true
        val upgradeWords = wantSynced && s.wordLyrics && s.upgradeToWordLyrics && local != null && local.synced && !localHasWords
        if (local != null && (local.synced || !wantSynced) && !upgradeWords) return local
        val found = online.lookup(song, s.lyricsOptions(), allowNetwork) ?: return local
        if (upgradeWords) {
            return if (found.words) fromFound(found, OnlineLyricsType.SYNCED, true)?.takeIf { it.synced } ?: local else local
        }
        val syncedText = found.synced?.let { if (s.wordLyrics) it else EnhancedLrc.stripWords(it) }
        val fetched = when {
            wantSynced && syncedText != null -> parse(syncedText, found)
            local != null -> return local // plain from the file beats plain from the internet
            found.plain != null -> parse(found.plain, found)
            // Plain only, but a service has just synced: show its words without the timing.
            syncedText != null -> unsynced(parse(syncedText, found), found)
            else -> null
        }
        return fetched?.takeUnless { it.isEmpty } ?: local
    }

    private fun parse(text: String, found: LyricsFound): Lyrics {
        val l = LrcParser.parse(text, Lyrics.SOURCE_ONLINE)
        return Lyrics(l.synced, l.lines, l.source, providerLabel(found))
    }

    private fun unsynced(l: Lyrics, found: LyricsFound): Lyrics =
        Lyrics(false, l.lines.map { LyricLine(-1, it.text) }, Lyrics.SOURCE_ONLINE, providerLabel(found))

    private fun providerLabel(f: LyricsFound): String =
        LyricsProviderId.entries.firstOrNull { it.name == f.source }?.label ?: f.source

    /** Synced or plain lyrics from an online answer, falling back to the other form if that's all there is. */
    private fun fromFound(found: LyricsFound, type: OnlineLyricsType, words: Boolean): Lyrics? {
        val syncedText = found.synced?.let { if (words) it else EnhancedLrc.stripWords(it) }
        val synced = syncedText?.let { parse(it, found) }?.takeUnless { it.isEmpty }
        val plain = found.plain?.let { parse(it, found) }?.takeUnless { it.isEmpty }
            ?: synced?.let { unsynced(it, found) }
        return if (type == OnlineLyricsType.SYNCED) synced ?: plain else plain
    }

    /** Result of [download], for the message the lyrics page shows. */
    enum class Download { WORDS, SYNCED, PLAIN, ONLY_PLAIN, NOT_FOUND, FAILED }

    /** What [download] did, and which service the lyrics came from (null when nothing was found). */
    data class Downloaded(val result: Download, val from: String? = null)

    /** Fetches this song's lyrics now in the chosen form from the chosen services, and pins them. */
    suspend fun download(song: SongEntity, type: OnlineLyricsType, s: Settings): Downloaded = withContext(Dispatchers.IO) {
        val options = s.lyricsOptions().copy(wantSynced = type == OnlineLyricsType.SYNCED)
        when (val r = online.fetchFresh(song, options)) {
            OnlineLyrics.Fetch.Failed -> Downloaded(Download.FAILED)
            OnlineLyrics.Fetch.NotFound -> Downloaded(Download.NOT_FOUND)
            is OnlineLyrics.Fetch.Got -> {
                val l = fromFound(r.found, type, s.wordLyrics) ?: return@withContext Downloaded(Download.NOT_FOUND)
                online.pin(song.id, type)
                cache.evictAll()
                val kind = when {
                    l.synced && l.lines.any { it.hasWords() } -> Download.WORDS
                    l.synced -> Download.SYNCED
                    type == OnlineLyricsType.SYNCED -> Download.ONLY_PLAIN
                    else -> Download.PLAIN
                }
                Downloaded(kind, providerLabel(r.found))
            }
        }
    }

    /** One service asked with the words you typed. Throws when it can't be reached. */
    suspend fun search(id: LyricsProviderId, q: LyricsQuery): LyricsFound? = withContext(Dispatchers.IO) { online.searchOne(id, q) }

    /** Uses a search result you picked as this song's lyrics. */
    suspend fun use(song: SongEntity, found: LyricsFound, s: Settings) = withContext(Dispatchers.IO) {
        online.keep(song.id, found, s.lyricsOptions().sig)
        cache.evictAll()
    }

    enum class SaveLrc { SAVED, NEED_FOLDER, NOTHING }

    /**
     * Writes the downloaded lyrics as "<song name>.lrc" next to the song, through a folder the user
     * allowed with write access (the only place Android lets an app write beside your music).
     * Overwrites an existing .lrc rather than making "name (1).lrc".
     */
    suspend fun saveLrc(song: SongEntity): SaveLrc = withContext(Dispatchers.IO) {
        val found = online.saved(song.id) ?: return@withContext SaveLrc.NOTHING
        val text = found.synced ?: found.plain ?: return@withContext SaveLrc.NOTHING
        val base = song.fileName.substringBeforeLast('.')
        val volume = if (song.volume == "external_primary" || song.volume == "external") "primary" else song.volume.uppercase()
        val dirId = "$volume:${song.folder}".trimEnd('/')
        val fileId = "$volume:${song.folder}$base.lrc"
        val resolver = context.contentResolver
        val trees = resolver.persistedUriPermissions.filter { it.isWritePermission }.map { it.uri }
        for (tree in trees) {
            val treeId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: continue
            if (!dirId.startsWith(treeId)) continue
            val ok = runCatching {
                val existing = DocumentsContract.buildDocumentUriUsingTree(tree, fileId)
                val overwrote = runCatching { resolver.openOutputStream(existing, "wt")?.use { it.write(text.toByteArray()) } != null }.getOrDefault(false)
                if (!overwrote) {
                    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, dirId)
                    // octet-stream so the provider keeps the ".lrc" name as given.
                    val created = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", "$base.lrc") ?: error("not created")
                    resolver.openOutputStream(created, "wt")!!.use { it.write(text.toByteArray()) }
                }
            }.isSuccess
            if (ok) { cache.evictAll(); return@withContext SaveLrc.SAVED }
        }
        SaveLrc.NEED_FOLDER
    }

    /**
     * The song's lyrics as LRC text, for a download or a saved file: your edit, else what the online
     * services have (looked up now and kept, so a downloaded song shows its lyrics offline).
     */
    suspend fun textFor(song: SongEntity, s: Settings): String? = withContext(Dispatchers.IO) {
        edited.get(song.id)?.lrcText?.takeIf { it.isNotBlank() }
            ?: online.lookup(song, s.lyricsOptions(), networkAllowed(s))?.let { f -> f.synced?.let(EnhancedLrc::stripWords) ?: f.plain }
    }

    /** Back to the song's own lyrics (or none). */
    suspend fun removeDownloaded(song: SongEntity) = withContext(Dispatchers.IO) {
        online.remove(song.id)
        cache.evictAll()
    }

    /** Forgets downloaded lyrics; the next play asks the online services again. */
    fun clearOnline() {
        online.clear()
        cache.evictAll()
    }

    fun observeOffset(songId: Long): Flow<Long> = offsets.observe(songId).map { it ?: 0L }

    suspend fun setOffset(songId: Long, offsetMs: Long) = offsets.upsert(LyricsOffsetEntity(songId, offsetMs))

    /** The user's edited lyrics for a song, if any. */
    suspend fun readEdited(song: SongEntity): Lyrics? {
        val text = edited.get(song.id)?.lrcText ?: return null
        return LrcParser.parse(text, Lyrics.SOURCE_EDITED).takeUnless { it.isEmpty }
    }

    /** Keeps the editor's LRC text as this song's lyrics. */
    suspend fun saveEdited(song: SongEntity, lrcText: String) {
        edited.upsert(EditedLyricsEntity(song.id, lrcText, System.currentTimeMillis()))
        cache.evictAll()
    }

    /** Drops the edit because other lyrics were picked; returns its text so that can be undone. */
    suspend fun takeEdited(song: SongEntity): String? = edited.get(song.id)?.lrcText?.also { clearEdited(song) }

    /** Drops the edit; the song goes back to its own lyrics (or none). */
    suspend fun clearEdited(song: SongEntity) {
        edited.delete(song.id)
        cache.evictAll()
    }

    /** Reads tags once; also used for ReplayGain by the playback service. */
    fun readTags(song: SongEntity): TagReader.Result? = if (song.isOnline) null else readTags(context, song.contentUri())

    private fun readEmbedded(song: SongEntity): Lyrics? {
        val r = readTags(song) ?: return null
        return when {
            r.syncedLines.isNotEmpty() -> LrcParser.fromTimed(r.syncedLines, Lyrics.SOURCE_EMBEDDED)
            r.lyricsText != null -> LrcParser.parse(r.lyricsText, Lyrics.SOURCE_EMBEDDED)
            else -> null
        }
    }

    private fun readLrcFile(song: SongEntity, trees: Set<String>): Lyrics? {
        if (trees.isEmpty()) return null
        val base = song.fileName.substringBeforeLast('.')
        // Documents provider ids: "primary:Music/Album/song.lrc" or "1A2B-3C4D:Music/...".
        val volume = if (song.volume == "external_primary" || song.volume == "external") "primary" else song.volume.uppercase()
        val docId = "$volume:${song.folder}$base.lrc"
        for (t in trees) {
            val tree = Uri.parse(t)
            val treeId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: continue
            if (!docId.startsWith(treeId)) continue
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull() ?: continue
            return LrcParser.parse(text, Lyrics.SOURCE_LRC_FILE)
        }
        return null
    }

    companion object {
        fun readTags(context: Context, uri: Uri): TagReader.Result? = try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).channel.use { ch -> TagReader.read(ByteSource.OfChannel(ch)) }
            }
        } catch (e: Exception) {
            Log.w("Lyrics", "Could not read tags of $uri", e)
            null
        }
    }
}
