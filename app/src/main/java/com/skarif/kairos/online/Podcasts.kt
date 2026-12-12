package com.skarif.kairos.online

import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.IOException
import java.io.StringReader
import java.net.URLEncoder
import javax.xml.parsers.DocumentBuilderFactory

/** A show from the Apple Podcasts directory; [feed] is its RSS feed URL. */
data class Podcast(val feed: String, val title: String, val author: String, val art: String?)

/**
 * Podcasts from Apple's open directory (search and charts need no key) and the shows' own RSS feeds.
 * Episodes are online [SongEntity] rows whose fileName is the episode's https URL (see [isStream]).
 */
object Podcasts {
    /** Show notes by episode id, for the player's Notes; kept for this run of the app. */
    val notes = java.util.concurrent.ConcurrentHashMap<Long, String>()
    private val pubDate = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", java.util.Locale.US)

    /** The shows a language tab opens on. English is the US chart; Hindi and Bengali are directory searches. */
    suspend fun top(lang: RadioLanguage): List<Podcast> = withContext(Dispatchers.IO) {
        when (lang) {
            RadioLanguage.HINDI -> search("hindi", "IN")
            RadioLanguage.BENGALI -> (search("bengali", "IN") + search("bangla", "BD")).distinctBy { it.feed }
            RadioLanguage.ENGLISH -> chart("us")
        }
    }

    // 200 is Apple's most; at 50 a Hindi search showed 48 shows, at 200 it shows 95.
    suspend fun search(term: String, country: String = "IN"): List<Podcast> = withContext(Dispatchers.IO) {
        parseDirectory(httpGet("https://itunes.apple.com/search?media=podcast&limit=200&country=$country&term=" + URLEncoder.encode(term, "UTF-8")))
    }

    private fun chart(country: String): List<Podcast> {
        val entries = JSONObject(httpGet("https://itunes.apple.com/$country/rss/toppodcasts/limit=200/json"))
            .getJSONObject("feed").optJSONArray("entry") ?: return emptyList()
        val ids = (0 until entries.length()).mapNotNull {
            entries.getJSONObject(it).optJSONObject("id")?.optJSONObject("attributes")?.optString("im:id")?.takeIf(String::isNotBlank)
        }
        if (ids.isEmpty()) return emptyList()
        // The chart has no feed URLs; one lookup gets them all, in chart order.
        return parseDirectory(httpGet("https://itunes.apple.com/lookup?country=$country&id=" + ids.joinToString(",")))
    }

    /** Newest first. Blocking network; throws on failure. */
    suspend fun episodes(p: Podcast): List<SongEntity> = withContext(Dispatchers.IO) {
        parseFeed(httpGet(secure(p.feed)), p).ifEmpty { throw IOException("This show has no episodes that can play") }
    }

    internal fun parseDirectory(json: String): List<Podcast> {
        val a = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val feed = o.optString("feedUrl").takeIf { it.startsWith("http") } ?: return@mapNotNull null
            Podcast(
                feed, o.optString("collectionName").trim(), o.optString("artistName").trim(),
                (o.optString("artworkUrl600").ifBlank { o.optString("artworkUrl100") }).takeIf { it.startsWith("https://") },
            )
        }.distinctBy { it.feed }
    }

    internal fun parseFeed(xml: String, p: Podcast): List<SongEntity> {
        val f = DocumentBuilderFactory.newInstance()
        // Feeds are untrusted: no DTDs or external entities where the parser lets us say so.
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { f.isExpandEntityReferences = false }
        val items = f.newDocumentBuilder().parse(InputSource(StringReader(xml.trimStart()))).getElementsByTagName("item")
        return (0 until minOf(items.length, 300)).mapNotNull { i ->
            val item = items.item(i) as Element
            val url = (item.getElementsByTagName("enclosure").item(0) as? Element)?.getAttribute("url")
                ?.takeIf { it.startsWith("http") }?.let(::secure) ?: return@mapNotNull null
            val title = item.text("title") ?: return@mapNotNull null
            val id = onlineId("pod:" + (item.text("guid") ?: url))
            (item.text("description") ?: item.text("itunes:summary"))?.let { notes[id] = plain(it) }
            SongEntity(
                id = id,
                title = title, artist = p.title, album = p.title, albumId = 0,
                durationMs = durationMs(item.text("itunes:duration")), track = 0, year = 0,
                folder = "", fileName = url, volume = ONLINE_VOLUME, mimeType = "audio/mpeg",
                sizeBytes = 0, bitrate = 0,
                // The episode's own date, for "3 Dec" in the player.
                dateAddedSec = item.text("pubDate")?.let { d -> runCatching { synchronized(pubDate) { pubDate.parse(d) }!!.time / 1000 }.getOrNull() }
                    ?: (System.currentTimeMillis() / 1000),
                artUrl = (item.getElementsByTagName("itunes:image").item(0) as? Element)?.getAttribute("href")
                    ?.takeIf { it.startsWith("https://") } ?: p.art,
            )
        }.distinctBy { it.id }
    }

    /** "1:02:03", "62:03" or "3723" (seconds) to milliseconds; 0 when missing. */
    internal fun durationMs(s: String?): Long =
        s?.trim()?.split(':')?.map { it.toLongOrNull() ?: return 0 }?.fold(0L) { acc, n -> acc * 60 + n }?.times(1000) ?: 0

    /** Notes come as HTML; the player shows them as plain text. */
    internal fun plain(html: String): String = html
        .replace(Regex("(?i)<br\\s*/?>|</p>|</li>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
        .lines().joinToString("\n") { it.trim() }.replace(Regex("\n{3,}"), "\n\n").trim()

    /** The app allows no plain-http traffic; most hosts (BBC, Anchor, Spreaker) serve the same file over https. */
    private fun secure(url: String) = if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url

    private fun Element.text(tag: String): String? =
        getElementsByTagName(tag).item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
}
