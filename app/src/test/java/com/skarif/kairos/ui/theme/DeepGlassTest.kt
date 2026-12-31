package com.skarif.kairos.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.skarif.kairos.ui.components.CALM_COLOUR
import com.skarif.kairos.ui.components.CALM_LIGHT
import com.skarif.kairos.ui.components.CARD_LIGHT
import com.skarif.kairos.ui.components.barGlass
import com.skarif.kairos.ui.components.cardGlass
import com.skarif.kairos.ui.components.deepGlass
import com.skarif.kairos.ui.components.headerGlass
import com.skarif.kairos.ui.components.paleness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dark theme's clear glass in the song's colour: white words read on it over any page, and it isn't grey. */
class DeepGlassTest {
    private val words = Color(0xFFF4F4F0)
    /** Second lines and unselected tabs, as strong as they are drawn. */
    private val second = words.copy(alpha = 0.89f)
    private val tab = words.copy(alpha = 0.74f)
    /** Cover colours, each with the page they make: blue, dark blue, nearly black, pale, yellow, red, green, purple. */
    private val pages = listOf(
        Color(0xFF0075EB) to Color(0xFF446EA0), Color(0xFF0075EB) to Color(0xFF1A2E3E), Color(0xFF787878) to Color(0xFF08080C),
        Color(0xFFB4B4B9) to Color(0xFFBEBEBE), Color(0xFFE6BE3C) to Color(0xFFBEA546), Color(0xFFDC3232) to Color(0xFFA03232),
        Color(0xFF3CBE5A) to Color(0xFF3C8250), Color(0xFF8C50E6) to Color(0xFF6E46A0),
    )

    @Test fun wordsReadOnCards() {
        for ((hue, page) in pages) {
            val card = cardGlass(hue).compositeOver(page)
            assertTrue("$hue on $page: ${contrast(card)}", contrast(card) >= 4.5f)
            assertTrue("$hue on $page, second line: ${contrast(card, second)}", contrast(card, second) >= 4f)
        }
    }

    /** A white cover right under the dock is the worst there is: large words and marks (3) still read, on any other all of them. */
    @Test fun wordsReadOnTheBarsOverAnyCover() {
        for ((hue, _) in pages) for (cover in listOf(Color.White, Color.Black, Color(0xFFDC7828), Color(0xFF1E9696), Color(0xFFF0C8A0))) {
            val bar = barGlass(hue).compositeOver(calmed(cover))
            assertTrue("$hue over $cover: ${contrast(bar)}", contrast(bar) >= if (cover == Color.White) 4f else 4.5f)
            assertTrue("$hue over $cover, tab: ${contrast(bar, tab)}", contrast(bar, tab) >= if (cover == Color.White) 2.9f else 3.3f)
        }
    }

    @Test fun glassHasThePagesColour() {
        val card = cardGlass(Color(0xFF0075EB)).compositeOver(Color(0xFF446EA0))
        assertTrue("${fullness(card)}", fullness(card) >= 0.54f)
        val grey = deepGlass(Color(0xFFF0F0F0), CARD_LIGHT)
        assertEquals(grey.red, grey.blue, 0.001f)
        assertEquals(deepGlass(Color.Black, CARD_LIGHT), grey)
    }

    /** The header and the dock take about half a card's colour, so the frame stays calm. */
    @Test fun panelsTakeLessColourThanCards() {
        val hue = Color(0xFF0075EB)
        assertTrue(fullness(headerGlass(hue)) < fullness(cardGlass(hue)) * 0.65f)
        assertTrue(fullness(barGlass(hue)) < fullness(cardGlass(hue)) * 0.65f)
    }

    @Test fun onlyPaleCoversGetFirmGlass() {
        assertEquals(0f, paleness(Color(0xFF0075EB)), 0f)
        assertEquals(1f, paleness(Color(0xFFE6BE3C)), 0f)
        assertTrue(cardGlass(Color(0xFFE6BE3C)).alpha > cardGlass(Color(0xFF0075EB)).alpha)
    }

    private fun contrast(under: Color, ink: Color = words): Float = (ink.compositeOver(under).luminance() + 0.05f) / (under.luminance() + 0.05f)
    private fun fullness(c: Color) = 1f - minOf(c.red, c.green, c.blue) / maxOf(c.red, c.green, c.blue)
    private fun calmed(c: Color): Color {
        val grey = 0.213f * c.red + 0.715f * c.green + 0.072f * c.blue
        fun part(v: Float) = ((grey + (v - grey) * CALM_COLOUR) * CALM_LIGHT).coerceIn(0f, 1f)
        return Color(part(c.red), part(c.green), part(c.blue))
    }
}
