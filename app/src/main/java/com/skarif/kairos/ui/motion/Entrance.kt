package com.skarif.kairos.ui.motion

import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.SeekMotion
import kotlinx.coroutines.delay

/** Only the first few items of a list are staggered, so a long list never waits to appear. */
private const val STAGGER_LIMIT = 8
private const val STAGGER_STEP_MS = 40L
/** Items that first appear this long after their page opened (scrolled in, results loaded) are simply there. */
private const val ARRIVAL_WINDOW_MS = 600L

/** When the current page opened (set by ScreenBackground), so only what is there on arrival animates in. */
val LocalPageOpenedAt = androidx.compose.runtime.staticCompositionLocalOf<Long?> { null }

/**
 * Fades an item in while it drifts up (or in from the side) a moment after the ones before it, on
 * [Motion.spatial]. Only a few items per screen, and only the first time: it is arrival, not decoration.
 * It plays once per item: [rememberSaveable] remembers that it has, so an item that scrolls out
 * of a lazy list and back, or a tab you return to, is simply there instead of animating again.
 * Items past [STAGGER_LIMIT] are not animated at all.
 *
 * The movement is applied in the graphics layer, so it costs no recomposition and no re-layout.
 */
@Composable
fun Modifier.staggerIn(
    index: Int,
    offsetY: Dp = 14.dp,
    offsetX: Dp = 0.dp,
    startScale: Float = 1f,
    // Animation = Still: no entrance at all — the item is simply there.
    motion: SeekMotion = SeekMotion.NORMAL,
): Modifier {
    if (index >= STAGGER_LIMIT) return this
    val opened = LocalPageOpenedAt.current
    // Scrolled into view later: no entrance, so a list never animates some rows and not others.
    val late = remember { opened != null && android.os.SystemClock.uptimeMillis() - opened > ARRIVAL_WINDOW_MS }
    val still = motion == SeekMotion.STILL || late
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played || still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played && !still) {
            delay(index.coerceAtLeast(0) * STAGGER_STEP_MS)
            progress.animateTo(1f, Motion.spatial())
            played = true
        }
    }
    val density = LocalDensity.current
    val dy = with(density) { offsetY.toPx() }
    val dx = with(density) { offsetX.toPx() }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        // No offscreen buffer: cheaper, and it would cut off the soft shadow outside the item until the fade ends.
        compositingStrategy = CompositingStrategy.ModulateAlpha
        translationY = (1f - p) * dy
        translationX = (1f - p) * dx
        if (startScale != 1f) {
            val s = startScale + (1f - startScale) * p
            scaleX = s; scaleY = s
        }
    }
}

