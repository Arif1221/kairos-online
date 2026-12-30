package com.skarif.kairos.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.skarif.kairos.ui.components.TOP_HUE
import com.skarif.kairos.ui.components.TOP_WHITE
import org.junit.Assert.assertTrue
import org.junit.Test

/** The light theme's cards are see-through white on a dark page: their words must read on the darkest one too. */
class FrostedWhiteTest {
    @Test fun wordsReadOnTheDarkestPage() {
        // The darkest accent there is, over the darkest part of a page seen on a phone (a deep red cover), and darker.
        val card = lerp(Color.White, Color(0xFF111111), TOP_HUE).copy(alpha = TOP_WHITE).compositeOver(Color(0xFF601008))
        for (ink in listOf(Color(0xFF151515), Color(TOP_MUTED).compositeOver(card))) {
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
