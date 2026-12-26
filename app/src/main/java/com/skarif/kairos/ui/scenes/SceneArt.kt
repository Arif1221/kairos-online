package com.skarif.kairos.ui.scenes

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.skarif.kairos.data.SceneId
import kotlin.math.PI
import kotlinx.coroutines.asCoroutineDispatcher
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The scenes you can watch instead of lyrics, the same six as in Kairos Music for desktop (its sceneArt.ts).
 * Each is drawn in code, in the colours of the cover, and follows the music. What doesn't move is painted once
 * on a picture of its own when the scene is made (off the main thread); a frame only adds what does.
 */

/** The music as a scene feels it: [kick] jumps on a beat and falls, [level] is the loudness, [bands] low to high. */
class ScenePulse {
    val bands = FloatArray(BANDS)
    var kick = 0f
    var level = 0f

    /** How loud it is at a place between low (0) and high (1), without steps from band to band. */
    fun band(at: Float): Float {
        val x = at.coerceIn(0f, 1f) * (BANDS - 1)
        val i = min(BANDS - 2, x.toInt())
        return bands[i] + (bands[i + 1] - bands[i]) * (x - i)
    }

    companion object { const val BANDS = 8 }
}

/** One scene, ready to draw. [t] is its own time in seconds, which stands still with the music; [dt] the step since the last frame. */
internal fun interface SceneFrame {
    fun draw(g: Canvas, t: Float, dt: Float, p: ScenePulse)
    /** Nothing moves from here on, until it is drawn with a step of time again. */
    fun rest() {}
}

internal const val TAU = (PI * 2).toFloat()
internal fun Float.unit() = coerceIn(0f, 1f)
internal fun rgba(r: Int, g: Int, b: Int, a: Float) = Color.argb((a.unit() * 255 + 0.5f).toInt(), r, g, b)

/** The same numbers every time, so a scene keeps its shapes when the page changes size. */
internal class Dice(private var seed: Long) {
    operator fun invoke(): Float {
        seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        return (seed / 4294967296.0).toFloat()
    }
}

/**
 * What every scene is drawn with: its size, the unit [u] everything is measured in, and colours round the hue of [accent].
 * With the cover's [second] colour the whole picture is in the album's two, also what has a colour of its own (lamps, flowers, a sunset).
 */
internal class Kit(val w: Float, val h: Float, accent: Int, second: Int? = null, /** Under 1 the dark colours are lighter, the light ones stay. */ private val lift: Float = 1f) {
    val u = min(sqrt(w * h) / 100f, w / 54f)
    val r = Dice(11)
    val album = second != null
    private val hue: Float
    /** How colourful the cover is, 0..1. */
    val rich: Float
    private val hue2: Float
    private val rich2: Float
    private val night: Float

    init {
        val hsv = FloatArray(3)
        Color.colorToHSV(accent, hsv)
        val d = hsv[1] * hsv[2]
        hue = if (d == 0f) 230f else hsv[0]
        rich = full((d * 2.6f).coerceIn(if (album) 0.06f else 0.3f, 1f)) // a grey cover gives a quiet scene
        Color.colorToHSV(second ?: accent, hsv)
        val d2 = hsv[1] * hsv[2]
        hue2 = if (d2 == 0f) hue else hsv[0]
        rich2 = full((d2 * 2.6f).coerceIn(0.06f, 1f))
        // Nights lean a little to blue, the darker the further, so they still read as night; the hue stays the cover's.
        night = (248f - hue + 540f) % 360f - 180f
    }

    /** At night the pale colours of a soft cover came out as grey, so they are fuller; a grey cover stays grey. */
    private fun full(rich: Float) = if (lift < 1f && rich > 0.2f) rich.pow(0.55f) else rich

    /** [turn]: degrees away from the cover's hue; from [FAR] on it is the album's second colour. */
    fun c(dark: Float, s: Float = 50f, turn: Float = 0f, a: Float = 1f): Int {
        val l = if (lift == 1f) dark else 100 * (dark / 100).coerceAtLeast(0f).pow(lift)
        return if (album) { if (abs(turn) >= FAR) hsl(hue2, (s * rich2 / 100f).unit(), l / 100f, a) else hsl((hue + turn * 0.3f + 360f) % 360f, (s * rich / 100f).unit(), l / 100f, a) }
        else hsl((hue + turn * 0.7f + night * NIGHT_PULL * ((46f - l) / 34f).unit() + 720f) % 360f, s * rich / 100f, l / 100f, a)
    }

    /** [c] for the light theme: a second colour from across the wheel, seen with the first in daylight, mixes to mud, so it comes closer. */
    fun day(l: Float, s: Float, turn: Float): Int {
        if (!album || abs(turn) < FAR) return c(l, s, turn)
        val apart = (hue2 - hue + 540f) % 360f - 180f
        return hsl((hue + apart.coerceIn(-KIN, KIN) + 360f) % 360f, (s * rich2 / 100f).unit(), l / 100f, 1f)
    }

    /** A colour that is always the same, but in the album's: light things in its second one, the rest in its first. */
    fun own(colour: Int): Int {
        if (!album) return colour
        val r = Color.red(colour) / 255f; val g = Color.green(colour) / 255f; val b = Color.blue(colour) / 255f
        val most = max(r, max(g, b)); val least = min(r, min(g, b)); val l = (most + least) / 2
        if (most - least < 0.03f) return colour
        val s = (most - least) / (1 - abs(2 * l - 1)).coerceAtLeast(0.01f)
        return if (l > 0.4f) hsl(hue2, s * rich2, l, Color.alpha(colour) / 255f) else hsl(hue, s * rich, l, Color.alpha(colour) / 255f)
    }
    fun rgba(r: Int, g: Int, b: Int, a: Float) = own(com.skarif.kairos.ui.scenes.rgba(r, g, b, a))

    val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val pic = Paint(Paint.FILTER_BITMAP_FLAG)
    val path = Path()
    val box = RectF()

    /** From here on light adds to what is under it (or not). */
    fun adding(on: Boolean) {
        val m = if (on) ADD else null
        fill.xfermode = m; line.xfermode = m; pic.xfermode = m
    }

    fun Canvas.shape(colour: Int, build: Path.() -> Unit) {
        path.rewind(); path.build(); fill.shader = null; fill.color = colour; drawPath(path, fill)
    }
    fun Canvas.stroke(colour: Int, width: Float, round: Boolean = false, build: Path.() -> Unit) {
        path.rewind(); path.build()
        line.color = colour; line.strokeWidth = width; line.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        drawPath(path, line)
    }
    fun Canvas.dot(colour: Int, x: Float, y: Float, r: Float) { fill.shader = null; fill.color = colour; drawCircle(x, y, r, fill) }
    fun Canvas.oval(colour: Int, x: Float, y: Float, rx: Float, ry: Float) {
        fill.shader = null; fill.color = colour; box.set(x - rx, y - ry, x + rx, y + ry); drawOval(box, fill)
    }
    fun Canvas.block(colour: Int, x: Float, y: Float, wide: Float, tall: Float) { fill.shader = null; fill.color = colour; drawRect(x, y, x + wide, y + tall, fill) }

    /** A picture round a point; [flat] squeezes or stretches it. */
    fun Canvas.light(img: Bitmap, x: Float, y: Float, r: Float, a: Float = 1f, flat: Float = 1f) {
        if (a <= 0f) return
        pic.alpha = (a.unit() * 255).toInt()
        box.set(x - r, y - r * flat, x + r, y + r * flat)
        drawBitmap(img, null, box, pic)
        pic.alpha = 255
    }

    fun washShader(y: Float, tall: Float, vararg stops: Pair<Float, Int>) =
        LinearGradient(0f, y, 0f, y + tall, IntArray(stops.size) { stops[it].second }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP)
    fun Canvas.wash(x: Float, y: Float, wide: Float, tall: Float, vararg stops: Pair<Float, Int>) {
        fill.color = Color.BLACK; fill.shader = washShader(y, tall, *stops); drawRect(x, y, x + wide, y + tall, fill); fill.shader = null
    }

    fun stars(g: Canvas, w: Float, h: Float, n: Int) {
        repeat(n) {
            val y = r().pow(1.4f) * h
            val a = (0.2f + r() * 0.7f) * (1 - (y / h) * 0.7f)
            g.dot(rgba(255, 255, 255, a), r() * w, y, (0.1f + r().pow(3) * 0.22f) * u)
        }
    }

    /** A fir: branches that hang down, with their needles. */
    fun pine(g: Canvas, colour: Int, x: Float, y: Float, s: Float) = g.shape(colour) {
        fun odd(n: Int) = abs(sin(n * 12.9898f + x * 0.37f) * 43758.547f) % 1
        val tiers = (s / 16).roundToInt().coerceIn(14, 30) // a big one is close by
        addRect(x - s * 0.008f, y - s * 0.97f, x + s * 0.008f, y, Path.Direction.CW)
        for (side in intArrayOf(-1, 1)) for (i in 0 until tiers) {
            val k = i * 2 + (side + 1) / 2; val down = (i + 0.2f + odd(k) * 0.6f) / tiers; val from = y - s + down * s * 0.9f
            val long = s * (0.02f + down * 0.27f) * (0.65f + odd(k + 50) * 0.5f); val hang = s * (0.014f + down * 0.026f); val needles = (long / 3).roundToInt().coerceIn(3, 40)
            moveTo(x, from - s * 0.012f)
            lineTo(x + side * long, from + long * 0.42f)
            for (n in needles downTo 0) {
                val at = n * long / needles
                lineTo(x + side * at, from + at * 0.42f + hang * (0.5f + odd(k + n * 7) * 0.9f))
                if (n > 0) lineTo(x + side * (at - long / needles * 0.5f), from + at * 0.4f + hang * 0.2f)
            }
            close()
        }
    }

    /** The height of a line of hills, -1..1; it joins up with itself after 1. */
    fun hills(rough: Float): (Float) -> Float {
        val f = FloatArray(6); val p = FloatArray(6); val a = FloatArray(6)
        for (i in 0 until 6) { f[i] = i + 1 + floor(r() * (i + 1)); p[i] = r() * TAU; a[i] = rough.pow(i) }
        val all = a.sum()
        return { at -> var n = 0f; for (i in 0 until 6) n += sin(at * TAU * f[i] + p[i]) * a[i]; n / all }
    }
}

/** How far the darkest colours go from the cover's hue towards night blue (0..1). The desktop app has 0.8; here the cover leads. */
private const val NIGHT_PULL = 0.3f
/** Nights were close to black, more so under the shade that words need. Pixel art has a palette of its own. */
private const val NIGHT_LIFT = 0.76f
private const val FAR = 40f
private const val KIN = 60f

private val ADD = PorterDuffXfermode(PorterDuff.Mode.ADD)

private fun hsl(h: Float, s: Float, l: Float, a: Float): Int {
    val k = s * min(l, 1 - l)
    fun ch(n: Float): Int { val x = (n + h / 30f) % 12f; return ((l - k * max(-1f, min(min(x - 3, 9 - x), 1f))) * 255 + 0.5f).toInt().coerceIn(0, 255) }
    return Color.argb((a.unit() * 255 + 0.5f).toInt(), ch(0f), ch(8f), ch(4f))
}

internal inline fun sheet(w: Float, h: Float, draw: Canvas.() -> Unit): Bitmap {
    val b = Bitmap.createBitmap(ceil(w).toInt().coerceAtLeast(1), ceil(h).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    Canvas(b).draw()
    return b
}

/** Where scenes are painted: two threads that give way to the page and the sound, so a new song's picture never holds up its first frames. */
internal val PAINTERS = java.util.concurrent.Executors.newFixedThreadPool(2) { r ->
    Thread({ runCatching { android.os.Process.setThreadPriority(5) }; r.run() }, "scenes").apply { isDaemon = true }
}
internal val Painting = PAINTERS.asCoroutineDispatcher()

/** A soft round light. Kept as a picture: a gradient made anew for each light in each frame is slow. */
private fun glow(colour: (Float) -> Int): Bitmap = radial(128, 64f, 0f to 1f, 0.18f to 0.62f, 0.42f to 0.22f, 0.7f to 0.06f, 1f to 0f, colour = colour)

private fun radial(side: Int, r: Float, vararg stops: Pair<Float, Float>, colour: (Float) -> Int): Bitmap = sheet(side.toFloat(), side.toFloat()) {
    val m = side / 2f
    val p = Paint()
    p.shader = RadialGradient(m, m, r, IntArray(stops.size) { colour(stops[it].second) }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP)
    drawRect(0f, 0f, side.toFloat(), side.toFloat(), p)
}

/** Makes [id] ready to draw in [w] by [h] dots, in the hue of [accent] and, with an album, its [second] colour; [day] is to lie behind the app in the light theme (only the live and crayon ones have it). Slow (tens of ms): not on the main thread. */
internal fun makeScene(id: SceneId, w: Float, h: Float, accent: Int, day: Boolean = false, second: Int? = null): SceneFrame {
    @Suppress("NAME_SHADOWING") val id = if (day) id.inDay() else id
    val k = Kit(w, h, accent, second, if (day || id.kind == com.skarif.kairos.data.SceneKind.PIXEL) 1f else NIGHT_LIFT)
    return when (id) {
        SceneId.RAIN -> rain(k)
        SceneId.DRIVE -> drive(k)
        SceneId.FIRE -> fire(k)
        SceneId.LIGHTS -> lights(k)
        SceneId.DEEP -> deep(k)
        SceneId.LANTERNS -> lanterns(k)
        SceneId.ROOM, SceneId.TRAIN, SceneId.FALLS -> pixelScene(id, k)
        SceneId.TOWN, SceneId.SEA, SceneId.HILLS -> crayonScene(id, k, day)
        SceneId.OWN_LYRICS, SceneId.OWN_APP, SceneId.OWN_ZEN -> ownGif(id, w, h, day) ?: lanterns(k) // it is gone: a restored backup
        else -> LiveArt(id, k, day)
    }
}

// ---------------------------------------------------------------- a window in the rain

private class Drop(var x: Float, var y: Float, var s: Float)
private class Runner(var x: Float, var y: Float, var s: Float, var wait: Float) { var v = 0f }
private class StreetLamp(val x: Float, val y: Float, val s: Float, val k: Int, val band: Int, val a: Float)
private class Car(var x: Float, val v: Float, val k: Int)

private fun rain(o: Kit): SceneFrame = with(o) {
    val back = sheet(w, h) {
        wash(0f, 0f, w, h, 0f to c(8f, 50f, -20f), 0.5f to c(20f, 52f, -8f), 0.76f to c(34f, 58f), 1f to c(11f, 50f, -14f))
        // Houses, far out of focus.
        fill.maskFilter = BlurMaskFilter(2.8f * u, BlurMaskFilter.Blur.NORMAL)
        for (i in 0 until 9) {
            val x = (i / 8.2f - 0.06f) * w; val wide = (0.1f + r() * 0.1f) * w; val tall = (0.28f + r() * 0.4f) * h
            block(c(9 + r() * 7, 42f, -16f), x, h * 0.86f - tall, wide, tall + h * 0.2f)
        }
        fill.maskFilter = BlurMaskFilter(0.9f * u, BlurMaskFilter.Blur.NORMAL)
        for (i in 0 until 46) block(if (i % 3 == 0) c(70f, 80f, 40f, 0.34f) else rgba(255, 206, 140, 0.3f), r() * w, h * (0.44f + r() * 0.36f), 1.7f * u, 2.4f * u)
        fill.maskFilter = null
        // The wet street shines.
        val shine = glow { c(62f, 80f, 0f, it) }
        light(shine, w * 0.5f, h * 0.86f, w * 0.95f, 0.5f, 0.34f)
    }
    val warm = { a: Float -> rgba(255, 214, 160, a) }
    val tints = listOf(glow { c(66f, 95f, 0f, it) }, glow { c(72f, 90f, 24f, it) }, glow { c(60f, 90f, -40f, it) }, glow(warm))
    val disc = listOf<(Float) -> Int>({ c(66f, 92f, 0f, it) }, { c(72f, 92f, 24f, it) }, { c(60f, 92f, -40f, it) }, warm)
        .map { radial(96, 46f, 0f to 0.5f, 0.78f to 0.54f, 0.9f to 0.62f, 1f to 0f, colour = it) }
    // Far down the street many, small and bright; close by a few, wide and faint.
    val lamps = List(34) { i -> val near = (i / 33f).pow(2.4f); StreetLamp(r() * w, h * (0.66f - near * 0.34f + (r() - 0.5f) * (0.14f + near * 0.3f)), (1.5f + near * 9f + r() * 1.2f) * u, (r() * 4).toInt().coerceAtMost(3), i % 8, 0.95f - near * 0.62f) }
    val cars = List(5) { i -> Car(r() * w, (if (i % 2 == 1) 1 else -1) * (3 + r() * 4) * u, if (i % 2 == 1) 3 else 0) }
    // A drop shows the street upside down: light at its foot, dark at its top.
    val bead = sheet(64f, 64f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = washShader(0f, 64f, 0f to c(5f, 40f, -10f, 0.72f), 0.45f to c(26f, 50f, 0f, 0.42f), 0.8f to c(74f, 80f, 10f, 0.7f), 1f to c(90f, 90f, 20f, 0.9f))
        drawOval(6f, 3f, 58f, 61f, p)
        save(); rotate(-34f, 23f, 17f); oval(rgba(255, 255, 255, 0.9f), 23f, 17f, 4.5f, 3f); restore()
    }
    fun Canvas.put(x: Float, y: Float, s: Float, tall: Float = 1f) { box.set(x - s, y - s * tall, x + s, y + s * tall); drawBitmap(bead, null, box, pic) }
    val small = List(170) { Drop(r() * w, r() * h, (0.24f + r().pow(3) * 1.1f) * u) }
    val run = List(9) { Runner(r() * w, r() * h, (0.8f + r() * 0.8f) * u, r() * 5) }
    val falling = FloatArray(46 * 4)
    val fallColour = c(84f, 40f, 0f, 0.13f)
    SceneFrame { g, t, dt, p ->
        with(g) {
            drawBitmap(back, 0f, 0f, pic)
            adding(true)
            for (l in lamps) light(disc[l.k], l.x, l.y, l.s * (1 + p.kick * 0.05f), l.a * (0.5f + 0.6f * p.bands[l.band]) + p.kick * 0.12f)
            val lap = w * 1.4f
            for (x in cars) {
                x.x = ((x.x + x.v * dt + w * 0.2f) % lap + lap) % lap - w * 0.2f
                for (d in 0..1) {
                    val at = x.x + d * 3.6f * u
                    light(disc[x.k], at, h * 0.88f, 2 * u, 0.85f)
                    light(tints[x.k], at, h * 0.95f, 5 * u, 0.4f, 1.4f)
                }
            }
            // Rain behind the glass.
            for (i in 0 until 46) {
                val v = 1.1f + (i % 7) * 0.13f
                val y = ((t * v + i * 0.377f) % 1.15f) * h * 1.1f - h * 0.08f
                val x = ((i * 0.618f) % 1f) * w * 1.1f - y * 0.05f
                falling[i * 4] = x; falling[i * 4 + 1] = y; falling[i * 4 + 2] = x - 0.35f * u; falling[i * 4 + 3] = y + 7 * u
            }
            line.color = fallColour; line.strokeWidth = 0.14f * u; line.strokeCap = Paint.Cap.BUTT
            drawLines(falling, line)
            adding(false)
            for (d in small) put(d.x, d.y, d.s)
            for (d in run) {
                d.wait -= dt * (1 + p.level)
                if (d.wait < 0 && d.v < 4 * u) d.v = (12 + r() * 30) * u
                d.v *= exp(-dt * 1.4f)
                if (d.v < 3 * u && d.wait < 0) d.wait = 0.4f + r() * 2.6f
                val before = d.y
                d.y += d.v * dt
                d.x += sin(d.y / (5 * u)) * d.v * dt * 0.05f
                // It takes the drops it meets with it, and leaves small ones behind.
                for (b in small) if (abs(b.x - d.x) < d.s + b.s * 0.6f && b.y > before - d.s && b.y < d.y + d.s) {
                    d.s = min(1.9f * u, hypot(d.s, b.s * 0.35f))
                    if (r() < 0.5f) { b.x = r() * w; b.y = r() * h; b.s = (0.24f + r().pow(3) * 0.9f) * u }
                    else { b.x = d.x + (r() - 0.5f) * d.s * 0.5f; b.y = d.y - d.s * 2.4f - r() * u; b.s = (0.2f + r() * 0.22f) * u }
                }
                put(d.x, d.y, d.s, 1 + (d.v / (40 * u)).unit() * 0.6f)
                if (d.y > h + 4 * u) { d.x = r() * w; d.y = -3 * u; d.s = (0.8f + r() * 0.8f) * u; d.v = 0f; d.wait = r() * 3 }
            }
        }
    }
}

// ---------------------------------------------------------------- a road at night

private fun drive(o: Kit): SceneFrame = with(o) {
    val road = h * 0.84f
    val sky = sheet(w, h) {
        wash(0f, 0f, w, h, 0f to c(6f, 55f, -30f), 0.45f to c(16f, 55f, -16f), 0.72f to c(38f, 60f), 0.84f to c(58f, 72f, 14f), 1f to c(20f, 40f))
        stars(this, w, h * 0.6f, 150)
        light(glow { c(74f, 70f, 10f, it) }, w * 0.7f, h * 0.27f, w * 0.75f, 0.42f)
    }
    val moon = glow { c(84f, 80f, 10f, it) }
    val mx = w * 0.7f; val my = h * 0.27f; val mr = 6.4f * u
    // Strips that repeat: they are drawn twice, side by side, and pushed along. Only as tall as what is on them.
    class Strip(val img: Bitmap, val top: Float)
    fun strip(base: Float, high: Float, room: Float, colour: Int, rough: Float, more: Canvas.(Float, (Float) -> Float) -> Unit = { _, _ -> }): Strip {
        val long = ceil(w * 1.6f)
        val at = hills(rough)
        val y = { x: Float -> base - high * (0.55f + 0.45f * at(x / long)) }
        val top = max(0f, floor(base - high - room))
        return Strip(sheet(long, road - top + u) {
            translate(0f, -top)
            shape(colour) { moveTo(0f, h); var x = 0f; while (x <= long) { lineTo(x, y(x)); x += 3 }; lineTo(long, h); close() }
            more(long, y)
        }, top)
    }
    val far = strip(h * 0.76f, h * 0.26f, 0f, c(30f, 48f, -6f), 0.62f)
    val mid = strip(h * 0.8f, h * 0.17f, 0f, c(20f, 48f, -12f), 0.6f)
    val nearInk = c(11f, 46f, -18f)
    val near = strip(h * 0.835f, h * 0.08f, 13 * u, nearInk, 0.55f) { long, y ->
        for (i in 0 until 46) {
            val x = ((i + r() * 0.8f) / 46) * long; val s = (5 + r() * 8) * u
            if (x > s * 0.4f && x < long - s * 0.4f) pine(this, nearInk, x, y(x) + u, s)
        }
    }
    fun Canvas.slide(s: Strip, way: Float) {
        val x = -(way % s.img.width)
        drawBitmap(s.img, x, s.top, pic)
        if (x + s.img.width < w) drawBitmap(s.img, x + s.img.width, s.top, pic)
    }
    val warm = glow { rgba(255, 222, 168, it) }
    val red = glow { rgba(255, 70, 60, it) }
    val cu = min(u, w / 62f)
    val car = sheet(34 * cu, 14 * cu) {
        scale(cu, cu)
        for (x in floatArrayOf(8f, 25.4f)) dot(c(9f, 40f, -14f), x, 10.6f, 2.75f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = washShader(2f, 9f, 0f to c(76f, 72f, 6f), 0.5f to c(52f, 66f), 1f to c(24f, 56f, -10f))
        path.rewind()
        with(path) {
            moveTo(1.4f, 9.8f)
            cubicTo(0.8f, 7.4f, 1.4f, 6f, 4.4f, 5.6f)
            cubicTo(8f, 2.4f, 10.6f, 1.5f, 15f, 1.5f)
            cubicTo(19.4f, 1.5f, 21.4f, 3f, 24f, 5.4f)
            cubicTo(29.6f, 5.9f, 32.6f, 6.8f, 32.7f, 9f)
            quadTo(32.7f, 10.4f, 31.6f, 10.5f)
            lineTo(28.8f, 10.5f)
            arcTo(22f, 7.2f, 28.8f, 14f, 0f, -180f, false)
            lineTo(11.4f, 10.6f)
            arcTo(4.6f, 7.2f, 11.4f, 14f, 0f, -180f, false)
            lineTo(2.2f, 10.6f)
            close()
        }
        drawPath(path, p)
        shape(c(13f, 50f, -20f)) {
            moveTo(7.3f, 5.5f); cubicTo(9.6f, 3.3f, 11.4f, 2.7f, 14.4f, 2.6f); lineTo(14.4f, 5.5f); close()
            moveTo(15.4f, 2.6f); cubicTo(18.6f, 2.7f, 20f, 3.6f, 22f, 5.5f); lineTo(15.4f, 5.5f); close()
        }
        block(0xFFFF5A4C.toInt(), 1.3f, 6.9f, 1.2f, 1.3f)
        oval(0xFFFFF1D2.toInt(), 31.6f, 7.8f, 0.9f, 0.75f)
        block(c(92f, 60f, 0f, 0.5f), 4.6f, 6.1f, 19f, 0.22f)
    }
    val wheel = sheet(6 * cu, 6 * cu) {
        scale(cu, cu); translate(3f, 3f)
        dot(0xFF0B0A0E.toInt(), 0f, 0f, 2.6f)
        dot(c(72f, 24f), 0f, 0f, 1.55f)
        for (i in 0 until 5) { val a = i / 5f * TAU; stroke(0xFF0B0A0E.toInt(), 0.42f) { moveTo(0f, 0f); lineTo(kotlin.math.cos(a) * 1.6f, sin(a) * 1.6f) } }
    }
    val gap = max(46 * u, w * 0.5f)
    val tar = washShader(road - 0.6f * u, h - road + u, 0f to c(26f, 34f, -8f), 0.08f to c(12f, 32f, -14f), 1f to c(5f, 34f, -20f))
    val beam = LinearGradient(0f, 0f, 40 * cu, 0f, rgba(255, 232, 180, 1f), rgba(255, 232, 180, 0f), Shader.TileMode.CLAMP)
    val moonInk = c(93f, 70f, 8f); val crater = c(82f, 50f, 4f, 0.55f); val dash = c(82f, 60f, 10f, 0.75f); val post = c(7f, 40f, -20f)
    val craters = floatArrayOf(-0.3f, -0.2f, 0.24f, 0.28f, 0.16f, 0.32f, -0.1f, 0.45f, 0.17f, 0.3f, -0.45f, 0.13f)
    var way = 0f
    SceneFrame { g, t, dt, p ->
        with(g) {
            way += dt * u * (30 + 22 * p.level)
            drawBitmap(sky, 0f, 0f, pic)
            light(moon, mx, my, mr * (3.6f + p.kick * 0.5f), 0.6f)
            dot(moonInk, mx, my, mr)
            for (i in 0 until 4) dot(crater, mx + craters[i * 3] * mr, my + craters[i * 3 + 1] * mr, craters[i * 3 + 2] * mr)
            slide(far, way * 0.05f); slide(mid, way * 0.13f); slide(near, way * 0.42f)
            fill.color = Color.BLACK; fill.shader = tar; drawRect(0f, road - 0.6f * u, w, h, fill); fill.shader = null
            var x = -(way % (12 * u))
            while (x < w) { block(dash, x, road + (h - road) * 0.52f, 5.4f * u, 0.5f * u); x += 12 * u }
            val cx = w * 0.4f - 17 * cu
            val cy = road + (h - road) * 0.4f - 13.2f * cu + sin(t * 7) * 0.05f * cu - p.kick * 0.32f * cu
            // Street lamps, and what they light as they pass.
            adding(true)
            x = -(way % gap)
            while (x < w + gap) {
                light(warm, x - 5 * u, road - 25 * u, (8 + p.kick * 2) * u, 0.85f)
                light(warm, x - 5 * u, road + 3 * u, 17 * u, 0.32f + p.kick * 0.16f, 0.24f)
                x += gap
            }
            // The beam.
            val bx = cx + 31.6f * cu; val by = cy + 7.8f * cu
            save(); translate(bx, by)
            path.rewind(); path.moveTo(0f, -0.5f * cu); path.lineTo(40 * cu, -4 * cu); path.lineTo(40 * cu, 8 * cu); path.lineTo(0f, 0.6f * cu); path.close()
            fill.shader = beam; fill.color = rgba(0, 0, 0, 0.42f + p.kick * 0.2f); drawPath(path, fill); fill.shader = null
            restore()
            light(warm, bx, by, 4 * cu, 0.9f)
            light(red, cx + 1.6f * cu, by, (3.6f + p.kick * 1.6f) * cu, 0.9f)
            adding(false)
            x = -(way % gap)
            while (x < w + gap) {
                val at = x
                stroke(post, 0.55f * u) { moveTo(at, road + 0.6f * u); lineTo(at, road - 23 * u); quadTo(at, road - 26 * u, at - 5 * u, road - 25.4f * u) }
                x += gap
            }
            oval(rgba(0, 0, 0, 0.4f), cx + 17 * cu, cy + 13.4f * cu, 16 * cu, 1.1f * cu)
            drawBitmap(car, cx, cy, pic)
            val turn = Math.toDegrees((way / (2.6f * cu)).toDouble()).toFloat() % 360f
            for (i in 0..1) {
                save(); translate(cx + (if (i == 0) 8f else 25.4f) * cu, cy + 10.7f * cu + p.kick * 0.2f * cu); rotate(turn)
                drawBitmap(wheel, -3 * cu, -3 * cu, pic)
                restore()
            }
        }
    }
}

// ---------------------------------------------------------------- a cat by the campfire

private class Spark(var x: Float, var y: Float, val vx: Float, var vy: Float, val long: Float) { var age = 0f }

private fun fire(o: Kit): SceneFrame = with(o) {
    val ground = h * 0.8f
    val s = min(u, w / 70f)
    val fx = w * 0.54f; val fy = ground + 4 * s
    val back = sheet(w, h) {
        wash(0f, 0f, w, h, 0f to c(5f, 50f, -26f), 0.5f to c(12f, 50f, -14f), 0.82f to c(27f, 48f, -4f), 1f to c(10f, 40f))
        // The milky way.
        val haze = glow { c(66f, 60f, 24f, it) }; val pale = glow { c(82f, 40f, 0f, it) }
        for (i in 0 until 26) { val at = i / 25f; light(if (i % 3 == 0) pale else haze, w * (0.02f + at * 0.96f) + (r() - 0.5f) * 10 * u, h * (0.46f - at * 0.4f) + (r() - 0.5f) * 8 * u, (13 + r() * 14) * u, 0.13f) }
        stars(this, w, h * 0.7f, 260)
        val ridge = hills(0.6f)
        shape(c(16f, 44f, -10f)) { moveTo(0f, h); var x = 0f; while (x <= w) { lineTo(x, h * 0.68f - h * 0.09f * ridge((x / w) * 0.7f)); x += 4 }; lineTo(w, h); close() }
        fun wood(n: Int, tall: Float, ink: Int, y: Float) {
            for (i in 0 until n) {
                val x = ((i + r()) / n) * w
                if (tall < 20 || abs(x - fx) > w * 0.22f) pine(this, ink, x, y + u, tall * (0.65f + r() * 0.6f) * u)
            }
            block(ink, 0f, y, w, h)
        }
        wood(26, 15f, c(10f, 42f, -14f), ground - 1.5f * u)
        wood(13, 28f, c(6f, 40f, -18f), ground)
        wash(0f, ground, w, h - ground, 0f to c(9f, 36f, -10f), 1f to c(4f, 36f, -20f))
        val deep = h - ground
        repeat(2600) { // earth, needles and small stones; the ones near the fire are lit
            val y = ground + r().pow(1.5f) * deep; val x = r() * w; val near = exp(-hypot((x - fx) / (24 * s), (y - fy) / (9 * s)))
            val big = (0.1f + r().pow(4) * 0.5f) * u * (0.5f + (y - ground) / deep)
            block(if (r() < 0.5f) rgba(0, 0, 0, 0.35f) else if (r() < 0.25f + near) rgba(255, 156, 82, 0.05f + near * 0.42f * r()) else c(18f, 30f, -8f, 0.5f), x, y, big * (1 + r() * 2.5f), big * 0.55f)
        }
        for (k in 0 until 6) repeat(200) { // grass, darker and taller the closer it is
            val x = r() * w; val y = ground + deep * k / 5; val tall = (1.4f + k * 0.5f) * u * (0.4f + r() * 0.6f)
            stroke(c(9f - k, 36f, -12f), 0.2f * u) { moveTo(x, y); lineTo(x + (r() - 0.5f) * tall * 0.7f, y - tall) }
        }
        repeat(420) { // blades that catch the light, fewer the further from the fire
            val off = (r() + r() - 1) * 40 * s; val x = fx + off; val y = ground + r() * deep
            stroke(rgba(255, 158, 78, 0.34f * (1 - abs(off) / (40 * s)) * r()), 0.16f * u) { moveTo(x, y); lineTo(x + (r() - 0.5f) * u, y - (0.6f + r() * 1.4f) * u) }
        }
        // The tent, lit from inside.
        val tx = fx - 25 * s; val ty = ground + 1.4f * s
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(tx - 10 * s, 0f, tx + 12 * s, 0f, c(20f, 50f), c(52f, 70f, 8f), Shader.TileMode.CLAMP)
        path.rewind(); path.moveTo(tx - 11 * s, ty); path.lineTo(tx, ty - 14 * s); path.lineTo(tx + 11 * s, ty); path.close(); drawPath(path, p)
        shape(rgba(255, 206, 128, 1f)) { moveTo(tx - s, ty); lineTo(tx + 1.4f * s, ty - 11 * s); lineTo(tx + 6 * s, ty); close() }
        // Its cloth: a weave, and folds that run down from the top.
        save(); path.rewind(); path.moveTo(tx - 11 * s, ty); path.lineTo(tx, ty - 14 * s); path.lineTo(tx + 11 * s, ty); path.close(); clipPath(path)
        repeat(40) {
            val x = tx + (r() * 22 - 11) * s
            stroke(if (r() < 0.5f) rgba(255, 226, 180, 0.05f + r() * 0.08f) else rgba(20, 8, 20, 0.08f + r() * 0.14f), (0.1f + r() * 0.5f) * s) { moveTo(tx, ty - 14 * s); quadTo((tx + x) / 2 + (r() - 0.5f) * 2 * s, ty - 6 * s, x, ty) }
        }
        for (i in 0 until 900) block(if (i % 2 == 1) rgba(255, 240, 210, 0.05f) else rgba(10, 4, 16, 0.09f), tx + (r() * 22 - 11) * s, ty - r() * 14 * s, 0.12f * s, 0.5f * s)
        restore()
        // Stones around the fire, lit from its side.
        for (i in 0 until 11) {
            val k = i / 11f * TAU; val x = fx + cos(k) * 9.6f * s; val y = fy + 1.2f * s + sin(k) * 2.4f * s; val big = (1 + r() * 0.6f) * s
            p.shader = RadialGradient(x - cos(k) * big * 0.9f, y - big * 0.5f, big * 2, intArrayOf(rgba(236, 146, 84, 1f), rgba(124, 74, 54, 1f), c(12f, 20f, -8f), c(5f, 20f, -8f)), floatArrayOf(0f, 0.35f, 0.75f, 1f), Shader.TileMode.CLAMP)
            path.rewind()
            for (n in 0 until 9) { val at = n / 9f * TAU; val px = x + cos(at) * big * (1.05f + r() * 0.3f); val py = y + sin(at) * big * (0.7f + r() * 0.22f); if (n == 0) path.moveTo(px, py) else path.lineTo(px, py) }
            path.close(); drawPath(path, p)
            for (n in 0 until 16) block(if (n % 2 == 1) rgba(255, 206, 160, 0.14f) else rgba(0, 0, 0, 0.25f), x + (r() - 0.5f) * big * 1.6f, y + (r() - 0.5f) * big, 0.16f * s, 0.12f * s)
        }
    }
    val hot = glow { rgba(255, 168, 74, it) }
    fun Canvas.tongue(x: Float, wide: Float, tall: Float, sway: Float, colour: Int) = shape(colour) {
        moveTo(x - wide, fy)
        cubicTo(x - wide * 1.25f, fy - tall * 0.42f, x - wide * 0.1f + sway * 0.4f, fy - tall * 0.5f, x + sway, fy - tall)
        cubicTo(x + wide * 0.35f + sway * 0.5f, fy - tall * 0.52f, x + wide * 1.25f, fy - tall * 0.4f, x + wide, fy)
        quadTo(x, fy + wide * 0.4f, x - wide, fy)
        close()
    }
    // The logs have bark, and embers in their cracks.
    val logs = sheet(20 * s, 9 * s) {
        translate(10 * s, 4.5f * s)
        for (k in intArrayOf(-1, 1)) {
            fun Canvas.along(from: Float, to: Float, off: Float, end: Float, colour: Int, wide: Float) = stroke(colour, wide * s, round = true) {
                moveTo((-k * 7 + k * 12 * from + off * 0.25f * k) * s, (1.4f - 2.8f * from + off) * s); lineTo((-k * 7 + k * 12 * to + end * 0.25f * k) * s, (1.4f - 2.8f * to + end) * s)
            }
            along(0f, 1f, 0f, 0f, 0xFF120A09.toInt(), 2.2f); along(0f, 1f, -0.25f, -0.25f, 0xFF2A1710.toInt(), 1.5f); along(0f, 1f, -0.6f, -0.6f, 0xFF5A2F1A.toInt(), 0.6f)
            repeat(70) {
                val n = r() * 0.96f; val off = (r() - 0.5f) * 1.8f; val burns = abs(n - 0.55f) < 0.3f && r() < 0.4f
                val ink = if (burns) rgba(255, (90 + r() * 90).toInt(), 30, 0.4f + r() * 0.5f) else if (r() < 0.6f) rgba(4, 2, 2, 0.7f) else rgba(150, 86, 50, 0.35f)
                along(n, n + 0.04f + r() * 0.08f, off, off + (r() - 0.5f) * 0.2f, ink, 0.06f + r() * 0.14f)
            }
        }
    }
    // Flames are soft: they are drawn small, and stretched. Two in turn: the one on screen is never painted on.
    val bw = 26 * s; val bh = 34 * s
    val blazes = List(2) { sheet(bw / 2.6f + 1, bh / 2.6f + 1) {} }
    val onto = blazes.map { b -> Canvas(b).apply { scale(b.width / bw, b.height / bh); translate(bw / 2 - fx, bh * 0.92f - fy) } }
    val flames = RectF(fx - bw / 2, fy - bh * 0.92f, fx + bw / 2, fy + bh * 0.08f)
    var turn = 0
    val sparks = ArrayList<Spark>()
    var owed = 0f; var felt = 0f
    val fur = 0xFF0C0910.toInt()
    fun Canvas.cat(t: Float, p: ScenePulse) {
        val x = fx + 18 * s; val y = ground + 4.6f * s; val nod = p.kick * 0.5f * s
        val flick = sin(t * 1.3f) * 2.4f * s
        stroke(fur, 1.7f * s, round = true) { moveTo(x + 3 * s, y - 0.8f * s); cubicTo(x + 9 * s, y, x + 9 * s, y - 5 * s, x + 8 * s + flick, y - 8 * s) }
        shape(fur) {
            moveTo(x - 4 * s, y); cubicTo(x - 4.4f * s, y - 6 * s, x - 3 * s, y - 9 * s, x - 0.6f * s, y - 9.6f * s)
            cubicTo(x + 4 * s, y - 8 * s, x + 5.4f * s, y - 3 * s, x + 4.4f * s, y); close()
        }
        val hx = x - 1.6f * s; val hy = y - 11 * s + nod
        oval(fur, hx, hy, 3.5f * s, 3 * s)
        for (k in intArrayOf(-1, 1)) shape(fur) { moveTo(hx + k * 0.7f * s, hy - 2.4f * s); lineTo(hx + k * 2.8f * s, hy - 5.4f * s); lineTo(hx + k * 3.4f * s, hy - 0.8f * s); close() }
        // The fire's light on its side.
        val rim = rgba(255, 170, 84, 0.6f + p.level * 0.4f)
        stroke(rim, 0.42f * s, round = true) { moveTo(x - 4 * s, y - 0.6f * s); cubicTo(x - 4.4f * s, y - 6 * s, x - 3.2f * s, y - 8.2f * s, x - 2.6f * s, y - 8.6f * s) }
        box.set(hx - 3.4f * s, hy - 2.9f * s, hx + 3.4f * s, hy + 2.9f * s)
        drawArc(box, 126f, 103f, false, line)
    }
    val outer = rgba(236, 84, 26, 0.5f); val inner = rgba(255, 164, 48, 0.62f); val core = rgba(255, 236, 170, 0.8f)
    SceneFrame { g, t, dt, p ->
        with(g) {
            drawBitmap(back, 0f, 0f, pic)
            val wild = 0.62f + 0.42f * p.level + 0.3f * p.kick
            adding(true)
            light(hot, fx, fy - 6 * s, (38 + 9 * wild + sin(t * 9) * 0.8f) * s, 0.4f * wild + 0.14f)
            light(hot, fx, fy + s, 34 * s, 0.4f * wild, 0.2f)
            adding(false)
            drawBitmap(logs, fx - 10 * s, fy - 4.5f * s, pic)
            adding(true)
            fun wave(k: Int, v: Float) = sin(t * v + k * 2.3f) + 0.5f * sin(t * v * 1.9f + k)
            turn = 1 - turn
            blazes[turn].eraseColor(0)
            with(onto[turn]) {
                for (k in 0 until 5) tongue(fx + (k - 2) * 2.1f * s, (3.1f - abs(k - 2) * 0.5f) * s, (15 - abs(k - 2) * 3.6f) * s * wild * (0.82f + 0.16f * wave(k, 5.2f) + 0.24f * p.bands[k]), wave(k, 3.1f) * 1.5f * s, outer)
                for (k in 0 until 7) { // licks that come loose and go out
                    val up = (t * (0.7f + k % 3 * 0.17f) + k * 0.37f) % 1; val x = fx + (sin(k * 2.7f) * 3.4f * (1 - up) + wave(k, 2.6f) * 0.9f) * s; val big = (1 - up) * (1.1f + k % 2 * 0.5f) * s
                    light(hot, x, fy - (5 + up * 15 * wild) * s, big * 1.5f, sin(up * TAU / 2) * 0.7f, 2.2f)
                }
                for (k in 0 until 3) tongue(fx + (k - 1) * 2 * s, 2.3f * s, (10.5f - abs(k - 1) * 2.8f) * s * wild * (0.84f + 0.18f * wave(k + 7, 6.4f)), wave(k + 3, 4f) * 1.1f * s, inner)
                tongue(fx, 1.8f * s, 6 * s * wild * (0.9f + 0.1f * wave(2, 8f)), wave(5, 5f) * 0.5f * s, core)
            }
            drawBitmap(blazes[turn], null, flames, pic)
            owed += dt * (5 + 9 * p.level) + if (p.kick > felt + 0.12f) 6f else 0f
            felt = p.kick
            while (owed > 1) {
                if (sparks.size < 90) sparks += Spark(fx + (r() - 0.5f) * 6 * s, fy - 5 * s, (r() - 0.5f) * 7 * s, -(9 + r() * 17) * s, 1.2f + r() * 2.2f)
                owed--
            }
            for (i in sparks.indices.reversed()) {
                val k = sparks[i]
                k.age += dt
                k.x += (k.vx + sin(t * 3 + i) * 3 * s) * dt
                k.y += k.vy * dt
                k.vy *= exp(-dt * 0.35f)
                if (k.age > k.long) sparks.removeAt(i) else light(hot, k.x, k.y, 1.05f * s, (1 - k.age / k.long) * 1.2f)
            }
            adding(false)
            cat(t, p)
        }
    }
}

// ---------------------------------------------------------------- northern lights over a lake

private class Shot(val x: Float, val y: Float) { var age = 0f }

private fun lights(o: Kit): SceneFrame = with(o) {
    val shore = floor(h * 0.7f)
    val sky = sheet(w, shore) {
        wash(0f, 0f, w, shore, 0f to c(4f, 60f, -34f), 0.6f to c(10f, 55f, -20f), 1f to c(22f, 50f, -8f))
        stars(this, w, shore, 190)
    }
    val at = hills(0.66f); val low = hills(0.6f)
    val land = sheet(w, shore) {
        shape(c(12f, 40f, -20f)) { moveTo(0f, shore); var x = 0f; while (x <= w) { lineTo(x, shore - h * (0.13f + 0.09f * at((x / w) * 0.8f))); x += 3 }; lineTo(w, shore); close() }
        val ink = c(5f, 40f, -26f)
        shape(ink) { moveTo(0f, shore); var x = 0f; while (x <= w) { lineTo(x, shore - h * (0.03f + 0.025f * low(x / w))); x += 3 }; lineTo(w, shore); close() }
        repeat(40) { val x = r() * w; pine(this, ink, x, shore - h * 0.015f, (3 + r() * 7 * (0.5f + abs(x / w - 0.5f))) * u) }
        // A hut with its lamp on.
        val x = w * 0.27f; val wall = c(3f, 40f, -26f)
        block(wall, x, shore - 5 * u, 6 * u, 4.6f * u)
        shape(wall) { moveTo(x - u, shore - 4.8f * u); lineTo(x + 3 * u, shore - 8 * u); lineTo(x + 7 * u, shore - 4.8f * u); close() }
        block(rgba(255, 206, 130, 1f), x + 2.1f * u, shore - 3.9f * u, 1.7f * u, 1.6f * u)
    }
    // The curtains are worked out small, dot by dot, and stretched, which also makes them soft.
    val small = 5
    val vw = ceil(w / small).toInt().coerceAtLeast(2); val vh = ceil(shore / small).toInt().coerceAtLeast(2)
    val veil = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
    val dots = IntArray(vw * vh)
    val red = FloatArray(dots.size); val green = FloatArray(dots.size); val blue = FloatArray(dots.size)
    val inks = intArrayOf(c(60f, 95f, 0f), c(66f, 92f, 34f), c(62f, 90f, -46f))
    /** How bright a ray is from its top (0) to its foot (1). */
    fun ray(v: Float, k: Int): Float { val m = 0.26f + k * 0.03f; return when { v < 0.55f -> m * v / 0.55f; v < 0.9f -> m + (0.85f - m) * (v - 0.55f) / 0.35f; else -> 0.85f * (1 - v) / 0.1f } }
    val rays = Array(3) { k -> FloatArray(65) { ray(it / 64f, k) } }
    val deep = h - shore
    val strip = max(2f, floor(0.8f * u + 0.5f))
    val water = washShader(shore, deep, 0f to c(60f, 70f, 0f, 0.1f), 0.1f to c(10f, 50f, -20f, 0.1f), 1f to c(4f, 60f, -30f, 0.5f))
    val lake = c(7f, 55f, -24f)
    val src = Rect(); val dst = RectF()
    var shot: Shot? = null; var next = 4f; var felt = 0f
    SceneFrame { g, t, dt, p ->
        red.fill(0f); green.fill(0f); blue.fill(0f)
        for (k in 0 until 3) {
            val cr = Color.red(inks[k]).toFloat(); val cg = Color.green(inks[k]).toFloat(); val cb = Color.blue(inks[k]).toFloat()
            for (x in 0 until vw) {
                val s = x / vw.toFloat() * (w / h) * 1.2f + k * 3.1f
                val foot = 0.62f - k * 0.11f + 0.1f * sin(s * 2.1f + t * 0.21f + k) + 0.06f * sin(s * 4.7f - t * 0.34f) + 0.02f * sin(s * 11 + t * 0.8f)
                val tall = 0.5f + 0.16f * sin(s * 3.3f + t * 0.4f + k * 2) + 0.18f * p.band(x / vw.toFloat())
                val a = ((0.46f + 0.26f * sin(s * 9 + t * 0.9f + k) + 0.16f * sin(s * 23 - t * 1.7f) + 0.34f * p.level + 0.2f * p.kick) * (if (k > 0) 0.75f else 1.05f)).unit()
                if (a <= 0f) continue
                val top = (foot - tall) * vh; val long = tall * vh
                var y = max(0, ceil(top - 0.5f).toInt()); val end = min(vh - 1, (top + long - 0.5f).toInt())
                while (y <= end) {
                    val v = a * rays[k][((y + 0.5f - top) / long * 64).toInt().coerceIn(0, 64)]
                    val i = y * vw + x
                    red[i] += cr * v; green[i] += cg * v; blue[i] += cb * v
                    y++
                }
            }
        }
        for (c in arrayOf(red, green, blue)) soften(c, vw, vh)
        for (i in dots.indices) dots[i] = (0xFF shl 24) or (min(255f, red[i]).toInt() shl 16) or (min(255f, green[i]).toInt() shl 8) or min(255f, blue[i]).toInt()
        veil.setPixels(dots, 0, vw, 0, 0, vw, vh)
        with(g) {
            drawBitmap(sky, 0f, 0f, pic)
            adding(true); dst.set(0f, 0f, w, shore); drawBitmap(veil, null, dst, pic); adding(false)
            next -= dt
            if (shot == null && (next < 0 || (p.kick > 0.92f && felt < 0.5f && next < 6))) { shot = Shot(w * (0.1f + r() * 0.6f), h * (0.05f + r() * 0.18f)); next = 9 + r() * 8 }
            felt = p.kick
            shot?.let { m ->
                m.age += dt / 0.8f
                val x = m.x + m.age * 40 * u; val y = m.y + m.age * 15 * u
                line.shader = LinearGradient(x, y, x - 17 * u, y - 6.4f * u, rgba(255, 255, 255, sin(m.age.unit() * PI.toFloat())), rgba(255, 255, 255, 0f), Shader.TileMode.CLAMP)
                line.color = Color.WHITE; line.strokeWidth = 0.42f * u
                drawLine(x, y, x - 17 * u, y - 6.4f * u, line)
                line.shader = null
                if (m.age > 1) shot = null
            }
            drawBitmap(land, 0f, 0f, pic)
            // The lake: the same picture upside down, in strips that sway.
            block(lake, 0f, shore, w, deep)
            pic.alpha = 205
            var y = 0f
            while (y < deep) {
                val from = max(0f, shore - (y / deep) * shore * 0.8f - strip)
                val sway = sin(y / (1.5f * u) + t * 1.7f) * (0.25f + (y / deep) * 1.5f) * u
                dst.set(sway - 2 * u, shore + y, sway + w + 2 * u, shore + y + strip)
                src.set(0, from.toInt(), sky.width, (from + strip).toInt().coerceAtMost(sky.height))
                drawBitmap(sky, src, dst, pic)
                drawBitmap(land, src, dst, pic)
                val v = (from / small).toInt().coerceIn(0, vh - 1)
                src.set(0, v, vw, v + 1)
                adding(true); drawBitmap(veil, src, dst, pic); adding(false)
                y += strip
            }
            pic.alpha = 255
            fill.color = Color.BLACK; fill.shader = water; drawRect(0f, shore, w, h, fill); fill.shader = null
        }
    }
}

/** A small blur both ways, in place, so the stretched curtains show no steps. */
private fun soften(a: FloatArray, w: Int, h: Int) {
    for (y in 0 until h) {
        var before = a[y * w]
        for (x in 0 until w - 1) { val i = y * w + x; val now = a[i]; a[i] = (before + 2 * now + a[i + 1]) / 4; before = now }
    }
    for (x in 0 until w) {
        var before = a[x]
        for (y in 0 until h - 1) { val i = y * w + x; val now = a[i]; a[i] = (before + 2 * now + a[i + w]) / 4; before = now }
    }
}

// ---------------------------------------------------------------- jellyfish

private class Jelly(var x: Float, var y: Float, val s: Float, val at: Float, val turn: Float, val tilt: Float, val bell: Shader, val inner: Int, val outer: Int, val rib: Int) { var push = 0f }
private class Mote(var x: Float, var y: Float, val v: Float, val s: Float, val at: Float)
private class Weed(val x: Float, val tall: Float, val at: Float, val s: Float)

private fun deep(o: Kit): SceneFrame = with(o) {
    val back = sheet(w, h) {
        wash(0f, 0f, w, h, 0f to c(34f, 66f, 8f), 0.35f to c(18f, 66f), 1f to c(4f, 66f, -24f))
        val bed = hills(0.6f)
        shape(c(3f, 60f, -26f)) { moveTo(0f, h); var x = 0f; while (x <= w) { lineTo(x, h * 0.95f - h * 0.03f * bed(x / w)); x += 4 }; lineTo(w, h); close() }
    }
    val shine = glow { c(74f, 95f, 6f, it) }
    val sizes = floatArrayOf(7.4f, 4.8f, 6f, 3.4f, 4.2f, 2.8f); val turns = floatArrayOf(0f, 40f, -34f, 18f, -58f, 8f)
    val jelly = List(6) { i ->
        val s = sizes[i] * min(u, w / 46f); val turn = turns[i]
        Jelly(
            ((i * 0.618f + 0.22f) % 1f) * w, (0.16f + ((i * 0.37f) % 1f) * 0.66f) * h, s, r() * TAU, turn, (r() - 0.5f) * 0.4f,
            RadialGradient(0f, -s * 0.4f, s * 1.3f, intArrayOf(c(88f, 90f, turn, 0.78f), c(64f, 88f, turn, 0.42f), c(56f, 88f, turn, 0.2f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP),
            c(78f, 85f, turn, 0.42f), c(78f, 85f, turn, 0.24f), c(92f, 90f, turn, 0.34f),
        )
    }
    val dust = List(70) { Mote(r() * w, r() * h, (0.4f + r() * 1.6f) * u, (0.25f + r().pow(2) * 0.7f) * u, r() * TAU) }
    val weed = List(16) { Weed(r() * w, (8 + r() * 20) * u, r() * TAU, (0.5f + r() * 0.7f) * u) }
    val shaft = LinearGradient(0f, 0f, 0f, h * 0.86f, c(80f, 80f, 10f, 1f), c(80f, 80f, 10f, 0f), Shader.TileMode.CLAMP)
    val weedInk = c(6f, 55f, -20f)
    val ribs = floatArrayOf(-0.55f, -0.2f, 0.2f, 0.55f)
    var felt = 0f
    SceneFrame { g, t, dt, p ->
        with(g) {
            drawBitmap(back, 0f, 0f, pic)
            adding(true)
            for (i in 0 until 6) {
                val x = w * (0.02f + i * 0.19f) + sin(t * 0.17f + i * 2) * 7 * u
                path.rewind(); path.moveTo(x, 0f); path.lineTo(x + (5 + i) * u, 0f); path.lineTo(x + (22 + i * 3) * u, h * 0.86f); path.lineTo(x + 6 * u, h * 0.86f); path.close()
                fill.shader = shaft; fill.color = rgba(0, 0, 0, 0.1f + 0.07f * sin(t * 0.5f + i * 1.7f) + 0.08f * p.level)
                drawPath(path, fill); fill.shader = null
            }
            for (d in dust) {
                d.y -= d.v * dt
                if (d.y < -u) { d.y = h + u; d.x = r() * w }
                light(shine, d.x + sin(t * 0.7f + d.at) * u, d.y, d.s * 1.6f, 0.25f + 0.3f * sin(t + d.at) + p.kick * 0.25f)
            }
            adding(false)
            for (k in weed) {
                val sway = sin(t * 0.8f + k.at) * k.tall * 0.2f
                stroke(weedInk, k.s, round = true) { moveTo(k.x, h); cubicTo(k.x + k.tall * 0.1f, h - k.tall * 0.4f, k.x - sway, h - k.tall * 0.7f, k.x + sway, h - k.tall) }
            }
            val hit = p.kick > felt + 0.12f
            felt = p.kick
            adding(true)
            for ((i, j) in jelly.withIndex()) {
                if (hit && i % 2 == t.toInt() % 2) j.push = 1f
                j.push *= exp(-dt * 1.7f)
                val idle = 0.5f + 0.5f * sin(t * 1.15f + j.at)
                val shut = (j.push * 0.8f + idle * 0.32f).unit() // how far the bell is drawn in
                j.y -= (0.7f + j.push * 5.5f) * u * dt
                j.x += sin(t * 0.3f + j.at) * 0.7f * u * dt
                if (j.y < -j.s * 5) { j.y = h + j.s * 2; j.x = (0.08f + r() * 0.84f) * w }
                val wide = j.s * (1.16f - shut * 0.34f); val tall = j.s * (0.92f + shut * 0.3f)
                light(shine, j.x, j.y, j.s * (2.6f + j.push), 0.26f + j.push * 0.3f)
                save()
                translate(j.x, j.y)
                rotate(Math.toDegrees((j.tilt + sin(t * 0.4f + j.at) * 0.12f).toDouble()).toFloat())
                for (k in 0 until 9) {
                    val x = ((k - 4) / 4f) * wide * 0.8f; val inside = k in 3..5
                    val long = j.s * (if (inside) 2.1f else 3f) * (1 + shut * 0.18f)
                    fun sway(n: Float) = sin(t * 1.6f - n * 2.4f + j.at + k * 0.5f) * j.s * 0.34f * n
                    stroke(if (inside) j.inner else j.outer, j.s * (if (inside) 0.13f else 0.045f), round = true) {
                        moveTo(x, tall * 0.1f); cubicTo(x + sway(0.4f), long * 0.36f, x * 0.7f + sway(0.9f), long * 0.7f, x * 0.6f + sway(1.5f), long)
                    }
                }
                path.rewind()
                path.moveTo(-wide, tall * 0.12f)
                path.cubicTo(-wide * 1.06f, -tall * 1.25f, wide * 1.06f, -tall * 1.25f, wide, tall * 0.12f)
                for (k in 0 until 6) { val x = wide - ((k + 1) / 6f) * wide * 2; path.quadTo(x + wide / 6, tall * 0.34f, x, tall * 0.12f) }
                fill.color = Color.BLACK; fill.shader = j.bell; drawPath(path, fill); fill.shader = null
                for (k in ribs) stroke(j.rib, j.s * 0.05f, round = true) { moveTo(k * wide * 0.4f, -tall * 0.78f); quadTo(k * wide * 1.1f, -tall * 0.4f, k * wide * 1.2f, tall * 0.1f) }
                restore()
            }
            adding(false)
        }
    }
}

// ---------------------------------------------------------------- sky lanterns over a village

private class Lantern(var x: Float, var y: Float, val z: Float, val at: Float)

private fun lanterns(o: Kit): SceneFrame = with(o) {
    val shore = h * 0.82f
    val warm = glow { rgba(255, 176, 92, it) }
    val back = sheet(w, h) {
        wash(0f, 0f, w, h, 0f to c(8f, 55f, -34f), 0.4f to c(20f, 52f, -20f), 0.7f to c(42f, 55f), 0.82f to c(62f, 70f, 16f), 0.821f to c(22f, 46f, -6f), 1f to c(6f, 50f, -26f))
        stars(this, w, h * 0.5f, 100)
        fun ridge(y: Float, high: Float, ink: Int) {
            val at = hills(0.58f)
            shape(ink) { moveTo(0f, shore); var x = 0f; while (x <= w) { lineTo(x, min(shore, h * y - h * high * (0.45f + 0.55f * at((x / w) * 0.8f)))); x += 3 }; lineTo(w, shore); close() }
        }
        ridge(0.78f, 0.17f, c(27f, 42f, -10f)); ridge(0.81f, 0.09f, c(16f, 42f, -18f))
        val wall = c(8f, 44f, -24f)
        for (i in 0 until 17) {
            val x = ((i + r() * 0.6f) / 17) * w; val wide = (3.4f + r() * 2.6f) * u; val tall = (2.6f + r() * 3) * u
            block(wall, x, shore - tall, wide, tall)
            shape(wall) {
                moveTo(x - 0.8f * u, shore - tall); quadTo(x + wide / 2, shore - tall - 1.4f * u, x + wide / 2, shore - tall - 2.8f * u)
                quadTo(x + wide / 2, shore - tall - 1.4f * u, x + wide + 0.8f * u, shore - tall); close()
            }
            if (r() < 0.8f) { block(rgba(255, 202, 126, 0.95f), x + wide * 0.3f, shore - tall * 0.62f, 0.9f * u, 1.1f * u); light(warm, x + wide * 0.38f, shore + 2.4f * u, 3 * u, 0.3f, 1.6f) }
        }
    }
    val paper = sheet(80f, 100f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(40f, 80f, 84f, intArrayOf(own(0xFFFFFBE0.toInt()), own(0xFFFFDF8E.toInt()), own(0xFFF7923C.toInt()), own(0xFFB5421F.toInt())), floatArrayOf(0f, 0.25f, 0.6f, 1f), Shader.TileMode.CLAMP)
        path.rewind()
        with(path) { moveTo(22f, 94f); cubicTo(4f, 58f, 2f, 8f, 24f, 5f); quadTo(40f, 0f, 56f, 5f); cubicTo(78f, 8f, 76f, 58f, 58f, 94f); quadTo(40f, 99f, 22f, 94f); close() }
        drawPath(path, p)
        for (x in intArrayOf(-14, 0, 14)) stroke(rgba(120, 40, 20, 0.32f), 1.6f) { moveTo(40 + x * 0.7f, 4f); quadTo(40 + x * 1.7f, 50f, 40 + x * 0.8f, 95f) }
    }
    val up = List(34) { val y = r() * shore * 1.05f; Lantern(r() * w, y, 0.22f + r().pow(1.8f) * 0.78f, r() * TAU) }.sortedBy { it.z }
    val ripple = c(78f, 70f, 10f, 0.13f)
    val ripples = FloatArray(22 * 4)
    var felt = 0f; var lift = 0f
    SceneFrame { g, t, dt, p ->
        if (p.kick > felt + 0.12f) lift = 1f
        felt = p.kick
        lift *= exp(-dt * 2)
        with(g) {
            drawBitmap(back, 0f, 0f, pic)
            for (l in up) {
                l.y -= (1.1f + 3.3f * l.z) * (1 + lift * 1.5f) * u * dt
                l.x += sin(t * 0.35f + l.at) * l.z * 0.9f * u * dt
                if (l.y < -10 * u) { l.x = r() * w; l.y = shore + 4 * u * l.z }
                val s = 5.4f * l.z * u; val on = 0.72f + 0.1f * sin(t * 6 + l.at * 9) + 0.35f * p.kick; val near = ((shore + 2 * u - l.y) / (9 * u)).unit()
                adding(true)
                light(warm, l.x, l.y + s * 0.3f, s * (2.7f + p.kick * 0.5f), 0.55f * on * near)
                // And on the water.
                val down = shore + (shore - l.y) * 0.2f
                if (down < h) light(warm, l.x + sin(t * 2 + l.at) * 0.6f * u, down, s * 1.1f, 0.42f * on * near * (1 - (down - shore) / (h - shore)), 1.9f)
                adding(false)
                save()
                translate(l.x, l.y); rotate(Math.toDegrees((sin(t * 0.8f + l.at) * 0.09f).toDouble()).toFloat())
                pic.alpha = (near * (0.62f + l.z * 0.5f).unit() * 255).toInt()
                box.set(-s * 0.8f, -s, s * 0.8f, s); drawBitmap(paper, null, box, pic)
                pic.alpha = 255
                restore()
            }
            for (i in 0 until 22) {
                val y = shore + ((i + 0.5f) / 22).pow(1.4f) * (h - shore); val long = (3 + (i % 5) * 2.4f) * u
                val x = (((i * 0.618f) % 1f) * w * 1.2f + t * (0.5f + (i % 3) * 0.4f) * u) % (w * 1.2f) - w * 0.1f
                ripples[i * 4] = x; ripples[i * 4 + 1] = y; ripples[i * 4 + 2] = x + long; ripples[i * 4 + 3] = y
            }
            line.color = ripple; line.strokeWidth = 0.22f * u; line.strokeCap = Paint.Cap.BUTT
            drawLines(ripples, line)
        }
    }
}
