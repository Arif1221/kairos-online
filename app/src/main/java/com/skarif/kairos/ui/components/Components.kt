package com.skarif.kairos.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.theme.onTop
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.FastOutLinearInEasing
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import com.skarif.kairos.ui.motion.Motion
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.ui.graphics.graphicsLayer
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlin.math.roundToInt
import kotlin.random.Random
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import com.skarif.kairos.ui.theme.Radius
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.pow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/**
 * The press every tappable element shares. Down the instant you touch, a little dimmer; back up
 * with a soft bounce. A quick tap always shows the whole press: inside a scrolling list Android
 * reports the press late (it first waits to see if you're scrolling), and a fast tap used to be
 * released before the button had moved at all. Now a release finishes the dip first, then bounces.
 * Read only while drawing: nothing recomposes.
 */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.93f): Modifier {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interaction, pressed) {
        coroutineScope {
            interaction.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press -> launch {
                        scale.animateTo(pressed, tween(90, easing = FastOutSlowInEasing))
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> launch {
                        // Not down far enough yet (a fast tap): finish the dip so it's felt.
                        if (scale.value > pressed + (1f - pressed) * 0.4f) {
                            scale.animateTo(pressed, tween(70, easing = LinearOutSlowInEasing))
                        }
                        // Spring back past 1 a touch and settle: lively, never wobbly.
                        scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 520f))
                    }
                }
            }
        }
    }
    // Pressed things also dim slightly, like an iOS highlight.
    return this.graphicsLayer {
        val v = scale.value
        scaleX = v; scaleY = v
        alpha = (1f - ((1f - v) / (1f - pressed).coerceAtLeast(0.01f)).coerceIn(0f, 1f) * 0.12f).coerceIn(0f, 1f)
    }
}

@Composable
fun CircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    // Dark theme: one step above the card, so a button on a card (or the page) still reads as a button.
    // Stage: clear glass in both themes, the same on every page.
    container: Color = (if (P.colors.dark || P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) P.colors.chip else P.colors.card),
    content: Color = P.colors.text,
    iconSize: Dp = 20.dp,
    /** Always filled: Mono otherwise draws a button in the card colour as a bare icon, which vanishes on its black cards. */
    solid: Boolean = false,
) {
    if (onNightPage() && (container == P.colors.card || container == P.colors.chip)) {
        // A white disc, as every button on the page in the light theme.
        val ink = content.onTop()
        OnTop { CircleButton(icon, contentDescription, onClick, modifier, size, onPageFill(), ink, iconSize, solid) }
        return
    }
    val c = P.colors
    val interaction = remember { MutableInteractionSource() }
    val view = LocalView.current
    val needsBorder = container == c.card || container == c.chip
    // A plain button over the scenes is clear glass, like the cards there, not a black or white disc.
    val fill = if (needsBorder) wellFill(container) else container
    val bg by animateColorAsState(fill, tween(250), label = "circleBg")
    val fg by animateColorAsState(content, tween(250), label = "circleFg")
    // Tapping an empty heart: a few notes fly out (the tap, not the icon, starts it: the next song may be liked already).
    val burst = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val heart = icon === Ic.Heart || icon === Ic.HeartFilled
    val st = P.style
    // Lavender: rounded squares on a soft shadow; the others: circles. Glass: a bright edge.
    val shape = if (st.softTiles) RoundedCornerShape(size * 0.3f) else CircleShape
    Box(
        modifier
            .size(size)
            .then(if (heart) Modifier.noteBurst(c.accent) { burst.value } else Modifier)
            .pressScale(interaction)
            .then(if (st.softTiles && needsBorder) Modifier.shadow(10.dp, shape, ambientColor = st.shadow.copy(alpha = 0.16f), spotColor = st.shadow.copy(alpha = 0.20f)) else if (fill == container && fill.alpha > 0.5f) Modifier.depth(shape, 8.dp) else Modifier)
            .then(
                // Mono: the app's own round buttons are bare thin icons, like the reference's. Lime: a flat disc, no
                // outline. Others: the fill and a hairline.
                if (needsBorder && !solid && st.template == com.skarif.kairos.data.AppTemplate.MONO) Modifier.clip(shape)
                else Modifier.clip(shape).background(bg).then(
                    if (needsBorder && st.template == com.skarif.kairos.data.AppTemplate.STAGE) Modifier.border(1.dp, c.text.copy(alpha = 0.16f), shape)
                    else if (needsBorder && st.template != com.skarif.kairos.data.AppTemplate.LIME) Modifier.border(c.hairlineWidth, if (st.glass) c.line else c.hairlineSoft, shape) else Modifier,
                ),
            )
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) {
                view.tick()
                if (icon === Ic.Heart) scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(700)) }
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(icon, animationSpec = tween(180), label = "icon") { ic ->
            Icon(ic, contentDescription, tint = fg, modifier = Modifier.size(iconSize))
        }
    }
}

/** Settings > Player > Haptics, for the few places that vibrate through a View and not through Compose. */
object Haptics {
    @Volatile var enabled: Boolean = true
}

/** Stands in for the system haptics when the user turned vibration off: every Compose call does nothing. */
object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/** A light tick under the finger, so a tap feels answered (it follows the phone's touch-feedback setting and Kairos's Haptics switch). */
fun View.tick() {
    if (Haptics.enabled) performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
}

/**
 * A rounded button with a label and an optional icon. [big] is the hero size (60 dp);
 * [small] is the shelf-header size (34 dp) for "Play" and "See all" next to a section title,
 * where the full 44 dp pill crowds the heading. Everything else stays 44 dp.
 */
@Composable
fun Pill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Boolean = false,
    big: Boolean = false,
    small: Boolean = false,
    icon: ImageVector? = null,
    /** A piece of clear glass, with light on its edge in place of the hairline. */
    edge: Boolean = false,
) {
    if (onNightPage()) { OnPage { Pill(text, onClick, modifier, selected, accent, big, small, icon) }; return }
    val c = P.colors
    val template = P.style.template
    val bg = when {
        accent && template == com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Color.White
        accent -> c.accent
        selected -> c.ink
        template == com.skarif.kairos.data.AppTemplate.MIDNIGHT || template == com.skarif.kairos.data.AppTemplate.STAGE -> Color.Transparent
        else -> LocalPillContainer.current ?: wellFill(if (c.dark) c.chip else c.card)
    }
    val fg = when {
        accent && template == com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Color.Black
        accent -> c.onAccent
        selected -> c.inkFg
        else -> c.text
    }
    val interaction = remember { MutableInteractionSource() }
    val view = LocalView.current
    val bgA by animateColorAsState(bg, tween(250), label = "pillBg")
    val fgA by animateColorAsState(fg, tween(250), label = "pillFg")
    // Turning on (a filter, a toggle): a small springy pop, so the change is felt, not just seen.
    val pop = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            pop.animateTo(1.06f, tween(90, easing = FastOutSlowInEasing))
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        wasSelected = selected
    }
    // Mono: small corners instead of a full pill.
    val pillShape = if (template == com.skarif.kairos.data.AppTemplate.MONO) RoundedCornerShape(8.dp) else RoundedCornerShape(50)
    Row(
        modifier
            .height(when { big -> 60.dp; small -> 34.dp; else -> 44.dp })
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .pressScale(interaction, 0.96f)
            .then(if (bg.alpha > 0.5f) Modifier.depth(pillShape, if (small) 6.dp else 8.dp) else Modifier)
            .clip(pillShape)
            .background(bgA)
            .then(
                if (edge) Modifier.clearEdge(pillShape, c.dark) else if (!accent && !selected && template != com.skarif.kairos.data.AppTemplate.LIME) Modifier.border(
                    if (template == com.skarif.kairos.data.AppTemplate.KAIROS) c.hairlineWidth else 1.dp,
                    when (template) { com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Color.White.copy(alpha = 0.3f); com.skarif.kairos.data.AppTemplate.STAGE -> c.text.copy(alpha = 0.18f); else -> c.hairlineSoft },
                    pillShape,
                ) else Modifier,
            )
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) { view.tick(); onClick() }
            .padding(horizontal = if (small) 14.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (small) 6.dp else 8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = fgA, modifier = Modifier.size(if (small) 16.dp else 18.dp))
        // A label that changes ("Scan again" to "Scanning…", "Update now" to "Try again") fades across.
        Crossfade(text, animationSpec = tween(160), label = "pillLabel") { label ->
            Text(
                label, color = fgA, maxLines = 1,
                style = if (template == com.skarif.kairos.data.AppTemplate.STAGE) T.kicker.copy(fontSize = if (big) 22.sp else if (small) 16.sp else 18.sp, lineHeight = 20.sp)
                    else if (big) T.cardTitle else T.label,
            )
        }
    }
}

/*
 * Where buttons go (one rule per kind of place, so a page never invents its own):
 *  - Primary action: `accent = true`. One per row, one per card. `selected` only means "this toggle/chip is on".
 *  - Hero pages (cover on top: album, playlist, artist): [PlayShuffleRow], then one [ActionRow] of secondary pills.
 *  - List pages (Back, then the title): one [ActionRow] under the title, primary first.
 *  - Inside a card or settings group: one [ActionRow] at the bottom, primary first; destructive ones last.
 *  - Full-screen steps (onboarding, new playlist, scan): a single big full-width accent pill at the bottom.
 *  - Dialogs and sheets: cancel on the left, confirm on the right ([KairosDialog] already does this).
 *  - Pills are always left-aligned and 8 dp apart, never centred.
 */

/** One row of pills: left-aligned, 8 dp apart, scrolls sideways instead of squeezing or wrapping when it doesn't fit. */
@Composable
fun ActionRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** The actions of a page that is a list of songs: [extras] (download, like) and shuffle as bare icons, and one filled button, play. */
@Composable
fun PlayActionsRow(
    onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier, shuffleLabel: String = "Shuffle",
    extras: @Composable RowScope.() -> Unit = {},
) {
    val c = P.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // 13 dp out: the icons, not their touch areas, start at the page's margin.
        Row(Modifier.weight(1f).offset(x = (-13).dp)) { extras() }
        PlainIcon(Ic.Shuffle, shuffleLabel, onShuffle)
        Spacer(Modifier.width(10.dp))
        // Midnight: a thin ring on black.
        if (P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT)
            CircleButton(Ic.Play, "Play", onPlay, Modifier.border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape), size = 60.dp, container = Color.Transparent, content = c.text, iconSize = 24.dp)
        else CircleButton(Ic.Play, "Play", onPlay, size = 60.dp, container = c.accent, content = c.onAccent, iconSize = 24.dp)
    }
}

/** A hairline between a page's controls and its list. */
@Composable
fun ListDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 18.dp).height(P.colors.hairlineWidth).background(P.colors.line))
}

/**
 * The download progress arc, drawn around a button: the same ring the per-song
 * DownloadButton has. Null progress draws nothing.
 */
fun Modifier.downloadRing(progress: Float?, accent: Color): Modifier =
    if (progress == null) this
    else this.drawBehind {
        val stroke = 2.5.dp.toPx()
        drawArc(
            accent, -90f, 360f * progress.coerceAtLeast(0.03f), false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }

/**
 * Small icon-above-label action for the row under Play/Shuffle on cover pages
 * (YouTube Music style: Like, Radio, Copy, Download). One word for the label;
 * `selected` tints it accent, the way a filled pill would.
 */
@Composable
fun CoverAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    /** While downloading: the progress ring around the icon, like the per-song download button. */
    progress: Float? = null,
) {
    val c = P.colors
    val view = LocalView.current
    val ring by animateFloatAsState(progress ?: 0f, tween(350, easing = LinearEasing), label = "coverDlRing")
    Column(
        modifier
            .clickable(role = Role.Button, onClickLabel = label) { view.tick(); onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(28.dp).downloadRing(if (progress != null) ring else null, c.accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (selected) c.accent else c.text, modifier = Modifier.size(24.dp))
        }
        Text(label, style = T.small, color = if (selected) c.accent else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The one big highlighted card on a tool page (the sleep timer's countdown, the equalizer's band):
 * Kairos fills it with the album colour; Midnight an outline on black
 * with a faint glow of the album colour. [content] gets the colour for text on it.
 */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.(fg: Color) -> Unit) {
    val c = P.colors
    when (P.style.template) {
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Column(
            modifier.fillMaxWidth().clip(Shapes.card)
                .background(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.22f), Color.Transparent)))
                .border(1.dp, Color.White.copy(alpha = 0.22f), Shapes.card).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content(c.text) }
        else -> Card(modifier, color = c.accent) { content(c.onAccent) }
    }
}

/** Rounded content card from the design. */
@Composable
fun Card(modifier: Modifier = Modifier, color: Color = P.colors.card, content: @Composable ColumnScope.() -> Unit) {
    if (onNightPage()) { val white = color.onTop(); OnTop { Card(modifier, white, content) }; return }
    // Midnight has no boxes: each group is a flat section on black, set off by a thin line above it.
    if (P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT && color == P.colors.card) {
        val line = P.colors.line
        Column(
            modifier.fillMaxWidth().drawBehind { drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 0.5.dp.toPx()) }.padding(horizontal = 4.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
        return
    }
    Column(
        modifier
            .fillMaxWidth()
            .cardSurface(Radius.card, color)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/**
 * The seek bar as a bar chart of the song (design reference: the finance chart card).
 * The played part fills continuously across the bars, a black playhead marks the position,
 * and while playing the bars near the playhead gently pulse.
 * Bar heights are a stable pattern per song; a real waveform needs decoding the file.
 */
@Composable
fun WaveformSeek(
    position: State<Long>,
    durationMs: Long,
    seed: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    barsHeight: Dp = 56.dp,
    bars: Int = 36,
    playing: Boolean = false,
) {
    val c = P.colors
    // Stage: many thin bars standing on one line, white where played and grey ahead, on the bare page.
    val stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    val bars = if (stage) 110 else bars
    // Stage: hairline bars with spiky heights, like a real waveform; the others: even, chunky bars.
    val heights = remember(seed, bars) { val r = Random(seed); List(bars) { if (stage) 0.14f + 0.86f * r.nextFloat().pow(1.5f) else 0.25f + r.nextFloat() * 0.75f } }
    // Reused by every frame's drawing, so a playing song makes no garbage.
    val tops = remember(bars) { FloatArray(bars) }
    val tall = remember(bars) { FloatArray(bars) }
    // New song: the bars grow up from the baseline one after another, left to right.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(seed) { appear.snapTo(0f); appear.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    // Frame clock for the bars' motion; only ticks while playing.
    val clock = produceState(0f, playing) {
        if (!playing) return@produceState
        val t0 = withFrameMillis { it } - (value * 1000).toLong()
        while (true) withFrameMillis { t -> ((t - t0) / 1000f).let { if (it - value >= SCENE_STEP_NANOS / 1e9f) value = it } }
    }
    val motion by animateFloatAsState(if (playing) 1f else 0f, tween(600), label = "motion")
    // While scrubbing, the bar shows where your finger is and seeks once, when you let go.
    val scrubState = remember { mutableStateOf<Float?>(null) }
    var scrub by scrubState
    val sway = rememberSeekSway(scrubState, enabled = true)
    val lens by animateFloatAsState(if (scrub != null) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "lens")
    fun frac(): Float = scrub ?: if (durationMs > 0) (position.value.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    // For screen readers: once a second is enough, and not on every frame.
    val spoken by remember(position) { derivedStateOf { position.value / 1000 * 1000 } }
    val shownSec by remember(durationMs) {
        derivedStateOf { (scrub?.let { (it * durationMs).toLong() } ?: position.value) / 1000 }
    }
    var widthPx by remember { mutableIntStateOf(0) }
    var tipW by remember { mutableIntStateOf(0) }
    val tipScale by animateFloatAsState(if (scrub != null) 1f else 0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium), label = "tip")
    fun xToFrac(x: Float) = if (widthPx > 0) (x / widthPx).coerceIn(0f, 1f) else 0f
    Column(
        modifier
            .fillMaxWidth()
            .then(
                Modifier.padding(top = 6.dp),
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(barsHeight)
                .onSizeChanged { widthPx = it.width }
                .pointerInput(durationMs) { detectTapGestures { if (durationMs > 0) onSeek((xToFrac(it.x) * durationMs).toLong()) } }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { scrub = xToFrac(it.x) },
                        onDragEnd = { scrub?.let { f -> if (durationMs > 0) onSeek((f * durationMs).toLong()) }; scrub = null },
                        onDragCancel = { scrub = null },
                    ) { change, _ -> change.consume(); scrub = xToFrac(change.position.x) }
                }
                .semantics {
                    contentDescription = "Seek bar"
                    progressBarRangeInfo = ProgressBarRangeInfo(if (durationMs > 0) (spoken.toFloat() / durationMs).coerceIn(0f, 1f) else 0f, 0f..1f)
                    setProgress { v -> onSeek((v * durationMs).toLong()); true }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val gap = (if (stage) 1.5f else 3f).dp.toPx()
                val w = (size.width - gap * (bars - 1)) / bars
                val playX = frac() * size.width
                val t = clock.value
                val radius = CornerRadius(if (stage) 0.75.dp.toPx() else minOf(w / 2, 6.dp.toPx()))
                val unplayedColor = if (stage) c.fixed.text.copy(alpha = 0.25f) else c.fixed.muted.copy(alpha = if (c.fixed.dark) 0.28f else 0.24f)
                val playedColor = if (stage) c.fixed.text else c.fixed.accent
                val a = appear.value
                val push = sway.value
                heights.forEachIndexed { i, h ->
                    val left = i * (w + gap)
                    val cx = left + w / 2
                    val grow = ((a * 1.6f) - i.toFloat() / bars * 0.6f).coerceIn(0f, 1f)
                    val near = (1f - abs(cx - playX) / (w * 4.5f)).coerceIn(0f, 1f)
                    val played = cx < playX
                    val wave = if (played) 0.06f * sin(t * 4.2f - i * 0.55f) else 0.02f * sin(t * 1.4f + i * 0.4f)
                    val beat = 0.5f + 0.5f * sin(t * 9.1f + i * 1.3f) * sin(t * 2.7f + i * 0.8f)
                    val lensK = lens * (1f - (abs(cx - playX) / (w * 3f)).coerceIn(0f, 1f))
                    val scale = 1f + motion * (wave + near * near * (beat * 0.28f - 0.06f)) + lensK * 0.35f +
                        // A fast drag pushes a wave ahead of the finger and leaves a dip behind it.
                        push * 0.7f * sin((cx - playX) / size.width * 22f) * exp(-abs(cx - playX) / size.width * 7f)
                    val bh = (size.height * h * scale * grow).coerceIn(w, size.height)
                    // Center-aligned bars look cleaner and more modern than bottom-aligned bars.
                    val top = if (stage) size.height - bh else (size.height - bh) / 2f // Stage: bars stand on the baseline
                    tops[i] = top; tall[i] = bh
                }
                for (i in 0 until bars) drawRoundRect(unplayedColor, Offset(i * (w + gap), tops[i]), Size(w, tall[i]), radius)
                clipRect(right = playX) {
                    for (i in 0 until bars) {
                        val left = i * (w + gap)
                        if (left >= playX) break
                        drawRoundRect(playedColor, Offset(left, tops[i]), Size(w, tall[i]), radius)
                    }
                }
                if (stage) return@Canvas // no playhead: the white bars show where you are
                val ph = 3.dp.toPx()
                val halo = (5.dp.toPx() + motion * 3.dp.toPx() * (0.5f + 0.5f * sin(t * 3f))) * (1f + lens)
                drawRoundRect(
                    c.fixed.accent.copy(alpha = 0.26f), Offset((playX - halo).coerceIn(0f, size.width - 2 * halo), 0f),
                    Size(2 * halo, size.height), CornerRadius(halo),
                )
                drawRoundRect(
                    c.fixed.text, Offset((playX - ph / 2).coerceIn(0f, size.width - ph), 0f),
                    Size(ph, size.height), CornerRadius(ph / 2),
                )
            }
            if (widthPx > 0 && scrub != null) {
                Text(
                    formatTime(shownSec * 1000),
                    style = T.num,
                    color = if (stage) c.inkFg else c.onAccent,
                    modifier = Modifier
                        .onSizeChanged { tipW = it.width }
                        .offset {
                            val tipX = ((frac() * widthPx) - tipW / 2f).roundToInt().coerceIn(0, (widthPx - tipW).coerceAtLeast(0))
                            IntOffset(tipX, (-28).dp.roundToPx())
                        }
                        .graphicsLayer { scaleX = tipScale; scaleY = tipScale; alpha = tipScale.coerceIn(0f, 1f); transformOrigin = TransformOrigin(0.5f, 1f) }
                        .clip(RoundedCornerShape(50))
                        .background(if (stage) c.ink else c.accent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        // Aligned by baseline: the minus sign comes from a fallback font, which sat the remaining time lower.
        Row(Modifier.fillMaxWidth().padding(horizontal = if (stage) 18.dp else 0.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shownSec * 1000), Modifier.alignByBaseline(), style = T.num, color = c.text)
            Text(
                if (stage) formatTime(durationMs) else "−" + formatTime((durationMs - shownSec * 1000).coerceAtLeast(0)),
                Modifier.alignByBaseline(), style = T.num, color = c.muted,
            )
        }
    }
}

/**
 * Settings that don't apply right now (another choice overrides them, or the phone can't do it): shown
 * dimmed, not touchable, with one line saying why, instead of silently doing nothing.
 */
@Composable
fun Gate(enabled: Boolean, reason: String?, content: @Composable ColumnScope.() -> Unit) {
    val c = P.colors
    val a by animateFloatAsState(if (enabled) 1f else 0.38f, tween(200), label = "gate")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimatedVisibility(!enabled && reason != null) {
            Row(
                Modifier.fillMaxWidth().clip(Shapes.small).background(c.chip).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.Info, null, tint = c.muted, modifier = Modifier.size(18.dp))
                Text(reason ?: "", style = T.small, color = c.text)
            }
        }
        Box {
            Column(
                Modifier.fillMaxWidth().graphicsLayer { alpha = a }
                    .then(if (enabled) Modifier else Modifier.clearAndSetSemantics { reason?.let { contentDescription = it }; disabled() }),
                verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
            )
            if (!enabled) Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                },
            )
        }
    }
}

/** A card of settings that shows only its name and [hint] until it is tapped, so a page of them fits the screen. */
@Composable
fun FoldCard(title: String, hint: String, start: Boolean = false, content: @Composable ColumnScope.() -> Unit) = Card { MoreOptions(title, hint, start, content) }

/** Settings few people touch, folded away under [title]. A search that lands on the page opens them, so it can find its row. */
@Composable
fun MoreOptions(title: String, hint: String, start: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val c = P.colors
    val searched = LocalSettingTarget.current != null
    var open by rememberSaveable { mutableStateOf(searched || start) }
    LaunchedEffect(searched) { if (searched) open = true }
    val turn by animateFloatAsState(if (open) 90f else 0f, Motion.snappy(), label = "more")
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.settingAnchor(title).fillMaxWidth().heightIn(min = 52.dp).clip(Shapes.small)
                .clickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open") { open = !open }
                .semantics { stateDescription = if (open) "Open" else "Closed" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = T.title, color = c.text)
                Text(hint, style = T.small, color = c.muted)
            }
            Icon(Ic.Chevron, null, Modifier.size(20.dp).graphicsLayer { rotationZ = turn }, tint = c.muted)
        }
        AnimatedVisibility(open) { Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content) }
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null, enabled: Boolean = true) {
    val c = P.colors
    Row(
        Modifier
            .settingAnchor(title)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.title, color = c.text)
            if (subtitle != null) Text(subtitle, style = T.small, color = c.muted)
        }
        KairosSwitch(checked)
    }
}

/** The switch of a row; the row is what is pressed. */
@Composable
internal fun KairosSwitch(checked: Boolean) {
    val c = P.colors
    Switch(
        checked = checked,
        onCheckedChange = null,
        colors = SwitchDefaults.colors(
            checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent,
            uncheckedTrackColor = wellFill(c.chip), uncheckedThumbColor = c.muted, uncheckedBorderColor = c.line,
        ),
    )
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, track: Color? = null) {
    if (onNightPage()) { OnPage { Segmented(options, selected, onSelect, modifier, onPageFill()) }; return }
    val c = P.colors
    val n = options.size.coerceAtLeast(1)
    // One highlight that slides to the chosen option on a spring, stretching a little toward where
    // it's going (the same motion as the player's Audio | Video switch), instead of a colour swap.
    val at = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { at.animateTo(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = 480f)) }
    // Midnight's switches are white, like its other pills: a whole slab of album colour is too loud on black.
    val template = P.style.template
    val midnight = template == com.skarif.kairos.data.AppTemplate.MIDNIGHT
    val accent = if (midnight) c.ink else c.accent
    val onAccent = if (midnight) c.inkFg else c.onAccent
    // Follows the track's corners, so a square-cornered template has no round pill inside a square box.
    val corner = (Radius.item - 4.dp).coerceIn(4.dp, 21.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(Shapes.item)
            .background(track ?: wellFill(if (c.dark) c.chip else c.line))
            .padding(4.dp)
            .drawBehind {
                val gap = 4.dp.toPx()
                val w = (size.width - gap * (n - 1)) / n
                val inset = 3.dp.toPx()
                val pos = at.value
                val stretch = (abs(pos - selected) * w * 0.35f).coerceAtMost(w * 0.3f)
                val x = pos * (w + gap) - if (pos > selected) stretch else 0f
                drawRoundRect(
                    accent, topLeft = Offset(x, inset), size = Size(w + stretch, size.height - inset * 2),
                    cornerRadius = CornerRadius(corner.toPx()),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val press = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .weight(1f)
                    // 48 dp to tap; the pill itself stays 42 dp.
                    .padding(vertical = 3.dp)
                    .height(42.dp)
                    .pressScale(press, 0.95f)
                    .clip(RoundedCornerShape(corner))
                    .selectable(selected = on, interactionSource = press, indication = ripple(), role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = if (template == com.skarif.kairos.data.AppTemplate.STAGE) T.kicker.copy(fontSize = 18.sp, lineHeight = 20.sp) else T.label.copy(fontSize = 14.sp), color = animateColorAsState(if (on) onAccent else c.text, tween(220), label = "segT").value, maxLines = 1)
            }
        }
    }
}

/**
 * A page's tabs: plain words, the open one on a pill of clear glass in Kairos and with a dot under it in the templates;
 * either mark slides along. At most one such row on a page; a second choice is a [PickHeading]. Evenly spread
 * from edge to edge; scrolls sideways where the words don't fit.
 */
@Composable
fun <T> WordTabs(
    options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier,
    /** Where the parts are pages to swipe: between which two of them you are. The mark goes along with the finger, and [selected] doesn't count. */
    at: (() -> Float)? = null,
) {
    val c = P.colors
    val view = LocalView.current
    val boxes = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val near by remember(at, options) { derivedStateOf { at?.invoke()?.roundToInt()?.coerceIn(0, options.lastIndex) ?: -1 } }
    val index = if (at != null) near else options.indexOf(selected)
    val target = boxes[index]
    val from = remember { Animatable(Float.NaN) }
    val to = remember { Animatable(Float.NaN) }
    LaunchedEffect(target) {
        if (target == null || at != null) return@LaunchedEffect
        val move = spring<Float>(dampingRatio = 0.8f, stiffness = 480f)
        if (from.value.isNaN()) { from.snapTo(target.left); to.snapTo(target.right) }
        else { launch { from.animateTo(target.left, move) }; to.animateTo(target.right, move) }
    }
    val stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    val pill = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS
    val side = if (pill) 14.dp else 12.dp
    val glass = Color.White.copy(alpha = if (c.dark) 0.16f else 0.42f)
    val clear = clearBars()
    val dark = c.dark
    Row(
        // The full width stays its least width inside the scroll, so short rows spread out.
        modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState()).selectableGroup().drawBehind {
                val (from, to) = if (at != null) {
                    val now = at().coerceIn(0f, options.lastIndex.toFloat())
                    val a = boxes[now.toInt()] ?: return@drawBehind
                    val b = boxes[now.toInt() + 1] ?: a
                    val k = now - now.toInt()
                    a.left + (b.left - a.left) * k to a.right + (b.right - a.right) * k
                } else from.value to to.value
                if (target == null || from.isNaN()) return@drawBehind
                if (pill) {
                    val inset = 4.dp.toPx()
                    val left = from - side.toPx()
                    val h = size.height - inset * 2
                    val wide = Size(to + side.toPx() - left, h)
                    drawRoundRect(glass, Offset(left, inset), wide, CornerRadius(h / 2f))
                    if (clear) translate(left, inset) { drawRoundRect(edgeLight(dark, Offset(wide.width, h)), size = wide, cornerRadius = CornerRadius(h / 2f), alpha = 0.8f, style = Stroke(1.dp.toPx())) }
                } else drawCircle(c.fixed.text, 2.5.dp.toPx(), Offset((from + to) / 2f, target.bottom - 4.dp.toPx())) // not the accent: it is the wallpaper's own colour
            },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        options.forEachIndexed { i, o ->
            val on = i == index
            val fg by animateColorAsState(if (on) c.text else if (pill) c.text.copy(alpha = 0.74f) else c.muted, tween(220), label = "tabFg")
            Box(
                Modifier
                    .clip(if (pill) CircleShape else RoundedCornerShape(12.dp))
                    .selectable(selected = on, role = Role.Tab) { view.tick(); onSelect(o) }
                    .heightIn(min = 48.dp)
                    .padding(start = if (i == 0 && !pill) 0.dp else side, end = if (i == options.lastIndex && !pill) 0.dp else side, bottom = if (pill) 0.dp else 4.dp)
                    // The word itself, so the mark is centred on it.
                    .onPlaced { boxes[i] = androidx.compose.ui.geometry.Rect(it.positionInParent(), it.size.toSize()) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o), color = fg, maxLines = 1,
                    style = if (stage) T.kicker.copy(fontSize = 19.sp, lineHeight = 21.sp)
                    else T.bodyLarge.copy(fontSize = if (pill) 16.5.sp else 17.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                )
            }
        }
    }
}

/** A bare icon with a full touch area: every button that is not the page's one filled action. */
@Composable
fun PlainIcon(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = P.colors.text, iconSize: Dp = 22.dp) =
    CircleButton(icon, label, onClick, modifier, size = 48.dp, container = Color.Transparent, content = tint, iconSize = iconSize)

/** [PageTop] for a tab page; Stage and Lime keep their own bar with the page's [name], and their headline under it if there is one. */
@Composable
fun TabTop(
    name: String, title: androidx.compose.ui.text.AnnotatedString, onMenu: () -> Unit, onZen: () -> Unit, line: String,
    headline: Boolean = false, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
) {
    val own = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE || P.style.template == com.skarif.kairos.data.AppTemplate.LIME
    if (own) TabHeader(name, left = { PlainIcon(Ic.Menu, "Menu", onMenu) }, right = { Row { actions() } }) {
        if (headline) DoodleTitle(title, oneLine = true)
        Column { content() }
    } else PageTop(title, onMenu, onZen, line, actions = actions, content = content)
}

/** A section's heading that is also its switch: tap it and pick what the section shows. [beside]: the option that also has a button of its own at the far end, one tap away; -1 for none. */
@Composable
fun PickHeading(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, beside: Int = -1) {
    if (beside in options.indices) {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickHeading(options, selected, onSelect, Modifier.weight(1f))
            // On the page itself: a light piece of the glass, not the dark well a pill has on a card.
            val clear = P.colors.dark && clearPane()
            val lit = if (clear) Color.White.copy(alpha = 0.17f) else LocalPillContainer.current
            CompositionLocalProvider(LocalPillContainer provides lit) { Pill(options[beside], { onSelect(beside) }, Modifier.minimumInteractiveComponentSize(), small = true, edge = clear) }
        }
        return
    }
    val c = P.colors
    val view = LocalView.current
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) -90f else 90f, label = "pickTurn")
    Box(modifier) {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp))
                .clickable(enabled = options.size > 1, role = Role.DropdownList, onClickLabel = "Choose what to show") { view.tick(); open = true }
                .heightIn(min = 48.dp).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(options[selected], Modifier.weight(1f, fill = false).semantics { heading() }, style = T.h2, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (options.size > 1) Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = turn })
        }
        OnTop {
            val top = P.colors
            androidx.compose.material3.DropdownMenu(
                open, { open = false }, shape = RoundedCornerShape(22.dp * com.skarif.kairos.ui.theme.Radius.scale),
                containerColor = (P.style.surfaces?.sheet ?: top.sheet).copy(alpha = 1f), shadowElevation = 10.dp,
            ) {
                options.forEachIndexed { i, o ->
                    androidx.compose.material3.DropdownMenuItem(
                        { Text(o, style = T.label, color = top.text) },
                        { view.tick(); open = false; onSelect(i) },
                        Modifier.widthIn(min = 190.dp).semantics { this.selected = i == selected },
                        trailingIcon = if (i == selected) ({ Icon(Ic.Check, null, tint = top.text, modifier = Modifier.size(18.dp)) }) else null,
                    )
                }
            }
        }
    }
}

/**
 * The top of every main page, the same height on all of them. Kairos: a light glass panel; the
 * title on the first line with the flower (Zen) and the menu at the far end, a [line] under it and the page's tabs.
 * The templates run to the top edge, with the title and at most two bare icons on one line (the menu last).
 */
@Composable
fun PageTop(
    title: androidx.compose.ui.text.AnnotatedString, onMenu: () -> Unit, onZen: () -> Unit, line: String, modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit = {},
) {
    if (onNightPage()) {
        // The panel is white there: while it is under the phone's clock and icons, they are dark.
        var there by remember { mutableStateOf(true) }
        if (there) DisposableEffect(Unit) { LightTop.count++; onDispose { LightTop.count-- } }
        val edge = with(LocalDensity.current) { 40.dp.toPx() }
        OnTop { PageTop(title, onMenu, onZen, line, modifier.onGloballyPositioned { there = it.positionInRoot().y + it.size.height > edge }, actions, content) }
        return
    }
    val c = P.colors
    if (P.style.template != com.skarif.kairos.data.AppTemplate.KAIROS) {
        Column(modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 10.dp)) {
            // 13 dp out: the icon, not its touch area, ends at the page's margin.
            Row(Modifier.fillMaxWidth().padding(bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                DoodleTitle(title, Modifier.weight(1f).padding(bottom = 6.dp), oneLine = true)
                Row(Modifier.offset(x = 13.dp)) { actions(); PlainIcon(Ic.Menu, "Menu", onMenu) }
            }
            content()
        }
        return
    }
    Column(modifier.headerPanel(top = 0.dp, bottom = 8.dp)) {
        val end = title.spanStyles.lastOrNull()?.item ?: androidx.compose.ui.text.SpanStyle()
        val stopped = remember(title) { title + androidx.compose.ui.text.AnnotatedString(".", end) }
        // The title takes the first line; the flower and the menu sit at its far end, the menu last.
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            DoodleTitle(stopped, Modifier.weight(1f).semantics { heading() }, oneLine = true, grow = 1.1f)
            Row(Modifier.offset(x = 13.dp)) {
                actions()
                PlainIcon(Ic.Zen, "Zen", onZen, iconSize = 26.dp)
                PlainIcon(Ic.Menu, "Menu", onMenu, iconSize = 24.dp)
            }
        }
        Row(Modifier.padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(width = 40.dp, height = 4.dp).clip(CircleShape).background(c.fixed.accent))
            Text(line, style = T.label.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        content()
    }
}

/** Room at the end of a tab's page for the bars over it: the mini player and the page buttons. */
val pageFoot: Dp @Composable get() = if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS) 208.dp else 196.dp

/** Scrolled this far, Kairos' [PageTop] has only its tabs left: [MiniTop] takes over with them in the same place. */
val MINI_AT = 88.dp

/** [PageTop] once the page has scrolled, in Kairos: its first line with the page's [title], and the tabs. */
@Composable
fun BoxScope.MiniTop(
    title: String, visible: () -> Boolean, onMenu: () -> Unit, onZen: () -> Unit, onTop: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}, tabs: (@Composable () -> Unit)?,
) = CompactTitleBar(title, visible, onTop = onTop, content = {
    val c = P.colors
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 0.dp, bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = T.title.copy(fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.offset(x = 13.dp)) {
                actions()
                PlainIcon(Ic.Zen, "Zen", onZen, iconSize = 23.dp)
                PlainIcon(Ic.Menu, "Menu", onMenu, iconSize = 21.dp)
            }
        }
        tabs?.invoke()
    }
})

/**
 * One-of-several pills in a row (search types, tabs, quality). The chosen one is marked by a single
 * highlight that slides to it on a spring and stretches a little toward where it's going, as in the
 * player's Audio | Video switch, instead of one pill turning dark while another turns light.
 * Works inside a sideways-scrolling row. [fill] gives every pill an equal share of the width.
 */
@Composable
fun <T> PillGroup(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: (T) -> ImageVector? = { null },
    fill: Boolean = false,
    small: Boolean = false,
    gap: Dp = 8.dp,
) {
    if (onNightPage()) { OnPage { PillGroup(options, selected, label, onSelect, modifier, icon, fill, small, gap) }; return }
    val c = P.colors
    val view = LocalView.current
    val boxes = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val index = options.indexOf(selected)
    val target = boxes[index]
    val left = remember { Animatable(0f) }
    val wide = remember { Animatable(0f) }
    val spec = spring<Float>(dampingRatio = 0.72f, stiffness = 480f)
    LaunchedEffect(target) {
        if (target == null || target.width <= 0f) return@LaunchedEffect
        if (wide.value <= 0f) { left.snapTo(target.left); wide.snapTo(target.width); return@LaunchedEffect }
        launch { wide.animateTo(target.width, spec) }
        left.animateTo(target.left, spec)
    }
    val rest = (LocalPillContainer.current ?: if (c.dark) c.chip else c.card).let { if (it == c.chip || it == c.card) wellFill(it) else it }
    val ink = c.ink
    val hair = c.hairlineSoft
    // Mono: the same small corners as its buttons.
    val square = P.style.template == com.skarif.kairos.data.AppTemplate.MONO
    fun androidx.compose.ui.graphics.drawscope.DrawScope.round(h: Float) = CornerRadius(if (square) 8.dp.toPx() else h / 2f)
    val hairW = if (P.style.template == com.skarif.kairos.data.AppTemplate.LIME) 0.dp else c.hairlineWidth // Lime: flat chips
    Row(
        modifier.drawBehind {
            for ((k, b) in boxes) {
                if (k >= options.size) continue
                drawRoundRect(rest, topLeft = b.topLeft, size = b.size, cornerRadius = round(b.height))
                if (hairW > 0.dp) drawRoundRect(hair, topLeft = b.topLeft, size = b.size, cornerRadius = round(b.height), style = androidx.compose.ui.graphics.drawscope.Stroke(hairW.toPx()))
            }
            val t = target ?: return@drawBehind
            if (wide.value <= 0f) return@drawBehind
            val travel = abs(left.value - t.left)
            val stretch = (travel * 0.35f).coerceAtMost(t.height * 0.8f)
            val x = if (t.left > left.value) left.value else left.value - stretch
            drawRoundRect(ink, topLeft = Offset(x, t.top), size = Size(wide.value + stretch, t.height), cornerRadius = round(t.height))
        },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        options.forEachIndexed { i, o ->
            val on = i == index
            val press = remember { MutableInteractionSource() }
            val fg by animateColorAsState(if (on) c.inkFg else c.text, tween(220), label = "groupFg")
            val ic = icon(o)
            Row(
                (if (fill) Modifier.weight(1f) else Modifier)
                    .onPlaced { boxes[i] = androidx.compose.ui.geometry.Rect(it.positionInParent(), it.size.toSize()) }
                    .height(if (small) 34.dp else 44.dp)
                    .pressScale(press, 0.95f)
                    .clip(if (square) RoundedCornerShape(8.dp) else RoundedCornerShape(50))
                    .selectable(selected = on, interactionSource = press, indication = ripple(), role = Role.Tab) { view.tick(); onSelect(o) }
                    .padding(horizontal = if (small) 14.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (small) 6.dp else 8.dp, Alignment.CenterHorizontally),
            ) {
                if (ic != null) Icon(ic, null, tint = fg, modifier = Modifier.size(if (small) 16.dp else 18.dp))
                Text(label(o), color = fg, style = if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) T.kicker.copy(fontSize = 18.sp, lineHeight = 20.sp) else T.label, maxLines = 1)
            }
        }
    }
}

@Composable
fun RadioCard(title: String, description: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    if (onNightPage()) { OnTop { RadioCard(title, description, selected, onClick, enabled) }; return }
    val c = P.colors
    val bg by animateColorAsState(if (selected) c.tint else wellFill(c.card), tween(200), label = "radioBg")
    val edge by animateColorAsState(if (selected) c.accent else c.hairline, tween(200), label = "radioEdge")
    val ring by animateColorAsState(if (selected) c.accent else c.line, tween(200), label = "radioRing")
    val edgeW by animateDpAsState(if (selected) 2.dp else c.hairlineWidth, tween(200), label = "radioEdgeW")
    val dot by animateFloatAsState(if (selected) 1f else 0f, Motion.bouncy(), label = "radioDot")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.item)
            .background(bg)
            .border(edgeW, edge, Shapes.item)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(22.dp).border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(10.dp).graphicsLayer { scaleX = dot; scaleY = dot }.clip(CircleShape).background(c.accent))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.title, color = if (enabled) c.text else c.muted)
            Text(description, style = T.small, color = c.muted)
        }
    }
}

/** Row of filled and dashed pills, the design's progress meter. */
@Composable
fun PillMeter(filled: Int, total: Int, color: Color, modifier: Modifier = Modifier, height: Dp = 30.dp) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            val shape = RoundedCornerShape(11.dp)
            // Each pill fills (or empties) on a spring; drawn, so a meter changing never recomposes.
            val fill by animateFloatAsState(if (i < filled) 1f else 0f, Motion.snappy(), label = "meterFill")
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .clip(shape)
                    .drawMeterPill(color) { fill },
            )
        }
    }
}

private fun Modifier.drawMeterPill(color: Color, fill: () -> Float): Modifier = this.drawBehind {
    val f = fill()
    val w = 1.5.dp.toPx()
    if (f > 0f) drawRect(color, alpha = f)
    if (f < 1f) drawRoundRect(
        color.copy(alpha = 0.45f * (1f - f)),
        topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(11.dp.toPx() - w / 2), style = Stroke(w),
    )
}

/** Bars with hatched fill; the selected bar is solid black with a tooltip (finance reference). */
@Composable
fun HatchedBars(
    values: List<Float>,
    labels: List<String>,
    selected: Int,
    tooltip: String?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 150.dp,
    /** What a screen reader says for each bar. */
    names: List<String> = labels,
    /** When set, dragging on the chart paints values: the bar under the finger follows its height (0 bottom, 1 top). */
    onValueChange: ((index: Int, fraction: Float) -> Unit)? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    bars: Color = P.colors.onAccent,
) {
    val c = P.colors
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    val select by rememberUpdatedState(onSelect)
    // While a finger is painting, bars follow it at once instead of easing, or they would trail behind it.
    var painting by remember { mutableStateOf(false) }
    val many = values.size > 7
    val gap = if (many) 5.dp else 8.dp
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().height(chartHeight).then(
                if (onValueChange == null) Modifier else Modifier.pointerInput(values.size) {
                    awaitEachGesture {
                        val n = values.size.coerceAtLeast(1)
                        fun band(x: Float) = (x / size.width * n).toInt().coerceIn(0, n - 1)
                        fun level(y: Float) = (1f - y / size.height).coerceIn(0f, 1f)
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // A tap only selects the bar; the value changes once the finger really drags.
                        select(band(down.position.x))
                        val first = awaitTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() }
                            ?: return@awaitEachGesture
                        painting = true
                        change?.invoke(band(first.position.x), level(first.position.y))
                        drag(first.id) { ch ->
                            ch.consume()
                            change?.invoke(band(ch.position.x), level(ch.position.y))
                        }
                        painting = false
                        finished?.invoke()
                    }
                },
            ),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom,
        ) {
            values.forEachIndexed { i, v ->
                val on = i == selected
                Box(
                    Modifier.weight(1f).fillMaxSize().selectable(selected = on, role = Role.Tab) { onSelect(i) }
                        .semantics { contentDescription = names.getOrElse(i) { "" } },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    // Bars grow up from the baseline, left to right the first time; after that they ease to new values.
                    val grow = remember { Animatable(0f) }
                    LaunchedEffect(v) {
                        if (painting) { grow.snapTo(v.coerceIn(0.04f, 1f)); return@LaunchedEffect }
                        if (grow.value == 0f) delay(i.coerceAtMost(12) * 25L)
                        grow.animateTo(v.coerceIn(0.04f, 1f), Motion.spatial())
                    }
                    // Hatched and solid fade across each other as the selection moves.
                    val solid by animateFloatAsState(if (on) 1f else 0f, Motion.snappy(), label = "barSelected")
                    Canvas(Modifier.fillMaxWidth().fillMaxSize()) {
                        val h = size.height * grow.value
                        val top = size.height - h
                        val r = CornerRadius(10.dp.toPx())
                        // A faint full-height column behind every bar, so a mostly empty chart still reads as a chart.
                        drawRoundRect(bars, cornerRadius = r, alpha = 0.10f)
                        if (solid < 1f && v > 0f) {
                            val path = Path().apply { addRoundRect(RoundRect(0f, top, size.width, size.height, r)) }
                            clipPath(path) {
                                var x = -h
                                while (x < size.width) {
                                    drawLine(bars.copy(alpha = 0.42f * (1f - solid)), Offset(x, size.height), Offset(x + h, top), strokeWidth = 2.dp.toPx())
                                    x += 6.dp.toPx()
                                }
                            }
                        }
                        if (solid > 0f) drawRoundRect(bars, Offset(0f, top), Size(size.width, h), r, alpha = solid)
                    }
                    if (on && tooltip != null) {
                        Text(
                            tooltip, style = T.smallBold, color = Color(0xFF151515),
                            // Wider than a narrow bar when it has to be: "29m" was cut to "29".
                            modifier = Modifier.align(Alignment.TopCenter).wrapContentWidth(
                                // On thin bars the end labels grow inwards, so the card never cuts them.
                                if (many && i == 0) Alignment.Start else if (many && i == values.lastIndex) Alignment.End else Alignment.CenterHorizontally,
                                unbounded = true,
                            ).clip(RoundedCornerShape(50)).background(Color.White)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            labels.forEachIndexed { i, l ->
                Text(
                    l, Modifier.weight(1f), style = T.small.copy(fontWeight = if (i == selected) FontWeight.ExtraBold else FontWeight.Medium),
                    color = c.onAccent, textAlign = TextAlign.Center, maxLines = 1,
                )
            }
        }
    }
}

/**
 * A real bottom sheet: drag it down to close, tap outside to close, and the page behind stays
 * put. [content] gets a `close` that slides the sheet away before [onDismiss] runs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KairosSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    if (onNightPage()) { OnTop { KairosSheet(onDismiss, content) }; return }
    val c = P.colors
    val glass = glassWindow()
    val state = rememberBottomSheetState(
        SheetValue.Hidden,
        setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val closing = remember { AtomicBoolean(false) }
    val close: () -> Unit = {
        // Once only: a double tap on Done used to call onDismiss twice.
        if (closing.compareAndSet(false, true)) {
            scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() else closing.set(false) }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = glassSheet(c.sheet),
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        scrimColor = Color(if (glass) 0x33000000 else 0x66000000),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(c.muted.copy(alpha = 0.5f)))
        },
    ) {
        val blur by animateFloatAsState(if (state.targetValue == SheetValue.Hidden) 0f else 1f, tween(260), label = "blurBehind")
        BlurBehind { blur }
        CompositionLocalProvider(LocalOnGlass provides glass) { content(close) }
    }
}

/**
 * What lets a page's small title bar frost the page under it. [ScreenBackground] records the page
 * into [source] and draws the bar itself, so the bar can draw a blurred copy of what scrolls behind
 * it. [CompactTitleBar] only tells this state what to show.
 */
@Stable
class GlassState(
    val source: GraphicsLayer,
    val frost: GraphicsLayer,
) {
    /** Null while the page has no small title bar. */
    var title by mutableStateOf<String?>(null)
    var showBar by mutableStateOf(false)
    /** What the bar shows in place of the centred title, for a page with buttons in it (Library). */
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
    /** Small buttons at the bar's two ends, the same ones the page's own header has. */
    var left by mutableStateOf<(@Composable () -> Unit)?>(null)
    var right by mutableStateOf<(@Composable () -> Unit)?>(null)
    var onTop: () -> Unit = {}
}

val LocalGlass = staticCompositionLocalOf<GlassState?> { null }

/**
 * iOS large-title behaviour: once the page's big title has scrolled away, a small frosted bar with
 * the title fades in at the top. Tapping it scrolls back to the top. On Android 12 and up the bar
 * blurs what is under it; older versions get a plainer, more opaque bar. [visible] is read in here and
 * nowhere else: read by the page, it rebuilt the whole page in the very moment the bar appeared.
 */
@Composable
fun BoxScope.CompactTitleBar(
    title: String, visible: () -> Boolean, content: (@Composable () -> Unit)? = null,
    left: (@Composable () -> Unit)? = null, right: (@Composable () -> Unit)? = null, onTop: () -> Unit,
) {
    val glass = LocalGlass.current
    val show = visible()
    if (glass != null) {
        // Hand over to ScreenBackground, which draws the bar above the recorded page. The slots are
        // stable wrappers reading the latest lambdas: a fresh lambda every recomposition used to
        // rebuild the bar mid-scroll, which froze and jumped while scrolling to the top.
        val latestContent by rememberUpdatedState(content)
        val latestLeft by rememberUpdatedState(left)
        val latestRight by rememberUpdatedState(right)
        val latestOnTop by rememberUpdatedState(onTop)
        val stableContent: @Composable () -> Unit = remember { { latestContent?.invoke() } }
        val stableLeft: @Composable () -> Unit = remember { { latestLeft?.invoke() } }
        val stableRight: @Composable () -> Unit = remember { { latestRight?.invoke() } }
        SideEffect {
            if (glass.title != title) glass.title = title
            if (glass.showBar != show) glass.showBar = show
            val wantContent = if (content != null) stableContent else null
            if (glass.content !== wantContent) glass.content = wantContent
            val wantLeft = if (left != null) stableLeft else null
            if (glass.left !== wantLeft) glass.left = wantLeft
            val wantRight = if (right != null) stableRight else null
            if (glass.right !== wantRight) glass.right = wantRight
            glass.onTop = { latestOnTop() }
        }
        DisposableEffect(glass) { onDispose { glass.title = null; glass.showBar = false; glass.content = null; glass.left = null; glass.right = null } }
        return
    }
    val c = P.colors
    AnimatedVisibility(
        show,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140)),
    ) {
        Column(Modifier.fillMaxWidth().background(c.panel).clickable(onClickLabel = "Scroll to top", role = Role.Button, onClick = onTop).statusBarsPadding()) {
            if (content != null) content() else CompactTitleRow(title, left, right)
        }
    }
}

/** The small bar's row: the page name centred, and the page's buttons (if any) at the two ends. */
@Composable
private fun CompactTitleRow(title: String, left: (@Composable () -> Unit)?, right: (@Composable () -> Unit)?) {
    val c = P.colors
    val buttons = left != null || right != null
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (buttons) 2.dp else 12.dp), contentAlignment = Alignment.Center) {
        if (left != null) Box(Modifier.align(Alignment.CenterStart)) { left() }
        Text(title, Modifier.padding(horizontal = if (buttons) 96.dp else 10.dp), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (right != null) Box(Modifier.align(Alignment.CenterEnd)) { right() }
    }
}

/** A button for the small title bar: a bare icon, like the page's top. */
@Composable
fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = P.colors
    CircleButton(icon, label, onClick, size = 48.dp, container = Color.Transparent, content = c.text, iconSize = 20.dp)
}

/** Scrolled this far, a page's big title is reaching the status bar: the small title bar takes over. */
private val TITLE_GONE = 100.dp


/**
 * Straight to the top, no travelling: animating through a long list composed hundreds of rows
 * under the frosted bar and froze/jumped.
 */
suspend fun LazyListState.scrollToTopFast() { scrollToItem(0) }

suspend fun LazyGridState.scrollToTopFast() { scrollToItem(0) }

suspend fun ScrollState.scrollToTopFast() { scrollTo(0) }

/** [CompactTitleBar] for a page that scrolls in [scroll]: it comes and goes by itself, and a tap goes to the top. */
@Composable
fun BoxScope.CompactTitleBar(title: String, scroll: ScrollState) =
    ScrolledTitleBar(title, { scroll.value }) { scroll.scrollToTopFast() }

@Composable
fun BoxScope.CompactTitleBar(title: String, list: LazyListState) =
    ScrolledTitleBar(title, { if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset }) { list.scrollToTopFast() }

@Composable
fun BoxScope.CompactTitleBar(title: String, grid: LazyGridState) =
    ScrolledTitleBar(title, { if (grid.firstVisibleItemIndex > 0) Int.MAX_VALUE else grid.firstVisibleItemScrollOffset }) { grid.scrollToTopFast() }

@Composable
private fun BoxScope.ScrolledTitleBar(title: String, scrolled: () -> Int, toTop: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    val gone = with(LocalDensity.current) { TITLE_GONE.roundToPx() }
    val visible by remember(gone) { derivedStateOf { scrolled() > gone } }
    CompactTitleBar(title, { visible }) { scope.launch { toTop() } }
}

/** The glass of the bars pages pass under: the small title bar, and Kairos' bottom panel. Without a real [blur] it needs to stay readable. */
@Composable
internal fun barTint(blur: Boolean): Color {
    // Kairos in the dark: the big header's own glass, a little deeper and fuller since the page passes under it.
    return if (blur && deepBars()) barGlass(pageHue()) else frostTint(P.colors.panel, blur, lift = -0.10f)
}

/** Whether the bars are the song's deep glass: Kairos' own look in the dark, over any background but a plain one. What passes under them is calmed, see [CALM]. */
@Composable
internal fun deepBars(): Boolean {
    val back = LocalBackdrop.current
    return P.colors.dark && P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS && back.enabled && back.mode != com.skarif.kairos.data.BackgroundMode.SOLID
}

/** Whether the bars and the header have a bright edge: Kairos' clear glass, dark or light. */
@Composable
private fun clearBars(): Boolean = deepBars() || !P.colors.dark && P.nightPage

/** [DrawScope.barEdge] as a modifier. */
@Composable
private fun edgedBar(shape: Shape, top: Boolean = false): Modifier { val dark = P.colors.dark; return Modifier.drawBehind { barEdge(shape, dark, top) } }

private val HangingShape get() = RoundedCornerShape(topStart = Radius.item, topEnd = Radius.item)

/** Kairos' bottom panel: the header's glass and corners, hanging from the bottom edge. [height] is read while measuring. */
@Composable
fun BottomPanel(height: androidx.compose.ui.unit.Density.() -> Float, active: () -> Boolean) {
    if (onNightPage()) { OnTop { BottomPanel(height, active) }; return }
    val blur = LocalAppLayer.current != null && Build.VERSION.SDK_INT >= 31
    Box(
        Modifier.fillMaxWidth()
            .layout { m, limits ->
                val pane = m.measure(androidx.compose.ui.unit.Constraints.fixed(limits.maxWidth, height().roundToInt().coerceAtLeast(0)))
                layout(pane.width, pane.height) { pane.place(0, 0) }
            }
            .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)
            .frosted(RoundedCornerShape(34.dp), P.colors.panel, edge = true, active = active, glass = barTint(blur), calm = deepBars(), white = PANEL_WHITE, share = PANEL_HUE)
            .pointerInput(Unit) {}, // what scrolls under it is not tapped through it
    )
}

/** The frosted small title bar, drawn by [ScreenBackground] above the recorded page. */
@Composable
internal fun BoxScope.GlassTitleBar(glass: GlassState) {
    if (onNightPage()) {
        // White under the phone's clock and icons, so they turn dark with it.
        if (glass.showBar) DisposableEffect(Unit) { LightTop.count++; onDispose { LightTop.count-- } }
        OnTop { GlassTitleBar(glass) }
        return
    }
    val blur = Build.VERSION.SDK_INT >= 31 && !rememberBatterySaver()
    val tint = barTint(blur)
    val calm = deepBars()
    val clear = clearBars()
    val dark = P.colors.dark
    val shared = LocalSharedBlur.current.takeIf { !P.colors.dark }
    val light = com.skarif.kairos.ui.theme.LocalTopLayer.current?.glow
    // Built once the page has settled, and then only shown and hidden: building it in the middle of a scroll was a hitch.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(700); ready = true }
    if (!ready && !glass.showBar) return
    val shown = animateFloatAsState(if (glass.showBar) 1f else 0f, Motion.spatial(), label = "bar")
    val gone by remember { derivedStateOf { shown.value <= 0f } }
    Column(
        Modifier.align(Alignment.TopCenter)
            // Not placed while hidden: nothing to draw, to tap or to read out.
            .layout { m, limits -> m.measure(limits).let { layout(it.width, it.height) { if (!gone) it.place(0, 0) } } }
            .graphicsLayer { alpha = shown.value; translationY = -size.height * (1f - shown.value) * 0.6f }
            .fillMaxWidth()
            .clip(HeaderShape)
            .drawBehind {
                if (shared != null) { frostBar(shared, light?.value ?: Color.White); if (clear) barEdge(HeaderShape, dark); return@drawBehind }
                if (blur) drawFrost(glass.source, glass.frost, 0f, 0f, 0f, 0f, size.width, size.height, 22.dp.toPx(), calm)
                if (calm) drawRect(shine(tint, bar = true)) else drawRect(tint)
                if (clear) barEdge(HeaderShape, dark)
            }
            .clickable(onClickLabel = "Scroll to top", role = Role.Button) { glass.onTop() }
            .statusBarsPadding(),
    ) {
        val content = glass.content
        if (content != null) content() else CompactTitleRow(glass.title.orEmpty(), glass.left, glass.right)
    }
}

/** Grows a large title a little while the page is pulled down past the top (iOS). Draw phase only. */
/**
 * A tab's header panel background that stretches up with the iOS pull: pulled down at the top,
 * the panel grows to fill the gap above it instead of the list sliding away from the top edge.
 * One shape drawn per frame, read in the draw phase only (no recomposition). Put it before any clip.
 */
/** The tab header panel's shape: square top under the status bar, its bottom as round as the cards. */
val HeaderShape get() = RoundedCornerShape(bottomStart = Radius.item, bottomEnd = Radius.item)

/**
 * Everything a tab header panel needs, in one place: full width, the stretching background,
 * the clip, the status bar and the padding. Used by [TabHeader] and the Home and Library headers.
 */
@Composable
fun Modifier.headerPanel(pull: () -> Float = { 0f }, top: Dp = 14.dp, bottom: Dp = 18.dp): Modifier = this
    .fillMaxWidth()
    // The cards' own clear glass. Nothing scrolls under this panel, only the page's background, so it shows that one's blur, as they do.
    .stretchPanel(if (clearBars() && P.colors.dark) headerFill().overSoft() else headerFill(), pull = pull, clear = if (clearBars()) P.colors.dark else null, soft = LocalSoftPage.current.takeIf { clearBars() }, edge = if (P.colors.fixed.pure && !clearBars()) P.colors.line else null)
    .clip(HeaderShape)
    .statusBarsPadding()
    .padding(start = 18.dp, end = 18.dp, top = top, bottom = bottom)

/** Frosted white; in the dark theme the header's glass, a deep tone of the song's colour with less of it than a card: it lifts a dark page and calms a bright cover, so white words read on both. */
@Composable
private fun headerFill(): Color {
    val back = LocalBackdrop.current
    val clear = back.enabled && back.mode != com.skarif.kairos.data.BackgroundMode.SOLID
    return when {
        !P.nightPage && frostFill() != null -> Color.White.copy(alpha = 0.14f)
        !P.colors.dark -> topWhite()
        clear -> headerGlass(pageHue())
        // Pure black: the header all but melts into the page, and the cards stand out from it.
        P.colors.fixed.pure -> Color(0xFF060607)
        else -> P.colors.cardSoft
    }
}

@Composable
fun Modifier.stretchPanel(
    color: Color,
    shape: Shape = HeaderShape,
    pull: () -> Float,
    /** Kairos' clear glass, dark (true) or light: light falls on it and its lower edge is bright. */
    clear: Boolean? = null,
    /** The page's blurred background, to lie on. */
    soft: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    /** A plain thin edge, where there is no glass. */
    edge: Color? = null,
): Modifier {
    val at = remember { mutableStateOf(Offset.Zero) }
    return (if (soft != null) whereItIs(at) else this).drawBehind {
    val p = pull().coerceAtLeast(0f)
    val outline = shape.createOutline(Size(size.width, size.height + p), layoutDirection, this)
    translate(top = -p) {
        if (soft != null) clipPath(Path().apply { addOutline(outline) }) { drawSoftPage(soft, at.value - Offset(0f, p)) }
        when (clear) {
            true -> drawOutline(outline, shine(color))
            false -> drawOutline(outline, paneBrush(Size(size.width, size.height + p), color))
            null -> drawOutline(outline, color)
        }
        if (edge != null) drawOutline(outline, edge, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }
    if (clear != null) barEdge(shape, clear, height = size.height + p)
    }
}

/**
 * Every dialog in the app. Same slots as Material's AlertDialog, but it pops in like an iOS
 * alert: from slightly larger and transparent to its size, on a spring with a touch of life,
 * over a dim that fades with it (not the window's, which pops). Tapping outside or Back plays
 * it out (a quick shrink and fade) before [onDismissRequest] runs. Buttons wrap onto a second
 * line when they don't fit side by side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KairosDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color = P.colors.sheet,
) {
    if (onNightPage()) { val white = containerColor.onTop(); OnTop { KairosDialog(onDismissRequest, confirmButton, modifier, dismissButton, title, text, white) }; return }
    val look = P.style.surfaces
    val st = P.style
    // A template's own pop-up surface replaces the plain sheet colour (callers pass that by default).
    val surface = if (look != null && containerColor == P.colors.sheet) look.sheet else glassSheet(containerColor)
    val glass = look == null && glassWindow()
    val appear = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    val dismiss by rememberUpdatedState(onDismissRequest)
    fun leave() {
        if (leaving) return
        leaving = true
        scope.launch {
            appear.animateTo(0f, tween(150, easing = FastOutLinearInEasing))
            dismiss()
            // Still here: the caller refused to close (an update installing). Come back.
            withFrameNanos { }
            leaving = false
            appear.animateTo(1f, Motion.ios(0.38f, 0.78f))
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { leave() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        SideEffect { (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, Motion.ios(0.38f, 0.78f)) }
        if (glass) BlurBehind { appear.value }
        // Midnight's pop-ups rise from the bottom like its menus; the others appear in the middle.
        val fromBottom = st.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT
        Box(Modifier.fillMaxSize(), contentAlignment = if (fromBottom) Alignment.BottomCenter else Alignment.Center) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f) }
                    .background(look?.scrim ?: Color.Black.copy(alpha = if (glass) 0.28f else 0.5f))
                    .clickable(interactionSource = null, indication = null, onClickLabel = "Close") { leave() },
            )
            Column(
                modifier
                    .then(if (fromBottom) Modifier.navigationBarsPadding().padding(horizontal = 10.dp, vertical = 10.dp) else Modifier.padding(horizontal = 28.dp))
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val v = appear.value
                        if (fromBottom) {
                            translationY = (1f - v) * 120.dp.toPx()
                        } else {
                            val s = 1.1f - 0.1f * v
                            scaleX = s; scaleY = s
                        }
                        alpha = v.coerceIn(0f, 1f)
                        if (!glass) shadowElevation = 24.dp.toPx() * v.coerceIn(0f, 1f)
                        shape = Shapes.card
                    }
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp - 72).coerceIn(260, 620).dp)
                    .then(if (look?.softShadow == true) Modifier.shadow(24.dp, Shapes.card, ambientColor = st.shadow.copy(alpha = 0.25f), spotColor = st.shadow.copy(alpha = 0.3f)) else Modifier)
                    .clip(Shapes.card).background(surface)
                    // The same hairline the cards and buttons have, so a popup reads as part of the app (more so in dark mode).
                    // Glass templates: a bright rim instead.
                    .border(if (look != null && look.rim.alpha > 0f) 1.dp else P.colors.hairlineWidth, if (look != null && look.rim.alpha > 0f) look.rim else P.colors.hairlineSoft, Shapes.card)
                    // Swallow taps on the card so they don't reach the dim behind it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CompositionLocalProvider(LocalOnGlass provides glass) {
                title?.invoke()
                // Long text scrolls inside the dialog; the buttons stay in view.
                if (text != null) Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { text() }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
                }
            }
        }
    }
}

/**
 * A smooth progress bar: the fill glides to each new value instead of stepping, with a soft
 * gradient along it. [progress] null = unknown length: a short bar sweeps across.
 */
@Composable
fun SmoothProgressBar(progress: Float?, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val c = P.colors
    val shown by animateFloatAsState(
        progress?.coerceIn(0f, 1f) ?: 0f,
        tween(280, easing = LinearEasing),
        label = "progressFill",
    )
    val sweep = if (progress == null) {
        rememberInfiniteTransition(label = "progressSweep").animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(1200, easing = LinearEasing)),
            label = "progressSweepX",
        )
    } else null
    Box(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(c.line)
            .semantics { if (progress != null) contentDescription = "${(progress * 100).toInt()} percent" },
    ) {
        Box(
            Modifier.matchParentSize().drawBehind {
                val r = CornerRadius(size.height / 2f)
                val head = lerp(c.fixed.accent, Color.White, if (c.fixed.dark) 0.22f else 0.12f)
                if (sweep == null) {
                    val w = (size.width * shown).coerceAtLeast(if (shown > 0f) size.height else 0f)
                    if (w > 0f) drawRoundRect(Brush.horizontalGradient(listOf(c.fixed.accent, head), endX = w), size = Size(w, size.height), cornerRadius = r)
                } else {
                    val seg = size.width * 0.34f
                    val x = -seg + (size.width + seg) * sweep.value
                    drawRoundRect(Brush.horizontalGradient(listOf(c.fixed.accent, head), startX = x, endX = x + seg), Offset(x, 0f), Size(seg, size.height), r)
                }
            },
        )
    }
}

/** For call sites inside `.then(...)`: the same press as [pressScale]. */
object PressScaleHolder {
    @Composable
    fun modifier(interaction: MutableInteractionSource, pressed: Float = 0.93f): Modifier = Modifier.pressScale(interaction, pressed)
}

/**
 * The header every main tab uses (Home, Library, Search, Statistics): a frosted panel under the
 * status bar with round buttons left and right, the page name in the middle, and the page's big
 * title and controls below. One component, so the tabs look like one app.
 */
@Composable
fun TabHeader(
    title: String,
    left: @Composable (chip: Color) -> Unit,
    right: @Composable (chip: Color) -> Unit,
    modifier: Modifier = Modifier,
    /** How far the page is pulled past its top, so the panel can stretch with it (0 now: lists use Android's own edge effect). */
    pull: () -> Float = { 0f },
    /** Replaces the centred page name (the Offline / Online switch, like the player's Audio / Video). */
    center: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.(chip: Color) -> Unit = {},
) {
    if (onNightPage()) {
        // Frosted white up to the top edge: while it is there the phone's clock and icons are dark.
        var there by remember { mutableStateOf(true) }
        if (there) DisposableEffect(Unit) { LightTop.count++; onDispose { LightTop.count-- } }
        val edge = with(LocalDensity.current) { 40.dp.toPx() }
        OnTop { TabHeader(title, left, right, modifier.onGloballyPositioned { there = it.positionInRoot().y + it.size.height > edge }, pull, center, content) }
        return
    }
    val c = P.colors
    val template = P.style.template
    // Midnight's top bars are plain icons on black; the others keep their (glass or tile) buttons.
    val chip = if (template == com.skarif.kairos.data.AppTemplate.MIDNIGHT || template == com.skarif.kairos.data.AppTemplate.MONO) Color.Transparent else c.chip
    // Stage: the page name huge on the left, every button together on the right, like its reference.
    if (template == com.skarif.kairos.data.AppTemplate.STAGE && center == null) {
        Column(
            modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Buttons at the top of the row, so they sit where every other Stage page has them.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = T.big, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // The page's own buttons first, then the menu (the left slot) always at the far right, as on Home.
                right(chip)
                left(chip)
            }
            CompositionLocalProvider(LocalPillContainer provides chip) { content(chip) }
        }
        return
    }
    Column(
        // Kairos: the frosted header slab. Templates: no slab, the page runs to the top like their references.
        if (template == com.skarif.kairos.data.AppTemplate.KAIROS) modifier.headerPanel(pull)
        else modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (template == com.skarif.kairos.data.AppTemplate.KAIROS) 14.dp else 18.dp),
    ) {
        // The name sits in the middle of the screen, not of the space the buttons leave (one left and two right pushed it aside).
        Layout(
            content = {
                Box { left(chip) }
                Box {
                    if (center != null) center()
                    else Text(title, Modifier.semantics { heading() }, color = c.text, style = if (template == com.skarif.kairos.data.AppTemplate.STAGE) T.kicker.copy(fontSize = 19.sp) else T.title, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box { right(chip) }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { (l, m, r), constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val gap = 4.dp.roundToPx()
            val lp = l.measure(loose)
            val rp = r.measure(loose)
            val mp = m.measure(loose.copy(maxWidth = (constraints.maxWidth - lp.width - rp.width - 2 * gap).coerceAtLeast(0)))
            val h = maxOf(lp.height, mp.height, rp.height)
            layout(constraints.maxWidth, h) {
                val from = lp.width + gap
                val to = (constraints.maxWidth - rp.width - gap - mp.width).coerceAtLeast(from)
                lp.placeRelative(0, (h - lp.height) / 2)
                mp.placeRelative(((constraints.maxWidth - mp.width) / 2).coerceIn(from, to), (h - mp.height) / 2)
                rp.placeRelative(constraints.maxWidth - rp.width, (h - rp.height) / 2)
            }
        }
        CompositionLocalProvider(LocalPillContainer provides chip) { content(chip) }
    }
}

/** The pull of the page a header sits on (its rubber band), for pages that scroll in [com.skarif.kairos.ui.screens.PageColumn]. */
val LocalHeaderPull = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * [TabHeader] for a page reached with Back: the same panel, Back on the left, the page name in the
 * middle (or [center]), [right] or an empty slot of the same size so the name stays centred.
 */
@Composable
fun BackTabHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    pull: () -> Float = LocalHeaderPull.current,
    center: (@Composable () -> Unit)? = null,
    right: (@Composable (chip: Color) -> Unit)? = null,
    content: @Composable ColumnScope.(chip: Color) -> Unit = {},
) {
    TabHeader(
        title,
        left = { chip -> CircleButton(Ic.Back, "Back", onBack, container = chip, content = P.colors.text) },
        right = { chip -> if (right != null) right(chip) else Box(Modifier.size(52.dp)) },
        modifier = modifier, pull = pull, center = center, content = content,
    )
}

/**
 * Lets a full-width piece (a header panel) reach past its parent's side padding of [inset], so a
 * header can sit at the top of a padded column or grid and still span the screen.
 */
fun Modifier.bleed(inset: Dp): Modifier = layout { measurable, constraints ->
    val px = inset.roundToPx()
    val wide = if (constraints.hasBoundedWidth) constraints.copy(minWidth = constraints.maxWidth + 2 * px, maxWidth = constraints.maxWidth + 2 * px) else constraints
    val p = measurable.measure(wide)
    layout(p.width - 2 * px, p.height) { p.place(-px, 0) }
}

/** Takes [by] off the gap a list leaves under this item: a page's tabs belong to what is under them. */
fun Modifier.tuck(by: Dp): Modifier = layout { m, constraints ->
    val p = m.measure(constraints)
    layout(p.width, (p.height - by.roundToPx()).coerceAtLeast(0)) { p.place(0, 0) }
}

/** Unselected pills inside a header panel use the panel's chip colour, so they don't vanish into it. */
/** What a control lies on straight on the night page of the light theme (on a white card it is let into the card, see [wellFill]). */
@Composable
internal fun onPageFill() = topWhite(alpha = 0.60f)

/** [OnTop] for a control that lies on the page itself: white, not a shade of the card it isn't on. */
@Composable
internal fun OnPage(content: @Composable () -> Unit) = OnTop { CompositionLocalProvider(LocalPillContainer provides onPageFill(), content = content) }

val LocalPillContainer = staticCompositionLocalOf<Color?> { null }
