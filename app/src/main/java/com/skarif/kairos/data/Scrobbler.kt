package com.skarif.kairos.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends listens to ListenBrainz (listenbrainz.org): open, free, and the token is the only credential.
 * Off until the user pastes a token and turns it on; it never runs in Offline mode.
 *
 * A listen that cannot be sent (no network, server trouble) waits in a small file and goes out with the
 * next one, so a day on the underground loses nothing. What is sent: artist, title, album, when it
 * started and how long the song is. Nothing else, and nothing for songs left out of your taste.
 */
class Scrobbler(
    context: Context,
    private val userAgent: String,
    private val version: String,
    private val token: () -> String,
    private val enabled: () -> Boolean,
    /** Offline mode: listens are kept and go out later. */
    private val offline: () -> Boolean,
) {
    private val file = File(context.filesDir, "scrobbles.jsonl")
    private val lock = Mutex()
    private val _pending = MutableStateFlow(readQueue().size)
    /** Listens waiting to be sent. */
    val pending: StateFlow<Int> = _pending.asStateFlow()

    sealed interface Check {
        data class Valid(val user: String) : Check
        data object Invalid : Check
        data object Failed : Check
    }

    /** Is this token a real ListenBrainz token, and whose? */
    suspend fun check(candidate: String): Check = withContext(Dispatchers.IO) {
        if (candidate.isBlank()) return@withContext Check.Invalid
        if (offline()) return@withContext Check.Failed
        try {
            val c = open("validate-token", candidate.trim(), "GET")
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            c.disconnect()
            val json = runCatching { JSONObject(body) }.getOrNull()
            when {
                json?.optBoolean("valid") == true -> Check.Valid(json.optString("user_name"))
                code in 200..499 -> Check.Invalid
                else -> Check.Failed
            }
        } catch (e: Exception) {
            Log.w(TAG, "Token check failed", e)
            Check.Failed
        }
    }

    /** Best effort and not queued: "now playing" is only worth anything now. */
    suspend fun nowPlaying(artist: String, title: String, album: String, durationMs: Long) {
        if (!enabled() || token().isBlank() || offline()) return
        val body = ScrobbleJson.payload("playing_now", listOf(ScrobbleJson.listen(null, artist, title, album, durationMs, version)))
        withContext(Dispatchers.IO) { runCatching { post(body) } }
    }

    /** Queues one finished listen and tries to send everything waiting. */
    suspend fun scrobble(startedAtSec: Long, artist: String, title: String, album: String, durationMs: Long) {
        if (!enabled() || token().isBlank()) return
        val line = ScrobbleJson.listen(startedAtSec, artist, title, album, durationMs, version)
        lock.withLock {
            val q = readQueue().apply { add(line) }
            writeQueue(if (q.size > MAX_QUEUE) q.takeLast(MAX_QUEUE) else q)
        }
        flush()
    }

    /** Sends what is waiting, in batches. Stops at the first failure and keeps the rest for next time. */
    suspend fun flush() = withContext(Dispatchers.IO) {
        if (!enabled() || token().isBlank() || offline()) return@withContext
        lock.withLock {
            var q: List<String> = readQueue()
            while (q.isNotEmpty()) {
                val batch = q.take(BATCH)
                val code = try {
                    post(ScrobbleJson.payload(if (batch.size == 1) "single" else "import", batch))
                } catch (e: Exception) {
                    Log.w(TAG, "Send failed, ${q.size} kept", e)
                    break
                }
                when {
                    code in 200..299 -> q = q.drop(batch.size)
                    // A refused batch (bad data) would be refused forever: drop it. A bad token, a rate limit or
                    // a server error says nothing about the listens themselves, so they stay.
                    code == 400 || code == 413 || code == 422 -> { Log.w(TAG, "Dropped ${batch.size} listens: HTTP $code"); q = q.drop(batch.size) }
                    else -> { Log.w(TAG, "Not sent: HTTP $code"); break }
                }
                writeQueue(q)
            }
            writeQueue(q)
        }
    }

    private fun post(body: String): Int {
        val c = open("submit-listens", token().trim(), "POST")
        try {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            (if (code in 200..299) c.inputStream else c.errorStream)?.close()
            return code
        } finally { c.disconnect() }
    }

    private fun open(path: String, token: String, method: String): HttpURLConnection =
        (URL("https://api.listenbrainz.org/1/$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("Authorization", "Token $token")
            setRequestProperty("User-Agent", userAgent)
        }

    private fun readQueue(): MutableList<String> =
        runCatching { if (file.exists()) file.readLines().filter { it.isNotBlank() }.toMutableList() else mutableListOf() }.getOrDefault(mutableListOf())

    private fun writeQueue(q: List<String>) {
        runCatching { if (q.isEmpty()) file.delete() else file.writeText(q.joinToString("\n") + "\n") }
        _pending.value = q.size
    }

    private companion object {
        const val TAG = "KairosScrobble"
        const val BATCH = 50
        const val MAX_QUEUE = 1000
    }
}
