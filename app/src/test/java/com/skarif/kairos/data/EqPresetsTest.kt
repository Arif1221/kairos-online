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

    @Test fun decodeRenamesBuiltInNamesAndDropsDuplicates() {
        val g = curve.joinToString(",")
        assertEquals(listOf("bass (mine)", "Mine"), decodeEqPresets("bass|$g\nMine|$g\nmine|$g").map { it.name })
    }

    @Test fun namesAreCleanedAndValidated() {
        assertEquals("a b", cleanEqPresetName("  a | b\n"))
        assertEquals(24, cleanEqPresetName("x".repeat(60)).length)
        assertNotNull(eqPresetNameError(emptyList(), "   "))
        assertNotNull(eqPresetNameError(emptyList(), "Bass"))
        assertNull(eqPresetNameError(emptyList(), "Sunday morning"))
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

    @Test fun eachOutputKeepsItsOwnEqualizer() {
        val speaker = Settings(eqPerOutput = true, eqOutput = "speaker", eqEnabled = true, eqGains = curve, eqBass = 3f)
        // First time on headphones: nothing saved there yet, so the curve carries over.
        val phones = switchEqOutput(speaker, "wired")
        assertEquals(curve, phones.eqGains)
        // Tuned flat for headphones, then back to the speaker: the speaker's curve returns.
        val back = switchEqOutput(phones.copy(eqGains = List(10) { 0f }, eqBass = 0f), "speaker")
        assertEquals(curve, back.eqGains)
        assertEquals(3f, back.eqBass, 0.001f)
        assertEquals(List(10) { 0f }, switchEqOutput(back, "wired").eqGains)
        // The saved map survives being stored.
        assertEquals(back.eqByOutput, decodeEqByOutput(encodeEqByOutput(back.eqByOutput)))
    }

    @Test fun everyBuiltInIsInExactlyOneGroup() {
        val grouped = EQ_PRESET_GROUPS.flatMap { it.second }
        assertEquals(BUILTIN_EQ_PRESETS.keys.sorted(), grouped.sorted())
    }

    @Test fun aSavedPresetNamedLikeANewBuiltInIsRenamedNotLost() {
        val saved = decodeEqPresets("jazz|" + List(10) { "1.0" }.joinToString(","))
        assertEquals(listOf("jazz (mine)"), saved.map { it.name })
    }
}
