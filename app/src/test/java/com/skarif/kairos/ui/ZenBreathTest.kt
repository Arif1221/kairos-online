package com.skarif.kairos.ui

import com.skarif.kairos.ui.screens.Breath
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenBreathTest {
    @Test fun theWordsFollowTheRhythm() {
        fun words(b: Breath, vararg t: Float) = t.map { b.at(it).first }
        assertEquals(listOf("Breathe in", "Breathe out", "Breathe out", "Breathe in"), words(Breath.CALM, 0f, 4f, 9.9f, 10f))
        assertEquals(listOf("Breathe in", "Hold", "Breathe out", "Hold", "Breathe in"), words(Breath.EVEN, 1f, 5f, 9f, 13f, 17f))
        assertEquals(listOf("Breathe in", "Hold", "Breathe out", "Breathe in"), words(Breath.SLEEP, 3.9f, 10.9f, 11f, 19f))
    }

    @Test fun theRingNeverJumps() {
        for (b in Breath.entries) {
            var last = b.at(0f).second
            for (i in 1..2000) {
                val now = b.at(i / 50f).second
                assertTrue("$b at ${i / 50f}: $last to $now", now in 0f..1f && abs(now - last) < 0.03f)
                last = now
            }
        }
    }
}
