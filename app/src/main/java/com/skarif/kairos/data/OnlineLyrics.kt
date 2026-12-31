package com.skarif.kairos.data

import android.content.Context
import android.util.Log
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.lyrics.LyricsFound
import com.skarif.kairos.lyrics.LyricsPick
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Lyrics from online services, asked only when the user turned on "Fetch lyrics online" (or pressed
 * download on the lyrics page). The services are tried in the order the user set in
 * Settings > Lyrics, until one has what is wanted; each sees only the song's title, artist, album
 * and length. Services that time lyrics word by word (NetEase, Kugou) are preferred when
 * word-by-word lyrics are on.
 *
 * Each answer is saved in the app's private storage, so a song is looked up once and its lyrics
 * then work offline. A miss is remembered for a while (a setting) so a song with no lyrics isn't
 * asked about every time it plays. An answer made with a different set of services is asked again.
 *
 * Blocking calls: run on Dispatchers.IO.
 */
class OnlineLyrics(context: Context, userAgent: String) {
    /** How to look: which services in which order, what is wanted, and how long a miss is remembered. */
    data class Options(
        val providers: List<LyricsProviderId>,
        val wantSynced: Boolean,
        val wantWords: Boolean,
        val missTtlMs: Long,
    ) {
        /** What the saved answers were made with; a saved answer made with another one is asked again. */
        val sig: String = providers.joinToString("+") { it.name } + "|" + (if (wantSynced) "S" else "P") + (if (wantWords) "W" else "")
    }

    /** How a fresh lookup asked for from the lyrics page went. */
    sealed interface Fetch {
        data class Got(val found: LyricsFound) : Fetch
        data object NotFound : Fetch
        data object Failed : Fetch
    }

    private val dir = File(context.filesDir, "lyrics_online").apply { mkdirs() }
    private val sources = lyricsSources(userAgent)

    /**
     * A saved answer: lyrics, or a remembered miss. [sig] is empty for answers saved before services were a
     * choice (LRCLIB only), and [REMOVED] when you removed the lyrics. [partial]: a service that might have had
     * better ones couldn't be reached, so it is asked again after a while, like a miss.
     */
    internal class Entry(val found: LyricsFound?, val at: Long, val sig: String, val partial: Boolean = false) {
        fun sameSources(o: Options) = sig == o.sig || sig == REMOVED || (sig.isEmpty() && o.providers == listOf(LyricsProviderId.LRCLIB))
        fun fresh(o: Options, now: Long): Boolean = when {
            found == null || partial -> sameSources(o) && (o.missTtlMs == Long.MAX_VALUE || now - at <= o.missTtlMs)
            else -> sameSources(o) || (found.words && o.wantSynced) // word-timed is the best there is
        }
    }

    /**
     * What is saved for the song if it is still good for these [o], else a fresh look (when
     * [allowNetwork]). Offline or failing, what was saved before is used rather than nothing.
     */
    fun lookup(song: SongEntity, o: Options, allowNetwork: Boolean = true): LyricsFound? {
        if (song.title.isBlank()) return null
        val file = File(dir, "${song.id}.json")
        val saved = readEntry(file)
        if (saved != null && saved.fresh(o, System.currentTimeMillis())) return saved.found
        if (!allowNetwork) return saved?.found
        val (found, partial) = try {
            ask(song, o)
        } catch (e: Exception) {
            // Offline, timeout, server trouble: say nothing and don't save, so it's tried again later.
            Log.w(TAG, "Lookup failed for ${song.id}", e)
            return saved?.found
        }
        writeEntry(file, found, o.sig, partial)
        return found
    }

    /** Asks the services again, ignoring anything saved (the lyrics page's download button). */
    fun fetchFresh(song: SongEntity, o: Options): Fetch {
        if (song.title.isBlank()) return Fetch.NotFound
        val (found, partial) = try {
            ask(song, o)
        } catch (e: Exception) {
            Log.w(TAG, "Fetch failed for ${song.id}", e)
            return Fetch.Failed
        }
        writeEntry(File(dir, "${song.id}.json"), found, o.sig, partial)
        return if (found == null) Fetch.NotFound else Fetch.Got(found)
    }

    /** One service asked directly with your own search words (the lyrics page's search). Throws when it can't be reached. */
    fun searchOne(id: LyricsProviderId, q: LyricsQuery): LyricsFound? = sources[id]?.find(q)

    /** Keeps a result picked on the lyrics page as this song's lyrics, pinned like a download. */
    fun keep(songId: Long, found: LyricsFound, sig: String) {
        writeEntry(File(dir, "$songId.json"), found, sig)
        pin(songId, if (found.synced != null) OnlineLyricsType.SYNCED else OnlineLyricsType.PLAIN)
    }

    /** What is saved for a song, without asking the network. */
    fun saved(songId: Long): LyricsFound? = readEntry(File(dir, "$songId.json"))?.found

    /**
     * Lyrics downloaded from the lyrics page are pinned: they're shown in the chosen form even
     * over the song's own lyrics and with "Fetch lyrics online" off, until removed.
     */
    fun pinned(songId: Long): OnlineLyricsType? =
        runCatching { OnlineLyricsType.valueOf(File(dir, "$songId.pin").readText().trim()) }.getOrNull()

    fun pin(songId: Long, type: OnlineLyricsType) {
        runCatching { File(dir, "$songId.pin").writeText(type.name) }
    }

    /** Drops a song's downloaded lyrics and remembers it as a miss, so auto-fetch leaves it alone for a while. */
    fun remove(songId: Long) {
        File(dir, "$songId.pin").delete()
        writeEntry(File(dir, "$songId.json"), null, REMOVED)
    }

    /** Forgets every saved answer (Settings > Lyrics > Clear). */
    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    /** The services in order until one has the best there is; the best answer so far if none does, and whether a service that could not be asked might have had better. Throws if nothing was found and a service could not be asked. */
    private fun ask(song: SongEntity, o: Options): Pair<LyricsFound?, Boolean> {
        val q = LyricsQuery.of(song)
        var best: LyricsFound? = null
        var failed = 0
        for (id in o.providers) {
            val source = sources[id] ?: continue
            // YouTube has only plain words and refuses who asks a lot: not worth it when there are some already.
            if (id == LyricsProviderId.YOUTUBE_MUSIC && LyricsPick.score(best, o.wantSynced, o.wantWords) >= LyricsPick.score(PLAIN, o.wantSynced, o.wantWords)) continue
            val f = try {
                source.find(q)
            } catch (e: Exception) {
                Log.w(TAG, "${id.name} failed for ${song.id}", e)
                failed++
                null
            }
            best = LyricsPick.better(best, f, o.wantSynced, o.wantWords)
            if (LyricsPick.score(best, o.wantSynced, o.wantWords) >= LyricsPick.top(o.wantSynced, o.wantWords)) break
        }
        if (best == null && failed > 0) throw IOException("$failed lyrics service(s) could not be reached")
        return best to (failed > 0 && LyricsPick.score(best, o.wantSynced, o.wantWords) < LyricsPick.top(o.wantSynced, o.wantWords))
    }

    private fun readEntry(file: File): Entry? {
        if (!file.exists()) return null
        return runCatching {
            val o = JSONObject(file.readText())
            val sig = o.optString("sig")
            if (o.optBoolean("miss")) Entry(null, o.optLong("at"), sig)
            else {
                val synced = o.optString("synced").ifEmpty { null }
                val plain = o.optString("plain").ifEmpty { null }
                if (synced == null && plain == null) null
                else Entry(LyricsFound(synced, plain, o.optString("source").ifEmpty { LyricsProviderId.LRCLIB.name }, o.optBoolean("words")), o.optLong("at"), sig, o.optBoolean("partial"))
            }
        }.getOrNull()
    }

    private fun writeEntry(file: File, found: LyricsFound?, sig: String, partial: Boolean = false) {
        runCatching {
            val o = JSONObject().put("at", System.currentTimeMillis()).put("sig", sig).put("partial", partial)
            if (found == null) o.put("miss", true)
            else o.put("synced", found.synced ?: "").put("plain", found.plain ?: "").put("source", found.source).put("words", found.words)
            file.writeText(o.toString())
        }
    }

    internal companion object {
        private const val TAG = "OnlineLyrics"
        private val PLAIN = LyricsFound(null, "", "")
        const val REMOVED = "removed"
    }
}

/** How to look for lyrics under these settings. */
fun Settings.lyricsOptions(): OnlineLyrics.Options = OnlineLyrics.Options(
    providers = lyricsProviders.ifEmpty { listOf(LyricsProviderId.LRCLIB) },
    wantSynced = onlineLyricsType == OnlineLyricsType.SYNCED,
    wantWords = wordLyrics,
    missTtlMs = lyricsMissRetry.ms,
)
