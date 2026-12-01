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
        assertTrue(s.pureBlack)
        val l = AppTemplate.LAVENDER.applyTo(s)
        assertEquals(ThemeMode.LIGHT, l.themeMode)
        assertEquals(false, l.pureBlack)
    }

    @Test fun templateSurvivesSaving() {
        val look = Look(template = AppTemplate.MEADOW)
        assertEquals(AppTemplate.MEADOW, Look.fromJson(look.toJson()).template)
        assertEquals(AppTemplate.KAIROS, Look.fromJson("{}").template)
    }
}
