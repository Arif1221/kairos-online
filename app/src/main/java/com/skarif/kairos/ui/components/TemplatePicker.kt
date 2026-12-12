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
                Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp)) {
                    Text(t.label, style = T.title, color = if (on) c.accent else c.text)
                    Text(t.blurb, style = T.small, color = c.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

internal fun DrawScope.drawPreview(t: AppTemplate, accent: Color, w: Float = size.width, h: Float = size.height) {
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
