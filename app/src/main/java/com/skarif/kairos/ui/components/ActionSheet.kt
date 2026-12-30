package com.skarif.kairos.ui.components

import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.activity.compose.BackHandler
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animate
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.launch
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple

/**
 * One entry in an [ActionSheet].
 * - [submenu]: opens a second page inside the sheet (e.g. the playlists to add to).
 * - [keepOpen]: the caller swaps the sheet for something else itself (speed, song info), so the
 *   sheet must not close and dismiss on its own.
 * - [selected]: drawn in the accent colour (a filled heart for a favourite).
 */
@Immutable
class SheetAction(
    val label: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val selected: Boolean = false,
    val submenu: List<SheetAction>? = null,
    val keepOpen: Boolean = false,
    /** A short second line under the label (rows only). */
    val subtitle: String? = null,
    val onClick: () -> Unit = {},
)

private val Destructive = Color(0xFFE5484D)

/**
 * Every long-press and "more" menu in the app: a sheet from the bottom, like Apple Music's.
 * A header (artwork, title, subtitle), up to four big quick actions, then grouped rows.
 * Swipe it down, tap outside or press back to close. Opens and closes on the sheet spring.
 */
@Composable
fun ActionSheet(
    title: String,
    subtitle: String? = null,
    art: (@Composable () -> Unit)? = null,
    quick: List<SheetAction> = emptyList(),
    groups: List<List<SheetAction>>,
    onDismiss: () -> Unit,
) {
    if (onNightPage()) { OnTop { ActionSheet(title, subtitle, art, quick, groups, onDismiss) }; return }
    val c = P.colors
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
    // How far the sheet is pulled down, in px. Plain state (not an Animatable) so a drag frame
    // moves it in the same frame instead of a coroutine later.
    var drag by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    var sub by remember { mutableStateOf<SheetAction?>(null) }
    val density = LocalDensity.current
    // Rows sit one step above the sheet: in dark themes the card colour equals the sheet's.
    val look = P.style.surfaces
    val glass = look == null && glassWindow()
    val rowBg = look?.group ?: if (glass) Color.White.copy(alpha = if (c.dark) 0.07f else 0.34f) else if (c.dark) c.chip else c.card

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            shown.animateTo(0f, Motion.ios(0.3f, 1f))
            onDismiss()
        }
    }

    /** Let go of a pull: far or fast enough closes, otherwise it springs back. */
    fun settle(velocity: Float) {
        if (closing) return
        if (drag > with(density) { 96.dp.toPx() } || velocity > 1400f) close()
        else scope.launch { animate(drag, 0f, initialVelocity = velocity, animationSpec = Motion.spatial()) { v, _ -> drag = v } }
    }

    // Pull-to-close from anywhere: once the list is scrolled to its top, pulling further moves
    // the sheet down; pushing back up lifts the sheet before the list scrolls again.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && drag > 0f) {
                    val use = maxOf(available.y, -drag)
                    drag += use
                    return Offset(0f, use)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput && !closing) {
                    drag += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag <= 0f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }

    fun run(a: SheetAction) {
        // A second tap while the sheet is sliding away must not run the action again.
        if (closing) return
        when {
            a.submenu != null -> sub = a
            a.keepOpen -> a.onClick()
            else -> { a.onClick(); close() }
        }
    }

    Dialog(
        onDismissRequest = { if (sub != null) sub = null else close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // The window's own dim would pop in and out; draw ours, tied to the sheet.
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
        LaunchedEffect(Unit) { shown.animateTo(1f, Motion.sheet()) }
        BackHandler(enabled = sub != null) { sub = null }
        if (glass) BlurBehind { shown.value * (1f - (drag / 1200f).coerceIn(0f, 1f)) }

        val maxH = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = shown.value.coerceIn(0f, 1f) * (1f - (drag / 1200f).coerceIn(0f, 1f)) }
                    .background(look?.scrim ?: Color.Black.copy(alpha = if (glass) 0.22f else 0.45f))
                    .clickable(interactionSource = null, indication = null, onClickLabel = "Close menu") { close() },
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .heightIn(max = maxH)
                    .graphicsLayer {
                        translationY = (1f - shown.value) * (size.height + 40.dp.toPx()) + drag
                        // A touch of depth while pulled: the sheet shrinks a little as it goes.
                        val k = 1f - (drag / 6000f).coerceIn(0f, 0.04f)
                        scaleX = k; scaleY = k
                    }
                    .then(if (look?.softShadow == true) Modifier.shadow(24.dp, Shapes.card, ambientColor = P.style.shadow.copy(alpha = 0.25f), spotColor = P.style.shadow.copy(alpha = 0.3f)) else Modifier)
                    .clip(Shapes.card)
                    .background(look?.sheet ?: glassSheet(c.sheet))
                    // The same edge as the dialogs.
                    .border(if (look != null && look.rim.alpha > 0f) 1.dp else c.hairlineWidth, if (look != null && look.rim.alpha > 0f) look.rim else c.hairlineSoft, Shapes.card)
                    // Pull down on the header to close; on the list, once it's at the top (see [pull]).
                    .draggable(
                        rememberDraggableState { d -> if (!closing) drag = (drag + d).coerceAtLeast(0f) },
                        Orientation.Vertical,
                        onDragStopped = { v -> settle(v) },
                    )
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (look != null) c.muted.copy(alpha = 0.4f) else c.line))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    art?.invoke()
                    Column(Modifier.weight(1f)) {
                        Text(title, style = T.title.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (subtitle != null) Text(subtitle, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    CircleButton(Ic.Close, "Close menu", { close() }, size = 48.dp, container = rowBg, content = c.text)
                }

                AnimatedContent(
                    sub,
                    // A submenu slides in from the right like a page, and Back slides it out; the
                    // sheet's height follows on the same spring instead of jumping.
                    transitionSpec = {
                        val forward = targetState != null
                        ((slideInHorizontally(Motion.sheet()) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(180, delayMillis = 40))) togetherWith
                            (slideOutHorizontally(Motion.sheet()) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(120))))
                            .using(SizeTransform(clip = false) { _, _ -> Motion.sheet() })
                    },
                    label = "sheetPage",
                ) { opened ->
                    // The submenu as the menu has it now, so a choice made in it (keepOpen) shows its tick at once.
                    val page = opened?.let { o -> (quick + groups.flatten()).firstOrNull { it.submenu != null && it.label.substringBefore(" · ") == o.label.substringBefore(" · ") } ?: o }
                    Column(
                        Modifier.fillMaxWidth().nestedScroll(pull).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (page != null) {
                            Group(listOf(SheetAction("Back", Ic.Back) { sub = null }), rowBg, iconFirst = true) { sub = null }
                            if (page.submenu.isNullOrEmpty()) {
                                Text("Nothing here yet.", Modifier.padding(8.dp), style = T.body, color = c.muted)
                            } else {
                                Group(page.submenu, rowBg) { run(it) }
                            }
                        } else {
                            if (quick.isNotEmpty()) {
                                Row(Modifier.stagger(shown, 0), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    quick.take(4).forEach { a -> QuickTile(a, rowBg, Modifier.weight(1f)) { run(a) } }
                                }
                            }
                            groups.filter { it.isNotEmpty() }.forEachIndexed { i, g ->
                                Box(Modifier.stagger(shown, i + 1)) { Group(g, rowBg) { run(it) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The sheet's rows arrive one after another as it opens (and leave together as it closes):
 * each block fades up a few dp, a beat behind the one above. Tied to the sheet's own progress,
 * so there is no second animation to run or cancel.
 */
private fun Modifier.stagger(shown: Animatable<Float, *>, index: Int): Modifier = graphicsLayer {
    // At most 4 beats: a later block would still be faded when the sheet is fully open.
    val p = ((shown.value - 0.15f - index.coerceAtMost(4) * 0.07f) / 0.55f).coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * 14.dp.toPx()
}

@Composable
private fun QuickTile(a: SheetAction, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    val c = P.colors
    val tint = when { a.destructive -> Destructive; a.selected -> c.accent; else -> c.text }
    val press = remember { MutableInteractionSource() }
    val st = P.style
    val tileShape = RoundedCornerShape(18.dp * com.skarif.kairos.ui.theme.Radius.scale)
    Column(
        modifier
            .pressScale(press, 0.94f)
            // Lavender: white tiles on a soft shadow; glass templates: a bright rim.
            .then(if (st.softTiles) Modifier.shadow(10.dp, tileShape, ambientColor = st.shadow.copy(alpha = 0.16f), spotColor = st.shadow.copy(alpha = 0.2f)) else Modifier)
            .clip(tileShape)
            .background(if (st.softTiles) Color.White else bg)
            .then(if (st.glass) Modifier.border(1.dp, c.line, tileShape) else Modifier)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (a.icon != null) Icon(a.icon, null, Modifier.size(24.dp), tint = tint)
        Text(
            a.label, style = T.small.copy(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
            color = c.text, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A rounded card of rows, iOS-style: label on the left, icon on the right, hairlines between. */
@Composable
private fun Group(items: List<SheetAction>, bg: Color, iconFirst: Boolean = false, onClick: (SheetAction) -> Unit) {
    val c = P.colors
    Column(
        Modifier.fillMaxWidth().clip(Shapes.medium).background(bg)
            .then(if (P.style.glass) Modifier.border(1.dp, c.line, Shapes.medium) else Modifier),
    ) {
        items.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = c.line)
            val fg = if (a.destructive) Destructive else c.text
            val iconTint = when { a.destructive -> Destructive; a.selected -> c.accent; else -> c.muted }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 54.dp)
                    .clickable(role = Role.Button) { onClick(a) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (iconFirst && a.icon != null) Icon(a.icon, null, Modifier.size(20.dp), tint = iconTint)
                Column(Modifier.weight(1f)) {
                    Text(a.label, style = T.title, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (a.subtitle != null) Text(a.subtitle, style = T.small, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                when {
                    iconFirst -> Unit
                    a.submenu != null -> {
                        Text("${a.submenu.size}", style = T.small, color = c.muted)
                        Icon(Ic.Chevron, null, Modifier.size(18.dp), tint = c.muted)
                    }
                    a.icon != null -> Icon(a.icon, null, Modifier.size(22.dp), tint = iconTint)
                    else -> Spacer(Modifier.size(22.dp))
                }
            }
        }
    }
}
