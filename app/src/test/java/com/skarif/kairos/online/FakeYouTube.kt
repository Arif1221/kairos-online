package com.skarif.kairos.online

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections

/**
 * A made-up YouTube behind [NewPipeDownloader.calls]: the real extractor asks it, so the requests in [asked] are
 * the ones a phone would send. Every song is found, sung by the last word of the search, and has a music video.
 */
internal class FakeYouTube : Interceptor {
    val asked: MutableList<String> = Collections.synchronizedList(ArrayList())
    /** Answers 429 to everything. */
    @Volatile var tooMany = false
    /** Says "confirm you're not a bot" instead of giving a song's address. */
    @Volatile var notABot = false

    /** So many of the next questions get no answer at all, until the asker gives up. */
    val silent = java.util.concurrent.atomic.AtomicInteger()
    /** How many visitors it has made up; an address says which one it was given to. */
    val visits = java.util.concurrent.atomic.AtomicInteger()
    private val addresses = java.util.concurrent.atomic.AtomicInteger()

    fun open() { NewPipeDownloader.calls = OkHttpClient.Builder().addInterceptor(this).build() }

    /** Sends a web page where an answer belongs, as a phone got on 1 January 2027. */
    @Volatile var webPage = false

    override fun intercept(chain: Interceptor.Chain): Response {
        val r = chain.request()
        val what = r.url.encodedPath.removePrefix("/youtubei/v1/")
        asked += what
        if (silent.getAndUpdate { (it - 1).coerceAtLeast(0) } > 0) {
            while (!chain.call().isCanceled()) Thread.sleep(5)
            throw java.io.IOException("Canceled")
        }
        val sent = okio.Buffer().also { r.body?.writeTo(it) }.readUtf8()
        val body = runCatching { JSONObject(sent) }.getOrDefault(JSONObject())
        val answer = when (what) {
            "visitor_id" -> """{"responseContext":{"visitorData":"visitor-${visits.incrementAndGet()}-visitor"}}"""
            "/sw.js_data" -> ")]}'" + """[[null,null,[[[${"null,".repeat(16)}"2.20261201.00.00"]]]]]"""
            "music/get_search_suggestions" -> JSONObject().put("pad", "x".repeat(600)).toString()
            "player" -> player(body.optString("videoId"), body.optJSONObject("context")?.optJSONObject("client")?.optString("visitorData").orEmpty())
            "next" -> next(body)
            "search" -> search(body)
            else -> JSONObject().put("pad", "x".repeat(60)).toString()
        }
        if (webPage) return Response.Builder().request(r).protocol(Protocol.HTTP_1_1).code(403).message("")
            .header("Content-Type", "text/html; charset=utf-8").body("<html></html>".toResponseBody("text/html".toMediaType())).build()
        return Response.Builder().request(r).protocol(Protocol.HTTP_1_1).code(if (tooMany) 429 else 200).message("")
            .header("Content-Type", "application/json").body(answer.toResponseBody("application/json".toMediaType())).build()
    }

    private fun player(id: String, visitor: String) = JSONObject()
        .put("playabilityStatus", if (notABot) JSONObject().put("status", "LOGIN_REQUIRED").put("reason", "Sign in to confirm you're not a bot") else JSONObject().put("status", "OK"))
        .put("videoDetails", JSONObject().put("videoId", id).put("title", "Song $id").put("author", "Someone").put("lengthSeconds", "200")
            .put("thumbnail", JSONObject().put("thumbnails", JSONArray())))
        .put("streamingData", JSONObject().put("adaptiveFormats", JSONArray().put(format(140, "audio/mp4; codecs=\"mp4a.40.2\"", visitor)).put(format(136, "video/mp4; codecs=\"avc1.4d401f\"", visitor)))).toString()

    private fun format(itag: Int, type: String, visitor: String) = JSONObject().put("itag", itag).put("url", "https://rr1.googlevideo.com/videoplayback?itag=$itag&clen=1000&visitor=$visitor&given=${addresses.incrementAndGet()}")
        .put("mimeType", type).put("bitrate", 128_000).put("averageBitrate", 128_000).put("audioSampleRate", "44100").put("contentLength", "1000").put("width", 1280).put("height", 720).put("fps", 25)

    private fun text(s: String) = JSONObject().put("runs", JSONArray().put(JSONObject().put("text", s)))

    private fun next(body: JSONObject): String {
        val seed = body.optString("videoId")
        val list = body.optString("playlistId")
        if (list.isEmpty()) return JSONObject().put("x", JSONObject().put("musicVideoType", "MUSIC_VIDEO_TYPE_OMV")).put("pad", "x".repeat(60)).toString()
        if (list.startsWith("RDAMVM")) return musicRadio(seed)
        val songs = JSONArray()
        for (i in 0 until 25) {
            val id = videoId("$seed$i")
            songs.put(JSONObject().put("playlistPanelVideoRenderer", JSONObject().put("videoId", id)
                .put("title", JSONObject().put("simpleText", "Tune$id")).put("longBylineText", text("Label$id")).put("lengthText", JSONObject().put("simpleText", "3:20"))
                .put("thumbnail", thumbs("https://i.ytimg.com/vi/$id/hq720.jpg"))
                .put("navigationEndpoint", JSONObject().put("watchEndpoint", JSONObject().put("videoId", id).put("playlistId", list).put("index", i)))))
        }
        val playlist = JSONObject().put("title", "Mix").put("playlistId", list).put("contents", songs)
        return JSONObject().put("contents", JSONObject().put("twoColumnWatchNextResults", JSONObject().put("playlist", JSONObject().put("playlist", playlist)))).toString()
    }

    private fun musicRadio(seed: String): String {
        val songs = JSONArray()
        for (i in 0 until 25) {
            val id = videoId("$seed$i")
            val kind = JSONObject().put("watchEndpointMusicConfig", JSONObject().put("musicVideoType", "MUSIC_VIDEO_TYPE_ATV"))
            val song = JSONObject().put("playlistPanelVideoRenderer", JSONObject().put("videoId", id).put("title", text("Tune$id"))
                .put("longBylineText", JSONObject().put("runs", JSONArray(listOf("Label$id", " • ", "Album", " • ", "2026").map { JSONObject().put("text", it) })))
                .put("lengthText", text("3:20")).put("thumbnail", thumbs("https://lh3.googleusercontent.com/$id=w60-h60-l90-rj"))
                .put("navigationEndpoint", JSONObject().put("watchEndpoint", JSONObject().put("videoId", id).put("watchEndpointMusicSupportedConfigs", kind))))
            songs.put(if (i % 2 == 0) song else JSONObject().put("playlistPanelVideoWrapperRenderer", JSONObject().put("primaryRenderer", song)))
        }
        fun wrap(o: JSONObject, vararg keys: String) = keys.reversed().fold(o) { inner, k -> JSONObject().put(k, inner) }
        val tab = wrap(JSONObject().put("contents", songs), "tabRenderer", "content", "musicQueueRenderer", "content", "playlistPanelRenderer")
        return wrap(JSONObject().put("tabs", JSONArray().put(tab)), "contents", "singleColumnMusicWatchNextResultsRenderer", "tabbedRenderer", "watchNextTabbedResultsRenderer").toString()
    }

    private fun thumbs(url: String) = JSONObject().put("thumbnails", JSONArray().put(JSONObject().put("url", url).put("width", 720).put("height", 720)))

    private fun search(body: JSONObject): String {
        val q = body.optString("query")
        val title = q.substringBeforeLast(' ')
        val by = q.substringAfterLast(' ')
        val music = body.getJSONObject("context").getJSONObject("client").getString("clientName") == "WEB_REMIX"
        val id = videoId(q + body.optString("params"))
        val item = if (music) {
            val columns = JSONArray().put(column(text(title)))
                .put(column(JSONObject().put("runs", JSONArray().put(JSONObject().put("text", by)).put(JSONObject().put("text", "5M views")).put(JSONObject().put("text", " • ")).put(JSONObject().put("text", "3:20")))))
            JSONObject().put("musicShelfRenderer", JSONObject().put("contents", JSONArray().put(JSONObject().put("musicResponsiveListItemRenderer",
                JSONObject().put("playlistItemData", JSONObject().put("videoId", id)).put("flexColumns", columns)
                    .put("navigationEndpoint", JSONObject().put("browseEndpoint", JSONObject().put("browseId", "UC" + id + id)))
                    .put("thumbnail", JSONObject().put("musicThumbnailRenderer", JSONObject().put("thumbnail", thumbs("https://lh3.googleusercontent.com/$id=w60-h60-l90-rj"))))))))
        } else {
            JSONObject().put("itemSectionRenderer", JSONObject().put("contents", JSONArray()))
        }
        val sections = JSONObject().put("sectionListRenderer", JSONObject().put("contents", JSONArray().put(item)))
        val tab = JSONObject().put("tabRenderer", JSONObject().put("content", sections))
        return JSONObject().put("contents", JSONObject()
            .put("tabbedSearchResultsRenderer", JSONObject().put("tabs", JSONArray().put(tab)))
            .put("twoColumnSearchResultsRenderer", JSONObject().put("primaryContents", sections))).toString()
    }

    private fun column(text: JSONObject) = JSONObject().put("musicResponsiveListItemFlexColumnRenderer", JSONObject().put("text", text))

    companion object {
        /** Eleven characters, always the same ones for [of]. */
        fun videoId(of: String): String = java.lang.Long.toString(onlineId(of) and Long.MAX_VALUE, 36).padStart(13, '0').takeLast(11)
    }
}
