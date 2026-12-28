package com.skarif.kairos.ui.components

import androidx.compose.runtime.getValue
import kotlin.math.sign
import kotlin.math.abs
import kotlinx.coroutines.launch
import com.skarif.kairos.ui.motion.Motion
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Alignment
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.ui.theme.P

private val CARD_W = 180.dp
private val CARD_H = 300.dp
private const val DRAWN_AT = 180f / 132f // the previews are drawn for a card 132 dp wide

/** How far (in dp) the middle of a card sits from the middle of the stack when it is [away] cards from the front. */
internal fun stackOffset(away: Float): Float {
    val a = abs(away)
    return sign(away) * (56f * a.coerceAtMost(1f) + 34f * (a - 1f).coerceIn(0f, 1f))
}

/** Its size there: full in front, smaller the further back. */
internal fun stackScale(away: Float): Float = 1f - 0.13f * abs(away).coerceAtMost(2f)

/**
 * The app templates as a stack of cards, each a small drawn preview of its player: swipe to leaf through
 * them, the rest wait behind on both sides. Leafing changes nothing; [onUse] is a tap on the front one.
 */
@Composable
fun TemplateStack(pager: PagerState, selected: AppTemplate, onUse: (AppTemplate) -> Unit, modifier: Modifier = Modifier) {
    val c = P.colors
    val scope = rememberCoroutineScope()
    val all = AppTemplate.entries
    HorizontalPager(pager, modifier.fillMaxWidth().height(CARD_H + 24.dp), beyondViewportPageCount = all.size, key = { all[it].name }) { i ->
        val t = all[i]
        val on = t == selected
        fun away() = (i - pager.currentPage) - pager.currentPageOffsetFraction
        Box(
            Modifier.zIndex(-abs(i - pager.currentPage).toFloat()).fillMaxSize().graphicsLayer {
                val d = away()
                // Narrow phones: the same stack, drawn closer together.
                val fit = (size.width / 330.dp.toPx()).coerceAtMost(1f)
                translationX = -d * size.width + stackOffset(d).dp.toPx() * fit
                scaleX = stackScale(d); scaleY = scaleX
                alpha = (3f - abs(d)).coerceIn(0f, 1f)
            },
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(26.dp)
            Canvas(
                Modifier.size(CARD_W, CARD_H).shadow(14.dp, shape).clip(shape)
                    .border(if (on) 2.5.dp else 1.dp, if (on) c.accent else Color(0x33808080), shape)
                    .semantics { contentDescription = "${t.label} template" + if (on) ", in use" else "" }
                    .clickable(role = Role.Button, onClickLabel = if (i == pager.currentPage) "Use ${t.label}" else "Show ${t.label}") {
                        if (i == pager.currentPage) onUse(t) else scope.launch { pager.animateScrollToPage(i, animationSpec = Motion.spatial()) }
                    },
            ) {
                scale(DRAWN_AT, DRAWN_AT, Offset.Zero) { drawPreview(t, c.fixed.accent, size.width / DRAWN_AT, size.height / DRAWN_AT) }
                // The ones behind stand in shade.
                drawRect(Color.Black, alpha = 0.22f * abs(away()).coerceAtMost(2f))
            }
        }
    }
}

/** Which card of [count] is in front. */
@Composable
fun StackDots(count: Int, at: Int, modifier: Modifier = Modifier) {
    val c = P.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == at) 18.dp else 6.dp, Motion.snappy(), label = "stackDot")
            Box(Modifier.size(w, 6.dp).clip(CircleShape).background(if (i == at) c.text else c.text.copy(alpha = 0.25f)))
        }
    }
}

internal fun DrawScope.drawPreview(t: AppTemplate, accent: Color, w: Float = size.width, h: Float = size.height) {
    fun line(x: Float, y: Float, len: Float, color: Color, th: Float = 7f) =
        drawRoundRect(color, Offset(x, y), Size(len, th), CornerRadius(th / 2f))
    when (t) {
        AppTemplate.KAIROS -> {
            drawRect(Color(0xFF121211)) // solid: in the stack another card lies behind it
            drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), Color(0xFF121211))))
            drawRoundRect(accent, Offset(0f, 0f), Size(w, h * 0.52f), CornerRadius(0f))
            line(w * 0.1f, h * 0.58f, w * 0.55f, Color(0xFFF4F4F0), 10f)
            line(w * 0.1f, h * 0.64f, w * 0.35f, Color(0xFFA9A9A3))
            line(w * 0.1f, h * 0.72f, w * 0.8f, accent.copy(alpha = 0.8f), 5f)
            drawCircle(Color(0xFFDEDED8), w * 0.1f, Offset(w * 0.5f, h * 0.82f))
            drawRoundRect(Color(0xFF3C3C3A), Offset(w * 0.12f, h * 0.9f), Size(w * 0.76f, h * 0.07f), CornerRadius(40f))
        }
        AppTemplate.LIME -> {
            // Near-black under the cover's own light; a round cover, centred words, a lime line and play button, the dock.
            val lime = Color(0xFFC8DC50)
            drawRect(Color(0xFF09080F))
            drawRect(Brush.verticalGradient(0f to Color(0xFFB59C8C), 0.5f to Color.Transparent, endY = h))
            drawCircle(Color(0xFFF3C9AE), w * 0.31f, Offset(w * 0.5f, h * 0.32f))
            drawCircle(Color(0xFFC46A45), w * 0.17f, Offset(w * 0.5f, h * 0.3f))
            line(w * 0.29f, h * 0.55f, w * 0.42f, Color.White, 9f)
            line(w * 0.36f, h * 0.6f, w * 0.28f, Color(0xFF8E8D97), 5f)
            line(w * 0.1f, h * 0.68f, w * 0.8f, Color(0xFF3A3944), 3f)
            line(w * 0.1f, h * 0.68f, w * 0.26f, lime, 3f)
            drawCircle(lime, 6f, Offset(w * 0.36f, h * 0.683f))
            drawCircle(lime, w * 0.085f, Offset(w * 0.5f, h * 0.77f))
            drawCircle(Color(0xFF201F29), w * 0.065f, Offset(w * 0.28f, h * 0.77f))
            drawCircle(Color(0xFF201F29), w * 0.065f, Offset(w * 0.72f, h * 0.77f))
            drawRoundRect(Color(0xFF3B3944), Offset(w * 0.07f, h * 0.87f), Size(w * 0.86f, h * 0.09f), CornerRadius(80f))
            drawCircle(lime, h * 0.038f, Offset(w * 0.17f, h * 0.915f))
            for (k in 1..4) drawCircle(Color.White, 4f, Offset(w * (0.17f + k * 0.165f), h * 0.915f))
        }
        AppTemplate.MIDNIGHT -> {
            drawRect(Color.Black)
            drawRect(Brush.verticalGradient(0f to Color(0xFF9B5BC4).copy(alpha = 0.7f), 0.45f to Color.Transparent))
            line(w * 0.1f, h * 0.1f, w * 0.35f, Color.White, 9f)
            line(w * 0.1f, h * 0.15f, w * 0.22f, Color(0xFF9A96A8), 6f)
            val ctr = Offset(w * 0.5f, h * 0.42f)
            drawCircle(Color(0x22FFFFFF), w * 0.36f, ctr)
            drawCircle(Color(0x55FFFFFF), w * 0.36f, ctr, style = Stroke(1.5f))
            drawCircle(Brush.linearGradient(listOf(Color(0xFFF0B2D8), Color(0xFF7B6CE0)), ctr - Offset(30f, 30f), ctr + Offset(30f, 30f)), w * 0.22f, ctr)
            drawArc(Color(0xFF8FB8FF), 100f, 120f, false, ctr - Offset(w * 0.36f, w * 0.36f), Size(w * 0.72f, w * 0.72f), style = Stroke(3f))
            for (k in -2..2) drawCircle(Color.White.copy(alpha = if (k == 0) 1f else 0.7f), if (k == 0) 7f else 4f, Offset(w * (0.5f + k * 0.17f), h * 0.73f))
            drawRoundRect(Color(0xFF16131C), Offset(w * 0.08f, h * 0.84f), Size(w * 0.84f, h * 0.1f), CornerRadius(60f))
            drawRoundRect(Color(0x33FFFFFF), Offset(w * 0.08f, h * 0.84f), Size(w * 0.84f, h * 0.1f), CornerRadius(60f), style = Stroke(1.5f))
            drawCircle(Brush.linearGradient(listOf(Color(0xFFF0B2D8), Color(0xFF7B6CE0))), w * 0.06f, Offset(w * 0.5f, h * 0.89f))
        }
        AppTemplate.MONO -> {
            // Square grey cover edge to edge, the seek line on its edge, a grey panel, a white "Up next" sheet.
            drawRect(Color(0xFFEEEEEE))
            drawRect(Color(0xFFBDBDBD), Offset.Zero, Size(w, h * 0.42f))
            drawRect(Color(0xFF111111), Offset(0f, h * 0.42f - 2f), Size(w * 0.3f, 3f))
            drawCircle(Color(0xFF111111), 6f, Offset(w * 0.3f, h * 0.42f))
            line(w * 0.08f, h * 0.48f, w * 0.5f, Color(0xFF111111), 9f)
            line(w * 0.08f, h * 0.53f, w * 0.3f, Color(0xFF8A8A8A), 6f)
            drawCircle(Color(0xFFD6D6D6), w * 0.1f, Offset(w * 0.5f, h * 0.65f))
            drawCircle(Color(0xFF111111), w * 0.075f, Offset(w * 0.5f, h * 0.65f))
            for (x in listOf(0.12f, 0.3f, 0.7f, 0.88f)) drawCircle(Color(0xFF9E9E9E), 4f, Offset(w * x, h * 0.65f))
            drawRect(Color.White, Offset(0f, h * 0.76f), Size(w, h * 0.24f))
            for (k in 0..1) {
                drawRect(Color(0xFFBDBDBD), Offset(w * 0.08f, h * (0.8f + k * 0.09f)), Size(w * 0.13f, w * 0.13f))
                line(w * 0.27f, h * (0.81f + k * 0.09f), w * 0.4f, Color(0xFF111111), 6f)
                line(w * 0.27f, h * (0.845f + k * 0.09f), w * 0.25f, Color(0xFF8A8A8A), 5f)
            }
        }
        AppTemplate.STAGE -> {
            // Charcoal; the cover edge to edge on top, a big condensed title, a bar waveform, a white play button.
            drawRect(Color(0xFF111112))
            drawRect(accent, Offset.Zero, Size(w, h * 0.46f))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF111112)), h * 0.36f, h * 0.46f), Offset(0f, h * 0.36f), Size(w, h * 0.1f))
            drawRoundRect(Color(0xFFF2F2F0), Offset(w * 0.08f, h * 0.5f), Size(w * 0.62f, h * 0.06f), CornerRadius(3f))
            line(w * 0.08f, h * 0.59f, w * 0.34f, Color(0xFF8C8C8C), 6f)
            for (k in 0 until 22) {
                val bh = h * (0.03f + 0.05f * (((k * 37) % 11) / 10f))
                drawRect(if (k < 8) Color(0xFFF2F2F0) else Color(0x40F2F2F0), Offset(w * (0.06f + k * 0.04f), h * 0.73f - bh), Size(w * 0.025f, bh))
            }
            drawCircle(Color(0xFFF2F2F0), w * 0.09f, Offset(w * 0.5f, h * 0.86f))
            drawCircle(Color(0x29FFFFFF), w * 0.06f, Offset(w * 0.27f, h * 0.86f), style = Stroke(1.5f))
            drawCircle(Color(0x29FFFFFF), w * 0.06f, Offset(w * 0.73f, h * 0.86f), style = Stroke(1.5f))
        }
    }
}
