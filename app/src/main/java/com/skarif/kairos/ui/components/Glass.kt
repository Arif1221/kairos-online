package com.skarif.kairos.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import kotlin.math.ceil
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.scale
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import java.util.WeakHashMap

/*
 * Frosted glass for surfaces that float over the app: the dock, the mini player, the small title bar.
 *
 * MainActivity records the whole NavHost once into a graphics layer and provides it here. A frosted
 * surface draws a blurred copy of the part of that layer under itself, then a tint on top. The blur
 * only ever covers the surface's own rectangle, so the cost is the size of the bar, not the screen.
 *
 * Real blur needs Android 12 (API 31). Below that, or when no layer is provided, the tint is made
 * nearly opaque so text stays readable.
 */

/** The app behind the floating bars, or null when there is nothing to blur (Android 9-11, no tabs). */
val LocalAppLayer = staticCompositionLocalOf<GraphicsLayer?> { null }

/** Last effect settings per layer (a RenderEffect's settings are private, so they can't be read back). */
internal val lastEffect = WeakHashMap<GraphicsLayer, Any>()

/** Blurring mixes colours towards grey, which made the glass look dusty: this gives them back, as real frosted glass keeps them. */
private val VIVID = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(1.45f) })

/** How much of its colour and of its light the page keeps under Kairos' dark bars (see [CALM]). */
internal const val CALM_COLOUR = 1.1f
internal const val CALM_LIGHT = 0.6f

/** For the dark bars in the song's own colour: covers pass under them as soft shapes, with less light, or a white one made the words hard to read. */
private val CALM = android.graphics.ColorMatrixColorFilter(
    android.graphics.ColorMatrix().apply { setSaturation(CALM_COLOUR); postConcat(android.graphics.ColorMatrix().apply { setScale(CALM_LIGHT, CALM_LIGHT, CALM_LIGHT, 1f) }) },
)

/** Sets a Clamp blur of [px] on this layer, skipping the write when it is unchanged (a new effect makes the layer re-validate). [calm]: with [CALM] in place of [VIVID]. */
internal fun GraphicsLayer.setBlur(px: Float, calm: Boolean = false) {
    val key: Any = if (calm) -px else px
    if (lastEffect[this] == key && renderEffect != null) return
    renderEffect = if (Build.VERSION.SDK_INT >= 31 && px > 0f) android.graphics.RenderEffect.createColorFilterEffect(
        if (calm) CALM else VIVID, android.graphics.RenderEffect.createBlurEffect(px, px, android.graphics.Shader.TileMode.CLAMP),
    ).asComposeRenderEffect() else BlurEffect(px, px, TileMode.Clamp)
    lastEffect[this] = key
}

/**
 * Draws a blurred copy of [app] into the rectangle ([w] x [h]) at ([dstLeft], [dstTop]) of this
 * scope. ([srcLeft], [srcTop]) is where that rectangle sits in the app layer's own coordinates.
 */
internal fun DrawScope.drawFrost(
    app: GraphicsLayer, frost: GraphicsLayer,
    srcLeft: Float, srcTop: Float, dstLeft: Float, dstTop: Float,
    w: Float, h: Float, blurPx: Float, calm: Boolean = false,
) {
    if (w < 1f || h < 1f) return
    // Blur a copy at 1/FROST_SCALE size and stretch it back. The blur hides the lower
    // resolution, and the GPU fills 1/16 of the pixels. This runs on every frame that anything under
    // the glass moves (scrolling, a page sliding in, the sidebar), and at full size it overran 120 Hz frames.
    val k = FROST_SCALE
    frost.setBlur(blurPx / k, calm)
    frost.record(IntSize(ceil(w / k).toInt(), ceil(h / k).toInt())) {
        scale(1f / k, 1f / k, pivot = Offset.Zero) { translate(-srcLeft, -srcTop) { drawLayer(app) } }
    }
    translate(dstLeft, dstTop) { scale(k, k, pivot = Offset.Zero) { drawLayer(frost) } }
}

/** How much smaller the plain frost is blurred than it is shown (see [drawFrost]). */
private const val FROST_SCALE = 4f

/**
 * The tint laid over (or, with no blur, instead of) the glass. It follows the cover:
 *  - a hint of the cover's main colour, so glass over a purple cover is lavender, not grey;
 *  - more opaque over a dark cover in the light theme (dark text needs a light surface), and over a
 *    bright cover in the dark theme (light text needs a dark one).
 * [real] false = no blur available, so it stays nearly opaque. [lift] shifts the alpha (negative =
 * more see-through; the header panel has no content under it, only the soft backdrop).
 */
@Composable
fun frostTint(base: Color, real: Boolean, lift: Float = 0f): Color {
    val c = P.colors
    if (!c.dark && P.nightPage) return topWhite(alpha = if (real) 0.62f else 0.84f)
    if (!real) return base.copy(alpha = maxOf(base.alpha, 0.94f))
    val b = LocalBackdrop.current
    // How bright the page really looks behind the bar: the light theme lays a pale veil over the cover.
    val eff = if (c.dark) b.luma * 0.7f else 0.4f + 0.6f * b.luma
    val a = if (c.dark) 0.52f + 0.24f * eff else 0.76f - 0.20f * eff
    // Over a picture of a day the glass is clearer: with much white in it the whole page looked bleached.
    val clear = if (!c.dark && b.enabled && b.mode == com.skarif.kairos.data.BackgroundMode.SCENE) 0.18f else 0f
    val hue = b.tints?.a
    val solid = base.copy(alpha = 1f)
    // Pure black is the theme with no coloured light at all: leave it black.
    val mixed = if (hue != null && b.enabled && c.bg != Color.Black) lerp(solid, hue, if (c.dark) 0.10f else 0.14f) else solid
    return mixed.copy(alpha = (a + lift - clear).coerceIn(0.3f, 0.96f))
}

/**
 * The page's own blurred background, recorded once for every white bar of the light theme (null in any other). They all lie on
 * this one picture, as the cards do, so they have the cards' shade whatever passes under them, and nothing is blurred again.
 */
val LocalSharedBlur = staticCompositionLocalOf<GraphicsLayer?> { null }

/** Records [LocalSharedBlur]; shows nothing itself. */
@Composable
fun SharedBlur(layer: GraphicsLayer) {
    // One picture for all of the bars; without this each of them paints the whole background again.
    androidx.compose.runtime.SideEffect { layer.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen }
    // In a layer of its own: straight on the app's root it was painted again, blends and all, on every frame that anything there
    // moved (the dim behind the menu, the fade under the player), and the light theme lagged where the dark one didn't.
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().graphicsLayer().drawWithContent { layer.record { this@drawWithContent.drawContent() } }.backdrop())
}

/**
 * A frosted surface: clipped to [shape], the app under it blurred, [base] tinted over it (see
 * [frostTint]) and a hairline on the edge. Use for bars that float over scrolling content.
 */
@Composable
fun Modifier.frosted(
    shape: Shape, base: Color, blur: Dp = 22.dp, lift: Float = 0f, edge: Boolean = true,
    /** Read while drawing; false skips the blur (the bar is moving or fading away) and draws a firmer tint. */
    active: () -> Boolean = { true },
    /** Instead of the tint worked out from [base]. */
    glass: Color? = null,
    /** What passes under it keeps less of its colour and light, see [CALM]. */
    calm: Boolean = false,
    /** Light theme only: how much white, and how much of the song's colour, the frosted white takes. */
    white: Float = TOP_WHITE, share: Float = TOP_HUE,
): Modifier {
    val shared = LocalSharedBlur.current
    if (shared != null && !P.colors.dark) {
        var at by remember { mutableStateOf(Offset.Zero) }
        val hue = P.colors.accent
        return this.onGloballyPositioned { if (active()) at = it.positionInRoot() }.depth(shape).clip(shape) // moving away it keeps its picture
            .drawBehind { frostBar(shared, hue, at, white, share) }.then(if (edge) Modifier.border(0.75.dp, Color.White.copy(alpha = 0.55f), shape) else Modifier)
    }
    val app = LocalAppLayer.current
    val real = app != null && Build.VERSION.SDK_INT >= 31
    val tint = glass ?: frostTint(base, real, lift)
    val frost = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (!real) return this.clip(shape).background(tint)
    val dark = P.colors.dark
    val edgeColor = if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            if (active()) {
                drawFrost(app, frost, origin.x, origin.y, 0f, 0f, size.width, size.height, blur.toPx(), calm)
                if (calm) drawRect(shine(tint, bar = true)) else drawRect(tint)
            } else drawRect(tint.copy(alpha = 0.95f))
        }
        .then(if (edge) Modifier.border(if (dark) 0.5.dp else 0.75.dp, edgeColor, shape) else Modifier)
}

/** True inside a sheet, menu or dialog that is frosted glass (see [glassWindow]). */
val LocalOnGlass = staticCompositionLocalOf { false }

/** Whether sheets, menus and dialogs are frosted glass: Kairos' own look, where the phone can blur what is behind a window (it stops in battery saver). */
@Composable
internal fun glassWindow(): Boolean {
    if (Build.VERSION.SDK_INT < 31 || P.style.template != com.skarif.kairos.data.AppTemplate.KAIROS) return false
    val wm = LocalContext.current.getSystemService(android.view.WindowManager::class.java)
    val on by produceState(wm.isCrossWindowBlurEnabled, wm) {
        val listen = java.util.function.Consumer<Boolean> { value = it }
        wm.addCrossWindowBlurEnabledListener(listen)
        awaitDispose { wm.removeCrossWindowBlurEnabledListener(listen) }
    }
    return on
}

/** The colour of that glass: enough of a tint to read on, thin enough to see the page's colours through. */
@Composable
internal fun glassSheet(solid: Color): Color =
    if (!glassWindow()) solid else if (P.colors.dark) Color(0xFF1B1B21).copy(alpha = 0.66f) else if (P.nightPage) topWhite(alpha = 0.60f) else Color.White.copy(alpha = 0.6f)

/** Blurs the app behind this window, [amount] 0..1, in a few steps: each is a call to the system, so not one a frame. */
@Composable
internal fun BlurBehind(amount: () -> Float) {
    if (!glassWindow() || Build.VERSION.SDK_INT < 31) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val most = with(LocalDensity.current) { 26.dp.toPx() }
    val now by rememberUpdatedState(amount)
    LaunchedEffect(window) {
        snapshotFlow { (now().coerceIn(0f, 1f) * 6).toInt() }.collect { step ->
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = (most * step / 6).toInt() }
        }
    }
}

/**
 * Glass for bars inside the player, where the page behind is already the cover blurred into soft
 * colour (so blurring it again would show nothing). It is a thin, even wash of white that lets the
 * cover's colour through, with a fine edge that catches the light. The base is deliberately not grey: a grey wash over a coloured
 * cover looks dirty. No blur, so it costs nothing and looks the same on every Android version.
 */
@Composable
fun Modifier.glassBar(shape: Shape): Modifier {
    val dark = P.colors.dark
    // One thin, even wash, so the page's own colour comes through. A strong white one looked milky.
    val fill = frostFill() ?: Color.White.copy(alpha = if (dark) 0.12f else 0.36f)
    val edge = Color.White.copy(alpha = if (dark) 0.16f else 0.45f)
    return this.depth(shape).clip(shape).pane(fill).border(0.5.dp, edge, shape)
}

/** Corner radius of [shape] at this size, in px (0 for shapes that aren't a rounded rectangle). */
internal fun DrawScope.cornerPx(shape: Shape): Float = when (val o = shape.createOutline(size, layoutDirection, this)) {
    is Outline.Rounded -> o.roundRect.topLeftCornerRadius.x
    else -> 0f
}

/**
 * A clear, thick pane of glass over the Photo player's cover: a light tint and highlights. On
 * Android 13+ the highlight follows the shape; older versions get a painted sheen.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = Color.White.copy(alpha = 0.14f),
): Modifier {
    val dark = P.colors.dark
    val shader = Build.VERSION.SDK_INT >= 33
    val spec = remember { if (shader) specularShader() else null }
    return this
        .clip(shape)
        .drawBehind {
            drawRect(tint.copy(alpha = (tint.alpha + 0.3f).coerceAtMost(0.9f)))
            if (spec != null && Build.VERSION.SDK_INT >= 33) {
                spec.setSpecularPane(size.width, size.height, cornerPx(shape), density, dark)
                drawRect(ShaderBrush(spec))
            }
            // Light on the glass: the shader already lights the rim on 13+; older versions get a painted sheen from the top left.
            if (!shader) drawRect(Brush.linearGradient(
                0f to Color.White.copy(alpha = if (dark) 0.14f else 0.30f), 0.42f to Color.Transparent,
                start = Offset(0f, 0f), end = Offset(size.width * 0.7f, size.height),
            ))
            drawRect(Brush.verticalGradient(0.65f to Color.Transparent, 1f to Color.White.copy(alpha = if (dark) 0.06f else 0.16f)))
        }
        .glassLight(shape, dark)
}


/** The light on a pane of liquid glass: a rim bright where light hits, dim on the far side, and the glass's thickness. */
fun Modifier.glassLight(shape: Shape, dark: Boolean): Modifier = this
    .drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        // The rim: brightest where the light hits (top left), dim on the far side, a second catch at the bottom right.
        drawOutline(
            outline,
            Brush.linearGradient(
                0f to Color.White.copy(alpha = if (dark) 0.55f else 0.95f),
                0.45f to Color.White.copy(alpha = if (dark) 0.08f else 0.25f),
                1f to Color.White.copy(alpha = if (dark) 0.30f else 0.70f),
                start = Offset(0f, 0f), end = Offset(size.width, size.height),
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()),
        )
        // A soft inner edge, the thickness of the glass.
        drawOutline(outline, Color.White.copy(alpha = if (dark) 0.05f else 0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(6.dp.toPx()))
    }
