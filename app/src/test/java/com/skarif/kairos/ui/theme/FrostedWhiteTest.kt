package com.skarif.kairos.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.skarif.kairos.ui.components.TOP_WHITE
import org.junit.Assert.assertTrue
import org.junit.Test

/** The light theme's cards are see-through white on a dark page: their words must read on the darkest one too. */
class FrostedWhiteTest {
    @Test fun wordsReadOnTheDarkestPage() {
        val card = Color(TOP_WHITE, TOP_WHITE, TOP_WHITE) // over pure black
        for (ink in listOf(Color(0xFF151515), Color(0xD1151515).compositeOver(card))) {
            val contrast = (card.luminance() + 0.05f) / (ink.luminance() + 0.05f)
            assertTrue("$contrast", contrast >= 4.5f)
        }
    }

    /** White titles stand on the light theme's page: its colour stays dark enough for them, whatever the cover. */
    @Test fun titlesReadOnThePagesColour() {
        for (hue in listOf(Color(0xFFCCB373), Color(0xFFFFFF80), Color(0xFF9FE8B0), Color(0xFFF0F0F0), Color(0xFFE02020), Color(0xFF80C0FF))) {
            val page = com.skarif.kairos.ui.components.richTint(hue, 0.68f)
            val contrast = 1.05f / (page.luminance() + 0.05f)
            assertTrue("$hue $contrast", contrast >= 2.5f)
        }
    }
}
