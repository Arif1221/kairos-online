package com.skarif.kairos.data

import android.net.Uri
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.online.Flavor
import com.skarif.kairos.lyrics.KrcFormat
import com.skarif.kairos.lyrics.LrcParser
import com.skarif.kairos.lyrics.LyricsFound
import com.skarif.kairos.lyrics.LyricsMatch
import com.skarif.kairos.lyrics.TtmlLyrics
import com.skarif.kairos.lyrics.YrcFormat
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

/** What is asked of a lyrics service: the song's own tags, nothing else. */
class LyricsQuery(val title: String, val artist: String, val album: String, val durationMs: Long, val videoId: String? = null) {
    val seconds: Double get() = durationMs / 1000.0
    val artistKnown: Boolean get() = artist.isNotBlank() && !LyricsMatch.isUnknown(artist)
    /** "title artist" for a free-text search; the artist is left out when the file has none. */
    val keywords: String get() = if (artistKnown) "$title $artist" else title

    companion object {
        fun of(s: SongEntity) = LyricsQuery(s.title, s.artist, s.album, s.durationMs, s.fileName.takeIf { s.isOnline })
    }
}

/**
 * One lyrics service. [find] blocks (call it on Dispatchers.IO), returns null when the service
 * has nothing for the song, and throws when it could not be asked (offline, server error) so a
 * failure is never remembered as "no lyrics".
 */
interface LyricsSource {
    val id: LyricsProviderId
    fun find(q: LyricsQuery): LyricsFound?
}

/** The few HTTP shapes the sources need. A 404 or 400 is "nothing here"; anything else but 200 throws. */
internal object LyricsHttp {
    fun get(url: String, userAgent: String, headers: Map<String, String> = emptyMap()): String? =
        call(url, userAgent, headers, null)

    fun postForm(url: String, form: Map<String, String>, userAgent: String, headers: Map<String, String> = emptyMap()): String? =
        call(url, userAgent, headers, form.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" })

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun call(url: String, userAgent: String, headers: Map<String, String>, form: String?): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            c.setRequestProperty("User-Agent", userAgent)
            c.setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (form != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                c.outputStream.use { it.write(form.toByteArray()) }
            }
            return when (c.responseCode) {
                200 -> c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                404, 400 -> null
                else -> error("HTTP ${c.responseCode}")
            }
        } finally {
            c.disconnect()
        }
    }
}

/** LRCLIB (lrclib.net): free, no key, line-synced and plain. An exact match first, then a looser search. */
class LrclibSource(private val userAgent: String) : LyricsSource {
    override val id = LyricsProviderId.LRCLIB

    override fun find(q: LyricsQuery): LyricsFound? = get(q) ?: search(q)

    /** Exact match on title, artist, album and duration (LRCLIB allows ±2 s). */
    private fun get(q: LyricsQuery): LyricsFound? {
        // LRCLIB refuses lengths outside 1 s..1 h (400); go straight to search for those.
        if (q.durationMs / 1000 !in 1L..3600L || !q.artistKnown) return null
        val url = Uri.parse("$BASE/get").buildUpon()
            .appendQueryParameter("track_name", q.title)
            .appendQueryParameter("artist_name", q.artist)
            .appendQueryParameter("album_name", q.album)
            .appendQueryParameter("duration", (q.durationMs / 1000).toString())
            .build().toString()
        return parse(JSONObject(LyricsHttp.get(url, userAgent) ?: return null))
    }

    /** Looser: title and artist (left out when the file has none), then the best match; synced results first. */
    private fun search(q: LyricsQuery): LyricsFound? {
        val url = Uri.parse("$BASE/search").buildUpon()
            .appendQueryParameter("track_name", q.title)
            .apply { if (q.artistKnown) appendQueryParameter("artist_name", q.artist) }
            .build().toString()
        val arr = JSONArray(LyricsHttp.get(url, userAgent) ?: return null)
        val (synced, plain) = (0 until arr.length()).map { arr.getJSONObject(it) }.mapNotNull { o ->
            parse(o)?.let { LyricsMatch.Candidate(o.optString("trackName"), o.optString("artistName"), o.optDouble("duration", 0.0), it) }
        }.partition { it.ref.synced != null }
        return LyricsMatch.best(q.title, q.artist, q.seconds, synced) ?: LyricsMatch.best(q.title, q.artist, q.seconds, plain)
    }

    private fun parse(o: JSONObject): LyricsFound? {
        if (o.optBoolean("instrumental")) return null
        val synced = o.optString("syncedLyrics").takeIf { !o.isNull("syncedLyrics") && it.isNotBlank() }
        val plain = o.optString("plainLyrics").takeIf { !o.isNull("plainLyrics") && it.isNotBlank() }
        return if (synced == null && plain == null) null else LyricsFound(synced, plain, id.name, words = false)
    }

    private companion object { const val BASE = "https://lrclib.net/api" }
}

/**
 * NetEase Cloud Music. Public web endpoints, no account. Songs often carry "yrc": lyrics timed
 * word by word. Without it the ordinary synced lyrics are used.
 */
class NeteaseSource : LyricsSource {
    override val id = LyricsProviderId.NETEASE

    override fun find(q: LyricsQuery): LyricsFound? {
        val songId = search(q) ?: return null
        val url = "$BASE/api/song/lyric?id=$songId&lv=-1&kv=-1&tv=-1&yv=-1"
        val o = JSONObject(LyricsHttp.get(url, UA, HEADERS) ?: return null)
        if (o.optBoolean("nolyric") || o.optBoolean("uncollected")) return null
        val yrc = o.optJSONObject("yrc")?.optString("lyric").orEmpty()
        YrcFormat.toEnhancedLrc(yrc)?.let { return LyricsFound(it, null, id.name, words = true) }
        val lrc = o.optJSONObject("lrc")?.optString("lyric").orEmpty()
        if (LrcParser.looksSynced(lrc) && !INSTRUMENTAL.containsMatchIn(lrc)) return LyricsFound(lrc, null, id.name, words = false)
        return null
    }

    private fun search(q: LyricsQuery): Long? {
        val body = LyricsHttp.postForm(
            "$BASE/api/search/get", mapOf("s" to q.keywords, "type" to "1", "limit" to "10", "offset" to "0"), UA, HEADERS,
        ) ?: return null
        val songs = JSONObject(body).optJSONObject("result")?.optJSONArray("songs") ?: return null
        val candidates = (0 until songs.length()).map { songs.getJSONObject(it) }.map { s ->
            val artists = s.optJSONArray("artists") ?: s.optJSONArray("ar")
            val names = (0 until (artists?.length() ?: 0)).joinToString(" ") { artists!!.getJSONObject(it).optString("name") }
            val ms = s.optLong("duration", s.optLong("dt", 0))
            LyricsMatch.Candidate(s.optString("name"), names, ms / 1000.0, s.optLong("id"))
        }
        return LyricsMatch.best(q.title, q.artist, q.seconds, candidates)
    }

    private companion object {
        const val BASE = "https://music.163.com"
        // The web endpoints answer a browser; a bare app name is sometimes refused.
        const val UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36"
        val HEADERS = mapOf("Referer" to "https://music.163.com/")
        val INSTRUMENTAL = Regex("纯音乐|没有歌词|暂无歌词")
    }
}

/**
 * Kugou (lyrics.kugou.com). Its "krc" lyrics are timed word by word (a small encrypted file, see
 * [KrcFormat]); when a song only has ordinary synced lyrics those are used.
 */
class KugouSource(private val userAgent: String) : LyricsSource {
    override val id = LyricsProviderId.KUGOU

    private class Hit(val id: String, val accessKey: String)

    override fun find(q: LyricsQuery): LyricsFound? {
        val hit = search(q) ?: return null
        download(hit, "krc")?.let { blob ->
            KrcFormat.decrypt(blob)?.let { KrcFormat.toEnhancedLrc(it) }?.let { return LyricsFound(it, null, id.name, words = true) }
        }
        val lrc = download(hit, "lrc")?.toString(Charsets.UTF_8)?.removePrefix("﻿")
        return if (lrc != null && LrcParser.looksSynced(lrc)) LyricsFound(lrc, null, id.name, words = false) else null
    }

    private fun search(q: LyricsQuery): Hit? {
        val url = "$BASE/search?ver=1&man=yes&client=pc&keyword=${LyricsHttp.enc(q.keywords)}&duration=${q.durationMs}&hash="
        val list = JSONObject(LyricsHttp.get(url, userAgent) ?: return null).optJSONArray("candidates") ?: return null
        val candidates = (0 until list.length()).map { list.getJSONObject(it) }.map { c ->
            val d = c.optDouble("duration", 0.0)
            LyricsMatch.Candidate(c.optString("song"), c.optString("singer"), if (d > 3600) d / 1000.0 else d, Hit(c.optString("id"), c.optString("accesskey")))
        }
        return LyricsMatch.best(q.title, q.artist, q.seconds, candidates)?.takeIf { it.id.isNotEmpty() && it.accessKey.isNotEmpty() }
    }

    private fun download(h: Hit, fmt: String): ByteArray? {
        val url = "$BASE/download?ver=1&client=pc&id=${LyricsHttp.enc(h.id)}&accesskey=${LyricsHttp.enc(h.accessKey)}&fmt=$fmt&charset=utf8"
        val content = JSONObject(LyricsHttp.get(url, userAgent) ?: return null).optString("content")
        return if (content.isEmpty()) null else runCatching { Base64.getMimeDecoder().decode(content) }.getOrNull()
    }

    private companion object { const val BASE = "https://lyrics.kugou.com" }
}

/** lyrics.ovh: free, plain text only, matched by exact artist and title, so a song with no artist tag is skipped. */
class LyricsOvhSource(private val userAgent: String) : LyricsSource {
    override val id = LyricsProviderId.LYRICS_OVH

    override fun find(q: LyricsQuery): LyricsFound? {
        if (!q.artistKnown || q.title.isBlank()) return null
        val url = "https://api.lyrics.ovh/v1/${Uri.encode(q.artist)}/${Uri.encode(q.title)}"
        val text = JSONObject(LyricsHttp.get(url, userAgent) ?: return null).optString("lyrics").trim()
        return if (text.isEmpty()) null else LyricsFound(null, text, id.name, words = false)
    }
}

/**
 * lrc.red: free, no key. Search by "title artist", then fetch the match's lyrics, which come
 * as TTML timed text and are turned into LRC. Timed results are tried first, then any match.
 */
class LrcRedSource(private val userAgent: String) : LyricsSource {
    override val id = LyricsProviderId.LRCRED

    override fun find(q: LyricsQuery): LyricsFound? {
        val body = LyricsHttp.get("$BASE/api/v1?q=${LyricsHttp.enc(q.keywords)}", userAgent) ?: return null
        val arr = JSONObject(body).optJSONArray("results") ?: return null
        val candidates = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val rawUrl = o.optString("lyricsUrl").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val timed = o.optString("timingType").contains("sync", ignoreCase = true)
            Hit(o.optString("trackName"), o.optString("artistName"), o.optDouble("duration", 0.0), if (rawUrl.startsWith("/")) "$BASE$rawUrl" else rawUrl, timed)
        }
        // Timed lyrics first; any match when there are no timed ones.
        val timed = candidates.filter { it.timed }
        val pool = if (timed.isNotEmpty()) timed else candidates
        val hit = LyricsMatch.best(q.title, q.artist, q.seconds, pool.map { LyricsMatch.Candidate(it.title, it.artist, it.durationSec, it) })
            ?: return null
        val ttml = LyricsHttp.get(hit.url, userAgent) ?: return null
        if (ttml.length > MAX_TTML_BYTES) return null
        val lines = TtmlLyrics.parse(ttml)
        if (lines.isEmpty()) return null
        val lrc = TtmlLyrics.toLrc(lines)
        return if (LrcParser.looksSynced(lrc)) LyricsFound(lrc, TtmlLyrics.toPlain(lines), id.name, words = false) else null
    }

    private class Hit(val title: String, val artist: String, val durationSec: Double, val url: String, val timed: Boolean)

    private companion object {
        const val BASE = "https://lrc.red"
        const val MAX_TTML_BYTES = 1_000_000
    }
}

/**
 * YouTube Music's own lyrics (licensed from Musixmatch and others): plain text, but they cover
 * songs the free catalogues miss. The song's own video id is
 * used when it is an online song, else the best search match.
 */
class YouTubeMusicLyricsSource : LyricsSource {
    override val id = LyricsProviderId.YOUTUBE_MUSIC

    override fun find(q: LyricsQuery): LyricsFound? {
        if (q.title.isBlank()) return null
        val text = Flavor.online.lyricsFor(q.title, if (q.artistKnown) q.artist else "", q.videoId)?.trim()
        return if (text.isNullOrEmpty()) null else LyricsFound(null, text, id.name, words = false)
    }
}

internal fun lyricsSources(userAgent: String): Map<LyricsProviderId, LyricsSource> = listOf(
    LrclibSource(userAgent), NeteaseSource(), KugouSource(userAgent), LyricsOvhSource(userAgent), LrcRedSource(userAgent),
    YouTubeMusicLyricsSource(),
).associateBy { it.id }
