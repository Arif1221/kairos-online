package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EqPresetsTest {
    private val curve = listOf(1f, 2f, 3f, 4f, 5f, 6f, 5.5f, -1f, -2f, -12f)

    @Test fun builtInPresetsAllHaveTenBandsInRange() {
        BUILTIN_EQ_PRESETS.forEach { (name, g) ->
            assertEquals(name, EQ_BANDS, g.size)
            assertTrue(name, g.all { it in -EQ_GAIN_LIMIT..EQ_GAIN_LIMIT })
        }
    }

    @Test fun savedPresetsSurviveAStoreRoundTrip() {
        val list = listOf(EqPreset("Night", curve), EqPreset("Gym", List(10) { 0f }))
        assertEquals(list, decodeEqPresets(encodeEqPresets(list)))
    }

    @Test fun aDamagedLineIsSkippedNotTheWholeList() {
        val raw = "broken line\nNight|" + curve.joinToString(",") + "\nShort|1,2,3"
        assertEquals(listOf("Night"), decodeEqPresets(raw).map { it.name })
    }

    @Test fun decodeDropsBuiltInNamesAndDuplicates() {
        val g = curve.joinToString(",")
        assertEquals(listOf("Mine"), decodeEqPresets("bass|$g\nMine|$g\nmine|$g").map { it.name })
    }

    @Test fun namesAreCleanedAndValidated() {
        assertEquals("a b", cleanEqPresetName("  a | b\n"))
        assertEquals(24, cleanEqPresetName("x".repeat(60)).length)
        assertNotNull(eqPresetNameError(emptyList(), "   "))
        assertNotNull(eqPresetNameError(emptyList(), "Bass"))
        assertNull(eqPresetNameError(emptyList(), "Late night"))
    }

    @Test fun theLimitStopsNewNamesButNotReplacingOne() {
        val full = (1..EQ_MAX_CUSTOM).map { EqPreset("P$it", curve) }
        assertNotNull(eqPresetNameError(full, "Another"))
        assertNull(eqPresetNameError(full, "p3"))
    }

    @Test fun savingTheSameNameReplacesIt() {
        val first = withEqPreset(emptyList(), "Night", curve)
        val second = withEqPreset(first, "night", List(10) { 1f })
        assertEquals(1, second.size)
        assertEquals(List(10) { 1f }, second[0].gains)
    }

    @Test fun inputGainTakesOffHalfTheBiggestBoostAndAddsThePreamp() {
        // The limiter catches the rest, so only half the boost comes off.
        assertEquals(-3f, eqInputGain(curve, 0f, true), 0.001f)
        assertEquals(-1f, eqInputGain(curve, 2f, true), 0.001f)
        assertEquals(0f, eqInputGain(List(10) { -3f }, 0f, true), 0.001f)
        assertEquals(0f, eqInputGain(curve, 5f, false), 0.001f)
    }

    @Test fun gainBetweenBandsIsReadOnALogScale() {
        val g = listOf(0f, 0f, 0f, 0f, 0f, 6f, 0f, 0f, 0f, 0f)
        assertEquals(6f, eqGainAt(g, 1000f), 0.001f)
        assertEquals(3f, eqGainAt(g, 1414.2f), 0.01f) // halfway, in octaves, from 1k to 2k
        assertEquals(0f, eqGainAt(g, 20f), 0.001f) // below the lowest band: its gain
    }

        @Test fun preampIsKeptInItsRange() {
        assertEquals(-12f, eqInputGain(List(10) { 0f }, -40f, true), 0.001f)
        assertEquals(EQ_PREAMP_MAX, eqInputGain(List(10) { 0f }, 40f, true), 0.001f)
    }

    @Test fun fingerHeightSnapsToHalfDecibels() {
        assertEquals(-12f, snapEqGain(0f), 0f)
        assertEquals(0f, snapEqGain(0.5f), 0f)
        assertEquals(12f, snapEqGain(1f), 0f)
        assertEquals(12f, snapEqGain(3f), 0f)
        assertEquals(3f, snapEqGain(0.625f), 0f)
        assertEquals(3.5f, snapEqGain(0.6458f), 0f)
    }

    @Test fun decibelText() {
        assertEquals("+3 dB", formatDb(3f))
        assertEquals("0 dB", formatDb(0f))
        assertEquals("-1.5 dB", formatDb(-1.5f))
        assertEquals("+2.5 dB", formatDb(2.5f))
    }

    @Test fun reverbNamesSitAtAndroidsOwnNumbers() {
        assertEquals("Off", REVERBS[android.media.audiofx.PresetReverb.PRESET_NONE.toInt()])
        assertEquals("Small room", REVERBS[android.media.audiofx.PresetReverb.PRESET_SMALLROOM.toInt()])
        assertEquals("Large hall", REVERBS[android.media.audiofx.PresetReverb.PRESET_LARGEHALL.toInt()])
        assertEquals("Plate", REVERBS[android.media.audiofx.PresetReverb.PRESET_PLATE.toInt()])
    }
}
