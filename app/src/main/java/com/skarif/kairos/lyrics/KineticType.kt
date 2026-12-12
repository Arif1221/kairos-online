package com.skarif.kairos.lyrics

/**
 * The timing and layout behind the kinetic ("lyric video") lyrics mode: which word comes in when,
 * which word is the line's key word, and where each word sits in the stacked block. Pure, so it is tested;
 * the lyrics screen measures the words and draws them.
 */
object KineticType {
    /** One word on screen: its text, where it starts in the line, and when it is sung. */
    class Word(val text: String, val char: Int, val startMs: Long, val endMs: Long)

    /** A line-synced word never takes longer than this to arrive, so a held line doesn't trickle in. */
    const val MAX_EVEN_STEP_MS = 600L

    /** How long a word takes to pop in. */
    const val ENTER_MS = 280L

    /** How long the previous line takes to leave. */
    const val EXIT_MS = 240L

    private val WORD = Regex("\\S+")

    /**
     * The line split at spaces, each word timed. With word times, a word starts with the timed chunk
     * its first letter belongs to. Without them the words are spread evenly over the line's time.
     */
    fun words(line: LyricLine, lineEndMs: Long): List<Word> {
        val found = WORD.findAll(line.text).toList()
        if (found.isEmpty()) return emptyList()
        val n = found.size
        val starts = LongArray(n)
        if (line.hasWords()) {
            val s = line.wordStarts
            val c = line.wordChars
            for (i in 0 until n) {
                var k = 0
                while (k + 1 < c.size && c[k + 1] <= found[i].range.first) k++
                starts[i] = s[k]
            }
        } else {
            val span = (lineEndMs - line.timeMs).coerceAtLeast(1)
            val step = minOf(span * 85 / 100 / n, MAX_EVEN_STEP_MS)
            for (i in 0 until n) starts[i] = line.timeMs + i * step
        }
        // Word times can repeat or go backwards in hand-made files: never let a word come before the one ahead of it.
        for (i in 1 until n) if (starts[i] < starts[i - 1]) starts[i] = starts[i - 1]
        val last = starts[n - 1]
        val lastEnd = when {
            line.hasWords() && line.wordsEndMs > last -> line.wordsEndMs
            else -> minOf(lineEndMs, last + WordFill.LAST_WORD_MS).coerceAtLeast(last + 1)
        }
        return List(n) { i ->
            Word(found[i].value, found[i].range.first, starts[i], if (i + 1 < n) maxOf(starts[i + 1], starts[i] + 1) else lastEnd)
        }
    }

    /** The word to set biggest: the longest one (letters only), the later one on a tie, as the hook usually lands last. */
    fun keyWord(words: List<String>): Int {
        var best = -1
        var bestLen = 0
        for (i in words.indices) {
            val len = words[i].count { it.isLetterOrDigit() }
            if (len >= bestLen && len > 0) { best = i; bestLen = len }
        }
        // A one- or two-word line has no stand-out word: set it all the same.
        return if (words.size < 3) -1 else best
    }

    /** Short filler words ("a", "the", "of") are set small, as lyric edits do. */
    fun isSmall(word: String): Boolean = word.count { it.isLetterOrDigit() } in 1..3

    enum class Align { START, CENTER, END }

    /** Where the words sit: [xs]/[ys] are each word's top-left, [rows] the row each word is on. */
    class Placement(val xs: FloatArray, val ys: FloatArray, val rows: IntArray, val width: Float, val height: Float)

    /**
     * Words in rows, filled greedily up to [maxWidth], the [key] word on a row of its own. Rows are
     * stacked tight, each as tall as its tallest word and set on a shared baseline (bottom aligned).
     * Rows sit at the reading side's start, the centre or the end ([rtl] mirrors everything).
     */
    fun place(widths: FloatArray, heights: FloatArray, key: Int, maxWidth: Float, gap: Float, align: Align, rtl: Boolean): Placement {
        val n = widths.size
        val rows = IntArray(n)
        var row = 0
        var x = 0f
        for (i in 0 until n) {
            val breakBefore = i > 0 && (i == key || i - 1 == key || x + gap + widths[i] > maxWidth)
            if (breakBefore) { row++; x = 0f }
            rows[i] = row
            x += (if (x > 0f) gap else 0f) + widths[i]
        }
        val rowCount = if (n == 0) 0 else row + 1
        val rowW = FloatArray(rowCount)
        val rowH = FloatArray(rowCount)
        for (i in 0 until n) {
            val r = rows[i]
            rowW[r] += (if (rowW[r] > 0f) gap else 0f) + widths[i]
            rowH[r] = maxOf(rowH[r], heights[i])
        }
        val rowTop = FloatArray(rowCount)
        for (r in 1 until rowCount) rowTop[r] = rowTop[r - 1] + rowH[r - 1]
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        val cursor = FloatArray(rowCount)
        for (i in 0 until n) {
            val r = rows[i]
            val lead = when (align) {
                Align.START -> 0f
                Align.CENTER -> (maxWidth - rowW[r]) / 2f
                Align.END -> maxWidth - rowW[r]
            }
            val left = lead + cursor[r]
            cursor[r] += widths[i] + gap
            xs[i] = if (rtl) maxWidth - left - widths[i] else left
            ys[i] = rowTop[r] + rowH[r] - heights[i]
        }
        val height = if (rowCount == 0) 0f else rowTop[rowCount - 1] + rowH[rowCount - 1]
        return Placement(xs, ys, rows, maxWidth, height)
    }

    /** 0 before the word, 1 once it has landed, a little over 1 on the way (it overshoots, then settles). */
    fun enter(elapsedMs: Long, motion: Boolean): Float {
        if (elapsedMs < 0) return 0f
        if (!motion) return 1f
        val t = (elapsedMs.toFloat() / ENTER_MS).coerceAtMost(1f)
        // Back-out easing: quick arrival with a small overshoot.
        val c = 1.7f
        val u = t - 1f
        return 1f + (c + 1f) * u * u * u + c * u * u
    }

    /**
     * Where a sideways swipe takes the song: forward, the next sung line; back, the start of this line when
     * more than 1.5 s of it has played, otherwise the sung line before. Null when there is nowhere to go.
     */
    fun jumpTarget(lines: List<LyricLine>, current: Int, positionMs: Long, dir: Int): Long? {
        fun sung(i: Int) = lines[i].text.isNotBlank()
        if (dir > 0) return (current + 1 until lines.size).firstOrNull(::sung)?.let { lines[it].timeMs }
        if (current in lines.indices && sung(current) && positionMs - lines[current].timeMs > 1500) return lines[current].timeMs
        return (minOf(current, lines.size) - 1 downTo 0).firstOrNull(::sung)?.let { lines[it].timeMs }
    }

    /** 1 while the old line is still there, falling to 0 as it leaves; [motion] off cuts at once. */
    fun exit(elapsedMs: Long, motion: Boolean): Float {
        if (elapsedMs < 0) return 1f
        if (!motion) return 0f
        val t = (elapsedMs.toFloat() / EXIT_MS).coerceIn(0f, 1f)
        return 1f - t * t
    }
}
