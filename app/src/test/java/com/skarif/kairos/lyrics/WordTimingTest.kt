package com.skarif.kairos.lyrics

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordTimingTest {
    private fun line(lrc: String, i: Int = 0) = LrcParser.parse(lrc, "t").lines[i]

    @Test fun wordTimesAndCharPositionsAreKept() {
        val l = line("[00:10.00]<00:10.00>Hello <00:10.50>big <00:11.00>world<00:11.60>")
        assertEquals("Hello big world", l.text)
        assertArrayEquals(longArrayOf(10_000, 10_500, 11_000), l.wordStarts)
        assertArrayEquals(intArrayOf(0, 6, 10), l.wordChars)
        assertEquals(11_600L, l.wordsEndMs) // the closing tag says when the last word ends
    }

    @Test fun aLineWithoutWordTagsHasNoWords() {
        val l = line("[00:10.00]Hello world")
        assertFalse(l.hasWords()); assertNull(l.wordStarts); assertEquals(-1L, l.wordsEndMs)
    }

    @Test fun singerTagIsReadAndStillRemovedFromTheText() {
        assertEquals(2, line("[00:01.00]v2: Hi there").voice)
        assertEquals("Hi there", line("[00:01.00]v2: Hi there").text)
        assertEquals(1, line("[00:01.00]<00:01.00>v1: <00:01.20>Hi").voice)
        assertEquals("Hi", line("[00:01.00]<00:01.00>v1: <00:01.20>Hi").text)
        assertEquals(0, line("[00:01.00]Hi").voice)
    }

    @Test fun wordsStillPointAtTheirWordAfterTheSingerTagIsCut() {
        val l = line("[00:01.00]v1: <00:01.00>One <00:01.50>two")
        assertEquals("One two", l.text)
        assertArrayEquals(intArrayOf(0, 4), l.wordChars)
    }

    @Test fun offsetMovesWordsWithTheLine() {
        val l = line("[offset:+500]\n[00:10.00]<00:10.00>A <00:10.40>b")
        assertEquals(9_500L, l.timeMs)
        assertArrayEquals(longArrayOf(9_500, 9_900), l.wordStarts)
    }

    @Test fun aRepeatedLineKeepsItsWordsRelativeToEachStamp() {
        val lines = LrcParser.parse("[00:10.00][00:30.00]<00:10.00>La <00:10.50>la", "t").lines
        assertEquals(2, lines.size)
        assertArrayEquals(longArrayOf(10_000, 10_500), lines[0].wordStarts)
        assertArrayEquals(longArrayOf(30_000, 30_500), lines[1].wordStarts)
    }

    @Test fun wordsThatGoBackwardsAreDroppedButTheLineIsKept() {
        val l = line("[00:10.00]<00:10.50>Late <00:10.00>early")
        assertEquals("Late early", l.text); assertFalse(l.hasWords())
    }

    @Test fun duetIsOnlyTrueWithTwoDifferentSingers() {
        assertFalse(LrcParser.parse("[00:01.00]v1: a\n[00:02.00]v1: b", "t").duet)
        assertTrue(LrcParser.parse("[00:01.00]v1: a\n[00:02.00]v2: b", "t").duet)
        assertFalse(LrcParser.parse("[00:01.00]a\n[00:02.00]b", "t").duet)
    }

    @Test fun backgroundVocalsAreTheBracketedLines() {
        assertTrue(LyricLine(0, "(oh oh)").isBackground())
        assertFalse(LyricLine(0, "(a) b").isBackground())
        assertFalse(LyricLine(0, "()").isBackground())
    }

    // --- WordFill ---

    private val sung = line("[00:10.00]<00:10.00>Hello <00:11.00>world<00:12.00>")

    @Test fun fillIsZeroBeforeTheFirstWordAndFullAfterTheLast() {
        assertEquals(0f, WordFill.charAt(sung, 9_000, 15_000)!!, 0f)
        assertEquals(sung.text.length.toFloat(), WordFill.charAt(sung, 12_500, 15_000)!!, 0f)
    }

    @Test fun fillMovesThroughTheCurrentWordAtTheRightPace() {
        // Half way through "Hello" (chars 0..6) is char 3; half way through "world" (6..11) is 8.5.
        assertEquals(3f, WordFill.charAt(sung, 10_500, 15_000)!!, 0.01f)
        assertEquals(8.5f, WordFill.charAt(sung, 11_500, 15_000)!!, 0.01f)
    }

    @Test fun fillDoesNotStretchOverTheGapAfterTheLastWord() {
        // The closing tag says singing ends at 12.0 s though the next line is at 20 s: full by then.
        assertEquals(sung.text.length.toFloat(), WordFill.charAt(sung, 12_000, 20_000)!!, 0f)
    }

    @Test fun lastWordWithNoClosingTagGetsAShortFixedTime() {
        val l = line("[00:10.00]<00:10.00>Hello <00:11.00>world")
        assertEquals(l.text.length.toFloat(), WordFill.charAt(l, 11_000 + WordFill.LAST_WORD_MS, 30_000)!!, 0f)
        // ...or until the line ends, if that is sooner.
        assertEquals(l.text.length.toFloat(), WordFill.charAt(l, 11_300, 11_300)!!, 0.5f)
    }

    @Test fun evenSweepLastsAboutAsLongAsSingingTheLine() {
        // 18 letters before a 30 s instrumental: full after 1.62 s, not 30 s.
        assertEquals(11_620L, WordFill.evenEndMs("twenty letters right", 10_000, 40_000))
        // A short line still gets the shortest sweep, and never runs past the next line.
        assertEquals(10_000L + WordFill.MIN_SWEEP_MS, WordFill.evenEndMs("oh", 10_000, 40_000))
        assertEquals(10_900L, WordFill.evenEndMs("twenty letters right", 10_000, 10_900))
    }

    @Test fun noWordsMeansNull() {
        assertNull(WordFill.charAt(line("[00:10.00]plain"), 10_500, 12_000))
        assertNotNull(WordFill.charAt(sung, 10_500, 12_000))
    }
}
