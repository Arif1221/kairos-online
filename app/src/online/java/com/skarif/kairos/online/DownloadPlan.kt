package com.skarif.kairos.online

import com.skarif.kairos.data.StreamQuality

/** The pure rules of a download, apart from the network and the cache, so they can be tested. */
object DownloadPlan {
    /** The file's size from a YouTube stream URL's clen parameter, or null. */
    fun lengthOf(url: String): Long? =
        Regex("""[?&]clen=(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0 }

    /** The pieces a file of [total] bytes is fetched in: (start, length), covering it exactly once. */
    fun pieces(total: Long, chunk: Long): List<Pair<Long, Long>> {
        require(chunk > 0)
        return (0 until total step chunk).map { it to minOf(chunk, total - it) }
    }

    /**
     * The quality a song is downloaded at: never below [chosen]. A quality already playing ([pinned])
     * or already fully cached ([complete]) is reused when it is at least that good, so nothing is
     * fetched twice.
     */
    fun quality(chosen: StreamQuality, pinned: StreamQuality?, complete: (StreamQuality) -> Boolean): StreamQuality =
        pinned?.takeIf { it >= chosen }
            ?: StreamQuality.entries.reversed().firstOrNull { it >= chosen && complete(it) }
            ?: chosen
}
