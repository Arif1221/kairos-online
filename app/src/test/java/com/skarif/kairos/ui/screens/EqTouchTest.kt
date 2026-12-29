package com.skarif.kairos.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.Settings
import com.skarif.kairos.ui.components.EqCurve
import com.skarif.kairos.ui.theme.PlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A finger that scrolls the equalizer's page, or only brushes it, changes nothing on it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w392dp-h800dp-xhdpi")
class EqTouchTest {
    @get:Rule val compose = createComposeRule()

    private val flat = List(10) { 0f }
    private var gains by mutableStateOf(flat)
    private var band by mutableIntStateOf(6)
    private var bass by mutableFloatStateOf(0f)
    private val scroll = ScrollState(0)

    private fun page() = compose.setContent {
        PlayerTheme(Settings(), null) {
            Column(Modifier.verticalScroll(scroll)) {
                EqCurve(gains, List(10) { "$it" }, band, { band = it }, {}, { i, g -> gains = gains.toMutableList().also { it[i] = g } }, {}, {})
                LookSlider("Bass", "", bass, -10f..10f) { bass = it }
                Spacer(Modifier.height(2000.dp))
            }
        }
    }

    private fun curve(touch: TouchInjectionScope.() -> Unit) { compose.onNode(hasContentDescription("Equalizer curve", substring = true)).performTouchInput(touch); compose.waitForIdle() }
    private fun slider(touch: TouchInjectionScope.() -> Unit) {
        compose.onNode(SemanticsMatcher("slider") { n -> n.config.getOrElseNullable(SemanticsProperties.ProgressBarRangeInfo) { null }?.range == -10f..10f }).performTouchInput(touch)
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
    }
    private fun TouchInjectionScope.go(from: Offset, by: Offset, hold: Long = 0) {
        down(from); if (hold > 0) advanceEventTime(hold)
        repeat(10) { moveBy(by / 10f, 16) }; up()
    }
    /** The middle of band [i]: the dB numbers take 26 dp on the left. */
    private fun TouchInjectionScope.knob(i: Int) = (26 * density).let { Offset(it + (width - it) * (i + 0.5f) / 10, height / 2f) }

    @Test fun scrollingOverTheCurveChangesNothing() {
        page()
        curve { go(knob(2), Offset(0f, -200f)) } // starts right on a point
        assertEquals(flat, gains); assertTrue("${scroll.value}", scroll.value > 100)
    }

    @Test fun aHeldPointMovesAloneAndWithoutAJump() {
        page()
        curve { go(knob(2) + Offset(0f, 20f), Offset(60f, -(height - 32 * density) / 4), hold = 200) } // a quarter of its 24 dB, and into the next band
        assertEquals(6f, gains[2], 0.6f); assertEquals(flat.drop(3), gains.drop(3)); assertEquals(2, band); assertEquals(0, scroll.value)
    }

    @Test fun aSidewaysStrokeDraws() {
        page()
        curve { go(knob(1) - Offset(0f, 100f), Offset(400f, 0f)) }
        assertTrue("$gains", gains.count { it > 2f } >= 4); assertEquals(0, scroll.value)
    }

    @Test fun aSliderIgnoresTapsAndScrollsAndFollowsADrag() {
        page()
        slider { down(Offset(width * 0.9f, height / 2f)); up() }
        assertEquals(0f, bass, 0f)
        slider { go(Offset(width * 0.9f, height / 2f), Offset(0f, -200f)) }
        assertEquals(0f, bass, 0f); assertTrue("${scroll.value}", scroll.value > 100)
        slider { go(Offset(width * 0.9f, height / 2f), Offset(-width * 0.25f, 0f)) }
        assertEquals(-5f, bass, 1f) // less the little way before it counts as a drag
    }
}
