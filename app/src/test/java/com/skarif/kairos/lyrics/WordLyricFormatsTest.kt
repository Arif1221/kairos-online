package com.skarif.kairos.lyrics

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordLyricFormatsTest {
    private fun parsed(lrc: String) = LrcParser.parse(lrc, "t")

    // --- NetEase yrc ---
    private val yrc = """
        {"t":0,"c":[{"tx":"作词: ","li":"x"}]}
        [12340,3450](12340,300,0)Hel(12640,200,0)lo (12900,500,0)big (13400,1000,0)world
        [20000,1000](20000,400,0)(oh (20400,600,0)oh)
    """.trimIndent()

    @Test fun yrcBecomesEnhancedLrcTheParserReadsWordByWord() {
        val lyrics = parsed(YrcFormat.toEnhancedLrc(yrc)!!)
        assertTrue(lyrics.synced)
        assertEquals(2, lyrics.lines.size) // the JSON credit line is skipped
        val l = lyrics.lines[0]
        assertEquals("Hello big world", l.text)
        assertEquals(12_340L, l.timeMs)
        assertArrayEquals(longArrayOf(12_340, 12_640, 12_900, 13_400), l.wordStarts)
        assertArrayEquals(intArrayOf(0, 3, 6, 10), l.wordChars) // "Hel" | "lo " | "big " | "world"
        assertEquals(14_400L, l.wordsEndMs)
    }

    @Test fun parenthesesInTheWordsAreNotMistakenForTimingTags() {
        val l = parsed(YrcFormat.toEnhancedLrc(yrc)!!).lines[1]
        assertEquals("(oh oh)", l.text)
        assertTrue(l.isBackground())
        assertEquals(2, l.wordStarts.size)
    }

    @Test fun yrcWithNothingTimedIsNull() {
        assertNull(YrcFormat.toEnhancedLrc("{\"t\":0}\nplain words"))
        assertNull(YrcFormat.toEnhancedLrc(""))
    }

    @Test fun aYrcLineWithoutWordTagsKeepsItsText() {
        val lyrics = parsed(YrcFormat.toEnhancedLrc("[1000,500]just text")!!)
        assertEquals("just text", lyrics.lines[0].text)
        assertFalse(lyrics.lines[0].hasWords())
    }

    // --- Kugou krc ---
    private val krc = """
        [id:${'$'}00000000]
        [ar:Someone]
        [offset:0]
        [3500,2200]<0,300,0>Hel<300,200,0>lo <500,700,0>world
        [8000,1000]<0,500,0>La <500,500,0>la
    """.trimIndent()

    @Test fun krcWordStartsAreCountedFromTheLine() {
        val lyrics = parsed(KrcFormat.toEnhancedLrc(krc)!!)
        assertEquals(2, lyrics.lines.size)
        val l = lyrics.lines[0]
        assertEquals("Hello world", l.text)
        assertArrayEquals(longArrayOf(3_500, 3_800, 4_000), l.wordStarts)
        assertEquals(4_700L, l.wordsEndMs)
        assertArrayEquals(longArrayOf(8_000, 8_500), lyrics.lines[1].wordStarts)
    }

    @Test fun krcEncryptsAndDecryptsBothWays() {
        val blob = KrcFormat.encrypt(krc)
        assertEquals("krc1", String(blob, 0, 4))
        assertEquals(krc, KrcFormat.decrypt(blob))
    }

    @Test fun anythingThatIsNotAKrcBlobIsNull() {
        assertNull(KrcFormat.decrypt(ByteArray(0)))
        assertNull(KrcFormat.decrypt("krc1".toByteArray()))
        assertNull(KrcFormat.decrypt(ByteArray(200) { (it * 7).toByte() }))
    }

    @Test fun nonLatinTextSurvivesTheRoundTrip() {
        val text = "[0,1000]<0,500,0>你<500,500,0>好"
        assertEquals("你好", parsed(KrcFormat.toEnhancedLrc(KrcFormat.decrypt(KrcFormat.encrypt(text))!!)!!).lines[0].text)
    }

    // --- shared ---
    @Test fun stampsAreTwoDigitMinutesAndThreeDigitMillis() {
        assertEquals("00:00.000", EnhancedLrc.stamp(0))
        assertEquals("03:25.007", EnhancedLrc.stamp(205_007))
        assertEquals("00:00.000", EnhancedLrc.stamp(-5))
    }

    @Test fun wordsThatGoBackwardsAreLiftedSoTheLineStaysWordTimed() {
        val l = parsed(EnhancedLrc.line(1000, listOf(EnhancedLrc.Word(1000, "A "), EnhancedLrc.Word(900, "b")), 2000)).lines[0]
        assertTrue(l.hasWords())
        assertArrayEquals(longArrayOf(1000, 1000), l.wordStarts)
    }

    @Test fun stripWordsLeavesPlainLineTiming() {
        val enhanced = "[00:12.340]<00:12.340>Hel<00:12.640>lo<00:13.000>\n[00:20.000]<00:20.000>Bye"
        val stripped = EnhancedLrc.stripWords(enhanced)
        assertEquals("[00:12.340]Hello\n[00:20.000]Bye", stripped)
        val lines = parsed(stripped).lines
        assertEquals(listOf("Hello", "Bye"), lines.map { it.text })
        assertTrue(lines.none { it.hasWords() })
    }

    @Test fun stripWordsLeavesOrdinaryLrcAlone() {
        val lrc = "[00:01.00]no tags here"
        assertEquals(lrc, EnhancedLrc.stripWords(lrc))
    }

    @Test fun isWordLevelNeedsMostLinesTimed() {
        val timed = "[00:01.000]<00:01.000>a<00:02.000>"
        val bare = "[00:03.000]b"
        assertTrue(EnhancedLrc.isWordLevel("$timed\n$timed"))
        assertTrue(EnhancedLrc.isWordLevel("$timed\n$bare")) // exactly half
        assertFalse(EnhancedLrc.isWordLevel("$timed\n$bare\n$bare"))
        assertFalse(EnhancedLrc.isWordLevel("$bare\n$bare"))
        assertNotNull(EnhancedLrc.stamp(1))
    }

    @Test fun wordFillFollowsARealNetEaseLine() {
        val l = parsed(YrcFormat.toEnhancedLrc(yrc)!!).lines[0]
        assertEquals(0f, WordFill.charAt(l, 12_000, 20_000)!!, 0.001f)
        assertEquals(3f, WordFill.charAt(l, 12_640, 20_000)!!, 0.001f) // "Hel" is done, "lo " starts
        assertEquals(l.text.length.toFloat(), WordFill.charAt(l, 15_000, 20_000)!!, 0.001f)
    }
}
