package com.skarif.kairos.lyrics

/**
 * Writes lyrics back out as LRC text: the inverse of [LrcParser.parse], for the lyrics
 * editor. A line's singer tag ("v1:") and its word times come back out in the same places
 * they were read from, so saving without changing a line keeps its word-by-word timing
 * exactly; changing a line's words drops its word times (there is nothing true to keep),
 * while changing only its time moves them along.
 */
object LrcWriter {
    /** "[mm:ss.cc]", the same shape the parser reads. */
    fun formatTime(ms: Long): String {
        val m = ms / 60_000
        val s = (ms % 60_000) / 1000
        val cs = (ms % 1000) / 10
        return "%02d:%02d.%02d".format(m, s, cs)
    }

    fun toLrc(lyrics: Lyrics): String = buildString {
        for (line in lyrics.lines) {
            if (lyrics.synced) {
                append('[').append(formatTime(line.timeMs.coerceAtLeast(0))).append(']')
            }
            if (line.voice > 0) append("v${line.voice}: ")
            append(withWordTags(line))
            append('\n')
        }
    }

    private fun withWordTags(line: LyricLine): String {
        if (!line.hasWords()) return line.text
        val sb = StringBuilder()
        var at = 0
        for (i in line.wordStarts.indices) {
            val cut = line.wordChars[i].coerceIn(0, line.text.length)
            if (cut > at) sb.append(line.text, at, cut)
            sb.append('<').append(formatTime(line.wordStarts[i])).append('>')
            at = cut
        }
        sb.append(line.text, at, line.text.length)
        if (line.wordsEndMs >= 0) sb.append('<').append(formatTime(line.wordsEndMs)).append('>')
        return sb.toString()
    }
}
