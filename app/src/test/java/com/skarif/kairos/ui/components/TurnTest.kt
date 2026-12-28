package com.skarif.kairos.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnTest {
    /** Frames of a screen of [hz] in one second in which something moves, with two clocks asking in each. */
    private fun moved(hz: Int, from: Long) = (0 until hz).count { i ->
        val t = from + i * 1_000_000_000L / hz
        val a = Turn.due(t); val b = Turn.due(t)
        assertEquals("both or neither", a, b)
        a
    }

    @Test fun theyMoveInTheSameFramesSixtyTimesASecond() {
        assertEquals(60, moved(120, 1_000_000_000_000L))
        assertEquals(60, moved(60, 2_000_000_000_000L))
        assertEquals(90, moved(90, 3_000_000_000_000L))
    }

    @Test fun theOthersFollowTheBeat() {
        val t = 4_000_000_000_000L
        assertTrue(Turn.due(t))
        Turn.take(t + 8_333_333)
        assertTrue(!Turn.due(t + 16_666_666))
        assertTrue(Turn.due(t + 25_000_000))
    }
}
