package com.skarif.kairos.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Listen together's go-between: the free public ntfy.sh server. Only ever carries text sealed with the room key, so it
 * sees ciphertext, a random topic, IP addresses and timing. Contacted only while a session is on.
 */
class NtfyRelay(private val userAgent: String, private val base: String = "https://ntfy.sh") {
    enum class Sent { OK, LIMITED, FAILED }

    suspend fun publish(topic: String, body: String): Sent = withContext(Dispatchers.IO) {
        runCatching {
            val c = open("$base/$topic").apply { requestMethod = "POST"; doOutput = true }
            try {
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = c.responseCode
                (if (code in 200..299) c.inputStream else c.errorStream)?.close()
                sentOf(code)
            } finally { c.disconnect() }
        }.getOrDefault(Sent.FAILED)
    }

    /**
     * Each message body on [topic], starting with the newest one the relay still holds. Ends or throws when the stream
     * drops; the caller reconnects.
     */
    fun subscribe(topic: String): Flow<String> = flow {
        // ntfy sends a keepalive about every 45 s, so a quiet minute and a half means the stream is gone.
        val c = open("$base/$topic/json?since=latest").apply { readTimeout = 90_000 }
        try {
            if (c.responseCode !in 200..299) error("Relay answered ${c.responseCode}")
            c.inputStream.bufferedReader().useLines { lines -> for (line in lines) messageOf(line)?.let { emit(it) } }
        } finally { c.disconnect() }
    }.flowOn(Dispatchers.IO)

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 10_000
        setRequestProperty("User-Agent", userAgent)
    }

    companion object {
        /** The body of a `message` event line; null for keepalives, open events and anything unreadable. */
        fun messageOf(line: String): String? = runCatching {
            val o = JSONObject(line)
            if (o.optString("event") == "message") o.optString("message").takeIf { it.isNotEmpty() } else null
        }.getOrNull()

        fun sentOf(code: Int): Sent = when (code) {
            in 200..299 -> Sent.OK
            429 -> Sent.LIMITED
            else -> Sent.FAILED
        }
    }
}

/**
 * How far this phone's clock is from true time (ms to add), asking the time server Android itself uses; the best of
 * three tries, so one slow reply doesn't skew it. Null when it can't be reached: then the phone's own clock is used.
 */
suspend fun clockOffsetMs(host: String = "time.android.com"): Long? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    runCatching {
        val addr = java.net.InetAddress.getByName(host)
        java.net.DatagramSocket().use { sock ->
            sock.soTimeout = 2_000
            (1..3).mapNotNull {
                runCatching {
                    val req = ByteArray(48).also { it[0] = 0x1B } // version 3, client
                    val t0 = System.currentTimeMillis()
                    sock.send(java.net.DatagramPacket(req, 48, addr, 123))
                    val resp = java.net.DatagramPacket(ByteArray(48), 48)
                    sock.receive(resp)
                    val t3 = System.currentTimeMillis()
                    (t3 - t0) to ntpOffset(t0, ntpMs(resp.data, 32), ntpMs(resp.data, 40), t3)
                }.getOrNull()
            }.minByOrNull { it.first }?.second
        }
    }.getOrNull()
}
