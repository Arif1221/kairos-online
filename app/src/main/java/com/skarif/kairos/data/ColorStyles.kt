package com.skarif.kairos.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * How the accent colour is treated after it has been picked (from the cover, a swatch or the system).
 * [NATURAL] leaves it as it is; the others push saturation, so one cover can look bold, calm or grey.
 */
enum class ColorStyle(val label: String, val blurb: String) {
    NATURAL("Natural", "The colour as it is"),
    VIVID("Vivid", "Stronger, more saturated"),
    SOFT("Soft", "Paler and calmer"),
    MONO("Mono", "Almost grey, no colour"),
    DEEP("Deep", "Darker and richer, with more contrast"),
    EXPRESSIVE("Expressive", "The hue turned a little, for a livelier neighbour"),
    WARM("Warm", "Pulled towards amber and coral"),
    COOL("Cool", "Pulled towards blue and teal"),
}

/** Pure colour maths (no Android classes), so it is tested. Colours are ARGB ints. */
object ColorStyles {
    fun apply(argb: Int, style: ColorStyle, dark: Boolean): Int {
        if (style == ColorStyle.NATURAL) return argb
        val hsl = toHsl(argb)
        var h = hsl[0]; var s = hsl[1]; var l = hsl[2]
        when (style) {
            ColorStyle.VIVID -> { s = (s * 1.35f).coerceIn(0.62f, 1f) }
            ColorStyle.SOFT -> { s *= 0.55f; l = if (dark) (l + 0.07f).coerceAtMost(0.78f) else (l + 0.06f).coerceAtMost(0.66f) }
            ColorStyle.MONO -> { s = 0.04f; l = if (dark) l.coerceIn(0.62f, 0.78f) else l.coerceIn(0.28f, 0.40f); h = 0f }
            ColorStyle.DEEP -> { s = (s * 1.15f).coerceIn(0.5f, 1f); l = if (dark) l.coerceIn(0.52f, 0.64f) else l.coerceAtMost(0.38f) }
            ColorStyle.EXPRESSIVE -> { h = (h + EXPRESSIVE_TURN) % 360f; s = (s * 1.1f).coerceIn(0.45f, 1f) }
            ColorStyle.WARM -> h = pullHue(h, WARM_HUE, PULL)
            ColorStyle.COOL -> h = pullHue(h, COOL_HUE, PULL)
            ColorStyle.NATURAL -> {}
        }
        return fromHsl(h, s, l, argb ushr 24)
    }

    private const val EXPRESSIVE_TURN = 38f
    private const val WARM_HUE = 25f
    private const val COOL_HUE = 205f
    /** How far Warm and Cool pull a hue towards their target: 0 = not at all, 1 = all the way. */
    private const val PULL = 0.45f

    /** [h] moved [amount] of the way to [target] along the shorter way round the colour wheel (grey stays grey: it has no hue to move). */
    fun pullHue(h: Float, target: Float, amount: Float): Float {
        var d = (target - h) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return ((h + d * amount) % 360f + 360f) % 360f
    }

    /** Hue 0..360, saturation 0..1, lightness 0..1. */
    fun toHsl(argb: Int): FloatArray {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        val l = (mx + mn) / 2f
        val d = mx - mn
        if (d == 0f) return floatArrayOf(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f))
        val h = when (mx) {
            r -> ((g - b) / d) % 6f
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        } * 60f
        return floatArrayOf(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l)
    }

    fun fromHsl(h: Float, s: Float, l: Float, alpha: Int = 255): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when ((h / 60f).toInt().coerceIn(0, 5)) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (alpha shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}

/** Is this the start of a font file Android can load? TrueType, OpenType, TrueType Collection. WOFF and the rest are not. */
object FontFile {
    const val MAX_BYTES = 20L * 1024 * 1024

    fun looksLikeFont(header: ByteArray): Boolean {
        if (header.size < 4) return false
        fun at(vararg b: Int) = b.indices.all { header[it].toInt() and 0xFF == b[it] }
        return at(0x00, 0x01, 0x00, 0x00) || // TrueType
            at('O'.code, 'T'.code, 'T'.code, 'O'.code) || // OpenType (CFF)
            at('t'.code, 't'.code, 'c'.code, 'f'.code) || // collection
            at('t'.code, 'r'.code, 'u'.code, 'e'.code)    // old Apple TrueType
    }
}
