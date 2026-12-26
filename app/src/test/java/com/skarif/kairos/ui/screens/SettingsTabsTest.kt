package com.skarif.kairos.ui.screens

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.SettingsIndex
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.PlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings pages are split into tabs; a search result must still land on the right one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsTabsTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun everySearchResultOpensTheTabThatHasTheRow() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PlayerApp>()
        // No playback service here: Robolectric would answer the bind with an empty one.
        org.robolectric.Shadows.shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE)
        org.robolectric.Shadows.shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaLibraryService.SERVICE_INTERFACE)
        org.robolectric.Shadows.shadowOf(app).declareComponentUnbindable(android.content.ComponentName(app, com.skarif.kairos.playback.PlaybackService::class.java))
        val vm = MainViewModel(app)
        // With another background the rows of Blur are greyed out, and say why instead of their names.
        kotlinx.coroutines.runBlocking { app.container.settings.update { it.copy(look = it.look.copy(background = com.skarif.kairos.data.BackgroundMode.BLUR)) } }
        compose.mainClock.autoAdvance = false
        compose.setContent { PlayerTheme(com.skarif.kairos.data.Settings(), null) { SettingsScreen(vm, {}, {}, {}, {}) } }
        compose.mainClock.advanceTimeBy(1000)
        val lost = mutableListOf<String>()
        for (en in SettingsIndex.entries) {
            check(compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()) { "stuck before ${en.title}; lost so far $lost; on screen: " + compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("text") { androidx.compose.ui.semantics.SemanticsProperties.Text in it.config }).fetchSemanticsNodes().take(25).map { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString().take(30) } }
            compose.onNode(hasSetTextAction()).performTextReplacement(en.title)
            compose.mainClock.advanceTimeBy(300)
            compose.onAllNodes(hasText(en.title) and hasText(en.pageLabel) and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.mainClock.advanceTimeBy(1500)
            if (compose.onAllNodesWithText(en.row, substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty()) lost += "${en.pageLabel}: ${en.title}"
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Back"))[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.mainClock.advanceTimeBy(800)
        }
        assertEquals(emptyList<String>(), lost)
    }
}
