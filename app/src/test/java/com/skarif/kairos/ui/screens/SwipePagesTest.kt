package com.skarif.kairos.ui.screens

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import com.skarif.kairos.MainActivity
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.online.onlineSong
import com.skarif.kairos.ui.components.HeadRoom
import com.skarif.kairos.ui.components.PageGlide
import com.skarif.kairos.ui.components.PartScroll
import com.skarif.kairos.ui.components.PartsPager
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.TabPager
import com.skarif.kairos.ui.components.rememberPageGlide
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

/** A sideways swipe turns the part, then the page; a shelf keeps its own until its end; the header stays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
class SwipePagesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun swipesGoWhereTheyShould() {
        lateinit var pages: PageGlide; lateinit var parts: PageGlide
        compose.setContent {
            val outer = rememberPagerState { 2 }
            pages = rememberPageGlide(outer)
            TabPager(outer, listOf("home", "library")) { r ->
                if (r == "library") Box(Modifier.fillMaxSize().testTag("library"))
                else {
                    val inner = rememberPagerState { 3 }
                    parts = rememberPageGlide(inner)
                    val lists = List(3) { rememberLazyListState() }
                    val head = remember { HeadRoom() }
                    val scrolls = remember { lists.map { l -> PartScroll(l, { if (l.firstVisibleItemIndex > 0) PartScroll.PAST else l.firstVisibleItemScrollOffset }) { l.requestScrollToItem(0, it) } } }
                    PartsPager(parts, scrolls, listOf("a", "b", "c"), head, 100, Modifier.fillMaxSize(), header = { Box(Modifier.height(200.dp).testTag("head")) { Text("Head") } }) { at ->
                        LazyColumn(Modifier.fillMaxSize().testTag("list$at"), state = lists[at]) {
                            item { head.Space() }
                            item { ShelfRow(Modifier.height(100.dp).testTag("shelf$at")) { items(6) { Box(Modifier.width(150.dp).height(100.dp).testTag("card$at-$it")) } } }
                            items(40) { Text("Row $it", Modifier.height(60.dp)) }
                        }
                    }
                }
            }
        }
        fun drag(y: Float, by: Float) { compose.onNode(isRoot()).performTouchInput { swipe(Offset(width / 2f - by / 2, y), Offset(width / 2f + by / 2, y), 120) }; compose.waitForIdle() }
        fun dp(v: Int) = v * 2f // xhdpi
        fun there(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        assertEquals("the list begins under the header", 200f, compose.onNodeWithTag("shelf0").getUnclippedBoundsInRoot().top.value, 1f)
        // On the shelf: the shelf moves, the page doesn't.
        drag(dp(250), -dp(260)); assertEquals(0f, parts.at, 0.01f)
        assertTrue("the shelf moved", !there("card0-0"))
        // To its end, and once more: now the part turns.
        repeat(4) { if (parts.at == 0f) drag(dp(250), -dp(260)) }
        assertEquals("past the shelf's end", 1f, parts.at, 0.01f)
        assertEquals(0f, pages.at, 0.01f)
        // Back at the start of its shelf, the other way turns it back.
        drag(dp(250), dp(260)); assertEquals(0f, parts.at, 0.01f)
        // On the rows, and on the header.
        drag(dp(600), -dp(260)); assertEquals(1f, parts.at, 0.01f)
        drag(dp(60), -dp(260)); assertEquals(2f, parts.at, 0.01f)
        assertEquals("the header stayed", 0f, compose.onNodeWithTag("head").getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals(0f, pages.at, 0.01f)
        // Past the last part: the next page of the dock.
        drag(dp(600), -dp(260)); assertEquals(1f, pages.at, 0.01f); assertTrue(there("library"))
        drag(dp(600), dp(260)); assertEquals(0f, pages.at, 0.01f); assertEquals("where it was", 2f, parts.at, 0.01f)
        // Scrolled, by the header too: it goes up with the list, and the part beside lines up.
        compose.onNode(isRoot()).performTouchInput { swipe(Offset(200f, dp(150)), Offset(200f, dp(20)), 400) }; compose.waitForIdle()
        assertTrue("the header went up", !there("head") || compose.onNodeWithTag("head").getUnclippedBoundsInRoot().top.value < -60f)
        drag(dp(600), dp(260)); assertEquals(1f, parts.at, 0.01f)
        assertTrue("lined up under the small bar", !there("head") || compose.onNodeWithTag("head").getUnclippedBoundsInRoot().top.value < -45f)
        // Less than half way and let go: it comes back.
        compose.onNode(isRoot()).performTouchInput { swipe(Offset(dp(250), dp(600)), Offset(dp(190), dp(600)), 1500) }; compose.waitForIdle()
        assertEquals(1f, parts.at, 0.01f)
    }
}

/** The app itself, opened and swiped through. Pictures of it go to build/looks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewPagesInAppTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun shot(name: String) {
        File("build/looks").mkdirs()
        val whole = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        File("build/looks/$name.jpg").outputStream().use { Bitmap.createScaledBitmap(whole, whole.width / 2, whole.height / 2, true).compress(Bitmap.CompressFormat.JPEG, 82, it) }
    }

    @Test fun theAppSwipes() {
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
            compose.mainClock.autoAdvance = false
            fun wait(ms: Long) { repeat((ms / 250).toInt()) { Snapshot.sendApplyNotifications(); compose.mainClock.advanceTimeBy(250); for (i in 0 until 100) { if (shadowOf(android.os.Looper.getMainLooper()).nextScheduledTaskTime.toMillis() > SystemClock.uptimeMillis()) break; shadowOf(android.os.Looper.getMainLooper()).runOneTask() }; Thread.sleep(15) } }
            ActivityScenario.launch(MainActivity::class.java).use {
                wait(6000)
                fun on(what: String) = compose.onAllNodes(hasText(what) and hasClickAction()).fetchSemanticsNodes().any { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected) == true }
                fun swipeLeft(share: Float = 0.7f, hold: Boolean = false) {
                    compose.onAllNodes(isRoot())[0].performTouchInput { down(Offset(width * 0.85f, height * 0.5f)); repeat(8) { moveBy(Offset(-width * share / 8, 0f), 16) }; if (!hold) up() }
                    if (!hold) wait(1000) else Snapshot.sendApplyNotifications()
                }
                shot("app-home")
                assertTrue("Home is open", on("Home")); assertTrue(on("For you"))
                swipeLeft(0.5f, hold = true); wait(250); shot("app-half-way")
                compose.onAllNodes(isRoot())[0].performTouchInput { up() }; wait(1000)
                shot("app-part-2"); assertTrue("the next part", !on("For you") && on("Home"))
                repeat(5) { if (on("Home")) swipeLeft() }
                shot("app-library"); assertTrue("Library after Home's parts", on("Library"))
                compose.onAllNodes(hasText("Search") and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); wait(1500)
                shot("app-search"); assertTrue(on("Search"))
                for (t in listOf(AppTemplate.STAGE, AppTemplate.LIME, AppTemplate.MIDNIGHT, AppTemplate.MONO)) { look(t); wait(2000); shot("app-${t.name.lowercase()}") }
            }
        } finally { ProxySelector.setDefault(before); watch.interrupt() }
    }
}
