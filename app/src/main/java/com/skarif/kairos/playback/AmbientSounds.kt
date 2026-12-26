package com.skarif.kairos.playback

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

/*
 * Sounds to mix with the music, made here from noise and sine waves, so there is nothing to download.
 * Each is a stereo loop: beds of noise fade over their own seam, and single sounds run on past the end into the
 * start. The same maths and the same random numbers as in Kairos Music for desktop, so they sound the same there.
 */

enum class AmbientSound(val label: String) {
    RAIN("Rain"), THUNDER("Thunder"), WAVES("Waves"), WIND("Wind"), FIRE("Fire"), NIGHT("Crickets"), TRAIN("Train"),
    VINYL("Vinyl crackle"), HUM("Soft noise"), FOREST("Forest rain"), STORM("Storm"), STREAM("Stream"),
}

/** How the song itself sounds. The order is what [DspParams.tone] counts. */
enum class SongTone(val label: String, val description: String) {
    NORMAL("Normal", "The song as it is"),
    LOFI("Lofi", "An old tape: soft highs, a warm sound, a pitch that sways a little"),
    NEXT_ROOM("Next room", "Heard through the wall"),
}

/** How loud each sound is, 1 to 100. One that is off isn't in it. */
typealias Mix = Map<AmbientSound, Int>

data class Mood(val tone: SongTone, val mix: Mix)

val MOODS: Map<String, Mood> = run {
    fun m(tone: SongTone, vararg mix: Pair<AmbientSound, Int>) = Mood(tone, mix.toMap())
    val plain = SongTone.NORMAL
    linkedMapOf(
        "Off" to m(plain),
        "Rainy day" to m(plain, AmbientSound.RAIN to 60, AmbientSound.THUNDER to 40),
        "Lofi" to m(SongTone.LOFI, AmbientSound.VINYL to 55),
        "Study" to m(SongTone.LOFI, AmbientSound.RAIN to 40, AmbientSound.HUM to 35),
        "Fireside" to m(plain, AmbientSound.FIRE to 65, AmbientSound.WIND to 25),
        "Seaside" to m(plain, AmbientSound.WAVES to 65, AmbientSound.WIND to 20),
        "Night camp" to m(plain, AmbientSound.NIGHT to 45, AmbientSound.FIRE to 45),
        "Night train" to m(SongTone.NEXT_ROOM, AmbientSound.TRAIN to 60, AmbientSound.RAIN to 35),
        "Deep forest" to m(plain, AmbientSound.FOREST to 65, AmbientSound.STREAM to 25),
        "Storm" to m(plain, AmbientSound.STORM to 70),
        "Windy meadow" to m(plain, AmbientSound.WIND to 50, AmbientSound.FOREST to 30),
        "Riverside" to m(plain, AmbientSound.STREAM to 60, AmbientSound.WIND to 20),
        "Winter cabin" to m(plain, AmbientSound.FIRE to 55, AmbientSound.WIND to 45),
    )
}

/** This mix with [id] at [level]; 0 takes it out. */
fun Mix.with(id: AmbientSound, level: Int): Mix = if (level > 0) this + (id to level) else this - id

/** What Zen starts with. */
const val ZEN_MOOD = "Deep forest"

/** Zen has every mood but Off. */
fun isZenMood(name: String) = name != "Off" && name in MOODS

/** The name of this mix, or null for one of your own. */
fun moodName(tone: SongTone, mix: Mix): String? = MOODS.entries.firstOrNull { it.value.tone == tone && it.value.mix == mix }?.key

/** The same for the sounds alone (Zen has no song, so no tone). */
fun moodName(mix: Mix): String? = MOODS.entries.firstOrNull { it.value.mix == mix }?.key

/** A mix as saved in the settings and in backups: "RAIN:60,THUNDER:40". */
fun encodeMix(mix: Mix): String = mix.entries.joinToString(",") { "${it.key.name}:${it.value}" }

/** Reads [encodeMix]; anything unknown or silent is left out, and nothing is louder than 100. */
fun decodeMix(text: String): Mix = text.split(',').mapNotNull { part ->
    val sound = AmbientSound.entries.firstOrNull { it.name == part.substringBefore(':') } ?: return@mapNotNull null
    val level = part.substringAfter(':', "").toIntOrNull()?.coerceAtMost(100) ?: return@mapNotNull null
    if (level > 0) sound to level else null
}.toMap()

/** How far down the sounds go to stay under a song, from its mean square at full volume: a quiet piano would drown in rain that suits a loud song. */
fun under(strength: Double): Double = 10.0.pow(min(0.0, max(-14.0, 0.8 * (10 * log10(strength + 1e-9) + 9))) / 20)

/** Samples a second of every loop. */
const val AMBIENT_RATE = 32000

/** One sound as a loop to play at [AMBIENT_RATE]: left and right. Takes seconds; never on the main thread. */
fun makeSound(id: AmbientSound): Array<FloatArray> = Maker(id.ordinal + 1).make(id)

// ---- making them ----

private const val RATE = AMBIENT_RATE
private const val SEAM = RATE // a second
private const val TAU = PI * 2

/** A value over time (these two keep the numbers from being boxed, a few million times a sound). */
private fun interface Curve { fun at(t: Double): Double }
private fun interface Shape { fun at(t: Double, k: Double): Double }

private class Layer(val l: FloatArray, val r: FloatArray)

private enum class Pass { LOW, HIGH, BAND }

private class Maker(private var seed: Int) {
    private fun r(): Double {
        seed += 0x6d2b79f5
        var t = (seed xor (seed ushr 15)) * (1 or seed)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
    }

    private fun noise(n: Int) = FloatArray(n) { (r() * 2 - 1).toFloat() }

    // These four change the array they are given and hand it back.

    /** A filter of 12 dB an octave, whose pitch can move. BAND leaves its middle as loud as it was. */
    private fun FloatArray.pass(kind: Pass, q: Double = 0.7, hz: Curve): FloatArray {
        val k = 1 / q
        var a = 0.0; var b = 0.0; var a1 = 0.0; var a2 = 0.0; var a3 = 0.0
        for (i in indices) {
            if (i and 31 == 0) {
                val g = tan(PI * min(hz.at(i.toDouble() / RATE), RATE * 0.47) / RATE)
                a1 = 1 / (1 + g * (g + k)); a2 = g * a1; a3 = g * a2
            }
            val x = this[i].toDouble()
            val d = x - b
            val mid = a1 * a + a2 * d
            val deep = b + a2 * a + a3 * d
            a = 2 * mid - a; b = 2 * deep - b
            this[i] = when (kind) { Pass.LOW -> deep; Pass.BAND -> k * mid; Pass.HIGH -> x - k * mid - deep }.toFloat()
        }
        return this
    }
    private fun FloatArray.pass(kind: Pass, hz: Double, q: Double = 0.7) = pass(kind, q) { hz }

    /** Turns a sound up and down by [f] of the time, which is asked 1000 times a second. */
    private fun FloatArray.fade(f: Curve): FloatArray {
        var now = f.at(0.0)
        var step = 0.0
        for (i in indices) {
            if (i and 31 == 0) step = (f.at((i + 32).toDouble() / RATE) - now) / 32
            now += step
            this[i] = (this[i] * now).toFloat()
        }
        return this
    }

    /** White noise made pink: as strong in every octave, like most of nature. */
    private fun FloatArray.pink(): FloatArray {
        var a = 0.0; var b = 0.0; var c = 0.0
        for (i in indices) {
            val v = this[i].toDouble()
            a = 0.99765 * a + v * 0.099046; b = 0.963 * b + v * 0.2965164; c = 0.57 * c + v * 1.0526913
            this[i] = (a + b + c + v * 0.1848).toFloat()
        }
        return this
    }

    private fun FloatArray.times(k: Double): FloatArray { for (i in indices) this[i] = (this[i] * k).toFloat(); return this }

    private fun FloatArray.power(): Double { var sum = 0.0; for (v in this) sum += v.toDouble() * v / size; return sum }

    /** The same sound at a loudness of [to], so that layers can be weighed against each other. */
    private fun even(to: Double, x: FloatArray) = x.times(to / sqrt(x.power()))
    private fun even(to: Double, x: Layer): Layer {
        val by = to / sqrt((x.l.power() + x.r.power()) / 2)
        x.l.times(by); x.r.times(by)
        return x
    }
    private inline fun pair(one: () -> FloatArray): Layer { val l = one(); return Layer(l, one()) }

    /** A bed of [secs], made a second longer so that its end can fade into its start. */
    private inline fun bed(secs: Int, shape: (FloatArray) -> FloatArray): FloatArray {
        val n = secs * RATE
        val x = shape(noise(n + SEAM).pink())
        for (i in 0 until SEAM) x[i] = (x[i] * sqrt(i.toDouble() / SEAM) + x[n + i] * sqrt(1 - i.toDouble() / SEAM)).toFloat()
        return x.copyOf(n)
    }

    private fun empty(secs: Int) = Layer(FloatArray(secs * RATE), FloatArray(secs * RATE))

    /** Lays a sound over the loop at [at] seconds; [pan] is 0 (left) to 1. */
    private fun Layer.put(at: Double, x: FloatArray, gain: Double, pan: Double) {
        val n = l.size
        val left = gain * sqrt(1 - pan)
        val right = gain * sqrt(pan)
        var p = (floor(at * RATE).toLong() % n).toInt()
        for (v in x) {
            l[p] = (l[p] + v * left).toFloat()
            r[p] = (r[p] + v * right).toFloat()
            if (++p == n) p = 0
        }
    }

    /** Adds [more] to this, as far as it goes. */
    private fun FloatArray.add(vararg more: FloatArray): FloatArray {
        for (x in more) for (i in 0 until min(size, x.size)) this[i] += x[i]
        return this
    }
    private fun Layer.add(vararg more: Layer): Layer { for (m in more) { l.add(m.l); r.add(m.r) }; return this }

    /** A short sound of [secs]: [f] gets the time and how much of it has passed (0 to 1). */
    private fun blip(secs: Double, f: Shape) = FloatArray(ceil(secs * RATE).toInt()) { f.at(it.toDouble() / RATE, it / (secs * RATE)).toFloat() }

    /** Wanders between 0 and 1 with no pattern, and is back where it began after [secs]. */
    private fun drift(secs: Double, steps: Int): Curve {
        val v = DoubleArray(steps) { r() }
        return Curve { t ->
            val p = ((t / secs) % 1) * steps
            val i = floor(p).toInt()
            val k = (1 - cos(PI * (p - i))) / 2
            v[i] * (1 - k) + v[(i + 1) % steps] * k
        }
    }

    /** Many of a sound at random, from a few different ones. Most are far and faint, few are near: [rare] says how few. */
    private fun scatter(secs: Int, each: Int, rare: Double, busy: Curve = Curve { 1.0 }, one: () -> FloatArray): Layer {
        val out = empty(secs)
        val some = Array(160) { one() }
        repeat(secs * each) {
            val at = r() * secs
            if (r() < busy.at(at)) out.put(at, some[floor(r() * some.size).toInt()], min(6.0, (1 - r()).pow(-rare)), 0.08 + 0.84 * r())
        }
        return out
    }

    /** Something small hitting something hard: a tick of noise around a pitch, gone in [ms]. */
    private fun tick(hz: Double, ms: Double, q: Double = 0.8) =
        even(1.0, blip(ms * 7 / 1000) { t, _ -> (r() * 2 - 1) * exp(-t * 1000 / ms) }.pass(Pass.BAND, hz, q)).times(0.3)

    /** An air bubble closing in water. Its size, in metres, sets its pitch and how soon it's still (Minnaert; van den Doel 2005). */
    private fun bubble(size: Double, rise: Double): FloatArray {
        val hz = 3 / size
        val calm = 0.13 / size + 0.0072 * size.pow(-1.5)
        return blip(6 / calm) { t, _ -> sin(TAU * hz * t * (1 + rise * calm * t)) * exp(-calm * t) * min(1.0, t * 3000) }
    }

    /** Something struck: its own pitches, each `[hz, how loud, how soon it's still]`. */
    private fun struck(secs: Double, vararg modes: DoubleArray): FloatArray {
        val own = modes.map { (hz, loud, calm) -> doubleArrayOf(hz * (0.98 + 0.04 * r()), loud * (0.75 + 0.5 * r()), calm) }
        return blip(secs) { t, _ ->
            var n = 0.0
            for (m in own) n += sin(TAU * m[0] * t) * m[1] * exp(-m[2] * t)
            n * min(1.0, t * 900)
        }
    }
    private fun mode(hz: Double, loud: Double, calm: Double) = doubleArrayOf(hz, loud, calm)

    /** A bolt from the ground up into the cloud, crooked, with side arms: `[x, y, z]` every 5 metres. */
    private fun lightning(): List<List<DoubleArray>> {
        fun arm(x0: Double, y0: Double, z0: Double, steps: Double, up: Double): List<DoubleArray> {
            val way = ArrayList<DoubleArray>()
            var x = x0; var y = y0; var z = z0
            var lean = 0.0; var side = 0.0; var rise = 1.0
            var i = 0
            while (i < steps) {
                if (r() < 0.035 || i == 0) { lean = r() * 2 - 1; side = r() * 2 - 1; rise = r() } // it bends
                val high = if (z > 2400) 0.12 else up // through the cloud it runs flat
                val dx = lean + (r() - 0.5) * 0.8
                val dy = side + (r() - 0.5) * 0.8
                val dz = high * (0.25 + rise)
                val long = 5 / sqrt(dx * dx + dy * dy + dz * dz)
                x += dx * long; y += dy * long; z = max(0.0, z + dz * long)
                way += doubleArrayOf(x, y, z)
                i++
            }
            return way
        }
        val main = arm(0.0, 0.0, 0.0, 1500.0, 1.0)
        return listOf(main) + List(5) {
            val (x, y, z) = main[floor((0.1 + 0.6 * r()) * main.size).toInt()]
            arm(x, y, z, 120 + 200 * r(), -0.5)
        }
    }

    /** Rings on like open country: hills and clouds answer from everywhere (after Schroeder 1962). */
    private fun country(x: FloatArray, secs: Double, stretch: Double): FloatArray {
        val sum = FloatArray(x.size)
        for (late in doubleArrayOf(0.187, 0.243, 0.311, 0.367, 0.421, 0.493)) {
            val d = floor(late * stretch * RATE).toInt()
            val y = x.copyOf()
            val keep = exp(-6.91 * late / secs)
            for (i in d until y.size) { y[i] = (y[i] + keep * y[i - d]).toFloat(); sum[i] = (sum[i] + y[i - d] / 3.0).toFloat() }
        }
        val y = FloatArray(sum.size)
        for (late in doubleArrayOf(0.0531, 0.0317, 0.0173)) {
            val d = floor(late * stretch * RATE).toInt()
            for (i in y.indices) y[i] = (-0.6 * sum[i] + if (i < d) 0.0 else sum[i - d] + 0.6 * y[i - d]).toFloat()
            y.copyInto(sum)
        }
        return sum
    }

    /**
     * Thunder: a bolt is kilometres long, and each piece of it is heard when its own crack gets here. Where a stretch
     * lies square to you, all of it comes at once: a clap (Ribner and Roy 1982).
     */
    private fun thunder(away: Double, ear: Double, bolt: List<List<DoubleArray>>): FloatArray {
        fun reach(p: DoubleArray) = sqrt((p[0] + away) * (p[0] + away) + (p[1] + ear) * (p[1] + ear) + p[2] * p[2])
        val first = bolt[0].minOf(::reach)
        val last = bolt.maxOf { arm -> arm.maxOf(::reach) }
        val x = FloatArray(ceil(((last - first) / 343 + 9) * RATE).toInt())
        bolt.forEachIndexed { n, arm ->
            for (i in 1 until arm.size) {
                val far = reach(arm[i])
                val along = (far - reach(arm[i - 1])) / 5 // 1: it runs straight away from you, 0: square to you
                val loud = (if (n > 0) 0.4 else 1.0) * (first / far) * (1 - along * along).pow(2)
                val from = max(0, floor((far - first) / 343 * RATE).toInt())
                val long = floor((0.004 + 0.007 * r()) * RATE).toInt()
                for (k in 0 until long) x[from + k] = (x[from + k] + (1 - 2.0 * k / long) * loud).toFloat()
            }
        }
        // The air takes the highs, more of them the longer the way.
        val near = 6500 * exp(-away / 1100) + 300
        val long = x.size.toDouble() / RATE
        val roll = drift(long, 24)
        val heard = x.pass(Pass.LOW, 0.6) { t -> near * exp(-t / 2.2) + 330 }.pass(Pass.HIGH, 42.0)
        val hills = even(0.75, country(heard.copyOf().pass(Pass.LOW, 420.0), 6.5, 1 + ear / 300))
        return even(1.0, heard).add(hills).fade { t -> (0.55 + 0.75 * roll.at(t)) * min(1.0, min((long - t) / 4, 0.3 + t * 12)) }
    }

    // Those that more than one sound is made with.

    private fun rainfall(secs: Int, wash: Double, drops: Double, near: Double, puddle: Double, bright: Double = 1.0): Layer {
        val more = drift(secs.toDouble(), 11)
        val busy = Curve { t -> 0.55 + 0.45 * more.at(t) }
        // Far away the drops melt into one sound; nearer ones are heard apart, on leaves, stone and now and then a puddle.
        return even(wash, pair { bed(secs) { x -> x.pass(Pass.HIGH, 210.0).pass(Pass.LOW, 7500 * bright).fade { t -> 0.75 + 0.5 * more.at(t) } } }).add(
            even(drops, scatter(secs, 1700, 0.42, busy) { tick((1800 + 7500 * r()) * bright, (0.5 + 1.6 * r()) / bright) }),
            even(near, scatter(secs, 38, 0.35, busy) { tick(500 + 1500 * r(), 2 + 5 * r(), 1.1) }),
            even(puddle, scatter(secs, 5, 0.3) { bubble(0.0009 + 0.0016 * r(), 0.05 * r()) }),
        )
    }

    private fun blow(secs: Int): Layer {
        val slow = drift(secs.toDouble(), Math.round(secs / 4.0).toInt())
        val quick = drift(secs.toDouble(), Math.round(secs * 1.15).toInt())
        fun side(late: Double): FloatArray {
            val g = Curve { t -> 0.7 * slow.at(t + late) + 0.3 * quick.at(t + late) }
            val shake = drift(secs.toDouble(), secs * 12)
            val air = even(1.0, bed(secs) { x -> x.pass(Pass.LOW) { t -> 190 + 1000 * g.at(t).pow(1.4) }.pass(Pass.HIGH, 60.0).fade { t -> 0.12 + g.at(t).pow(1.7) } })
            val howl = even(0.3, bed(secs) { x -> x.pass(Pass.BAND, 5.0) { t -> 260 + 460 * g.at(t) }.pass(Pass.BAND, 3.0) { t -> 290 + 520 * g.at(t) }.fade { t -> g.at(t).pow(2) } })
            val leaves = even(0.2, bed(secs) { x -> x.pass(Pass.HIGH, 1700.0).pass(Pass.LOW, 6500.0).fade { t -> g.at(t).pow(3) * (0.3 + shake.at(t)) } })
            return air.add(howl, leaves)
        }
        return Layer(side(0.0), side(0.35))
    }

    /** Lightning in a loop of [secs]: each `[when, how far away in metres, how loud]`. */
    private fun strikes(secs: Int, vararg all: DoubleArray): Layer {
        val out = empty(secs)
        for ((at, away, loud) in all) {
            val bolt = lightning()
            out.put(at, even(loud, thunder(away, -14.0, bolt)), 1.0, 0.12)
            out.put(at, even(loud, thunder(away, 14.0, bolt)), 1.0, 0.88)
        }
        return out
    }
    private fun strike(at: Double, away: Double, loud: Double) = doubleArrayOf(at, away, loud)

    /** A few birds, well away: each has a phrase of its own, sings it, and waits. The trees send it back. */
    private fun birds(secs: Int): Layer {
        val out = empty(secs)
        repeat(5) {
            val home = 2300 + 2100 * r()
            val pan = 0.1 + 0.8 * r()
            val loud = 0.3 + 0.7 * r()
            val song = List(3 + floor(4 * r()).toInt()) { doubleArrayOf(home * (0.8 + 0.45 * r()), 0.75 + 0.5 * r(), 0.06 + 0.13 * r()) }
            var at = secs * r()
            repeat(3) {
                var t = at
                for ((hz, bend, long) in song) {
                    var turn = 0.0
                    val note = blip(long) { _, k -> turn += TAU * hz * (1 + (bend - 1) * k + 0.02 * sin(k * 25)) / RATE; sin(turn) * sin(PI * k).pow(1.5) }
                    out.put(t, note, loud, pan)
                    for (late in doubleArrayOf(0.06, 0.13, 0.21, 0.34)) out.put(t + late, note, loud * 0.35 * (1 - late * 2), 1 - pan)
                    t += long + 0.03 + 0.05 * r()
                }
                at += 6 + 5 * r()
            }
        }
        return out
    }

    /** The same loop twice over, to lie under a longer one. */
    private fun twice(x: Layer) = Layer(x.l + x.l, x.r + x.r)

    private fun waves(): Layer {
        val secs = 52
        val swell = drift(secs.toDouble(), 14)
        val roar = empty(secs); val foam = empty(secs); val fizz = empty(secs)
        val pops = Array(200) { bubble(0.00022 + 0.0004 * r().pow(2), 0.1 * r()) }
        for ((at, build, loud) in arrayOf(
            doubleArrayOf(0.0, 3.6, 1.0), doubleArrayOf(9.2, 2.8, 0.6), doubleArrayOf(17.6, 4.0, 0.9),
            doubleArrayOf(28.7, 3.2, 0.7), doubleArrayOf(36.5, 2.6, 0.5), doubleArrayOf(43.4, 3.8, 1.1),
        )) {
            val long = build + 11
            val way = if (r() < 0.5) 1 else -1 // it breaks along the beach, from one side to the other
            for (s in 0..1) {
                val breaks = build + 0.55 * (if (way > 0) s else 1 - s)
                val n = noise(ceil(long * RATE).toInt())
                val p = n.copyOf().pink()
                val churn = drift(long, 130)
                val lap = drift(long, 16)
                // It draws itself up, topples, and the white water runs out over the sand.
                val push = Curve { t ->
                    val since = t - breaks
                    (if (since < 0) 0.3 * (t / breaks).pow(3) else min(1.0, 0.3 + since * 0.95) * (0.72 * exp(-since / 1.5) + 0.28 * exp(-since / 4))) * min(1.0, (long - t) / 3)
                }
                val open = Curve { t ->
                    val since = t - breaks
                    if (since < 0) 260 + 500 * (t / breaks).pow(4) else 760 + 5400 * min(1.0, since * 1.2) * exp(-since / 3.2)
                }
                val hiss = Curve { t ->
                    val since = t - breaks
                    (if (since < 0) 0.0 else min(1.0, since / 1.1) * exp(-since / 3.4) * (0.65 + 0.7 * lap.at(t))) * min(1.0, (long - t) / 3)
                }
                val pan = if (s == 1) 0.86 else 0.14
                roar.put(at, p.pass(Pass.LOW, 0.6, open).fade { t -> push.at(t) * (0.72 + 0.56 * churn.at(t)) }, loud, pan)
                foam.put(at, n.pass(Pass.HIGH, 750.0, 0.5).pass(Pass.LOW, 0.5) { t -> 9000 - 5600 * min(1.0, max(0.0, t - breaks) / 7) }.fade(hiss), loud, pan)
                var i = 0
                while (i < long * 900) {
                    val t = r() * long
                    if (r() < hiss.at(t)) fizz.put(at + t, pops[floor(r() * pops.size).toInt()], loud * min(6.0, (1 - r()).pow(-0.45)), if (s == 1) 0.55 + 0.4 * r() else 0.05 + 0.4 * r())
                    i++
                }
            }
        }
        return even(0.2, pair { bed(secs) { x -> x.pass(Pass.LOW, 900.0).pass(Pass.HIGH, 60.0).fade { t -> 0.6 + 0.6 * swell.at(t) } } })
            .add(even(0.8, roar), even(0.3, foam), even(0.11, fizz))
    }

    private fun fire(): Layer {
        val secs = 32
        val breath = drift(secs.toDouble(), 13)
        fun side(): FloatArray {
            val lick = drift(secs.toDouble(), 260)
            val low = even(0.6, bed(secs) { x -> x.pass(Pass.LOW, 300.0).pass(Pass.HIGH, 45.0).fade { t -> (0.25 + lick.at(t).pow(2)) * (0.6 + 0.6 * breath.at(t)) } })
            val gas = even(0.15, bed(secs) { x -> x.pass(Pass.BAND, 1100.0, 0.5).fade { t -> 0.3 + breath.at(t).pow(2) } })
            return low.add(gas)
        }
        fun snap(): FloatArray {
            val hz = 900 + 2600 * r()
            val wood = struck(0.03, mode(hz, 0.5, 260.0), mode(hz * 1.62, 0.3, 420.0))
            return wood.times(0.5).add(tick(2600 + 5500 * r(), 0.25 + 0.9 * r()).times(2.2))
        }
        val snaps = scatter(secs, 7, 0.5) { snap() }
        val some = Array(60) { snap() }
        // Wood goes in fits: a pocket of steam bursts, then a handful of small ones after it.
        repeat(26) {
            val at = r() * secs
            val pan = 0.2 + 0.6 * r()
            val loud = 0.6 + 2.2 * r().pow(2)
            if (loud > 1.7) snaps.put(at, struck(0.12, mode(150.0, 0.8, 45.0), mode(320.0, 0.5, 70.0)), loud * 0.6, pan)
            var n = 4 + 18 * r()
            var t = 0.0
            while (n > 0) {
                snaps.put(at + t, some[floor(r() * 60).toInt()], loud * exp(-t * 2) * (0.25 + r()), pan)
                n--
                t += 0.07 * -ln(1 - r())
            }
        }
        return pair { side() }.add(even(0.45, snaps))
    }

    private fun night(): Layer {
        val secs = 32
        val out = empty(secs)
        // Field crickets: three or four strokes of a wing, each a little louder. Two sit near, the others all over the meadow.
        for (who in 0 until 17) {
            val near = who < 2
            val hz = 4100 + 900 * r()
            val strokes = if (r() < 0.6) 3 else 4
            val turns = Math.round(secs / (0.36 + 0.5 * r())).toInt()
            val pan = if (near) doubleArrayOf(0.24, 0.8)[who] else r()
            val loud = if (near) doubleArrayOf(0.5, 0.32)[who] else 0.03 + 0.09 * r().pow(2)
            val chirp = blip(strokes * 0.036) { t, _ ->
                val n = floor(t / 0.036)
                val k = (t - n * 0.036) / 0.019
                if (k < 1) sin(TAU * hz * (t - 0.03 * k * k * 0.0095)) * sin(PI * k).pow(1.5) * (0.55 + 0.15 * n) else 0.0
            }.pass(Pass.LOW, if (near) 12000.0 else 5200.0)
            val awake = drift(secs.toDouble(), 5)
            for (n in 0 until turns) {
                val at = (n + 0.12 * r()) * secs / turns
                if (awake.at(at) < 0.22) continue // each of them rests now and then
                out.put(at, chirp, loud * (0.8 + 0.4 * r()), pan)
                for (late in doubleArrayOf(0.023, 0.051, 0.087)) out.put(at + late, chirp, loud * (if (near) 0.07 else 0.3) * (1 - late * 7), 1 - pan) // from the trees around
            }
        }
        // Tree crickets, one long trill in the distance. Whole turns of the wave, so that the loop closes.
        for ((hz, beat, pan) in arrayOf(doubleArrayOf(2870.0, 41.0, 0.15), doubleArrayOf(3120.0, 47.0, 0.9))) {
            val swell = drift(secs.toDouble(), 7)
            out.put(0.0, blip(secs.toDouble()) { t, _ -> sin(TAU * hz * t) * (0.5 + 0.5 * sin(TAU * beat * t)).pow(2) * (0.2 + swell.at(t)) }, 0.008, pan)
        }
        return even(1.0, out).add(even(0.22, pair { bed(secs) { x -> x.pass(Pass.LOW, 500.0) } }))
    }

    private fun train(): Layer {
        val secs = 24
        val sway = drift(secs.toDouble(), 19)
        val hits = empty(secs); val bits = empty(secs)
        fun side(): FloatArray {
            val low = even(0.75, bed(secs) { x -> x.pass(Pass.LOW, 210.0).pass(Pass.HIGH, 40.0).fade { t -> 0.7 + 0.5 * sway.at(t) } })
            val steel = even(0.2, bed(secs) { x -> x.pass(Pass.BAND, 1.2) { t -> 380 + 120 * sway.at(t) } })
            val air = even(0.1, bed(secs) { x -> x.pass(Pass.HIGH, 900.0).pass(Pass.LOW, 4200.0) })
            return low.add(steel, air)
        }
        val bang = Array(8) {
            struck(0.28, mode(58.0, 1.0, 17.0), mode(104.0, 0.9, 24.0), mode(186.0, 0.55, 38.0), mode(415.0, 0.24, 75.0), mode(930.0, 0.09, 130.0))
                .add(tick(1300.0, 5.0, 0.7).times(0.5)).pass(Pass.LOW, 2600.0)
        }
        // Two pairs of wheels over each gap in the rail: the last of one carriage, the first of the next.
        val wheels = arrayOf(doubleArrayOf(0.0, 0.8, 0.4), doubleArrayOf(0.105, 1.0, 0.4), doubleArrayOf(0.3, 0.62, 0.6), doubleArrayOf(0.405, 0.78, 0.6))
        var at = 0.0
        while (at < secs - 0.1) {
            for ((late, loud, pan) in wheels) hits.put(at + late + 0.006 * r(), bang[floor(r() * 8).toInt()], loud * (0.8 + 0.4 * r()), pan)
            repeat(3) { bits.put(at + 0.1 + 0.5 * r(), tick(2300 + 2600 * r(), 3 + 4 * r(), 5.0), r(), r()) } // things on the shelf
            at += 1.2
        }
        return pair { side() }.add(even(0.62, hits), even(0.03, bits))
    }

    private fun vinyl(): Layer {
        val secs = 18
        val turns = 10 // 33 1/3 a minute
        fun side(): FloatArray {
            val hiss = even(0.4, bed(secs) { x -> x.pass(Pass.HIGH, 700.0).pass(Pass.LOW, 8500.0) })
            val rumble = even(0.35, bed(secs) { x -> x.pass(Pass.LOW, 55.0).pass(Pass.HIGH, 22.0).fade { t -> 1 + 0.5 * sin(TAU * turns * t / secs) } })
            return hiss.add(rumble)
        }
        fun speck() = tick(2200 + 6500 * r(), 0.12 + 0.35 * r(), 0.6)
        val dust = scatter(secs, 20, 0.5) { speck() }
        // The same scratches come round with every turn.
        repeat(7) {
            val at = r() * secs / turns
            val mark = speck()
            val loud = 1.2 + 3 * r().pow(2)
            val pan = 0.3 + 0.4 * r()
            for (turn in 0 until turns) if (r() < 0.8) dust.put(at + turn.toDouble() * secs / turns, mark, loud * (0.5 + 0.6 * r()), pan)
        }
        return pair { side() }.add(even(0.5, dust))
    }

    /** Between pink and brown: deep, with enough air left not to be muffled. */
    private fun hum() = pair {
        bed(24) { x -> val air = x.copyOf().pass(Pass.LOW, 2400.0, 0.5).times(0.3); x.pass(Pass.LOW, 320.0, 0.5).add(air).pass(Pass.HIGH, 40.0, 0.6) }
    }

    private fun forest(): Layer {
        val secs = 32
        val breeze = drift(secs.toDouble(), 8)
        // The rain itself is up in the crowns. Down here big drops fall off the leaves, on leaves and moss.
        fun drip(): FloatArray {
            val leaf = tick(700 + 2300 * r(), 2.5 + 5 * r(), 1.4)
            return tick(220 + 260 * r(), 9.0, 1.0).times(0.7).add(leaf)
        }
        return rainfall(secs, 0.6, 0.34, 0.2, 0.04, 0.55).add(
            even(0.22, pair { bed(secs) { x -> x.pass(Pass.HIGH, 1100.0).pass(Pass.LOW, 5200.0).fade { t -> 0.35 + breeze.at(t).pow(2) } } }),
            even(0.3, scatter(secs, 13, 0.42) { drip() }),
            even(0.075, birds(secs)),
        )
    }

    private fun storm() = even(0.62, twice(rainfall(28, 0.8, 0.6, 0.2, 0.02)))
        .add(even(0.5, twice(blow(28))), even(0.62, strikes(56, strike(3.0, 1300.0, 1.0), strike(22.0, 2600.0, 0.6), strike(38.0, 900.0, 1.05))))

    private fun stream(): Layer {
        val secs = 32
        val out = empty(secs)
        // Water over stones: each of a few spots has bubbles of its own size, and babbles in its own fits.
        repeat(9) {
            val size = 0.0011 + 0.0034 * r().pow(1.5)
            val fits = drift(secs.toDouble(), 90)
            val pan = 0.1 + 0.8 * r()
            val some = Array(50) { val own = size * (0.6 + 0.9 * r()); bubble(own, 0.12 * r()).times(own / size) }
            repeat(secs * 75) {
                val at = r() * secs
                if (r() < fits.at(at).pow(3)) out.put(at, some[floor(r() * 50).toInt()], min(4.0, (1 - r()).pow(-0.35)), pan)
            }
        }
        val spray = scatter(secs, 260, 0.35) { tick(2500 + 4500 * r(), 0.6 + r()) }
        return even(0.6, pair { bed(secs) { x -> x.pass(Pass.HIGH, 330.0).pass(Pass.LOW, 2600.0, 0.5) } }).add(even(0.62, out), even(0.14, spray))
    }

    fun make(id: AmbientSound): Array<FloatArray> {
        val (level, out) = when (id) {
            AmbientSound.RAIN -> 0.09 to rainfall(30, 0.62, 0.6, 0.2, 0.045)
            AmbientSound.THUNDER -> 0.078 to strikes(56, strike(2.0, 1500.0, 1.0), strike(20.0, 3200.0, 0.6), strike(37.0, 1000.0, 0.95))
            AmbientSound.WAVES -> 0.115 to waves()
            AmbientSound.WIND -> 0.1 to blow(36)
            AmbientSound.FIRE -> 0.055 to fire()
            AmbientSound.NIGHT -> 0.032 to night()
            AmbientSound.TRAIN -> 0.08 to train()
            AmbientSound.VINYL -> 0.03 to vinyl()
            AmbientSound.HUM -> 0.115 to hum()
            AmbientSound.FOREST -> 0.085 to forest()
            AmbientSound.STORM -> 0.105 to storm()
            AmbientSound.STREAM -> 0.07 to stream()
        }
        val sides = arrayOf(out.l, out.r)
        for (ch in sides) {
            var sum = 0.0
            for (v in ch) sum += v
            val mean = sum / ch.size
            for (i in ch.indices) ch[i] = (ch[i] - mean).toFloat()
        }
        val loud = sqrt((out.l.power() + out.r.power()) / 2)
        for (ch in sides) for (i in ch.indices) ch[i] = tanh(ch[i] / loud * level).toFloat() // no click may jump out
        return sides
    }
}
