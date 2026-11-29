package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test fun roundTripKeepsEveryField() {
        val look = Look(
            KnobStyle.CRYSTAL, ControlStyle.OUTLINE, 70, 2.5f, edgeLighting = false, frostedGlass = false,
            font = AppFont.JAKARTA, background = BackgroundMode.IMAGE, bgImageVersion = 3, visualizer = VisualizerStyle.MIRROR, layout = PlayerLayout.CARD,
        )
        assertEquals(look, Look.fromJson(look.toJson()))
    }

    @Test fun missingDamagedOrEmptyTextGivesTheDefaultLook() {
        assertEquals(Look(), Look.fromJson(null))
        assertEquals(Look(), Look.fromJson(""))
        assertEquals(Look(), Look.fromJson("not json {"))
    }

    @Test fun anOlderValueWithFewerFieldsKeepsDefaultsForTheRest() {
        val old = """{"v":1,"knob":"RING"}"""
        assertEquals(Look(knob = KnobStyle.RING), Look.fromJson(old))
    }

    @Test fun aValueFromBeforeFontsAndBackgroundsKeepsTheOriginalLook() {
        val phase1 = Look(knob = KnobStyle.PILL, seekHeightDp = 90).toJson()
            .let { org.json.JSONObject(it).apply { remove("font"); remove("background"); remove("bgImageVersion") }.toString() }
        val l = Look.fromJson(phase1)
        assertEquals(AppFont.URBANIST, l.font)
        assertEquals(BackgroundMode.BLUR, l.background)
        assertEquals(0, l.bgImageVersion)
        assertEquals(KnobStyle.PILL, l.knob)
    }

    @Test fun unknownFontAndBackgroundNamesFallBack() {
        val l = Look.fromJson("""{"font":"COMIC","background":"HOLOGRAM","bgImageVersion":-5}""")
        assertEquals(AppFont.URBANIST, l.font)
        assertEquals(BackgroundMode.BLUR, l.background)
        assertEquals(0, l.bgImageVersion)
    }

    @Test fun unknownNamesAndOutOfRangeNumbersAreRepaired() {
        val l = Look.fromJson("""{"knob":"HOLOGRAM","controls":"???","seekHeightDp":9999,"edgeDp":-4}""")
        assertEquals(KnobStyle.GLOW, l.knob)
        assertEquals(ControlStyle.CIRCLE, l.controls)
        assertEquals(Look.MAX_SEEK_HEIGHT, l.seekHeightDp)
        assertEquals(Look.MIN_EDGE_DP, l.edgeDp, 0f)
    }

    @Test fun aPresetChangesTheLookButNotTheUsersToggles() {
        val before = Settings(look = Look(edgeLighting = false, frostedGlass = false), pureBlack = true)
        val after = LookPreset.NIGHT_DRIVE.applyTo(before)
        assertEquals(SeekStyle.HIGHWAY, after.seekStyle)
        assertEquals(KnobStyle.CRYSTAL, after.look.knob)
        assertFalse(after.look.edgeLighting)
        assertFalse(after.look.frostedGlass)
        assertTrue(after.pureBlack)
        assertTrue(LookPreset.NIGHT_DRIVE.matches(after))
        assertFalse(LookPreset.SAKURA.matches(after))
    }

    @Test fun everyPresetIsInRangeAndMatchesItself() {
        LookPreset.entries.forEach { p ->
            assertTrue(p.heightDp in Look.MIN_SEEK_HEIGHT..Look.MAX_SEEK_HEIGHT)
            assertTrue(p.edgeDp in Look.MIN_EDGE_DP..Look.MAX_EDGE_DP)
            assertTrue(p.matches(p.applyTo(Settings())))
        }
    }

    @Test
    fun seekSyncDefaultsToAlbumAndRoundTrips() {
        assertEquals(SeekSync.ALBUM, Look.fromJson("""{"v":1,"knob":"RING"}""").seekSync)
        assertEquals(SeekSync.BLEND, Look.fromJson(Look(seekSync = SeekSync.BLEND).toJson()).seekSync)
        assertEquals(SeekSync.ALBUM, Look.fromJson("""{"seekSync":"???"}""").seekSync)
    }
}
