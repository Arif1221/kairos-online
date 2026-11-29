package com.skarif.kairos.ui

import com.skarif.kairos.ui.player.CoverLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverLayoutTest {
    @Test fun aNormalPhoneGetsAFullWidthCardMinusTheMargins() {
        assertEquals(304f, CoverLayout.cardSideDp(360f, 800f), 0.01f)
    }

    @Test fun aWideOrShortScreenIsLimitedByItsHeight() {
        assertEquals(0.42f * 600f, CoverLayout.cardSideDp(800f, 600f), 0.01f)
    }

    @Test fun neverCollapsesToNothing() {
        assertTrue(CoverLayout.cardSideDp(200f, 200f) >= 160f)
    }
}
