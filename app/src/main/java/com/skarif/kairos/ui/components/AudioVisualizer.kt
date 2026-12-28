package com.skarif.kairos.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.VisualizerStyle
import com.skarif.kairos.playback.AudioLevels
import com.skarif.kairos.ui.theme.P
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * The music as moving pitch bands. It listens (see [AudioLevels]) only while it is on screen and
 * [playing]. With no readable audio (compressed pass-through, offload) the bands settle to a flat line.
 */
@Composable
fun AudioVisualizer(style: VisualizerStyle, playing: Boolean, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    if (style == VisualizerStyle.OFF) return
    val accent = P.colors.accent
    DisposableEffect(playing) {
        if (playing) AudioLevels.acquire()
        onDispose { if (playing) AudioLevels.release() }
    }
    val shown = remember { FloatArray(AudioLevels.BANDS) }
    val target = remember { FloatArray(AudioLevels.BANDS) }
    // One tick per frame while playing; the last ticks after pausing let the bands settle down.
    val step = if (rememberBatterySaver()) BEAT_NANOS - 2_000_000 else SCENE_STEP_NANOS
    val tick = produceState(0, playing, step) {
        var settle = 0
        var last = 0L
        while (playing || settle < 40) {
            val now = withFrameNanos { it }
            if (if (step == SCENE_STEP_NANOS) !Turn.due(now) else now - last < step) continue
            last = now
            if (!playing) settle++
            val live = playing && AudioLevels.readBands(target)
            for (i in shown.indices) {
                val goal = if (live) target[i] else 0f
                shown[i] += (goal - shown[i]) * if (goal > shown[i]) 0.6f else 0.25f
            }
            value++
        }
    }
    val path = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(height)) {
        tick.value // redraw every tick
        when (style) {
            VisualizerStyle.BARS -> drawBars(shown, accent, mirror = false)
            VisualizerStyle.MIRROR -> drawBars(shown, accent, mirror = true)
            VisualizerStyle.CURVE -> drawCurve(shown, accent, path)
            VisualizerStyle.OFF -> Unit
        }
    }
}

private fun DrawScope.drawBars(v: FloatArray, color: Color, mirror: Boolean) {
    val n = v.size
    val gap = size.width * 0.012f
    val bw = (size.width - gap * (n - 1)) / n
    val mid = size.height / 2f
    for (i in 0 until n) {
        val lvl = v[i].coerceIn(0f, 1f)
        val x = i * (bw + gap)
        val a = 0.45f + 0.55f * lvl
        if (mirror) {
            val h = (size.height * 0.5f * lvl).coerceAtLeast(bw * 0.5f)
            drawRoundRect(color.copy(alpha = a), Offset(x, mid - h), Size(bw, h * 2f), CornerRadius(bw / 2f))
        } else {
            val h = (size.height * lvl).coerceAtLeast(bw)
            drawRoundRect(
                Brush.verticalGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.35f)), startY = size.height - h, endY = size.height),
                Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2f),
            )
        }
    }
}

private fun DrawScope.drawCurve(v: FloatArray, color: Color, path: Path) {
    val n = v.size
    val step = size.width / (n - 1)
    fun y(i: Int) = size.height - size.height * 0.92f * v[i].coerceIn(0f, 1f) - 1f
    path.reset()
    path.moveTo(0f, y(0))
    for (i in 1 until n) {
        // Smooth through the points with quadratic curves via the midpoints.
        val x0 = (i - 1) * step; val x1 = i * step
        path.quadraticTo(x0, y(i - 1), (x0 + x1) / 2f, (y(i - 1) + y(i)) / 2f)
    }
    path.lineTo(size.width, y(n - 1))
    val line = Path().apply { addPath(path) }
    path.lineTo(size.width, size.height); path.lineTo(0f, size.height); path.close()
    drawPath(path, Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.04f))))
    drawPath(line, color, style = Stroke(width = 2.dp.toPx()))
}
