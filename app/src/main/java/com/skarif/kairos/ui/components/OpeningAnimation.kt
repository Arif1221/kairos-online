package com.skarif.kairos.ui.components

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.skarif.kairos.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** The launch screen's colour (values-v31 themes): the opening starts on the same frame the phone shows. */
private val OPENING_BG = Color(0xFF121211)
private val GLOW = listOf(Color(0xFF2A0F5C), Color(0xFF8A1E78), Color(0xFFF0713C))
private val RING = Color(0xFFFF5FA8)
private val ARM = Color(0xFFCFD3DA)

/** Above 0 while the opening covers the page, for what must not show over it. */
object OpeningOn {
    var count by androidx.compose.runtime.mutableIntStateOf(0)
}

/**
 * Needle drop: the launcher's record spins up, the tonearm swings in and lands (one light tick),
 * sound rings ripple out, and the label's colours grow to fill the screen before it fades onto the app.
 * The record is drawn exactly where and how big the phone's launch screen draws it (288 dp, centred).
 * Building the app's first screen blocks the main thread for a second or so, which froze the animation when
 * it ran alongside: so the app is only composed once the bloom covers the screen ([onCovered]), and the fade
 * waits for [ready] plus two drawn frames. With animations off it only fades.
 */
@Composable
fun OpeningAnimation(
    ready: Boolean, haptics: Boolean, onCovered: () -> Unit,
    /** Set when the phone's launch screen played the needle drop: carry on from its record's angle, arm down. */
    fromAngle: Float? = null, onShown: () -> Unit = {}, onDone: () -> Unit,
) {
    DisposableEffect(Unit) { OpeningOn.count++; onDispose { OpeningOn.count-- } }
    val context = LocalContext.current
    val view = LocalView.current
    val still = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val isReady = rememberUpdatedState(ready)
    val spin = remember { Animatable(fromAngle ?: 0f) }
    val arm = remember { Animatable(if (fromAngle != null) 1f else 0f) }
    val rings = remember { Animatable(0f) }
    val bloom = remember { Animatable(0f) }
    val shown = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (fromAngle != null) {
            // This frame now shows what the launch screen showed: take it away, then ring and bloom.
            withFrameNanos { }
            onShown()
            if (!still) {
                launch { spin.animateTo(fromAngle + 160f, tween(700, easing = LinearEasing)) }
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                launch { rings.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
                delay(180)
                bloom.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            }
            shown.animateTo(0f, tween(if (still) 160 else 300))
            onDone()
            return@LaunchedEffect
        }
        if (!still) {
            // Turning from the first frame, at about a record's 33 rpm, so it never reads as a still picture.
            launch { spin.animateTo(560f, tween(2400, easing = LinearEasing)) }
            launch { delay(80); arm.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            delay(500)
            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            launch { rings.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
            delay(260)
            bloom.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        onCovered()
        snapshotFlow { isReady.value }.first { it }
        // The app's first frames are the slow ones: let them draw behind the colour before fading.
        repeat(2) { withFrameNanos { } }
        shown.animateTo(0f, tween(if (still) 160 else 300))
        onDone()
    }
    Opening(spin.asState(), arm.asState(), rings.asState(), bloom.asState(), shown.asState())
}

@Composable
private fun Opening(spin: State<Float>, arm: State<Float>, rings: State<Float>, bloom: State<Float>, shown: State<Float>) {
    // Sizes from the icon's 108-unit canvas drawn at 288 dp: the record is 31 units round, its label 12.6.
    val iconDp = 288.dp
    Box(
        Modifier.fillMaxSize().clearAndSetSemantics {}.graphicsLayer { alpha = shown.value }.background(OPENING_BG),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = iconDp.toPx() / 108f
            val recordR = 31f * unit
            for (i in 0 until 3) {
                val k = (rings.value * 1.5f - i * 0.25f).coerceIn(0f, 1f)
                if (k <= 0f || k >= 1f) continue
                drawCircle(RING.copy(alpha = (1f - k) * 0.6f), recordR * (1.08f + k * 0.9f), center, style = Stroke(2.dp.toPx()))
            }
        }
        Image(
            painterResource(R.drawable.ic_launcher_record), null,
            Modifier.size(iconDp).graphicsLayer { rotationZ = spin.value },
        )
        Canvas(Modifier.fillMaxSize()) {
            val unit = iconDp.toPx() / 108f
            val recordR = 31f * unit
            val labelR = 12.6f * unit
            // The tonearm: a pivot up and to the right of the record, swinging from rest onto the outer grooves.
            val armAlpha = (1f - bloom.value * 2f).coerceIn(0f, 1f)
            if (armAlpha > 0f) {
                // The same arm as the launch screen's (avd_opening), in the icon's 108 units: pivot (78,31), needle (70,47).
                fun at(x: Float, y: Float) = Offset(center.x + (x - 54f) * unit, center.y + (y - 54f) * unit)
                val pivot = at(78f, 31f)
                rotate(-60f * (1f - arm.value), pivot) {
                    val bend = at(78f, 39f)
                    val needle = at(70f, 47f)
                    val tube = Path().apply { moveTo(pivot.x, pivot.y); lineTo(bend.x, bend.y); lineTo(needle.x, needle.y) }
                    drawPath(tube, ARM.copy(alpha = armAlpha), style = Stroke(2.2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawCircle(ARM.copy(alpha = armAlpha), 1.4f * unit, needle)
                }
                drawCircle(ARM.copy(alpha = armAlpha), 3.2f * unit, pivot)
                drawCircle(OPENING_BG.copy(alpha = armAlpha), 1.2f * unit, pivot)
            }
            // The label's colours grow until they fill the screen.
            if (bloom.value > 0f) {
                val far = hypot(size.width, size.height) / 2f
                val r = labelR + (far - labelR) * bloom.value
                drawCircle(
                    Brush.linearGradient(GLOW, Offset(center.x - r, center.y - r), Offset(center.x + r, center.y + r)),
                    r, center,
                )
            }
        }
    }
}
