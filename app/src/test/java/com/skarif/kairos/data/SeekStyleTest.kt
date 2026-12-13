package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekStyleTest {
    @Test fun retiredStylesLandOnTheirNearestLook() {
        assertEquals(SeekStyle.STARRY, SeekStyle.fromName("COSMIC"))
        assertEquals(SeekStyle.AURORA, SeekStyle.fromName("MOUNTAIN"))
        assertEquals(SeekStyle.FIREWORKS, SeekStyle.fromName("LANTERN"))
        assertEquals(SeekStyle.SAKURA, SeekStyle.fromName("AUTUMN"))
        assertEquals(SeekStyle.COASTAL, SeekStyle.fromName("RIVERSIDE"))
        assertEquals(SeekStyle.WAVE, SeekStyle.fromName("WAVE"))
    }
}
