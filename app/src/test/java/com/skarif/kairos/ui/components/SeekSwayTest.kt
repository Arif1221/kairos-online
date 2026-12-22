package com.skarif.kairos.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The spring behind the playful seek bars. */
class SeekSwayTest {
    private val frame = 1 / 60f

    @Test fun followsTheDragThenSwingsBackAndSettles() {
        val s = SeekSway()
        repeat(20) { s.step(frame, 1.5f) }
        assertTrue("leans with the finger, was ${s.value}", s.value > 0.6f)
        val after = List(180) { s.step(frame, 0f); s.value }
        assertTrue("swings past the middle", after.min() < -0.05f)
        assertTrue("settles within 3 s", s.atRest)
    }

    @Test fun slowFramesAndJumpsStayInRange() {
        val s = SeekSway()
        repeat(400) { i ->
            s.step(if (i % 7 == 0) 2f else 0.04f, if (i % 2 == 0) 500f else -500f)
            assertTrue("was ${s.value}", s.value in -1.3f..1.3f)
        }
        repeat(300) { s.step(0.04f, 0f) }
        assertEquals(0f, s.value, 0.01f)
    }
}
