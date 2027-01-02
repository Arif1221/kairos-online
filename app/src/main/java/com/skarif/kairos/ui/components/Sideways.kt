package com.skarif.kairos.ui.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/*
 * Why this exists: a scrolling list that is still moving (gliding after a flick, or settling) takes
 * the next touch at once, with no slop and in every direction: Compose's scrollable starts dragging
 * immediately while its state "isScrollInProgress". So right after a flick, a sideways swipe on a
 * shelf, a row or the player's cover was eaten by the list and only nudged it up or down; sideways
 * worked again only once the list had come fully to rest. That was the "it still feels a bit stuck".
 *
 * The fix: things that move sideways look at the touch first (the Initial pass, before the list) and,
 * once it is clearly sideways, claim it. The moving list then sees a consumed touch, stops, and
 * lets go. Anything steeper than 45° is left alone, so the list scrolls as before.
 */

/**
 * Watches every touch on this element before the lists around it do. Once the finger has moved past
 * the touch slop and more sideways than up/down, the gesture is ours: [onStart], then [onDrag] with
 * each sideways step, then [onEnd] with the sideways speed (px/s) when the finger lifts.
 */
suspend fun PointerInputScope.detectSidewaysFirst(
    onStart: () -> Unit = {},
    onDrag: (dx: Float) -> Unit,
    onEnd: (velocityX: Float) -> Unit,
    onCancel: () -> Unit = {},
    /** Asked once, with the way it goes: no leaves the swipe to the page around it. */
    wanted: (dx: Float) -> Boolean = { true },
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val slop = viewConfiguration.touchSlop
        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
        var total = Offset.Zero
        var mine = false
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val ch = ev.changes.firstOrNull { it.id == down.id }
            if (ch == null) { if (mine) onCancel(); return@awaitEachGesture }
            if (!ch.pressed) break
            // Something inside already took it (a seek bar, a nested shelf): not ours.
            if (!mine && ch.isConsumed) return@awaitEachGesture
            val d = ch.positionChange()
            tracker.addPosition(ch.uptimeMillis, ch.position)
            if (!mine) {
                total += d
                if (total.getDistance() < slop) continue
                if (abs(total.x) <= abs(total.y)) return@awaitEachGesture // up/down: the list's
                if (!wanted(total.x)) return@awaitEachGesture
                mine = true
                onStart()
                // Start from where the finger is now, less the slop, so nothing jumps.
                onDrag(total.x - sign(total.x) * slop)
            } else {
                onDrag(d.x)
            }
            ch.consume()
        }
        if (mine) onEnd(tracker.calculateVelocity().x)
    }
}

/** Makes a sideways-scrolling [state] take sideways swipes even while the page around it is still moving. */
@Composable
fun Modifier.sidewaysFirst(state: ScrollableState, fling: FlingBehavior): Modifier {
    val scope = rememberCoroutineScope()
    val currentFling by rememberUpdatedState(fling)
    return pointerInput(state) {
        detectSidewaysFirst(
            onStart = { scope.launch { state.stopScroll() } },
            onDrag = { dx -> state.dispatchRawDelta(-dx) },
            onEnd = { v -> scope.launch { state.scroll { with(currentFling) { performFling(-v) } } } },
            // At its end already: the swipe turns the page instead.
            wanted = { dx -> if (dx < 0) state.canScrollForward else state.canScrollBackward },
        )
    }
}

/**
 * The app's horizontal shelf: a [LazyRow] whose sideways swipes always work, also right after a
 * flick of the page it sits in (see [sidewaysFirst]).
 */
@Composable
fun ShelfRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    content: LazyListScope.() -> Unit,
) {
    LazyRow(
        modifier.sidewaysFirst(state, flingBehavior),
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = verticalAlignment,
        flingBehavior = flingBehavior,
        content = content,
    )
}
