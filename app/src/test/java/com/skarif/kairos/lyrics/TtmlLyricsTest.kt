package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtmlLyricsTest {
    private val ttml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
        <p begin="00:00.500" end="00:03.200">First <span>line</span></p>
        <p begin="00:03.200" end="00:05.000">Second line &amp; more</p>
        <p begin="1.5s">Third</p>
        <p>No begin time, skipped</p>
        </div></body></tt>
    """.trimIndent()

    @Test fun timedLinesAreReadWithInnerTagsStripped() {
        val lines = TtmlLyrics.parse(ttml)
        assertEquals(3, lines.size)
        assertEquals(500L, lines[0].timeMs)
        assertEquals("First line", lines[0].text)
        assertEquals("Second line & more", lines[1].text)
        assertEquals(1500L, lines[2].timeMs)
    }

    @Test fun toLrcSortsByTime() {
        assertEquals("[0:00.50]First line\n[0:01.50]Third\n[0:03.20]Second line & more\n", TtmlLyrics.toLrc(TtmlLyrics.parse(ttml)))
    }

    @Test fun toPlainKeepsTheWordsInOrder() {
        assertEquals("First line\nThird\nSecond line & more", TtmlLyrics.toPlain(TtmlLyrics.parse(ttml)))
    }

    @Test fun parseTimeHandlesEveryShape() {
        assertEquals(62_500L, TtmlLyrics.parseTime("00:01:02.500"))
        assertEquals(62_500L, TtmlLyrics.parseTime("01:02.5"))
        assertEquals(12_500L, TtmlLyrics.parseTime("12.5s"))
        assertEquals(12_500L, TtmlLyrics.parseTime("12500ms"))
        assertEquals(90_000L, TtmlLyrics.parseTime("90"))
        assertEquals(null, TtmlLyrics.parseTime("not a time"))
    }

    @Test fun emptyTtmlGivesNoLines() {
        assertTrue(TtmlLyrics.parse("<tt><body></body></tt>").isEmpty())
    }
}
