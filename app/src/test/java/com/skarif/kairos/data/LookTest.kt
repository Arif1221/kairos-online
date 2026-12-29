package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test fun roundTripKeepsEveryField() {
        val look = Look(
            knob = KnobStyle.CRYSTAL, controls = ControlStyle.OUTLINE, seekHeightDp = 70, edgeDp = 2.5f, edgeLighting = false, frostedGlass = false,
            font = AppFont.JAKARTA, background = BackgroundMode.IMAGE, bgImageVersion = 3, visualizer = VisualizerStyle.MIRROR, layout = PlayerLayout.CARD,
            colorStyle = ColorStyle.EXPRESSIVE, startTab = AppTab.LIBRARY, hiddenTabs = setOf(AppTab.STATS, AppTab.SEARCH),
            miniLike = false, miniNext = false, miniProgress = false,
            lyricsScale = 1.2f, lyricsSpacing = 1.25f, lyricsAlign = LyricsAlign.CENTER, blockScreenshots = true,
            lyricsBlur = false, lyricsAnimations = false, lyricsAutoScroll = false, haptics = false, libraryColumns = 3,
            lyricsKinetic = true, kineticStyle = com.skarif.kairos.data.KineticStyle.LETTER_DROP,
            bgVeil = 0.4f, bgBlur = 0.9f, bgColor = 1.5f, wallpaper = SceneId.EMBER, wallAlbum = false, wallBlur = 0.3f, sceneBlur = 0f,
        )
        assertEquals(look, Look.fromJson(look.toJson()))
    }

    @Test fun anOldKineticStyleBecomesTheNearestNewOne() {
        assertEquals(KineticStyle.STACK, KineticStyle.parse("POSTER"))
        assertEquals(KineticStyle.LETTER_DROP, KineticStyle.parse("TYPEWRITER"))
        assertEquals(KineticStyle.PUNCH, KineticStyle.parse("PUNCH"))
        assertEquals(null, KineticStyle.parse("NOPE"))
    }

    @Test fun theNewSwitchesStartOnAndAnOlderValueKeepsThem() {
        val d = Look()
        assertTrue(d.lyricsBlur && d.lyricsAnimations && d.lyricsAutoScroll && d.haptics)
        assertEquals(Look.DEFAULT_LIBRARY_COLUMNS, d.libraryColumns)
        val before = Look(knob = KnobStyle.PILL).toJson().let {
            org.json.JSONObject(it).apply { listOf("lyricsBlur", "lyricsAnimations", "lyricsAutoScroll", "haptics", "libraryColumns").forEach(::remove) }.toString()
        }
        assertEquals(Look(knob = KnobStyle.PILL), Look.fromJson(before))
    }

    @Test fun theWallpaperIsNeverUnknownOrASceneThatDoesNotLieBehindTheApp() {
        assertEquals(null, Look.fromJson("""{"wallpaper":"COAST"}""").wallpaper) // the pixel art is for Zen
        assertEquals("so is a pixel scene for the lyrics", null, Look.fromJson("""{"scene":"TRAIN"}""").scene)
        assertEquals(null, Look.fromJson("""{"wallpaper":"RAIN"}""").wallpaper)
        assertEquals(null, Look.fromJson("""{"wallpaper":"NOPE"}""").wallpaper)
        for (old in listOf("MARBLE", "GRAMOPHONE", "TOWN")) assertEquals("$old no longer lies behind the app: by song", null, Look.fromJson("""{"wallpaper":"$old"}""").wallpaper)
        assertEquals(SceneId.SATIN, Look.fromJson(Look(wallpaper = SceneId.SATIN).toJson()).wallpaper)
        assertEquals("these only lie behind the app", null, Look.fromJson("""{"scene":"SILK"}""").scene)
        assertEquals("one's own GIF stays in its own place", SceneId.OWN_APP, Look.fromJson(Look(wallpaper = SceneId.OWN_APP).toJson()).wallpaper)
        assertEquals(SceneId.OWN_LYRICS, Look.fromJson(Look(scene = SceneId.OWN_LYRICS).toJson()).scene)
        assertEquals(null, Look.fromJson("""{"wallpaper":"OWN_ZEN"}""").wallpaper)
        assertEquals(null, Look.fromJson("""{"scene":"OWN_APP"}""").scene)
        assertEquals("someone who updates hasn't seen the news", 0, Look.fromJson("{}").news)
        val seen = Look(zenGif = true, zenSeen = true, news = NEWS)
        assertEquals(seen, Look.fromJson(seen.toJson()))
        assertEquals("by song is kept", null, Look.fromJson(Look(wallpaper = null).toJson()).wallpaper)
    }

    @Test fun backgroundSlidersAreKeptInRange() {
        val l = Look.fromJson("""{"bgVeil":9,"bgBlur":-1,"bgColor":-2}""")
        assertEquals(Look.MAX_BG_VEIL, l.bgVeil)
        assertEquals(0f, l.bgBlur)
        assertEquals(0f, l.bgColor)
    }

    @Test fun libraryColumnsAreKeptInRange() {
        assertEquals(Look.MAX_LIBRARY_COLUMNS, Look.fromJson("""{"libraryColumns":40}""").libraryColumns)
        assertEquals(Look.MIN_LIBRARY_COLUMNS, Look.fromJson("""{"libraryColumns":-3}""").libraryColumns)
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
        val before = Settings(look = Look(edgeLighting = false, frostedGlass = false, background = BackgroundMode.AURORA), pureBlack = true)
        val after = LookPreset.MINIMAL.applyTo(before)
        assertEquals(KnobStyle.DOT, after.look.knob)
        assertEquals(ControlStyle.MINIMAL, after.look.controls)
        assertFalse(after.look.edgeLighting)
        assertFalse(after.look.frostedGlass)
        assertEquals(BackgroundMode.AURORA, after.look.background)
        assertTrue(after.pureBlack)
        assertTrue(LookPreset.MINIMAL.matches(after))
        assertFalse(LookPreset.DEFAULT.matches(after))
    }

    @Test fun defaultIsTheShippedPlayer() {
        assertTrue(LookPreset.DEFAULT.matches(Settings()))
    }

    @Test fun powerSavingStopsEverythingThatMovesOnItsOwn() {
        val busy = Settings(look = Look(visualizer = VisualizerStyle.BARS, background = BackgroundMode.BLUR, reactiveGlow = true, frostedGlass = true))
        val after = LookPreset.POWER_SAVING.applyTo(busy)
        assertEquals(SeekMotion.STILL, after.seekMotion)
        assertEquals(VisualizerStyle.OFF, after.look.visualizer)
        assertEquals(BackgroundMode.GRADIENT, after.look.background)
        assertFalse(after.look.reactiveGlow)
        assertFalse(after.look.frostedGlass)
        assertTrue(LookPreset.POWER_SAVING.matches(after))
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

    @Test fun navigationLyricsMiniPlayerAndPrivacyDefaultToTheOldLook() {
        val l = Look.fromJson("""{"v":1,"knob":"RING"}""")
        assertEquals(AppTab.HOME, l.startTab)
        assertTrue(l.hiddenTabs.isEmpty())
        assertEquals(listOf(AppTab.HOME, AppTab.LIBRARY, AppTab.STATS, AppTab.SEARCH), l.dockTabs)
        assertTrue(l.miniLike && l.miniNext && l.miniProgress)
        assertEquals(1f, l.lyricsScale, 0f)
        assertEquals(1f, l.lyricsSpacing, 0f)
        assertEquals(LyricsAlign.CENTER, l.lyricsAlign)
        assertFalse(l.blockScreenshots)
    }

    @Test fun homeCanNeverBeHiddenAndUnknownTabsAreDropped() {
        val l = Look.fromJson("""{"hiddenTabs":"HOME,LIBRARY,NOPE, STATS"}""")
        assertEquals(setOf(AppTab.LIBRARY, AppTab.STATS), l.hiddenTabs)
        assertEquals(listOf(AppTab.HOME, AppTab.SEARCH), l.dockTabs)
    }

    @Test fun theStartPageFallsBackToHomeWhenItsButtonIsHidden() {
        val l = Look.fromJson("""{"startTab":"STATS","hiddenTabs":"STATS"}""")
        assertEquals(AppTab.HOME, l.startTab)
        assertEquals(AppTab.STATS, Look.fromJson("""{"startTab":"STATS"}""").startTab)
        assertEquals(AppTab.HOME, Look.fromJson("""{"startTab":"???"}""").startTab)
    }

    @Test fun lyricsNumbersAreKeptInRange() {
        val l = Look.fromJson("""{"lyricsScale":9,"lyricsSpacing":-3,"lyricsAlign":"DIAGONAL"}""")
        assertEquals(Look.MAX_LYRICS_SCALE, l.lyricsScale, 0f)
        assertEquals(Look.MIN_LYRICS_SPACING, l.lyricsSpacing, 0f)
        assertEquals(LyricsAlign.CENTER, l.lyricsAlign)
    }

    @Test fun appTabsFindTheirRoutes() {
        assertEquals(AppTab.SEARCH, AppTab.ofRoute("search"))
        assertEquals(null, AppTab.ofRoute("settings"))
    }
}
