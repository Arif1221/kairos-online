package com.skarif.kairos.playback

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class EffectsTest {
    private val rate = 48000
    @After fun resetParams() { KairosDsp.params = DspParams() }

    /** Interleaved stereo, [l] and [r] amplitude of a [hz] sine, one second. */
    private fun tone(hz: Double, l: Double, r: Double) = FloatArray(rate * 2) { i ->
        val v = sin(2 * PI * hz * (i / 2) / rate); (if (i % 2 == 0) l * v else r * v).toFloat()
    }

    private fun run(p: DspParams, x: FloatArray): FloatArray { KairosDsp.params = p; KairosDsp(rate, 2).process(x, rate); return x }

    /** Level in dB of [hz] in channel [ch] over the second half (after things settle). */
    private fun levelAt(x: FloatArray, ch: Int, hz: Double): Double {
        var re = 0.0; var im = 0.0; var n = 0
        for (f in rate / 2 until rate) { val v = x[f * 2 + ch]; re += v * cos(2 * PI * hz * f / rate); im += v * sin(2 * PI * hz * f / rate); n++ }
        return 20 * log10(2 * sqrt(re * re + im * im) / n + 1e-12)
    }

    @Test fun bassEnhancerAddsTheOvertonesOfDeepBass() {
        val off = run(DspParams(), tone(50.0, 0.2, 0.2))
        val on = run(DspParams(enhance = 10), tone(50.0, 0.2, 0.2))
        assertTrue("100 Hz should appear", levelAt(on, 0, 100.0) > levelAt(off, 0, 100.0) + 20)
        assertTrue("150 Hz should appear", levelAt(on, 0, 150.0) > levelAt(off, 0, 150.0) + 20)
    }

    @Test fun loudnessLiftsQuietMusicMoreThanLoud() {
        fun gain(amp: Double) = levelAt(run(DspParams(loudness = 10), tone(1000.0, amp, amp)), 0, 1000.0) - 20 * log10(amp)
        val quiet = gain(0.03); val loud = gain(0.5)
        assertTrue("quiet lifted: $quiet", quiet > 4)
        assertTrue("quiet $quiet should rise more than loud $loud", quiet > loud + 4)
    }

    @Test fun crossfeedSendsSomeOfOneSideToTheOtherAndKeepsTheCentre() {
        val hard = run(DspParams(crossfeed = 2), tone(200.0, 0.3, 0.0))
        val bleed = levelAt(hard, 1, 200.0) - levelAt(hard, 0, 200.0)
        assertTrue("right should hear left, quieter: $bleed dB", bleed in -15.0..-3.0)
        val centre = run(DspParams(crossfeed = 2), tone(100.0, 0.3, 0.3))
        assertEquals(20 * log10(0.3), levelAt(centre, 0, 100.0), 0.7)
    }

    @Test fun widthZeroIsMonoAndBalanceTurnsASideDown() {
        val mono = run(DspParams(width = 0), tone(500.0, 0.4, 0.0))
        for (f in rate / 2 until rate) assertEquals(mono[f * 2], mono[f * 2 + 1], 1e-5f)
        val right = run(DspParams(balance = 10), tone(500.0, 0.3, 0.3))
        assertTrue((rate / 2 until rate).all { abs(right[it * 2]) < 1e-4f })
        assertEquals(20 * log10(0.3), levelAt(right, 1, 500.0), 0.3)
    }

    @Test fun tonesTakeTheHighsAndBitPerfectTakesNone() {
        for (t in SongTone.entries - SongTone.NORMAL) {
            val p = DspParams(tone = t.ordinal)
            // A room rings differently at each pitch and in each ear, so look at the middle as a whole.
            val middle = listOf(150.0, 220.0, 300.0, 400.0).flatMap { hz -> run(p, tone(hz, 0.3, 0.3)).let { listOf(levelAt(it, 0, hz), levelAt(it, 1, hz)) } }.average()
            assertEquals("$t keeps the middle", 20 * log10(0.3), middle, 3.0)
            assertTrue("$t is dull", levelAt(run(p, tone(9000.0, 0.3, 0.3)), 0, 9000.0) < 20 * log10(0.3) - when (t) { SongTone.WARM -> 6; SongTone.RADIO -> 9; else -> 14 })
            val x = tone(300.0, 0.5, 0.2)
            val y = run(p.copy(bypass = true), x.copyOf())
            val lag = KairosDsp(rate, 2).latency * 2
            for (i in 0 until x.size - lag) assertEquals(x[i], y[i + lag], 0f)
        }
    }

    @Test fun switchingTonesNeverClicks() {
        val dsp = KairosDsp(rate, 2)
        val x = tone(200.0, 0.4, 0.4).let { it + it }
        val out = FloatArray(x.size)
        val part = rate * 2 / 8 * 2
        for (k in 0 until 8) {
            KairosDsp.params = DspParams(tone = listOf(0, 1, 2, 3, 4, 5, 0, 1)[k], reverb = listOf(0, 5, 8, 8, 2, 7, 0, 7)[k])
            val b = x.copyOfRange(k * part, (k + 1) * part); dsp.process(b, part / 2); b.copyInto(out, k * part)
        }
        assertTrue((2 until rate * 2 - 4).maxOf { abs(out[it * 2] - out[it * 2 - 2]) } < 0.03f)
    }

    @Test fun everythingOffIsExact() {
        val x = tone(300.0, 0.5, 0.2)
        val y = run(DspParams(), x.copyOf())
        val lag = KairosDsp(rate, 2).latency * 2
        for (i in 0 until x.size - lag) assertEquals(x[i], y[i + lag], 0f)
    }

    @Test fun softerVocalsTurnsTheMiddleDownAndKeepsBassAirAndSides() {
        val p = DspParams(vocals = true)
        fun centre(hz: Double) = levelAt(run(p, tone(hz, 0.3, 0.3)), 0, hz) - 20 * log10(0.3)
        assertTrue("a voice at 1 kHz: ${centre(1000.0)}", centre(1000.0) < -12)
        assertTrue("bass at 60 Hz: ${centre(60.0)}", centre(60.0) > -2.5)
        assertTrue("air at 14 kHz: ${centre(14000.0)}", centre(14000.0) > -2.5)
        assertEquals("what is only on the sides stays", 20 * log10(0.3), levelAt(run(p, tone(1000.0, 0.3, -0.3)), 0, 1000.0), 0.1)
    }

    @Test fun evenLoudnessBringsQuietAndLoudSongsTogetherAndRestsWhenOff() {
        KairosDsp.params = DspParams(even = true)
        /** The level after eight seconds of a steady song at [amp]. */
        fun after(amp: Double): Double { val d = KairosDsp(rate, 2); var x = FloatArray(0); repeat(8) { x = tone(1000.0, amp, amp); d.process(x, rate) }; return levelAt(x, 0, 1000.0) }
        val quiet = after(0.12); val loud = after(0.8)
        assertTrue("they were 16 dB apart, now $quiet and $loud", loud - quiet < 1.5)
        // Near silence is not pumped up.
        assertEquals(20 * log10(0.001), after(0.001), 0.3)
        KairosDsp.params = DspParams()
        val x = tone(1000.0, 0.3, 0.3); val was = x.copyOf()
        val d = KairosDsp(rate, 2); assertTrue(d.idle); d.process(x, rate)
        assertEquals(20 * log10(0.3), levelAt(x, 0, 1000.0), 0.01); assertEquals(was.size, x.size)
    }

    @Test fun theKeyGoesByHalfSteps() {
        for (n in -KEY_MOST..KEY_MOST) assertEquals(n, keyOf(pitchOf(n)))
        assertEquals(1f, pitchOf(0), 0f)
    }
}
