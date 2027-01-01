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
        // A connection that went dead says nothing at all: a song doesn't wait half a minute to find that out.
        .addInterceptor { chain -> (if (allowance.get() == null) chain else chain.withReadTimeout(SILENT_MS, TimeUnit.MILLISECONDS)).proceed(chain.request()) }
        .build()

    /** How long the requests of one piece of work may still take together, and whether one of them got no answer in time. */
    internal class Allowance(@Volatile var left: Long) { @Volatile var late = false }
    private val allowance = ThreadLocal<Allowance?>()
    private const val SILENT_MS = 7_000
    private const val ONE_REQUEST_MS = 10_000L

    /** Runs [block] with [ms] for all its requests together; each gets ten seconds at most. Waiting for a turn doesn't count. */
    internal fun <T> within(ms: Long, block: (Allowance) -> T): T {
        allowance.get()?.let { return block(it) }
        val a = Allowance(ms)
        allowance.set(a)
        try { return block(a) } finally { allowance.remove() }
    }

    /** The phone moved to another network: connections kept from the last one may never answer again. */
    fun newConnections() { runCatching { client.connectionPool.evictAll() } }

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

    /** Who YouTube says we are is asked again next time: songs' addresses are given to that visitor, and it was of no use any more. */
    fun forgetVisitor() = visitors.clear()

    /** Sends [call] when it is its turn (see [Pace]). */
    private fun <T> ask(call: okhttp3.Call, read: (okhttp3.Response) -> T): T {
        val host = call.request().url.host
        val started = youtubePace.enter(host)
        val allowed = allowance.get() ?: return answer(call, host, started, read)
        if (allowed.left <= 0) { allowed.late = true; throw java.net.SocketTimeoutException(NO_ANSWER) }
        call.timeout().timeout(minOf(allowed.left, ONE_REQUEST_MS), TimeUnit.MILLISECONDS)
        val t = System.nanoTime()
        try {
            return answer(call, host, started, read)
        } catch (e: java.io.InterruptedIOException) {
            if (e !is java.net.SocketTimeoutException && !call.isCanceled()) throw e // the work itself was cancelled
            allowed.late = true
            newConnections() // the next try begins on a new connection, not on the one that went silent
            throw java.net.SocketTimeoutException(NO_ANSWER).initCause(e)
        } finally { allowed.left -= (System.nanoTime() - t) / 1_000_000 }
    }

    private fun <T> answer(call: okhttp3.Call, host: String, started: Long, read: (okhttp3.Response) -> T): T {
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

    /** HTTP status of a few bytes of [url], starting at [from]; tells "blocked here" apart from "plays". */
    fun probe(url: String, from: Long = 0): Int =
        client.newCall(okhttp3.Request.Builder().url(url).header("User-Agent", USER_AGENT).header("Range", "bytes=$from-${from + 1023}").build())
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
