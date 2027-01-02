package com.skarif.kairos.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** One biquad with its own state per channel; coefficients from [KairosDsp.coeffs]. */
internal class Biquad(channels: Int) {
    private var k = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0)
    private val z1 = DoubleArray(channels)
    private val z2 = DoubleArray(channels)

    fun set(kind: Int, hz: Double, db: Double, rate: Int) { k = KairosDsp.coeffs(kind, hz, db, rate) }
    fun reset() { z1.fill(0.0); z2.fill(0.0) }

    fun run(v: Double, ch: Int): Double {
        val y = k[0] * v + z1[ch]
        z1[ch] = k[1] * v - k[3] * y + z2[ch]
        z2[ch] = k[2] * v - k[4] * y
        if (abs(z1[ch]) < 1e-25) z1[ch] = 0.0 // no denormals
        if (abs(z2[ch]) < 1e-25) z2[ch] = 0.0
        return y
    }
}

/**
 * Bass you hear even where the speaker can't play it. The deepest bass (below ~100 Hz) is taken out,
 * its 2nd and 3rd harmonics are made from it, kept between 80 and 600 Hz, and added back: the ear fills
 * in the missing fundamental, so small speakers and earbuds sound bassier without being pushed into
 * distortion. A gentle low shelf adds real depth where the speaker can play it.
 * The harmonics follow the bass's own level, so quiet bass gets them as much as loud bass.
 */
internal class BassEnhancer(private val rate: Int, private val channels: Int) {
    private val split1 = Biquad(1).apply { set(KairosDsp.LOW_PASS, 100.0, 0.0, rate) }
    private val split2 = Biquad(1).apply { set(KairosDsp.LOW_PASS, 100.0, 0.0, rate) }
    private val hp = Biquad(1).apply { set(KairosDsp.HIGH_PASS, 80.0, 0.0, rate) }
    private val lp = Biquad(1).apply { set(KairosDsp.LOW_PASS, 600.0, 0.0, rate) }
    private val shelf = Biquad(channels)
    private var env = 0.0
    private val attack = 1 - exp(-1.0 / (0.005 * rate))
    private val release = 1 - exp(-1.0 / (0.08 * rate))
    private var amount = 0.0
    private var target = 0.0
    private var shelfDb = Double.NaN
    private val glide = 1 - exp(-1.0 / (0.03 * rate))

    val idle get() = amount == 0.0 && target == 0.0

    fun set(level: Int) { target = level.coerceIn(0, 10) / 10.0 }

    fun reset() { split1.reset(); split2.reset(); hp.reset(); lp.reset(); shelf.reset(); env = 0.0 }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        // The shelf is redesigned per block, not per sample: it moves too little to hear the steps.
        val d = target - amount
        amount = if (abs(d) < 1e-4) target else amount + d * (1 - (1 - glide).pow(n))
        val db = 5.0 * amount
        if (db != shelfDb) { shelfDb = db; shelf.set(KairosDsp.LOW_SHELF, 60.0, db, rate) }
        val hGain = 0.5 * amount
        val room = KairosDsp.dbToGain(-db) // what the shelf lifts comes off first, or a loud song is distorted by the limiter
        for (s in 0 until n) {
            val at = (from + s) * channels
            var m = 0.0
            for (c in 0 until channels) m += x[at + c]
            m /= channels
            val low = split2.run(split1.run(m, 0), 0)
            val a = abs(low)
            env += (a - env) * (if (a > env) attack else release)
            val e = max(env, 1e-5)
            val u = (low / e).coerceIn(-1.0, 1.0)
            // |u| brings the 2nd harmonic, 0.75u - u³ the 3rd (and none of the fundamental itself).
            val harm = e * ((abs(u) - 0.637) + 2 * (0.75 * u - u * u * u))
            val h = lp.run(hp.run(harm, 0), 0) * hGain
            for (c in 0 until channels) x[at + c] = ((shelf.run(x[at + c].toDouble(), c) + h) * room).toFloat()
        }
    }
}

/**
 * Evens out loud and quiet: a smooth RMS compressor with a soft knee and automatic make-up gain, so
 * quiet passages and details come up and the loud ones don't jump out. Linked across channels so the
 * stereo image stays put. Stronger settings press harder and lift more; the limiter after it catches peaks.
 */
internal class Compressor(private val rate: Int, private val channels: Int) {
    private var power = 0.0
    private val detect = 1 - exp(-1.0 / (0.01 * rate))
    private val attack = 1 - exp(-1.0 / (0.012 * rate))
    private val release = 1 - exp(-1.0 / (0.18 * rate))
    private var grDb = 0.0
    private var threshold = 0.0
    private var ratio = 1.0
    private var makeup = 0.0
    private var makeupTarget = 0.0
    private var on = false
    private val glide = 1 - exp(-1.0 / (0.05 * rate))

    val idle get() = !on && makeup == 0.0 && grDb == 0.0

    fun set(level: Int) {
        val a = level.coerceIn(0, 10)
        on = a > 0
        if (!on) { makeupTarget = 0.0; return }
        threshold = -10.0 - 1.2 * a       // -11 .. -22 dBFS
        ratio = 1.0 + 0.15 * a             // 1.15 .. 2.5
        makeupTarget = (1 - 1 / ratio) * -threshold * 0.5
    }

    fun reset() { power = 0.0; grDb = 0.0 }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        val knee = 10.0
        val slope = 1 / ratio - 1
        for (s in 0 until n) {
            val at = (from + s) * channels
            var p = 0.0
            for (c in 0 until channels) { val v = x[at + c].toDouble(); p += v * v }
            power += (p / channels - power) * detect
            val level = 10 * log10(power + 1e-12)
            val over = level - threshold
            val want = if (!on) 0.0 else when {
                2 * over < -knee -> 0.0
                2 * abs(over) <= knee -> slope * (over + knee / 2) * (over + knee / 2) / (2 * knee)
                else -> slope * over
            }
            grDb += (want - grDb) * (if (want < grDb) attack else release)
            makeup += (makeupTarget - makeup) * glide
            if (!on && abs(grDb) < 1e-4 && abs(makeup) < 1e-4) { grDb = 0.0; makeup = 0.0 }
            val g = exp((grDb + makeup) * LN10_20).toFloat()
            for (c in 0 until channels) x[at + c] *= g
        }
    }

    private companion object { val LN10_20 = ln(10.0) / 20 }
}

/**
 * Headphone crossfeed (after Bauer): each ear gets a little of the other side, low-passed and a hair
 * late, the way speakers in a room reach both ears. Hard-panned recordings stop feeling like they sit
 * inside the head. Levelled so a centred voice stays exactly as loud.
 */
internal class Crossfeed(private val rate: Int) {
    private var level = 0
    private var aLo = 0.0; private var bLo = 0.0
    private var aHi = 0.0; private var a1Hi = 0.0; private var bHi = 0.0
    private var norm = 1.0
    private var loL = 0.0; private var loR = 0.0; private var hiL = 0.0; private var hiR = 0.0
    private var lastL = 0.0; private var lastR = 0.0

    val idle get() = level == 0

    /** 0 off, 1 light, 2 medium, 3 strong. */
    fun set(l: Int) {
        val v = l.coerceIn(0, 3)
        if (v == level) return
        if (level == 0) reset()
        level = v
        if (v == 0) return
        val (fc, feed) = when (v) { 1 -> 700.0 to 4.5; 2 -> 700.0 to 6.0; else -> 650.0 to 9.5 }
        val gbLo = feed * -5 / 6 - 3
        val gbHi = feed / 6 - 3
        val gLo = 10.0.pow(gbLo / 20)
        val gHi = 1 - 10.0.pow(gbHi / 20)
        val fcHi = fc * 2.0.pow((gbLo - 20 * log10(gHi)) / 12)
        var e = exp(-2 * PI * fc / rate)
        bLo = e; aLo = gLo * (1 - e)
        e = exp(-2 * PI * fcHi / rate)
        bHi = e; aHi = 1 - gHi * (1 - e); a1Hi = -e
        norm = 1 / (1 - gHi + gLo) // the low end of a centred sound comes from both paths
    }

    fun reset() { loL = 0.0; loR = 0.0; hiL = 0.0; hiR = 0.0; lastL = 0.0; lastR = 0.0 }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        for (s in 0 until n) {
            val at = (from + s) * 2
            val l = x[at].toDouble(); val r = x[at + 1].toDouble()
            loL = aLo * l + bLo * loL
            loR = aLo * r + bLo * loR
            hiL = aHi * l + a1Hi * lastL + bHi * hiL
            hiR = aHi * r + a1Hi * lastR + bHi * hiR
            lastL = l; lastR = r
            x[at] = ((hiL + loR) * norm).toFloat()
            x[at + 1] = ((hiR + loL) * norm).toFloat()
        }
    }
}

/**
 * Stereo width and balance. Width scales the difference between the sides: 0 is mono, 1 as recorded,
 * 2 extra wide. Widening leaves the bass's side alone, so the low end stays solid and centred.
 * Balance turns one side down.
 */
internal class Stereo(private val rate: Int) {
    private var width = 1.0; private var widthTarget = 1.0
    private var bal = 0.0; private var balTarget = 0.0
    private var sideLow = 0.0
    private val lowA = exp(-2 * PI * 150.0 / rate)
    private val glide = 1 - exp(-1.0 / (0.03 * rate))

    val idle get() = width == 1.0 && widthTarget == 1.0 && bal == 0.0 && balTarget == 0.0

    /** [w] 0..20 (10 = as recorded), [b] -10..10 (left to right). */
    fun set(w: Int, b: Int) { widthTarget = w.coerceIn(0, 20) / 10.0; balTarget = b.coerceIn(-10, 10) / 10.0 }

    fun reset() { sideLow = 0.0 }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        for (s in 0 until n) {
            width += (widthTarget - width) * glide
            bal += (balTarget - bal) * glide
            if (abs(width - widthTarget) < 1e-5) width = widthTarget
            if (abs(bal - balTarget) < 1e-5) bal = balTarget
            val at = (from + s) * 2
            val l = x[at].toDouble(); val r = x[at + 1].toDouble()
            val m = (l + r) / 2
            val side = (l - r) / 2
            sideLow = side + lowA * (sideLow - side)
            val sd = sideLow * minOf(width, 1.0) + (side - sideLow) * width
            x[at] = ((m + sd) * minOf(1.0, 1 - bal)).toFloat()
            x[at + 1] = ((m - sd) * minOf(1.0, 1 + bal)).toFloat()
        }
    }
}

/**
 * Turns the singer down. A voice is nearly always mixed to the middle, the same on both sides, so what the sides share between
 * [LOW] and [HIGH] is lowered. Bass and kick below it, the air of the cymbals above it, and everything spread to the sides stay.
 */
internal class SofterVocals(rate: Int) {
    private val low = KairosDsp.coeffs(KairosDsp.LOW_PASS, LOW, 0.0, rate)
    private val high = KairosDsp.coeffs(KairosDsp.HIGH_PASS, minOf(HIGH, 0.4 * rate), 0.0, rate)
    private var l1 = 0.0; private var l2 = 0.0; private var h1 = 0.0; private var h2 = 0.0
    private var amount = 0.0; private var target = 0.0
    private val glide = 1 - exp(-1.0 / (0.05 * rate))

    val idle get() = amount == 0.0 && target == 0.0

    fun set(on: Boolean) { target = if (on) MOST else 0.0 }

    fun reset() { l1 = 0.0; l2 = 0.0; h1 = 0.0; h2 = 0.0 }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        for (s in 0 until n) {
            amount += (target - amount) * glide
            if (abs(amount - target) < 1e-5) amount = target
            val at = (from + s) * 2
            val m = (x[at] + x[at + 1]) / 2.0
            val lo = low[0] * m + l1; l1 = low[1] * m - low[3] * lo + l2; l2 = low[2] * m - low[4] * lo
            val hi = high[0] * m + h1; h1 = high[1] * m - high[3] * hi + h2; h2 = high[2] * m - high[4] * hi
            val d = (amount * (lo + hi - m)).toFloat()
            x[at] += d; x[at + 1] += d
        }
        if (abs(l1) < 1e-25) l1 = 0.0; if (abs(l2) < 1e-25) l2 = 0.0
        if (abs(h1) < 1e-25) h1 = 0.0; if (abs(h2) < 1e-25) h2 = 0.0
        if (idle) reset()
    }

    private companion object { const val LOW = 180.0; const val HIGH = 7000.0; const val MOST = 0.88 }
}

/**
 * Brings every song to about the same loudness while it plays: it listens over several seconds and turns the whole song up or down
 * slowly, so a quiet verse stays quieter than its chorus. Silence and fade-outs are not listened to. The limiter catches the peaks.
 */
internal class EvenLoudness(private val rate: Int, private val channels: Int) {
    private var on = false
    private var gain = 1.0; private var target = 1.0
    private var sum = 0.0; private var count = 0
    /** The song's mean square so far, and how many pieces it is made of. */
    private var level = 0.0; private var heard = 0
    private val piece = (PIECE * rate).toInt().coerceAtLeast(1)
    private val glide = 1 - exp(-1.0 / (1.2 * rate))

    val idle get() = !on && gain == 1.0

    fun set(v: Boolean) { if (v && !on) { heard = 0; level = 0.0; sum = 0.0; count = 0 }; on = v; if (!v) target = 1.0 }

    /** Another song, or another place in it: the gain stays as it is, and it listens anew. */
    fun reset() { sum = 0.0; count = 0; heard = 0; level = 0.0 }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        for (s in 0 until n) {
            val at = (from + s) * channels
            var e = 0.0
            for (k in 0 until channels) { val v = x[at + k].toDouble(); e += v * v }
            sum += e / channels
            if (++count == piece) { listened(sum / count); sum = 0.0; count = 0 }
            gain += (target - gain) * glide
            if (abs(gain - target) < 1e-4) gain = target
            val g = gain.toFloat()
            for (k in 0 until channels) x[at + k] *= g
        }
    }

    private fun listened(power: Double) {
        if (!on || power < GATE) return
        heard++
        // The first seconds count at once. Then it follows slowly, and sooner when a louder song begins.
        val k = maxOf(1.0 / heard, PIECE / if (power > level) 4.0 else 12.0)
        level += (power - level) * k
        target = sqrt(TARGET / level).coerceIn(LEAST, MOST)
    }

    private companion object {
        const val PIECE = 0.1
        const val GATE = 1e-5 // -50 dB
        const val TARGET = 0.0224 // -16.5 dB
        const val LEAST = 0.25 // -12 dB
        const val MOST = 2.0 // +6 dB
    }
}

/**
 * The song through something else, see [SongTone].
 * Lofi: no deep bass or bright highs, a warm soft clip, and a pitch that sways a little.
 * Old radio: one small speaker, so there is no left or right. Next room: only what a wall lets through, ringing in the room it is heard in.
 * A change goes by way of the untouched song, so it never clicks.
 */
internal class ToneShaper(private val rate: Int, private val channels: Int) {
    private var tone = SongTone.NORMAL
    private var target = SongTone.NORMAL
    private var wet = 0.0
    private val glide = 1.0 / (0.1 * rate)
    private val high = Biquad(channels)
    private val mid = Biquad(channels)
    private val low = Biquad(channels)
    private val tape = Array(channels) { DoubleArray((0.02 * rate).toInt() + 2) }
    private var at = 0
    private var slow = 0.0
    private var quick = 0.0
    private val room by lazy { if (channels <= 2) Reverb(rate).apply { set(2, 6) } else null }
    private var block = FloatArray(0)

    val idle get() = tone == SongTone.NORMAL && target == SongTone.NORMAL

    fun set(t: Int) { target = SongTone.entries[t] }

    fun reset() { high.reset(); mid.reset(); low.reset(); tape.forEach { it.fill(0.0) }; if (tone == SongTone.NEXT_ROOM) room?.clear() }

    fun process(x: FloatArray, from: Int, n: Int) {
        if (idle) return
        if (tone != target && wet == 0.0) {
            tone = target
            when (tone) {
                SongTone.NORMAL -> return
                SongTone.WARM -> { high.set(KairosDsp.LOW_SHELF, 210.0, 2.5, rate); mid.set(KairosDsp.HIGH_SHELF, 2600.0, -6.0, rate); cut(9500.0) }
                SongTone.LOFI -> { high.set(KairosDsp.HIGH_PASS, 90.0, 0.0, rate); cut(3400.0) }
                SongTone.RADIO -> { high.set(KairosDsp.HIGH_PASS, 170.0, 0.0, rate); mid.set(KairosDsp.BELL, 1100.0, 4.0, rate); cut(4300.0) }
                SongTone.NEXT_ROOM -> cut(480.0)
                SongTone.SEA -> cut(760.0)
            }
            reset()
        }
        val size = n * channels
        if (block.size < size) block = FloatArray(size)
        x.copyInto(block, 0, from * channels, from * channels + size)
        when (tone) {
            SongTone.LOFI -> lofi(n)
            SongTone.RADIO -> for (s in 0 until n) {
                var m = 0.0
                for (c in 0 until channels) m += block[s * channels + c]
                val y = (low.run(tanh(mid.run(high.run(m / channels, 0), 0) * 0.6) / 0.6, 0) * 1.05).toFloat()
                for (c in 0 until channels) block[s * channels + c] = y
            }
            SongTone.WARM -> each(n) { v, c -> low.run(mid.run(high.run(v, c), c), c) * 0.8 }
            SongTone.SEA -> {
                slow = (slow + 0.09 * n / rate) % 1.0
                cut(760 + 260 * sin(2 * PI * slow))
                each(n) { v, c -> low.run(v, c) * 0.95 }
            }
            else -> {
                each(n) { v, c -> low.run(v, c) * 1.4 } // the reverb turns it down
                room?.process(block, 0, n, channels)
            }
        }
        val to = if (tone == target) 1.0 else 0.0
        for (s in 0 until n) {
            wet = if (to > wet) minOf(to, wet + glide) else maxOf(to, wet - glide)
            for (c in 0 until channels) {
                val i = (from + s) * channels + c
                x[i] = (x[i] + (block[s * channels + c] - x[i]) * wet).toFloat()
            }
        }
    }

    private fun cut(hz: Double) = low.set(KairosDsp.LOW_PASS, minOf(hz, 0.45 * rate), 0.0, rate)

    private inline fun each(n: Int, f: (Double, Int) -> Double) {
        for (s in 0 until n) for (c in 0 until channels) { val i = s * channels + c; block[i] = f(block[i].toDouble(), c).toFloat() }
    }

    private fun lofi(n: Int) {
        val len = tape[0].size
        for (s in 0 until n) {
            slow = (slow + 0.55 / rate) % 1.0
            quick = (quick + 5.3 / rate) % 1.0
            val back = (0.012 + 0.0011 * sin(2 * PI * slow) + 0.00007 * sin(2 * PI * quick)) * rate
            val whole = back.toInt()
            val part = back - whole
            for (c in 0 until channels) {
                val i = s * channels + c
                tape[c][at] = tanh(high.run(block[i].toDouble(), c) * 0.6) / 0.6
                val a = tape[c][(at - whole + len) % len]
                val b = tape[c][(at - whole - 1 + len) % len]
                block[i] = (low.run(a + (b - a) * part, c) * 1.03).toFloat()
            }
            at = (at + 1) % len
        }
    }
}
