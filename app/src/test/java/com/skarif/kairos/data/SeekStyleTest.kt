package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekStyleTest {
    @Test fun retiredStylesLandOnTheirNearestLook() {
        assertEquals(SeekStyle.STARRY, SeekStyle.fromName("COSMIC"))
        assertEquals(SeekStyle.AURORA, SeekStyle.fromName("MOUNTAIN"))
        assertEquals(SeekStyle.SAKURA, SeekStyle.fromName("LANTERN"))
        assertEquals(SeekStyle.SAKURA, SeekStyle.fromName("AUTUMN"))
        assertEquals(SeekStyle.WAVE, SeekStyle.fromName("RIVERSIDE"))
        assertEquals(SeekStyle.WAVE, SeekStyle.fromName("WAVE"))
    }

    @Test fun aSavedChoiceOfADroppedSceneStillLoads() {
        assertEquals(SeekStyle.WAVE, SeekStyle.fromName("COASTAL"))
        assertEquals(SeekStyle.STARRY, SeekStyle.fromName("RUINS"))
        assertEquals(SeekStyle.SAKURA, SeekStyle.fromName("HIGHWAY"))
        assertEquals(SeekStyle.STARRY, SeekStyle.fromName("RAINY"))
        assertEquals(SeekStyle.SAKURA, SeekStyle.fromName("FIREWORKS"))
    }
}
