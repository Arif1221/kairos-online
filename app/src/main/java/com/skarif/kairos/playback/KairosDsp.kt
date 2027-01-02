package com.skarif.kairos.playback

import com.skarif.kairos.data.EQ_BANDS
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** What the engine should do. Swapped in whole from the main thread; the audio thread picks it up between blocks. */
data class DspParams(
    val eqOn: Boolean = false,
    val gains: List<Float> = List(EQ_BANDS) { 0f },
    val preamp: Float = 0f,
    val bass: Float = 0f,
    val treble: Float = 0f,
    /** An index into REVERBS; 0 is off. */
    val reverb: Int = 0,
    val reverbAmount: Int = 6,
    /** Bass enhancer, 0 (off) to 10. */
    val enhance: Int = 0,
    /** Loudness compressor, 0 (off) to 10. */
    val loudness: Int = 0,
    /** Headphone crossfeed: 0 off, 1 light, 2 medium, 3 strong. */
    val crossfeed: Int = 0,
    /** Stereo width 0 (mono) to 20, 10 as recorded. */
    val width: Int = 10,
    /** Balance -10 (left only) to 10 (right only). */
    val balance: Int = 0,
    /** An index into [SongTone]; 0 is the song as it is. */
    val tone: Int = 0,
    /** The singer turned down ([SofterVocals]). */
    val vocals: Boolean = false,
    /** Songs brought to about the same loudness ([EvenLoudness]). */
    val even: Boolean = false,
    /** Bit-perfect: the audio must not be touched. */
    val bypass: Boolean = false,
)

/**
 * Kairos's own sound engine, run on the decoded audio before Android gets it (see [DspAudioSink]),
 * so it sounds the same on every phone and no phone effect can take it over.
 *
 * - Equalizer: ten bell filters, one per octave. Neighbouring bells overlap, so their gains are solved
 *   together ([graphicGains]) and what is played matches the drawn curve at every band.
 * - Tone: true low and high shelves for bass and treble.
 * - Headroom: what the curve boosts comes off the input ([headroom]), so a loud song still fits and the limiter rests.
 * - Before it, softer vocals and even loudness (Effects.kt), which work on the song as it was recorded.
 * - Then the effects (Effects.kt): bass enhancer, loudness compressor, tone, stereo width, crossfeed.
 * - Room reverb ([Reverb]), balance, then a look-ahead limiter ([Limiter]) that catches the peaks a boost pushes up.
 * Filters run in double precision and every change glides over ~20 ms, so dragging the curve never clicks.
 */
class KairosDsp(val rate: Int, val channels: Int) {
    private val nf = EQ_BANDS + 2 // the bells, then the bass and treble shelves
    private val c = Array(nf) { DoubleArray(5) }
    private val z1 = Array(nf) { DoubleArray(channels) }
    private val z2 = Array(nf) { DoubleArray(channels) }
    private val curDb = DoubleArray(nf)
    private val tgtDb = DoubleArray(nf)
    private var curGain = 1.0
    private var tgtGain = 1.0
    private var applied: DspParams? = null
    private val reverb = if (channels <= 2) Reverb(rate) else null
    private val enhancer = BassEnhancer(rate, channels)
    private val compressor = Compressor(rate, channels)
    private val shaper = ToneShaper(rate, channels)
    private val stereo = if (channels == 2) Stereo(rate) else null
    private val crossfeed = if (channels == 2) Crossfeed(rate) else null
    private val vocals = if (channels == 2) SofterVocals(rate) else null
    private val even = EvenLoudness(rate, channels)
    private val limiter = Limiter(rate, channels)
    /** Frames the audio comes out late (the limiter's look-ahead). Always the same, so nothing jumps when settings change. */
    val latency get() = limiter.latency
    private val glide = 1 - exp(-BLOCK / (0.02 * rate))

    init { for (i in 0 until nf) design(i, 0.0) }

    /** True when the engine changes nothing, so the audio can go through as it is. */
    val idle get() = curGain == 1.0 && tgtGain == 1.0 && (0 until nf).all { curDb[it] == 0.0 && tgtDb[it] == 0.0 } && reverb?.idle != false &&
        enhancer.idle && compressor.idle && shaper.idle && stereo?.idle != false && crossfeed?.idle != false &&
        vocals?.idle != false && even.idle

    fun reset() {
        z1.forEach { it.fill(0.0) }; z2.forEach { it.fill(0.0) }
        reverb?.clear()
        enhancer.reset(); compressor.reset(); shaper.reset(); stereo?.reset(); crossfeed?.reset()
        vocals?.reset(); even.reset()
        limiter.reset()
    }

    /**
     * Processes interleaved samples in place, [latency] frames late. Returns false if the samples are
     * only delayed, unchanged in value (so 16-bit audio needs no dither).
     */
    fun process(x: FloatArray, frames: Int): Boolean {
        val p = params
        if (p !== applied) retarget(p)
        var changed = false
        var f = 0
        while (f < frames) {
            val n = min(BLOCK, frames - f)
            if (!idle) {
                changed = true
                vocals?.process(x, f, n)
                even.process(x, f, n)
                val g0 = curGain
                glideStep()
                eq(x, f, n, g0, curGain)
                enhancer.process(x, f, n)
                compressor.process(x, f, n)
                shaper.process(x, f, n)
                stereo?.process(x, f, n)
                crossfeed?.process(x, f, n)
                reverb?.process(x, f, n, channels)
            }
            limiter.process(x, f, n)
            changed = changed || limiter.acted
            f += n
        }
        return changed
    }

    private fun retarget(p: DspParams) {
        applied = p
        val on = p.eqOn && !p.bypass
        val bands = if (on) graphicGains(p.gains.map { it.toDouble() }, rate) else DoubleArray(EQ_BANDS)
        bands.copyInto(tgtDb)
        tgtDb[EQ_BANDS] = if (on) p.bass.toDouble() else 0.0
        tgtDb[EQ_BANDS + 1] = if (on) p.treble.toDouble() else 0.0
        tgtGain = if (on) dbToGain(p.preamp - headroom(tgtDb, rate)) else 1.0
        reverb?.set(if (p.bypass) 0 else p.reverb, p.reverbAmount)
        enhancer.set(if (p.bypass) 0 else p.enhance)
        compressor.set(if (p.bypass) 0 else p.loudness)
        shaper.set(if (p.bypass) 0 else p.tone)
        crossfeed?.set(if (p.bypass) 0 else p.crossfeed)
        vocals?.set(p.vocals && !p.bypass)
        even.set(p.even && !p.bypass)
        if (p.bypass) stereo?.set(10, 0) else stereo?.set(p.width, p.balance)
    }

    private fun glideStep() {
        for (i in 0 until nf) {
            val d = tgtDb[i] - curDb[i]
            if (d == 0.0) continue
            curDb[i] = if (abs(d) < 0.01) tgtDb[i] else curDb[i] + d * glide
            design(i, curDb[i])
        }
        val d = tgtGain - curGain
        if (d != 0.0) curGain = if (abs(d) < 1e-5) tgtGain else curGain + d * glide
    }

    private fun design(i: Int, db: Double) {
        val f = freqOf(i, rate)
        val k = coeffs(kindOf(i), f, db, rate)
        k.copyInto(c[i])
    }

    private fun eq(x: FloatArray, from: Int, n: Int, g0: Double, g1: Double) {
        val ch = channels
        if (g0 != 1.0 || g1 != 1.0) {
            for (s in 0 until n) {
                val g = (g0 + (g1 - g0) * (s + 1) / n).toFloat()
                val base = (from + s) * ch
                for (k in 0 until ch) x[base + k] *= g
            }
        }
        for (i in 0 until nf) {
            if (curDb[i] == 0.0 && tgtDb[i] == 0.0) { z1[i].fill(0.0); z2[i].fill(0.0); continue } // flat: an exact pass
            val k = c[i]
            val b0 = k[0]; val b1 = k[1]; val b2 = k[2]; val a1 = k[3]; val a2 = k[4]
            for (chn in 0 until ch) {
                var s1 = z1[i][chn]; var s2 = z2[i][chn]
                var at = from * ch + chn
                for (s in 0 until n) {
                    val v = x[at].toDouble()
                    val y = b0 * v + s1
                    s1 = b1 * v - a1 * y + s2
                    s2 = b2 * v - a2 * y
                    x[at] = y.toFloat()
                    at += ch
                }
                // Keeps decayed state from turning into denormals, which are slow on some CPUs.
                z1[i][chn] = if (abs(s1) < 1e-25) 0.0 else s1
                z2[i][chn] = if (abs(s2) < 1e-25) 0.0 else s2
            }
        }
    }

    companion object {
        @Volatile var params = DspParams()

        private const val BLOCK = 32
        /** Bandwidth of each bell: wide enough for a smooth curve, narrow enough that the solve stays tame. */
        private const val BELL_Q = 0.9
        private const val MAX_BAND_DB = 24.0
        const val BASS_HZ = 120.0
        const val TREBLE_HZ = 6000.0

        const val BELL = 0
        const val LOW_SHELF = 1
        const val HIGH_SHELF = 2
        const val LOW_PASS = 3
        const val HIGH_PASS = 4

        private fun kindOf(i: Int) = when (i) { EQ_BANDS -> LOW_SHELF; EQ_BANDS + 1 -> HIGH_SHELF; else -> BELL }

        /** 31.25 Hz to 16 kHz by octaves, kept below Nyquist for low sample rates. */
        fun freqOf(i: Int, rate: Int): Double = when (i) {
            EQ_BANDS -> BASS_HZ
            EQ_BANDS + 1 -> min(TREBLE_HZ, 0.4 * rate)
            else -> min(1000.0 * 2.0.pow(i - 5), 0.45 * rate)
        }

        fun dbToGain(db: Double) = 10.0.pow(db / 20)

        /** RBJ cookbook biquad, normalised: b0, b1, b2, a1, a2. */
        fun coeffs(kind: Int, f: Double, db: Double, rate: Int): DoubleArray {
            val a = 10.0.pow(db / 40)
            val w = 2 * PI * f / rate
            val cw = cos(w); val sw = sin(w)
            return when (kind) {
                LOW_PASS, HIGH_PASS -> {
                    val al = sw / sqrt(2.0) // Butterworth, Q = 0.707
                    val a0 = 1 + al
                    val lo = kind == LOW_PASS
                    val b0 = (if (lo) 1 - cw else 1 + cw) / 2
                    doubleArrayOf(b0 / a0, (if (lo) 2 * b0 else -2 * b0) / a0, b0 / a0, -2 * cw / a0, (1 - al) / a0)
                }
                BELL -> {
                    val al = sw / (2 * BELL_Q)
                    val a0 = 1 + al / a
                    doubleArrayOf((1 + al * a) / a0, -2 * cw / a0, (1 - al * a) / a0, -2 * cw / a0, (1 - al / a) / a0)
                }
                else -> {
                    val al = sw / 2 * sqrt(2.0) // shelf slope 1
                    val sa = 2 * sqrt(a) * al
                    if (kind == LOW_SHELF) {
                        val a0 = (a + 1) + (a - 1) * cw + sa
                        doubleArrayOf(
                            a * ((a + 1) - (a - 1) * cw + sa) / a0, 2 * a * ((a - 1) - (a + 1) * cw) / a0, a * ((a + 1) - (a - 1) * cw - sa) / a0,
                            -2 * ((a - 1) + (a + 1) * cw) / a0, ((a + 1) + (a - 1) * cw - sa) / a0,
                        )
                    } else {
                        val a0 = (a + 1) - (a - 1) * cw + sa
                        doubleArrayOf(
                            a * ((a + 1) + (a - 1) * cw + sa) / a0, -2 * a * ((a - 1) + (a + 1) * cw) / a0, a * ((a + 1) + (a - 1) * cw - sa) / a0,
                            2 * ((a - 1) - (a + 1) * cw) / a0, ((a + 1) - (a - 1) * cw - sa) / a0,
                        )
                    }
                }
            }
        }

        /** The filter's level in dB at angular frequency [w]. */
        fun magDb(k: DoubleArray, w: Double): Double {
            val c1 = cos(w); val s1 = sin(w); val c2 = cos(2 * w); val s2 = sin(2 * w)
            val nr = k[0] + k[1] * c1 + k[2] * c2; val ni = -(k[1] * s1 + k[2] * s2)
            val dr = 1 + k[3] * c1 + k[4] * c2; val di = -(k[3] * s1 + k[4] * s2)
            return 10 * log10((nr * nr + ni * ni) / (dr * dr + di * di))
        }

        /** The whole chain's level in dB at [hz], for gains [db] (bells, then the two shelves). */
        fun responseDb(db: DoubleArray, hz: Double, rate: Int): Double {
            val w = 2 * PI * hz / rate
            var sum = 0.0
            for (i in db.indices) if (db[i] != 0.0) sum += magDb(coeffs(kindOf(i), freqOf(i, rate), db[i], rate), w)
            return sum
        }

        /**
         * How many dB to take off so that a loud song still fits after the boosts [db]. All of a boost in the bass and the middle, where
         * songs are full: with a third, as it once was, the limiter worked all the time and was heard as distortion. Less of one in
         * the highs, where there is little: all of it would only make the song quieter.
         */
        fun headroom(db: DoubleArray, rate: Int): Double {
            if (db.all { it == 0.0 }) return 0.0
            val top = min(20000.0, 0.48 * rate)
            var best = 0.0
            for (j in 0..120) {
                val hz = 20.0 * (top / 20.0).pow(j / 120.0)
                best = max(best, responseDb(db, hz, rate) * (1 - 0.6 * (log10(hz / 1000) / log10(8.0)).coerceIn(0.0, 1.0)))
            }
            return best
        }

        /**
         * The bell gains that make the played curve pass through [target] at every band centre. Each
         * bell also lifts its neighbours, so the gains are solved together; a second pass uses every
         * bell's shape at its own gain, since a bell's width changes a little with its gain.
         */
        fun graphicGains(target: List<Double>, rate: Int): DoubleArray {
            if (target.all { it == 0.0 }) return DoubleArray(EQ_BANDS)
            val proto = 12.0
            var g = solveAt(target, rate) { proto }
            g = solveAt(target, rate) { i -> if (abs(g[i]) > 0.1) g[i] else proto }
            return DoubleArray(EQ_BANDS) { g[it].coerceIn(-MAX_BAND_DB, MAX_BAND_DB) }
        }

        private fun solveAt(target: List<Double>, rate: Int, gainOf: (Int) -> Double): DoubleArray {
            val n = EQ_BANDS
            val m = Array(n) { DoubleArray(n + 1) }
            val shapes = Array(n) { i -> coeffs(BELL, freqOf(i, rate), gainOf(i), rate) }
            for (j in 0 until n) {
                val w = 2 * PI * freqOf(j, rate) / rate
                for (i in 0 until n) m[j][i] = magDb(shapes[i], w) / gainOf(i)
                m[j][n] = target[j]
            }
            return gauss(m)
        }

        /** Solves the augmented square system [m] by Gaussian elimination with partial pivoting. */
        private fun gauss(m: Array<DoubleArray>): DoubleArray {
            val n = m.size
            for (col in 0 until n) {
                val piv = (col until n).maxBy { abs(m[it][col]) }
                val t = m[col]; m[col] = m[piv]; m[piv] = t
                for (r in col + 1 until n) {
                    val f = m[r][col] / m[col][col]
                    for (k in col..n) m[r][k] -= f * m[col][k]
                }
            }
            val x = DoubleArray(n)
            for (r in n - 1 downTo 0) {
                var s = m[r][n]
                for (k in r + 1 until n) s -= m[r][k] * x[k]
                x[r] = s / m[r][r]
            }
            return x
        }
    }
}
