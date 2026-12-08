package com.skarif.kairos.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.cos

/**
 * The Blur background's finishes (Settings > Blur > Effect). Each works on the square, already blurred
 * cover as ARGB pixels and is run once per cover off the main thread, so drawing costs nothing extra.
 * Plain IntArray in, IntArray out, so they are tested on the JVM.
 */
internal object BlurEffects {
    /**
     * Fractal (ribbed) glass: the picture cut into [strips] tall flutes. Each flute shows a wider slice
     * of what is behind it squeezed into its width (as a curved glass rib does), lit along its left
     * edge and shaded towards its right.
     */
    fun fractal(px: IntArray, side: Int, strips: Int = 14): IntArray {
        val out = IntArray(px.size)
        val w = side.toFloat() / strips
        for (x in 0 until side) {
            val j = (x / w).toInt().coerceAtMost(strips - 1)
            val u = (x - j * w) / w // 0 at the flute's left edge, 1 at its right
            val sx = ((j + 0.5f) * w + (u - 0.5f) * w * 2.4f).toInt().coerceIn(0, side - 1)
            // A bright rim, a shaded far side.
            val light = 1f + 0.22f * exp(-u * 16f) - 0.26f * u * u
            for (y in 0 until side) out[y * side + x] = scale(px[y * side + sx], light)
        }
        return out
    }

    /**
     * Smoke: the colours pulled into flowing wisps (a smooth warp of the picture), then the darks crushed
     * towards black and the brights kept, for deep, high-contrast smoke. [dark] crushes harder.
     */
    fun smoke(px: IntArray, side: Int, dark: Boolean): IntArray {
        val out = IntArray(px.size)
        val amp = 0.11f * side
        val gamma = if (dark) 1.9f else 1.35f
        val gain = if (dark) 1.55f else 1.2f
        val tau = (2 * PI).toFloat()
        for (y in 0 until side) {
            val fy = y.toFloat() / side
            for (x in 0 until side) {
                val fx = x.toFloat() / side
                val dx = amp * sin(tau * (fy * 1.6f + 0.45f * sin(tau * fx * 1.2f)))
                val dy = amp * cos(tau * (fx * 1.4f + 0.45f * sin(tau * fy * 1.1f)))
                val sx = (x + dx).toInt().coerceIn(0, side - 1)
                val sy = (y + dy).toInt().coerceIn(0, side - 1)
                out[y * side + x] = curve(px[sy * side + sx], gamma, gain)
            }
        }
        return out
    }

    /** A glass surface's heights repeat every this many pixels of the finished picture (wider than a phone shows). */
    private const val TILE = 600

    /**
     * A sheet of glass: the [height] of its surface (a [TILE] square that repeats without a seam), how far a
     * slope [bend]s the view behind it (px), how much it [shade]s it, and how strong a [glint] is on slopes steeper than [from].
     */
    class Glass(val height: FloatArray, val bend: Float, val shade: Float, val glint: Float, val from: Float)

    /** Frosted glass: fine crystal creases. */
    val frostedGlass by lazy {
        val fine = noise(3, 1); val grit = noise(1, 2); val wide = noise(7, 3)
        Glass(FloatArray(TILE * TILE) { -0.75f * abs(fine[it]) + 0.22f * grit[it] - 0.9f * abs(wide[it]) }, 34f, 0.13f, 0.30f, 0.45f)
    }

    /** Textured (hammered) glass: smooth, rounded bumps that break the view into pieces. */
    val texturedGlass by lazy {
        val bumps = noise(5, 21)
        Glass(FloatArray(TILE * TILE) { 4.2f * tanh(0.9f * bumps[it]) }, 40f, 0.11f, 0.40f, 0.75f)
    }

    /** Rain: many fine drops and a few big ones, each a small lens, on lightly misted glass. */
    val rainGlass by lazy {
        val mist = noise(2, 3); val wobble = noise(6, 6)
        val h = FloatArray(TILE * TILE)
        val rnd = java.util.Random(4)
        repeat(2600) {
            val r = 1.8f + 11f * rnd.nextFloat().pow(9)
            val cx = rnd.nextFloat() * TILE
            val cy = rnd.nextFloat() * TILE
            val tall = 1f + 0.3f * rnd.nextFloat() // hanging drops are a little longer than wide
            val reach = (r * 1.8f).toInt() + 2
            for (y in cy.toInt() - reach..cy.toInt() + reach) for (x in cx.toInt() - reach..cx.toInt() + reach) {
                val i = y.mod(TILE) * TILE + x.mod(TILE)
                val d = hypot(x - cx, (y - cy) / tall) / r + 0.07f * wobble[i] // not quite round
                if (d < 1f) h[i] = maxOf(h[i], r * 0.62f * (1f - d * d).pow(0.75f))
            }
        }
        for (i in h.indices) h[i] -= 0.10f * abs(mist[i])
        Glass(h, 52f, 0.17f, 0.75f, 0.62f)
    }

    /** [px] ([side] wide) seen through [glass], as a picture [out] wide: bent by each slope, shaded, and glinting where a slope faces the light above. */
    fun behind(glass: Glass, px: IntArray, side: Int, out: Int): IntArray {
        val h = glass.height
        val k = side.toFloat() / out
        val last = side - 1
        val res = IntArray(out * out)
        for (y in 0 until out) {
            val row = y % TILE * TILE
            val up = (y + TILE - 1) % TILE * TILE
            val down = (y + 1) % TILE * TILE
            for (x in 0 until out) {
                val tx = x % TILE
                val gx = ((h[row + (tx + 1) % TILE] - h[row + (tx + TILE - 1) % TILE]) / 2f).coerceIn(-1.5f, 1.5f)
                val gy = ((h[down + tx] - h[up + tx]) / 2f).coerceIn(-1.5f, 1.5f)
                // The point behind this one, between four source pixels.
                val sx = ((x + gx * glass.bend) * k).coerceIn(0f, last.toFloat())
                val sy = ((y + gy * glass.bend) * k).coerceIn(0f, last.toFloat())
                val x0 = sx.toInt(); val y0 = sy.toInt()
                val x1 = minOf(x0 + 1, last); val y1 = minOf(y0 + 1, last)
                val fx = sx - x0; val fy = sy - y0
                val a = px[y0 * side + x0]; val b = px[y0 * side + x1]
                val c = px[y1 * side + x0]; val d = px[y1 * side + x1]
                val facing = gx * 0.5f + gy * 0.85f
                val shade = 1f + (facing * glass.shade).coerceIn(-0.35f, 0.35f)
                val g = ((facing - glass.from) * 2f).coerceIn(0f, 1f)
                val glint = g * g * glass.glint
                fun ch(sh: Int): Int {
                    val top = ((a shr sh) and 255) * (1f - fx) + ((b shr sh) and 255) * fx
                    val low = ((c shr sh) and 255) * (1f - fx) + ((d shr sh) and 255) * fx
                    val v = ((top + (low - top) * fy) * shade).coerceAtMost(255f)
                    return (v + (255f - v) * glint).toInt()
                }
                res[y * out + x] = (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
            }
        }
        return res
    }

    /** Smooth random bumps about [r] px wide, over one [TILE] that repeats without a seam; typical height 1. */
    private fun noise(r: Int, seed: Long): FloatArray {
        val rnd = java.util.Random(seed)
        var a = FloatArray(TILE * TILE) { rnd.nextFloat() - 0.5f }
        // Each pass averages along the rows and turns the tile, so two passes cover both directions.
        repeat(6) {
            val b = FloatArray(a.size)
            for (y in 0 until TILE) {
                var sum = 0f
                for (x in -r..r) sum += a[y * TILE + x.mod(TILE)]
                for (x in 0 until TILE) {
                    b[x * TILE + y] = sum / (2 * r + 1)
                    sum += a[y * TILE + (x + r + 1) % TILE] - a[y * TILE + (x - r + TILE) % TILE]
                }
            }
            a = b
        }
        val spread = sqrt(a.sumOf { (it * it).toDouble() } / a.size).toFloat()
        return FloatArray(a.size) { a[it] / spread }
    }

    /**
     * Soft: [px] blended a touch into [wide] (a far heavier blur of the same
     * picture, so colour pools spill softly past their shapes), a gentle glow of [wide] screened on
     * top, then a light S-curve for depth. Calm and luminous rather than murky.
     */
    fun soft(px: IntArray, wide: IntArray, glow: Float = 0.2f): IntArray = IntArray(px.size) { i ->
        val p = px[i]
        val q = wide[i]
        fun c(sh: Int): Int {
            val a = ((p shr sh) and 255) / 255f
            val b = ((q shr sh) and 255) / 255f
            val m = a + (b - a) * 0.08f // more melts the shapes into a plain gradient
            val lit = 1f - (1f - m) * (1f - b * glow) // screen: light adds, never darkens
            // S-curve around the middle: a touch more depth without crushing anything.
            val sCurve = lit + 0.18f * (lit - 0.5f) * (1f - kotlin.math.abs(2f * lit - 1f))
            return (sCurve * 255f).toInt().coerceIn(0, 255)
        }
        (p and 0xFF000000.toInt()) or (c(16) shl 16) or (c(8) shl 8) or c(0)
    }

    /**
     * The colour a cover leans to, as how far red, green and blue sit from grey (at most 1 each, vivid pixels
     * counting most). Near zero for a black and white cover, so it is not given a colour it does not have.
     */
    fun cast(px: IntArray): FloatArray {
        val sum = DoubleArray(3)
        var weight = 1e-6
        for (p in px) {
            val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
            val vivid = (maxOf(r, g, b) - minOf(r, g, b)).toDouble()
            val w = vivid * vivid
            sum[0] += r * w; sum[1] += g * w; sum[2] += b * w
            weight += w
        }
        val m = FloatArray(3) { (sum[it] / weight).toFloat() }
        val grey = 0.2126f * m[0] + 0.7152f * m[1] + 0.0722f * m[2]
        val far = m.maxOf { abs(it - grey) }
        return FloatArray(3) { (m[it] - grey) / maxOf(far, 40f) }
    }

    /**
     * Light theme: one pixel raised to a light tone that keeps its own colour, its dark parts taking the
     * cover's [cast]. Mixing in white instead turned dark covers into a milky grey.
     */
    fun light(p: Int, cast: FloatArray): Int {
        val r = ((p shr 16) and 255) / 255f; val g = ((p shr 8) and 255) / 255f; val b = (p and 255) / 255f
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val tone = LIGHT_FROM + (1f - LIGHT_FROM) * luma.pow(0.9f)
        // Colour relative to brightness; the 0.22 keeps the noise in near-black from turning into colour patches.
        val colour = 0.65f * tone * (1.15f - 0.6f * tone) / maxOf(luma, 0.22f)
        val lean = 0.15f * (1f - luma) * (1f - luma)
        fun c(v: Float, k: Int) = ((tone + (v - luma) * colour + cast[k] * lean) * 255f).toInt().coerceIn(0, 255)
        return (p and 0xFF000000.toInt()) or (c(r, 0) shl 16) or (c(g, 1) shl 8) or c(b, 2)
    }

    /** How light black becomes in the light theme. Higher = easier to read on, lower = deeper. */
    private const val LIGHT_FROM = 0.57f

    private fun scale(p: Int, k: Float): Int {
        fun c(v: Int) = (v * k).toInt().coerceIn(0, 255)
        return (p and 0xFF000000.toInt()) or (c((p shr 16) and 255) shl 16) or (c((p shr 8) and 255) shl 8) or c(p and 255)
    }

    private fun curve(p: Int, gamma: Float, gain: Float): Int {
        fun c(v: Int) = (255f * ((v / 255f).pow(gamma) * gain)).toInt().coerceIn(0, 255)
        return (p and 0xFF000000.toInt()) or (c((p shr 16) and 255) shl 16) or (c((p shr 8) and 255) shl 8) or c(p and 255)
    }
}
