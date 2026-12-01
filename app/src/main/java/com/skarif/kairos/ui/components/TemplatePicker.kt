package com.skarif.kairos.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * The app templates side by side, each as a small drawn preview of its player: page, cover,
 * title lines, buttons and dock in that template's own colours and shapes. Tap one to apply it.
 */
@Composable
fun TemplatePicker(selected: AppTemplate, onPick: (AppTemplate) -> Unit) {
    val c = P.colors
    ShelfRow(contentPadding = PaddingValues(horizontal = 0.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(AppTemplate.entries.size) { i ->
            val t = AppTemplate.entries[i]
            val on = t == selected
            val ring by animateColorAsState(if (on) c.accent else c.hairline, tween(220), label = "templateRing")
            Column(
                Modifier.width(132.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.RadioButton, onClickLabel = "Use ${t.label}") { onPick(t) },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(
                    Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(22.dp))
                        .border(if (on) 2.5.dp else c.hairlineWidth, ring, RoundedCornerShape(22.dp)),
                ) { drawPreview(t, c.accent) }
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text(t.label, style = T.title, color = if (on) c.accent else c.text)
                    Text(t.blurb, style = T.small, color = c.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun DrawScope.drawPreview(t: AppTemplate, accent: Color) {
    val w = size.width
    val h = size.height
    fun line(x: Float, y: Float, len: Float, color: Color, th: Float = 7f) =
        drawRoundRect(color, Offset(x, y), Size(len, th), CornerRadius(th / 2f))
    when (t) {
        AppTemplate.KAIROS -> {
            drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), Color(0xFF121211))))
            drawRoundRect(accent, Offset(0f, 0f), Size(w, h * 0.52f), CornerRadius(0f))
            line(w * 0.1f, h * 0.58f, w * 0.55f, Color(0xFFF4F4F0), 10f)
            line(w * 0.1f, h * 0.64f, w * 0.35f, Color(0xFFA9A9A3))
            line(w * 0.1f, h * 0.72f, w * 0.8f, accent.copy(alpha = 0.8f), 5f)
            drawCircle(Color(0xFFDEDED8), w * 0.1f, Offset(w * 0.5f, h * 0.82f))
            drawRoundRect(Color(0xFF3C3C3A), Offset(w * 0.12f, h * 0.9f), Size(w * 0.76f, h * 0.07f), CornerRadius(40f))
        }
        AppTemplate.MEADOW -> {
            // The cover fills the page and melts into its colour toward the bottom.
            drawRect(Brush.verticalGradient(listOf(Color(0xFF5E9FC4), Color(0xFF8DB35B), Color(0xFF7DA444))))
            drawCircle(Color(0x66FFFFFF), w * 0.16f, Offset(w * 0.18f, h * 0.1f))
            drawRoundRect(Color(0x40FFFFFF), Offset(w * 0.1f, h * 0.52f), Size(w * 0.34f, h * 0.05f), CornerRadius(30f))
            drawRoundRect(Color(0x99FFFFFF), Offset(w * 0.1f, h * 0.52f), Size(w * 0.34f, h * 0.05f), CornerRadius(30f), style = Stroke(1.5f))
            line(w * 0.1f, h * 0.62f, w * 0.7f, Color.White, 11f)
            line(w * 0.1f, h * 0.68f, w * 0.3f, Color(0xDDFFFFFF))
            drawRoundRect(Color(0x33FFFFFF), Offset(w * 0.1f, h * 0.75f), Size(w * 0.8f, h * 0.07f), CornerRadius(40f))
            drawRoundRect(Color(0x99FFFFFF), Offset(w * 0.1f, h * 0.75f), Size(w * 0.8f, h * 0.07f), CornerRadius(40f), style = Stroke(1.5f))
            drawCircle(Color.White, w * 0.08f, Offset(w * 0.5f, h * 0.89f))
            drawCircle(Color(0x33FFFFFF), w * 0.065f, Offset(w * 0.32f, h * 0.89f))
            drawCircle(Color(0x33FFFFFF), w * 0.065f, Offset(w * 0.68f, h * 0.89f))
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
        AppTemplate.LAVENDER -> {
            drawRect(Color(0xFFF4F3FA))
            drawRoundRect(Color(0xFFB9B4EA), Offset(w * 0.06f, h * 0.04f), Size(w * 0.88f, h * 0.8f), CornerRadius(40f))
            drawRoundRect(Color.White, Offset(w * 0.12f, h * 0.08f), Size(w * 0.16f, w * 0.16f), CornerRadius(12f))
            drawRoundRect(Color.White, Offset(w * 0.72f, h * 0.08f), Size(w * 0.16f, w * 0.16f), CornerRadius(12f))
            val ctr = Offset(w * 0.5f, h * 0.36f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFF2A9D0), Color(0xFF8BA6E8)), ctr - Offset(16f, 16f), w * 0.34f), w * 0.26f, ctr)
            line(w * 0.14f, h * 0.58f, w * 0.68f, Color(0xFF23222C), 10f)
            line(w * 0.14f, h * 0.63f, w * 0.3f, Color(0xFF6E6A8A), 6f)
            drawCircle(Color(0xFF2B2A33), w * 0.08f, Offset(w * 0.5f, h * 0.72f))
            line(w * 0.14f, h * 0.79f, w * 0.72f, Color(0xFFDAD7F5), 5f)
            line(w * 0.14f, h * 0.79f, w * 0.3f, Color.White, 5f)
            drawRoundRect(Color.White, Offset(w * 0.38f, h * 0.86f), Size(w * 0.24f, w * 0.2f), CornerRadius(16f))
        }
    }
}
