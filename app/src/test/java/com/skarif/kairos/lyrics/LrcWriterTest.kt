package com.skarif.kairos.lyrics

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class LrcWriterTest {
    @Test fun wordTimedLinesRoundTrip() {
        val lrc = "[00:10.00]<00:10.00>Hello <00:10.50>big <00:11.00>world<00:11.60>\n[00:12.00]v2: Plain line\n"
        val parsed = LrcParser.parse(lrc, "t")
        val again = LrcParser.parse(LrcWriter.toLrc(parsed), "t")
        assertEquals(parsed.lines.size, again.lines.size)
        for (i in parsed.lines.indices) {
            assertEquals(parsed.lines[i].timeMs, again.lines[i].timeMs)
            assertEquals(parsed.lines[i].text, again.lines[i].text)
            assertEquals(parsed.lines[i].voice, again.lines[i].voice)
            assertEquals(parsed.lines[i].wordsEndMs, again.lines[i].wordsEndMs)
            if (parsed.lines[i].wordStarts == null) assertEquals(null, again.lines[i].wordStarts)
            else assertArrayEquals(parsed.lines[i].wordStarts, again.lines[i].wordStarts)
        }
    }

    @Test fun plainLyricsComeBackAsPlainText() {
        val lyrics = LrcParser.parse("First line\nSecond line\n", "t")
        assertEquals("First line\nSecond line\n", LrcWriter.toLrc(lyrics))
    }

    @Test fun formatTimeMatchesTheParser() {
        assertEquals("01:01.50", LrcWriter.formatTime(61_500))
        assertEquals("00:00.00", LrcWriter.formatTime(0))
    }

    @Test fun changingOnlyTheTimeKeepsTheWordTimes() {
        val line = LrcParser.parse("[00:10.00]<00:10.00>Hello <00:10.50>world<00:11.00>", "t").lines[0]
        val moved = line.moved(20_000, 10_000)
        val written = LrcWriter.toLrc(Lyrics(true, listOf(moved), "t"))
        val back = LrcParser.parse(written, "t").lines[0]
        assertEquals(20_000L, back.timeMs)
        assertArrayEquals(longArrayOf(20_000, 20_500), back.wordStarts)
        assertEquals(21_000L, back.wordsEndMs)
    }
}
