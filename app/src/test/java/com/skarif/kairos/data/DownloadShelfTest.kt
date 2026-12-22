package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadShelfTest {
    private val day = 86_400_000L
    private val now = 100 * day
    private val songs = listOf(
        song(1, title = "Heat Waves", artist = "Glass Animals"),
        song(2, title = "Udi Udi", artist = "Aneesh"),
        song(3, title = "Still With You", artist = "Jung Kook"),
    )
    private val info = mapOf(
        1L to DownloadInfo(4_000_000, 0, now - 60 * day),
        2L to DownloadInfo(3_000_000, 40_000_000, now - 2 * day),
        3L to DownloadInfo(5_000_000, 0, now - 90 * day),
    )
    private fun ids(q: String = "", sort: DownloadSort = DownloadSort.NEWEST, played: Map<Long, Long> = emptyMap()) =
        DownloadShelf.arrange(songs, q, sort, info, played).map { it.id }

    @Test fun searchNeedsEveryWordInAnyField() {
        assertEquals(listOf(1L), ids("  glass HEAT "))
        assertEquals(emptyList<Long>(), ids("glass udi"))
        assertEquals(3, ids("   ").size)
    }

    @Test fun orders() {
        assertEquals(listOf(2L, 1L, 3L), ids(sort = DownloadSort.NEWEST))
        assertEquals(listOf(2L, 3L, 1L), ids(sort = DownloadSort.LARGEST))
        assertEquals(listOf(1L, 3L, 2L), ids(sort = DownloadSort.TITLE))
        assertEquals(listOf(2L, 1L, 3L), ids(sort = DownloadSort.ARTIST))
        // Never played first, the oldest of them leading.
        assertEquals(listOf(3L, 2L, 1L), ids(sort = DownloadSort.LEAST_PLAYED, played = mapOf(1L to now)))
    }

    @Test fun staleLeavesOutNewPlayedAndUnknown() {
        fun stale(played: Map<Long, Long>, i: Map<Long, DownloadInfo> = info) = DownloadShelf.stale(songs, i, played, now).map { it.id }
        assertEquals("a song saved two days ago isn't stale", listOf(1L, 3L), stale(emptyMap()))
        assertEquals(listOf(3L), stale(mapOf(1L to now - day)))
        assertEquals(listOf(1L, 3L), stale(mapOf(1L to now - 40 * day)))
        assertEquals("nothing known, nothing suggested", emptyList<Long>(), stale(emptyMap(), emptyMap()))
    }

    @Test fun sizes() {
        assertEquals("0 MB", DownloadShelf.size(0))
        assertEquals("500 KB", DownloadShelf.size(500 * 1024))
        assertEquals("4.2 MB", DownloadShelf.size((4.2 * 1_048_576).toLong()))
        assertEquals("38 MB", DownloadShelf.size(38L * 1_048_576))
        assertEquals("1.5 GB", DownloadShelf.size(1536L * 1_048_576))
    }
}
