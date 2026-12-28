package com.skarif.kairos.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A room reverb: early reflections, then an 8-line feedback delay network for the tail.
 *
 * - Pre-delay and early reflections give the room its size and the listener a place in it.
 * - The input is band-limited (no boomy bass, no fizzy top) and smeared by four all-passes, so the
 *   tail starts dense instead of as a train of echoes.
 * - Eight delay lines mixed by a Hadamard matrix; each line loses level so the tail falls 60 dB in the
 *   room's decay time, and loses highs faster (air and walls absorb them), so it darkens as it fades.
 * - The lines' lengths drift slowly, which breaks up the metallic ringing a fixed network has.
 * - Each room is levelled so the same Amount sounds about as wet in a small room as in a large hall.
 */
class Reverb(private val rate: Int) {
    /**
     * Size (1 = a hall), decay seconds, highs' share of the decay, the gap before the first reflection in ms,
     * early reflections' level, how bright the room is (Hz above which the input is rolled off), and how much
     * of the smeared input is heard at once (a plate has no walls, just instant density).
     */
    private class Room(
        val size: Double, val decay: Double, val hf: Double, val preMs: Double, val early: Double,
        val brightHz: Double, val dense: Double,
    )

    private val maxLen = (rate * 0.25).toInt() + 64
    private val lines = Array(N) { FloatArray(maxLen) }
    private val len = IntArray(N)
    private val gain = DoubleArray(N)
    private val damp = DoubleArray(N)
    private val lp = DoubleArray(N)
    private var pos = 0
    private val mix = DoubleArray(N)
    private val drift = DoubleArray(N)
    private val driftStep = DoubleArray(N)

    private val preBuf = Array(2) { FloatArray((rate * 0.25).toInt() + 64) }
    private var prePos = 0
    private var preLen = 0
    private val erL = IntArray(ER.size); private val erR = IntArray(ER.size)

    private val apBuf = Array(4) { FloatArray((rate * 0.03).toInt() + 8) }
    private val apLen = IntArray(4)
    private val apPos = IntArray(4)

    private var hpL = 0.0; private var hpR = 0.0; private var hpXL = 0.0; private var hpXR = 0.0
    private var lpL = 0.0; private var lpR = 0.0
    private val hpA = exp(-2 * PI * 140.0 / rate)
    private var lpA = 0.0

    private var lfo = 0.0
    private val lfoStep = 2 * PI * 0.6 / rate
    private val depth = 0.0006 * rate

    private var room = 0
    /** The room to be in once this one has faded out. */
    private var next = 0
    private var nextWet = 0.0
    private var level = 0.0
    private var earlyLevel = 0.0
    private var dense = 0.0
    private var wet = 0.0; private var wetTarget = 0.0
    private var dry = 1.0; private var dryTarget = 1.0
    private val glide = 1 - exp(-1.0 / (0.03 * rate))

    /** Off and silent: nothing to add. */
    val idle get() = room == 0 && next == 0 && wet == 0.0

    fun clear() {
        lines.forEach { it.fill(0f) }; preBuf.forEach { it.fill(0f) }; apBuf.forEach { it.fill(0f) }
        lp.fill(0.0); drift.fill(0.0); driftStep.fill(0.0); hpL = 0.0; hpR = 0.0; hpXL = 0.0; hpXR = 0.0; lpL = 0.0; lpR = 0.0
    }

    /** [preset] indexes REVERBS (0 = off); [amount] is 1 to 10. */
    fun set(preset: Int, amount: Int) {
        next = if (preset in 1..ROOMS.size) preset else 0
        val x = amount.coerceIn(1, 10) / 10.0
        // Both step back as the room gets wetter, so the sum seldom reaches the limiter.
        nextWet = 0.9 * x.pow(1.6) * (1 - 0.25 * x)
        dryTarget = if (next == 0) 1.0 else (1 - 0.45 * x) * (1 - 0.25 * x)
        enter()
    }

    /** Goes to [next] when the room before it is silent: its tail cut off would be a click. */
    private fun enter() {
        if (next != 0 && next != room && wet == 0.0) { build(ROOMS[next - 1]); clear(); room = next }
        if (next == 0) room = 0
        wetTarget = if (next != 0 && next == room) nextWet else 0.0
    }

    private fun build(r: Room) {
        for (i in 0 until N) {
            len[i] = ((BASE_MS[i] * r.size * rate / 1000).roundToInt() or 1).coerceIn(64, maxLen - 32)
            // Each pass round the loop loses enough to fall 60 dB in the decay time; highs fall faster.
            val g0 = 10.0.pow(-3.0 * len[i] / (r.decay * rate))
            val gPi = 10.0.pow(-3.0 * len[i] / (r.decay * r.hf * rate))
            val k = gPi / g0
            gain[i] = g0
            damp[i] = (1 - k) / (1 + k)
        }
        // Not levelled by decay: a longer room is also a louder one, as in life, and that is much of
        // what tells a hall from a small room under music.
        // Only a tail that stays bright as well (the plate) fills up so much that it has to be turned down.
        level = LATE * minOf(1.0, 1.4 / (r.decay * r.hf))
        earlyLevel = r.early
        dense = r.dense
        lpA = exp(-2 * PI * r.brightHz / rate)
        preLen = (r.preMs * rate / 1000).roundToInt().coerceIn(1, preBuf[0].size / 2)
        // The reflections come after the gap, so a hall is heard as far walls, not just a longer tail.
        for (i in ER.indices) {
            erL[i] = (preLen + ER[i][0] * r.size * rate / 1000).roundToInt().coerceIn(1, preBuf[0].size - 1)
            erR[i] = (preLen + ER[i][1] * r.size * rate / 1000).roundToInt().coerceIn(1, preBuf[0].size - 1)
        }
        for (i in 0 until 4) apLen[i] = (AP_MS[i] * (0.6 + 0.4 * r.size) * rate / 1000).roundToInt().coerceIn(2, apBuf[i].size - 1)
    }

    /** Adds the reverb to interleaved mono or stereo samples in place. */
    fun process(x: FloatArray, from: Int, n: Int, channels: Int) {
        if (room != next) enter()
        if (idle) return
        val o = mix
        val preSize = preBuf[0].size
        // The drift is worked out at the block's ends and glided between them sample by sample: a step
        // per block, however small, would be heard as a faint buzz.
        lfo += lfoStep * n; if (lfo > 2 * PI) lfo -= 2 * PI
        for (i in 0 until N) {
            val next = depth * (1 + sin(lfo + i * 0.785))
            driftStep[i] = (next - drift[i]) / n
        }
        for (s in 0 until n) {
            val at = (from + s) * channels
            val inL = x[at].toDouble()
            val inR = if (channels == 2) x[at + 1].toDouble() else inL

            // Band-limit what goes into the room: a one-pole high-pass, then a one-pole low-pass.
            hpL = hpA * (hpL + inL - hpXL); hpXL = inL
            hpR = hpA * (hpR + inR - hpXR); hpXR = inR
            lpL = hpL + lpA * (lpL - hpL); lpR = hpR + lpA * (lpR - hpR)
            preBuf[0][prePos] = lpL.toFloat(); preBuf[1][prePos] = lpR.toFloat()

            // Early reflections, read behind the write point.
            var eL = 0.0; var eR = 0.0
            for (i in ER.indices) {
                val g = ER_GAIN[i]
                eL += g * preBuf[if (i % 2 == 0) 0 else 1][(prePos - erL[i] + preSize) % preSize]
                eR += g * preBuf[if (i % 2 == 0) 1 else 0][(prePos - erR[i] + preSize) % preSize]
            }
            val pd = (prePos - preLen + preSize) % preSize
            var m = 0.5 * (preBuf[0][pd] + preBuf[1][pd])
            prePos = (prePos + 1) % preSize

            // Diffusion.
            for (i in 0 until 4) {
                val b = apBuf[i]
                val d = b[apPos[i]].toDouble()
                val v = m + AP_G * d
                b[apPos[i]] = v.toFloat()
                m = d - AP_G * v
                apPos[i] = (apPos[i] + 1) % apLen[i]
            }

            // Read the lines, the read point drifting a little on each.
            for (i in 0 until N) {
                drift[i] += driftStep[i]
                val rp = pos - len[i] - drift[i]
                val fl = kotlin.math.floor(rp)
                val fr = rp - fl
                val ri = ((fl.toInt() % maxLen) + maxLen) % maxLen
                val a = lines[i][ri]; val b = lines[i][(ri + 1) % maxLen]
                val v = a + (b - a) * fr
                // Absorption: a one-pole low-pass scaled by the line's loss.
                lp[i] = gain[i] * (1 - damp[i]) * v + damp[i] * lp[i]
                o[i] = lp[i]
            }
            // Fast 8-point Hadamard, scaled to keep the energy.
            hadamard(o)
            for (i in 0 until N) {
                val v = o[i] * H_SCALE + m * IN_SIGN[i]
                lines[i][pos] = if (abs(v) < 1e-20) 0f else v.toFloat()
            }
            pos = (pos + 1) % maxLen

            // The tail for each ear from different mixes of the lines, so left and right differ.
            var tL = 0.0; var tR = 0.0
            for (i in 0 until N) { tL += lp[i] * OUT_L[i]; tR += lp[i] * OUT_R[i] }

            wet += (wetTarget - wet) * glide
            dry += (dryTarget - dry) * glide
            if (wetTarget == 0.0 && wet < 1e-5) wet = 0.0
            val wL = (eL * earlyLevel + tL * level + m * dense) * wet
            val wR = (eR * earlyLevel + tR * level - m * dense) * wet
            if (channels == 2) {
                x[at] = (inL * dry + wL).toFloat()
                x[at + 1] = (inR * dry + wR).toFloat()
            } else {
                x[at] = (inL * dry + 0.5 * (wL + wR)).toFloat()
            }
        }
    }

    private fun hadamard(v: DoubleArray) {
        var h = 1
        while (h < N) {
            var i = 0
            while (i < N) {
                for (j in i until i + h) { val a = v[j]; val b = v[j + h]; v[j] = a + b; v[j + h] = a - b }
                i += h * 2
            }
            h *= 2
        }
    }

    companion object {
        private const val N = 8
        private val H_SCALE = 1 / sqrt(N.toDouble())
        private const val AP_G = 0.62
        /** Tail level, set by ear and by KairosDspTest so the tail and the early reflections sit together. */
        private const val LATE = 2.3
        /** Line lengths at hall size, ms: spread out and not multiples of each other. */
        private val BASE_MS = doubleArrayOf(31.7, 37.9, 41.3, 47.1, 53.3, 59.9, 67.1, 73.7)
        private val AP_MS = doubleArrayOf(4.77, 3.59, 12.73, 9.31)
        private val IN_SIGN = doubleArrayOf(1.0, -1.0, 1.0, -1.0, 1.0, -1.0, 1.0, -1.0).map { it / sqrt(N.toDouble()) }.toDoubleArray()
        private val OUT_L = doubleArrayOf(1.0, 1.0, -1.0, -1.0, 1.0, 1.0, -1.0, -1.0).map { it / sqrt(N.toDouble()) }.toDoubleArray()
        private val OUT_R = doubleArrayOf(1.0, -1.0, -1.0, 1.0, 1.0, -1.0, -1.0, 1.0).map { it / sqrt(N.toDouble()) }.toDoubleArray()
        /** Early reflections at hall size, ms, left and right. */
        private val ER = arrayOf(
            doubleArrayOf(7.1, 8.3), doubleArrayOf(11.9, 13.7), doubleArrayOf(17.3, 19.1),
            doubleArrayOf(23.9, 26.3), doubleArrayOf(31.1, 29.3), doubleArrayOf(41.7, 38.9),
        )
        private val ER_GAIN = doubleArrayOf(0.55, 0.45, 0.38, 0.3, 0.24, 0.18)

        /** In the order of REVERBS after Off. */
        private val ROOMS = listOf(
            // Small room: tight and close, walls right there, bright-ish, gone in under half a second.
            Room(size = 0.3, decay = 0.4, hf = 0.7, preMs = 1.0, early = 0.8, brightHz = 9000.0, dense = 0.15),
            Room(size = 0.5, decay = 0.8, hf = 0.6, preMs = 6.0, early = 0.7, brightHz = 8000.0, dense = 0.1),
            Room(size = 0.75, decay = 1.4, hf = 0.5, preMs = 14.0, early = 0.7, brightHz = 7000.0, dense = 0.05),
            // Halls: a clear gap before far walls, then a long, warm, darkening tail.
            Room(size = 1.0, decay = 2.4, hf = 0.42, preMs = 28.0, early = 0.5, brightHz = 6000.0, dense = 0.0),
            Room(size = 1.35, decay = 4.2, hf = 0.35, preMs = 45.0, early = 0.4, brightHz = 5000.0, dense = 0.0),
            // Plate: no walls, instantly dense, bright and shimmering.
            Room(size = 0.6, decay = 2.6, hf = 0.9, preMs = 0.5, early = 0.0, brightHz = 12000.0, dense = 0.4),
            // Forest: no walls either, only the trunks, which scatter the sound and soon swallow it.
            Room(size = 0.8, decay = 1.3, hf = 0.38, preMs = 9.0, early = 0.0, brightHz = 5500.0, dense = 0.15),
            // Valley: the hills answer late, then a long soft tail.
            Room(size = 2.0, decay = 4.4, hf = 0.3, preMs = 85.0, early = 0.55, brightHz = 4500.0, dense = 0.0),
        )
    }
}
