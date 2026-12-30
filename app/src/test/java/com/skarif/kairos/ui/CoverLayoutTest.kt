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

    @Test fun theFullWidthCoverIsNeverTallerThanWide() {
        for ((w, h) in listOf(360f to 640f, 360f to 800f, 392f to 851f, 411f to 914f, 412f to 960f)) {
            val fit = CoverLayout.fit(h, w, 24f, 16f, card = false, seekSettingDp = 28f, barsStyle = false, controlsDp = 80f, visualizer = false, fontScale = 1f)
            assertTrue("$w x $h: ${fit.heroDp}", fit.heroDp in 200f..w)
        }
    }

    @Test fun neverCollapsesToNothing() {
        assertTrue(CoverLayout.cardSideDp(200f, 200f) >= 160f)
    }
}
