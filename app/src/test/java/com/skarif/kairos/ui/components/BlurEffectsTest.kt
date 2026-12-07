package com.skarif.kairos.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurEffectsTest {
    private val side = 64
    private fun grey(v: Int) = IntArray(side * side) { (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
    private fun red(p: Int) = (p shr 16) and 255

    @Test
    fun fractalLightsEachFluteLeftEdgeAndShadesItsRight() {
        val out = BlurEffects.fractal(grey(128), side, strips = 4)
        val w = side / 4
        assertTrue(red(out[0]) > 128) // a lit rim
        assertTrue(red(out[w - 1]) < 128) // a shaded far side
        assertTrue(red(out[w]) > 128) // the next flute starts lit again
        assertEquals(out.size, side * side)
        assertTrue(out.all { it ushr 24 == 0xFF }) // stays opaque
    }

    @Test
    fun smokeCrushesDarksAndKeepsBrights() {
        assertTrue(red(BlurEffects.smoke(grey(60), side, dark = true)[100]) < 60)
        assertTrue(red(BlurEffects.smoke(grey(230), side, dark = true)[100]) >= 230)
    }

    @Test
    fun frostedOnlyAddsSmallSpecks() {
        val out = BlurEffects.frosted(grey(128), side, amount = 9)
        assertTrue(out.all { kotlin.math.abs(red(it) - 128) <= 9 })
        assertTrue(out.distinct().size > 1)
    }

    @Test
    fun softGlowsTowardTheWideBlurAndNeverDarkensAMidTone() {
        val out = BlurEffects.soft(grey(100), grey(200), glow = 0.2f)
        assertTrue(red(out[0]) > 100) // pulled toward the brighter wide blur
        assertTrue(red(BlurEffects.soft(grey(128), grey(128), glow = 0f)[0]) in 126..130) // flat stays flat
    }
}
