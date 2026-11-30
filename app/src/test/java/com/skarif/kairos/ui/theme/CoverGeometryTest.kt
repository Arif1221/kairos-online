package com.skarif.kairos.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverGeometryTest {
    private fun inside(p: FloatArray) = p.all { it in -0.0001f..1.0001f }

    @Test fun squircleFillsTheSquareToItsEdges() {
        val p = CoverGeometry.squircle()
        assertTrue(inside(p))
        assertEquals(1f, p.filterIndexed { i, _ -> i % 2 == 0 }.max(), 0.001f)
        assertEquals(0f, p.filterIndexed { i, _ -> i % 2 == 0 }.min(), 0.001f)
        // Squarer than a circle: on the diagonal the circle reaches 0.707 (x + y - 1), the squircle 0.841.
        var best = 0f
        for (i in p.indices step 2) best = maxOf(best, p[i] + p[i + 1] - 1f)
        assertEquals(0.841f, best, 0.01f)
    }

    @Test fun cookieStaysInsideAndHasItsLobes() {
        val p = CoverGeometry.cookie(lobes = 9, depth = 0.05f, points = 270)
        assertTrue(inside(p))
        var peaks = 0
        val r = FloatArray(270) { val dx = p[2 * it] - 0.5f; val dy = p[2 * it + 1] - 0.5f; kotlin.math.sqrt(dx * dx + dy * dy) }
        for (i in r.indices) if (r[i] > r[(i + 269) % 270] && r[i] >= r[(i + 1) % 270]) peaks++
        assertEquals(9, peaks)
    }

    @Test fun depthZeroIsACircle() {
        val p = CoverGeometry.cookie(depth = 0f)
        for (i in p.indices step 2) {
            val dx = p[i] - 0.5f; val dy = p[i + 1] - 0.5f
            assertEquals(0.5f, kotlin.math.sqrt(dx * dx + dy * dy), 0.0005f)
        }
    }

    @Test fun pointCountIsAsAsked() {
        assertEquals(320, CoverGeometry.squircle(160).size)
        assertEquals(540, CoverGeometry.cookie(points = 270).size)
    }
}
