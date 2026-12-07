package com.skarif.kairos.ui.components

import kotlin.math.PI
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

    /**
     * Frosted: a fixed fine frost (small random light and dark specks, the same for every cover) over
     * the picture. Stretched over the screen it reads as the texture of matte glass.
     */
    fun frosted(px: IntArray, side: Int, amount: Int = 9): IntArray {
        val rnd = java.util.Random(11)
        return IntArray(px.size) { i ->
            val d = rnd.nextInt(2 * amount + 1) - amount
            val p = px[i]
            (p and 0xFF000000.toInt()) or
                (ch((p shr 16) and 255, d) shl 16) or (ch((p shr 8) and 255, d) shl 8) or ch(p and 255, d)
        }
    }

    /**
     * Soft, the default: [px] blended a third of the way into [wide] (a far heavier blur of the same
     * picture, so colour pools spill softly past their shapes), a gentle glow of [wide] screened on
     * top, then a light S-curve for depth. Calm and luminous rather than murky.
     */
    fun soft(px: IntArray, wide: IntArray, glow: Float = 0.2f): IntArray = IntArray(px.size) { i ->
        val p = px[i]
        val q = wide[i]
        fun c(sh: Int): Int {
            val a = ((p shr sh) and 255) / 255f
            val b = ((q shr sh) and 255) / 255f
            val m = a + (b - a) * 0.35f
            val lit = 1f - (1f - m) * (1f - b * glow) // screen: light adds, never darkens
            // S-curve around the middle: a touch more depth without crushing anything.
            val sCurve = lit + 0.18f * (lit - 0.5f) * (1f - kotlin.math.abs(2f * lit - 1f))
            return (sCurve * 255f).toInt().coerceIn(0, 255)
        }
        (p and 0xFF000000.toInt()) or (c(16) shl 16) or (c(8) shl 8) or c(0)
    }

    private fun ch(v: Int, d: Int) = (v + d).coerceIn(0, 255)

    private fun scale(p: Int, k: Float): Int {
        fun c(v: Int) = (v * k).toInt().coerceIn(0, 255)
        return (p and 0xFF000000.toInt()) or (c((p shr 16) and 255) shl 16) or (c((p shr 8) and 255) shl 8) or c(p and 255)
    }

    private fun curve(p: Int, gamma: Float, gain: Float): Int {
        fun c(v: Int) = (255f * ((v / 255f).pow(gamma) * gain)).toInt().coerceIn(0, 255)
        return (p and 0xFF000000.toInt()) or (c((p shr 16) and 255) shl 16) or (c((p shr 8) and 255) shl 8) or c(p and 255)
    }
}
