package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTemplateTest {
    @Test fun applyingSetsTheLookAndMode() {
        val s = AppTemplate.MIDNIGHT.applyTo(Settings())
        assertEquals(AppTemplate.MIDNIGHT, s.look.template)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(CoverShape.CIRCLE, s.look.coverShape)
        assertEquals(SeekStyle.STARRY, s.seekStyle)
        assertTrue(s.pureBlack)
        val l = AppTemplate.MEADOW.applyTo(s)
        assertEquals(ThemeMode.LIGHT, l.themeMode)
        assertEquals(false, l.pureBlack)
    }

    @Test fun backToKairosFromMonoBringsGlassAndAlbumColourBack() {
        val s = AppTemplate.KAIROS.applyTo(AppTemplate.MONO.applyTo(Settings()))
        assertTrue(s.look.frostedGlass)
        assertTrue(s.colorFromArt)
    }

    @Test fun kairosAsItShipsIsPureBlackWithSoftBlur() {
        val s = AppTemplate.KAIROS.applyTo(AppTemplate.MEADOW.applyTo(Settings(pureBlack = false)))
        assertTrue(s.pureBlack)
        assertEquals(BackgroundMode.BLUR, s.look.background)
        assertTrue(Settings().pureBlack)
        assertEquals(BlurEffect.SOFT, Look().blurEffect)
    }

    @Test fun templateSurvivesSaving() {
        val look = Look(template = AppTemplate.MEADOW)
        assertEquals(AppTemplate.MEADOW, Look.fromJson(look.toJson()).template)
        assertEquals(AppTemplate.KAIROS, Look.fromJson("{}").template)
        assertEquals(AppTemplate.MONO, Look.fromJson(Look(template = AppTemplate.MONO).toJson()).template)
    }
}
