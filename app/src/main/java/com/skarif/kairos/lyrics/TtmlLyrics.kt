package com.skarif.kairos.lyrics

/**
 * TTML lyrics: the timed-text format lrc.red serves (`<p begin="00:00.500" end="00:03.200">line</p>`).
 *
 * Read with plain text matching, not an XML parser: the files are small, the shape is one
 * `<p>` per line, and this keeps the parser pure (testable on the JVM, no Android XML). A
 * `<p>` without a begin time is skipped, inner tags (`<span>`, `<br/>`) are stripped, and
 * XML entities are unescaped. Anything else in the document is ignored.
 */
object TtmlLyrics {
    data class Line(val timeMs: Long, val text: String)

    private val P = Regex("""<p\b[^>]*\bbegin="([^"]+)"[^>]*>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TAG = Regex("""<[^>]+>""")
    private val NUM_ENTITY = Regex("""&#(x?)([0-9a-fA-F]+);""")

    /** The timed lines, in document order (callers sort by time). Empty when there is nothing timed. */
    fun parse(ttml: String): List<Line> {
        val out = ArrayList<Line>()
        for (m in P.findAll(ttml)) {
            val t = parseTime(m.groupValues[1]) ?: continue
            val text = unescape(m.groupValues[2].replace(TAG, " ")).replace(Regex("""\s+"""), " ").trim()
            if (text.isNotEmpty()) out.add(Line(t, text))
        }
        return out
    }

    /** The lines as LRC text, so they flow through the same parser as every other source. */
    fun toLrc(lines: List<Line>): String = buildString {
        for (l in lines.sortedBy { it.timeMs }) {
            append('[').append(formatTime(l.timeMs)).append(']').append(l.text).append('\n')
        }
    }

    /** The lines without timing, for when plain text is wanted. */
    fun toPlain(lines: List<Line>): String = lines.sortedBy { it.timeMs }.joinToString("\n") { it.text }

    /** "00:01:02.500", "01:02.5", "12.5s", "12500ms" or bare seconds. Null when it does not parse. */
    fun parseTime(s: String): Long? {
        val t = s.trim()
        if (t.endsWith("ms")) return t.dropLast(2).toDoubleOrNull()?.toLong()
        if (t.endsWith("s") && !t.contains(':')) return t.dropLast(1).toDoubleOrNull()?.let { (it * 1000).toLong() }
        val parts = t.split(':')
        if (parts.size !in 2..3) return t.toDoubleOrNull()?.let { (it * 1000).toLong() }
        val secs = parts.last().toDoubleOrNull() ?: return null
        var ms = (secs * 1000).toLong()
        ms += (parts[parts.size - 2].toLongOrNull() ?: return null) * 60_000L
        if (parts.size == 3) ms += (parts[0].toLongOrNull() ?: return null) * 3_600_000L
        return ms
    }

    fun formatTime(ms: Long): String {
        val m = ms / 60_000
        val s = (ms % 60_000) / 1000
        val cs = (ms % 1000) / 10
        return "%d:%02d.%02d".format(m, s, cs)
    }

    private fun unescape(s: String): String {
        var out = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
        out = NUM_ENTITY.replace(out) { m ->
            val code = m.groupValues[2].toIntOrNull(if (m.groupValues[1] == "x") 16 else 10) ?: return@replace m.value
            runCatching { code.toChar().toString() }.getOrDefault(m.value)
        }
        return out
    }
}
