package com.skarif.kairos.lyrics

/**
 * The bookkeeping behind tap-along timing in the lyrics editor, kept apart from the UI so it
 * can be tested: where each word of a line starts, and the word times a run of taps produces.
 */
object TapSync {
    /** Char offset where each word of [text] starts (words are split on whitespace). */
    fun wordStarts(text: String): IntArray {
        val out = ArrayList<Int>()
        var inWord = false
        for ((i, ch) in text.withIndex()) {
            val space = ch.isWhitespace()
            if (!space && !inWord) out.add(i)
            inWord = !space
        }
        return out.toIntArray()
    }

    /**
     * The line's word timing from one tap per word ([taps], in order) plus an optional end tap.
     * Taps that went backwards (a seek during the run) are lifted to the one before, so the times
     * never decrease. Null when there are no words or fewer taps than words.
     */
    fun wordTiming(text: String, taps: List<Long>, endTap: Long?): Timing? {
        val chars = wordStarts(text)
        if (chars.isEmpty() || taps.size < chars.size) return null
        val starts = LongArray(chars.size)
        var last = 0L
        for (i in chars.indices) {
            last = maxOf(last, taps[i].coerceAtLeast(0))
            starts[i] = last
        }
        val end = endTap?.let { maxOf(it, last) } ?: -1L
        return Timing(starts, chars, end)
    }

    class Timing(val starts: LongArray, val chars: IntArray, val endMs: Long)
}
