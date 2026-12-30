package com.skarif.kairos.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Small musical doodles: a plucked string, sound waves, notes. Each plays once and then stays still,
 * and its progress is read only while drawing, so nothing recomposes and nothing runs in the background.
 */

private fun DrawScope.drawNote(at: Offset, s: Float, color: Color, alpha: Float) {
    if (alpha <= 0f) return
    drawOval(color, Offset(at.x - s, at.y - s * 0.75f), Size(s * 2f, s * 1.5f), alpha)
    val line = 0.45f * s
    val top = Offset(at.x + s - line / 2f, at.y - s * 4f)
    drawLine(color, Offset(top.x, at.y), top, line, StrokeCap.Round, alpha = alpha)
    drawLine(color, top, Offset(top.x + s * 1.6f, top.y + s * 1.3f), line * 1.3f, StrokeCap.Round, alpha = alpha)
}

/**
 * A page's big title with a string under its bold word: it is plucked when the page first opens, and
 * settles into a soft wave. Tap the title to pluck it again. The templates keep their own plain titles.
 */
@Composable
fun DoodleTitle(text: AnnotatedString, modifier: Modifier = Modifier, oneLine: Boolean = false, grow: Float = 1f) {
    val c = P.colors
    // On one line with the page's icons: as big as fits, so a long greeting or large text never wraps under them.
    val style = if (oneLine) T.h1.copy(fontSize = T.h1.fontSize * 0.92f * grow, lineHeight = T.h1.lineHeight * grow) else T.h1
    val fit = if (oneLine) TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = style.fontSize) else null
    val lines = if (oneLine) 1 else Int.MAX_VALUE
    val bold = text.spanStyles.lastOrNull()
    // Stage: the page name is the big title in its header, so this line is a small condensed one under it.
    if (P.style.template == AppTemplate.STAGE && !oneLine) { Text(text, modifier, style = T.kicker.copy(fontSize = 20.sp, lineHeight = 22.sp), color = c.muted); return }
    // A page's top has its own short bar under the title instead of the string.
    if (bold == null || oneLine || P.style.template != AppTemplate.KAIROS) { Text(text, modifier, style = style, color = c.text, autoSize = fit, maxLines = lines); return }
    var played by rememberSaveable { mutableStateOf(false) }
    val pluck = remember { Animatable(if (played) 1f else 0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (!played) { pluck.animateTo(1f, tween(1100, 200, LinearEasing)); played = true }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val path = remember { Path() }
    Text(
        text,
        modifier
            .pointerInput(Unit) {
                detectTapGestures { scope.launch { pluck.snapTo(0.25f); pluck.animateTo(1f, tween(900, easing = LinearEasing)) } }
            }
            .drawBehind {
                val l = layout?.takeIf { it.layoutInput.text == text } ?: return@drawBehind
                // " listened" starts with a space: the string starts at its first letter.
                val from = (bold.start until bold.end).firstOrNull { !text[it].isWhitespace() } ?: return@drawBehind
                val line = l.getLineForOffset(bold.end - 1)
                val left = l.getBoundingBox(maxOf(from, l.getLineStart(line))).left
                val full = l.getBoundingBox(bold.end - 1).right - left
                val y = l.getLineBottom(line) + 3.dp.toPx() // clear of a "g" or "y"
                val p = pluck.value
                val w = full * (p / 0.25f).coerceIn(0f, 1f) // it stretches out first, then rings
                if (w < 1f) return@drawBehind
                val decay = (1f - p) * (1f - p)
                val amp = 1.6.dp.toPx() + 5.dp.toPx() * decay * cos(p * 34f)
                path.reset()
                val steps = 48
                for (i in 0..steps) {
                    val f = i / steps.toFloat()
                    // Both ends are held still, like a string's.
                    val at = y + amp * sin(f * PI.toFloat()) * sin(f * PI.toFloat() * 6f)
                    if (i == 0) path.moveTo(left, at) else path.lineTo(left + w * f, at)
                }
                drawPath(path, c.fixed.accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            },
        style = style, color = c.text, onTextLayout = { layout = it },
    )
}

/** Beside an empty page's icon: sound waves spreading out of it, then two notes floating up into place. */
@Composable
fun Modifier.soundDoodle(): Modifier {
    var played by rememberSaveable { mutableStateOf(false) }
    val play = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played) { play.animateTo(1f, tween(1200, 260, LinearEasing)); played = true }
    }
    val color = P.colors.accent
    return drawBehind {
        val p = play.value
        for (i in 0..2) {
            val k = ((p - i * 0.14f) / 0.3f).coerceIn(0f, 1f)
            val r = size.minDimension / 2f + (2f + 9f * i + 7f * k).dp.toPx()
            val box = Size(r * 2f, r * 2f)
            val at = Offset(center.x - r, center.y - r)
            val pen = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
            val a = k * (0.7f - 0.2f * i)
            drawArc(color, -32f, 64f, false, at, box, a, pen)
            drawArc(color, 148f, 64f, false, at, box, a, pen)
        }
        val n = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
        val rise = (1f - n) * (1f - n) * 16.dp.toPx()
        val sway = sin(n * 2f * PI.toFloat()) * 3.dp.toPx()
        drawNote(Offset(center.x + 74.dp.toPx() + sway, center.y - 10.dp.toPx() + rise), 4.dp.toPx(), color, n * 0.8f)
        drawNote(Offset(center.x - 82.dp.toPx() - sway, center.y + 14.dp.toPx() + rise), 3.2.dp.toPx(), color, n * 0.55f)
    }
}

/** Little notes flying up out of a heart that was just tapped. [progress] 0 or 1: nothing. */
fun Modifier.noteBurst(color: Color, progress: () -> Float): Modifier = drawWithContent {
    drawContent()
    val p = progress()
    if (p > 0f && p < 1f) for (i in 0..4) {
        // A fan over the top half; odd ones fly a little less far.
        val a = PI.toFloat() * (1.12f + 0.19f * i)
        val far = size.minDimension * (0.2f + (if (i % 2 == 0) 0.62f else 0.48f) * (1f - (1f - p) * (1f - p)))
        drawNote(center + Offset(cos(a) * far, sin(a) * far), (if (i % 2 == 0) 2.8f else 2.2f).dp.toPx(), color, 1f - p * p)
    }
}
