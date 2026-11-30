package com.skarif.kairos.lyrics

/**
 * Reads the part of an LRC line after its [mm:ss.xx] stamp: the text, who sings ("v1:"), and, in
 * enhanced LRC, the start of every word ("<mm:ss.xx>Hello <mm:ss.xx>world <mm:ss.xx>").
 *
 * The text it returns is exactly what the old parser returned (tags removed, trimmed, singer tag
 * removed), so lines without word tags behave as before. Word timing is only kept when it makes
 * sense: starts that go backwards mean a broken file, and then the line is simply not word-timed.
 */
object WordTags {
    private val TAG = Regex("<(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?>")
    private val VOICE = Regex("^v(\\d{1,2}):\\s*")

    class Parsed internal constructor(
        val text: String,
        val voice: Int,
        private val starts: LongArray?,
        private val chars: IntArray?,
        private val endMs: Long,
    ) {
        /** The line at [timeMs]; its word times move by [deltaMs] (a repeated line has the same words, later). */
        fun toLine(timeMs: Long, deltaMs: Long): LyricLine {
            val s = starts ?: return LyricLine(timeMs, text, voice, null, null, -1)
            val ws = LongArray(s.size) { (s[it] + deltaMs).coerceAtLeast(0) }
            return LyricLine(timeMs, text, voice, ws, chars!!.copyOf(), if (endMs < 0) -1 else (endMs + deltaMs).coerceAtLeast(0))
        }
    }

    @JvmStatic
    fun parse(body: String): Parsed {
        val sb = StringBuilder()
        val times = ArrayList<Long>()
        val offs = ArrayList<Int>()
        var last = 0
        for (m in TAG.findAll(body)) {
            sb.append(body, last, m.range.first)
            times.add(toMs(m))
            offs.add(sb.length)
            last = m.range.last + 1
        }
        sb.append(body, last, body.length)

        // Same as the old order: tags out, trim (Java's trim: anything up to a space), then the singer tag.
        val raw = sb.toString()
        var a = 0
        var b = raw.length
        while (a < b && raw[a] <= ' ') a++
        while (b > a && raw[b - 1] <= ' ') b--
        val trimmed = raw.substring(a, b)
        val v = VOICE.find(trimmed)
        val cut = v?.value?.length ?: 0
        val text = trimmed.substring(cut)
        val voice = v?.groupValues?.get(1)?.toIntOrNull() ?: 0

        if (text.isEmpty() || times.isEmpty()) return Parsed(text, voice, null, null, -1)

        val starts = ArrayList<Long>()
        val chars = ArrayList<Int>()
        var endMs = -1L
        for (i in times.indices) {
            val from = (offs[i] - a - cut).coerceIn(0, text.length)
            val to = if (i + 1 < times.size) (offs[i + 1] - a - cut).coerceIn(0, text.length) else text.length
            if (text.substring(from, to).isBlank()) {
                if (i == times.lastIndex) endMs = times[i] // a closing tag: when the last word ends
                continue // otherwise an empty word: nothing to time
            }
            starts.add(times[i]); chars.add(from)
        }
        if (starts.isEmpty()) return Parsed(text, voice, null, null, -1)
        for (i in 1 until starts.size) if (starts[i] < starts[i - 1]) return Parsed(text, voice, null, null, -1)
        if (endMs in 0 until starts.last()) endMs = -1
        return Parsed(text, voice, starts.toLongArray(), chars.toIntArray(), endMs)
    }

    private fun toMs(m: MatchResult): Long {
        var ms = m.groupValues[1].toLong() * 60_000L + m.groupValues[2].toLong() * 1000L
        val frac = m.groupValues[3]
        if (frac.isNotEmpty()) {
            var f = frac.toInt()
            if (frac.length == 1) f *= 100 else if (frac.length == 2) f *= 10
            ms += f
        }
        return ms
    }
}
