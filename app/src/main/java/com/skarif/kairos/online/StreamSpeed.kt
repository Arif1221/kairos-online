package com.skarif.kairos.online

import android.os.SystemClock
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * How fast songs really arrive, for Auto quality. The player loads about a minute ahead, then rests with the connection open. Media3's own meter counts
 * that rest as loading, so on fast Wi-Fi a song seemed to come at the speed it plays, and the next one was fetched as Data saver.
 */
@UnstableApi
class StreamSpeed(private val now: () -> Long = SystemClock::elapsedRealtime) : TransferListener {
    private var bits = 0.0
    private var ms = 0.0
    private var last = 0L
    private var all = 0L

    /** Bits per second, or null while too little has come to tell. */
    @get:Synchronized val estimate: Long? get() = if (all < ENOUGH) null else (bits * 1000 / ms.coerceAtLeast(1.0)).toLong()

    @Synchronized private fun came(bytes: Int) {
        val t = now()
        // A longer wait is the player resting, or a stall: it counts for a second.
        ms += (t - last).coerceIn(0, REST_MS)
        last = t
        bits += bytes * 8.0
        all += bytes
        if (ms > MEMORY_MS) { ms /= 2; bits /= 2 } // what came lately counts most
    }

    override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit
    override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit
    override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) { if (isNetwork) came(bytesTransferred) }
    override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

    private companion object {
        const val ENOUGH = 256 * 1024L
        const val REST_MS = 1000L
        const val MEMORY_MS = 8000.0
    }
}
