package com.skarif.kairos.playback

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A look-ahead peak limiter, stereo-linked. The audio is held back 5 ms; in that time the limiter sees a
 * peak coming and eases the level down to exactly what the peak needs, reaching it as the peak arrives,
 * then lets go over ~400 ms: any faster and it follows the waves of the bass, which is heard as distortion. No peak passes the ceiling, and the level never jumps, so it can work hard
 * (a big bass boost on a loud master) without the crackle an instant limiter makes.
 *
 * How: each frame's needed gain goes through a sliding minimum over the look-ahead (so a peak is known
 * about early), a release that only lets the gain rise slowly, and a moving average as long as the
 * look-ahead (so the gain glides down in a straight line). Every value the average takes in is already
 * low enough for the peak, so the average is too.
 */
class Limiter(rate: Int, private val channels: Int) {
    /** Frames the audio comes out late. */
    val latency = max(1, (0.005 * rate).roundToInt())
    private val delay = FloatArray(latency * channels)
    private var dPos = 0

    // Sliding minimum over the last latency + 1 frames: a queue of (gain, frame) with rising gains.
    private val qV = DoubleArray(latency + 2)
    private val qT = LongArray(latency + 2)
    private var qHead = 0
    private var qSize = 0
    private var t = 0L

    private var env = 1.0
    private val release = 1 - exp(-1.0 / (0.4 * rate))
    private val box = DoubleArray(latency) { 1.0 }
    private var boxPos = 0
    private var boxSum = latency.toDouble()

    /** True if the last [process] lowered the level anywhere. */
    var acted = false
        private set

    fun reset() {
        delay.fill(0f); dPos = 0
        qSize = 0; qHead = 0; t = 0
        env = 1.0
        box.fill(1.0); boxPos = 0; boxSum = latency.toDouble()
    }

    /** Limits interleaved frames in place; they come out [latency] frames late. */
    fun process(x: FloatArray, from: Int, n: Int) {
        val ch = channels
        val cap = qV.size
        var lowered = false
        for (s in 0 until n) {
            val base = (from + s) * ch
            var peak = 0f
            for (k in 0 until ch) peak = max(peak, abs(x[base + k]))
            val need = if (peak > CEILING) CEILING / peak else 1.0

            // Push, keeping the queue's gains rising; drop what has slid out of the window.
            while (qSize > 0 && qV[(qHead + qSize - 1) % cap] >= need) qSize--
            val at = (qHead + qSize) % cap
            qV[at] = need; qT[at] = t; qSize++
            while (qT[qHead] < t - latency) { qHead = (qHead + 1) % cap; qSize-- }
            val held = qV[qHead]
            t++

            env = if (held < env) held else env + (held - env) * release
            boxSum += env - box[boxPos]
            box[boxPos] = env
            boxPos++
            if (boxPos == latency) { boxPos = 0; boxSum = box.sum() } // no drift from adding and taking away
            val g = boxSum / latency

            // Out goes the frame from [latency] frames ago; in goes this one.
            val gf = if (g > 0.999999) 1f else { lowered = true; g.toFloat() }
            for (k in 0 until ch) {
                val d = dPos + k
                val old = delay[d]
                delay[d] = x[base + k]
                x[base + k] = old * gf
            }
            dPos += ch
            if (dPos == delay.size) dPos = 0
        }
        acted = lowered
    }

    companion object {
        const val CEILING = 0.977 // -0.2 dBFS
    }
}
