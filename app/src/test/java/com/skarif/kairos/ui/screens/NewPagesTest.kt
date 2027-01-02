package com.skarif.kairos.ui.screens

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.ThemeMode
import com.skarif.kairos.online.CAN
import com.skarif.kairos.online.ListenTogether
import com.skarif.kairos.online.Persona
import com.skarif.kairos.online.Picture
import com.skarif.kairos.online.RemotePc
import com.skarif.kairos.online.RemoteView
import com.skarif.kairos.online.TogetherInvite
import com.skarif.kairos.online.onlineSong
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.PlayerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The PC's player, My devices, the profile and a room with names open and draw, dark and light. Pictures of them go to build/looks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewPagesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Suppress("UNCHECKED_CAST")
    private fun <T> set(owner: Any, field: String, v: T) { (owner.javaClass.getDeclaredField(field).apply { isAccessible = true }.get(owner) as MutableStateFlow<T>).value = v }
    private fun shot(name: String) {
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1500)
        val roots = compose.onAllNodes(isRoot())
        val sizes = roots.fetchSemanticsNodes().map { it.size }
        check(sizes.any { it.width > 0 && it.height > 0 }) { "$name drew nothing: $sizes" }
        File("build/looks").mkdirs()
        val whole = roots[0].captureToImage().asAndroidBitmap()
        val b = Bitmap.createScaledBitmap(whole, whole.width / 2, whole.height / 2, true)
        File("build/looks/$name.jpg").outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 82, it) }
    }

    @Test fun theNewPagesDraw() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PlayerApp>()
        shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE)
        shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaLibraryService.SERVICE_INTERFACE)
        shadowOf(app).declareComponentUnbindable(android.content.ComponentName(app, com.skarif.kairos.playback.PlaybackService::class.java))
        runBlocking { app.container.settings.update { it.copy(myName = "Arif", myPicture = "MOON", myColour = 3) } }
        val vm = MainViewModel(app)
        val pc = RemotePc(TogetherInvite.create(), "BX-LAPTOP")
        val songs = listOf("Blue Hour", "Paper Boats", "Kites over the river, a long name that has to end somewhere", "Slow Train", "Harbour", "Northern Light").mapIndexed { i, t -> onlineSong("song000000$i", t, listOf("Mira Sen", "The Lanterns")[i % 2], 214_000L + i * 1000, "", null) }
        set(vm.remote, "_pcs", listOf(pc))
        set(vm.remote, "_view", RemoteView(pc, songs[1], false, 61_000, 215_000, 0.6f, 1, SystemClock.elapsedRealtime(), songs, 0, shuffle = true, repeat = "all", liked = true, can = CAN.toSet()))
        set<List<Persona>>(app.container.together, "_people", listOf(
            Persona(vm.togetherMe, "Arif", Picture.MOON, 3, "android", true), Persona("b", "Rahul", Picture.LETTER, 1, "windows"), Persona("c", "Priya", Picture.entries[2], 5, "android"), Persona("d", "", Picture.LETTER, 0),
        ))
        set<ListenTogether.Mode>(app.container.together, "_mode", ListenTogether.Mode.Hosting(TogetherInvite.create()))

        var look by mutableStateOf(Settings())
        var page by mutableStateOf<@Composable () -> Unit>({})
        compose.mainClock.autoAdvance = false
        compose.setContent { key(look, page) { PlayerTheme(look, null) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { page() } } } }
        fun tap(what: String) = compose.onAllNodes((hasContentDescription(what, substring = true) or hasText(what, substring = true)) and hasClickAction())[0].performSemanticsAction(SemanticsActions.OnClick)
        val looks = mapOf("dark" to Settings(themeMode = ThemeMode.DARK), "light" to Settings(themeMode = ThemeMode.LIGHT), "midnight" to Settings().let { it.copy(look = it.look.copy(template = AppTemplate.MIDNIGHT)) })
        for ((n, l) in looks) {
            look = l
            page = { LaptopScreen(vm, {}, {}, {}, {}) }
            shot("laptop-$n")
            assertTrue(compose.onAllNodesWithText("Paper Boats").fetchSemanticsNodes().isNotEmpty())
            tap("Up next on"); Snapshot.sendApplyNotifications(); compose.mainClock.advanceTimeBy(1500)
            assertTrue("the queue opened", compose.onAllNodesWithText("Save as playlist").fetchSemanticsNodes().isNotEmpty())
            // The sheet's window can't be photographed here, what is on it can.
            page = { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(P.colors.sheet.copy(alpha = 1f))) { BothQueues(vm, vm.remote.view.value!!, {}, {}, {}) } }
            shot("queue-$n")
            page = { DevicesScreen(vm, {}) }; shot("devices-$n")
            page = { ProfileScreen(vm, {}) }; shot("profile-$n")
            page = { TogetherScreen(vm, "", {}) }; shot("room-$n")
            assertTrue(compose.onAllNodesWithText("Rahul", substring = true).fetchSemanticsNodes().isNotEmpty())
        }
    }
}
