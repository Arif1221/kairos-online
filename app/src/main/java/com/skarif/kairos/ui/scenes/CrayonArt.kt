package com.skarif.kairos.ui.scenes

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import com.skarif.kairos.data.SceneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/*
 * Pictures drawn with crayons, in the colours of the cover; the same three as in Kairos Music for desktop (its
 * crayonArt.ts). Everything is painted three times by a slightly different hand: showing those in turn gives the shaky
 * look of hand-made animation, and a frame is only a few pictures on each other.
 */

/** Starts a picture that fills [o]'s page. Painting takes a second or so. [day]: for the light theme. */
internal fun crayonScene(id: SceneId, o: Kit, day: Boolean): SceneFrame = Crayons(o, day).run {
    when (id) {
        SceneId.TOWN -> town()
        SceneId.SEA -> sea()
        else -> hills()
    }
}

private const val FLIPS = 8 // times a second that another hand is shown
private const val HALF_PI = (PI / 2).toFloat()

private val NIGHT = Color.rgb(0x12, 0x0D, 0x1C)

/** Paper: wax only catches its high spots. */
private val grain: Bitmap by lazy {
    val r = Dice(9)
    Bitmap.createBitmap(IntArray(256 * 256) { if (r() < 0.3f) Color.argb((110 + r() * 145).toInt(), 0, 0, 0) else 0 }, 256, 256, Bitmap.Config.ARGB_8888)
}

/** One hand at work: its canvas, its luck, and how much it shakes. */
private class Hand(val g: Canvas, val r: Dice, private val u: Float) {
    fun wob(k: Float) = (r() - 0.5f) * k * u
}

private class Crayons(o: Kit, private val day: Boolean) {
    private val kit = o
    /** What the hills and houses, or the water, are made of by day: real daylight colours, with a hint of the album's. */
    private var land = 104f
    private var sky = 207f
    private fun hsl(h: Float, s: Float, l: Float, a: Float = 1f): Int { val real = plain(h, s, l, a); return if (day) ColorUtils.blendARGB(real, kit.own(real), 2 * ALBUM_HINT) else kit.own(real) }
    private fun plain(h: Float, s: Float, l: Float, a: Float): Int {
        val k = s / 100 * min(l / 100, 1 - l / 100)
        fun ch(n: Float): Int { val x = (n + h / 30) % 12; return ((l / 100 - k * maxOf(-1f, minOf(x - 3, 9 - x, 1f))) * 255 + 0.5f).toInt() }
        return Color.argb((a.unit() * 255 + 0.5f).toInt(), ch(0f), ch(8f), ch(4f))
    }
    /** Hue, richness and light of one colour after another. */
    private fun inks(vararg v: Int) = IntArray(v.size / 3) { hsl(v[it * 3].toFloat(), v[it * 3 + 1].toFloat(), v[it * 3 + 2].toFloat()) }

    private val WHITES = inks(250, 14, 80, 250, 20, 92, 250, 10, 98, 246, 18, 68)
    private val PINKS = inks(345, 55, 72, 345, 65, 82, 350, 60, 88, 338, 50, 60)
    private val w = o.w
    private val h = o.h
    private val u = min(h / 100, w / 120)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val flat = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pic = Paint(Paint.FILTER_BITMAP_FLAG)
    private val stroke = Path()
    private val spot = Matrix()

    private fun daylight(hue: Float, l: Float, s: Float, turn: Float, a: Float) = ColorUtils.blendARGB(plain(hue + turn * 0.3f, s, l, a), kit.c(l, s, turn, a), ALBUM_HINT)

    /** The page's own colours: dark, or daylight in the light theme. */
    private fun c(l: Float, s: Float = 55f, turn: Float = 0f, a: Float = 1f) = if (day) daylight(land, min(92f, 40 + l), s * 0.95f, turn, a) else kit.c(l, s, turn, a)
    /** What lies behind everything, by day the lightest. */
    private fun air(l: Float, s: Float, turn: Float = 0f, a: Float = 1f) = if (day) daylight(sky, min(88f, 54 + l * 0.9f), s * 1.4f, turn, a) else kit.c(l, s, turn, a)
    private fun c(l: Int, s: Int, turn: Int = 0, a: Float = 1f) = c(l.toFloat(), s.toFloat(), turn.toFloat(), a)

    private fun Hand.line(x: Float, y: Float, a: Float, long: Float, wide: Float, colour: Int) {
        val bend = (r() - 0.5f) * long * 0.3f; val dx = cos(a); val dy = sin(a)
        pen.color = colour
        pen.strokeWidth = wide * (0.6f + r() * 0.8f)
        stroke.rewind()
        stroke.moveTo(x - dx * long / 2, y - dy * long / 2)
        stroke.quadTo(x - dy * bend, y + dx * bend, x + dx * long / 2, y + dy * long / 2)
        g.drawPath(stroke, pen)
    }

    /** A shape in the first colour, scribbled over in the others. */
    private fun Hand.fill(shape: Path, x: Float, y: Float, bw: Float, bh: Float, a: Float, colours: IntArray, n: Int, long: Float, wide: Float) {
        g.save()
        flat.color = colours[0]
        g.drawPath(shape, flat)
        g.clipPath(shape)
        repeat(n) { line(x + r() * bw, y + r() * bh, a + (r() - 0.5f) * 0.5f, long * (0.5f + r()), wide, colours[1 + (r() * (colours.size - 1)).toInt()]) }
        g.restore()
    }

    private val wax by lazy {
        Paint().apply {
            val s = maxOf(1f, u / 5)
            shader = BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(Matrix().apply { setScale(s, s) }) }
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            alpha = 140
        }
    }

    /** The same picture by each hand. */
    private fun hands(w: Float, h: Float, seed: Int, waxy: Boolean = true, draw: Hand.() -> Unit): List<Bitmap> = List(3) { n ->
        sheet(w, h) {
            save()
            Hand(this, Dice((n + 1L) * seed), u).draw()
            restore()
            if (waxy) drawRect(0f, 0f, w, h, wax)
        }
    }

    private inline fun strokes(n: Int, wide: Float, seed: Int, crossinline flow: (Float, Float) -> Float, ground: Int, crossinline colour: (Dice, Float) -> Int) = hands(w, h, seed, false) {
        g.drawColor(ground)
        repeat(n) { val x = r(); val y = r(); line(x * w, y * h, flow(x, y), (3 + r() * 6) * u, wide * u, colour(r, y)) }
    }

    private fun Hand.hill(y: Float, high: Float, turns: Float, at: Float, vararg colours: Int) {
        val s = Path()
        s.moveTo(-9f, h + 9)
        var x = -9f
        while (x <= w + 9) { s.lineTo(x, h * (y + high * sin(x / w * turns + at)) + wob(0.5f)); x += w / 60 }
        s.lineTo(w + 9, h + 9)
        fill(s, 0f, h * (y - high), w, h * (1 - y + high), -0.25f, colours, 1300, 7 * u, 0.6f * u)
    }

    private fun daisy(big: Float, seed: Int, petals: IntArray) = hands(big * 2.2f, big * 2.2f, seed) {
        g.translate(big * 1.1f, big * 1.1f)
        for (i in 0 until 9) {
            g.save()
            g.rotate(i * 40f + Math.toDegrees(wob(0.004f).toDouble()).toFloat())
            val s = Path()
            s.moveTo(big * 0.14f, 0f)
            s.cubicTo(big * 0.35f, -big * 0.3f + wob(0.5f), big * 0.95f, -big * 0.26f + wob(0.5f), big * 0.98f, wob(0.6f))
            s.cubicTo(big * 0.95f, big * 0.26f, big * 0.35f, big * 0.24f, big * 0.14f, 0f)
            fill(s, big * 0.1f, -big * 0.3f, big * 0.9f, big * 0.6f, 0f, petals, 46, 6 * u, 0.5f * u)
            g.restore()
        }
        fill(Path().apply { addCircle(0f, 0f, big * 0.24f, Path.Direction.CW) }, -big * 0.25f, -big * 0.25f, big * 0.5f, big * 0.5f, 0.8f, inks(36, 85, 48, 44, 90, 60, 28, 80, 42), 50, 2.5f * u, 0.5f * u)
    }

    private fun Canvas.full(b: Bitmap, a: Float = 1f, x: Float = 0f) { pic.alpha = (a.unit() * 255).toInt(); drawBitmap(b, x, 0f, pic); pic.alpha = 255 }

    /** Lays a picture down with its middle (or the spot [ox], [oy] of it) at x, y. */
    private fun Canvas.lay(b: Bitmap, x: Float, y: Float, turn: Float = 0f, size: Float = 1f, a: Float = 1f, flip: Boolean = false, ox: Float = 0.5f, oy: Float = 0.5f) {
        spot.setTranslate(-b.width * ox, -b.height * oy)
        spot.postScale(if (flip) -size else size, size)
        spot.postRotate(Math.toDegrees(turn.toDouble()).toFloat())
        spot.postTranslate(x, y)
        pic.alpha = (a.unit() * 255).toInt()
        drawBitmap(b, spot, pic)
        pic.alpha = 255
    }

    private class Spot(val x: Float, val y: Float, val s: Float)
    private class Drift(val x: Float, val y: Float, val at: Float, val pace: Float, val s: Float = 1f)
    private fun hand(t: Float) = floor(t * FLIPS).toInt()

    // ---------------------------------------------------------------- houses under a windy night sky

    /** A paper sun with rays, for the hills and for the town by day. */
    private fun sun() = hands(34 * u, 34 * u, 61) {
        val m = 17 * u
        for (i in 0 until 22) { val a = i / 22f * TAU; for (k in 0 until 3) line(m + cos(a) * 13 * u, m + sin(a) * 13 * u, a, (if (i % 2 == 1) 4 else 6) * u, 0.7f * u, if (k > 0) hsl(42f, 88f, 60f) else hsl(30f, 84f, 54f)) }
        fill(Path().apply { addCircle(m, m, 8.4f * u, Path.Direction.CW) }, m - 9 * u, m - 9 * u, 18 * u, 18 * u, 0.7f, inks(38, 86, 54, 44, 92, 64, 30, 84, 50), 150, 6 * u, 0.7f * u)
    }

    private fun cloud() = hands(40 * u, 18 * u, 83) {
        val s = Path()
        for ((x, y, r) in listOf(Triple(9f, 12f, 4.6f), Triple(16f, 8f, 6.4f), Triple(24f, 9.4f, 5.6f), Triple(31f, 12.4f, 4.2f))) s.addCircle(x * u + wob(0.5f), y * u + wob(0.5f), r * u, Path.Direction.CW)
        s.addRect(9 * u, 11 * u, 31 * u, 16.4f * u, Path.Direction.CW)
        fill(s, 3 * u, u, 34 * u, 17 * u, 0.1f, inks(206, 40, 94, 210, 30, 98, 206, 46, 88, 200, 20, 97), 170, 6 * u, 0.7f * u)
    }

    fun town(): SceneFrame {
        val flow = { x: Float, y: Float -> sin(x * 3.1f + y * 2) * 0.9f + cos(y * 5 - x * 1.7f) * 0.7f - 0.3f }
        val sky = strokes(2600, 0.55f, 77, flow, air(9f, 62f)) { r, _ -> air(10 + r() * 13, 60 + r() * 15, -14 + r() * 26, 0.55f) }
        val land = hands(w, h, 31) {
            val q = Dice(5); val far = Dice(12)
            var x = -2 * u
            while (x < w) { // roofs of the rest of the town
                val wide = (6 + far() * 7) * u; val tall = (8 + far() * 13) * u; val y = h * 0.72f; val s = Path()
                s.moveTo(x, y); s.lineTo(x + wob(0.4f), y - tall); s.lineTo(x + wide / 2, y - tall - 4 * u + wob(0.5f)); s.lineTo(x + wide + wob(0.4f), y - tall); s.lineTo(x + wide, y)
                fill(s, x, y - tall - 4 * u, wide, tall + 4 * u, 1.5f, if (day) inks(18, 50, 76, 26, 56, 82, 12, 46, 72) else intArrayOf(c(12, 50, -6), c(16, 50, 0), c(20, 46, 8)), 50, 5 * u, 0.6f * u)
                repeat(3) {
                    if (far() < 0.6f) {
                        val a = x + wide * (0.2f + far() * 0.5f); val b = y - tall * (0.4f + far() * 0.5f)
                        fill(pane(a, b, 1.2f * u, 1.8f * u), a, b, 1.2f * u, 1.8f * u, 1.4f, if (day) inks(204, 50, 66, 204, 56, 76) else inks(38, 74, 54, 44, 84, 66), 5, 2 * u, 0.3f * u)
                    }
                }
                x += wide * 0.94f
            }
            hill(0.66f, 0.06f, 5f, 1f, c(13, 48, 24), c(18, 50, 30), c(22, 46, 20), c(10, 50, 26))
            x = w * 0.46f
            var at = 0
            repeat(6) {
                val wide = (9 + q() * 8) * u; val tall = (17 + q() * 20) * u; val y = h * 0.86f; val roof = (3 + q() * 5) * u; val s = Path()
                s.moveTo(x + wob(0.5f), y); s.lineTo(x + wob(0.6f), y - tall); s.lineTo(x + wide / 2 + wob(0.6f), y - tall - roof); s.lineTo(x + wide + wob(0.6f), y - tall); s.lineTo(x + wide + wob(0.5f), y)
                fill(s, x, y - tall - roof, wide, tall + roof, 1.5f, if (day) WALLS[at++ % WALLS.size] else intArrayOf(c(5, 45, 6), c(8, 45), c(11, 40, 14)), 150, 6 * u, 0.6f * u)
                for (a in 0 until 3) for (b in 0 until (tall / (6 * u)).toInt()) {
                    val lit = q() < 0.55f; val wx = x + wide * (0.2f + a * 0.3f); val wy = y - tall + (2 + b * 5.6f) * u
                    fill(pane(wx + wob(0.25f), wy + wob(0.25f), 1.9f * u, 3.1f * u), wx, wy, 2 * u, 3.2f * u, 1.4f, if (day) inks(204, 46, 58, 204, 52, 72, 204, 40, 84) else if (lit) inks(42, 80, 58, 46, 90, 72, 34, 80, 52) else intArrayOf(c(12, 35), c(15, 35)), 8, 3 * u, 0.4f * u)
                }
                x += wide + q() * 1.5f * u
            }
            hill(0.88f, 0.035f, 4f, 3.4f, c(9, 50, 60), c(15, 50, 66), c(19, 46, 56), c(12, 52, 50))
        }
        val flower = daisy(17 * u, 13, WHITES)
        val dash = hands(9 * u, 2 * u, 1) { repeat(3) { line(4.5f * u, u + wob(0.4f), wob(0.004f), 7 * u, 0.42f * u, c(80, 40, 10, 0.8f)) } }
        // The moon, in circles that the wind draws round it.
        val sun = if (day) sun() else null
        val cloud = if (day) cloud() else null
        val moon = if (day) emptyList() else hands(44 * u, 44 * u, 53) {
            val m = 22 * u
            for (k in 0 until 6) repeat(26 + k * 7) {
                val a = r() * TAU; val d = (9.5f + k * 1.9f) * u
                line(m + cos(a) * d, m + sin(a) * d, a + HALF_PI, 5 * u, 0.55f * u, hsl(46f + k * 4, 70f - k * 6, 68f - k * 4, 0.62f - k * 0.09f))
            }
            fill(Path().apply { addCircle(m, m, 7.6f * u, Path.Direction.CW) }, m - 8 * u, m - 8 * u, 16 * u, 16 * u, 0.7f, inks(46, 70, 74, 48, 86, 84, 42, 66, 64), 130, 5 * u, 0.6f * u)
        }
        val star = hands(7 * u, 7 * u, 71) {
            for (i in 0 until 4) for (k in 0 until 2) line(3.5f * u + wob(0.2f), 3.5f * u + wob(0.2f), i / 4f * PI.toFloat(), (if (i % 2 == 1) 3f else 5.6f) * u, 0.45f * u, if (k == 1) hsl(48f, 90f, 82f) else hsl(42f, 80f, 64f))
        }
        val lights = listOf(Spot(0.08f, 0.12f, 0.8f), Spot(0.31f, 0.2f, 1f), Spot(0.46f, 0.08f, 0.7f), Spot(0.58f, 0.27f, 0.6f), Spot(0.9f, 0.34f, 0.8f), Spot(0.95f, 0.09f, 0.9f), Spot(0.2f, 0.36f, 0.55f))
        val q = Dice(3); val wind = List(150) { Drift(q(), q() * 0.62f, q(), 0.5f + q()) }
        val blooms = listOf(Spot(0.09f, 0.86f, 1.25f), Spot(0.27f, 1f, 1f), Spot(0.4f, 0.93f, 0.62f), Spot(0.93f, 0.95f, 1.3f), Spot(0.79f, 1.03f, 0.8f), Spot(0.01f, 0.55f, 0.7f))
        return SceneFrame { g, t, _, p ->
            val n = hand(t)
            g.full(sky[n % 3])
            if (sun != null && cloud != null) {
                g.lay(sun[n % 3], w * 0.74f, h * 0.18f, t * 0.03f, 1.2f + p.kick * 0.04f)
                for (i in 0 until 4) g.lay(cloud[(n + i) % 3], ((i * 0.37f + t * 0.022f * (1 + 0.5f * (i % 2))) % 1.5f - 0.25f) * w, h * (0.1f + 0.095f * (i * 2 % 4) + 0.02f * i), 0f, 0.75f + 0.2f * (i % 3))
            } else g.lay(moon[n % 3], w * 0.74f, h * 0.2f, t * 0.03f, 1 + p.kick * 0.04f)
            if (!day) lights.forEachIndexed { i, s -> g.lay(star[(n + i) % 3], s.x * w, s.y * h, sin(t * 0.3f + i) * 0.2f, s.s * (1 + p.kick * 0.2f), 0.6f + 0.4f * sin(t * 1.1f + i * 2)) }
            for (s in wind) {
                val k = (t * 0.05f * s.pace + s.at) % 1; val x = (s.x + k * 0.5f) % 1
                g.lay(dash[(n + (s.at * 9).toInt()) % 3], x * w, (s.y + 0.03f * sin(x * 9)) * h, flow(x, s.y), a = sin(k * PI.toFloat()) * (0.35f + p.level * 0.8f))
            }
            g.full(land[n % 3])
            blooms.forEachIndexed { i, s -> g.lay(flower[(n + i) % 3], s.x * w, s.y * h, sin(t * 0.9f + i) * 0.18f, s.s * (1 + p.kick * 0.05f)) }
        }
    }

    /** The houses by day, each its own colour. */
    private val WALLS by lazy { listOf(inks(12, 62, 66, 16, 66, 74, 8, 56, 58), inks(42, 76, 74, 46, 82, 82, 38, 70, 66), inks(196, 42, 66, 200, 46, 76, 192, 40, 58), inks(350, 54, 76, 354, 58, 84, 346, 48, 68), inks(28, 30, 86, 32, 36, 92, 24, 26, 78)) }

    private fun pane(x: Float, y: Float, w: Float, h: Float) = Path().apply { addRect(x, y, x + w, y + h, Path.Direction.CW) }

    // ---------------------------------------------------------------- a whale and small fish between tall weeds

    private fun Hand.branch(q: Dice, x: Float, y: Float, long: Float, way: Float, wide: Float, colours: IntArray) {
        if (long < 1.2f * u) return
        val nx = x + cos(way) * long; val ny = y + sin(way) * long
        for (k in 0 until 4) line((x + nx) / 2 + wob(0.4f), (y + ny) / 2 + wob(0.4f), way, long * 1.2f, wide * 0.6f, colours[k % 3])
        for (d in floatArrayOf(-0.5f, 0.42f)) { val next = long * (0.62f + q() * 0.16f); branch(q, nx, ny, next, way + d + (q() - 0.5f) * 0.3f, wide * 0.78f, colours) }
    }

    fun sea(): SceneFrame {
        sky = 194f; land = 176f
        val water = strokes(2400, 0.6f, 41, { x, y -> sin(x * 5 + y * 9) * 0.16f }, air(15f, 60f, -8f)) { r, y -> air(11 + r() * 12 + (1 - y) * 10, 58f, -20 + r() * 26, 0.55f) }
        val rays = hands(w, h * 0.8f, 43) {
            for (k in 0 until 5) repeat(90) {
                val d = r(); val x = w * (0.1f + k * 0.2f) + d * h * 0.24f + (r() - 0.5f) * (5 + d * 16) * u
                line(x, d * h * 0.74f, 1.24f, (8 + r() * 8) * u, 0.6f * u, c(56 + r() * 14, 56f, -10 + r() * 20, 0.34f * (1 - d)))
            }
        }
        val ground = hands(w, h, 23) {
            val q = Dice(15); val kinds = listOf(inks(352, 58, 52, 4, 66, 62, 344, 52, 42), inks(28, 74, 54, 34, 82, 64, 20, 66, 44), inks(292, 34, 46, 300, 40, 58, 284, 36, 36))
            for ((k, s) in listOf(0 to Spot(0.22f, 0f, 6f), 1 to Spot(0.31f, 0f, 4.5f), 2 to Spot(0.42f, 0f, 5f), 0 to Spot(0.53f, 0f, 3.6f), 1 to Spot(0.72f, 0f, 6.4f), 0 to Spot(0.79f, 0f, 4.6f)))
                branch(q, s.x * w, h * 0.95f, s.s * u, -1.57f + (q() - 0.5f) * 0.3f, 1.7f * u, kinds[k])
            hill(0.93f, 0.03f, 6f, 0.5f, c(11, 46, 30), c(16, 46, 36), c(20, 40, 26), c(8, 48, 30))
        }
        val weed = hands(22 * u, 84 * u, 17) {
            val gold = inks(44, 70, 36, 46, 76, 46, 40, 70, 28, 50, 72, 52)
            fun at(y: Float) = 11 * u + sin(y / (84 * u) * 7) * 2.4f * u
            for (i in 0 until 9) {
                val y = (8 + i * 8.6f) * u; val way = if (i % 2 == 1) 1 else -1; val tip = at(y) + way * 8 * u; val s = Path()
                s.moveTo(at(y), y)
                s.quadTo(at(y) + way * 5 * u, y - 7 * u + wob(1f), tip + wob(0.8f), y - 6 * u)
                s.quadTo(at(y) + way * 6 * u, y + 2 * u + wob(1f), at(y), y)
                fill(s, min(at(y), tip), y - 7 * u, 8 * u, 9 * u, -way * 0.6f, gold, 30, 4 * u, 0.5f * u)
            }
            var y = 2 * u
            while (y < 84 * u) { line(at(y) + wob(0.4f), y, 1.5f, 3 * u, 0.9f * u, gold[(r() * 4).toInt()]); y += 1.1f * u }
        }
        val whale = hands(58 * u, 26 * u, 29) {
            val s = Path(); val belly = Path(); val fin = Path()
            s.moveTo(3 * u, 13 * u + wob(0.5f))
            s.cubicTo(4 * u, 2 * u, 26 * u, 1 * u + wob(0.8f), 44 * u, 11 * u)
            s.cubicTo(48 * u, 12 * u, 50 * u, 6 * u, 56 * u, 3 * u + wob(0.8f))
            s.cubicTo(55 * u, 9 * u, 53 * u, 12 * u, 56 * u, 19 * u + wob(0.8f))
            s.cubicTo(50 * u, 17 * u, 47 * u, 16 * u, 42 * u, 17 * u)
            s.cubicTo(28 * u, 25 * u + wob(0.8f), 5 * u, 25 * u, 3 * u, 13 * u)
            fill(s, 2 * u, u, 54 * u, 24 * u, 0.15f, intArrayOf(c(30, 46, 4), c(37, 46, 10), c(25, 48), c(43, 42, 6)), 420, 7 * u, 0.6f * u)
            belly.moveTo(3 * u, 15 * u)
            belly.cubicTo(12 * u, 19 * u + wob(0.5f), 24 * u, 19 * u, 34 * u, 20 * u)
            belly.cubicTo(22 * u, 25 * u, 6 * u, 25 * u, 3 * u, 15 * u)
            fill(belly, 3 * u, 15 * u, 32 * u, 9 * u, 0.1f, WHITES, 90, 6 * u, 0.5f * u)
            fin.moveTo(17 * u, 17 * u)
            fin.quadTo(22 * u, 24 * u + wob(1f), 28 * u, 25 * u + wob(0.6f))
            fin.quadTo(27 * u, 19 * u, 23 * u, 16 * u)
            fill(fin, 16 * u, 16 * u, 12 * u, 10 * u, 0.8f, intArrayOf(c(22, 48), c(30, 46, 6), c(18, 50)), 50, 4 * u, 0.5f * u)
            flat.color = NIGHT
            g.drawCircle(9.5f * u, 13.4f * u, 0.75f * u, flat)
        }
        val fish = hands(10 * u, 6 * u, 37) {
            val s = Path()
            s.moveTo(0.6f * u, 3 * u)
            s.quadTo(3.4f * u, 0.2f * u + wob(0.4f), 6.8f * u, 2.8f * u)
            s.lineTo(9.4f * u, 0.9f * u + wob(0.5f))
            s.lineTo(8.8f * u, 3 * u)
            s.lineTo(9.4f * u, 5.2f * u + wob(0.5f))
            s.lineTo(6.8f * u, 3.3f * u)
            s.quadTo(3.4f * u, 5.9f * u + wob(0.4f), 0.6f * u, 3 * u)
            fill(s, 0.5f * u, 0.5f * u, 9 * u, 5 * u, 0.1f, inks(14, 72, 56, 20, 80, 64, 6, 66, 48, 30, 84, 66), 60, 2.4f * u, 0.4f * u)
            flat.color = NIGHT
            g.drawCircle(2.4f * u, 2.7f * u, 0.32f * u, flat)
        }
        val bubble = hands(5 * u, 5 * u, 7) {
            pen.color = c(78, 40, 0, 0.8f)
            repeat(2) { pen.strokeWidth = (0.2f + r() * 0.2f) * u; g.drawCircle(2.5f * u + wob(0.2f), 2.5f * u + wob(0.2f), 1.9f * u + wob(0.2f), pen) }
        }
        val q = Dice(6)
        val school = List(13) { val x = q() * 26 - 13; val y = q() * 20 - 10; val s = 0.6f + q() * 0.6f; Drift(x, y, q() * TAU, 0f, s) }
        val air = List(26) { val x = q(); val at = q(); val s = 0.25f + q() * 0.8f; Drift(x, 0f, at, 0.6f + q(), s) }
        val weeds = listOf(Spot(0.03f, 1.05f, 1f), Spot(0.12f, 1.12f, 0.72f), Spot(0.95f, 1.05f, 1.05f), Spot(0.86f, 1.14f, 0.7f), Spot(0.62f, 1.2f, 0.5f))
        return SceneFrame { g, t, _, p ->
            val n = hand(t)
            fun across(pace: Float, at: Float, room: Float) = w + room - (t * pace + at) * u % (w + room * 2)
            g.full(water[n % 3])
            g.full(rays[n % 3], 0.6f + 0.25f * sin(t * 0.4f) + p.level * 0.15f, sin(t * 0.13f) * 3 * u)
            g.lay(whale[n % 3], across(3.6f, 70f, 32 * u), h * (0.4f + 0.03f * sin(t * 0.4f)), sin(t * 0.4f + 1) * 0.05f)
            for (a in air) {
                val k = (t * 0.045f * a.pace + a.at) % 1
                g.lay(bubble[(n + (a.at * 9).toInt()) % 3], (a.x + 0.012f * sin(t + a.at * 9)) * w, (1.05f - k * 1.1f) * h, 0f, a.s * (1 + p.kick * 0.25f), (sin(k * PI.toFloat()) * 1.6f).unit() * 0.8f)
            }
            val middle = across(-4.5f, 20f, 24 * u)
            for (f in school) g.lay(fish[(n + f.at.toInt()) % 3], middle + f.x * u + sin(t * 0.7f + f.at) * 1.5f * u, h * 0.68f + f.y * u + sin(t * 1.3f + f.at) * u, sin(t * 2 + f.at) * 0.08f, f.s, flip = true)
            val other = across(3.1f, 130f, 20 * u)
            for (i in 0 until 7) { val f = school[i]; g.lay(fish[(n + f.at.toInt()) % 3], w - other + f.x * 0.8f * u, h * 0.2f + f.y * 0.6f * u + sin(t + f.at) * u, 0f, f.s * 0.55f, flip = true) }
            g.full(ground[n % 3])
            weeds.forEachIndexed { i, s -> g.lay(weed[(n + i) % 3], s.x * w, s.y * h, sin(t * 0.5f + i * 1.7f) * (0.05f + p.level * 0.04f), s.s, flip = i % 2 == 1, oy = 1f) }
        }
    }

    // ---------------------------------------------------------------- big daisies on windy hills, under a paper sun

    fun hills(): SceneFrame {
        val sky = strokes(2400, 0.6f, 59, { x, y -> sin(x * 4 - 1) * 0.5f + sin(y * 6 + x * 2) * 0.35f }, air(24f, 58f, -4f)) { r, y ->
            val low = ((y - 0.04f) / 0.44f).unit() + (r() - 0.5f) * 0.5f; val a = if (day) 0.08f else 0.6f // the evening: blue at the top, then rose, then gold behind the hills
            if (low < 0.3f) air(18 + r() * 14, 56f, -18 + r() * 24, 0.6f) else if (low < 0.62f) hsl(318 + r() * 24, 38 + r() * 14, 42 + r() * 12, a) else hsl(12 + r() * 26, 66 + r() * 16, 56 + r() * 12, a)
        }
        val land = hands(w, h, 47) {
            val gold = inks(42, 62, 58, 38, 58, 48, 46, 66, 68)
            for ((i, y) in floatArrayOf(0.52f, 0.66f, 0.8f).withIndex()) {
                val turns = 4 + i * 1.3f; val at = i * 2.1f
                hill(y, 0.06f, turns, at, c(17 - i * 3, 52, 14 + i * 22), c(22 - i * 3, 52, 20 + i * 22), c(26 - i * 3, 46, 10 + i * 22), c(14 - i * 2, 54, 14 + i * 22))
                // The wind in the grass, as golden lines along the hill.
                for (k in 0 until 3) {
                    var x = 0f
                    while (x < w) {
                        if (r() < 0.8f) line(x, h * (y + 0.06f * sin(x / w * turns + at)) + (k * 4.2f + 0.4f) * u + sin(x / (9 * u) + k * 2) * 1.2f * u + wob(0.5f), cos(x / w * turns + at) * 0.2f, 3.6f * u, (0.5f - k * 0.12f) * u, gold[(r() * 3).toInt()])
                        x += 2.2f * u
                    }
                }
            }
        }
        val sun = sun()
        val sails = hands(30 * u, 30 * u, 67) {
            g.translate(15 * u, 15 * u)
            repeat(4) {
                fill(pane(2.6f * u, 0.3f * u + wob(0.2f), 11 * u, 3 * u), 2 * u, 0f, 12 * u, 3.6f * u, 0.1f, WHITES, 26, 4 * u, 0.4f * u)
                repeat(3) { line(7 * u, wob(0.3f), 0f, 13 * u, 0.6f * u, hsl(20f, 40f, 24f)) }
                g.rotate(90f)
            }
        }
        val mill = hands(14 * u, 26 * u, 73) {
            val s = Path(); val cap = Path()
            s.moveTo(2 * u, 26 * u); s.lineTo(4.2f * u + wob(0.4f), 7 * u); s.lineTo(9.8f * u + wob(0.4f), 7 * u); s.lineTo(12 * u, 26 * u)
            fill(s, 2 * u, 6 * u, 10 * u, 20 * u, 1.4f, inks(20, 26, 62, 28, 34, 76, 12, 24, 48), 130, 5 * u, 0.6f * u)
            cap.moveTo(3.4f * u, 7.4f * u); cap.quadTo(7 * u, -1 * u + wob(0.6f), 10.6f * u, 7.4f * u)
            fill(cap, 3 * u, u, 8 * u, 7 * u, 0.4f, inks(350, 46, 40, 356, 52, 50, 342, 42, 30), 40, 4 * u, 0.6f * u)
            fill(pane(5.6f * u, 20 * u, 2.8f * u, 6 * u), 5.6f * u, 20 * u, 3 * u, 6 * u, 1.5f, inks(20, 40, 24, 24, 44, 32), 12, 4 * u, 0.5f * u)
        }
        val bird = hands(8 * u, 5 * u, 79) { for (k in intArrayOf(-1, 1)) repeat(2) { line(4 * u + k * 1.5f * u, 2 * u + wob(0.3f), k * -0.45f, 3.4f * u, 0.5f * u, hsl(260f, 30f, 14f)) } }
        val white = daisy(17 * u, 13, WHITES)
        val pink = daisy(14 * u, 19, PINKS)
        val petal = hands(5 * u, 3 * u, 11) {
            val a = 2.1f * u + wob(0.2f); val b = 0.95f * u + wob(0.2f)
            fill(Path().apply { addOval(2.5f * u - a, 1.5f * u - b, 2.5f * u + a, 1.5f * u + b, Path.Direction.CW) }, 0.4f * u, 0.5f * u, 4.2f * u, 2 * u, 0.1f, WHITES, 12, 2 * u, 0.4f * u)
        }
        val q = Dice(8); val loose = List(24) { Drift(q(), q(), q() * TAU, 0.6f + q() * 0.9f, 0.4f + q() * 0.6f) }
        val blooms = listOf(pink to Spot(0.33f, 0.78f, 0.55f), white to Spot(0.7f, 0.76f, 0.5f), white to Spot(0.07f, 0.8f, 1.25f), pink to Spot(0.22f, 0.96f, 1.2f), white to Spot(0.41f, 1.02f, 0.95f), pink to Spot(0.61f, 1f, 0.85f), white to Spot(0.94f, 0.82f, 1.35f), pink to Spot(0.8f, 1.02f, 1.1f))
        val birdX = intArrayOf(0, -9, -17, -10, -20); val birdY = intArrayOf(0, -4, -7, 5, 9)
        return SceneFrame { g, t, _, p ->
            val n = hand(t)
            g.full(sky[n % 3])
            g.lay(sun[n % 3], w * 0.72f, h * 0.34f, t * 0.04f, 1.15f + p.kick * 0.06f)
            for (i in 0 until 5) g.lay(bird[(n + i) % 3], ((t * 0.026f + 0.2f) % 1.2f - 0.1f) * w + birdX[i] * u, h * 0.17f + birdY[i] * u + sin(t * 0.7f + i) * u, 0f, 0.8f + 0.15f * sin(t * 5 + i * 2))
            g.lay(mill[n % 3], w * 0.27f, h * 0.535f, oy = 1f)
            g.lay(sails[n % 3], w * 0.27f, h * 0.535f - 19 * u, t * 0.6f)
            g.full(land[n % 3])
            blooms.forEachIndexed { i, (img, s) -> g.lay(img[(n + i) % 3], s.x * w, s.y * h, sin(t * 0.9f + i * 1.4f) * 0.19f, s.s * (1 + p.kick * 0.05f)) }
            for (f in loose) {
                val x = (f.x + t * 0.034f * f.pace) % 1.1f; val y = (f.y + t * 0.008f * f.pace + 0.03f * sin(t * 0.8f + f.at)).mod(1.1f)
                g.lay(petal[(n + f.at.toInt()) % 3], (x - 0.05f) * w, (y - 0.05f) * h, f.at + t * 0.5f * f.pace, f.s)
            }
        }
    }
}
