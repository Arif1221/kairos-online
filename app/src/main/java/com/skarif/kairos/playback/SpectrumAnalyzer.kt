package com.skarif.kairos.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Turns a stream of mono samples into [BANDS] loudness bands (0..1, log-spaced in pitch), plus a bass
 * level and a beat "pulse". Pure Kotlin with no Android types, so it is unit-tested on the JVM.
 *
 * Every [HOP] samples it runs a 1024-point FFT over the latest window; [push] returns true when a new
 * frame is ready in [bands], [bass], [pulse] and [loud].
 */
class SpectrumAnalyzer {
    val bands = FloatArray(BANDS)
    var bass = 0f; private set
    var pulse = 0f; private set
    var loud = 0f; private set

    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2.0 * PI * it / (N - 1))).toFloat() }
    private val cosT = FloatArray(N / 2) { cos(2.0 * PI * it / N).toFloat() }
    private val sinT = FloatArray(N / 2) { (-sin(2.0 * PI * it / N)).toFloat() }
    private val rev = IntArray(N).also { r ->
        val bits = Integer.numberOfTrailingZeros(N)
        for (i in 0 until N) r[i] = Integer.reverse(i) ushr (32 - bits)
    }
    private val buf = FloatArray(N)
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private var filled = 0
    private var sinceHop = 0
    private var lo = IntArray(BANDS) { 1 }
    private var hi = IntArray(BANDS) { 1 }
    private var slowBass = 0f

    /** Call when the sample rate is known or changes. Clears all state. */
    fun configure(sampleRate: Int) {
        val sr = sampleRate.coerceAtLeast(8000)
        val binHz = sr.toFloat() / N
        val fMin = 45f
        val fMax = min(14000f, sr * 0.45f)
        for (k in 0 until BANDS) {
            val f0 = fMin * (fMax / fMin).pow(k.toFloat() / BANDS)
            val f1 = fMin * (fMax / fMin).pow((k + 1).toFloat() / BANDS)
            val a = (f0 / binHz).toInt().coerceIn(1, N / 2 - 1)
            val b = ((f1 / binHz).toInt() - 1).coerceIn(a, N / 2 - 1)
            lo[k] = a; hi[k] = b
        }
        reset()
    }

    fun reset() {
        filled = 0; sinceHop = 0
        bands.fill(0f); bass = 0f; pulse = 0f; loud = 0f; slowBass = 0f
    }

    /** Adds one mono sample (-1..1). True when a fresh frame has just been computed. */
    fun push(sample: Float): Boolean {
        buf[filled++] = sample
        sinceHop++
        if (filled < N || sinceHop < HOP) return false
        sinceHop = 0
        compute()
        // Slide the window: keep the newest N - HOP samples.
        System.arraycopy(buf, HOP, buf, 0, N - HOP)
        filled = N - HOP
        return true
    }

    private fun compute() {
        for (i in 0 until N) { val s = rev[i]; re[i] = buf[s] * window[s]; im[i] = 0f }
        var size = 2
        while (size <= N) {
            val half = size / 2
            val step = N / size
            var start = 0
            while (start < N) {
                var k = 0
                for (j in start until start + half) {
                    val wr = cosT[k]; val wi = sinT[k]
                    val xr = re[j + half] * wr - im[j + half] * wi
                    val xi = re[j + half] * wi + im[j + half] * wr
                    re[j + half] = re[j] - xr; im[j + half] = im[j] - xi
                    re[j] += xr; im[j] += xi
                    k += step
                }
                start += size
            }
            size *= 2
        }
        var sum = 0f
        for (k in 0 until BANDS) {
            var m = 0f
            for (b in lo[k]..hi[k]) m = max(m, re[b] * re[b] + im[b] * im[b])
            val amp = sqrt(m) / (N / 4f) // a full-scale sine reads about 1.0
            val db = 20f * log10(amp + 1e-9f) + TILT_DB * k / (BANDS - 1)
            val v = ((db + FLOOR_DB) / RANGE_DB).coerceIn(0f, 1f)
            val cur = bands[k]
            bands[k] = if (v > cur) cur + (v - cur) * ATTACK else cur + (v - cur) * RELEASE
            sum += bands[k]
        }
        loud = sum / BANDS
        bass = (bands[0] + bands[1] + bands[2]) / 3f
        slowBass += (bass - slowBass) * 0.02f
        val onset = ((bass - slowBass - 0.03f) * 3.5f).coerceIn(0f, 1f)
        pulse = max(onset, pulse * 0.9f)
    }

    companion object {
        const val BANDS = 20
        const val N = 1024
        const val HOP = 512
        private const val FLOOR_DB = 62f
        private const val RANGE_DB = 56f
        private const val TILT_DB = 10f
        private const val ATTACK = 0.7f
        private const val RELEASE = 0.18f
    }
}
