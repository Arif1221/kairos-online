package com.skarif.kairos.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import kotlinx.coroutines.delay

/**
 * The setting a search result pointed at. Its page opens, and the first row whose title matches
 * scrolls into view and glows twice, so the result is found on the page, not just the page.
 * The first match claims it (pages compose top to bottom), so one row lights up, not every match.
 */
class SettingTarget(val title: String) {
    internal var claimed = false
    /** While the tabs of a page are looked through, only the very row counts, so a similar one on an earlier tab can't take it. */
    internal var exactOnly = false
    fun matches(row: String): Boolean {
        val a = title.trim().lowercase()
        val b = row.trim().lowercase()
        return a == b || !exactOnly && ((b.length >= 4 && a.contains(b)) || (a.length >= 4 && b.contains(a)))
    }
}

val LocalSettingTarget = compositionLocalOf<SettingTarget?> { null }

/** Marks a settings row titled [title] as a place a search can land on. */
@Composable
fun Modifier.settingAnchor(title: String): Modifier {
    val target = LocalSettingTarget.current ?: return this
    val mine = remember(target) { if (!target.claimed && target.matches(title)) { target.claimed = true; true } else false }
    if (!mine) return this
    val request = remember { BringIntoViewRequester() }
    val glow = remember { Animatable(0f) }
    LaunchedEffect(target) {
        delay(380) // after the page has slid in
        request.bringIntoView()
        repeat(2) {
            glow.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            glow.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    val accent = P.colors.accent
    return this.bringIntoViewRequester(request).drawBehind {
        val a = glow.value
        if (a > 0f) {
            val pad = 6.dp.toPx()
            drawRoundRect(
                accent.copy(alpha = 0.22f * a), topLeft = Offset(-pad, -pad),
                size = Size(size.width + pad * 2, size.height + pad * 2), cornerRadius = CornerRadius(14.dp.toPx()),
            )
        }
    }
}
