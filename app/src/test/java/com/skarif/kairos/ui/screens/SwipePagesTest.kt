package com.skarif.kairos.ui.screens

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.components.HeadRoom
import com.skarif.kairos.ui.components.PageGlide
import com.skarif.kairos.ui.components.PartScroll
import com.skarif.kairos.ui.components.PartsPager
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.TabPager
import com.skarif.kairos.ui.components.rememberPageGlide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
