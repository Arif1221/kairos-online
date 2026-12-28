package com.skarif.kairos.ui.components

import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.theme.T
import kotlin.math.roundToInt

/** A side that isn't chosen is only its icon, this wide. */
private val SHUT = 48.dp

/**
 * This phone | Online: which side of a page is showing. One clear pane of glass with a phone and a cloud; the chosen
 * one opens to show its name, on a pill that slides over. [onArt] is for the top of a cover; otherwise it follows the theme.
 */
@Composable
fun SourceToggle(online: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier, onArt: Boolean = false) {
    if (!onArt && onNightPage()) { OnTop { SourceToggle(online, onSelect, modifier) }; return }
    val c = P.colors
    val quiet = onArt || P.style.template == AppTemplate.MIDNIGHT // white there, like its other pills
    val pill = if (onArt) Color.White else if (quiet) c.ink else c.accent
    val onPill = if (onArt) Color.Black else if (quiet) c.inkFg else c.onAccent
    val rest = if (onArt) Color.White else c.text
    val track = if (onArt) Color.Black.copy(alpha = 0.30f) else if (c.dark) Color.White.copy(alpha = 0.10f) else if (P.nightPage) topWhite(alpha = 0.90f) else Color.White.copy(alpha = 0.55f)
    val edge = if (onArt || c.dark) Color.White.copy(alpha = 0.16f) else c.line
    val at = remember { Animatable(if (online) 1f else 0f) }
    LaunchedEffect(online) { at.animateTo(if (online) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 420f)) }
    // Room for the longer name, at the text size the person uses.
    val open = 58.dp + with(LocalDensity.current) { 50.sp.toDp() }
    // The template's own corners: round, or nearly square.
    val corner = Radius.item.coerceAtMost(20.dp)
    Row(
        modifier.selectableGroup().drawBehind {
            // 48 dp to tap, 40 to see.
            val top = 4.dp.toPx(); val tall = size.height - 2 * top; val gap = 3.dp.toPx(); val r = corner.toPx()
            drawRoundRect(track, Offset(0f, top), Size(size.width, tall), CornerRadius(r))
            drawRoundRect(edge, Offset(0f, top), Size(size.width, tall), CornerRadius(r), style = Stroke(1.dp.toPx()))
            val x = at.value.coerceIn(0f, 1f) * (size.width - open.toPx())
            drawRoundRect(pill, Offset(x + gap, top + gap), Size(open.toPx() - 2 * gap, tall - 2 * gap), CornerRadius((r - gap).coerceAtLeast(0f)))
        },
    ) {
        @Composable
        fun side(on: Boolean, icon: ImageVector, name: String, said: String) {
            fun share() = (if (on) at.value else 1f - at.value).coerceIn(0f, 1f)
            Row(
                Modifier.layout { m, k ->
                    val w = (SHUT.toPx() + (open - SHUT).toPx() * share()).roundToInt()
                    val p = m.measure(k.copy(minWidth = w, maxWidth = w))
                    layout(w, p.height) { p.place(0, 0) }
                }.height(48.dp).clipToBounds()
                    .selectable(selected = online == on, interactionSource = null, indication = null, role = Role.Tab) { onSelect(on) }
                    .semantics { contentDescription = said },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                val ink = androidx.compose.animation.animateColorAsState(if (online == on) onPill else rest.copy(alpha = 0.72f), label = "side").value
                Icon(icon, null, Modifier.size(18.dp), tint = ink)
                // The name takes only the room that is there, so it slides out of its icon.
                Text(
                    name, Modifier.layout { m, k ->
                        val p = m.measure(androidx.compose.ui.unit.Constraints(maxHeight = k.maxHeight))
                        val s = share()
                        layout(((p.width + 7.dp.toPx()) * s).roundToInt(), p.height) { p.placeRelative((7.dp.toPx() * s).roundToInt(), 0) }
                    }.graphicsLayer { alpha = ((share() - 0.45f) / 0.55f).coerceIn(0f, 1f) },
                    style = T.smallStrong, color = ink, maxLines = 1, softWrap = false,
                )
            }
        }
        side(false, Ic.Phone, "Offline", "On this phone")
        side(true, Ic.Cloud, "Online", "Online")
    }
}
