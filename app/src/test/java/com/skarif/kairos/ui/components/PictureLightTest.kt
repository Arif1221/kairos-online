package com.skarif.kairos.ui.components

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.skarif.kairos.data.DEFAULT_BACKGROUND_GLOW
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The dark theme's backgrounds: as bright as the picture is, held back only where white words would be lost. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PictureLightTest {
    private val words = Color(0xFFF4F4F0)
    private fun contrast(under: Color) = (words.luminance() + 0.05f) / (under.luminance() + 0.05f)
    private fun plain(c: Int, w: Int = 8, h: Int = 8) = Bitmap.createBitmap(IntArray(w * h) { c }, w, h, Bitmap.Config.ARGB_8888)

    /** [c] as the page shows it: the picture, and over it its own shade. */
    private fun shown(c: Int, from: Float, most: Float): Color {
        val page = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val img = plain(c).asImageBitmap()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(page.asImageBitmap()), Size(8f, 8f)) {
            drawStill(img, 1f)
            drawStill(img, 1f, shadeOf(from, most))
        }
        return Color(page.getPixel(4, 4))
    }
    private fun scene(c: Int) = shown(c, SCENE_FROM, SCENE_MOST)
    private fun cover(c: Int) = shown(c, COVER_FROM, COVER_MOST)
    private fun grey(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test fun whatIsDarkStaysAsItIs() {
        for (c in listOf(0xFF000000, 0xFF101820, 0xFF1A2E3E, 0xFF5A1830, 0xFF204878, 0xFF585858).map { it.toInt() }) {
            assertEquals(Color(c), scene(c))
            assertEquals(Color(c), cover(c))
        }
    }

    @Test fun brightPartsAreHeldBackAndStayInOrder() {
        assertEquals(1f - SCENE_MOST, scene(grey(255)).red, 0.01f)
        assertEquals(1f - COVER_MOST, cover(grey(255)).red, 0.01f)
        for (show in listOf(::scene, ::cover)) (0..255 step 15).map { show(grey(it)).red }.zipWithNext { a, b -> assertTrue("$a then $b", b >= a - 0.005f) }
    }

    @Test fun whiteWordsReadOnAllButTheBrightest() {
        // Small words need 4.5, headings 3.
        for (v in 0..108) { assertTrue("$v", contrast(scene(grey(v))) >= 4.5f); assertTrue("$v", contrast(cover(grey(v))) >= 4.5f) }
        for (v in 0..150) { assertTrue("$v", contrast(scene(grey(v))) >= 3f); assertTrue("$v", contrast(cover(grey(v))) >= 3f) }
    }

    @Test fun theSlidersStillWork() {
        assertEquals(1f, shadeStrength(DEFAULT_BACKGROUND_GLOW, 1f), 0.001f)
        assertEquals(0f, shadeStrength(DEFAULT_BACKGROUND_GLOW, 0f), 0f)
        assertTrue(shadeStrength(1f, 1f) < 0.2f)
        assertTrue(shadeStrength(0f, 1f) > 1.4f)
    }

    @Test fun blurringTakesNoLight() {
        val w = 40; val h = 60
        val rnd = java.util.Random(3)
        val px = IntArray(w * h) { grey(rnd.nextInt(40)) }
        val before = px.map { it and 255 }.average()
        val tmp = IntArray(px.size)
        for (r in listOf(5, 5)) { boxPass(px, tmp, w, r, horizontal = true, h); boxPass(tmp, px, w, r, horizontal = false, h) }
        val after = px.map { it and 255 }.average()
        assertTrue("$before to $after", abs(after - before) < 0.6) // two levels were lost here
        assertTrue(px.all { it ushr 24 == 255 })
    }
}
