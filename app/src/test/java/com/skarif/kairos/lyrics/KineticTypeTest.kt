package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KineticTypeTest {
    @Test fun wordTimesFollowTheTimedChunks() {
        // "Hello bright world": chunks at 0 ("Hello "), 6 ("bri"), 9 ("ght "), 13 ("world").
        val line = LyricLine(1000, "Hello bright world", 0, longArrayOf(1000, 1400, 1600, 2000), intArrayOf(0, 6, 9, 13), 2500)
        val w = KineticType.words(line, 5000)
        assertEquals(listOf("Hello", "bright", "world"), w.map { it.text })
        assertEquals(listOf(1000L, 1400L, 2000L), w.map { it.startMs })
        assertEquals(listOf(1400L, 2000L, 2500L), w.map { it.endMs })
    }

    @Test fun lineSyncedWordsAreSpreadEvenly() {
        val w = KineticType.words(LyricLine(0, "one two three four"), 2000)
        assertEquals(listOf(0L, 425L, 850L, 1275L), w.map { it.startMs })
        // A long held line still brings its words in at a steady pace.
        val slow = KineticType.words(LyricLine(0, "a b"), 60_000)
        assertEquals(KineticType.MAX_EVEN_STEP_MS, slow[1].startMs)
        assertTrue(KineticType.words(LyricLine(0, "   "), 1000).isEmpty())
    }

    @Test fun backwardsWordTimesAreClamped() {
        val line = LyricLine(0, "a b c", 0, longArrayOf(500, 300, 700), intArrayOf(0, 2, 4), -1)
        assertEquals(listOf(500L, 500L, 700L), KineticType.words(line, 3000).map { it.startMs })
    }

    @Test fun keyWordIsTheLongestLaterOnTies() {
        assertEquals(2, KineticType.keyWord(listOf("I", "feel", "alive", "now")))
        assertEquals(3, KineticType.keyWord(listOf("so", "long", "and", "gone")))
        assertEquals(-1, KineticType.keyWord(listOf("hold", "on")))
    }

    @Test fun placeWrapsAndGivesTheKeyWordItsOwnRow() {
        val widths = floatArrayOf(40f, 40f, 90f, 40f, 40f, 40f)
        val heights = floatArrayOf(10f, 10f, 30f, 10f, 10f, 10f)
        val p = KineticType.place(widths, heights, key = 2, maxWidth = 100f, gap = 10f, align = KineticType.Align.START, rtl = false)
        assertEquals(listOf(0, 0, 1, 2, 2, 3), p.rows.toList())
        assertEquals(listOf(0f, 50f, 0f, 0f, 50f, 0f), p.xs.toList())
        assertEquals(listOf(0f, 0f, 10f, 40f, 40f, 50f), p.ys.toList())
        assertEquals(60f, p.height)
    }

    @Test fun placeCentresAndMirrorsForRtl() {
        val p = KineticType.place(floatArrayOf(20f, 30f), floatArrayOf(10f, 10f), -1, 100f, 10f, align = KineticType.Align.CENTER, rtl = false)
        assertEquals(listOf(20f, 50f), p.xs.toList())
        val r = KineticType.place(floatArrayOf(20f, 30f), floatArrayOf(10f, 10f), -1, 100f, 10f, align = KineticType.Align.START, rtl = true)
        // First word on the right edge, the next to its left.
        assertEquals(listOf(80f, 40f), r.xs.toList())
        // End-aligned right-to-left lands on the left edge.
        val e = KineticType.place(floatArrayOf(20f, 30f), floatArrayOf(10f, 10f), -1, 100f, 10f, KineticType.Align.END, rtl = true)
        assertEquals(listOf(40f, 0f), e.xs.toList())
    }

    @Test fun swipeJumpsBetweenSungLines() {
        val lines = listOf(LyricLine(0, "one"), LyricLine(2000, ""), LyricLine(4000, "two"), LyricLine(6000, "three"))
        // Forward skips the break.
        assertEquals(4000L, KineticType.jumpTarget(lines, 0, 500, 1))
        assertEquals(null, KineticType.jumpTarget(lines, 3, 6500, 1))
        // Back: early in a line goes to the line before (past the break), late in it restarts it.
        assertEquals(0L, KineticType.jumpTarget(lines, 2, 4500, -1))
        assertEquals(4000L, KineticType.jumpTarget(lines, 2, 5800, -1))
        // In the intro there is nothing before.
        assertEquals(null, KineticType.jumpTarget(lines, -1, 0, -1))
    }

    @Test fun enterOvershootsThenLandsAndStillSkipsIt() {
        assertEquals(0f, KineticType.enter(-1, true))
        assertEquals(1f, KineticType.enter(KineticType.ENTER_MS, true), 1e-4f)
        assertTrue(KineticType.enter(KineticType.ENTER_MS * 3 / 4, true) > 1f)
        assertEquals(1f, KineticType.enter(0, false))
        assertEquals(0f, KineticType.exit(0, false))
        assertEquals(0f, KineticType.exit(KineticType.EXIT_MS, true))
    }
}
