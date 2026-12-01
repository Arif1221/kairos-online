package com.skarif.kairos.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import com.skarif.kairos.ui.motion.Motion
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.theme.T

/*
 * Small building blocks the screens share, so a card, a section title or a progress bar is written
 * once and looks the same everywhere. Colours, radii and the hairline come from the theme tokens
 * (P.colors.cardSoft, P.colors.hairline, Radius), so a change there reaches every screen.
 */

/**
 * The app's card surface: clipped to [radius], filled with [color] and edged with the hairline.
 * Chain click handlers, padding and sharedCard before or after it as usual.
 */
@Composable
fun Modifier.cardSurface(radius: Dp = Radius.card, color: Color = P.colors.cardSoft): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(color).border(P.colors.hairlineWidth, P.colors.hairline, shape)
}

/**
 * A section heading with an optional match count and an optional pill action on the right ("See all").
 * Side margin is the page margin. Marked as a heading for screen readers; a count is read with it.
 */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    count: Int? = null,
) {
    val c = P.colors
    Row(
        modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f).semantics(mergeDescendants = true) {
                heading()
                if (count != null) contentDescription = "$title, $count"
            },
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, Modifier.weight(1f, fill = false), style = T.h2, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (count != null) Text("$count", Modifier.padding(bottom = 3.dp), style = T.smallStrong, color = c.muted)
        }
        if (action != null) {
            Text(
                action,
                    // 48 dp to tap; the pill itself stays 29 dp.
                    Modifier.padding(vertical = 10.dp).cardSurface(16.dp).cardClick(action, onClick = onAction).padding(horizontal = 12.dp, vertical = 6.dp),
                style = T.smallStrong, color = c.text,
            )
        }
    }
}

/** The heading of a card or a settings group: the same type as [SectionTitle], and a heading for screen readers. */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = T.h2, color = P.colors.text)
}

/**
 * A level above sections: where the content below comes from (this phone, a streaming service).
 * A small tracked label with an icon and a hairline, so it reads as a divider and not as another section.
 */
@Composable
fun GroupLabel(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val c = P.colors
    Row(
        modifier.fillMaxWidth().padding(horizontal = 18.dp).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = c.muted, modifier = Modifier.size(14.dp))
        Text(title.uppercase(), style = T.small.copy(fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(1.dp).background(c.hairlineSoft))
    }
}

/** A thin rounded bar filled to [fraction] (0..1): top songs, top artists, any "share of the total". */
@Composable
fun ShareBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 7.dp) {
    val r = RoundedCornerShape(height / 2)
    // Fills in from the left when it appears, and eases when the value changes. Drawn, not laid out,
    // so the animation never recomposes.
    val fill = remember { Animatable(0f) }
    LaunchedEffect(fraction) { fill.animateTo(fraction.coerceIn(0.02f, 1f), Motion.spatial()) }
    Box(
        modifier.fillMaxWidth().height(height).clip(r).background(P.colors.chip)
            .drawBehind { drawRoundRect(color, size = Size(size.width * fill.value, size.height), cornerRadius = CornerRadius(size.height / 2)) },
    )
}

/** Runs [action] (usually "scroll to the top") when the person taps the dock's [tab] again. */
@Composable
fun OnTabReselected(vm: MainViewModel, tab: String, action: suspend () -> Unit) {
    LaunchedEffect(Unit) { vm.tabReselected.collect { if (it == tab) action() } }
}
