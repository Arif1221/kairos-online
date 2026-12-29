package com.skarif.kairos.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skarif.kairos.data.EQ_GAIN_LIMIT
import com.skarif.kairos.data.snapEqGain
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlin.math.abs

/** Room for the dB numbers beside the curve, and above and below it. */
private val SCALE_WIDTH = 26.dp
private val PAD_Y = 16.dp
/** A knob held still this long is meant. */
private const val HOLD_MS = 130L

/**
 * The equalizer as one smooth curve through ten knobs, on a dB grid. It lies in a page that scrolls, so a finger that
 * only passes over it changes nothing: a knob moves once it is held for a moment (the picked one at once), and then it
 * alone, by as much as the finger does. A sideways stroke paints: the band under the finger follows its height.
 * Tap a band to pick it, double-tap to flatten it. A light tick when a band is taken or lands on 0 dB.
 */
@Composable
fun EqCurve(
    gains: List<Float>,
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    /** Something is about to be painted. */
    onPaintStart: () -> Unit,
    onPaint: (band: Int, gain: Float) -> Unit,
    onPaintEnd: () -> Unit,
    onFlatten: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
) {
    val c = P.colors
    val view = LocalView.current
    val begin by rememberUpdatedState(onPaintStart)
    val paint by rememberUpdatedState(onPaint)
    val end by rememberUpdatedState(onPaintEnd)
    val select by rememberUpdatedState(onSelect)
    val flatten by rememberUpdatedState(onFlatten)
    val now by rememberUpdatedState(gains)
    val picked by rememberUpdatedState(selected)
    /** The knob under a finger, or -1. */
    var held by remember { mutableIntStateOf(-1) }
    val words = rememberTextMeasurer()
    val scale = T.small.copy(fontSize = 10.sp, color = c.muted)
    val n = gains.size
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(height)
                .semantics {
                    contentDescription = "Equalizer curve. ${labels[selected]} hertz band"
                    progressBarRangeInfo = ProgressBarRangeInfo(gains[selected], -EQ_GAIN_LIMIT..EQ_GAIN_LIMIT)
                    setProgress { v -> begin(); paint(selected, v); end(); true }
                }
                .pointerInput(n) {
                    val left = SCALE_WIDTH.toPx()
                    fun band(x: Float) = ((x - left) / (size.width - left) * n).toInt().coerceIn(0, n - 1)
                    detectTapGestures(
                        onTap = { o -> select(band(o.x)) },
                        onDoubleTap = { o -> band(o.x).let { select(it); flatten(it) } },
                    )
                }
                .pointerInput(n) {
                    val padY = PAD_Y.toPx()
                    val left = SCALE_WIDTH.toPx()
                    val reach = 28.dp.toPx()
                    fun band(x: Float) = ((x - left) / (size.width - left) * n).toInt().coerceIn(0, n - 1)
                    fun knobY(b: Int) = padY + (size.height - 2 * padY) * (1f - (now[b] + EQ_GAIN_LIMIT) / (2 * EQ_GAIN_LIMIT))
                    var begun = false
                    fun set(b: Int, g: Float) {
                        if (g == now[b]) return
                        if (!begun) { begun = true; begin() }
                        if (g == 0f) view.tick()
                        paint(b, g)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val b = band(down.position.x)
                        val near = abs(down.position.y - knobY(b)) < reach
                        // What the finger does first says what it wants: 0 up or down, 1 sideways, 2 nothing more. Null: it held still.
                        val slop = viewConfiguration.touchSlop
                        val first = withTimeoutOrNull(if (near) HOLD_MS else Long.MAX_VALUE) {
                            while (true) {
                                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                if (ch == null || !ch.pressed || ch.isConsumed) return@withTimeoutOrNull 2
                                val d = ch.position - down.position
                                if (d.getDistance() >= slop) return@withTimeoutOrNull if (abs(d.x) > abs(d.y) * 1.5f) 1 else 0
                            }
                            @Suppress("UNREACHABLE_CODE") 2
                        }
                        if (first == 2 || first == 0 && !(near && b == picked)) return@awaitEachGesture // the page's
                        val from = snapEqGain(1f - (knobY(b) - padY) / (size.height - 2 * padY))
                        val stroke = first == 1
                        if (first == null) view.tick()
                        if (!stroke) { select(b); held = b }
                        begun = false
                        try {
                            while (true) {
                                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                ch.consume()
                                if (!ch.pressed) break
                                if (stroke) {
                                    val over = band(ch.position.x)
                                    select(over); held = over
                                    set(over, snapEqGain(1f - (ch.position.y - padY) / (size.height - 2 * padY)))
                                } else {
                                    val by = (down.position.y - ch.position.y) / (size.height - 2 * padY)
                                    set(b, snapEqGain((from + EQ_GAIN_LIMIT) / (2 * EQ_GAIN_LIMIT) + by))
                                }
                            }
                        } finally {
                            held = -1
                            if (begun) end()
                        }
                    }
                },
        ) {
            val padY = PAD_Y.toPx()
            val left = SCALE_WIDTH.toPx()
            val h = size.height - 2 * padY
            val colW = (size.width - left) / n
            fun y(g: Float) = padY + h * (1f - (g + EQ_GAIN_LIMIT) / (2 * EQ_GAIN_LIMIT))
            fun x(i: Int) = left + colW * (i + 0.5f)
            // The grid: +12, +6, 0, -6, -12 dB, the 0 line a little stronger; a faint column for the picked band.
            drawRoundRect(c.fixed.text.copy(alpha = 0.05f), Offset(left + colW * selected, 0f), androidx.compose.ui.geometry.Size(colW, size.height), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
            for (g in listOf(12f, 6f, 0f, -6f, -12f)) {
                drawLine(
                    c.fixed.text.copy(alpha = if (g == 0f) 0.22f else 0.08f), Offset(left, y(g)), Offset(size.width, y(g)),
                    strokeWidth = if (g == 0f) 1.2f * density else 1f * density,
                )
                val word = words.measure(if (g > 0f) "+${g.toInt()}" else "${g.toInt()}", scale)
                drawText(word, topLeft = Offset(left - 6.dp.toPx() - word.size.width, y(g) - word.size.height / 2f))
            }
            // A smooth curve through the knobs: each span a cubic with level handles, so it never overshoots.
            val curve = Path().apply {
                moveTo(left, y(gains[0]))
                lineTo(x(0), y(gains[0]))
                for (i in 1 until n) {
                    val mx = (x(i - 1) + x(i)) / 2f
                    cubicTo(mx, y(gains[i - 1]), mx, y(gains[i]), x(i), y(gains[i]))
                }
                lineTo(size.width, y(gains[n - 1]))
            }
            val fill = Path().apply {
                addPath(curve)
                lineTo(size.width, y(0f)); lineTo(left, y(0f)); close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(c.fixed.accent.copy(alpha = 0.32f), c.fixed.accent.copy(alpha = 0.04f), c.fixed.accent.copy(alpha = 0.32f)), padY, size.height - padY))
            drawPath(curve, c.fixed.accent, style = Stroke(2.5f * density, cap = StrokeCap.Round))
            for (i in 0 until n) {
                val on = i == selected
                val r = (if (i == held) 12f else if (on) 9f else 5.5f) * density
                drawCircle(c.fixed.accent, r + 2f * density, Offset(x(i), y(gains[i])))
                drawCircle(if (on) Color.White else c.fixed.bg, r, Offset(x(i), y(gains[i])))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = SCALE_WIDTH)) {
            labels.forEachIndexed { i, l ->
                Text(
                    l, Modifier.weight(1f).padding(top = 2.dp), textAlign = TextAlign.Center,
                    style = T.small, color = if (i == selected) c.accent else c.muted,
                )
            }
        }
    }
}
