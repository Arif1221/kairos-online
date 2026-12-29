package com.skarif.kairos.ui.screens

import androidx.compose.runtime.derivedStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The glide of the lyrics to the next line. */
class CascadeTest {
    /** A line drawn before the wave's first tick must still follow it: sung lines stood still and the next one slid over them. */
    @Test fun aLineDrawnBeforeTheFirstTickStillMoves() {
        val cascade = Cascade()
        cascade.add(300f, 2)
        val line = derivedStateOf { cascade.offsetFor(1) } // redone only when something it read changes, like a layer
        assertEquals(300f, line.value, 0f)
        cascade.tick(1_000_000_000L)
        cascade.tick(1_400_000_000L)
        assertTrue("still at ${line.value}", line.value < 100f)
    }

    /** At every moment of two overlapping waves, each line is at least as far down as the one above it. */
    @Test fun linesNeverCloseUp() {
        for (d in listOf(300f, -300f)) {
            val cascade = Cascade()
            cascade.add(d, 3); cascade.tick(1L)
            for (f in 1..60) {
                if (f == 12) cascade.add(d, if (d > 0) 4 else 2)
                cascade.tick(f * 16_000_000L)
                val at = (0..14).map(cascade::offsetFor)
                assertTrue("frame $f: $at", at.zipWithNext().all { (a, b) -> b >= a - 0.01f })
            }
        }
    }
}
