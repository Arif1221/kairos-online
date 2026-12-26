package com.skarif.kairos.playback

import com.skarif.kairos.data.BUILTIN_EQ_PRESETS
import com.skarif.kairos.data.EQ_BANDS
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin

class KairosDspTest {
    @After fun resetParams() { KairosDsp.params = DspParams() }

    @Test fun playedCurveMatchesTheDrawnOneAtEveryBand() {
        for (rate in listOf(44100, 48000, 96000)) for ((name, preset) in BUILTIN_EQ_PRESETS) {
            val bands = KairosDsp.graphicGains(preset.map { it.toDouble() }, rate)
            val db = DoubleArray(EQ_BANDS + 2).also { bands.copyInto(it) }
            for (i in 0 until EQ_BANDS) {
                val got = KairosDsp.responseDb(db, KairosDsp.freqOf(i, rate), rate)
                assertEquals("$name @ $rate band $i", preset[i].toDouble(), got, 0.3)
            }
        }
    }

    @Test fun flatSettingsLeaveTheAudioExactlyAsItWas() {
        val dsp = KairosDsp(44100, 2)
        KairosDsp.params = DspParams(eqOn = true)
        val x = FloatArray(2048) { sin(it * 0.05).toFloat() * 0.8f }
        val y = x.copyOf()
        val changed = dsp.process(y, 1024)
        // Only delayed by the limiter's look-ahead, every value exact.
        val lag = dsp.latency * 2
        assertArrayEquals(x.copyOfRange(0, x.size - lag), y.copyOfRange(lag, y.size), 0f)
        assertTrue(dsp.idle)
        assertTrue(!changed)
    }

    @Test fun bigBoostsNeverClip() {
        val rate = 48000
        val dsp = KairosDsp(rate, 2)
        KairosDsp.params = DspParams(eqOn = true, gains = List(EQ_BANDS) { if (it < 4) 12f else 0f }, bass = 10f, treble = 10f)
        val frames = rate // a second, so the glide has settled
        for (hz in listOf(40.0, 100.0, 10000.0)) {
            val x = FloatArray(frames * 2) { i -> (0.99 * sin(2 * PI * hz * (i / 2) / rate)).toFloat() }
            dsp.process(x, frames)
            val peak = x.maxOf { abs(it) }
            assertTrue("$hz Hz peak $peak", peak <= 1f)
            assertTrue("$hz Hz too quiet: $peak", peak > 0.5f) // headroom comes off, but the boost is still heard
        }
    }

    @Test fun boostIsHeardWhereItWasAsked() {
        val rate = 48000
        val dsp = KairosDsp(rate, 1)
        KairosDsp.params = DspParams(eqOn = true, gains = List(EQ_BANDS) { if (it == 5) 9f else 0f })
        fun level(hz: Double): Double {
            dsp.reset()
            val x = FloatArray(rate) { i -> (0.1 * sin(2 * PI * hz * i / rate)).toFloat() }
            dsp.process(x, rate)
            return 20 * log10(x.drop(rate / 2).maxOf { abs(it) } / 0.1)
        }
        // 1 kHz is lifted 9 dB above 125 Hz; the headroom lowers both alike.
        assertEquals(9.0, level(1000.0) - level(125.0), 0.5)
    }

    @Test fun roomsGrowWithSizeAndTheirTailsFade() {
        val rate = 48000
        val energies = (1..com.skarif.kairos.data.REVERBS.lastIndex).map { room ->
            val rv = Reverb(rate)
            rv.set(room, 6)
            val n = rate * 6
            val x = FloatArray(n * 2)
            // Let the wet level glide up on silence, then send an impulse.
            rv.process(x, 0, rate / 2, 2)
            x.fill(0f); for (k in 0 until 480) { val v = sin(2 * PI * 1000 * k / rate).toFloat() * 0.5f; x[rate + 2 * k] = v; x[rate + 2 * k + 1] = v }
            rv.process(x, rate / 2, n - rate / 2, 2)
            var e = 0.0
            for (i in rate + 960 until x.size) e += x[i] * x[i] // after the burst: the room alone
            var lateE = 0.0
            for (i in x.size - rate / 2 until x.size) lateE += x[i] * x[i]
            assertTrue("room $room tail does not fade", lateE < e * 0.02)
            10 * log10(e)
        }
        println("reverb energy by room, dB: " + energies.joinToString { "%.1f".format(it) })
        // Bigger rooms are louder as well as longer, but no room drowns the rest.
        assertTrue("small room should be quieter than the large hall: $energies", energies[0] < energies[4])
        assertTrue("rooms too far apart: $energies", energies.max() - energies.min() < 10.0)
    }

    @Test fun reverbOffAddsNothing() {
        val rv = Reverb(44100)
        rv.set(0, 6)
        val x = FloatArray(1000) { 0.3f }
        rv.process(x, 0, 500, 2)
        assertTrue(x.all { it == 0.3f })
    }

    @Test fun aBassBoostMakesTheBassLouderNotTheRestQuieter() {
        val rate = 48000
        fun level(hz: Double, p: DspParams): Double {
            val dsp = KairosDsp(rate, 1)
            KairosDsp.params = p
            val x = FloatArray(rate) { i -> (0.1 * sin(2 * PI * hz * i / rate)).toFloat() }
            dsp.process(x, rate)
            return 20 * log10(x.drop(rate / 2).maxOf { abs(it) } / 0.1)
        }
        val bass = DspParams(eqOn = true, bass = 9f)
        // 9 dB of bass, a third of it taken off everything: the bass comes up 6 dB, the mids lose 3.
        assertEquals(6.0, level(40.0, bass), 0.7)
        assertEquals(-3.0, level(1000.0, bass), 0.5)
    }

    @Test fun limiterNeverPassesTheCeilingAndNeverJumps() {
        val rate = 48000
        val lim = Limiter(rate, 2)
        // Quiet, then a sudden full-scale-plus burst (a boosted kick), then quiet again.
        val frames = rate
        val x = FloatArray(frames * 2) { i ->
            val f = i / 2
            val amp = if (f in 20000..22000) 1.8 else 0.3
            (amp * sin(2 * PI * 60 * f / rate)).toFloat()
        }
        val src = x.copyOf()
        lim.process(x, 0, frames)
        assertTrue(x.maxOf { abs(it) } <= Limiter.CEILING + 1e-6f)
        // The gain it applied, frame by frame, must glide: no step bigger than the look-ahead allows.
        var last = 1.0; var lastF = lim.latency; var worst = 0.0
        for (f in lim.latency until frames) {
            val inp = src[(f - lim.latency) * 2]
            if (abs(inp) < 0.05f) continue // the ratio means nothing near a zero crossing
            val g = x[f * 2] / inp.toDouble()
            worst = maxOf(worst, abs(g - last) / (f - lastF).coerceAtLeast(1)); last = g; lastF = f
        }
        // 1.8 down to the ceiling is a 0.46 drop; spread over the 144-frame look-ahead that is ~0.003 a frame.
        assertTrue("gain jumped by $worst a frame", worst < 0.005)
    }
}
