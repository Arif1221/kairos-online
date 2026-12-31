package com.skarif.kairos.online

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.ensureActive

/** NewPipeExtractor does no networking itself; this performs its requests with OkHttp. */
internal object NewPipeDownloader : Downloader() {
    /** A desktop browser's, as NewPipe uses; YouTube serves different pages to unknown clients. */
    const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

    private val client = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** The one door to YouTube. Tests put a made-up YouTube behind it and count what goes through. */
    internal var calls: okhttp3.Call.Factory = client

    override fun execute(request: Request): Response {
        // The extractor asks who it is twice for every song, always in the same words. YouTube's own apps ask once and stay the same visitor.
        val visitor = if ("/visitor_id?" in request.url()) request.url() + "\n" + request.dataToSend()?.decodeToString() else null
        visitor?.let { visitors[it] }?.let { (at, was) -> if (System.currentTimeMillis() - at in 0..VISITOR_MS) return was }
        val body = request.dataToSend()?.toRequestBody()
        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), body)
            .header("User-Agent", USER_AGENT)
        request.headers().forEach { (name, values) ->
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }
        return ask(calls.newCall(builder.build())) { r ->
            Response(r.code, r.message, r.headers.toMultimap(), r.body?.string(), r.request.url.toString())
        }.also { if (visitor != null && it.responseCode() == 200) visitors[visitor] = System.currentTimeMillis() to it }
    }

    private val visitors = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Response>>()
    private const val VISITOR_MS = 3600_000L

    /** Sends [call] when it is its turn (see [Pace]). */
    private fun <T> ask(call: okhttp3.Call, read: (okhttp3.Response) -> T): T {
        val host = call.request().url.host
        val started = youtubePace.enter(host)
        val answer = try { call.execute() } catch (e: java.net.UnknownHostException) { youtubePace.lost(); throw e }
        answer.use { r ->
            // YouTube answers too many requests with a captcha page.
            if (r.code == 429) {
                youtubePace.refused(started, host)
                throw ReCaptchaException("reCaptcha challenge requested", call.request().url.toString())
            }
            // Or with a page to look at where data was asked for, whatever its status says.
            if ("/youtubei/" in call.request().url.encodedPath && r.code < 500 && r.header("Content-Type").orEmpty().startsWith("text/html", ignoreCase = true)) {
                youtubePace.refused(started, host)
                val codes = generateSequence(r) { it.priorResponse }.map { it.code }.toList().reversed().joinToString(", then ")
                throw RefusedException("a web page instead of an answer, HTTP $codes from ${r.request.url.host}")
            }
            if (r.isSuccessful) youtubePace.answered(started)
            return read(r)
        }
    }

    /** One InnerTube call as the YouTube Music web client; null on 4xx, throws on other failures and when refused for asking too much. */
    fun innerTube(endpoint: String, body: String): String? {
        val request = okhttp3.Request.Builder().url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .header("Origin", "https://music.youtube.com").header("User-Agent", "Mozilla/5.0")
            .post(body.toRequestBody("application/json".toMediaType())).build()
        val call = calls.newCall(request)
        call.timeout().timeout(16, TimeUnit.SECONDS)
        return ask(call) { r ->
            when (r.code) {
                200 -> r.body?.string()
                in 400..499 -> null
                else -> throw java.io.IOException("HTTP ${r.code}")
            }
        }
    }

    /** HTTP status of the first bytes of [url]; tells "blocked here" apart from "plays". */
    fun probe(url: String): Int =
        client.newCall(okhttp3.Request.Builder().url(url).header("User-Agent", USER_AGENT).header("Range", "bytes=0-1023").build())
            .execute().use { it.code }

    /**
     * Downloads [url] to [into] in 1 MB ranges: YouTube slows down single long requests, and a
     * range at a time also lets cancelling stop within a second.
     */
    suspend fun downloadTo(url: String, into: java.io.File, progress: (Float) -> Unit) {
        val chunk = 1L shl 20
        var total = -1L
        var done = 0L
        into.outputStream().use { out ->
            while (total < 0 || done < total) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val end = done + chunk - 1
                val req = okhttp3.Request.Builder().url(url).header("User-Agent", USER_AGENT).header("Range", "bytes=$done-$end").build()
                client.newCall(req).execute().use { r ->
                    if (r.code !in 200..299) throw java.io.IOException("HTTP ${r.code}")
                    if (total < 0) {
                        total = r.header("Content-Range")?.substringAfter('/')?.toLongOrNull()
                            ?: r.body?.contentLength()?.takeIf { r.code == 200 && it > 0 } ?: throw java.io.IOException("Unknown size")
                    }
                    val bytes = r.body?.bytes() ?: throw java.io.IOException("Empty response")
                    if (bytes.isEmpty()) throw java.io.IOException("Empty range")
                    out.write(bytes)
                    done += bytes.size
                    if (r.code == 200) done = total.coerceAtMost(done) // server ignored the range and sent it all
                    progress((done.toFloat() / total).coerceAtMost(1f))
                }
            }
        }
    }
}
