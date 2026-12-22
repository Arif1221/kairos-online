package com.skarif.kairos.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads a public Apple Music playlist or album from its web page: no account, no key. The page carries
 * its data as JSON (the script "serialized-server-data"); only titles, artists and lengths are taken.
 * Single songs come from Apple's open iTunes lookup.
 */
object AppleImport {
    /** Throws IllegalStateException when the page isn't what it used to be. */
    fun parse(html: String): SpotifyImport.Source {
        val json = Regex("""<script[^>]*id="?serialized-server-data"?[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1) ?: error("Apple Music's page has changed (no data)")
        val root: Any = json.trim().let { if (it.startsWith("[")) JSONArray(it) else JSONObject(it) }
        var header: JSONObject? = null
        val tracks = ArrayList<SpotifyImport.Track>()
        // Looked for by kind, not by place: where the sections sit has moved before.
        fun walk(o: Any?) {
            when (o) {
                is JSONObject -> {
                    val items = o.optJSONArray("items")
                    when (o.optString("itemKind")) {
                        "containerDetailHeaderLockup" -> { if (header == null) header = items?.optJSONObject(0); return }
                        "trackLockup" -> {
                            for (i in 0 until (items?.length() ?: 0)) items!!.optJSONObject(i)?.let(::track)?.let { tracks += it }
                            return
                        }
                    }
                    o.keys().forEach { walk(o.opt(it)) }
                }
                is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i))
            }
        }
        walk(root)
        val h = header ?: error("Apple Music can't show it. Is the playlist public?")
        val total = h.optString("trackCount").toIntOrNull() ?: tracks.size
        return SpotifyImport.Source(
            name = h.optString("title").trim().ifEmpty { "Apple Music playlist" },
            owner = h.optJSONArray("subtitleLinks")?.optJSONObject(0)?.optString("title")?.takeIf { it.isNotBlank() },
            cover = h.optJSONObject("artwork")?.let { cover(it) },
            tracks = tracks,
            full = tracks.size >= total,
            whyCut = if (tracks.size < total) "its page lists ${tracks.size} of $total songs" else null,
        )
    }

    private fun track(o: JSONObject): SpotifyImport.Track? {
        val title = o.optString("title").trim()
        if (title.isEmpty() || title == "null") return null
        val artist = o.optString("artistName").takeIf { it.isNotBlank() && it != "null" }
            ?: o.optJSONArray("subtitleLinks")?.let { l -> (0 until l.length()).mapNotNull { l.optJSONObject(it)?.optString("title") }.joinToString(", ") }
        return SpotifyImport.Track(title, artist.orEmpty().trim(), o.optLong("duration"))
    }

    /** Artwork addresses are templates: ".../{w}x{h}bb.{f}". */
    private fun cover(artwork: JSONObject): String? =
        (artwork.optJSONObject("dictionary") ?: artwork).optString("url").takeIf { it.startsWith("https") }
            ?.replace("{w}", "600")?.replace("{h}", "600")?.replace("{c}", "bb")?.replace("{f}", "jpg")

    /** A song from `itunes.apple.com/lookup?id=…`, or null when it isn't one. */
    fun parseSong(body: String): SpotifyImport.Track? {
        val r = JSONObject(body).optJSONArray("results") ?: return null
        for (i in 0 until r.length()) {
            val o = r.optJSONObject(i) ?: continue
            if (o.optString("trackName").isNotBlank()) return SpotifyImport.Track(o.getString("trackName"), o.optString("artistName"), o.optLong("trackTimeMillis"))
        }
        return null
    }

    fun songUrl(id: String, country: String) = "https://itunes.apple.com/lookup?id=$id&country=$country"

    /** Blocking; call off the main thread. */
    fun fetch(url: String): SpotifyImport.Source = parse(WebText.get(url, "Apple Music"))
}

/** A small GET for pages and open APIs. Blocking; call off the main thread. */
internal object WebText {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36"

    private fun <T> open(url: String, use: (HttpURLConnection) -> T): T {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept-Language", "en")
            use(c)
        } finally { c.disconnect() }
    }

    /** [from] is the service's name, for the message when it says no. */
    fun get(url: String, from: String): String = open(url) { c ->
        val code = c.responseCode
        if (code == 404) throw IllegalStateException("$from can't find it. Is it public?")
        if (code !in 200..299) throw IllegalStateException("$from answered HTTP $code. Try again in a moment.")
        c.inputStream.use { it.readBytes().decodeToString() }
    }

    /** Where a short share link leads. */
    fun resolve(url: String): String = open(url) { c ->
        if (c.responseCode !in 200..399) throw IllegalStateException("That short link didn't open.")
        // spotify.link answers with a page that forwards by script; the real address is in it.
        val at = c.url.toString()
        if ("spotify.link" !in at && "app.link" !in at) at
        else Regex("""https://open\.spotify\.com/[^"'\\\s<>]+""").find(c.inputStream.use { it.readBytes().decodeToString() })?.value ?: at
    }

    /** A picture of at most 4 MB, or null. */
    fun image(url: String): ByteArray? = runCatching {
        open(url) { c -> if (c.responseCode != 200 || c.contentLength > 4_000_000) null else c.inputStream.use { it.readBytes() } }
    }.getOrNull()
}
