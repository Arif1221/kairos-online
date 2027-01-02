package com.skarif.kairos.data

import com.skarif.kairos.data.db.EditedLyricsEntity
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.LyricsOffsetEntity
import com.skarif.kairos.data.db.PlayEventEntity
import com.skarif.kairos.data.db.PlayerDatabase
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.online.onlineSong
import org.json.JSONArray
import org.json.JSONObject
import android.util.Base64
import com.skarif.kairos.playback.SongFade
import com.skarif.kairos.playback.SongTone
import com.skarif.kairos.playback.decodeAir
import com.skarif.kairos.playback.encodeAir
import com.skarif.kairos.playback.decodeMix
import com.skarif.kairos.playback.encodeMix
import com.skarif.kairos.playback.isZenMood
import androidx.room.withTransaction
import java.io.File

/**
 * Backup and restore of everything you made in Kairos: favourites, liked artists and albums, playlists (with custom
 * order), listening history, lyrics timing fixes, hidden/snoozed songs and your settings.
 *
 * Songs are stored by path, title, artist and length, never by Android's id, which changes on
 * a new phone or after reinstalling. On restore each one is looked up with [SongMatcher].
 * Online songs are stored with their YouTube id, album and cover, because a new phone or a fresh
 * install has no row for them: restore recreates the row, so their favourites, playlists and history
 * come back too. Restoring merges: nothing you already have is deleted, and restoring twice adds
 * nothing twice.
 */
class Backup(private val db: PlayerDatabase, private val settings: SettingsStore) {

    companion object {
        /** 2: playlists carry their custom cover. Version 1 files restore as before. */
        const val VERSION = 2
        const val MISSING_SAMPLE = 20
        /** Files the settings point at, which would be missing on another phone: the background picture, the font and the GIFs. Only these names are ever written back. */
        val OWN_FILES = listOf(BACKGROUND_IMAGE_FILE, CUSTOM_FONT_FILE, "own_app.gif", "own_lyrics.gif", "own_zen.gif")
        /** All of them together. shortcut: the backup is one text held in memory, so big GIFs stay out; a zip when that isn't enough. */
        const val MOST_OWN_BYTES = 12L * 1024 * 1024

        /** The person's own files in [dir] that go along, and the ones too big to. */
        fun ownFiles(dir: File): Pair<List<File>, List<File>> {
            var room = MOST_OWN_BYTES
            return OWN_FILES.map { File(dir, it) }.filter { it.isFile }.partition { f -> (f.length() <= room).also { if (it) room -= f.length() } }
        }
    }

    data class Result(
        val favourites: Int, val playlists: Int, val plays: Int, val missingSongs: Int,
        /** Playlist covers brought back, and playlists that were already here (not added twice). */
        val covers: Int = 0, val skippedPlaylists: Int = 0,
        /** Playlists of the same name that were here already and got the songs they were missing. */
        val mergedPlaylists: Int = 0,
        /** "Title · Artist" of up to [MISSING_SAMPLE] songs that aren't on this phone, to say which. */
        val missingSample: List<String> = emptyList(),
        val settingsRestored: Boolean = false,
        /** Songs that were downloaded on the phone the backup is from: the files aren't in it, but they can be fetched again. */
        val downloads: List<SongEntity> = emptyList(),
        /** The ones among [downloads] that had their music video too. */
        val downloadsWithVideo: Set<Long> = emptySet(),
    )

    /** Things kept outside the database that go along. */
    class Extras(
        /** Downloaded song ids, and whether the music video was saved with it. */
        val downloads: Map<Long, Boolean> = emptyMap(),
        /** Podcast places, bookmarks and finished episodes (see PodcastProgress.toJson). */
        val podcasts: JSONObject? = null,
        /** Playlist id -> the link it was imported from. */
        val importedFrom: Map<Long, String> = emptyMap(),
        /** See [ownFiles]. */
        val files: List<File> = emptyList(),
        /** "Not for me": song id and artist (see Picks.no). */
        val notForMe: List<Pair<Long, String>> = emptyList(),
    )

    /**
     * Which parts of a backup to bring back. [library]: favourites, playlists, lyrics fixes, hidden
     * and snoozed songs. [history]: plays (Stats, mixes). [settings]: every preference.
     */
    data class Parts(val library: Boolean = true, val history: Boolean = true, val settings: Boolean = true) {
        val any: Boolean get() = library || history || settings
    }

    /** What a backup file holds, read without changing anything: shown before the person confirms a restore. */
    data class Preview(
        val createdAt: Long, val appVersion: String, val songs: Int, val favourites: Int, val playlists: Int, val plays: Int, val covers: Int,
        val hasSettings: Boolean = true, val editedLyrics: Int = 0, val downloads: Int = 0, val files: Int = 0,
    )

    /** Checks that [json] is a Kairos backup this version can read and counts what is in it. Throws with a plain message if not. */
    fun preview(json: String): Preview {
        val root = try { JSONObject(json) } catch (e: Exception) { throw IllegalArgumentException("Not a Kairos backup") }
        require(root.optString("app") == "Kairos") { "Not a Kairos backup" }
        require(root.optInt("version", 1) <= VERSION) { "This backup was made by a newer Kairos. Update the app first" }
        val lists = root.optJSONArray("playlists")
        val covers = (0 until (lists?.length() ?: 0)).count { lists!!.getJSONObject(it).optString("cover").isNotEmpty() }
        return Preview(
            root.optLong("createdAt"), root.optString("appVersion"), root.optJSONArray("songs")?.length() ?: 0,
            root.optJSONArray("favourites")?.length() ?: 0, lists?.length() ?: 0, root.optJSONArray("plays")?.length() ?: 0, covers,
            hasSettings = root.optJSONObject("settings") != null, editedLyrics = root.optJSONArray("editedLyrics")?.length() ?: 0,
            downloads = root.optJSONArray("downloads")?.length() ?: 0, files = root.optJSONObject("files")?.length() ?: 0,
        )
    }

    /** [covers]: playlist id -> its custom cover image, saved inside the backup so they come back too. */
    suspend fun export(songs: List<SongEntity>, covers: Map<Long, File> = emptyMap(), appVersion: String = "", likes: JSONObject? = null, extras: Extras = Extras()): String {
        val s = settings.load()
        val byId = songs.associateBy { it.id }
        // Each song once; everything else points at its index.
        val index = LinkedHashMap<Long, Int>()
        val songArr = JSONArray()
        fun ref(id: Long): Int? {
            index[id]?.let { return it }
            val s = byId[id] ?: return null
            val entry = JSONArray().put(s.folder + s.fileName).put(s.title).put(s.artist).put(s.durationMs)
            // Online songs: the path is the YouTube id; keep what's needed to rebuild the row on another phone.
            if (s.isOnline) entry.put(ONLINE_VOLUME).put(s.album).put(s.artUrl ?: "")
            songArr.put(entry)
            index[id] = songArr.length() - 1
            return index[id]
        }
        val favs = JSONArray().apply { db.favorites().all().forEach { f -> ref(f.songId)?.let { put(JSONArray().put(it).put(f.addedAt)) } } }
        val items = db.playlists().allItems().groupBy { it.playlistId }
        val lists = JSONArray().apply {
            db.playlists().allLists().forEach { p ->
                val o = JSONObject().put("name", p.name).put("createdAt", p.createdAt)
                    .put("songs", JSONArray().apply { items[p.id].orEmpty().sortedBy { it.position }.forEach { i -> ref(i.songId)?.let { put(it) } } })
                if (p.id.toString() in s.pinnedPlaylists) o.put("pinned", true)
                extras.importedFrom[p.id]?.let { o.put("importedFrom", it) }
                covers[p.id]?.let { f ->
                    runCatching { Base64.encodeToString(f.readBytes(), Base64.NO_WRAP) }.getOrNull()?.let { o.put("cover", it) }
                }
                put(o)
            }
        }
        val plays = JSONArray().apply {
            db.playEvents().all().forEach { e -> ref(e.songId)?.let { put(JSONArray().put(it).put(e.startedAt).put(e.listenedMs).put(e.completed)) } }
        }
        val offsets = JSONArray().apply { db.lyricsOffsets().all().forEach { o -> ref(o.songId)?.let { put(JSONArray().put(it).put(o.offsetMs)) } } }
        val editedLyrics = JSONArray().apply { db.editedLyrics().all().forEach { e -> ref(e.songId)?.let { put(JSONArray().put(it).put(e.lrcText).put(e.updatedAt)) } } }
        fun refs(ids: Set<String>) = JSONArray().apply { ids.mapNotNull { it.toLongOrNull() }.forEach { id -> ref(id)?.let { put(it) } } }
        val snoozed = JSONArray().apply {
            s.snoozedSongs.forEach { e -> val (id, until) = e.split(':').let { it[0] to it.getOrNull(1) }; id.toLongOrNull()?.let(::ref)?.let { put(JSONArray().put(it).put(until)) } }
        }
        val downloads = JSONArray().apply { extras.downloads.forEach { (id, video) -> ref(id)?.let { put(JSONArray().put(it).put(video)) } } }
        val prefs = JSONObject()
            .put("offlineMode", s.offlineMode).put("theme", s.themeMode.name).put("colorFromArt", s.colorFromArt).put("fixedColor", s.fixedColor)
            .put("blur", s.blurBackground).put("pureBlack", s.pureBlack).put("autoplay", s.autoplay).put("smartShuffle", s.smartShuffle)
            .put("replayGain", s.replayGain.name).put("songSort", s.songSort.name).put("sortDescending", s.sortDescending)
            .put("eqEnabled", s.eqEnabled).put("eqGains", JSONArray(s.eqGains.map { it.toDouble() })).put("bassBoost", s.bassBoost)
            .put("virtualizer", s.virtualizer).put("reverb", s.reverb).put("eqPreamp", s.eqPreamp.toDouble()).put("eqPresets", eqPresetsToJson(s.eqPresets))
            .put("eqBass", s.eqBass.toDouble()).put("eqTreble", s.eqTreble.toDouble()).put("reverbAmount", s.reverbAmount)
            .put("loudness", s.loudness).put("crossfeed", s.crossfeed).put("stereoWidth", s.stereoWidth).put("balance", s.balance)
            .put("songTone", s.songTone.name).put("moodMix", encodeMix(s.moodMix))
            .put("moodBlend", s.moodBlend).put("moodFeel", s.moodFeel).put("moodOwn", encodeAir(s.moodOwn))
            .put("zenMood", s.zenMood).put("zenMix", encodeMix(s.zenMix)).put("zenVolume", s.zenVolume.toDouble())
            .put("eqPerOutput", s.eqPerOutput).put("eqOutput", s.eqOutput).put("eqByOutput", encodeEqByOutput(s.eqByOutput)).put("resumeQueue", s.resumeQueue).put("keepScreenOn", s.keepScreenOn.name)
            .put("ignoreArticles", s.ignoreArticles).put("playlistsOrder", s.playlistsOrder.name)
            .put("minSongSeconds", s.minSongSeconds)
            .put("readEmbeddedLyrics", s.readEmbeddedLyrics).put("readLrcFiles", s.readLrcFiles)
            .put("lyricsPreference", s.lyricsPreference.name)
            .put("fetchLyricsOnline", s.fetchLyricsOnline).put("onlineLyricsType", s.onlineLyricsType.name)
            .put("lyricsProviders", LyricsProviderId.encode(s.lyricsProviders)).put("wordLyrics", s.wordLyrics)
            .put("upgradeToWordLyrics", s.upgradeToWordLyrics).put("fetchLyricsWifiOnly", s.fetchLyricsWifiOnly)
            .put("lyricsMissRetry", s.lyricsMissRetry.name)
            .put("translateLyrics", s.translateLyrics).put("translateTo", s.translateTo)
            .put("showRomanization", s.showRomanization).put("romanizationAsMain", s.romanizationAsMain)
            .put("outputMode", s.outputMode.name)
            .put("streamQuality", s.streamQuality.name).put("autoStreamQuality", s.autoStreamQuality).put("downloadQuality", s.downloadQuality.name).put("downloadVideoQuality", s.downloadVideoQuality.name).put("dataSaverOnMobile", s.dataSaverOnMobile)
            .put("downloadMode", s.downloadMode.name).put("rememberDownloadChoice", s.rememberDownloadChoice).put("downloadWifiOnly", s.downloadWifiOnly)
            .put("streamCacheMb", s.streamCacheMb)
            .put("skipSilence", s.skipSilence).put("softVocals", s.softVocals).put("evenLoudness", s.evenLoudness).put("songFadeSeconds", s.songFadeSeconds)
            .put("pauseOnMute", s.pauseOnMute).put("resumeOnReconnect", s.resumeOnReconnect)
            .put("glow", s.backgroundGlow.toDouble()).put("videoQuality", s.videoQuality.name)
            .put("videoSubtitles", s.videoSubtitles).put("videoAutoHide", s.videoAutoHide).put("miniLyrics", s.miniLyrics)
            .put("searchVideosFirst", s.searchVideosFirst)
            .put("hideExplicit", s.hideExplicit).put("hideVideoSongs", s.hideVideoSongs).put("hideNonMusical", s.hideNonMusical)
            .put("contentCountry", ContentCountries.normalise(s.contentCountry))
            .put("hiddenLibraryCards", org.json.JSONArray(LibraryCards.sanitize(s.hiddenLibraryCards).toList()))
            .put("seekStyle", s.seekStyle.name).put("seekMotion", s.seekMotion.name)
            .put("look", s.look.toJson()).put("defaultsRound", DEFAULTS_ROUND)
            .put("collectionSource", s.collectionSource)
            .put("excludedFolders", JSONArray(s.excludedFolders.toList()))
            .put("dailyCount", s.dailyCount).put("myName", s.myName).put("myPicture", s.myPicture).put("myColour", s.myColour)
            .put("sleepMinutes", s.sleepMinutes).put("sleepSongs", s.sleepSongs).put("sleepFade", s.sleepFade)
            // The ListenBrainz token is a password: it never goes in a file you might share.
            .put("scrobble", s.scrobble)
        return JSONObject()
            .put("app", "Kairos").put("version", VERSION).put("appVersion", appVersion).put("createdAt", System.currentTimeMillis())
            .put("songs", songArr).put("favourites", favs).put("playlists", lists).put("plays", plays).put("lyricsOffsets", offsets)
            .put("editedLyrics", editedLyrics)
            .put("hidden", refs(s.hiddenSongs)).put("snoozed", snoozed).put("tasteExcluded", refs(s.tasteExcluded)).put("settings", prefs)
            .put("likedOnline", likes) // left out when null
            .put("downloads", downloads).put("podcasts", extras.podcasts)
            // An online id is the same on every phone; a local one means another song there, so only its artist goes along.
            .put("notForMe", JSONArray().apply { extras.notForMe.forEach { (id, by) -> put(JSONArray().put(if (id < 0) id else 0).put(by)) } })
            .put("files", JSONObject().apply { extras.files.forEach { put(it.name, Base64.encodeToString(it.readBytes(), Base64.NO_WRAP)) } })
            .toString()
    }

    /**
     * [saveCover] stores a playlist's cover image (playlist id, JPEG bytes) for a playlist this restore created.
     * [mergeLikes] gets the liked artists and albums as [export] was given them.
     */
    suspend fun restore(
        json: String, songs: List<SongEntity>,
        hasCover: (Long) -> Boolean = { true },
        saveCover: (Long, ByteArray) -> Unit = { _, _ -> },
        parts: Parts = Parts(),
        mergeLikes: (JSONObject) -> Unit = {},
        mergePodcasts: (JSONObject) -> Unit = {},
        /** A restored playlist and the link it was once imported from. */
        setImportedFrom: (Long, String) -> Unit = { _, _ -> },
        /** One of [OWN_FILES] and what is in it; they come back with the settings. */
        saveFile: (String, ByteArray) -> Unit = { _, _ -> },
        mergeNotForMe: suspend (List<Pair<Long, String>>) -> Unit = {},
    ): Result {
        val root = JSONObject(json)
        require(root.optString("app") == "Kairos") { "Not a Kairos backup" }
        require(root.optInt("version", 1) <= VERSION) { "This backup was made by a newer Kairos. Update the app first" }
        val matcher = SongMatcher(songs)
        val arr = root.getJSONArray("songs")
        var missing = 0
        val missingSample = ArrayList<String>()
        val rebuilt = ArrayList<SongEntity>()
        val local = (0 until arr.length()).map { i ->
            val a = arr.getJSONArray(i)
            if (a.optString(4) == ONLINE_VOLUME) {
                // An online song: its id is a hash of the YouTube id, so it is the same on every phone.
                val videoId = a.getString(0)
                if (videoId.isBlank()) { missing++; null }
                else onlineSong(videoId, a.getString(1), a.getString(2), a.optLong(3), a.optString(5), a.optString(6))
                    .also { rebuilt += it }
            } else matcher.find(a.getString(0), a.getString(1), a.getString(2), a.optLong(3)).also {
                if (it == null) {
                    missing++
                    if (missingSample.size < MISSING_SAMPLE) missingSample += "${a.getString(1)} · ${a.getString(2)}"
                }
            }
        }
        // Only the online songs this phone doesn't have yet; the ones it has keep their row.
        val known = songs.mapTo(HashSet()) { it.id }
        rebuilt.filter { it.id !in known }.distinctBy { it.id }.let { if (it.isNotEmpty()) db.songs().upsertAll(it) }
        fun song(i: Int) = local.getOrNull(i)
        var favCount = 0
        var listCount = 0
        var coverCount = 0
        var skippedLists = 0
        var mergedLists = 0
        val newPlays = ArrayList<PlayEventEntity>()
        // Cover files are written after the database is done, so a failed restore leaves none behind.
        val coversToSave = ArrayList<Pair<Long, String>>()
        val importedFrom = ArrayList<Pair<Long, String>>()

        // Ids are new on this phone, so a pin travels with its playlist.
        val pinned = HashSet<String>()

        // All of it or none of it: a restore that fails halfway leaves the library as it was.
        db.withTransaction {
        if (parts.library) {

        // Favourites.
        val haveFavs = db.favorites().all().mapTo(HashSet()) { it.songId }
        root.optJSONArray("favourites")?.let { f ->
            for (i in 0 until f.length()) {
                val e = f.getJSONArray(i)
                val s = song(e.getInt(0)) ?: continue
                if (s.id in haveFavs) continue
                db.favorites().add(FavoriteEntity(s.id, e.optLong(1, System.currentTimeMillis())))
                favCount++
            }
        }

        // Playlists: a playlist with the same name and songs is already here, so it is skipped.
        val existing = db.playlists().allLists()
        val existingItems = db.playlists().allItems().groupBy { it.playlistId }
        val have = existing.associate { p -> (p.name to existingItems[p.id].orEmpty().sortedBy { it.position }.map { it.songId }) to p.id }
        root.optJSONArray("playlists")?.let { l ->
            for (i in 0 until l.length()) {
                val p = l.getJSONObject(i)
                val ids = p.getJSONArray("songs").let { s -> (0 until s.length()).mapNotNull { song(s.getInt(it))?.id } }
                val name = p.getString("name")
                fun pin(id: Long) { if (p.optBoolean("pinned")) pinned += id.toString() }
                val dupId = have[name to ids]
                if (dupId != null) {
                    // Already here: not added twice, but a cover it is missing still comes back.
                    skippedLists++
                    pin(dupId)
                    if (!hasCover(dupId)) p.optString("cover").takeIf { it.isNotEmpty() }?.let { coversToSave += dupId to it }
                    continue
                }
                // Same name, different songs: it is the same playlist that changed on one side, so the
                // songs it is missing are added at the end rather than making a second copy.
                val sameName = existing.firstOrNull { it.name == name }
                if (sameName != null) {
                    pin(sameName.id)
                    val there = existingItems[sameName.id].orEmpty().mapTo(HashSet()) { it.songId }
                    val add = ids.filter { it !in there }.distinct()
                    if (add.isEmpty()) { skippedLists++; continue }
                    db.playlists().append(sameName.id, add)
                    if (!hasCover(sameName.id)) p.optString("cover").takeIf { it.isNotEmpty() }?.let { coversToSave += sameName.id to it }
                    mergedLists++
                    continue
                }
                val newId = db.playlists().create(name, ids)
                pin(newId)
                p.optString("importedFrom").takeIf { it.isNotEmpty() }?.let { importedFrom += newId to it }
                p.optString("cover").takeIf { it.isNotEmpty() }?.let { coversToSave += newId to it }
                listCount++
            }
        }

        // Lyrics timing fixes: one already set on this phone is newer than the backup, so it stays.
        val haveOffsets = db.lyricsOffsets().all().mapTo(HashSet()) { it.songId }
        root.optJSONArray("lyricsOffsets")?.let { o ->
            for (i in 0 until o.length()) {
                val e = o.getJSONArray(i)
                song(e.getInt(0))?.takeIf { it.id !in haveOffsets }?.let { db.lyricsOffsets().upsert(LyricsOffsetEntity(it.id, e.getLong(1))) }
            }
        }

        // Edited lyrics: the newer edit wins; an edit from a backup without a date only fills a gap.
        val haveEdits = db.editedLyrics().all().associateBy { it.songId }
        root.optJSONArray("editedLyrics")?.let { o ->
            for (i in 0 until o.length()) {
                val e = o.getJSONArray(i)
                val s = song(e.getInt(0)) ?: continue
                val at = e.optLong(2, 0L)
                val mine = haveEdits[s.id]
                if (mine != null && (at == 0L || mine.updatedAt >= at)) continue
                db.editedLyrics().upsert(EditedLyricsEntity(s.id, e.getString(1), if (at > 0) at else System.currentTimeMillis()))
            }
        }
        }

        if (parts.history) {
        // Listening history: a play already here (same song, same start) is not added again.
        val seen = db.playEvents().all().mapTo(HashSet()) { it.songId to it.startedAt }
        root.optJSONArray("plays")?.let { p ->
            for (i in 0 until p.length()) {
                val e = p.getJSONArray(i)
                val s = song(e.getInt(0)) ?: continue
                val started = e.getLong(1)
                if (!seen.add(s.id to started)) continue
                newPlays += PlayEventEntity(songId = s.id, startedAt = started, listenedMs = e.getLong(2), completed = e.optBoolean(3))
            }
        }
        newPlays.chunked(500).forEach { db.playEvents().insertAll(it) }
        }
        }

        coversToSave.forEach { (id, enc) ->
            runCatching { saveCover(id, Base64.decode(enc, Base64.DEFAULT)) }.onSuccess { coverCount++ }
        }

        if (parts.settings) root.optJSONObject("files")?.let { f ->
            OWN_FILES.forEach { name -> f.optString(name).takeIf { it.isNotEmpty() }?.let { runCatching { saveFile(name, Base64.decode(it, Base64.DEFAULT)) } } }
        }

        if (parts.library) root.optJSONObject("likedOnline")?.let(mergeLikes)
        importedFrom.forEach { (id, link) -> setImportedFrom(id, link) }
        if (parts.history) root.optJSONObject("podcasts")?.let(mergePodcasts)
        if (parts.history) root.optJSONArray("notForMe")?.let { a ->
            mergeNotForMe((0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { it.optLong(0) to it.optString(1) })
        }
        val downloads = ArrayList<SongEntity>()
        val withVideo = HashSet<Long>()
        if (parts.library) root.optJSONArray("downloads")?.let { d ->
            for (i in 0 until d.length()) {
                val e = d.getJSONArray(i)
                val s = song(e.getInt(0)) ?: continue
                downloads += s
                if (e.optBoolean(1)) withVideo += s.id
            }
        }

        fun ids(name: String): Set<String> = root.optJSONArray(name)?.let { a -> (0 until a.length()).mapNotNull { song(a.getInt(it))?.id?.toString() }.toSet() }.orEmpty()
        val hidden = ids("hidden")
        val excluded = ids("tasteExcluded")
        val snoozed = root.optJSONArray("snoozed")?.let { a ->
            (0 until a.length()).mapNotNull { i -> val e = a.getJSONArray(i); song(e.getInt(0))?.let { "${it.id}:${e.optString(1)}" } }.toSet()
        }.orEmpty()
        val p = root.optJSONObject("settings")?.takeIf { parts.settings }
        settings.update { s ->
            var n = if (!parts.library) s else s.copy(
                hiddenSongs = s.hiddenSongs + hidden,
                tasteExcluded = s.tasteExcluded + excluded,
                snoozedSongs = s.snoozedSongs + snoozed,
                pinnedPlaylists = s.pinnedPlaylists + pinned,
            )
            if (p != null) {
                fun <E : Enum<E>> enum(key: String, values: Array<E>, d: E) = p.optString(key).let { k -> values.firstOrNull { it.name == k } } ?: d
                n = n.copy(
                    offlineMode = p.optBoolean("offlineMode", n.offlineMode),
                    themeMode = enum("theme", ThemeMode.entries.toTypedArray(), n.themeMode),
                    colorFromArt = p.optBoolean("colorFromArt", n.colorFromArt),
                    fixedColor = p.optInt("fixedColor", n.fixedColor),
                    blurBackground = p.optBoolean("blur", n.blurBackground),
                    pureBlack = p.optBoolean("pureBlack", n.pureBlack),
                    autoplay = p.optBoolean("autoplay", n.autoplay),
                    smartShuffle = p.optBoolean("smartShuffle", n.smartShuffle),
                    replayGain = enum("replayGain", ReplayGainMode.entries.toTypedArray(), n.replayGain),
                    songSort = enum("songSort", SongSort.entries.toTypedArray(), n.songSort),
                    playlistsOrder = enum("playlistsOrder", PlaylistsOrder.entries.toTypedArray(), n.playlistsOrder),
                    sortDescending = p.optBoolean("sortDescending", n.sortDescending),
                    eqEnabled = p.optBoolean("eqEnabled", n.eqEnabled),
                    eqGains = p.optJSONArray("eqGains")?.let { g -> (0 until g.length()).map { g.getDouble(it).toFloat() } }?.takeIf { it.size == 10 } ?: n.eqGains,
                    bassBoost = p.optInt("bassBoost", n.bassBoost),
                    virtualizer = p.optInt("virtualizer", n.virtualizer),
                    reverb = p.optInt("reverb", n.reverb).coerceIn(REVERBS.indices),
                    eqPreamp = p.optDouble("eqPreamp", n.eqPreamp.toDouble()).toFloat().coerceIn(EQ_PREAMP_MIN, EQ_PREAMP_MAX),
                    eqPresets = eqPresetsFromJson(p.optJSONArray("eqPresets")) ?: n.eqPresets,
                    eqBass = p.optDouble("eqBass", n.eqBass.toDouble()).toFloat().coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT),
                    eqTreble = p.optDouble("eqTreble", n.eqTreble.toDouble()).toFloat().coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT),
                    reverbAmount = p.optInt("reverbAmount", n.reverbAmount).coerceIn(1, 10),
                    loudness = p.optInt("loudness", n.loudness).coerceIn(0, 10),
                    crossfeed = p.optInt("crossfeed", n.crossfeed).coerceIn(0, 3),
                    stereoWidth = p.optInt("stereoWidth", n.stereoWidth).coerceIn(0, 20),
                    balance = p.optInt("balance", n.balance).coerceIn(-10, 10),
                    songTone = enum("songTone", SongTone.entries.toTypedArray(), n.songTone),
                    moodMix = if (p.has("moodMix")) decodeMix(p.optString("moodMix")) else n.moodMix,
                    moodBlend = p.optInt("moodBlend", n.moodBlend).coerceIn(10, 100),
                    moodFeel = p.optBoolean("moodFeel", n.moodFeel),
                    moodOwn = decodeAir(p.optString("moodOwn")),
                    zenMood = p.optString("zenMood").takeIf(::isZenMood) ?: n.zenMood,
                    zenMix = if (p.has("zenMix")) decodeMix(p.optString("zenMix")) else n.zenMix,
                    zenVolume = p.optDouble("zenVolume", n.zenVolume.toDouble()).toFloat().coerceIn(0f, 1f),
                    eqPerOutput = p.optBoolean("eqPerOutput", n.eqPerOutput),
                    eqOutput = p.optString("eqOutput", n.eqOutput),
                    eqByOutput = if (p.has("eqByOutput")) decodeEqByOutput(p.optString("eqByOutput")) else n.eqByOutput,
                    resumeQueue = p.optBoolean("resumeQueue", n.resumeQueue),
                    // Older backups hold the on/off switch instead of the three choices.
                    keepScreenOn = if (p.has("keepScreenOn") || p.has("keepScreenOnLyrics"))
                        KeepScreenOn.fromStored(p.optString("keepScreenOn").takeIf { it.isNotBlank() }, if (p.has("keepScreenOnLyrics")) p.optBoolean("keepScreenOnLyrics") else null)
                    else n.keepScreenOn,
                    ignoreArticles = p.optBoolean("ignoreArticles", n.ignoreArticles),
                    // Older backups hold the "Skip short files" switch (30 s or none) instead of a number.
                    minSongSeconds = if (p.has("minSongSeconds")) minSongSecondsFrom(p.optInt("minSongSeconds"), null)
                        else if (p.has("skipShortFiles")) minSongSecondsFrom(null, p.optBoolean("skipShortFiles"))
                        else n.minSongSeconds,
                    readEmbeddedLyrics = p.optBoolean("readEmbeddedLyrics", n.readEmbeddedLyrics),
                    readLrcFiles = p.optBoolean("readLrcFiles", n.readLrcFiles),
                    lyricsPreference = enum("lyricsPreference", LyricsPreference.entries.toTypedArray(), n.lyricsPreference),
                    fetchLyricsOnline = p.optBoolean("fetchLyricsOnline", n.fetchLyricsOnline),
                    onlineLyricsType = enum("onlineLyricsType", OnlineLyricsType.entries.toTypedArray(), n.onlineLyricsType),
                    // An older backup has no list: the services stay as they are now.
                    lyricsProviders = if (p.has("lyricsProviders")) LyricsProviderId.decode(p.optString("lyricsProviders"))
                        .let { if (p.optInt("defaultsRound") < 11) LyricsProviderId.lrclibFirst(it) else it } else n.lyricsProviders,
                    wordLyrics = p.optBoolean("wordLyrics", n.wordLyrics),
                    upgradeToWordLyrics = p.optBoolean("upgradeToWordLyrics", n.upgradeToWordLyrics),
                    fetchLyricsWifiOnly = p.optBoolean("fetchLyricsWifiOnly", n.fetchLyricsWifiOnly),
                    lyricsMissRetry = enum("lyricsMissRetry", MissRetry.entries.toTypedArray(), n.lyricsMissRetry),
                    translateLyrics = p.optBoolean("translateLyrics", n.translateLyrics),
                    translateTo = p.optString("translateTo").takeIf { it.isNotBlank() } ?: n.translateTo,
                    showRomanization = p.optBoolean("showRomanization", n.showRomanization),
                    romanizationAsMain = p.optBoolean("romanizationAsMain", n.romanizationAsMain),
                    outputMode = enum("outputMode", OutputMode.entries.toTypedArray(), n.outputMode),
                    streamQuality = enum("streamQuality", StreamQuality.entries.toTypedArray(), n.streamQuality),
                    autoStreamQuality = p.optBoolean("autoStreamQuality", n.autoStreamQuality),
                    downloadVideoQuality = enum("downloadVideoQuality", VideoQuality.entries.toTypedArray(), n.downloadVideoQuality),
                    downloadQuality = enum("downloadQuality", StreamQuality.entries.toTypedArray(), n.downloadQuality),
                    dataSaverOnMobile = p.optBoolean("dataSaverOnMobile", n.dataSaverOnMobile),
                    downloadMode = enum("downloadMode", DownloadMode.entries.toTypedArray(), n.downloadMode),
                    rememberDownloadChoice = p.optBoolean("rememberDownloadChoice", n.rememberDownloadChoice),
                    downloadWifiOnly = p.optBoolean("downloadWifiOnly", n.downloadWifiOnly),
                    streamCacheMb = p.optInt("streamCacheMb", n.streamCacheMb).coerceIn(256, 10240),
                    skipSilence = p.optBoolean("skipSilence", n.skipSilence),
                    softVocals = p.optBoolean("softVocals", n.softVocals),
                    evenLoudness = p.optBoolean("evenLoudness", n.evenLoudness),
                    songFadeSeconds = SongFade.clampSeconds(p.optInt("songFadeSeconds", n.songFadeSeconds)),
                    pauseOnMute = p.optBoolean("pauseOnMute", n.pauseOnMute),
                    resumeOnReconnect = p.optBoolean("resumeOnReconnect", n.resumeOnReconnect),
                    backgroundGlow = p.optDouble("glow", n.backgroundGlow.toDouble()).toFloat().coerceIn(0f, 1f),
                    videoQuality = enum("videoQuality", VideoQuality.entries.toTypedArray(), n.videoQuality),
                    videoSubtitles = p.optBoolean("videoSubtitles", n.videoSubtitles),
                    videoAutoHide = p.optBoolean("videoAutoHide", n.videoAutoHide),
                    miniLyrics = p.optBoolean("miniLyrics", n.miniLyrics),
                    searchVideosFirst = p.optBoolean("searchVideosFirst", n.searchVideosFirst),
                    hideExplicit = p.optBoolean("hideExplicit", n.hideExplicit),
                    hideVideoSongs = p.optBoolean("hideVideoSongs", n.hideVideoSongs),
                    hideNonMusical = p.optBoolean("hideNonMusical", n.hideNonMusical),
                    contentCountry = if (p.has("contentCountry")) ContentCountries.normalise(p.optString("contentCountry")) else n.contentCountry,
                    // A backup from before the tiles could be hidden has no list: keep what is set now.
                    hiddenLibraryCards = p.optJSONArray("hiddenLibraryCards")
                        ?.let { a -> LibraryCards.sanitize((0 until a.length()).map { a.optString(it) }) } ?: n.hiddenLibraryCards,
                    seekStyle = SeekStyle.fromName(p.optString("seekStyle")) ?: n.seekStyle,
                    seekMotion = enum("seekMotion", SeekMotion.entries.toTypedArray(), n.seekMotion),
                    // A backup from before the Look existed has no "look": keep what is set now.
                    look = p.optString("look").takeIf { it.isNotBlank() }?.let { Look.fromJson(it) }?.let { l ->
                        // What was news then is not news now, and a seek bar height nobody chose follows the new default.
                        val old = p.optInt("defaultsRound") < 10 && l.seekHeightDp in listOf(64, 54, 28)
                        l.copy(news = maxOf(l.news, n.look.news), seekHeightDp = if (old) Look.DEFAULT_SEEK_HEIGHT else l.seekHeightDp)
                    } ?: n.look,
                    collectionSource = p.optInt("collectionSource", n.collectionSource),
                    excludedFolders = p.optJSONArray("excludedFolders")
                        ?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() } ?: n.excludedFolders,
                    dailyCount = p.optInt("dailyCount", n.dailyCount).coerceIn(0, 2), myName = p.optString("myName", n.myName).take(40), myPicture = p.optString("myPicture", n.myPicture), myColour = p.optInt("myColour", n.myColour).coerceIn(0, 6),
                    sleepMinutes = p.optInt("sleepMinutes", n.sleepMinutes).coerceIn(1, 600),
                    sleepSongs = p.optInt("sleepSongs", n.sleepSongs).coerceIn(0, 100),
                    sleepFade = p.optBoolean("sleepFade", n.sleepFade),
                    // Scrobbling needs the token, which is never in a backup: only kept on if it is already set up here.
                    scrobble = p.optBoolean("scrobble", n.scrobble) && n.listenBrainzToken.isNotBlank(),
                )
                // A backup from the Meadow days: that template is Lime now, so set the rest of Lime's look as well.
                if (n.look.template == AppTemplate.LIME && n.themeMode != ThemeMode.DARK) n = AppTemplate.LIME.applyTo(n)
                // The look on this phone is replaced: Settings > Templates can bring it back.
                n = PreviousLook.keep(s, n)
            }
            n
        }
        return Result(favCount, listCount, newPlays.size, missing, coverCount, skippedLists, mergedLists, missingSample, p != null, downloads, withVideo)
    }
}

private fun eqPresetsToJson(list: List<EqPreset>): JSONArray = JSONArray().also { out ->
    list.forEach { out.put(JSONObject().put("name", it.name).put("gains", JSONArray(it.gains.map { g -> g.toDouble() }))) }
}

/** Goes through the same reader as the settings store, so a backup can't bring in a name or curve the app would refuse. */
private fun eqPresetsFromJson(a: JSONArray?): List<EqPreset>? {
    a ?: return null
    val lines = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
        val g = o.optJSONArray("gains")
        o.optString("name") + "|" + (0 until (g?.length() ?: 0)).joinToString(",") { i -> g!!.getDouble(i).toFloat().toString() }
    }
    return decodeEqPresets(lines.joinToString("\n"))
}
