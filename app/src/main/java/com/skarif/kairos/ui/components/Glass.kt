package com.skarif.kairos.ui.components

import kotlin.math.ceil
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.scale
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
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

/** Sets a Clamp blur of [px] on this layer, skipping the write when it is unchanged (a new effect makes the layer re-validate). */
internal fun GraphicsLayer.setBlur(px: Float) {
    if (lastEffect[this] == px && renderEffect != null) return
    renderEffect = BlurEffect(px, px, TileMode.Clamp)
    lastEffect[this] = px
}

/**
 * Draws a blurred copy of [app] into the rectangle ([w] x [h]) at ([dstLeft], [dstTop]) of this
 * scope. ([srcLeft], [srcTop]) is where that rectangle sits in the app layer's own coordinates.
 */
internal fun DrawScope.drawFrost(
    app: GraphicsLayer, frost: GraphicsLayer,
    srcLeft: Float, srcTop: Float, dstLeft: Float, dstTop: Float,
    w: Float, h: Float, blurPx: Float,
    /**
     * Above 1: Meadow's liquid glass. Android 13+ bends the content near the pane's edges with a real
     * lens shader ([setLiquidLens], shaped by [radius]); Android 12 magnifies it evenly instead.
     */
    lens: Float = 1f,
    /** Corner radius of the pane in px, for the lens shader. */
    radius: Float = 0f,
) {
    if (w < 1f || h < 1f) return
    val shaderLens = lens > 1f && Build.VERSION.SDK_INT >= 33
    if (lens == 1f) {
        // Plain frost: blur a copy at 1/FROST_SCALE size and stretch it back. The blur hides the lower
        // resolution, and the GPU fills 1/16 of the pixels. This runs on every frame that anything under
        // the glass moves (scrolling, a page sliding in, the sidebar), and at full size it overran 120 Hz frames.
        val k = FROST_SCALE
        frost.setBlur(blurPx / k)
        frost.record(IntSize(ceil(w / k).toInt(), ceil(h / k).toInt())) {
            scale(1f / k, 1f / k, pivot = Offset.Zero) { translate(-srcLeft, -srcTop) { drawLayer(app) } }
        }
        translate(dstLeft, dstTop) { scale(k, k, pivot = Offset.Zero) { drawLayer(frost) } }
        return
    }
    // Same settings as last frame: keep the effect (setting a new one makes the layer re-validate).
    if (shaderLens) frost.setLiquidLens(blurPx, w.toInt().toFloat(), h.toInt().toFloat(), radius, density, (lens - 1f) * 3f)
    else frost.setBlur(blurPx)
    frost.record(IntSize(w.toInt(), h.toInt())) {
        if (shaderLens) translate(-srcLeft, -srcTop) { drawLayer(app) }
        else scale(lens, lens, pivot = Offset(w / 2f, h / 2f)) { translate(-srcLeft, -srcTop) { drawLayer(app) } }
    }
    translate(dstLeft, dstTop) { drawLayer(frost) }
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
    if (!real) return base.copy(alpha = maxOf(base.alpha, 0.94f))
    val c = P.colors
    val b = LocalBackdrop.current
    // How bright the page really looks behind the bar: the light theme lays a pale veil over the cover.
    val eff = if (c.dark) b.luma * 0.7f else 0.4f + 0.6f * b.luma
    val a = if (c.dark) 0.58f + 0.22f * eff else 0.80f - 0.20f * eff
    val hue = b.tints?.a
    val solid = base.copy(alpha = 1f)
    // Pure black is the theme with no coloured light at all: leave it black.
    val mixed = if (hue != null && b.enabled && c.bg != Color.Black) lerp(solid, hue, if (c.dark) 0.10f else 0.14f) else solid
    return mixed.copy(alpha = (a + lift).coerceIn(0.3f, 0.96f))
}

/**
 * A frosted surface: clipped to [shape], the app under it blurred, [base] tinted over it (see
 * [frostTint]) and a hairline on the edge. Use for bars that float over scrolling content.
 */
@Composable
fun Modifier.frosted(
    shape: Shape, base: Color, blur: Dp = 22.dp, lift: Float = 0f, edge: Boolean = true,
    /** Above 1: liquid glass, the content under it magnified like a lens. */
    lens: Float = 1f,
    /** Read while drawing; false skips the blur (the bar is moving or fading away) and draws a firmer tint. */
    active: () -> Boolean = { true },
): Modifier {
    val app = LocalAppLayer.current
    val real = app != null && Build.VERSION.SDK_INT >= 31
    val tint = frostTint(base, real, lift)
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
                drawFrost(app, frost, origin.x, origin.y, 0f, 0f, size.width, size.height, blur.toPx(), lens, cornerPx(shape))
                drawRect(tint)
            } else drawRect(tint.copy(alpha = 0.95f))
        }
        .then(if (edge) Modifier.border(if (dark) 0.5.dp else 0.75.dp, edgeColor, shape) else Modifier)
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
    val fill = Color.White.copy(alpha = if (dark) 0.12f else 0.36f)
    val edge = Color.White.copy(alpha = if (dark) 0.16f else 0.45f)
    return this.depth(shape).clip(shape).background(fill).border(0.5.dp, edge, shape)
}

/**
 * The page's background as a layer (recorded by ScreenBackground), with where that page sits on the
 * screen, so glass on the page can bend and blur the background under it without ever sampling
 * itself (which would loop).
 */
class BackdropLayer(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

val LocalBackdropLayer = staticCompositionLocalOf<BackdropLayer?> { null }

/** Corner radius of [shape] at this size, in px (0 for shapes that aren't a rounded rectangle). */
internal fun DrawScope.cornerPx(shape: Shape): Float = when (val o = shape.createOutline(size, layoutDirection, this)) {
    is Outline.Rounded -> o.roundRect.topLeftCornerRadius.x
    else -> 0f
}

/**
 * Liquid glass (Meadow): a clear, thick pane rather than a milky one, over the page background.
 *  - Android 13+: the background is blurred and then bent by a lens shader ([setLiquidLens]): it bends
 *    inward near the edges, splits slightly into colour at the rim, and a highlight follows the shape.
 *  - Android 12: blurred and magnified evenly, with a painted sheen (no real bending).
 *  - Below 12, or with no page background (inside the player, pop-ups): tint and highlights only; on
 *    13+ the highlight still follows the shape.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = Color.White.copy(alpha = 0.14f),
    blur: Dp = 16.dp,
    /** How much the pane magnifies what's under it. */
    lens: Float = 1.12f,
): Modifier {
    val bg = LocalBackdropLayer.current
    val real = bg != null && Build.VERSION.SDK_INT >= 31
    val frost = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val dark = P.colors.dark
    val shader = Build.VERSION.SDK_INT >= 33
    val spec = remember { if (shader && !real) specularShader() else null }
    return this
        .then(if (real) Modifier.onGloballyPositioned { origin = it.positionInRoot() } else Modifier)
        .clip(shape)
        .drawBehind {
            if (real && bg != null) {
                val src = origin - bg.origin
                drawFrost(bg.layer, frost, src.x, src.y, 0f, 0f, size.width, size.height, blur.toPx(), lens, cornerPx(shape))
            }
            drawRect(if (real) tint else tint.copy(alpha = (tint.alpha + 0.3f).coerceAtMost(0.9f)))
            if (spec != null && Build.VERSION.SDK_INT >= 33) {
                spec.setSpecularPane(size.width, size.height, cornerPx(shape), density, dark)
                drawRect(ShaderBrush(spec))
            }
            // Light on the glass: the lens shader already lights the rim on 13+; older versions get a painted sheen from the top left.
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
