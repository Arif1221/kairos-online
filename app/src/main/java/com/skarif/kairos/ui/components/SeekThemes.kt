package com.skarif.kairos.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.KnobStyle
import com.skarif.kairos.data.SeekStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * The "Seekbar Collection": eighteen hand-drawn scenes, one per [SeekStyle], following the design
 * sheet. Unlike the older scenes in SeekScenes.kt (one accent colour turned into a sky), every theme
 * here has its own fixed palette, because the look is the point: sakura is violet and pink, aurora is
 * teal, fireworks are a purple night. The album only nudges the glow (see [ACCENT_MIX]).
 *
 * Same rules as the other scenes: plain Canvas shapes and gradients, no bitmaps, no blur, no shaders.
 * Everything animated reads one clock value [t] (seconds), so a tick only redraws.
 *
 * Layout rule: a scene keeps the lowest quarter of the pill calm, because the played part of the bar
 * (a glowing wave) and the knob ride there. Sizes are in units of the pill height [h], horizontal
 * places are fractions of the width [w], so the same drawing fits the 84 dp bar, the thin lyrics bar
 * and the small Settings tiles.
 */

/** How much of the album's colour is mixed into the glow, the played line and the knob halo. 0 = the sheet's exact colours. */
internal const val ACCENT_MIX = 0.18f

/**
 * In light mode the scene's shapes (hills, trees, glows) are mixed this far towards white. The sky behind them is
 * lifted further ([LIGHT_SKY_LIFT]) so the scene reads as a soft, album-tinted daytime picture while the shapes keep a
 * medium contrast against it (it was 0.22 for both, and an earlier 0.42 washed the album's colour out).
 */
internal const val LIGHT_LIFT = 0.36f

/** In light mode the sky gradient is mixed this far towards white; more than [LIGHT_LIFT], so the shapes stand out of it. */
internal const val LIGHT_SKY_LIFT = 0.55f

/** Ahead of the knob the scene loses this much of its colour (0 = none, 1 = grey). The colour arrives as the song plays. */
internal const val MUTE_AHEAD = 0.55f

/** Ahead of the knob the scene is also darkened by this much. */
internal const val AHEAD_DIM = 0.14f

/**
 * [sky] is the background gradient, top to bottom. [glow] is the outline and halo, [base] the body
 * of the played wave, [edge] its bright top line.
 */
@Immutable
internal class SeekTheme(val sky: List<Color>, val glow: Color, val base: Color, val edge: Color) {
    fun tinted(accent: Color, k: Float): SeekTheme =
        if (k <= 0f) this else SeekTheme(sky, lerp(glow, accent, k), lerp(base, accent, k), edge)
}

/**
 * Turns a theme's fixed colours into the album's: a hue rotation from the theme's own glow colour to [accent]'s hue
 * (so every colour keeps its place on the colour wheel relative to the others: pink stays next to violet), plus a
 * saturation change so a grey cover gives a grey scene. [k] is how far to go (1 = fully the album).
 * The same 3x3 matrix recolours the theme's own colours and, as a layer filter, the scene's hand-picked details.
 */
@Immutable
internal class SeekShift(private val m: FloatArray, private val dHue: Float, private val sat: Float, private val lift: Float = 0f, private val skyLift: Float = lift) {
    /** Light mode: a colour mixed towards white by [skyLift], for the sky. */
    fun lighten(c: Color): Color = if (skyLift <= 0f) c else lerp(c, Color.White, skyLift).copy(alpha = c.alpha)

    /** The exact shift (in HSV, so dark saturated colours don't clip) for the theme's own colours. */
    fun apply(c: Color): Color {
        val (h, sv) = hueSat(c)
        val v = maxOf(c.red, c.green, c.blue)
        val h2 = ((h + dHue) % 360f + 360f) % 360f
        val s2 = (sv * sat).coerceIn(0f, 1f)
        val hp = h2 / 60f
        val x = v * s2 * (1f - abs(hp % 2f - 1f))
        val cc = v * s2
        val mn = v - cc
        val (r, g, b) = when (hp.toInt()) {
            0 -> Triple(cc, x, 0f)
            1 -> Triple(x, cc, 0f)
            2 -> Triple(0f, cc, x)
            3 -> Triple(0f, x, cc)
            4 -> Triple(x, 0f, cc)
            else -> Triple(cc, 0f, x)
        }
        return Color(r + mn, g + mn, b + mn, c.alpha)
    }

    fun filter(): ColorFilter {
        // Light mode also mixes everything in the scene towards white: out = m * in * (1 - lift) + lift.
        val k = 1f - lift
        val o = lift * 255f
        return ColorFilter.colorMatrix(
            ColorMatrix(floatArrayOf(
                m[0] * k, m[1] * k, m[2] * k, 0f, o,
                m[3] * k, m[4] * k, m[5] * k, 0f, o,
                m[6] * k, m[7] * k, m[8] * k, 0f, o,
                0f, 0f, 0f, 1f, 0f,
            )),
        )
    }

    companion object {
        private const val LR = 0.213f
        private const val LG = 0.715f
        private const val LB = 0.072f

        /** Hue in degrees and saturation (HSV) of [c]. */
        private fun hueSat(c: Color): Pair<Float, Float> {
            val mx = maxOf(c.red, c.green, c.blue)
            val mn = minOf(c.red, c.green, c.blue)
            val d = mx - mn
            if (d < 1e-4f || mx < 1e-4f) return 0f to 0f
            val h = when (mx) {
                c.red -> ((c.green - c.blue) / d).let { if (it < 0f) it + 6f else it }
                c.green -> (c.blue - c.red) / d + 2f
                else -> (c.red - c.green) / d + 4f
            } * 60f
            return h to d / mx
        }

        /** The shift that moves a theme whose main colour is [ref] towards [accent]. */
        fun of(ref: Color, accent: Color, k: Float, lift: Float = 0f, skyLift: Float = lift): SeekShift {
            val (h0, s0) = hueSat(ref)
            val (h1, s1) = hueSat(accent)
            var dh = h1 - h0
            if (dh > 180f) dh -= 360f
            if (dh < -180f) dh += 360f
            val a = Math.toRadians((dh * k).toDouble())
            val c = cos(a).toFloat()
            val s = sin(a).toFloat()
            val hue = floatArrayOf(
                LR + c * (1 - LR) - s * LR, LG - c * LG - s * LG, LB - c * LB + s * (1 - LB),
                LR - c * LR + s * 0.143f, LG + c * (1 - LG) + s * 0.140f, LB - c * LB - s * 0.283f,
                LR - c * LR - s * (1 - LR), LG - c * LG + s * LG, LB + c * (1 - LB) + s * LB,
            )
            // Grey covers draw a grey scene; very vivid ones don't blow it out.
            val sat = (1f + ((s1 / s0.coerceAtLeast(0.2f)).coerceIn(0.15f, 1.15f) - 1f) * k) * (1f + 0.4f * lift)
            val lum = floatArrayOf(LR, LG, LB, LR, LG, LB, LR, LG, LB)
            val out = FloatArray(9)
            for (row in 0 until 3) for (col in 0 until 3) {
                var acc = 0f
                for (i in 0 until 3) {
                    val sm = (if (row == i) sat else 0f) + (1f - sat) * lum[row * 3 + i]
                    acc += sm * hue[i * 3 + col]
                }
                out[row * 3 + col] = acc
            }
            return SeekShift(out, dh * k, sat, lift, skyLift)
        }
    }
}

internal fun SeekTheme.shifted(sh: SeekShift): SeekTheme =
    SeekTheme(sky.map { sh.lighten(sh.apply(it)) }, sh.apply(glow), sh.apply(base), sh.apply(edge))

internal fun seekTheme(style: SeekStyle): SeekTheme = when (style) {
    SeekStyle.SAKURA -> SeekTheme(listOf(Color(0xFF1B0B3D), Color(0xFF45177F), Color(0xFF8A2FC4)), Color(0xFFFF6AE6), Color(0xFFB44CFF), Color(0xFFFFD6FA))
    SeekStyle.AURORA -> SeekTheme(listOf(Color(0xFF04122B), Color(0xFF07304A), Color(0xFF0A4D5E)), Color(0xFF2EF2D0), Color(0xFF1BC9B5), Color(0xFFC9FFF3))
    SeekStyle.STARRY -> SeekTheme(listOf(Color(0xFF070E4A), Color(0xFF1537A8), Color(0xFF2F6FEA)), Color(0xFF5AA2FF), Color(0xFF3B82F6), Color(0xFFD8E8FF))
    SeekStyle.COSMIC -> SeekTheme(listOf(Color(0xFF0A0620), Color(0xFF220F52), Color(0xFF3F1680)), Color(0xFFC15CFF), Color(0xFF9A3DEB), Color(0xFFF0D0FF))
    SeekStyle.MOUNTAIN -> SeekTheme(listOf(Color(0xFF2B2266), Color(0xFFB8437F), Color(0xFFFFA55C)), Color(0xFFFFB347), Color(0xFFFF8A3D), Color(0xFFFFF0C8))
    SeekStyle.RIVERSIDE -> SeekTheme(listOf(Color(0xFF0B4A3A), Color(0xFF14724A), Color(0xFF0E5A3A)), Color(0xFF22E6D2), Color(0xFF14B8C8), Color(0xFFD0FFF8))
    SeekStyle.FIREFLY -> SeekTheme(listOf(Color(0xFF03141A), Color(0xFF08302A), Color(0xFF0E4A2A)), Color(0xFF7CFF3A), Color(0xFF4CC21E), Color(0xFFE6FFC8))
    SeekStyle.LANTERN -> SeekTheme(listOf(Color(0xFF16123F), Color(0xFF5B2A7A), Color(0xFFE0662B)), Color(0xFFFF9A3C), Color(0xFFFF7A1F), Color(0xFFFFE2B0))
    SeekStyle.COASTAL -> SeekTheme(listOf(Color(0xFF1B2F7C), Color(0xFFD9625A), Color(0xFFFF9A5C), Color(0xFF0B2A6B), Color(0xFF1E7FD0)), Color(0xFF3BB4FF), Color(0xFF1F7FE0), Color(0xFFE0F6FF))
    SeekStyle.DESERT -> SeekTheme(listOf(Color(0xFF140A18), Color(0xFF5A2A18), Color(0xFFC8661E)), Color(0xFFFFA43C), Color(0xFFE8872A), Color(0xFFFFE3B0))
    SeekStyle.RUINS -> SeekTheme(listOf(Color(0xFF0A1A33), Color(0xFF123A52), Color(0xFF1C4A5C)), Color(0xFF9CD8FF), Color(0xFF4E9AC8), Color(0xFFEAF8FF))
    SeekStyle.HIGHWAY -> SeekTheme(listOf(Color(0xFF1A0838), Color(0xFF5A1480), Color(0xFFA81FB0)), Color(0xFFFF3DD0), Color(0xFFC02AD8), Color(0xFFFFD0F8))
    SeekStyle.RAINY -> SeekTheme(listOf(Color(0xFF070E26), Color(0xFF14204F), Color(0xFF1C2A5C)), Color(0xFF8C7CFF), Color(0xFF5B6CE0), Color(0xFFDCE0FF))
    SeekStyle.WINTER -> SeekTheme(listOf(Color(0xFF0B1B58), Color(0xFF2F58B8), Color(0xFF6C98E0)), Color(0xFF9FD0FF), Color(0xFF6FA8F0), Color(0xFFF0F8FF))
    SeekStyle.AUTUMN -> SeekTheme(listOf(Color(0xFF260808), Color(0xFF7A230C), Color(0xFFC8500E)), Color(0xFFFF8A2A), Color(0xFFF06A12), Color(0xFFFFE0A0))
    SeekStyle.FIREWORKS -> SeekTheme(listOf(Color(0xFF0A0A38), Color(0xFF281462), Color(0xFF3A1A78)), Color(0xFFB06CFF), Color(0xFF8F4CF0), Color(0xFFF0DCFF))
    SeekStyle.DREAM -> SeekTheme(listOf(Color(0xFF281868), Color(0xFF4A3AA8), Color(0xFF6A58C8)), Color(0xFF7AB8FF), Color(0xFF6C7CFF), Color(0xFFE6F0FF))
    else -> SeekTheme(listOf(Color(0xFF06133A), Color(0xFF0B2E78), Color(0xFF0E3C8F)), Color(0xFF42B8FF), Color(0xFF2C8BFF), Color(0xFFD0F0FF)) // WAVE
}

// ---------------------------------------------------------------------------------------------
// Small drawing helpers
// ---------------------------------------------------------------------------------------------

/** A soft round glow: [color] at the centre fading to nothing at [r]. */
private fun DrawScope.glow(c: Offset, r: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center = c, radius = r), radius = r, center = c)
}

/** A sine-ish line across the whole width at height [base], [a] tall; with [close] the area below it is closed so it can be filled. */
private fun DrawScope.buildSine(path: Path, base: Float, a: Float, k: Float, ph: Float, k2: Float, close: Boolean) {
    val w = size.width
    val h = size.height
    val step = 4.dp.toPx()
    val ph2 = ph * 1.7f
    path.reset()
    path.moveTo(0f, base + a * (0.7f * sin(ph) + 0.3f * sin(ph2)))
    var x = 0f
    while (x < w) {
        x = (x + step).coerceAtMost(w)
        path.lineTo(x, base + a * (0.7f * sin(x * k + ph) + 0.3f * sin(x * k * k2 + ph2)))
    }
    if (close) {
        path.lineTo(w, h)
        path.lineTo(0f, h)
        path.close()
    }
}

/** A filled wave from [base] down to the bottom of the pill, with an optional bright line along its top. */
private fun DrawScope.fillWave(
    path: Path, base: Float, a: Float, k: Float, ph: Float, brush: Brush,
    k2: Float = 2.1f, edge: Color = Color.Unspecified, edgeW: Float = 0f,
) {
    buildSine(path, base, a, k, ph, k2, close = true)
    drawPath(path, brush)
    if (edge != Color.Unspecified) {
        buildSine(path, base, a, k, ph, k2, close = false)
        drawPath(path, edge, style = Stroke(width = edgeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A silhouette: [pts] are (x, y) pairs as fractions of the width and height, joined by straight lines and closed along the bottom. */
private fun DrawScope.ridge(path: Path, color: Color, pts: FloatArray) {
    val w = size.width
    val h = size.height
    path.reset()
    path.moveTo(0f, h)
    var i = 0
    while (i < pts.size - 1) {
        path.lineTo(pts[i] * w, pts[i + 1] * h)
        i += 2
    }
    path.lineTo(w, h)
    path.close()
    drawPath(path, color)
}

/** Twinkling dots over the top [maxY] of the pill; [dot] is their radius in pill heights. */
private fun DrawScope.stars(f: SceneField, t: Float, n: Int, color: Color, maxY: Float, dot: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until minOf(n, f.size)) {
        val a = (0.30f + 0.55f * sin(t * (1.1f + f.v[i] * 1.5f) + f.ph[i])).coerceIn(0f, 1f)
        drawCircle(color.copy(alpha = a), h * dot * (0.7f + 0.6f * f.s[i]), Offset(f.x[i] * w, f.y[i] * h * maxY))
    }
}

// ---------------------------------------------------------------------------------------------
// Dispatcher
// ---------------------------------------------------------------------------------------------

/** Draws the scene of [style] over the whole drawing area: the sky gradient, then the theme's own details. */
internal fun DrawScope.drawThemeScene(style: SeekStyle, th: SeekTheme, f: SceneField, t: Float, amp: Float, path: Path, compact: Boolean, sky: Boolean = true) {
    if (sky) drawRect(Brush.verticalGradient(th.sky))
    when (style) {
        SeekStyle.SAKURA -> sceneSakura(th, t, amp, f, path, compact)
        SeekStyle.AURORA -> sceneAurora(th, t, amp, f, path, compact)
        SeekStyle.STARRY -> sceneStarry(th, t, amp, f, path, compact)
        SeekStyle.COSMIC -> sceneCosmic(th, t, amp, f, path, compact)
        SeekStyle.WAVE -> sceneWaves(th, t, amp, f, path, compact)
        SeekStyle.MOUNTAIN -> sceneMountain(th, t, amp, f, path, compact)
        SeekStyle.RIVERSIDE -> sceneRiverside(th, t, amp, f, path, compact)
        SeekStyle.FIREFLY -> sceneFirefly(th, t, amp, f, path, compact)
        SeekStyle.LANTERN -> sceneLantern(th, t, amp, f, path, compact)
        SeekStyle.COASTAL -> sceneCoastal(th, t, amp, f, path, compact)
        SeekStyle.DESERT -> sceneDesert(th, t, amp, f, path, compact)
        SeekStyle.RUINS -> sceneRuins(th, t, amp, f, path, compact)
        SeekStyle.HIGHWAY -> sceneHighway(th, t, amp, f, path, compact)
        SeekStyle.RAINY -> sceneRainy(th, t, amp, f, path, compact)
        SeekStyle.WINTER -> sceneWinter(th, t, amp, f, path, compact)
        SeekStyle.AUTUMN -> sceneAutumn(th, t, amp, f, path, compact)
        SeekStyle.FIREWORKS -> sceneFireworks(th, t, amp, f, path, compact)
        SeekStyle.DREAM -> sceneDream(th, t, amp, f, path, compact)
        else -> sceneWaves(th, t, amp, f, path, compact)
    }
}

// ---------------------------------------------------------------------------------------------
// 01 Sakura Flow: violet night, a blossoming branch, a big moon, falling petals, magenta waves
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneSakura(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 5 else 11, Color(0xFFF6DDFF), 0.55f, 0.009f)
    // The moon, with a halo and two faint craters.
    val mc = Offset(w - h * 0.62f, h * 0.34f)
    val mr = h * 0.19f
    glow(mc, mr * 3.2f, Color(0x66D9B8FF))
    drawCircle(Color(0xFFF6EDFF), mr, mc)
    drawCircle(Color(0x22A98AD8), mr * 0.22f, Offset(mc.x - mr * 0.30f, mc.y - mr * 0.20f))
    drawCircle(Color(0x22A98AD8), mr * 0.14f, Offset(mc.x + mr * 0.35f, mc.y + mr * 0.30f))
    // Far hills.
    fillWave(path, h * 0.64f, h * 0.05f, TAU / (h * 5f), 1.2f + t * 0.2f, SolidColor(Color(0xAA3B1A78)))
    // The branch in the top left corner, with its blossoms.
    val bark = Color(0xFF2A0C3E)
    drawLine(bark, Offset(-2f, h * 0.34f), Offset(h * 0.55f, h * 0.18f), strokeWidth = h * 0.05f, cap = StrokeCap.Round)
    drawLine(bark, Offset(h * 0.55f, h * 0.18f), Offset(h * 1.20f, h * 0.32f), strokeWidth = h * 0.035f, cap = StrokeCap.Round)
    drawLine(bark, Offset(h * 0.30f, h * 0.24f), Offset(h * 0.12f, h * 0.60f), strokeWidth = h * 0.03f, cap = StrokeCap.Round)
    val pinkA = Color(0xFFFF9EDC)
    val blossoms = floatArrayOf(
        0.18f, 0.40f, 0.10f, 0.50f, 0.20f, 0.11f, 0.85f, 0.26f, 0.10f, 1.15f, 0.36f, 0.08f, 0.35f, 0.58f, 0.08f,
        0.70f, 0.42f, 0.08f, 0.08f, 0.22f, 0.08f, 1.40f, 0.30f, 0.06f, 0.55f, 0.04f, 0.07f,
    )
    for (i in 0 until blossoms.size / 3) {
        val bx = blossoms[i * 3] * h
        val by = blossoms[i * 3 + 1] * h + sin(t * 0.9f + i) * h * 0.012f
        val br = blossoms[i * 3 + 2] * h
        drawCircle(Color(0x33FF8AD8), br * 1.8f, Offset(bx, by))
        for (k in 0 until 5) {
            val a = k * 72f * (PI_F / 180f)
            drawCircle(pinkA, br * 0.55f, Offset(bx + sin(a) * br * 0.62f, by - cos(a) * br * 0.62f))
        }
        drawCircle(Color(0xFFFFE08A), br * 0.2f, Offset(bx, by))
    }
    // Petals drifting down and across, turning as they fall.
    for (i in 0 until (if (compact) 7 else 15)) {
        val yy = fract(f.y[i] + t * (0.05f + f.v[i] * 0.09f))
        val xx = fract(f.x[i] + t * 0.03f * f.s[i]) * (w + 40f) - 20f + sin(t * 1.3f + f.ph[i]) * h * 0.1f
        val len = h * (0.07f + 0.05f * f.s[i])
        val flip = 0.35f + 0.65f * abs(cos(t * (0.9f + f.v[i]) + f.ph[i]))
        val col = lerp(pinkA, Color.White, 0.25f * f.s[i]).copy(alpha = 0.45f + 0.5f * sin(yy * PI_F))
        drawPetal(path, col, xx, yy * h, len, len * 0.55f, t * 38f * f.v[i] + f.ph[i] * 57f, flip)
    }
    // Flowing waves.
    val k = TAU / (h * 3.6f)
    fillWave(path, h * 0.74f, h * 0.06f * amp, k, t * 1.2f, Brush.verticalGradient(listOf(Color(0xAAD44CFF), Color(0x558A2BD0)), startY = h * 0.6f, endY = h))
    fillWave(
        path, h * 0.82f, h * 0.05f * amp, k * 1.2f, 2f - t * 1.0f,
        Brush.verticalGradient(listOf(Color(0xCCFF6AE6), Color(0x66B03AD8)), startY = h * 0.7f, endY = h),
        edge = Color(0x88FFC4F6), edgeW = 1.2.dp.toPx(),
    )
}

// ---------------------------------------------------------------------------------------------
// 02 Aurora Drift: green and teal curtains over dark mountains
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneAurora(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 6 else 14, Color.White, 0.5f, 0.008f)
    val k = TAU / (h * 4f)
    val segs = (w / 6.dp.toPx()).toInt().coerceAtLeast(4)
    val cols = arrayOf(Color(0xFF39FFB0), Color(0xFF22D3EE), Color(0xFF8B6CFF))
    for (band in 0 until 3) {
        val color = cols[band]
        val strength = if (band == 2) 0.35f else 0.70f
        path.reset()
        fun top(x: Float): Float =
            h * (0.14f + 0.07f * band) + h * 0.13f * amp * sin(x * k * (0.7f + 0.3f * band) + t * (0.5f + 0.2f * band) + band * 2f) + h * 0.05f * sin(x * k * 2f - t * 0.8f)
        fun thick(x: Float): Float = h * (0.32f + 0.10f * sin(x * k * 1.3f - t * 0.6f + band))
        path.moveTo(0f, top(0f))
        for (i in 1..segs) { val x = w * i / segs; path.lineTo(x, top(x)) }
        for (i in segs downTo 0) { val x = w * i / segs; path.lineTo(x, top(x) + thick(x)) }
        path.close()
        drawPath(path, Brush.verticalGradient(0f to Color.Transparent, 0.40f to color.copy(alpha = strength), 1f to Color.Transparent, startY = 0f, endY = h * 0.9f))
    }
    if (!compact) for (i in 0 until 9) {
        val x = w * (i + 0.5f) / 9f + sin(t * 0.4f + i) * h * 0.05f
        val a = 0.05f + 0.07f * (0.5f + 0.5f * sin(t * 0.9f + i * 1.7f))
        drawLine(Brush.verticalGradient(listOf(Color.Transparent, cols[0].copy(alpha = a), Color.Transparent), startY = h * 0.1f, endY = h * 0.7f), Offset(x, h * 0.1f), Offset(x, h * 0.7f), strokeWidth = h * 0.025f)
    }
    ridge(path, Color(0xFF0B3347), floatArrayOf(0f, 0.74f, 0.10f, 0.58f, 0.19f, 0.70f, 0.31f, 0.50f, 0.43f, 0.72f, 0.56f, 0.60f, 0.69f, 0.74f, 0.81f, 0.54f, 0.92f, 0.70f, 1f, 0.62f))
    ridge(path, Color(0xFF051A26), floatArrayOf(0f, 0.84f, 0.14f, 0.70f, 0.27f, 0.84f, 0.45f, 0.78f, 0.62f, 0.86f, 0.78f, 0.72f, 0.90f, 0.84f, 1f, 0.76f))
    fillWave(path, h * 0.86f, h * 0.03f * amp, TAU / (h * 3f), t * 0.9f, SolidColor(Color(0x552EF2D0)))
}

// ---------------------------------------------------------------------------------------------
// 03 Starry Horizon: royal blue, a volley of shooting stars, clouds in the corners
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneStarry(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    // Three layers of stars, the near ones faster: parallax.
    for (i in 0 until (if (compact) 8 else 18)) {
        val layer = i % 3
        val xx = fract(f.x[i] - t * (0.004f + layer * 0.006f)) * w
        val tw = 0.5f + 0.5f * sin(t * (1.2f + f.v[i] * 2f) + f.ph[i])
        drawCircle(Color.White.copy(alpha = tw * (0.5f + 0.15f * layer)), h * (0.007f + 0.007f * layer), Offset(xx, f.y[i] * h * 0.7f))
    }
    // Shooting stars, all heading down and to the left.
    for (k in 0 until (if (compact) 3 else 5)) {
        val u = fract(t * (0.11f + 0.015f * k) + k * 0.21f)
        val head = Offset(w * (0.30f + 0.18f * k) - h * 2.0f * u, -h * 0.15f + h * 0.10f * (k % 3) + h * 1.15f * u)
        val tail = Offset(head.x + h * 0.85f, head.y - h * 0.49f)
        val a = sin(u * PI_F)
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, Color(0xFFBFE0FF).copy(alpha = a)), start = tail, end = head),
            start = tail, end = head, strokeWidth = h * 0.024f, cap = StrokeCap.Round,
        )
        drawCircle(Color.White.copy(alpha = a), h * 0.022f, head)
    }
    // Clouds in the lower corners, drifting.
    val cl = Color(0xFF9DC4FF)
    drawCloud(Offset(w * 0.05f + sin(t * 0.20f) * h * 0.08f, h * 0.66f), h * 0.17f, cl.copy(alpha = 0.50f))
    drawCloud(Offset(w * 0.05f + sin(t * 0.20f) * h * 0.08f + h * 0.05f, h * 0.60f), h * 0.11f, Color.White.copy(alpha = 0.40f))
    drawCloud(Offset(w * 0.95f + sin(t * 0.17f + 1f) * h * 0.08f, h * 0.62f), h * 0.19f, cl.copy(alpha = 0.50f))
    drawCloud(Offset(w * 0.95f + sin(t * 0.17f + 1f) * h * 0.08f - h * 0.08f, h * 0.55f), h * 0.12f, Color.White.copy(alpha = 0.40f))
    fillWave(
        path, h * 0.80f, h * 0.06f * amp, TAU / (h * 3.4f), t * 1.1f, Brush.verticalGradient(listOf(Color(0x883B82F6), Color(0x331537A8)), startY = h * 0.7f, endY = h),
        edge = Color(0x66BFD8FF), edgeW = 1.2.dp.toPx(),
    )
}

// ---------------------------------------------------------------------------------------------
// 04 Cosmic Orbit: a ringed planet, a purple comet swoosh, orbiting dust
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneCosmic(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    val n1 = Offset(w * 0.25f, h * 0.40f)
    glow(n1, h * 1.2f, Color(0x388A2BD0))
    glow(Offset(w * 0.70f, h * 0.90f), h, Color(0x30C15CFF))
    stars(f, t, if (compact) 8 else 18, Color(0xFFEBD8FF), 0.8f, 0.008f)
    // The swoosh: a curve from the lower left up and across, with a bright head running along it.
    val p0 = Offset(w * 0.02f, h * 0.88f)
    val p1 = Offset(w * 0.30f, h * 1.00f)
    val p2 = Offset(w * 0.42f, h * 0.10f)
    val p3 = Offset(w * 0.72f, h * 0.30f)
    path.reset()
    path.moveTo(p0.x, p0.y)
    path.cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
    drawPath(path, Color(0x22C15CFF), style = Stroke(width = h * 0.12f, cap = StrokeCap.Round))
    drawPath(path, Color(0x55C15CFF), style = Stroke(width = h * 0.05f, cap = StrokeCap.Round))
    drawPath(path, Color(0xCCE9A8FF), style = Stroke(width = h * 0.015f, cap = StrokeCap.Round))
    for (i in 0 until (if (compact) 3 else 5)) {
        val u = fract(t * 0.07f + i * 0.2f)
        val mu = 1f - u
        val x = mu * mu * mu * p0.x + 3f * mu * mu * u * p1.x + 3f * mu * u * u * p2.x + u * u * u * p3.x
        val y = mu * mu * mu * p0.y + 3f * mu * mu * u * p1.y + 3f * mu * u * u * p2.y + u * u * u * p3.y
        val a = sin(u * PI_F)
        glow(Offset(x, y), h * 0.12f, Color(0xFFD08CFF).copy(alpha = 0.6f * a))
        drawCircle(Color.White.copy(alpha = a), h * 0.022f, Offset(x, y))
    }
    // The planet and its ring, with a moon going round it.
    val pr = h * 0.27f
    val pc = Offset(w - h * 0.95f, h * 0.40f)
    val tilt = -18f
    val tiltRad = tilt * PI_F / 180f
    val ct = cos(tiltRad)
    val st = sin(tiltRad)
    val ma = t * 0.55f
    val mpos = Offset(pc.x + cos(ma) * pr * 3f * ct - sin(ma) * pr * 0.9f * st, pc.y + cos(ma) * pr * 3f * st + sin(ma) * pr * 0.9f * ct)
    val mrad = pr * 0.22f
    fun moon() {
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFD8B8F0), Color(0xFF3A1A70)), center = Offset(mpos.x - mrad * 0.3f, mpos.y - mrad * 0.3f), radius = mrad * 1.7f), radius = mrad, center = mpos)
    }
    if (sin(ma) < 0f) moon()
    val rr = pr * 2.0f
    val ringTop = Offset(pc.x - rr, pc.y - rr * 0.30f)
    val ringSize = Size(rr * 2f, rr * 0.60f)
    val ringStroke = Stroke(width = h * 0.022f)
    rotate(tilt, pivot = pc) { drawOval(Color(0x88F2C8E8), ringTop, ringSize, style = ringStroke) }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF7D8B8), Color(0xFFC79ACB), Color(0xFF45256E)), center = Offset(pc.x - pr * 0.35f, pc.y - pr * 0.35f), radius = pr * 1.6f), radius = pr, center = pc)
    rotate(tilt, pivot = pc) { drawArc(Color(0xDDF6D0EC), 0f, 180f, false, ringTop, ringSize, style = ringStroke) }
    if (sin(ma) >= 0f) moon()
    // Dust on tilted ellipses around the planet.
    for (i in 0 until (if (compact) 8 else 16)) {
        val ang = f.ph[i] + t * (0.15f + 0.25f * f.v[i])
        val rx = h * (0.5f + 1.4f * f.s[i])
        val ex = cos(ang) * rx
        val ey = sin(ang) * rx * 0.32f
        drawCircle(Color(0xFFF0DCFF).copy(alpha = 0.25f + 0.5f * f.v[i]), h * (0.007f + 0.008f * f.v[i]), Offset(pc.x + ex * ct - ey * st, pc.y + ex * st + ey * ct))
    }
    fillWave(path, h * 0.82f, h * 0.05f * amp, TAU / (h * 3.2f), t * 1.1f, Brush.verticalGradient(listOf(Color(0x99B04CFF), Color(0x443F1680)), startY = h * 0.7f, endY = h))
}

// ---------------------------------------------------------------------------------------------
// 05 Minimal Wave+: four layers of translucent blue waves
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneWaves(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val h = size.height
    val w = size.width
    for (i in 0 until (if (compact) 5 else 10)) {
        val yy = fract(f.y[i] - t * (0.02f + 0.03f * f.v[i]))
        drawCircle(Color(0xFF9AE8FF).copy(alpha = sin(yy * PI_F) * 0.35f), h * (0.01f + 0.012f * f.s[i]), Offset(f.x[i] * w, yy * h))
    }
    val cols = arrayOf(Color(0xFF1E5BFF), Color(0xFF2A8CFF), Color(0xFF48C0FF), Color(0xFF9AE8FF))
    for (layer in 0 until 4) {
        val base = h * (0.34f + 0.12f * layer)
        val a = h * (0.15f - 0.015f * layer) * amp
        val dir = if (layer % 2 == 0) 1f else -1f
        val c = cols[layer]
        fillWave(
            path, base, a, TAU / (h * (3.8f - 0.35f * layer)), dir * t * (0.9f + 0.25f * layer) + layer,
            Brush.verticalGradient(listOf(c.copy(alpha = 0.60f), c.copy(alpha = 0.06f)), startY = base - a, endY = h),
            k2 = 1.8f, edge = c.copy(alpha = 0.85f), edgeW = 1.3.dp.toPx(),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 06 Mountain Dawn: a sunrise sky, drifting clouds, a glowing summit
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneMountain(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    glow(Offset(w * 0.72f, h * 0.45f), h * 1.1f, Color(0x66FF9A4A))
    ridge(path, Color(0xFF7A4A9A), floatArrayOf(0f, 0.62f, 0.12f, 0.48f, 0.22f, 0.60f, 0.34f, 0.42f, 0.46f, 0.62f, 0.58f, 0.50f, 0.84f, 0.56f, 0.94f, 0.44f, 1f, 0.54f))
    // Clouds slide between the ranges.
    for (k in 0 until (if (compact) 2 else 3)) {
        val cx = fract(0.15f + k * 0.37f + t * 0.012f * (1f + k * 0.5f)) * (w + h * 2f) - h
        drawOval(Color(0x66FFC8A0), Offset(cx, h * (0.30f + 0.11f * k)), Size(h * (1.0f + 0.3f * k), h * 0.11f))
        drawOval(Color(0x44FFE4C8), Offset(cx + h * 0.2f, h * (0.27f + 0.11f * k)), Size(h * 0.6f, h * 0.09f))
    }
    ridge(path, Color(0xFF3F2670), floatArrayOf(0f, 0.80f, 0.15f, 0.60f, 0.28f, 0.74f, 0.40f, 0.55f, 0.55f, 0.78f, 0.64f, 0.50f, 0.72f, 0.22f, 0.80f, 0.48f, 0.90f, 0.66f, 1f, 0.58f))
    // The summit catching the sun.
    path.reset()
    path.moveTo(w * 0.72f, h * 0.22f)
    path.lineTo(w * 0.775f, h * 0.40f)
    path.lineTo(w * 0.70f, h * 0.36f)
    path.lineTo(w * 0.665f, h * 0.38f)
    path.close()
    drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFFC27A), Color(0x00FF8A3D)), startY = h * 0.22f, endY = h * 0.42f))
    ridge(path, Color(0xFF241446), floatArrayOf(0f, 0.88f, 0.20f, 0.76f, 0.40f, 0.88f, 0.60f, 0.82f, 0.85f, 0.90f, 1f, 0.84f))
    glow(Offset(w * 0.16f, h * 0.92f), h * 0.9f, Color(0x66FFE8B0))
}

// ---------------------------------------------------------------------------------------------
// 07 Riverside: mossy hills and a river with ripples
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneRiverside(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    fillWave(path, h * 0.38f, h * 0.07f, TAU / (h * 5f), 0.8f, SolidColor(Color(0xFF39B24A)), 1.7f)
    fillWave(path, h * 0.50f, h * 0.07f, TAU / (h * 4f), 2.4f, SolidColor(Color(0xFF1F8A38)), 2.1f)
    // Leafy highlights on the banks.
    for (i in 0 until (if (compact) 6 else 14)) {
        drawCircle(Color(0xFF7BE05A).copy(alpha = 0.35f), h * (0.02f + 0.03f * f.s[i]), Offset(f.x[i] * w, h * (0.30f + 0.25f * f.y[i])))
    }
    // The river climbs to the right, in three strokes: deep, bright, and a pale core.
    val k = TAU / (h * 3.6f)
    fun ry(x: Float): Float = h * 0.68f - h * 0.22f * (x / w) + h * 0.06f * sin(x * k + 0.6f)
    path.reset()
    path.moveTo(0f, ry(0f))
    var x = 0f
    val step = 6.dp.toPx()
    while (x < w) { x = (x + step).coerceAtMost(w); path.lineTo(x, ry(x)) }
    drawPath(path, Color(0xFF0E78D0), style = Stroke(width = h * 0.36f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color(0xFF2BC4F0), style = Stroke(width = h * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color(0xAAB8FBFF), style = Stroke(width = h * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Ripples travelling downstream.
    for (i in 0 until (if (compact) 8 else 18)) {
        val u = fract(f.x[i] + t * 0.05f * (0.5f + f.v[i]))
        val rx = u * w
        val ryy = ry(rx) + (f.y[i] - 0.5f) * h * 0.18f
        drawLine(Color.White.copy(alpha = 0.55f * sin(u * PI_F)), Offset(rx - h * 0.05f, ryy), Offset(rx + h * 0.05f, ryy), strokeWidth = h * 0.012f, cap = StrokeCap.Round)
    }
    // Rocks along the near bank.
    for (i in 0 until (if (compact) 3 else 6)) {
        val rx = (0.08f + 0.16f * i) * w
        drawOval(Color(0xFF1B3A2A), Offset(rx, ry(rx) + h * 0.15f), Size(h * (0.10f + 0.06f * f.s[i]), h * 0.06f))
    }
    fillWave(path, h * 0.90f, h * 0.04f * amp, TAU / (h * 3f), t * 0.8f, SolidColor(Color(0xAA0F5C2C)))
}

// ---------------------------------------------------------------------------------------------
// 08 Firefly Grove: a dark forest and blinking fireflies
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneFirefly(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 4 else 9, Color(0xFFCFFFE0), 0.4f, 0.007f)
    glow(Offset(w * 0.5f, h * 0.85f), h * 1.4f, Color(0x3330C050))
    val tree = Color(0xFF031410)
    val px = floatArrayOf(0.03f, 0.09f, 0.16f, 0.30f, 0.46f, 0.58f, 0.70f, 0.82f, 0.90f, 0.97f)
    for (k in px.indices) drawPine(path, px[k] * w, h * 0.86f, h * (0.50f + 0.18f * f.s[k]), tree)
    // A big round tree on the right.
    drawRect(tree, Offset(w * 0.865f, h * 0.45f), Size(h * 0.07f, h * 0.45f))
    drawCircle(tree, h * 0.22f, Offset(w * 0.90f, h * 0.30f))
    drawCircle(tree, h * 0.17f, Offset(w * 0.86f, h * 0.38f))
    fillWave(path, h * 0.80f, h * 0.04f, TAU / (h * 2.6f), 1.5f, SolidColor(Color(0xFF1E8A24)), 2.6f, edge = Color(0xFF7CFF3A), edgeW = 1.dp.toPx())
    // Fireflies wander and blink.
    for (i in 0 until (if (compact) 9 else 18)) {
        val x = f.x[i] * w + sin(t * 0.6f * (0.5f + f.v[i]) + f.ph[i]) * h * 0.25f
        val y = h * (0.20f + 0.60f * f.y[i]) + sin(t * 0.8f + f.ph[i] * 1.3f) * h * 0.08f
        val b = (0.5f + 0.5f * sin(t * (1.4f + f.v[i]) + f.ph[i] * 2f)).let { it * it }
        val c = Offset(x, y)
        glow(c, h * (0.10f + 0.06f * f.s[i]), Color(0xFFD6FF5A).copy(alpha = 0.55f * b))
        drawCircle(Color(0xFFF4FFA0).copy(alpha = 0.35f + 0.65f * b), h * 0.016f, c)
    }
}

// ---------------------------------------------------------------------------------------------
// 09 Lantern Festival: a dusk sky filling with lanterns, a pagoda on the horizon
// ---------------------------------------------------------------------------------------------

private fun DrawScope.scenePagoda(cx: Float, baseY: Float, s: Float, col: Color, path: Path) {
    for (tier in 0 until 4) {
        val y = baseY - (tier + 1) * s * 0.30f
        val bw = s * (0.55f - 0.09f * tier)
        val rw = s * (0.80f - 0.13f * tier)
        drawRect(col, Offset(cx - bw / 2f, y), Size(bw, s * 0.30f))
        path.reset()
        path.moveTo(cx - rw, y + s * 0.02f)
        path.lineTo(cx - rw * 0.7f, y - s * 0.10f)
        path.lineTo(cx + rw * 0.7f, y - s * 0.10f)
        path.lineTo(cx + rw, y + s * 0.02f)
        path.close()
        drawPath(path, col)
    }
    drawRect(col, Offset(cx - s * 0.015f, baseY - s * 1.55f), Size(s * 0.03f, s * 0.25f))
}

private fun DrawScope.sceneLantern(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 5 else 10, Color(0xFFFFE8D0), 0.4f, 0.007f)
    val ink = Color(0xFF1A0E34)
    ridge(path, ink, floatArrayOf(0f, 0.80f, 0.15f, 0.74f, 0.30f, 0.80f, 0.55f, 0.76f, 0.70f, 0.80f, 1f, 0.78f))
    scenePagoda(w * 0.80f, h * 0.80f, h * 0.55f, ink, path)
    scenePagoda(w * 0.30f, h * 0.80f, h * 0.30f, ink, path)
    for (k in 0 until (if (compact) 4 else 8)) {
        val yy = fract(f.y[k] - t * (0.020f + 0.012f * f.v[k]))
        val xx = (0.06f + 0.88f * f.x[k]) * w + sin(t * 0.5f + f.ph[k]) * h * 0.05f
        val lh = h * (0.09f + 0.05f * f.s[k])
        val lw = lh * 0.75f
        val a = sin(yy * PI_F).coerceIn(0f, 1f)
        val c = Offset(xx, h * 0.08f + yy * h * 0.72f)
        val body = if (k % 2 == 0) Color(0xFFFF5A2A) else Color(0xFFFFA03A)
        glow(c, lh * 2.6f, Color(0xFFFF8A3C).copy(alpha = 0.50f * a))
        drawRoundRect(body.copy(alpha = 0.95f * a), Offset(c.x - lw / 2f, c.y - lh / 2f), Size(lw, lh), CornerRadius(lw * 0.40f))
        drawRoundRect(Color(0xFFFFE9B0).copy(alpha = 0.55f * a), Offset(c.x - lw * 0.22f, c.y - lh * 0.34f), Size(lw * 0.44f, lh * 0.68f), CornerRadius(lw * 0.2f))
        drawRect(Color(0xFF4A1A10).copy(alpha = a), Offset(c.x - lw * 0.3f, c.y - lh / 2f - lh * 0.07f), Size(lw * 0.6f, lh * 0.07f))
        drawRect(Color(0xFF4A1A10).copy(alpha = a), Offset(c.x - lw * 0.3f, c.y + lh / 2f), Size(lw * 0.6f, lh * 0.07f))
    }
    glow(Offset(w * 0.5f, h * 0.95f), h * 1.5f, Color(0x55FF8A3C))
}

// ---------------------------------------------------------------------------------------------
// 10 Coastal Tide: sunset over the sea, a curling wave
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneCoastal(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.50f
    // The sky above the horizon, and the sea below it.
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1B2F7C), Color(0xFFD9625A), Color(0xFFFF9A5C)), startY = 0f, endY = horizon), Offset.Zero, Size(w, horizon))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF123A8A), Color(0xFF0B2A6B), Color(0xFF1E7FD0)), startY = horizon, endY = h), Offset(0f, horizon), Size(w, h - horizon))
    ridge(path, Color(0xFF3A2A6A), floatArrayOf(0f, 0.50f, 0.06f, 0.42f, 0.16f, 0.48f, 0.24f, 0.40f, 0.34f, 0.50f, 1f, 0.50f))
    // The sun and its path on the water.
    val sc = Offset(w * 0.62f, horizon - h * 0.03f)
    glow(sc, h * 0.7f, Color(0x88FFB04A))
    drawCircle(Color(0xFFFFD27A), h * 0.12f, sc)
    for (i in 0 until 7) {
        val y = horizon + h * 0.03f + i * h * 0.055f
        val wd = h * (0.05f + 0.025f * i) * (1f + 0.3f * sin(t * 2f + i))
        drawRoundRect(Color(0xFFFFB04A).copy(alpha = 0.55f - 0.06f * i), Offset(sc.x - wd, y), Size(wd * 2f, h * 0.018f), CornerRadius(h * 0.01f))
    }
    // Swell lines on the sea.
    for (layer in 0 until 2) {
        fillWave(
            path, horizon + h * (0.14f + 0.12f * layer), h * 0.03f * amp, TAU / (h * (2.4f - 0.4f * layer)), t * (1.0f + 0.3f * layer) * (if (layer == 0) 1f else -1f),
            Brush.verticalGradient(listOf(Color(0x551E8AE8), Color(0x110B2A6B)), startY = horizon, endY = h),
            edge = Color(0x66BFE8FF), edgeW = 1.dp.toPx(),
        )
    }
    // The big wave on the right: it rises, curls over to the left, and breaks into foam.
    translate(top = sin(t * 0.9f) * h * 0.025f) {
        path.reset()
        path.moveTo(w * 0.66f, h * 1.05f)
        path.cubicTo(w * 0.76f, h * 0.85f, w * 0.82f, h * 0.35f, w * 0.95f, h * 0.24f)
        path.cubicTo(w * 0.92f, h * 0.20f, w * 0.84f, h * 0.28f, w * 0.86f, h * 0.40f)
        path.cubicTo(w * 0.90f, h * 0.36f, w * 0.93f, h * 0.46f, w * 0.97f, h * 0.62f)
        path.lineTo(w, h * 1.05f)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFF9AE8FF), Color(0xFF1EA8E8), Color(0xFF0B5FC0)), startY = h * 0.22f, endY = h))
        for (i in 0 until 7) {
            val a = i * 0.9f
            drawCircle(Color.White.copy(alpha = 0.85f), h * (0.025f + 0.012f * sin(a + t)), Offset(w * (0.86f + 0.012f * i), h * (0.25f + 0.024f * i)))
        }
        drawCircle(Color.White.copy(alpha = 0.7f), h * 0.04f, Offset(w * 0.92f, h * 0.24f))
    }
}

// ---------------------------------------------------------------------------------------------
// 11 Desert Dunes: golden dunes under a crescent moon
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneDesert(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 4 else 9, Color(0xFFFFE8C8), 0.35f, 0.007f)
    // A crescent: a pale disc with a disc of sky cut out of it.
    val mc = Offset(w * 0.60f, h * 0.27f)
    val mr = h * 0.09f
    drawCircle(Color(0xFFFFE6A8), mr, mc)
    drawCircle(lerp(th.sky[0], th.sky[1], 0.30f), mr * 0.88f, Offset(mc.x + mr * 0.42f, mc.y - mr * 0.12f))
    val k = TAU / (h * 5.6f)
    fillWave(
        path, h * 0.50f, h * 0.10f * amp, k, 0.5f + t * 0.08f,
        Brush.verticalGradient(listOf(Color(0xFFEDA844), Color(0xFFB8631A)), startY = h * 0.35f, endY = h), 1.6f, edge = Color(0xCCFFD58A), edgeW = 1.2.dp.toPx(),
    )
    fillWave(
        path, h * 0.64f, h * 0.09f * amp, k * 1.25f, 2.2f - t * 0.10f,
        Brush.verticalGradient(listOf(Color(0xFFDC8E2E), Color(0xFF8A4210)), startY = h * 0.5f, endY = h), 1.7f, edge = Color(0xAAFFC870), edgeW = 1.2.dp.toPx(),
    )
    fillWave(
        path, h * 0.80f, h * 0.07f * amp, k * 1.6f, 4.1f + t * 0.14f,
        Brush.verticalGradient(listOf(Color(0xFFF2AA4A), Color(0xFFA85A18)), startY = h * 0.7f, endY = h), 1.8f, edge = Color(0x99FFE0A0), edgeW = 1.dp.toPx(),
    )
    // Sand blown along the crests.
    for (i in 0 until (if (compact) 5 else 12)) {
        val x = fract(f.x[i] + t * 0.03f * (0.5f + f.v[i])) * w
        val y = h * (0.45f + 0.35f * f.y[i])
        drawCircle(Color(0xFFFFD890).copy(alpha = 0.35f * sin(fract(f.x[i] + t * 0.03f * (0.5f + f.v[i])) * PI_F)), h * 0.01f, Offset(x, y))
    }
}

// ---------------------------------------------------------------------------------------------
// 12 Ancient Ruins: arches with lit windows, a full moon, drifting mist
// ---------------------------------------------------------------------------------------------

private fun DrawScope.arch(cx: Float, baseY: Float, aw: Float, ah: Float, stone: Color, lit: Float) {
    val pw = aw * 0.22f
    drawRect(stone, Offset(cx - aw / 2f - pw, baseY - ah), Size(pw, ah))
    drawRect(stone, Offset(cx + aw / 2f, baseY - ah), Size(pw, ah))
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFC060).copy(alpha = lit), Color(0xFFFF8A30).copy(alpha = lit * 0.6f)), startY = baseY - ah, endY = baseY), Offset(cx - aw / 2f, baseY - ah * 0.8f), Size(aw, ah * 0.8f), CornerRadius(aw / 2f))
    drawArc(stone, 180f, 180f, false, Offset(cx - aw / 2f - pw, baseY - ah - aw / 2f - pw), Size(aw + pw * 2f, aw + pw * 2f), style = Stroke(width = pw))
}

private fun DrawScope.sceneRuins(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 4 else 8, Color.White, 0.4f, 0.007f)
    val mc = Offset(w * 0.86f, h * 0.30f)
    val mr = h * 0.17f
    glow(mc, mr * 3f, Color(0x558CC8FF))
    drawCircle(Color(0xFFEAF4FF), mr, mc)
    drawCircle(Color(0x228AA8D8), mr * 0.25f, Offset(mc.x - mr * 0.3f, mc.y - mr * 0.1f))
    ridge(path, Color(0xFF0E2A44), floatArrayOf(0f, 0.70f, 0.20f, 0.60f, 0.45f, 0.72f, 0.70f, 0.58f, 1f, 0.68f))
    val stone = Color(0xFF0A1A2A)
    val flicker = 0.80f + 0.20f * sin(t * 3f)
    arch(w * 0.10f, h * 0.88f, h * 0.20f, h * 0.45f, stone, flicker)
    arch(w * 0.40f, h * 0.88f, h * 0.24f, h * 0.55f, stone, 0.85f + 0.15f * sin(t * 2.3f + 1f))
    arch(w * 0.66f, h * 0.88f, h * 0.16f, h * 0.38f, stone, 0.80f + 0.20f * sin(t * 3.4f + 2f))
    drawRect(stone, Offset(w * 0.20f, h * 0.55f), Size(h * 0.06f, h * 0.33f))
    drawRect(stone, Offset(w * 0.55f, h * 0.50f), Size(h * 0.06f, h * 0.38f))
    // Ivy on the stones.
    for (i in 0 until (if (compact) 4 else 9)) {
        drawCircle(Color(0xFF1C5A3A).copy(alpha = 0.85f), h * (0.025f + 0.02f * f.s[i]), Offset(w * (0.04f + 0.13f * i), h * (0.45f + 0.30f * f.y[i])))
    }
    // Mist rolling across.
    for (k in 0 until 3) {
        val cx = fract(0.1f + k * 0.35f + t * 0.010f * (1f + k * 0.4f)) * (w + h * 2f) - h
        drawOval(Color(0xFFBFE0F0).copy(alpha = 0.14f), Offset(cx, h * (0.62f + 0.07f * k)), Size(h * 1.2f, h * 0.16f))
    }
    fillWave(path, h * 0.88f, h * 0.03f * amp, TAU / (h * 3f), t * 0.8f, SolidColor(Color(0x66A8D8F0)))
}

// ---------------------------------------------------------------------------------------------
// 13 Neon Highway: a skyline, a sports car, speed lines
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneHighway(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    glow(Offset(w * 0.25f, h * 0.62f), h * 1.3f, Color(0x66FF3DD0))
    // The skyline on the left, windows lit pink and amber.
    for (i in 0 until 12) {
        val bx = (0.01f + 0.032f * i) * w * 1.6f
        val bw = h * (0.10f + 0.07f * f.s[i])
        val bh = h * (0.22f + 0.38f * f.v[i])
        drawRect(Color(0xFF14062E), Offset(bx, h * 0.76f - bh), Size(bw, bh))
        if (!compact) for (j in 0 until 3) {
            val on = sin(f.ph[i] * 3f + j * 2f + t * 0.3f) > -0.2f
            if (on) drawRect(if ((i + j) % 2 == 0) Color(0xFFFF6AE0) else Color(0xFFFFC860), Offset(bx + bw * 0.2f, h * 0.76f - bh + bh * (0.15f + 0.25f * j)), Size(bw * 0.18f, h * 0.025f))
        }
    }
    // Speed lines streaming left.
    for (i in 0 until (if (compact) 6 else 12)) {
        val u = fract(f.x[i] - t * (0.30f + 0.5f * f.v[i]))
        val x = u * (w + h)
        val y = h * (0.24f + 0.50f * f.y[i])
        val c = if (i % 3 == 0) Color(0xFF6AE8FF) else Color(0xFFFF5AE0)
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, c.copy(alpha = 0.8f)), startX = x - h * 1.2f, endX = x),
            Offset(x - h * 1.2f, y), Offset(x, y), strokeWidth = h * 0.014f, cap = StrokeCap.Round,
        )
    }
    // The car, bobbing a little on the road.
    val cw = h * 1.5f
    val ch = h * 0.42f
    val ox = w - cw - h * 0.10f
    val oy = h * 0.76f - ch + sin(t * 4f) * h * 0.004f
    glow(Offset(ox + cw * 0.5f, oy + ch * 0.95f), cw * 0.75f, Color(0x88FF3DD0))
    withTransform({ translate(ox, oy) }) {
        path.reset()
        path.moveTo(0f, ch * 0.74f)
        path.lineTo(cw * 0.02f, ch * 0.50f)
        path.cubicTo(cw * 0.15f, ch * 0.42f, cw * 0.28f, ch * 0.38f, cw * 0.36f, ch * 0.22f)
        path.cubicTo(cw * 0.45f, ch * 0.0f, cw * 0.62f, ch * 0.0f, cw * 0.72f, ch * 0.20f)
        path.cubicTo(cw * 0.82f, ch * 0.32f, cw * 0.95f, ch * 0.42f, cw, ch * 0.58f)
        path.lineTo(cw, ch * 0.74f)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFF9A3CD0), Color(0xFF3A1070)), startY = 0f, endY = ch))
        path.reset()
        path.moveTo(cw * 0.40f, ch * 0.26f)
        path.cubicTo(cw * 0.46f, ch * 0.08f, cw * 0.60f, ch * 0.08f, cw * 0.67f, ch * 0.24f)
        path.lineTo(cw * 0.60f, ch * 0.40f)
        path.lineTo(cw * 0.38f, ch * 0.40f)
        path.close()
        drawPath(path, Color(0xFF1A0838))
        drawLine(Color(0xFFFFB0F0), Offset(cw * 0.04f, ch * 0.52f), Offset(cw * 0.96f, ch * 0.60f), strokeWidth = ch * 0.04f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFFE0A0), ch * 0.05f, Offset(cw * 0.985f, ch * 0.62f))
        drawCircle(Color(0xFFFF3030), ch * 0.045f, Offset(cw * 0.015f, ch * 0.56f))
        for (wx in floatArrayOf(0.22f, 0.78f)) {
            drawCircle(Color(0xFF0A0418), ch * 0.17f, Offset(cw * wx, ch * 0.76f))
            drawCircle(Color(0xFFFF6AE0), ch * 0.17f, Offset(cw * wx, ch * 0.76f), style = Stroke(width = ch * 0.03f))
        }
    }
    drawRect(Color(0xFF0A0420), Offset(0f, h * 0.82f), Size(w, h * 0.18f))
    drawLine(Color(0xFFFF3DD0).copy(alpha = 0.7f), Offset(0f, h * 0.82f), Offset(w, h * 0.82f), strokeWidth = 1.5.dp.toPx())
}

// ---------------------------------------------------------------------------------------------
// 14 Rainy Window: city bokeh behind wet glass
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneRainy(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    // Blocks of the far city, with a few lit windows.
    for (i in 0 until 14) {
        val bx = f.x[i] * w
        val bw = h * (0.12f + 0.10f * f.s[i])
        val bh = h * (0.30f + 0.35f * f.v[i])
        drawRect(Color(0xFF0C1538), Offset(bx, h * 0.80f - bh), Size(bw, bh))
    }
    // Out-of-focus lights: soft discs in warm tones.
    val warm = arrayOf(Color(0xFFFFB04A), Color(0xFFFFD27A), Color(0xFFFF7A3A), Color(0xFFFFF0C0), Color(0xFF7ACBFF))
    for (i in 0 until (if (compact) 10 else 22)) {
        val c = Offset(f.x[i] * w, h * (0.36f + 0.46f * f.y[i]))
        val r = h * (0.05f + 0.06f * f.s[i])
        val flick = 0.75f + 0.25f * sin(t * (0.8f + f.v[i]) + f.ph[i])
        glow(c, r * 2.2f, warm[i % 5].copy(alpha = 0.35f * flick))
        drawCircle(warm[i % 5].copy(alpha = 0.75f * flick), r * 0.5f, c)
    }
    // The window frame at both sides.
    val frame = Color(0xFF050A1C)
    drawRect(frame, Offset(w * 0.10f, 0f), Size(h * 0.16f, h))
    drawRect(frame, Offset(w * 0.90f - h * 0.16f, 0f), Size(h * 0.16f, h))
    // Rain running down the glass, slanting a little.
    for (i in 0 until (if (compact) 12 else 26)) {
        val yy = fract(f.y[i] + t * (0.30f + 0.40f * f.v[i])) * h * 1.4f - h * 0.2f
        val xx = f.x[(i + 5) % f.size] * w + yy * 0.12f
        drawLine(Color(0xFFCFE0FF).copy(alpha = 0.18f + 0.25f * f.s[i]), Offset(xx, yy), Offset(xx - h * 0.03f, yy - h * 0.22f), strokeWidth = h * 0.008f, cap = StrokeCap.Round)
    }
    // A few drops creeping down.
    for (i in 0 until (if (compact) 3 else 7)) {
        val yy = fract(f.y[i] * 3f + t * 0.05f * (0.5f + f.v[i])) * h
        val xx = f.x[i + 8] * w + sin(yy / h * 12f + f.ph[i]) * h * 0.012f
        drawCircle(Color.White.copy(alpha = 0.55f), h * 0.014f, Offset(xx, yy))
        drawCircle(Color(0xFFFFD27A).copy(alpha = 0.35f), h * 0.025f, Offset(xx, yy))
    }
    fillWave(path, h * 0.88f, h * 0.03f * amp, TAU / (h * 3f), t * 0.8f, SolidColor(Color(0x445B6CE0)))
}

// ---------------------------------------------------------------------------------------------
// 15 Winter Snow: snowy pines, a lit cabin, falling snow
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneWinter(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 5 else 11, Color.White, 0.45f, 0.007f)
    ridge(path, Color(0xFF5878C0), floatArrayOf(0f, 0.66f, 0.18f, 0.52f, 0.34f, 0.64f, 0.52f, 0.50f, 0.70f, 0.64f, 0.88f, 0.54f, 1f, 0.62f))
    fillWave(path, h * 0.74f, h * 0.05f, TAU / (h * 4.5f), 1.0f, SolidColor(Color(0xFFDDEBFF)), 1.8f)
    // Pines, with snow lying on their upper edges.
    val px = floatArrayOf(0.03f, 0.09f, 0.15f, 0.43f, 0.50f)
    for (k in px.indices) {
        val ph = h * (0.50f + 0.14f * f.s[k])
        drawPine(path, px[k] * w, h * 0.80f, ph, Color(0xFFEAF4FF))
        drawPine(path, px[k] * w, h * 0.80f + ph * 0.035f, ph * 0.90f, Color(0xFF1C4A8A))
    }
    // The cabin: a dark body, a snowy roof, a glowing window.
    val s = h * 0.62f
    val cx = w * 0.80f
    val base = h * 0.82f
    drawRect(Color(0xFF3A2418), Offset(cx - s * 0.5f, base - s * 0.45f), Size(s, s * 0.45f))
    drawRect(Color(0xFF3A2418), Offset(cx + s * 0.20f, base - s * 0.95f), Size(s * 0.10f, s * 0.25f))
    path.reset()
    path.moveTo(cx - s * 0.62f, base - s * 0.42f)
    path.lineTo(cx, base - s * 0.88f)
    path.lineTo(cx + s * 0.62f, base - s * 0.42f)
    path.close()
    drawPath(path, Color(0xFFF2F8FF))
    val flick = 0.85f + 0.15f * sin(t * 3.1f)
    glow(Offset(cx, base - s * 0.24f), s * 0.55f, Color(0xFFFFB347).copy(alpha = 0.45f * flick))
    drawRect(Color(0xFFFFB347).copy(alpha = flick), Offset(cx - s * 0.13f, base - s * 0.33f), Size(s * 0.26f, s * 0.18f))
    drawRect(Color(0xFF5A3A20), Offset(cx - s * 0.005f, base - s * 0.33f), Size(s * 0.01f, s * 0.18f))
    // Snow falling.
    for (i in 0 until (if (compact) 10 else 24)) {
        val yy = fract(f.y[i] + t * (0.06f + 0.08f * f.v[i]))
        val xx = fract(f.x[i] + sin(t * 0.5f + f.ph[i]) * 0.02f) * w
        drawCircle(Color.White.copy(alpha = 0.55f + 0.40f * f.s[i]), h * (0.008f + 0.010f * f.s[i]), Offset(xx, yy * h))
    }
    fillWave(path, h * 0.90f, h * 0.03f * amp, TAU / (h * 3f), t * 0.8f, SolidColor(Color(0x669FD0FF)))
}

// ---------------------------------------------------------------------------------------------
// 16 Autumn Leaves: maple leaves in a copper dusk
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawMaple(path: Path, cx: Float, cy: Float, r: Float, deg: Float, color: Color, vein: Color) {
    val tipR = floatArrayOf(1f, 0.88f, 0.70f, 0.70f, 0.88f)
    path.reset()
    for (i in 0 until 10) {
        val tip = i % 2 == 0
        val ang = (-90f + 36f * i) * (PI_F / 180f)
        val rad = r * (if (tip) tipR[i / 2] else 0.42f)
        val x = cos(ang) * rad
        val y = sin(ang) * rad
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    withTransform({ translate(cx, cy); rotate(deg, Offset.Zero) }) {
        drawPath(path, color)
        val sw = (r * 0.07f).coerceAtLeast(1f)
        drawLine(vein, Offset(0f, -r * 0.80f), Offset(0f, r * 1.15f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(vein, Offset.Zero, Offset(r * 0.55f, -r * 0.40f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
        drawLine(vein, Offset.Zero, Offset(-r * 0.55f, -r * 0.40f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.sceneAutumn(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    glow(Offset(w * 0.5f, h * 0.95f), h * 1.6f, Color(0x66FFB030))
    ridge(path, Color(0xFF3A1008), floatArrayOf(0f, 0.74f, 0.18f, 0.64f, 0.38f, 0.76f, 0.60f, 0.66f, 0.82f, 0.76f, 1f, 0.68f))
    val reds = arrayOf(Color(0xFFFF8A1F), Color(0xFFD8321A), Color(0xFFFFB02A), Color(0xFFE8561A))
    // Two big leaves, as on the sheet, swaying.
    drawMaple(path, w * 0.20f, h * 0.46f, h * 0.30f, -14f + 6f * sin(t * 0.7f), Color(0xFFFF8A1F), Color(0xFF7A2A08))
    drawMaple(path, w * 0.90f, h * 0.42f, h * 0.34f, 18f + 6f * sin(t * 0.6f + 1f), Color(0xFFE8561A), Color(0xFF6A1A08))
    // Leaves falling and turning in the breeze.
    for (i in 0 until (if (compact) 6 else 13)) {
        val yy = fract(f.y[i] + t * (0.05f + 0.07f * f.v[i]))
        val xx = fract(f.x[i] + t * 0.04f * f.s[i]) * (w + h) - h * 0.5f + sin(t * 1.1f + f.ph[i]) * h * 0.12f
        val a = sin(yy * PI_F).coerceIn(0f, 1f)
        drawMaple(path, xx, yy * h, h * (0.07f + 0.06f * f.s[i]), t * 40f * f.v[i] + f.ph[i] * 57f, reds[i % 4].copy(alpha = 0.55f + 0.45f * a), Color(0x88401008))
    }
    fillWave(path, h * 0.86f, h * 0.03f * amp, TAU / (h * 3f), t * 0.8f, SolidColor(Color(0x66FFB030)))
}

// ---------------------------------------------------------------------------------------------
// 17 Festival Fireworks: bursts over a river, mirrored in the water
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneFireworks(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 4 else 9, Color(0xFFE8DCFF), 0.4f, 0.007f)
    val water = h * 0.66f
    for (i in 0 until 14) {
        val bw = h * (0.06f + 0.06f * f.s[i])
        val bh = h * (0.03f + 0.08f * f.v[i])
        drawRect(Color(0xFF140A3A), Offset(f.x[i] * w, water - bh), Size(bw, bh))
    }
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1A1060), Color(0xFF0A0A3A)), startY = water, endY = h), Offset(0f, water), Size(w, h - water))
    val cx = floatArrayOf(0.10f, 0.28f, 0.44f, 0.62f, 0.80f, 0.93f)
    val cy = floatArrayOf(0.34f, 0.28f, 0.40f, 0.30f, 0.38f, 0.26f)
    val cols = arrayOf(Color(0xFF4D7CFF), Color(0xFFFF4DB8), Color(0xFFFFB03A), Color(0xFFB07CFF), Color(0xFFFF5A5A), Color(0xFF4DE0FF))
    for (k in 0 until (if (compact) 4 else 6)) {
        val u = fract(t / (3.6f + 0.5f * k) + k * 0.17f)
        if (u >= 0.75f) continue
        val e = u / 0.75f
        val rad = h * (0.30f + 0.08f * (k % 3)) * (1f - (1f - e) * (1f - e))
        val a = (1f - e * e).coerceIn(0f, 1f)
        val c = Offset(cx[k] * w, cy[k] * h)
        glow(c, rad * 1.2f + 1f, cols[k].copy(alpha = 0.20f * a))
        val rays = if (compact) 10 else 18
        for (j in 0 until rays) {
            val ang = TAU * j / rays + k
            val dx = cos(ang)
            val dy = sin(ang) + 0.25f * e
            drawLine(cols[k].copy(alpha = a * 0.8f), Offset(c.x + dx * rad * 0.78f, c.y + dy * rad * 0.78f), Offset(c.x + dx * rad, c.y + dy * rad), strokeWidth = h * 0.012f, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = a), h * 0.014f, Offset(c.x + dx * rad, c.y + dy * rad))
        }
        drawLine(cols[k].copy(alpha = a * 0.35f), Offset(c.x, water + h * 0.02f), Offset(c.x, h * 0.96f), strokeWidth = h * 0.05f, cap = StrokeCap.Round)
    }
    drawLine(Color(0x88B06CFF), Offset(0f, water), Offset(w, water), strokeWidth = 1.dp.toPx())
}

// ---------------------------------------------------------------------------------------------
// 18 Dreamscape: a whale swimming through a pink and violet sky
// ---------------------------------------------------------------------------------------------

private fun DrawScope.sceneDream(th: SeekTheme, t: Float, amp: Float, f: SceneField, path: Path, compact: Boolean) {
    val w = size.width
    val h = size.height
    stars(f, t, if (compact) 6 else 14, Color(0xFFE8F0FF), 0.6f, 0.008f)
    // Clouds at the edges, lit from the front.
    val cl = Color(0xFFD8A8F8)
    drawCloud(Offset(w * 0.04f + sin(t * 0.25f) * h * 0.06f, h * 0.55f), h * 0.22f, cl.copy(alpha = 0.55f))
    drawCloud(Offset(w * 0.04f + sin(t * 0.25f) * h * 0.06f + h * 0.12f, h * 0.45f), h * 0.14f, Color(0xFFF4D8FF).copy(alpha = 0.45f))
    drawCloud(Offset(w * 0.96f + sin(t * 0.21f + 1f) * h * 0.06f, h * 0.58f), h * 0.24f, cl.copy(alpha = 0.55f))
    drawCloud(Offset(w * 0.96f + sin(t * 0.21f + 1f) * h * 0.06f - h * 0.12f, h * 0.48f), h * 0.15f, Color(0xFFF4D8FF).copy(alpha = 0.45f))
    // The whale, swimming left to right with a gentle roll.
    val len = h * 1.55f
    val bob = sin(t * 0.7f) * h * 0.04f
    glow(Offset(w * 0.40f + len * 0.5f, h * 0.44f + bob), len * 0.75f, Color(0x3379B8FF))
    withTransform({ translate(w * 0.40f, h * 0.44f + bob); rotate(-5f + 3f * sin(t * 0.7f), Offset.Zero) }) {
        val bodyTop = Color(0xFFEAF2FF)
        val bodyBot = Color(0xFF6C86FF)
        // Tail flukes, beating.
        withTransform({ rotate(14f * sin(t * 1.5f), Offset(len * 0.14f, 0f)) }) {
            val sw = len * 0.05f
            drawLine(bodyTop, Offset(len * 0.16f, 0f), Offset(len * 0.01f, -len * 0.15f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(bodyBot, Offset(len * 0.16f, 0f), Offset(len * 0.03f, len * 0.12f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        path.reset()
        path.moveTo(len * 0.14f, -len * 0.02f)
        path.cubicTo(len * 0.28f, -len * 0.17f, len * 0.62f, -len * 0.20f, len * 0.88f, -len * 0.08f)
        path.cubicTo(len * 1.00f, -len * 0.02f, len * 1.00f, len * 0.05f, len * 0.90f, len * 0.09f)
        path.cubicTo(len * 0.70f, len * 0.20f, len * 0.36f, len * 0.14f, len * 0.14f, len * 0.02f)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(bodyTop, bodyBot), startY = -len * 0.2f, endY = len * 0.18f))
        drawLine(bodyBot, Offset(len * 0.55f, len * 0.08f), Offset(len * 0.40f, len * 0.20f), strokeWidth = len * 0.035f, cap = StrokeCap.Round)
        drawCircle(Color(0xFF1A1A5A), len * 0.012f, Offset(len * 0.86f, -len * 0.02f))
        for (i in 0 until 4) {
            drawCircle(Color(0xFF9AB8FF).copy(alpha = 0.6f), len * 0.006f, Offset(len * (0.40f + 0.10f * i), len * (0.05f + 0.01f * i)))
        }
    }
    // Sparkles trailing behind it.
    for (i in 0 until (if (compact) 4 else 9)) {
        val u = fract(f.x[i] + t * 0.05f)
        val a = sin(u * PI_F)
        drawTwinkle(Offset(w * 0.1f + u * w * 0.5f, h * (0.35f + 0.35f * f.y[i])), h * (0.025f + 0.02f * f.s[i]), Color.White.copy(alpha = 0.6f * a))
    }
    fillWave(path, h * 0.88f, h * 0.03f * amp, TAU / (h * 3f), t * 0.8f, SolidColor(Color(0x556C7CFF)))
}

// ---------------------------------------------------------------------------------------------
// Played part and knob
// ---------------------------------------------------------------------------------------------

/**
 * Colour in: the part ahead of the knob is muted (greyer and a little darker), the played part is the full-colour scene
 * with a solid glowing wave in the theme's colour, and the pill is outlined. The change is eased in over a short stretch
 * so there is no hard seam at the knob. Android 9 can't desaturate, so there the part ahead only gets a light grey veil.
 */
/** The saved edge and outline styles, provided once at the top of the app so every seek bar (and its preview) follows them. */
data class SeekStyling(val edge: com.skarif.kairos.data.EdgeStyle = com.skarif.kairos.data.EdgeStyle.GLOW, val outline: com.skarif.kairos.data.OutlineStyle = com.skarif.kairos.data.OutlineStyle.GLOW)

val LocalSeekStyling = androidx.compose.runtime.staticCompositionLocalOf { SeekStyling() }

internal fun DrawScope.drawThemeProgress(
    th: SeekTheme, t: Float, amp: Float, beat: Float, playX: Float, path: Path, edgeDp: Float = 1.5f,
    styling: SeekStyling = SeekStyling(),
) {
    val h = size.height
    val w = size.width
    val from = playX.coerceIn(0f, w)
    val ease = 28.dp.toPx()
    val ahead = Size((w - from).coerceAtLeast(0f), h)
    val canMute = android.os.Build.VERSION.SDK_INT >= 29
    val grey = Color(0xFF808080)
    val muteAlpha = if (canMute) MUTE_AHEAD else 0.30f
    drawRect(
        Brush.horizontalGradient(listOf(grey.copy(alpha = 0f), grey.copy(alpha = muteAlpha)), startX = from, endX = from + ease),
        topLeft = Offset(from, 0f), size = ahead, blendMode = if (canMute) BlendMode.Saturation else BlendMode.SrcOver,
    )
    drawRect(
        Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0f), Color.Black.copy(alpha = AHEAD_DIM)), startX = from, endX = from + ease),
        topLeft = Offset(from, 0f), size = ahead,
    )
    if (playX > 1f) {
        buildWave(path, 0, playX, t, amp, beat, wide = false, close = true)
        drawPath(path, Brush.verticalGradient(listOf(th.glow.copy(alpha = 0.95f), th.base.copy(alpha = 0.80f), th.base.copy(alpha = 0.55f)), startY = h * 0.62f, endY = h))
        buildWave(path, 0, playX, t, amp, beat, wide = false, close = false)
        fun line(color: Color, width: Float, effect: androidx.compose.ui.graphics.PathEffect? = null) =
            drawPath(path, color, style = Stroke(width = width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
        when (styling.edge) {
            com.skarif.kairos.data.EdgeStyle.GLOW -> { line(th.glow.copy(alpha = 0.25f), edgeDp * 10f / 3f); line(th.edge.copy(alpha = 0.95f), edgeDp) }
            com.skarif.kairos.data.EdgeStyle.SOLID -> line(th.edge.copy(alpha = 0.98f), edgeDp)
            com.skarif.kairos.data.EdgeStyle.NEON -> {
                line(th.glow.copy(alpha = 0.18f), edgeDp * 6f)
                line(th.glow.copy(alpha = 0.40f), edgeDp * 3.2f)
                line(Color.White.copy(alpha = 0.95f), (edgeDp * 0.6f).coerceAtLeast(0.8f))
            }
            com.skarif.kairos.data.EdgeStyle.DASHED -> {
                line(th.glow.copy(alpha = 0.18f), edgeDp * 3f)
                line(th.edge.copy(alpha = 0.95f), edgeDp, androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx())))
            }
            com.skarif.kairos.data.EdgeStyle.NONE -> {}
        }
    }
    // The glowing outline of the pill, drawn inside the clip so it isn't cut in half.
    fun ring(color: Color, width: Float) =
        drawRoundRect(color, Offset(width / 2f, width / 2f), Size(w - width, h - width), CornerRadius((h - width) / 2f), style = Stroke(width = width))
    when (styling.outline) {
        com.skarif.kairos.data.OutlineStyle.GLOW -> { ring(th.glow.copy(alpha = 0.22f), 3.dp.toPx()); ring(th.glow.copy(alpha = 0.90f), 1.2.dp.toPx()) }
        com.skarif.kairos.data.OutlineStyle.THIN -> ring(th.glow.copy(alpha = 0.85f), 1.dp.toPx())
        com.skarif.kairos.data.OutlineStyle.BOLD -> { ring(th.glow.copy(alpha = 0.30f), 5.dp.toPx()); ring(th.glow.copy(alpha = 1f), 2.4.dp.toPx()) }
        com.skarif.kairos.data.OutlineStyle.NONE -> {}
    }
}

/**
 * The knob riding the crest of the played wave, in one of five shapes ([KnobStyle]). [KnobStyle.GLOW] is the
 * original: a white circle with a halo in the theme's glow.
 */
internal fun DrawScope.drawThemeKnob(
    th: SeekTheme, t: Float, amp: Float, beat: Float, playX: Float, lens: Float, compact: Boolean,
    knob: KnobStyle = KnobStyle.GLOW,
    knobScale: Float = 1f,
) {
    val r = (if (compact) 7.dp else 10.dp).toPx() * (1f + 0.3f * lens) * knobScale
    // The pill is taller than it is wide, so it needs more room above and below.
    val halfH = if (knob == KnobStyle.PILL) r * 1.35f else r
    val kx = playX.coerceIn(r, (size.width - r).coerceAtLeast(r))
    val crest = waveY(kx, size.height, t, amp, beat, 0, false)
    val ky = crest.coerceIn(halfH + 2f, (size.height - halfH - 2f).coerceAtLeast(halfH + 2f))
    val c = Offset(kx, ky)
    val halo = r * (3.2f + 0.8f * lens + 0.6f * beat)
    fun haloAt(strength: Float, radius: Float = halo) =
        drawCircle(Brush.radialGradient(listOf(th.glow.copy(alpha = strength), Color.Transparent), center = c, radius = radius), radius = radius, center = c)
    when (knob) {
        KnobStyle.GLOW -> {
            haloAt(0.65f)
            drawCircle(Color.White, r, c)
            drawCircle(th.base.copy(alpha = 0.25f), r, c, style = Stroke(width = 1.dp.toPx()))
        }
        KnobStyle.RING -> {
            // A hollow white ring: the wave shows through the middle.
            haloAt(0.45f)
            drawCircle(th.base.copy(alpha = 0.55f), r * 0.84f, c)
            drawCircle(Color.White, r * 0.84f, c, style = Stroke(width = r * 0.34f))
        }
        KnobStyle.DOT -> {
            haloAt(0.5f, halo * 0.7f)
            drawCircle(Color.White, r * 0.55f, c)
        }
        KnobStyle.CRYSTAL -> {
            haloAt(0.55f)
            val side = r * 1.35f
            val tl = Offset(c.x - side / 2f, c.y - side / 2f)
            rotate(45f, pivot = c) {
                drawRoundRect(Color.White, tl, Size(side, side), CornerRadius(r * 0.18f))
                drawRoundRect(th.glow.copy(alpha = 0.35f), Offset(c.x - side * 0.25f, c.y - side * 0.25f), Size(side * 0.5f, side * 0.5f), CornerRadius(r * 0.1f))
                drawRoundRect(th.edge.copy(alpha = 0.7f), tl, Size(side, side), CornerRadius(r * 0.18f), style = Stroke(width = 1.dp.toPx()))
            }
        }
        KnobStyle.STAR -> {
            haloAt(0.55f)
            val big = r * 1.3f
            val star = androidx.compose.ui.graphics.Path()
            for (i in 0 until 10) {
                val a = Math.toRadians((-90.0 + i * 36.0))
                val rad = if (i % 2 == 0) big else big * 0.46f
                val x = c.x + (kotlin.math.cos(a) * rad).toFloat()
                val y = c.y + (kotlin.math.sin(a) * rad).toFloat()
                if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
            }
            star.close()
            drawPath(star, Color.White)
            drawPath(star, th.base.copy(alpha = 0.25f), style = Stroke(width = 1.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        KnobStyle.HEART -> {
            haloAt(0.55f)
            val heart = androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x, c.y + r * 0.95f)
                cubicTo(c.x - r * 1.6f, c.y - r * 0.1f, c.x - r * 0.95f, c.y - r * 1.15f, c.x, c.y - r * 0.4f)
                cubicTo(c.x + r * 0.95f, c.y - r * 1.15f, c.x + r * 1.6f, c.y - r * 0.1f, c.x, c.y + r * 0.95f)
                close()
            }
            drawPath(heart, Color.White)
            drawPath(heart, th.base.copy(alpha = 0.25f), style = Stroke(width = 1.dp.toPx()))
        }
        KnobStyle.ORBIT -> {
            // A small white core with a ring, and a bright dot circling it.
            haloAt(0.5f)
            drawCircle(Color.White, r * 0.5f, c)
            drawCircle(Color.White.copy(alpha = 0.7f), r * 1.1f, c, style = Stroke(width = 1.2.dp.toPx()))
            val a = t * 2.4f
            drawCircle(Color.White, r * 0.2f, Offset(c.x + kotlin.math.cos(a) * r * 1.1f, c.y + kotlin.math.sin(a) * r * 1.1f))
        }
        KnobStyle.MOON -> {
            haloAt(0.6f)
            val full = androidx.compose.ui.graphics.Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(Offset(c.x - r * 1.05f, c.y - r * 1.05f), Size(r * 2.1f, r * 2.1f)))
            }
            val bite = androidx.compose.ui.graphics.Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(Offset(c.x - r * 0.45f, c.y - r * 1.2f), Size(r * 2f, r * 2f)))
            }
            val moon = androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, full, bite)
            drawPath(moon, Color.White)
            drawPath(moon, th.base.copy(alpha = 0.25f), style = Stroke(width = 1.dp.toPx()))
        }
        KnobStyle.FLOWER -> {
            haloAt(0.5f)
            for (i in 0 until 5) {
                val a = Math.toRadians(-90.0 + i * 72.0)
                drawCircle(Color.White, r * 0.52f, Offset(c.x + (kotlin.math.cos(a) * r * 0.72f).toFloat(), c.y + (kotlin.math.sin(a) * r * 0.72f).toFloat()))
            }
            drawCircle(th.glow, r * 0.4f, c)
        }
        KnobStyle.NOTE -> {
            haloAt(0.55f)
            val head = Offset(c.x - r * 0.35f, c.y + r * 0.6f)
            drawCircle(Color.White, r * 0.55f, head)
            val stemX = head.x + r * 0.5f
            drawRect(Color.White, Offset(stemX - r * 0.1f, c.y - r * 1.05f), Size(r * 0.2f, r * 1.65f))
            val flag = androidx.compose.ui.graphics.Path().apply {
                moveTo(stemX + r * 0.1f, c.y - r * 1.05f)
                cubicTo(stemX + r * 0.9f, c.y - r * 0.8f, stemX + r * 1.0f, c.y - r * 0.2f, stemX + r * 0.55f, c.y + r * 0.05f)
                cubicTo(stemX + r * 0.8f, c.y - r * 0.4f, stemX + r * 0.5f, c.y - r * 0.6f, stemX + r * 0.1f, c.y - r * 0.55f)
                close()
            }
            drawPath(flag, Color.White)
        }
        KnobStyle.PILL -> {
            haloAt(0.5f)
            val tl = Offset(c.x - r * 0.5f, c.y - halfH)
            val sz = Size(r, halfH * 2f)
            drawRoundRect(Color.White, tl, sz, CornerRadius(r * 0.5f))
            drawRoundRect(th.base.copy(alpha = 0.25f), tl, sz, CornerRadius(r * 0.5f), style = Stroke(width = 1.dp.toPx()))
        }
    }
}
