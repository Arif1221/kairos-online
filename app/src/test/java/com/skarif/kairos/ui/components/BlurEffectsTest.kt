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
    fun glassBendsShadesAndGlintsButStaysCalmEnoughForText() {
        val n = 64
        val half = IntArray(n * n) { if (it % n < n / 2) 0xFF404040.toInt() else 0xFFC0C0C0.toInt() }
        for (glass in listOf(BlurEffects.frostedGlass, BlurEffects.texturedGlass, BlurEffects.rainGlass)) {
            val flat = BlurEffects.behind(glass, IntArray(n * n) { 0xFF808080.toInt() }, n, 1200).map { red(it) }
            assertTrue(flat.distinct().size > 10) // a surface shows even over one plain colour
            assertTrue(flat.average() in 122.0..140.0) // without making the page darker or milky
            assertTrue(flat.count { it !in 98..158 } < flat.size / 20) // strong marks are rare
            val seen = BlurEffects.behind(glass, half, n, 1200)
            assertTrue((0 until 1200).map { y -> red(seen[y * 1200 + 600]) }.let { it.max() - it.min() } > 30) // the edge is no longer straight
        }
    }

    @Test
    fun softGlowsTowardTheWideBlurAndNeverDarkensAMidTone() {
        val out = BlurEffects.soft(grey(100), grey(200), glow = 0.2f)
        assertTrue(red(out[0]) > 100) // pulled toward the brighter wide blur
        assertTrue(red(BlurEffects.soft(grey(128), grey(128), glow = 0f)[0]) in 126..130) // flat stays flat
    }

    @Test
    fun lightThemeKeepsShapesAndColourWithoutGrey() {
        fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        val plain = BlurEffects.cast(IntArray(100) { rgb(it, it, it) })
        fun g(v: Int) = red(BlurEffects.light(rgb(v, v, v), plain))
        assertTrue(g(0) >= 140 && g(255) == 255) // light enough for dark text
        assertTrue((1..255).all { g(it) >= g(it - 1) }) // never inverts light and dark
        assertTrue(g(60) - g(10) >= 20) // dark tones stay apart, so Blur is not a flat gradient
        // Black on an orange cover becomes a light orange; on a black and white one it stays neutral.
        val orange = BlurEffects.cast(intArrayOf(rgb(0, 0, 0), rgb(220, 120, 40)))
        val black = BlurEffects.light(rgb(0, 0, 0), orange)
        assertTrue(red(black) - (black and 255) > 30)
        val neutral = BlurEffects.light(rgb(0, 0, 0), plain)
        assertEquals(red(neutral), neutral and 255)
    }
}
