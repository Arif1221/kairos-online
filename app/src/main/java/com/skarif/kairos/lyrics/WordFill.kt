package com.skarif.kairos.lyrics

/**
 * How far through a line the singer is, in characters, using the line's real word times.
 * The lyrics screen turns this into a pixel position for the sweep. Pure, so it is tested.
 */
object WordFill {
    /** A last word with no end time is given this long, or until the line ends if that comes first. */
    const val LAST_WORD_MS = 900L

    /** Rough singing pace for a line with no word times, and the shortest sweep. */
    const val MS_PER_CHAR = 90L
    const val MIN_SWEEP_MS = 1500L

    /**
     * When the even sweep of a line without word times should be full: about as long as singing its
     * letters takes, never past the next line. Sweeping all the way to the next line made a line before
     * a long instrumental crawl and finish late.
     */
    fun evenEndMs(text: String, startMs: Long, nextMs: Long): Long {
        val letters = text.count { !it.isWhitespace() }
        return minOf(nextMs, startMs + maxOf(MIN_SWEEP_MS, letters * MS_PER_CHAR))
    }

    /**
     * A position in [LyricLine.text] (fractional): 0 before the first word, text length after the
     * last, and in between it moves through the current word in step with the music.
     * Null when the line has no word timing, so the caller keeps its even sweep.
     */
    fun charAt(line: LyricLine, positionMs: Long, lineEndMs: Long): Float? {
        if (!line.hasWords()) return null
        val s = line.wordStarts
        val c = line.wordChars
        val n = s.size
        val len = line.text.length
        if (positionMs < s[0]) return 0f
        var lo = 0
        var hi = n - 1
        while (lo < hi) { // the last word that has started
            val mid = (lo + hi + 1) ushr 1
            if (s[mid] <= positionMs) lo = mid else hi = mid - 1
        }
        val from = c[lo]
        val to = if (lo + 1 < n) c[lo + 1] else len
        val tEnd = when {
            lo + 1 < n -> s[lo + 1]
            line.wordsEndMs > s[lo] -> line.wordsEndMs
            else -> minOf(lineEndMs, s[lo] + LAST_WORD_MS).coerceAtLeast(s[lo] + 1)
        }
        val f = ((positionMs - s[lo]).toFloat() / (tEnd - s[lo]).coerceAtLeast(1)).coerceIn(0f, 1f)
        return from + f * (to - from)
    }
}
