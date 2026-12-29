package com.skarif.kairos.ui.screens

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.ThemeMode
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.PlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w392dp-h800dp-xhdpi")
class MenuThemeTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    /** Changing the theme in the menu leaves it open where it is: it was built anew and slid in again. */
    @Test fun theMenuStaysOpenWhenTheThemeChanges() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PlayerApp>()
        for (x in listOf(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE, androidx.media3.session.MediaLibraryService.SERVICE_INTERFACE)) shadowOf(app).declareActionUnbindable(x)
        shadowOf(app).declareComponentUnbindable(android.content.ComponentName(app, com.skarif.kairos.playback.PlaybackService::class.java))
        val vm = MainViewModel(app)
        val theme = mutableStateOf(ThemeMode.DARK)
        compose.mainClock.autoAdvance = false
        compose.setContent { PlayerTheme(Settings(themeMode = theme.value), null) { MenuDrawer(vm, "home", {}) {} } }
        fun left() = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot().left
        compose.mainClock.advanceTimeBy(2000)
        val open = left()
        assertTrue("$open", open > 0.dp)
        for (next in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            theme.value = next
            repeat(3) { compose.mainClock.advanceTimeByFrame(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals("$next", open.value, left().value, 0.5f) }
        }
    }
}
