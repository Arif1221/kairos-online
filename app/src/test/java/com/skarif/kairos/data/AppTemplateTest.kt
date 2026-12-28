package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTemplateTest {
    @Test fun applyingSetsTheLookAndMode() {
        val s = AppTemplate.MIDNIGHT.applyTo(Settings())
        assertEquals(AppTemplate.MIDNIGHT, s.look.template)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(CoverShape.CIRCLE, s.look.coverShape)
        assertEquals(SeekStyle.LINE, s.seekStyle)
        assertTrue(s.pureBlack)
        val l = AppTemplate.LIME.applyTo(s)
        assertEquals(ThemeMode.DARK, l.themeMode)
        assertEquals(PlayerLayout.SPOTLIGHT, l.look.layout)
        assertEquals(false, l.blurBackground)
        assertEquals(false, l.pureBlack)
    }

    @Test fun backToKairosFromMonoBringsGlassAndAlbumColourBack() {
        val s = AppTemplate.KAIROS.applyTo(AppTemplate.MONO.applyTo(Settings()))
        assertTrue(s.look.frostedGlass)
        assertTrue(s.colorFromArt)
    }

    @Test fun kairosAsItShipsIsPureBlackWithTheBlurredAlbum() {
        val s = AppTemplate.KAIROS.applyTo(AppTemplate.LIME.applyTo(Settings(pureBlack = false)))
        assertTrue(s.pureBlack)
        assertEquals(BackgroundMode.BLUR, s.look.background)
        assertFalse(s.look.lyricsScene)
        assertTrue(Settings().pureBlack)
        assertEquals(BlurEffect.SOFT, Look().blurEffect)
    }

    @Test fun templateSurvivesSaving() {
        val look = Look(template = AppTemplate.LIME)
        assertEquals(AppTemplate.LIME, Look.fromJson(look.toJson()).template)
        assertEquals(AppTemplate.KAIROS, Look.fromJson("{}").template)
        assertEquals(AppTemplate.MONO, Look.fromJson(Look(template = AppTemplate.MONO).toJson()).template)
    }
    @Test fun savedMeadowOpensAsLime() {
        assertEquals(AppTemplate.LIME, Look.fromJson("""{"template":"MEADOW"}""").template)
        assertEquals(null, AppTemplate.parse("NOPE"))
    }
    @Test fun leavingStageDropsItsBlur() {
        val onStage = AppTemplate.STAGE.applyTo(Settings())
        val back = AppTemplate.KAIROS.applyTo(onStage)
        assertEquals(Look().bgVeil, back.look.bgVeil)
        assertEquals(Look().bgBlur, back.look.bgBlur)
    }
    @Test fun pickingATemplateKeepsYourOwnBlur() {
        val mine = Settings().let { it.copy(look = it.look.copy(bgBlur = 0.3f, blurEffect = BlurEffect.FROSTED)) }
        val s = AppTemplate.KAIROS.applyTo(mine)
        assertEquals(0.3f, s.look.bgBlur)
        assertEquals(BlurEffect.FROSTED, s.look.blurEffect)
    }
}
