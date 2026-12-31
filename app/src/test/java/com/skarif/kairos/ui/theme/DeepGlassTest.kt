package com.skarif.kairos.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.skarif.kairos.ui.components.BAR_GLASS
import com.skarif.kairos.ui.components.BAR_LIGHT
import com.skarif.kairos.ui.components.CALM_COLOUR
import com.skarif.kairos.ui.components.CALM_LIGHT
import com.skarif.kairos.ui.components.CARD_GLASS
import com.skarif.kairos.ui.components.CARD_LIGHT
import com.skarif.kairos.ui.components.deepGlass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dark theme's glass in the song's colour: white words read on it over any page, and it isn't grey. */
class DeepGlassTest {
    private val words = Color(0xFFF2F2F0)
    /** Cover colours, each with the page they make. */
    private val pages = listOf(
        Color(0xFF0075EB) to Color(0xFF446EA0), Color(0xFF0075EB) to Color(0xFF1A2E3E), Color(0xFF787878) to Color(0xFF08080C),
        Color(0xFFB4B4B9) to Color(0xFFBEBEBE), Color(0xFFE6BE3C) to Color(0xFFBEA546), Color(0xFFDC3232) to Color(0xFFA03232),
        Color(0xFF3CBE5A) to Color(0xFF3C8250), Color(0xFF8C50E6) to Color(0xFF6E46A0),
    )

    @Test fun wordsReadOnCards() {
        for ((hue, page) in pages) {
            val card = deepGlass(hue, CARD_LIGHT).copy(alpha = CARD_GLASS).compositeOver(page)
            // The brightest page there is keeps its large words (3), every other all of them (4.5).
            assertTrue("$hue on $page: ${contrast(card)}", contrast(card) >= if (page.luminance() > 0.45f) 3f else 4.5f)
        }
    }

    @Test fun wordsReadOnTheBarsOverAnyCover() {
        for ((hue, _) in pages) for (cover in listOf(Color.White, Color.Black, Color(0xFFDC7828), Color(0xFF1E9696), Color(0xFFFFFF40))) {
            val bar = deepGlass(hue, BAR_LIGHT).copy(alpha = BAR_GLASS).compositeOver(calmed(cover))
            assertTrue("$hue over $cover: ${contrast(bar)}", contrast(bar) >= 4.5f)
            val tab = words.copy(alpha = 0.66f).compositeOver(bar)
            assertTrue("$hue over $cover, tab: ${contrast(bar, tab)}", contrast(bar, tab) >= 3f)
        }
    }

    @Test fun glassHasThePagesColour() {
        // The old grey glass over this blue page kept 0.46 of its 0.57.
        val card = deepGlass(Color(0xFF0075EB), CARD_LIGHT).copy(alpha = CARD_GLASS).compositeOver(Color(0xFF446EA0))
        assertTrue("${fullness(card)}", fullness(card) >= 0.54f)
        val grey = deepGlass(Color(0xFFF0F0F0), CARD_LIGHT)
        assertEquals(grey.red, grey.blue, 0.001f)
        assertEquals(deepGlass(Color.Black, CARD_LIGHT), grey)
    }

    private fun contrast(under: Color, ink: Color = words) = (ink.luminance() + 0.05f) / (under.luminance() + 0.05f)
    private fun fullness(c: Color) = 1f - minOf(c.red, c.green, c.blue) / maxOf(c.red, c.green, c.blue)
    private fun calmed(c: Color): Color {
        val grey = 0.213f * c.red + 0.715f * c.green + 0.072f * c.blue
        fun part(v: Float) = ((grey + (v - grey) * CALM_COLOUR) * CALM_LIGHT).coerceIn(0f, 1f)
        return Color(part(c.red), part(c.green), part(c.blue))
    }
}
