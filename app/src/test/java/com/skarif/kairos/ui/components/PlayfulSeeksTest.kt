package com.skarif.kairos.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.ThemeMode
import com.skarif.kairos.ui.theme.PlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every line and playful bar really draws, at the very start and end too, and a drag seeks once, on release. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h1600dp")
class PlayfulSeeksTest {
    @get:Rule val compose = createComposeRule()

    @Test fun drawAtBothEnds() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PlayerTheme(Settings(), null) {
                Column {
                    SeekStyle.entries.filter { it.flat }.forEach { s ->
                        for (p in listOf(0f, 1f)) SeekPreview(s, SeekMotion.NORMAL, Modifier.fillMaxWidth(), 64.dp, progress = p)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(300)
        compose.onRoot().captureToImage()
    }

    /** It kept the colours of the first song. */
    @Test fun theBarTakesTheColourOfTheNextSong() {
        val themes = listOf(ThemeMode.DARK, ThemeMode.LIGHT)
        val s = mutableStateOf(Settings(colorFromArt = false))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PlayerTheme(s.value, null) { SceneSeek(mutableLongStateOf(100_000L), 200_000L, 7L, {}, SeekStyle.WAVE, SeekMotion.NORMAL, Modifier.width(300.dp)) }
        }
        fun redness(theme: ThemeMode, colour: Int): Float {
            compose.runOnUiThread { s.value = s.value.copy(themeMode = theme, fixedColor = colour) }
            // The colour, then what is drawn with it: each needs the change before it to arrive.
            repeat(3) { compose.waitForIdle(); compose.mainClock.advanceTimeBy(500) }
            val p = compose.onNodeWithContentDescription("Seek bar").captureToImage().toPixelMap()
            var sum = 0f
            for (y in 0 until p.height step 4) for (x in 0 until p.width step 4) sum += p[x, y].red - p[x, y].blue
            return sum
        }
        for (t in themes) {
            val red = redness(t, 0xFFD03030.toInt()); val blue = redness(t, 0xFF3050D0.toInt())
            assertTrue("$t: $red, then $blue", red > blue + 20f)
        }
    }

    @Test fun dragSeeksOnceOnRelease() {
        val seeks = mutableListOf<Long>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PlayerTheme(Settings(), null) {
                SceneSeek(mutableLongStateOf(0L), 200_000L, 7L, { seeks += it }, SeekStyle.BALLOON, SeekMotion.NORMAL, Modifier.width(300.dp), playing = true)
            }
        }
        compose.mainClock.advanceTimeBy(100)
        val bar = compose.onNodeWithContentDescription("Seek bar")
        bar.performTouchInput { down(Offset(width * 0.1f, centerY)); moveTo(Offset(width * 0.3f, centerY)); moveTo(Offset(width * 0.5f, centerY)) }
        compose.mainClock.advanceTimeBy(200)
        compose.onRoot().captureToImage()
        assertEquals(emptyList<Long>(), seeks)
        bar.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(3000)
        assertEquals(1, seeks.size)
        assertEquals(100_000f, seeks[0].toFloat(), 2_000f)
    }
}
