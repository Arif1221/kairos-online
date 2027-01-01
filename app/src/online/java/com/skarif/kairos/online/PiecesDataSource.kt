package com.skarif.kairos.online

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener

/**
 * Reads a YouTube stream as a row of short requests. One long request is slowed down to about twice playing speed
 * (measured: 784 KB in 25 s, against 3.3 MB in 1 s in pieces), so a playing song never got ahead and stuttered at every hiccup.
 * A stream whose size isn't in its address is read in one request.
 *
 * [address] says where a stream is. YouTube gives out some addresses that play the start of a song and are then refused
 * (since December 2026), whatever is tried with them, so a refused one is passed back to [address] for another.
 */
@OptIn(UnstableApi::class)
internal class PiecesDataSource(
    private val http: DataSource, private val piece: Long,
    /** Called each time bytes begin to come for a uri. */
    private val opened: (uri: Uri) -> Unit = {},
    private val address: (uri: Uri, refused: Uri?) -> Uri = { uri, _ -> uri },
) : DataSource {
    private var at = Uri.EMPTY
    private var spec: DataSpec? = null
    /** All that is still to be read, and how much of it the open request brings. */
    private var left = 0L
    private var here = 0L
    private var done = 0L

    override fun open(dataSpec: DataSpec): Long {
        at = address(dataSpec.uri, null)
        val total = DownloadPlan.lengthOf(at.toString())
        val length = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else total?.minus(dataSpec.position) ?: 0
        if (length <= 0) { spec = null; return request(dataSpec) }
        spec = dataSpec; left = length; done = 0
        next()
        return length
    }

    private fun next() {
        here = minOf(piece, left)
        request(spec!!.subrange(done, here))
    }

    private fun request(part: DataSpec): Long {
        var tries = 0
        while (true) {
            try {
                return http.open(part.withUri(at)).also { opened(part.uri) }
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                if (e.responseCode !in REFUSED || tries++ == NEW_ADDRESSES) throw e
                http.close()
                val other = address(part.uri, at)
                // Another file: its bytes don't continue the ones already read.
                if (DownloadPlan.lengthOf(other.toString()) != DownloadPlan.lengthOf(at.toString())) throw e
                at = other
            }
        }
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

    private companion object {
        val REFUSED = setOf(403, 410)
        const val NEW_ADDRESSES = 4
    }
}
