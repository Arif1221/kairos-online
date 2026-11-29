package com.skarif.kairos.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpectrumAnalyzerTest {
    private val sr = 44100

    private fun run(a: SpectrumAnalyzer, seconds: Double, sample: (Int) -> Float): Int {
        var frames = 0
        for (i in 0 until (seconds * sr).toInt()) if (a.push(sample(i))) frames++
        return frames
    }

    private fun sine(hz: Double, amp: Float = 0.5f): (Int) -> Float = { i -> amp * sin(2.0 * PI * hz * i / sr).toFloat() }

    @Test fun aToneLightsTheBandThatHoldsItAndMuchLessElsewhere() {
        val a = SpectrumAnalyzer().apply { configure(sr) }
        run(a, 0.5, sine(1000.0))
        val peak = a.bands.indices.maxByOrNull { a.bands[it] }!!
        // Band k covers 45 Hz * (ratio)^(k/BANDS): 1 kHz must sit in the middle of the range, not at an end.
        assertTrue("peak band $peak", peak in 6..14)
        assertTrue(a.bands[peak] > 0.5f)
        assertTrue(a.bands[0] < 0.1f && a.bands[SpectrumAnalyzer.BANDS - 1] < 0.1f)
    }

    @Test fun lowAndHighTonesLandOnOppositeSides() {
        val low = SpectrumAnalyzer().apply { configure(sr) }.also { run(it, 0.5, sine(80.0)) }
        val high = SpectrumAnalyzer().apply { configure(sr) }.also { run(it, 0.5, sine(9000.0)) }
        val lowPeak = low.bands.indices.maxByOrNull { low.bands[it] }!!
        val highPeak = high.bands.indices.maxByOrNull { high.bands[it] }!!
        assertTrue("low $lowPeak high $highPeak", lowPeak < 5 && highPeak > 14)
    }

    @Test fun silenceStaysAtZero() {
        val a = SpectrumAnalyzer().apply { configure(sr) }
        run(a, 0.3) { 0f }
        assertTrue(a.bands.all { it == 0f })
        assertEquals(0f, a.loud, 0f)
        assertEquals(0f, a.pulse, 0f)
    }

    @Test fun aFrameArrivesEveryHopOnceTheWindowIsFull() {
        val a = SpectrumAnalyzer().apply { configure(sr) }
        val frames = run(a, 1.0, sine(440.0))
        val expected = (sr - SpectrumAnalyzer.N) / SpectrumAnalyzer.HOP + 1
        assertEquals(expected, frames)
    }

    @Test fun aSuddenBassHitMakesAPulseThatThenFades() {
        val a = SpectrumAnalyzer().apply { configure(sr) }
        run(a, 1.0) { 0f }
        run(a, 0.1, sine(60.0, 0.8f))
        val hit = a.pulse
        assertTrue("pulse $hit", hit > 0.3f)
        run(a, 0.6) { 0f }
        assertTrue(a.pulse < hit * 0.2f)
    }

    @Test fun anEvenlyLoudBassDoesNotKeepPulsing() {
        val a = SpectrumAnalyzer().apply { configure(sr) }
        run(a, 4.0, sine(60.0, 0.5f))
        assertTrue("pulse ${a.pulse}", a.pulse < 0.15f)
    }

    @Test fun levelsReportNoAudioWhenNothingWasPushedAndRealAudioWhenFresh() {
        AudioLevels.clear()
        assertEquals(-1f, AudioLevels.beat(0L), 0f)
        val a = SpectrumAnalyzer().apply { configure(sr) }
        run(a, 0.2, sine(60.0, 0.8f))
        val t0 = 10_000_000_000L
        AudioLevels.push(a, t0)
        assertTrue(AudioLevels.beat(t0 + 200_000_000L) >= 0f)        // fresh, past the sync delay
        assertEquals(-1f, AudioLevels.beat(t0 + 900_000_000L), 0f)   // stale after pause
        val out = FloatArray(AudioLevels.BANDS)
        assertTrue(AudioLevels.readBands(out, t0 + 200_000_000L))
        AudioLevels.clear()
    }
}
