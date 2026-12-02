package com.skarif.kairos.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.skarif.kairos.data.Settings
import com.skarif.kairos.ui.screens.PickRow
import com.skarif.kairos.ui.theme.PlayerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The picker's playlist row on screen: shows the name and count, ticks on tap, says when it has some. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PickRowUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tapTicksAndUnticks() {
        compose.setContent {
            var on by mutableStateOf(false)
            PlayerTheme(Settings(), null) {
                PickRow("Road trip", 12, on = on, partial = false, pinned = false, onToggle = { on = it }) {}
            }
        }
        compose.onNodeWithText("Road trip").assertExists()
        compose.onNodeWithText("12 songs").assertExists()
        val row = compose.onNodeWithText("Road trip", useUnmergedTree = false)
        row.assertIsOff()
        row.performClick()
        row.assertIsOn()
        row.performClick()
        row.assertIsOff()
    }

    @Test fun partialSaysSo() {
        compose.setContent {
            PlayerTheme(Settings(), null) {
                PickRow("Gym", 3, on = false, partial = true, pinned = true, onToggle = {}) {}
            }
        }
        compose.onNodeWithText("3 songs · has some of these").assertExists()
    }
}
