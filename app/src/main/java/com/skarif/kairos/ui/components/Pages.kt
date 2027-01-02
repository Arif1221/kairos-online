package com.skarif.kairos.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import com.skarif.kairos.ui.motion.Motion
import kotlinx.coroutines.flow.filter
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Pages you swipe between: the dock's pages, and the parts of a page behind its words. What marks the
 * open one (the dock's pill, the words' pill) reads [PageGlide.at] and so moves with the finger.
 *
 * A sideways swipe belongs to what it starts on, if that moves sideways itself: a shelf until it is at
 * its end, a record, a song row. Everywhere else it turns the part, and past the last part the page.
 */

/** The pages of a [pager], and where between them you are. */
class PageGlide(val pager: PagerState) {
    private val own = Animatable(0f)
    private var jumping by mutableStateOf(false)
    /** Called before the page changes by a tap. */
    internal var before: () -> Unit = {}

    /** 1.5: half way from the second page to the third. */
    val at: Float get() = if (jumping) own.value else pager.currentPage + pager.currentPageOffsetFraction

    /** To [page]: the one beside this slides in; one further off is there at once, not the ones between, and only the mark travels. */
    suspend fun go(page: Int) {
        if (page == pager.currentPage && abs(pager.currentPageOffsetFraction) < 0.001f) return
        before()
        if (abs(page - at) <= 1.01f) { pager.animateScrollToPage(page, animationSpec = Motion.sheet()); return }
        own.snapTo(at); jumping = true
        try { pager.scrollToPage(page); own.animateTo(page.toFloat(), Motion.spatial()) } finally { jumping = false }
    }
}

@Composable
fun rememberPageGlide(pager: PagerState) = remember(pager) { PageGlide(pager) }

/** Where each page's button is, so that the mark can be drawn on its way from one to the next. */
class Marks {
    private val boxes = mutableStateMapOf<Any, Rect>()
    fun of(key: Any) = Modifier.onPlaced { boxes[key] = Rect(it.positionInParent(), it.size.toSize()) }
    /** Between two buttons of [keys]; null where there is none to mark. */
    fun at(keys: List<Any>, at: Float): Rect? {
        if (at.isNaN() || keys.isEmpty()) return null
        val to = at.coerceIn(0f, keys.lastIndex.toFloat())
        val a = boxes[keys[floor(to).toInt()]] ?: return null
        val b = boxes[keys[(floor(to).toInt() + 1).coerceAtMost(keys.lastIndex)]] ?: a
        return lerp(a, b, to - floor(to))
    }
}

@Composable
private fun flings(pager: PagerState) = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Motion.sheet(), snapPositionalThreshold = 0.35f)

/** The dock's pages side by side. */
@Composable
fun TabPager(pager: PagerState, pages: List<String>, content: @Composable (String) -> Unit) {
    val backdrop = LocalBackdrop.current
    val moving = pager.isScrollInProgress
    // As when pages are pushed: the living background holds still, and each page is one picture.
    LaunchedEffect(moving) { if (moving) backdrop.holdStill() }
    HorizontalPager(pager, Modifier.fillMaxSize(), key = { pages[it] }, flingBehavior = flings(pager)) { i ->
        Box(
            Modifier.fillMaxSize().graphicsLayer { clip = true; compositingStrategy = if (pager.isScrollInProgress) CompositingStrategy.Offscreen else CompositingStrategy.Auto },
            propagateMinConstraints = true,
        ) { content(pages[i]) }
    }
}

/** How far one part's list has scrolled: pixels while its first item (the room for the header) shows, else [PAST]. */
class PartScroll(val state: ScrollableState, val at: () -> Int, val set: (Int) -> Unit) { companion object { const val PAST = Int.MAX_VALUE } }

/**
 * The parts of a page side by side under one [header] that stays where it is and scrolls with the open part.
 * Each part's list begins with a [HeadRoom]. [bar]: scrolled this far, the small bar is there in the header's place.
 */
@Composable
fun PartsPager(glide: PageGlide, scrolls: List<PartScroll>, keys: List<Any>, head: HeadRoom, bar: Int, modifier: Modifier = Modifier, header: (@Composable () -> Unit)?, part: @Composable (Int) -> Unit) {
    val pager = glide.pager
    // The part that comes in lines up with this one: under the header as it stands, or under the small bar.
    fun lineUp() {
        val now = scrolls.getOrNull(pager.currentPage)?.at?.invoke() ?: return
        scrolls.forEachIndexed { i, s ->
            if (i == pager.currentPage) return@forEachIndexed
            if (now <= bar) { if (s.at() != now) s.set(now) } else if (s.at() <= bar) s.set(bar + 1)
        }
    }
    SideEffect { glide.before = ::lineUp }
    LaunchedEffect(pager, scrolls) { snapshotFlow { pager.isScrollInProgress }.filter { it }.collect { lineUp() } }
    val fling = flings(pager)
    Layout(
        {
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { keys[it] }, flingBehavior = fling) { i -> part(i) }
            if (header != null) Box(
                // Not part of a list, so a finger on it moves the list, or the pages, from here.
                Modifier.fillMaxWidth()
                    .scrollable(pager, Orientation.Horizontal, reverseDirection = true, flingBehavior = fling)
                    .then(scrolls.getOrNull(pager.currentPage)?.let { Modifier.scrollable(it.state, Orientation.Vertical, reverseDirection = true) } ?: Modifier),
            ) { header() }
        },
        modifier,
    ) { m, limits ->
        val top = m.getOrNull(1)?.measure(limits.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        head.height = top?.height ?: 0
        val pages = m[0].measure(limits)
        layout(pages.width, pages.height) {
            pages.place(0, 0)
            val at = glide.at.coerceIn(0f, (scrolls.size - 1).coerceAtLeast(0).toFloat())
            fun up(i: Int) = minOf(scrolls.getOrNull(i)?.at?.invoke() ?: 0, head.height)
            val a = floor(at).toInt(); val k = at - a
            val shift = (up(a) * (1 - k) + (if (k > 0f) up(a + 1) * k else 0f)).roundToInt()
            if (shift < head.height) top?.place(0, -shift)
        }
    }
}

/** The room a list leaves at its top for the header over it. */
class HeadRoom {
    var height by mutableIntStateOf(0)
    @Composable fun Space() = Spacer(Modifier.fillMaxWidth().layout { m, c -> m.measure(c.copy(minHeight = 0, maxHeight = 0)).let { layout(it.width, height) {} } })
}
