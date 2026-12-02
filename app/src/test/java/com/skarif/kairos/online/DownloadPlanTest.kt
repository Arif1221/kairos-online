package com.skarif.kairos.online

import com.skarif.kairos.data.StreamQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Downloads: the size from the URL, the pieces that cover the file, and the quality chosen. */
class DownloadPlanTest {
    @Test fun sizeComesFromClen() {
        assertEquals(4_194_305L, DownloadPlan.lengthOf("https://x.googlevideo.com/videoplayback?itag=251&clen=4194305&dur=200"))
        assertNull(DownloadPlan.lengthOf("https://x.googlevideo.com/videoplayback?itag=251"))
        assertNull(DownloadPlan.lengthOf("https://x/videoplayback?clen=0"))
    }

    @Test fun piecesCoverTheFileExactlyOnce() {
        val chunk = 2L shl 20
        for (total in listOf(1L, chunk - 1, chunk, chunk + 1, 7 * chunk + 12345)) {
            val p = DownloadPlan.pieces(total, chunk)
            assertEquals(0L, p.first().first)
            assertEquals(total, p.sumOf { it.second })
            p.zipWithNext().forEach { (a, b) -> assertEquals(a.first + a.second, b.first) }
            assert(p.all { it.second in 1..chunk })
        }
        assertEquals(emptyList<Pair<Long, Long>>(), DownloadPlan.pieces(0, chunk))
    }

    @Test fun neverBelowTheDownloadSetting() {
        // Streaming at Data saver must not make a High download Data saver.
        assertEquals(StreamQuality.HIGH, DownloadPlan.quality(StreamQuality.HIGH, StreamQuality.LOW) { false })
        // Already playing at High: reuse it.
        assertEquals(StreamQuality.HIGH, DownloadPlan.quality(StreamQuality.NORMAL, StreamQuality.HIGH) { false })
        // Fully cached at a good enough quality: reuse that, without fetching again.
        assertEquals(StreamQuality.HIGH, DownloadPlan.quality(StreamQuality.NORMAL, null) { it == StreamQuality.HIGH })
        assertEquals(StreamQuality.NORMAL, DownloadPlan.quality(StreamQuality.NORMAL, null) { it == StreamQuality.LOW })
    }
}
