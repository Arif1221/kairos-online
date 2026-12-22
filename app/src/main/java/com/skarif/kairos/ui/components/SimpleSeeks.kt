package com.skarif.kairos.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.SeekStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The simple seek bars (docs/mockups/simple-seekbars-v2.html): one musical object in the album's colour,
 * no scene behind it. They share SceneSeek's gestures, times and previews; only the drawing differs.
 * [x] is where the knob is in pixels, [t] the scene clock in seconds (it stops while paused), [live]
 * fades the motion in and out with playback, [grab] is 1 while the finger is on the bar.
 * Depth comes from flat means only: a wide faint stroke under a line as its glow, and shading by
 * alpha and width. No blur, no shadows.
 */
internal fun DrawScope.drawSimpleSeek(
    style: SeekStyle, color: Color, faint: Color, path: Path, t: Float, x: Float, live: Float, grab: Float,
    /** How hard it is being dragged (see [SeekSway]). */
    sway: Float = 0f,
) {
    // Drawn at 64 dp in the mockup; scale the heights (not the spacing) to the bar's own height.
    val u = (size.height / 64.dp.toPx()).coerceIn(0.55f, 1.35f)
    when (style) {
        SeekStyle.RIBBON -> ribbon(color, faint, path, t, x, u, grab, sway)
        SeekStyle.STRINGS -> strings(color, faint, path, t, x, u, live, grab, sway)
        SeekStyle.MELODY -> melody(color, faint, t, x, u, live, grab, sway)
        else -> pulse(color, faint, path, t, x, u, live, grab, sway)
    }
}

/** A white-rimmed dot with a soft halo of [color] behind it. */
private fun DrawScope.knob(c: Offset, color: Color, r: Float, halo: Float = 0f) {
    if (halo > 0f) drawCircle(color.copy(alpha = 0.16f), r * (1.9f + halo), c)
    drawCircle(Color.White, r + 3.dp.toPx(), c)
    drawCircle(color, r, c)
}


/**
 * Two strands twisting round each other. Where a strand comes towards you it is brighter and a touch
 * thicker, where it goes behind it dims, so the twist reads in 3D. The band between them is filled up to the knob.
 */
private fun DrawScope.ribbon(color: Color, faint: Color, path: Path, t: Float, x: Float, u: Float, grab: Float, sway: Float) {
    val m = size.height / 2f
    // A drag winds it up: it spins with the finger and the loops open, then it unwinds.
    val a = 11.dp.toPx() * u * (1f + 0.45f * abs(sway))
    val wl = 62.dp.toPx()
    val step = 2.dp.toPx()
    fun ph(px: Float) = px / wl * TAU - t * 1.6f - sway * 4f
    fun y(px: Float, sign: Float) = m + sign * sin(ph(px)) * a
    // Ahead of the knob: the outline only, thin and faint.
    for (sign in floatArrayOf(1f, -1f)) {
        path.reset()
        var px = x
        path.moveTo(px, y(px, sign))
        while (px < size.width) { px = min(px + step, size.width); path.lineTo(px, y(px, sign)) }
        drawPath(path, faint, style = Stroke(1.4.dp.toPx()))
    }
    if (x > 0f) {
        path.reset()
        path.moveTo(0f, y(0f, 1f))
        var px = 0f
        while (px < x) { px = min(px + step, x); path.lineTo(px, y(px, 1f)) }
        while (px > 0f) { path.lineTo(px, y(px, -1f)); px = (px - step).coerceAtLeast(0f) }
        path.lineTo(0f, y(0f, -1f))
        path.close()
        drawPath(path, Brush.horizontalGradient(listOf(color.copy(alpha = 0.12f), color.copy(alpha = 0.5f)), endX = x.coerceAtLeast(1f)))
        // The strands as short pieces, each shaded by whether it faces you (the slope of its sine).
        val thin = 1.8.dp.toPx()
        val thick = 3.2.dp.toPx()
        for (sign in floatArrayOf(1f, -1f)) {
            var x0 = 0f
            while (x0 < x) {
                val x1 = min(x0 + step, x)
                val front = ((sign * cos(ph((x0 + x1) / 2f)) + 1f) / 2f) // 0 behind .. 1 in front
                drawLine(color.copy(alpha = 0.4f + 0.6f * front), Offset(x0, y(x0, sign)), Offset(x1, y(x1, sign)), thin + (thick - thin) * front, StrokeCap.Round)
                x0 = x1
            }
        }
    }
    knob(Offset(x, y(x, 1f)), color, 7.dp.toPx() * (1f + 0.25f * grab), halo = grab)
}

/**
 * Three guitar strings with a pick as the knob. The part you've heard vibrates like a plucked string,
 * fixed at both ends and widest in the middle; frets mark the neck ahead.
 */
private fun DrawScope.strings(color: Color, faint: Color, path: Path, t: Float, x: Float, u: Float, live: Float, grab: Float, sway: Float) {
    val m = size.height / 2f
    val spread = 12.dp.toPx() * u
    // Frets: thin bars across the strings, and an inlay dot between some of them.
    val gap = 54.dp.toPx()
    var fx = 24.dp.toPx()
    var n = 0
    while (fx < size.width) {
        drawLine(faint.copy(alpha = faint.alpha * 0.7f), Offset(fx, m - spread - 5.dp.toPx() * u), Offset(fx, m + spread + 5.dp.toPx() * u), 1.2.dp.toPx())
        if (n % 2 == 1) drawCircle(faint, 2.2.dp.toPx() * u, Offset(fx - gap / 2f, m + spread / 2f))
        fx += gap; n++
    }
    val hum = 2.4.dp.toPx() * u * (0.3f + 0.7f * live) * (1f - 0.6f * grab) +
        5.dp.toPx() * u * min(1f, abs(sway)) // dragging strums them
    val step = 2.dp.toPx()
    for ((k, spec) in listOf(Triple(-1f, 1.2f, 0f), Triple(0f, 2f, 1.7f), Triple(1f, 3f, 3.1f)).withIndex()) {
        val (row, w, ph) = spec
        val y = m + row * spread
        val sw = w.dp.toPx()
        drawLine(faint, Offset(x, y), Offset(size.width, y), sw)
        if (x <= 0f) continue
        path.reset()
        path.moveTo(0f, y)
        var px = 0f
        val wl = 9.dp.toPx()
        while (px < x) {
            px = min(px + step, x)
            val env = sin(PI.toFloat() * px / x) // still at the nut and at the pick
            path.lineTo(px, y + sin(px / wl + ph + t * (8f + 2f * k)) * hum * env)
        }
        drawPath(path, color.copy(alpha = 0.16f), style = Stroke(sw + 5.dp.toPx(), cap = StrokeCap.Round)) // the glow
        drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round))
    }
    // The pick: a rounded triangle pointing down, outlined in white, with a glint on its shoulder.
    val r = 15.dp.toPx() * u * (1f + 0.2f * grab)
    path.reset()
    path.moveTo(x, m + r)
    path.cubicTo(x - r * 0.87f, m + r * 0.13f, x - r * 0.87f, m - r, x, m - r)
    path.cubicTo(x + r * 0.87f, m - r, x + r * 0.87f, m + r * 0.13f, x, m + r)
    path.close()
    rotate(sway * 13f, Offset(x, m)) { // its tip drags behind, but still covers where the strings end
        drawPath(path, Color.White, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
        drawPath(path, Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color), startY = m - r, endY = m + r))
        drawOval(Color.White.copy(alpha = 0.35f), Offset(x - r * 0.5f, m - r * 0.7f), Size(r * 0.45f, r * 0.28f))
    }
}

private val TUNE = intArrayOf(0, 2, 4, 2, 5, 4, 2, 1, 3, 5, 6, 4, 3, 1, 0, 2, 4, 3)

/**
 * A short tune on a staff. Heard notes are filled in the album's colour, notes to come are hollow, and
 * the one playing now is bigger, bobs gently and glows. The middle line is coloured up to it.
 */
private fun DrawScope.melody(color: Color, faint: Color, t: Float, x: Float, u: Float, live: Float, grab: Float, sway: Float) {
    val m = size.height / 2f
    val line = 7.dp.toPx() * u
    for (k in -2..2) drawLine(faint.copy(alpha = faint.alpha * 0.7f), Offset(0f, m + k * line), Offset(size.width, m + k * line), 1.dp.toPx())
    if (x > 0f) drawLine(color.copy(alpha = 0.55f), Offset(0f, m), Offset(x, m), 2.dp.toPx(), StrokeCap.Round)
    val pad = 10.dp.toPx()
    val n = (floor((size.width - 2 * pad) / 18.dp.toPx()).toInt() + 1).coerceAtLeast(2)
    val gap = (size.width - 2 * pad) / (n - 1)
    fun nx(i: Int) = pad + i * gap
    // Notes the finger passes hop off the staff, like keys being run over.
    val hop = 12.dp.toPx() * u * min(1f, abs(sway))
    fun ny(i: Int): Float {
        val near = 1f - min(1f, abs(nx(i) - x) / (46.dp.toPx()))
        return m + 14.dp.toPx() * u - TUNE[i % TUNE.size] * 3.5.dp.toPx() * u - hop * near * near
    }
    val cur = (0 until n).firstOrNull { nx(it) >= x } ?: (n - 1)
    val stemLen = 20.dp.toPx() * u
    val bob = sin(t * 6f) * live
    for (i in 0 until n) {
        val heard = i <= cur
        val col = if (heard) color else faint
        val now = i == cur
        val big = if (now) 1.35f * (1f + 0.2f * grab) else 1f
        val cx = nx(i)
        val cy = ny(i) + if (now) bob * 1.5.dp.toPx() * u else 0f
        val rx = 5.dp.toPx() * u * big
        val ry = 3.8.dp.toPx() * u * big
        if (now) drawCircle(color.copy(alpha = 0.14f + 0.06f * bob), 12.dp.toPx() * u * (1f + 0.15f * grab), Offset(cx, cy))
        rotate(-20f, Offset(cx, cy)) {
            if (heard) drawOval(col, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
            else drawOval(col, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(1.4.dp.toPx()))
        }
        // Notes go in beamed pairs; both stems reach the pair's beam.
        val j = i - i % 2
        val beam = min(ny(j), ny(min(j + 1, n - 1))) - stemLen
        val sx = cx + 4.6.dp.toPx() * u * big
        drawLine(col, Offset(sx, cy - 1.dp.toPx()), Offset(sx, beam), (if (now) 2f else 1.5f).dp.toPx(), StrokeCap.Round)
        if (i % 2 == 0 && i + 1 < n) {
            val ex = nx(i + 1) + 4.6.dp.toPx() * u * (if (i + 1 == cur) 1.35f else 1f)
            drawLine(if (i + 1 <= cur) color else faint, Offset(sx, beam), Offset(ex, beam), 3.dp.toPx() * u, StrokeCap.Round)
        }
    }
}

/**
 * A heartbeat trace up to the knob, the beats travelling towards it and fading as they get older, on a
 * soft glow. The knob's halo swells as each beat reaches it. Flat dots lie ahead.
 */
private fun DrawScope.pulse(color: Color, faint: Color, path: Path, t: Float, x: Float, u: Float, live: Float, grab: Float, sway: Float) {
    val m = size.height / 2f
    val dot = 7.dp.toPx()
    var px = x + dot
    while (px < size.width) { drawCircle(faint, 1.dp.toPx(), Offset(px, m)); px += dot }
    val period = 38.dp.toPx()
    val shift = (t * 30.dp.toPx()) % period
    val v = u * 1.dp.toPx() * (1f + 0.5f * min(1f, abs(sway))) // a drag makes the heart jump
    val unit = 1.dp.toPx()
    // One beat, in mockup units: flat, a small bump, the spike, back to flat.
    fun beat(p: Float): Float {
        val q = p / unit
        return when {
            q < 14f -> 0f
            q < 18f -> -6f * (q - 14f) / 4f
            q < 22f -> -6f + 10f * (q - 18f) / 4f
            q < 26f -> 4f - 24f * (q - 22f) / 4f
            q < 30f -> -20f + 32f * (q - 26f) / 4f
            q < 34f -> 12f - 12f * (q - 30f) / 4f
            else -> 0f
        } * v
    }
    if (x > 0f) {
        path.reset()
        path.moveTo(0f, m)
        val step = 1.dp.toPx()
        px = 0f
        // Fade the trace to flat just before the knob, so a spike never sits half under it.
        val calm = 14.dp.toPx()
        while (px < x) {
            px = min(px + step, x)
            var p = (px - shift) % period
            if (p < 0f) p += period
            path.lineTo(px, m + beat(p) * ((x - px) / calm).coerceIn(0f, 1f))
        }
        val trail = Brush.horizontalGradient(listOf(color.copy(alpha = 0.25f), color), endX = x.coerceAtLeast(1f))
        drawPath(path, color.copy(alpha = 0.14f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, trail, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    // How close the next beat is to the knob: 1 as its spike arrives, easing off after.
    var near = (x - shift) % period
    if (near < 0f) near += period
    val swell = max(0f, 1f - abs(near - 26f * unit) / (10f * unit)) * live
    knob(Offset(x, m), color, 6.dp.toPx() * (1f + 0.25f * grab), halo = 0.35f * swell + grab)
}
