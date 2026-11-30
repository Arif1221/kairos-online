package com.skarif.kairos.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads a public Deezer playlist or album through Deezer's open API (api.deezer.com): no account, no key.
 * Only titles, artists and lengths come back; the audio is found on this phone or YouTube Music.
 *
 * Deezer answers errors with HTTP 200 and an "error" object, so [parseMeta] and [parseTracks] look for
 * it. A private playlist is code 800 ("no data").
 */
object DeezerImport {
    private const val BASE = "https://api.deezer.com"
    private const val PAGE = 100
    private const val MAX_TRACKS = 5000

    class Meta(val name: String, val owner: String?, val cover: String?, val total: Int)
    class Page(val tracks: List<SpotifyImport.Track>, val total: Int, val hasNext: Boolean)

    private fun failIfError(o: JSONObject) {
        val err = o.optJSONObject("error") ?: return
        throw IllegalStateException(
            if (err.optInt("code") == 800 || err.optString("type") == "DataException") "Deezer can't find it. Is the playlist public?"
            else "Deezer refused the request (${err.optString("message").ifBlank { "error" }}).",
        )
    }

    /** The playlist's or album's name, owner and song count from `/playlist/{id}` or `/album/{id}`. */
    fun parseMeta(body: String): Meta {
        val o = JSONObject(body)
        failIfError(o)
        val name = o.optString("title").trim().ifEmpty { throw IllegalStateException("Deezer's answer had no title.") }
        val owner = (o.optJSONObject("creator")?.optString("name") ?: o.optJSONObject("artist")?.optString("name"))?.trim()?.takeIf { it.isNotEmpty() }
        val cover = (o.optString("picture_xl").ifBlank { o.optString("cover_xl") }).takeIf { it.isNotBlank() }
        return Meta(name, owner, cover, o.optInt("nb_tracks", -1))
    }

    /** One page of `/playlist/{id}/tracks` or `/album/{id}/tracks`. Tracks without a title are skipped. */
    fun parseTracks(body: String): Page {
        val o = JSONObject(body)
        failIfError(o)
        val data = o.optJSONArray("data") ?: JSONArray()
        val tracks = (0 until data.length()).mapNotNull { i ->
            val t = data.optJSONObject(i) ?: return@mapNotNull null
            val title = t.optString("title").trim()
            if (title.isEmpty()) null
            else SpotifyImport.Track(title, t.optJSONObject("artist")?.optString("name")?.trim().orEmpty(), t.optLong("duration") * 1000L)
        }
        return Page(tracks, o.optInt("total", -1), o.has("next"))
    }

    /** Where a link.deezer.com or deezer.page.link short link leads. Blocking. */
    fun resolve(shortUrl: String): String {
        val c = URL(shortUrl).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 15_000
            c.instanceFollowRedirects = true
            c.requestMethod = "GET"
            if (c.responseCode !in 200..399) throw IllegalStateException("Deezer's short link didn't open.")
            return c.url.toString()
        } finally {
            c.disconnect()
        }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            if (code == 404) throw IllegalStateException("Deezer can't find it. Is the playlist public?")
            if (code !in 200..299) throw IllegalStateException("Deezer answered HTTP $code.")
            return c.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            c.disconnect()
        }
    }

    /** The whole list (up to 5,000 songs). Blocking; call it off the main thread. [kind] is "playlist" or "album". */
    fun fetch(kind: String, id: String, onProgress: (Int, Int) -> Unit = { _, _ -> }): SpotifyImport.Source {
        val meta = parseMeta(get("$BASE/$kind/$id"))
        val all = ArrayList<SpotifyImport.Track>()
        var index = 0
        while (index < MAX_TRACKS) {
            val page = parseTracks(get("$BASE/$kind/$id/tracks?index=$index&limit=$PAGE"))
            all += page.tracks
            index += PAGE
            onProgress(all.size, maxOf(meta.total, all.size))
            if (page.tracks.isEmpty() || !page.hasNext) break
        }
        return SpotifyImport.Source(meta.name, meta.owner, meta.cover, all, full = true)
    }
}
