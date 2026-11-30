package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorStylesTest {
    private val teal = 0xFF1FA39B.toInt()

    @Test fun naturalChangesNothing() = assertEquals(teal, ColorStyles.apply(teal, ColorStyle.NATURAL, true))

    @Test fun hslRoundTripsWithinOneStep() {
        for (c in listOf(teal, 0xFFE53935.toInt(), 0xFF3F51B5.toInt(), 0xFFFFC107.toInt(), 0xFF808080.toInt())) {
            val h = ColorStyles.toHsl(c)
            val back = ColorStyles.fromHsl(h[0], h[1], h[2])
            for (shift in listOf(16, 8, 0)) assertTrue(kotlin.math.abs(((c shr shift) and 0xFF) - ((back shr shift) and 0xFF)) <= 1)
        }
    }

    @Test fun vividRaisesAndSoftLowersSaturation() {
        val base = ColorStyles.toHsl(teal)[1]
        assertTrue(ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.VIVID, true))[1] > base)
        assertTrue(ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.SOFT, true))[1] < base)
    }

    @Test fun monoIsNearlyGreyAndStaysReadable() {
        val dark = ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.MONO, true))
        val light = ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.MONO, false))
        assertTrue(dark[1] < 0.06f && light[1] < 0.06f)
        // (a little slack: colours are whole numbers, so lightness lands within one step of the target)
        assertTrue(dark[2] in 0.61f..0.79f); assertTrue(light[2] in 0.27f..0.41f)
    }

    @Test fun hueIsKeptByVividAndSoft() {
        val h = ColorStyles.toHsl(teal)[0]
        assertEquals(h, ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.VIVID, false))[0], 2f)
        assertEquals(h, ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.SOFT, false))[0], 2f)
    }

    @Test fun alphaIsKept() = assertEquals(0x80, ColorStyles.apply(0x801FA39B.toInt(), ColorStyle.VIVID, true) ushr 24)

    @Test fun fontHeaders() {
        assertTrue(FontFile.looksLikeFont(byteArrayOf(0, 1, 0, 0, 9)))
        assertTrue(FontFile.looksLikeFont("OTTO....".toByteArray()))
        assertTrue(FontFile.looksLikeFont("ttcf....".toByteArray()))
        assertFalse(FontFile.looksLikeFont("wOFF....".toByteArray())) // WOFF: not loadable
        assertFalse(FontFile.looksLikeFont("<html>".toByteArray()))
        assertFalse(FontFile.looksLikeFont(byteArrayOf(0, 1)))
    }

    @Test fun deepIsDarkerInTheLightThemeAndStaysInAReadableBandInTheDarkOne() {
        val light = ColorStyles.toHsl(ColorStyles.apply(0xFFF2C94C.toInt(), ColorStyle.DEEP, false))
        assertTrue(light[2] <= 0.39f)
        val dark = ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.DEEP, true))
        assertTrue(dark[2] in 0.51f..0.65f)
    }

    @Test fun expressiveTurnsTheHueAndKeepsItColourful() {
        val h = ColorStyles.toHsl(teal)[0]
        val out = ColorStyles.toHsl(ColorStyles.apply(teal, ColorStyle.EXPRESSIVE, false))
        assertEquals((h + 38f) % 360f, out[0], 2f)
        assertTrue(out[1] > 0.4f)
    }

    @Test fun pullHueTakesTheShorterWayRound() {
        assertEquals(10f, ColorStyles.pullHue(350f, 30f, 0.5f), 0.01f)   // 350 -> 30 is 40 degrees forwards, not 320 back
        assertEquals(350f, ColorStyles.pullHue(10f, 330f, 0.5f), 0.01f)  // and backwards across zero
        assertEquals(120f, ColorStyles.pullHue(120f, 120f, 0.9f), 0.01f)
        assertEquals(60f, ColorStyles.pullHue(0f, 120f, 0.5f), 0.01f)
    }

    @Test fun warmMovesTowardsAmberAndCoolTowardsBlue() {
        fun hue(c: Int) = ColorStyles.toHsl(c)[0]
        val green = 0xFF3FA46A.toInt()
        val warm = hue(ColorStyles.apply(green, ColorStyle.WARM, false))
        val cool = hue(ColorStyles.apply(green, ColorStyle.COOL, false))
        assertTrue(kotlin.math.abs(warm - 25f) < kotlin.math.abs(hue(green) - 25f))
        assertTrue(kotlin.math.abs(cool - 205f) < kotlin.math.abs(hue(green) - 205f))
    }

    @Test fun everyStyleKeepsAlpha() {
        ColorStyle.entries.forEach { assertEquals(0x80, ColorStyles.apply(0x801FA39B.toInt(), it, true) ushr 24) }
    }
}
