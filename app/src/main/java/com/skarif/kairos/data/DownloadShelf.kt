package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import java.util.Locale

/** What one downloaded song takes up in Kairos, and when it was saved. */
data class DownloadInfo(val audioBytes: Long, val videoBytes: Long, val savedAtMs: Long) {
    val bytes: Long get() = audioBytes + videoBytes
}

/** How the Downloads page is ordered. */
enum class DownloadSort(val label: String) {
    NEWEST("Newest first"), LARGEST("Largest first"), LEAST_PLAYED("Not played for longest"), TITLE("Title"), ARTIST("Artist")
}

/** The rules of the Downloads page, apart from the screen, so they can be tested. */
object DownloadShelf {
    const val STALE_DAYS = 30

    /** [songs] that match every word of [query] (title, artist or album), in the chosen order. */
    fun arrange(
        songs: List<SongEntity>, query: String, sort: DownloadSort,
        info: Map<Long, DownloadInfo>, lastPlayed: Map<Long, Long>,
    ): List<SongEntity> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val found = if (words.isEmpty()) songs else songs.filter { s ->
            val text = "${s.title} ${s.artist} ${s.album}".lowercase()
            words.all { it in text }
        }
        fun saved(s: SongEntity) = info[s.id]?.savedAtMs ?: (s.dateAddedSec * 1000)
        return when (sort) {
            DownloadSort.NEWEST -> found.sortedByDescending(::saved)
            DownloadSort.LARGEST -> found.sortedByDescending { info[it.id]?.bytes ?: it.sizeBytes }
            // Never played comes first; among those, the one kept longest.
            DownloadSort.LEAST_PLAYED -> found.sortedWith(compareBy({ lastPlayed[it.id] ?: 0L }, ::saved))
            DownloadSort.TITLE -> found.sortedBy { it.title.lowercase() }
            DownloadSort.ARTIST -> found.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
        }
    }

    /**
     * Downloads not played for [STALE_DAYS] days. A song saved more recently than that is never one of
     * them, played or not: it hasn't had its chance yet. Nor is one whose saved date isn't known.
     */
    fun stale(songs: List<SongEntity>, info: Map<Long, DownloadInfo>, lastPlayed: Map<Long, Long>, nowMs: Long): List<SongEntity> {
        val before = nowMs - STALE_DAYS * 86_400_000L
        return songs.filter { s -> (info[s.id]?.savedAtMs ?: return@filter false) < before && (lastPlayed[s.id] ?: 0L) < before }
    }

    /** "850 KB", "4.2 MB", "38 MB", "1.3 GB". */
    fun size(bytes: Long): String {
        val mb = bytes / 1_048_576.0
        return when {
            bytes <= 0 -> "0 MB"
            mb < 1 -> "${(bytes / 1024).coerceAtLeast(1)} KB"
            mb < 9.95 -> String.format(Locale.ROOT, "%.1f MB", mb)
            mb < 1023.5 -> String.format(Locale.ROOT, "%.0f MB", mb)
            else -> String.format(Locale.ROOT, "%.1f GB", mb / 1024)
        }
    }
}
