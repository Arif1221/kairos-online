package com.skarif.kairos.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.online.onlineSong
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
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/** The app itself, opened and swiped through. Pictures of it go to build/looks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DarkLooksTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun shot(name: String) {
        File("build/looks").mkdirs()
        val whole = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        File("build/looks/$name.jpg").outputStream().use { Bitmap.createScaledBitmap(whole, whole.width / 2, whole.height / 2, true).compress(Bitmap.CompressFormat.JPEG, 82, it) }
    }

    @Test fun darkAndSound() {
        // Stuck for two minutes: says where, instead of holding up the build.
        val here = Thread.currentThread()
        val watch = Thread { try { Thread.sleep(120_000); println("STUCK at\n" + here.stackTrace.joinToString("\n")); Runtime.getRuntime().halt(3) } catch (_: InterruptedException) { } }.apply { isDaemon = true; start() }
        val before = ProxySelector.getDefault()
        // Nothing here may reach YouTube.
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?) = listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 9)))
            override fun connectFailed(uri: URI?, sa: SocketAddress?, e: java.io.IOException?) = Unit
        })
        try {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PlayerApp>()
            shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE)
            shadowOf(app).declareActionUnbindable(androidx.media3.session.MediaLibraryService.SERVICE_INTERFACE)
            shadowOf(app).declareComponentUnbindable(android.content.ComponentName(app, com.skarif.kairos.playback.PlaybackService::class.java))
            val songs = listOf("Blue Hour", "Paper Boats", "Kites", "Slow Train", "Harbour", "Northern Light").mapIndexed { i, t -> onlineSong("song000000$i", t, "Mira Sen", 214_000L, "", null) }
            fun look(t: AppTemplate) = runBlocking { app.container.settings.update { it.copy(onboarded = true, dailyCount = 2, look = it.look.copy(template = t, news = com.skarif.kairos.data.NEWS)) } }
            runBlocking { app.container.db.songs().upsertAll(songs) }
            look(AppTemplate.KAIROS)
            fun set(f: (com.skarif.kairos.data.Settings) -> com.skarif.kairos.data.Settings) = runBlocking { app.container.settings.update { f(it) } }
            set { it.copy(songFadeSeconds = 6, evenLoudness = true, pureBlack = false, themeMode = com.skarif.kairos.data.ThemeMode.DARK) }
            compose.mainClock.autoAdvance = false
            fun wait(ms: Long) { repeat((ms / 250).toInt()) { Snapshot.sendApplyNotifications(); compose.mainClock.advanceTimeBy(250); Thread.sleep(15) } }
            val vm = com.skarif.kairos.ui.MainViewModel(app)
            val panel = androidx.compose.runtime.mutableStateOf(false)
            compose.setContent {
                if (!panel.value) com.skarif.kairos.PlayerRoot("home", vm)
                else com.skarif.kairos.ui.theme.PlayerTheme(com.skarif.kairos.data.Settings(themeMode = com.skarif.kairos.data.ThemeMode.DARK), null) {
                    androidx.compose.foundation.layout.Column(
                        androidx.compose.ui.Modifier.background(com.skarif.kairos.ui.theme.P.colors.sheet).fillMaxSize().padding(18.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
                    ) { SoundPanel(vm, {}, {}) }
                }
            }
            wait(6000); shot("dark-home")
            set { it.copy(pureBlack = true) }; wait(2000); shot("pure-home-scene")
            set { it.copy(blurBackground = false) }; wait(1500); shot("pure-home")
            compose.onAllNodes(hasText("Library") and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); wait(1500); shot("pure-library")
            panel.value = true; wait(2000); shot("sound-panel")
            compose.onAllNodes(hasText("Softer vocals"))[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); wait(500)
            assertTrue("vocals are softer", runBlocking { app.container.settings.settings.first() }.softVocals)
            // Other tests in this process start from what Kairos comes with.
            runBlocking { app.container.settings.update { com.skarif.kairos.data.Settings() } }
        } finally { ProxySelector.setDefault(before); watch.interrupt() }
    }
}
