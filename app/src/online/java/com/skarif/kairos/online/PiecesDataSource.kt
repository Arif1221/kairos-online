package com.skarif.kairos.online

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * Reads a YouTube stream as a row of short requests. One long request is slowed down to about twice playing speed
 * (measured: 784 KB in 25 s, against 3.3 MB in 1 s in pieces), so a playing song never got ahead and stuttered at every hiccup.
 * A stream whose size isn't in its address is read in one request.
 */
@OptIn(UnstableApi::class)
internal class PiecesDataSource(private val http: DataSource, private val piece: Long) : DataSource {
    private var spec: DataSpec? = null
    /** All that is still to be read, and how much of it the open request brings. */
    private var left = 0L
    private var here = 0L
    private var done = 0L

    override fun open(dataSpec: DataSpec): Long {
        val total = DownloadPlan.lengthOf(dataSpec.uri.toString())
        val length = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else total?.minus(dataSpec.position) ?: 0
        if (length <= 0) { spec = null; return http.open(dataSpec) }
        spec = dataSpec; left = length; done = 0
        next()
        return length
    }

    private fun next() {
        here = minOf(piece, left)
        http.open(spec!!.subrange(done, here))
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (spec == null) return http.read(buffer, offset, length)
        if (length == 0) return 0
        if (left == 0L) return C.RESULT_END_OF_INPUT
        if (here == 0L) { http.close(); next() }
        val n = http.read(buffer, offset, minOf(length.toLong(), here).toInt())
        if (n == C.RESULT_END_OF_INPUT) throw java.io.EOFException("Stream ended $left bytes early") // the player tries again from here
        here -= n; left -= n; done += n
        return n
    }

    override fun getUri(): Uri? = http.uri
    override fun getResponseHeaders(): Map<String, List<String>> = http.responseHeaders
    override fun addTransferListener(transferListener: TransferListener) = http.addTransferListener(transferListener)
    override fun close() { spec = null; http.close() }
}
