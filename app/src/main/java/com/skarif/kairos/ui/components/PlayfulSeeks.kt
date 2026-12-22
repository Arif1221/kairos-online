package com.skarif.kairos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.SeekStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The playful seek bars (docs/mockups/playful-seekbars.html), and the plain Line: one shape in the album's
 * colour that reacts to how the bar is dragged. Same gestures and previews as the other simple bars.
 */

/**
 * How hard the bar is being dragged, on a spring: about -1 (fast left) to 1 (fast right). It overshoots and
 * settles after the finger stops, which is what makes the liquid slosh and the balloon trail behind.
 */
@Stable
internal class SeekSway {
    var value by mutableFloatStateOf(0f)
        private set
    private var speed = 0f

    /** Moves [dt] seconds on, pulled towards [drag], the finger's speed in bar widths per second. */
    fun step(dt: Float, drag: Float) {
        val s = dt.coerceIn(0f, MAX_STEP) // a slow frame must not throw the spring
        speed += ((drag * 0.9f).coerceIn(-1f, 1f) - value) * STIFFNESS * s - speed * DAMPING * s
        value = (value + speed * s).coerceIn(-1.3f, 1.3f)
    }

    val atRest: Boolean get() = abs(value) < 0.004f && abs(speed) < 0.04f
    fun stop() { value = 0f; speed = 0f }

    private companion object { const val STIFFNESS = 190f; const val DAMPING = 11f; const val MAX_STEP = 0.04f }
}

/** The [SeekSway] of a bar whose finger is at [scrub] (0..1 across it, null when not held). */
@Composable
internal fun rememberSeekSway(scrub: State<Float?>, enabled: Boolean): SeekSway {
    val sway = remember { SeekSway() }
    // Only while a finger is on the bar and until the swing has died down: no frames are spent on it otherwise.
    LaunchedEffect(scrub.value != null, enabled) {
        if (!enabled) { sway.stop(); return@LaunchedEffect }
        var last = withFrameNanos { it }
        var at = scrub.value
        while (scrub.value != null || !sway.atRest) {
            val now = withFrameNanos { it }
            val dt = (now - last) / 1e9f
            last = now
            val to = scrub.value
            sway.step(dt, if (at != null && to != null && dt > 0f) (to - at) / dt else 0f)
            at = to
        }
        sway.stop()
    }
    return sway
}

/** What every playful bar is drawn from. [x] is the knob in pixels, [live] 0..1 playing, [grab] 0..1 held, [sway] see [SeekSway]. */
internal class SeekInk(
    val color: Color, val faint: Color, /** Readable on [color]. */ val on: Color,
    val t: Float, val x: Float, val u: Float, val live: Float, val grab: Float, val sway: Float,
)

internal fun DrawScope.drawPlayfulSeek(style: SeekStyle, k: SeekInk, path: Path, clip: Path, time: TextLayoutResult?) {
    when (style) {
        SeekStyle.COMET -> comet(k, path)
        SeekStyle.LIQUID -> liquid(k, path, clip)
        SeekStyle.VINE -> vine(k, path)
        SeekStyle.BALLOON -> balloon(k, path, time)
        SeekStyle.YARN -> yarn(k, path, clip)
        SeekStyle.DOMINOES -> dominoes(k)
        else -> plainLine(k)
    }
}

/** A thin line and a small dot; both grow a little while held. */
private fun DrawScope.plainLine(k: SeekInk) {
    val m = size.height / 2f
    val w = (4f + 3f * k.grab).dp.toPx()
    drawLine(k.faint, Offset(k.x, m), Offset(size.width, m), w, StrokeCap.Round)
    if (k.x > 0f) drawLine(k.color, Offset(0f, m), Offset(k.x, m), w, StrokeCap.Round)
    drawCircle(k.color, (6f + 4f * k.grab).dp.toPx(), Offset(k.x, m))
}

/** The played part is a tail that widens towards the head; the head stretches with speed and sheds a few sparks. */
private fun DrawScope.comet(k: SeekInk, path: Path) {
    val d = 1.dp.toPx()
    val m = size.height / 2f
    val x = k.x
    drawLine(k.faint, Offset(x, m), Offset(size.width, m), 2.5f * d, StrokeCap.Round)
    val r = (7f + 3f * k.grab) * d * k.u
    val bend = max(0f, x - 40f * d)
    val stretch = abs(k.sway) * 7f * d
    val tall = r - stretch * 0.3f // the tail ends as high as the head is, so no step shows between them
    path.reset()
    path.moveTo(0f, m - 0.8f * d)
    path.quadraticTo(bend, m - 1.5f * d, x, m - tall)
    path.lineTo(x, m + tall)
    path.quadraticTo(bend, m + 1.5f * d, 0f, m + 0.8f * d)
    path.close()
    if (x > 0f) drawPath(path, k.color)
    drawOval(k.color, Offset(x - r - stretch, m - tall), Size((r + stretch) * 2f, tall * 2f))
    if (k.live > 0.01f) for (i in 0 until 7) {
        val q = fract(k.t * 0.45f + i / 7f)
        val sx = x - (14f + q * 70f) * d
        if (sx > 0f) drawCircle(
            k.color.copy(alpha = (1f - q) * k.live), 1.9f * d * (1f - q * 0.5f),
            Offset(sx, m + sin(i * 2.4f + 1f) * (6f + q * 11f) * d * k.u),
        )
    }
}

/** A tube filled with colour: its edge tips over with the drag, ripples while playing, and bubbles rise near it. */
private fun DrawScope.liquid(k: SeekInk, path: Path, clip: Path) {
    val d = 1.dp.toPx()
    val h = (26f + 6f * k.grab) * d * k.u
    val top = (size.height - h) / 2f
    clip.reset()
    clip.addRoundRect(RoundRect(0f, top, size.width, top + h, CornerRadius(h / 2f)))
    clipPath(clip) {
        drawRect(k.faint, Offset(0f, top), Size(size.width, h))
        path.reset()
        path.moveTo(0f, top)
        var y = 0f
        while (true) {
            path.lineTo(k.x + k.sway * 20f * d * (y / h * 2f - 1f) + sin(y / d * 0.2f + k.t * 3f) * 2f * d * k.live, top + y)
            if (y >= h) break
            y = min(y + 2f * d, h)
        }
        path.lineTo(0f, top + h)
        path.close()
        if (k.x > 0f) drawPath(path, k.color)
        val bubble = k.on.copy(alpha = 0.4f)
        for (i in 0 until 6) {
            val q = fract(k.t * 0.35f + i * 0.37f)
            val bx = k.x - (14f + (i * 47) % 90) * d
            if (bx > 8f * d) drawCircle(bubble, (1.5f + i % 3 * 0.8f) * d, Offset(bx + sin(q * 6f + i) * 2f * d, top + h - q * h))
        }
    }
}

/** A stem that grows with the song and sprouts leaves; the bud at its tip opens while held. */
private fun DrawScope.vine(k: SeekInk, path: Path) {
    val d = 1.dp.toPx()
    val m = size.height / 2f
    val x = k.x
    fun y(px: Float) = m + sin(px / d * 0.045f) * 6f * d * k.u
    var px = x + 16f * d
    while (px < size.width) { drawCircle(k.faint, 1.5f * d, Offset(px, y(px))); px += 8f * d }
    if (x > 0f) {
        path.reset()
        path.moveTo(0f, y(0f))
        px = 0f
        while (px < x) { px = min(px + 3f * d, x); path.lineTo(px, y(px)) }
        drawPath(path, k.color, style = Stroke(3f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // One leaf, drawn again and again.
        path.reset()
        path.quadraticTo(8f * d, -7f * d, 18f * d, 0f)
        path.quadraticTo(8f * d, 7f * d, 0f, 0f)
        path.close()
        px = 12f * d
        var i = 0
        while (px < x - 4f * d) {
            val q = min(1f, (x - 4f * d - px) / (28f * d))
            val z = q * (1f + 0.5f * sin(q * PI.toFloat())) * k.u // springs a little past full size
            val side = if (i % 2 == 0) -1f else 1f
            val turn = (side * (0.85f + sin(k.t * 1.6f + i) * 0.07f) - k.sway * 0.5f) * DEG
            withTransform({ translate(px, y(px)); rotate(turn, Offset.Zero); scale(z, z, Offset.Zero) }) { drawPath(path, k.color) }
            px += 24f * d; i++
        }
    }
    val c = Offset(x, y(x))
    val open = (3.5f + 5f * k.grab) * d * k.u
    val turn = k.sway * 0.6f + sin(k.t * 1.2f) * 0.08f
    for (i in 0 until 5) {
        val a = i / 5f * TAU - PI.toFloat() / 2f + turn
        drawCircle(k.color, (4f + 2.2f * k.grab) * d * k.u, Offset(c.x + cos(a) * open, c.y + sin(a) * open))
    }
    drawCircle(k.on, (2.6f + 1.2f * k.grab) * d * k.u, c)
}

/** A line whose knob is the time. Held, it floats up on a string, clear of the thumb, and trails behind the finger. */
private fun DrawScope.balloon(k: SeekInk, path: Path, time: TextLayoutResult?) {
    val d = 1.dp.toPx()
    val m = size.height / 2f
    drawLine(k.faint, Offset(k.x, m), Offset(size.width, m), 4f * d, StrokeCap.Round)
    if (k.x > 0f) drawLine(k.color, Offset(0f, m), Offset(k.x, m), 4f * d, StrokeCap.Round)
    val w = max(48f * d, (time?.size?.width ?: 0) + 20f * d)
    val h = max(24f * d, (time?.size?.height ?: 0) + 6f * d)
    val half = w / 2f
    val x = k.x.coerceIn(half, max(half, size.width - half)) - k.sway * 16f * d * k.grab
    val y = m - (size.height / 2f + 14f * d) * k.grab + sin(k.t * 2f) * 1.5f * d * k.grab
    if (k.grab > 0.05f) {
        path.reset()
        path.moveTo(k.x, m)
        path.quadraticTo(k.x + k.sway * 8f * d, (m + y) / 2f + 6f * d, x, y)
        drawPath(path, k.color, style = Stroke(1.6f * d))
        drawCircle(k.color, 6f * d * k.grab, Offset(k.x, m))
    }
    rotate(-k.sway * 0.35f * k.grab * DEG, Offset(x, y)) {
        drawRoundRect(k.color, Offset(x - half, y - h / 2f), Size(w, h), CornerRadius(h / 2f))
        if (time != null) drawText(time, k.on, Offset(x - time.size.width / 2f, y - time.size.height / 2f))
    }
}

/** A ball of yarn rolls along, leaving its thread behind, and is nearly used up by the end of the song. */
private fun DrawScope.yarn(k: SeekInk, path: Path, clip: Path) {
    val d = 1.dp.toPx()
    val base = size.height / 2f + 13f * d * k.u
    val x = k.x
    val r = (17f - 10f * (x / size.width).coerceIn(0f, 1f) + 2f * k.grab) * d * k.u
    val c = Offset(x, base - r)
    var px = x + r + 6f * d
    while (px < size.width) { drawCircle(k.faint, 1.5f * d, Offset(px, base)); px += 9f * d }
    if (x > 0f) {
        path.reset()
        path.moveTo(0f, base - 1.5f * d)
        px = 0f
        while (px < x) {
            px = min(px + 3f * d, x)
            path.lineTo(px, base - 1.5f * d + sin(px / d * 0.09f) * 1.6f * d * min(1f, min(px, x - px) / (20f * d)))
        }
        drawPath(path, k.color, style = Stroke(3f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    drawCircle(k.color, r, c)
    clip.reset()
    clip.addOval(androidx.compose.ui.geometry.Rect(c, r))
    val strand = k.on.copy(alpha = 0.6f)
    val turn = x / (11f * d) * DEG
    clipPath(clip) {
        for (i in STRANDS.indices step 2) rotate(turn + STRANDS[i] * DEG, c) {
            val ry = r * STRANDS[i + 1]
            drawArc(strand, 0f, 180f, false, Offset(c.x - r * 1.05f, c.y - ry), Size(r * 2.1f, ry * 2f), style = Stroke(1.4f * d))
        }
    }
}

/** Pairs of (angle, how far the strand bulges) for the ball of yarn. */
private val STRANDS = floatArrayOf(0f, 0.35f, 0f, 0.75f, 1.1f, 0.55f, 2.2f, 0.4f, 2.2f, 0.8f)

/** A row of dominoes that topples as the song plays and stands up again when dragged back. */
private fun DrawScope.dominoes(k: SeekInk) {
    val d = 1.dp.toPx()
    val base = size.height / 2f + 14f * d * k.u
    val tall = 28f * d * k.u
    val tile = Size(5f * d, tall)
    val room = tall * 0.5f // the last one needs somewhere to fall
    val n = max(14, (size.width / (12f * d)).roundToInt())
    val gap = (size.width - room) / (n - 1)
    val fallen = (k.x / size.width).coerceIn(0f, 1f) * (n + 1.6f)
    drawLine(k.faint, Offset(0f, base + 3f * d), Offset(size.width, base + 3f * d), 2f * d, StrokeCap.Round)
    // From the far end, so each one lies on top of the next.
    for (i in n - 1 downTo 0) {
        val q = ((fallen - i) / 2.6f).coerceIn(0f, 1f)
        val foot = Offset(2.5f * d + i * gap, base)
        rotate(q * q * 1.12f * DEG, foot) {
            drawRoundRect(if (q > 0f) k.color else k.faint, Offset(foot.x - 2.5f * d, base - tall), tile, CornerRadius(2f * d))
        }
    }
    drawCircle(k.color, (4f + 3f * k.grab) * d, Offset(k.x, base + 3f * d))
}

private const val DEG = 57.29578f
