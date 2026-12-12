package com.skarif.kairos.online

import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** [SongEntity.album] of a live radio station; its [SongEntity.fileName] is the stream URL. */
const val RADIO_ALBUM = "Radio"

val SongEntity.isRadio: Boolean get() = volume == ONLINE_VOLUME && album == RADIO_ALBUM

/**
 * Played straight from its URL (a radio station or a podcast episode), not through the YouTube source:
 * no video, lyrics, downloads, prefetch, autoplay or scrobbling. YouTube songs keep a video id in fileName.
 */
val SongEntity.isStream: Boolean get() = volume == ONLINE_VOLUME && fileName.startsWith("https://")

/** A language tab of the Radio page: the Radio Browser searches that fill it, and its genre chips. */
enum class RadioLanguage(val label: String, val queries: List<String>, val genres: List<String>) {
    // Many Bollywood stations carry no language tag, so the Hindi tab also searches the tag.
    HINDI("Hindi", listOf("language=hindi", "tag=bollywood"), listOf("Bollywood", "Retro", "Romantic", "Ghazal", "Remix", "Lofi")),
    BENGALI(
        "Bengali",
        listOf("language=bengali", "language=bangla", "tag=bangla", "tag=bengali", "countrycode=BD", "name=bengali"),
        listOf("Adhunik", "Rabindra", "Folk", "Pop", "Hits"),
    ),
    ENGLISH("English", listOf("language=english"), listOf("Pop", "Rock", "Jazz", "Chill", "Classical", "Dance", "80s")),
}

/**
 * Live music stations from Radio Browser (radio-browser.info: free, open, no key). Talk, news,
 * sports and devotional stations are left out, and so are plain-http and HLS streams: the app
 * allows no cleartext traffic and has no HLS extractor.
 */
object RadioStations {
    // Radio Browser is run by volunteers on several servers; "all" picks one, and when that one is down the next is tried.
    private val HOSTS = listOf("all", "de1", "de2", "fi1")
    // English has 11,000+ https stations; 300 cut genre chips like Jazz to a handful. 1000 keeps the cached reply near 1 MB.
    private const val LIMIT = 1000
    private val NOT_MUSIC = listOf(
        "news", "talk", "sport", "cricket", "relig", "spiritual", "devotion", "christian", "church", "islam",
        "quran", "bhajan", "gospel", "bible", "kirtan", "gurbani", "politic", "world service", "podcast", "comedy", "recit", "qari", "sheikh", "minshawi", "sudais",
    )

    private val MUSIC_TAGS = listOf("music", "bollywood", "songs", "hits")

    /** A word in the name drops a station; in the tags only when they don't also say music ("hindi,music,talk" FM stays). */
    fun isMusic(name: String, tags: String): Boolean {
        val n = name.lowercase()
        val t = tags.lowercase()
        return NOT_MUSIC.none { it in n } && (NOT_MUSIC.none { it in t } || MUSIC_TAGS.any { it in t })
    }

    /** Stations in [lang], most listened first. Blocking network: call off the main thread; throws on failure. */
    suspend fun load(lang: RadioLanguage, cacheDir: File): List<SongEntity> = withContext(Dispatchers.IO) {
        // The searches run side by side (Bengali has six), each kept on the phone for half a day.
        val all = lang.queries.map { q ->
            async {
                // One failed search of several (Bengali) still shows the rest; only all failing is an error.
                runCatching { parse(cached(File(cacheDir, "radio/$q-$LIMIT.json")) { search("$q&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=$LIMIT") }, lang) }
                    .getOrElse { e -> if (lang.queries.size == 1) throw e else emptyList() }
            }
        }.awaitAll().flatten()
        if (all.isEmpty() && lang.queries.size > 1) throw IOException("No stations loaded")
        all.distinctBy { it.id }
    }

    /** [file] while it is under 12 hours old; otherwise [fetch], saved there. A failed fetch falls back to an older copy. */
    private fun cached(file: File, fetch: () -> String): String {
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < 12 * 3_600_000L) return file.readText()
        return try { fetch().also { file.parentFile?.mkdirs(); file.writeText(it) } }
        catch (e: Exception) { if (file.exists()) file.readText() else throw e }
    }

    private fun search(query: String): String {
        var last: Exception? = null
        for (h in HOSTS) try { return httpGet("https://$h.api.radio-browser.info/json/stations/search?$query") } catch (e: Exception) { last = e }
        throw last!!
    }

    /** Matches a genre chip against a station's name and tags (kept in [SongEntity.genre]). */
    fun inGenre(s: SongEntity, genre: String): Boolean = "${s.title} ${s.genre}".contains(genre, ignoreCase = true)

    internal fun parse(json: String, lang: RadioLanguage): List<SongEntity> {
        val a = JSONArray(json)
        return (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val url = o.optString("url_resolved").ifBlank { o.optString("url") }
            val name = o.optString("name").trim()
            val tags = o.optString("tags")
            if (!url.startsWith("https://") || o.optInt("hls") == 1 || name.isEmpty() || !isMusic(name, tags)) return@mapNotNull null
            SongEntity(
                id = onlineId("radio:" + o.optString("stationuuid", url)),
                title = name,
                artist = listOf(o.optString("state"), o.optString("country")).filter { it.isNotBlank() }.joinToString(", ")
                    .ifEmpty { "${lang.label} radio" },
                album = RADIO_ALBUM, albumId = 0, durationMs = 0, track = 0, year = 0,
                folder = "", fileName = url, volume = ONLINE_VOLUME,
                mimeType = "audio/" + o.optString("codec").lowercase().ifEmpty { "mpeg" },
                sizeBytes = 0, dateAddedSec = System.currentTimeMillis() / 1000, bitrate = o.optInt("bitrate"),
                genre = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", "),
                artUrl = o.optString("favicon").takeIf { it.startsWith("https://") },
            )
        }
    }

}

/** A small GET for the open directories (Radio Browser, Apple Podcasts, RSS feeds). Blocking; throws on failure. */
internal fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        // Radio Browser asks clients to name themselves.
        c.setRequestProperty("User-Agent", "KairosMusic")
        if (c.responseCode != 200) throw IOException("${c.url.host} answered ${c.responseCode}")
        return c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}
