package com.skarif.kairos.ui.screens

import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class KineticVideoTest {
    private val lyrics = Lyrics(true, listOf(LyricLine(1_000, "one"), LyricLine(5_000, "two"), LyricLine(60_000, "three")), "t")

    @Test fun windowStartsJustBeforeTheFirstLineAndEndsAfterTheLast() {
        assertEquals(500L..5_700L, KineticVideo.window(lyrics, 0, 0))
    }

    @Test fun windowIsCappedForStories() {
        val w = KineticVideo.window(lyrics, 0, 1)
        assertEquals(500L + KineticVideo.MAX_MS, w.last)
    }

    @Test fun fadeSilencesTheEdgesAndKeepsTheMiddle() {
        val rate = 1000
        val pcm = ByteBuffer.allocate(rate * 4 * 2).order(ByteOrder.LITTLE_ENDIAN) // 4 s mono
        for (i in 0 until rate * 4) pcm.putShort(i * 2, 10_000)
        KineticVideo.fade(pcm, rate, 1)
        assertEquals(0, pcm.getShort(0).toInt())
        assertEquals(0, pcm.getShort((rate * 4 - 1) * 2).toInt())
        assertEquals(10_000, pcm.getShort(rate * 2 * 2).toInt())
    }
}
