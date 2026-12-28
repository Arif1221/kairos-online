package com.skarif.kairos.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.EQ_GAIN_LIMIT
import com.skarif.kairos.data.snapEqGain
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * The equalizer as one smooth curve through ten knobs, on a dB grid. Drag anywhere on it to paint:
 * the band under the finger follows its height. Tap a band to pick it, double-tap to flatten it.
 * The picked band's knob is larger. A light tick when a band lands on 0 dB.
 */
@Composable
fun EqCurve(
    gains: List<Float>,
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onPaint: (band: Int, gain: Float) -> Unit,
    onPaintEnd: () -> Unit,
    onFlatten: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
) {
    val c = P.colors
    val view = LocalView.current
    val paint by rememberUpdatedState(onPaint)
    val end by rememberUpdatedState(onPaintEnd)
    val select by rememberUpdatedState(onSelect)
    val flatten by rememberUpdatedState(onFlatten)
    val now by rememberUpdatedState(gains)
    val n = gains.size
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(height)
                .semantics {
                    contentDescription = "Equalizer curve. ${labels[selected]} hertz band"
                    progressBarRangeInfo = ProgressBarRangeInfo(gains[selected], -EQ_GAIN_LIMIT..EQ_GAIN_LIMIT)
                    setProgress { v -> paint(selected, v); end(); true }
                }
                .pointerInput(n) {
                    fun band(x: Float) = (x / size.width * n).toInt().coerceIn(0, n - 1)
                    detectTapGestures(
                        onTap = { o -> select(band(o.x)) },
                        onDoubleTap = { o -> band(o.x).let { select(it); flatten(it) } },
                    )
                }
                .pointerInput(n) {
                    val padY = 16.dp.toPx()
                    fun band(x: Float) = (x / size.width * n).toInt().coerceIn(0, n - 1)
                    fun gainAt(y: Float) = snapEqGain(1f - (y - padY) / (size.height - 2 * padY))
                    fun at(o: Offset) {
                        val b = band(o.x)
                        val g = gainAt(o.y)
                        if (g == 0f && now[b] != 0f) view.tick()
                        select(b)
                        paint(b, g)
                    }
                    detectDragGestures(
                        onDragStart = { o -> at(o) },
                        onDragEnd = { end() },
                        onDragCancel = { end() },
                    ) { change, _ -> change.consume(); at(change.position) }
                },
        ) {
            val padY = 16.dp.toPx()
            val h = size.height - 2 * padY
            val colW = size.width / n
            fun y(g: Float) = padY + h * (1f - (g + EQ_GAIN_LIMIT) / (2 * EQ_GAIN_LIMIT))
            fun x(i: Int) = colW * (i + 0.5f)
            // The grid: +12, +6, 0, -6, -12 dB, the 0 line a little stronger; a faint column for the picked band.
            drawRect(c.fixed.text.copy(alpha = 0.05f), Offset(colW * selected, 0f), androidx.compose.ui.geometry.Size(colW, size.height))
            for (g in listOf(12f, 6f, 0f, -6f, -12f)) {
                drawLine(
                    c.fixed.text.copy(alpha = if (g == 0f) 0.22f else 0.08f), Offset(0f, y(g)), Offset(size.width, y(g)),
                    strokeWidth = if (g == 0f) 1.2f * density else 1f * density,
                )
            }
            // A smooth curve through the knobs: each span a cubic with level handles, so it never overshoots.
            val curve = Path().apply {
                moveTo(0f, y(gains[0]))
                lineTo(x(0), y(gains[0]))
                for (i in 1 until n) {
                    val mx = (x(i - 1) + x(i)) / 2f
                    cubicTo(mx, y(gains[i - 1]), mx, y(gains[i]), x(i), y(gains[i]))
                }
                lineTo(size.width, y(gains[n - 1]))
            }
            val fill = Path().apply {
                addPath(curve)
                lineTo(size.width, y(0f)); lineTo(0f, y(0f)); close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(c.fixed.accent.copy(alpha = 0.32f), c.fixed.accent.copy(alpha = 0.04f), c.fixed.accent.copy(alpha = 0.32f)), padY, size.height - padY))
            drawPath(curve, c.fixed.accent, style = Stroke(2.5f * density, cap = StrokeCap.Round))
            for (i in 0 until n) {
                val on = i == selected
                val r = (if (on) 9f else 5.5f) * density
                drawCircle(c.fixed.accent, r + 2f * density, Offset(x(i), y(gains[i])))
                drawCircle(if (on) Color.White else c.fixed.bg, r, Offset(x(i), y(gains[i])))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                Text(
                    l, Modifier.weight(1f).padding(top = 2.dp), textAlign = TextAlign.Center,
                    style = T.small, color = if (i == selected) c.accent else c.muted,
                )
            }
        }
    }
}
