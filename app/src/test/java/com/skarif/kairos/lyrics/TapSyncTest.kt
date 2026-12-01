package com.skarif.kairos.lyrics

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapSyncTest {
    @Test fun wordsStartAfterAnyWhitespace() {
        assertArrayEquals(intArrayOf(0, 5, 10), TapSync.wordStarts("Take my   hand"))
        assertArrayEquals(intArrayOf(1, 6), TapSync.wordStarts(" Take my "))
        assertArrayEquals(intArrayOf(), TapSync.wordStarts("   "))
    }

    @Test fun tapsBecomeWordTimesThatNeverGoBack() {
        val t = TapSync.wordTiming("a b c", listOf(1000, 900, 1500), 2000)!!
        assertArrayEquals(longArrayOf(1000, 1000, 1500), t.starts)
        assertArrayEquals(intArrayOf(0, 2, 4), t.chars)
        assertEquals(2000, t.endMs)
    }

    @Test fun tooFewTapsGiveNothing() {
        assertNull(TapSync.wordTiming("a b c", listOf(1, 2), null))
    }

    @Test fun tappedLineWritesEnhancedLrc() {
        val t = TapSync.wordTiming("hi there", listOf(1000, 1500), 2000)!!
        val line = LyricLine(1000, "hi there", 0, t.starts, t.chars, t.endMs)
        assertEquals("[00:01.00]<00:01.00>hi <00:01.50>there<00:02.00>\n", LrcWriter.toLrc(Lyrics(true, listOf(line), Lyrics.SOURCE_EDITED)))
    }
}
