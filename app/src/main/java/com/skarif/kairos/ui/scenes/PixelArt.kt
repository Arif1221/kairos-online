package com.skarif.kairos.ui.scenes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.ui.components.boxPass
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Pixel-art loops, like the GIFs people play lofi to; the same five as in Kairos Music for desktop (its pixelArt.ts).
 * Laid out 216 high, as there, but painted [FINE] times as fine, with soft light over it; what stands still is painted once, and a frame only
 * moves a few boxes on top of it. They were drawn for a wide window: an upright page shows the best part of one.
 */

private const val ROWS = 216
/** Dots to one step of the layout: curves, light and rain use them, blocks stay whole. */
private const val FINE = 2
private const val DOT = 1f / FINE
private const val STEP = 1 / 17f // hand-made animation has few pictures a second

private typealias PixelFrame = (g: Canvas, t: Float, p: ScenePulse) -> Unit

/** Starts a loop that fills [o]'s page. */
internal fun pixelScene(id: SceneId, o: Kit): SceneFrame {
    // The least width it is painted at, and which part of what is left over goes on the left.
    val (least, left) = when (id) {
        SceneId.ROOM -> 170 to 0.66f
        SceneId.TRAIN -> 130 to 0.25f
        SceneId.COAST -> 150 to 0.42f
        SceneId.FALLS -> 160 to 0.55f
        else -> 260 to 0.56f
    }
    val seen = ceil(ROWS * o.w / o.h).toInt().coerceAtLeast(1)
    val wide = max(seen, least)
    val a = Pixels(wide, ROWS, o)
    val frame = when (id) {
        SceneId.ROOM -> a.room()
        SceneId.TRAIN -> a.train()
        SceneId.COAST -> a.coast()
        SceneId.FALLS -> a.falls()
        else -> a.shop()
    }
    val from = ((wide - seen) * left).toInt()
    val src = Rect(from * FINE, 0, (from + seen) * FINE, ROWS * FINE)
    val whole = Rect(0, 0, seen * FINE, ROWS * FINE)
    val dst = RectF(0f, 0f, o.w, o.h)
    val hard = Paint().apply { isFilterBitmap = false } // on by default since Android 11; the dots are the point
    val g = Canvas(a.dots).apply { scale(FINE.toFloat(), FINE.toFloat()) }
    val glow = Glow(a.dots)
    val lit = Rect(from / 2, 0, (from + seen) / 2, ROWS / 2)
    val light = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
    // Two in turn: the one on screen is never painted on.
    val pages = List(2) { Bitmap.createBitmap(whole.width(), whole.height(), Bitmap.Config.ARGB_8888) }
    val onto = pages.map(::Canvas)
    val shown = AtomicInteger(); val busy = AtomicBoolean(); val pulse = ScenePulse()
    fun paint(t: Float) {
        frame(g, t, pulse); glow.update()
        val next = 1 - shown.get()
        onto[next].drawBitmap(a.dots, src, whole, hard)
        onto[next].drawBitmap(glow.light, lit, whole, light)
        shown.set(next)
    }
    var at = -9f
    return SceneFrame { page, t, _, p ->
        if (abs(t - at) >= STEP && busy.compareAndSet(false, true)) {
            val first = at < 0; at = t; pulse.level = p.level; pulse.kick = p.kick
            val job = Runnable { try { paint(t) } finally { busy.set(false) } }
            if (first) job.run() else PAINTERS.execute(job)
        }
        page.drawBitmap(pages[shown.get()], null, dst, hard)
    }
}

/** What is bright in the picture, spread softly: laid over the hard dots, lamps, signs and the moon shine. */
private class Glow(private val dots: Bitmap) {
    private val w = dots.width / (FINE * 2); private val h = dots.height / (FINE * 2)
    val light: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val g = Canvas(light)
    private val all = Rect(0, 0, w, h)
    private val soft = Paint(Paint.FILTER_BITMAP_FLAG)
    private val px = IntArray(w * h); private val tmp = IntArray(w * h)

    fun update() {
        g.drawBitmap(dots, null, all, soft)
        light.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]; val r = (c shr 16) and 255; val gr = (c shr 8) and 255; val b = c and 255
            val k = (max(r, max(gr, b)) - 130).coerceAtLeast(0) * 230 / 125 // out of 256
            px[i] = (255 shl 24) or ((r * k shr 8) shl 16) or ((gr * k shr 8) shl 8) or (b * k shr 8)
        }
        for (r in intArrayOf(2, 5)) { boxPass(px, tmp, w, r, horizontal = true, h); boxPass(tmp, px, w, r, horizontal = false, h) }
        light.setPixels(px, 0, w, 0, 0, w, h)
    }
}

private fun flr(x: Float) = floor(x).toInt()
private fun List<String>.at(i: Int, j: Int) = getOrNull(j)?.getOrNull(i) ?: '.'

private class Light(val x: Int, val y: Int, val w: Int, val h: Int, val at: Float)
private class Wet(val x: Float, val at: Float, val pace: Float)

// Colours blend by mixing their dots, as in old games.
private val MIX = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
private fun mixed(x: Int, y: Int, much: Float) = much > (MIX[(y and 3) * 4 + (x and 3)] + 0.5f) / 16

private val CAT = listOf(
    "...x...x..............",
    "...xx.xx.....xxxx.....",
    "..xxxxxxx.xxxxxxxxx...",
    "..xexxxexxxxxxxxxxxx..",
    "..xxxnxxxxxxxxxxxxxxx.",
    "...xxxxxxxxxxxxxxxxxx.",
    "..xxxxxxxxxxxxxxxxxxxx",
    ".xxxxxxxxxxxxxxxxxxxxx",
)
private val CAT_UP = listOf("x.x....", "xxx....", "xex....", "xxxx...", ".xxxx..", ".xxxxx.", ".xxxxx.", ".xx.xx.")
private val BOAT = listOf("......s.......", "......ss......", ".....zsss.....", "....zzssss....", "...zzzsssss...", "..zzzzssssss..", ".zzzzzsssssss.", "......m.......", "hhhhhhhhhhhhhh", ".hhhhhhhhhhhh.", "..hhhhhhhhhh..")
private val NOODLE = listOf("r...r..ooo..ooo..dd...l....eee", "rr..r.o..o.o..o..d.d..l....e..", "r.r.r.o..o.o..o..d.d..l....ee.", "r..rr.o..o.o..o..d.d..l....e..", "r...r..oo...oo...dd...lll..eee").map { it.replace(Regex("[^.]"), "n") }

private class Pixels(val W: Int, val H: Int, private val o: Kit) {
    private val Int.o get() = this@Pixels.o.own(this or (0xFF shl 24))
    private fun Int.o(a: Float) = this@Pixels.o.own((this and 0xFFFFFF) or ((a.unit() * 255 + 0.5f).toInt() shl 24))
    private val WARM = intArrayOf(0xFFD97A.o, 0xFFC25A.o, 0xFFE9A8.o, 0xFF9F5A.o)
    private val WHITE = 0xFFFFFF.o
    val dots: Bitmap = Bitmap.createBitmap(W * FINE, H * FINE, Bitmap.Config.ARGB_8888)
    private val ink = Paint()
    private val pic = Paint().apply { isFilterBitmap = false }
    private val from = Rect()
    private val to = RectF()
    private fun Float.onDots() = (this * FINE).roundToInt() * DOT

    private fun c(l: Int, s: Int = 55, turn: Int = 0, a: Float = 1f) = o.c(l.toFloat(), s.toFloat(), turn.toFloat(), a)

    private fun picture(w: Int, h: Int, draw: (Canvas) -> Unit) = sheet(w.toFloat() * FINE, h.toFloat() * FINE) { scale(FINE.toFloat(), FINE.toFloat()); draw(this) }
    private fun Canvas.put(b: Bitmap, x: Float = 0f, y: Float = 0f) { val a = x.onDots(); val c = y.onDots(); to.set(a, c, a + b.width * DOT, c + b.height * DOT); drawBitmap(b, null, to, pic) }

    private fun Canvas.box(colour: Int, x: Float, y: Float, w: Float = 1f, h: Float = 1f) {
        ink.color = colour
        val a = x.onDots(); val b = y.onDots()
        drawRect(a, b, a + w.onDots(), b + h.onDots(), ink)
    }
    private fun Canvas.box(colour: Int, x: Int, y: Int, w: Int = 1, h: Int = 1) {
        ink.color = colour
        drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), ink)
    }
    private fun Canvas.clear(x: Int, y: Int, w: Int, h: Int) {
        ink.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR); box(0, x, y, w, h); ink.xfermode = null
    }

    /** From the first colour at the top to the last at the bottom. */
    private fun Canvas.fade(x: Int, y: Int, w: Int, h: Int, vararg colours: Int) {
        for (j in 0 until h * FINE) {
            val v = j.toFloat() / (h * FINE) * (colours.size - 1); val i = v.toInt(); val at = y + j * DOT
            box(colours[i], x.toFloat(), at, w.toFloat(), DOT)
            for (k in 0 until w * FINE) if (mixed(k, j, v - i)) box(colours[i + 1], x + k * DOT, at, DOT, DOT)
        }
    }

    /** A light that thins out into its surroundings. */
    private fun Canvas.halo(colour: Int, x: Float, y: Float, r: Int, much: Float = 0.6f, flat: Float = 1f) {
        val soft = colour.o(0.3f * Color.alpha(colour) / 255f)
        val a = (x * FINE).roundToInt(); val b = (y * FINE).roundToInt()
        for (more in floatArrayOf(1f, 2.2f)) for (j in flr(-r * flat * FINE)..flr(r * flat * FINE)) for (i in -r * FINE..r * FINE)
            if (mixed(a + i, b + j, (1 - hypot(i.toFloat(), j / flat) / (r * FINE)) * much * more)) box(soft, (a + i) * DOT, (b + j) * DOT, DOT, DOT)
    }
    private fun Canvas.disc(colour: Int, x: Float, y: Float, r: Float, flat: Float = 1f) {
        val big = r + 0.5f; val tall = big * flat; var j = -tall + DOT / 2
        while (j < tall) {
            val half = sqrt(max(0f, big * big - (j / flat).pow(2))).onDots()
            if (half > 0) box(colour, x + 0.5f - half, y + 0.5f + j - DOT / 2, half * 2, DOT)
            j += DOT
        }
    }
    private fun Canvas.disc(colour: Int, x: Int, y: Int, r: Int, flat: Float = 1f) = disc(colour, x.toFloat(), y.toFloat(), r.toFloat(), flat)

    /** A small picture written out: each letter is a step of that colour. Its stairs are cut to half their size, as old games were doubled. */
    private inline fun Canvas.sprite(rows: List<String>, x: Float, y: Float, inkOf: (Char) -> Int) {
        for (j in -1..rows.size) for (i in -1..rows[0].length) {
            val k = rows.at(i, j); val up = rows.at(i, j - 1); val down = rows.at(i, j + 1); val left = rows.at(i - 1, j); val right = rows.at(i + 1, j)
            for (n in 0..3) {
                val v = if (n < 2) up else down; val s = if (n % 2 == 0) left else right
                val q = if (v == s && v != (if (n < 2) down else up) && s != (if (n % 2 == 0) right else left)) v else k
                if (q != '.') box(inkOf(q), x + i + n % 2 * 0.5f, y + j + n / 2 * 0.5f, 0.5f, 0.5f)
            }
        }
    }

    /** Hills as steps of dots. */
    private inline fun Canvas.ridge(colour: Int, w: Int, h: Int, top: (Float) -> Float) { for (i in 0 until w * FINE) box(colour, i * DOT, top(i * DOT), DOT, h.toFloat()) }

    /** The picture above [y], upside down in the wet or the water below it. */
    private fun Canvas.mirror(copy: Bitmap, k: Canvas, y: Int, rows: Int, t: Float, sway: Float, tint: Int, squash: Float) {
        k.drawBitmap(dots, 0f, 0f, pic)
        for (i in 0 until rows * FINE) {
            val j = i * DOT; val at = max(0, y * FINE - 1 - (i * squash).roundToInt()); val x = (sin(j * 0.9f + t * 2.2f) * sway * (0.3f + j / rows)).onDots()
            from.set(0, at, W * FINE, at + 1); to.set(x, y + j, x + W, y + j + DOT)
            drawBitmap(copy, from, to, pic)
        }
        box(tint, 0, y, W, rows)
    }

    /** A row of houses from [x] on. Gives back its windows. */
    private fun Canvas.houses(r: Dice, x: Int, until: Int, base: Int, low: Int, high: Int, wall: IntArray, edge: Int, pane: Int = 2): List<Light> {
        val out = ArrayList<Light>()
        var at = x
        while (at < until) {
            val w = 14 + flr(r() * 5) * 4; val h = (low + r() * (high - low)).roundToInt(); val y = base - h
            box(wall[flr(r() * wall.size)], at, y, w, h + 4)
            box(edge, at, y, w, 1)
            box(edge, at, y, 1, h)
            box(edge, at.toFloat(), y + 2f, w.toFloat(), DOT) // a ledge under the roof, and bricks here and there
            repeat(w * h / 40) { box(edge.o(0.45f), at + 1 + r() * (w - 3), y + 3 + r() * (h - 4), 1.5f, DOT) }
            if (r() < 0.4f) box(edge, at + w / 2, y - 7, 1, 7)
            else if (r() < 0.5f) box(wall[0], at + 4, y - 4, 6, 4)
            for (j in y + 5 until base - 5 step pane + 4) for (i in at + 3 until at + w - pane step pane + 3) out += Light(i, j, pane, pane + 1, r())
            at += w + if (r() < 0.3f) 2 else 0
        }
        return out
    }

    /** Someone comes home, someone goes to bed. */
    private fun Canvas.lit(all: List<Light>, t: Float, share: Float) {
        for (l in all) {
            val turn = flr(t / (9 + l.at * 14) + l.at * 40)
            if ((sin(turn * 12.9 + l.at * 78.2) * 43758.5) % 1 > 1 - share * 1.5) {
                box(WARM[flr(l.at * 97) % WARM.size], l.x, l.y, l.w, l.h)
                box(0x2A1830.o(0.35f), l.x.toFloat(), l.y + l.h - 1f, l.w.toFloat(), 1f) // the sill, and a bar or a curtain
                if (l.at > 0.5f) box(0x2A1830.o(0.45f), l.x + l.w / 2f - DOT / 2, l.y.toFloat(), DOT, l.h.toFloat())
                else if (l.at > 0.3f) box(0x2A1830.o(0.3f), l.x.toFloat(), l.y.toFloat(), DOT, l.h.toFloat())
            }
        }
    }

    /** Long thin clouds, one row of dots on another. */
    private fun Canvas.streaks(r: Dice, w: Int, low: Int, high: Int, n: Int, colour: Int) {
        repeat(n) {
            val x = r() * w; val y = low + r() * (high - low); val long = 24 + r() * 60
            for (j in 0..4) { val s = 1 - abs(j - 2) / 2.6f; box(colour, x + (1 - s) * long * (0.2f + r() * 0.5f), y + j * DOT, long * s * (0.7f + r() * 0.3f), DOT) }
        }
    }

    /** The Milky Way in dots. */
    private fun Canvas.milky(r: Dice, w: Float, h: Float, colour: Int, faint: Int) {
        repeat(2600) {
            val k = r(); val off = (r() + r() + r() - 1.5f) * h * 0.34f
            box(if (r() < 0.12f) colour else faint, w * (0.05f + k * 0.9f) + off * 0.5f, h * (0.95f - k * 0.9f) + off, DOT, DOT)
        }
    }

    private fun drops(seed: Long, n: Int): List<Wet> { val q = Dice(seed); return List(n * 3 / 2) { Wet(q(), q(), 0.8f + q() * 0.5f) } }

    /** Slanted rain over a part of the picture. */
    private fun Canvas.rain(all: List<Wet>, t: Float, colour: Int, x: Int, y: Int, w: Int, h: Int, long: Int = 5) {
        for (d in all) {
            val k = (t * d.pace * 1.6f + d.at) % 1; val top = y + k * (h + long) - long; val start = max(y.toFloat(), top)
            box(colour, x + (d.x * w - k * 14).mod(w.toFloat()), start, DOT, min((y + h).toFloat(), top + long * (0.7f + d.at)) - start)
        }
    }
    private fun Canvas.steam(x: Float, y: Float, t: Float, high: Float, wide: Float = 2f) {
        for (i in 0 until 18) {
            val k = (t * 0.32f + i / 18f) % 1
            box(0xFFFFFF.o((1 - k) * 0.45f), x + sin(k * 7 + i % 2 * 2 + t) * wide * (0.4f + k), y - k * high, if (k > 0.4f) 1.5f else 1f, 1.5f)
        }
    }

    // ------------------------------------------------ a cat at a window, and the city in the rain behind it

    fun room(): PixelFrame {
        val x0 = (W * 0.3f).roundToInt(); val y0 = 20; val w = (W * 0.54f).roundToInt(); val h = 118; val sill = y0 + h; val desk = 178
        val q = Dice(4); val wood = intArrayOf(c(12, 42, 16), c(17, 42, 18), c(24, 44, 20))
        var near = emptyList<Light>(); var far = emptyList<Light>()
        val city = picture(w, h) { g ->
            g.fade(0, 0, w, h, c(9, 58, -26), c(15, 58, -14), c(24, 56, 6), c(36, 56, 26))
            g.halo(c(60, 60, 20), w * 0.74f, 28f, 30, 0.45f)
            g.disc(c(86, 60, 20), w * 0.74f, 28f, 8f)
            far = g.houses(q, -4, w, h, 34, 66, intArrayOf(c(21, 50, 4), c(19, 50, -2)), c(27, 50, 8))
            near = g.houses(q, -8, w, h, 16, 46, intArrayOf(c(11, 50, -12), c(9, 50, -18)), c(17, 48, -8), 3)
        }
        val books = intArrayOf(c(48, 50, 0), c(38, 52, 40), c(56, 46, -30), c(30, 48, 14), c(62, 40, 60))
        val green = 0x3F8F63.o; val leaf = 0x2C6F55.o
        val tx = (W * 0.64f).roundToInt(); val mx = (W * 0.34f).roundToInt()
        val inside = picture(W, H) { g ->
            g.fade(0, 0, W, H, c(9, 40, 6), c(13, 42, 12), c(17, 42, 18))
            g.halo(0xFFB65A.o, W * 0.14f, 128f, 74, 0.5f)
            g.clear(x0, y0, w, h)
            fun bar(x: Int, y: Int, a: Int, b: Int) { g.box(wood[2], x, y, a, b); g.box(wood[0], x, y + b - 1, a, 1) }
            bar(x0 - 4, y0 - 4, w + 8, 4); bar(x0 - 4, y0, 4, h); bar(x0 + w, y0, 4, h); bar(x0 + w / 3, y0, 2, h); bar(x0 + w * 2 / 3, y0, 2, h); bar(x0, y0 + 40, w, 2)
            g.box(c(34, 42, 22), x0 - 10, sill, w + 20, 3)
            g.box(wood[1], x0 - 10, sill + 3, w + 20, 4)
            // Curtains.
            for ((x, way) in listOf(x0 - 14 to 1, x0 + w + 13 to -1)) for (j in y0 - 8 until sill + 18) for (i in 0 until 17)
                g.box(if (i % 5 < 2) c(22, 46, -20) else c(28, 46, -20), x + way * (i + (sin(j / 19f) * 2).roundToInt()), j)
            g.box(wood[2], x0 - 22, y0 - 10, w + 44, 2)
            // Shelves.
            for ((y, seed) in listOf(44 to 3L, 82 to 7L)) {
                val r = Dice(seed); val end = x0 - 34
                g.box(wood[2], 8, y, max(0, end - 8), 2)
                g.box(wood[0], 8, y + 2, max(0, end - 8), 1)
                var x = 12
                while (x < end - 8) {
                    val a = 3 + flr(r() * 3); val b = 12 + flr(r() * 9)
                    if (r() < 0.82f) { g.box(books[flr(r() * 5)], x, y - b, a, b); g.box(c(74, 30), x + 1, y - b + 3, max(1, a - 2), 1) }
                    x += a + if (r() < 0.15f) 6 else 0
                }
            }
            // On the other wall: a clock, two pictures and a plant that hangs down.
            val wx = x0 + w + 34
            if (W - wx > 20) {
                g.disc(wood[2], wx + 8, 36, 9)
                g.disc(c(82, 30, 20), wx + 8, 36, 7)
                g.box(wood[0], wx + 8, 31, 1, 6)
                g.box(wood[0], wx + 8, 36, 5, 1)
                for ((k, at) in listOf(intArrayOf(wx - 2, 58, 22, 28), intArrayOf(wx + 4, 94, 18, 16)).withIndex()) {
                    val (x, y, a, b) = at
                    g.box(wood[2], x, y, a, b)
                    if (k == 1) g.fade(x + 2, y + 2, a - 4, b - 4, c(30, 50, 40), c(56, 60, 20)) else g.fade(x + 2, y + 2, a - 4, b - 4, c(24, 56, -20), c(40, 56, 10), c(62, 60, 30))
                    g.disc(0xFFD98A.o, x + a / 2f + 2, y + b * 0.4f, if (k == 1) 2f else 4f)
                    for (i in 0 until a - 4) { val s = (3 * sin(i / 3f + k)).roundToInt(); g.box(c(14, 46, -10), x + 2 + i, y + b - 5 - s, 1, max(0, 3 + s)) }
                }
            }
            for (i in 0 until 9) for (j in 0 until 12 + (i * 11) % 26) if (j % 3 < 2) g.box(if (i % 2 == 1) leaf else green, W * 0.24f - 6 + i * 1.6f + sin(j / 5f + i) * 1.5f, 84f + j, 2f)
            // The desk.
            g.box(c(36, 44, 22), 0, desk, W, 2)
            g.fade(0, desk + 2, W, H - desk, c(24, 44, 20), c(14, 42, 16))
            g.halo(0xFFCF7A.o, W * 0.14f, desk + 5f, 58, 0.6f, 0.2f)
            // A lamp.
            val lx = (W * 0.14f).roundToInt()
            g.box(wood[0], lx - 9, desk - 3, 19, 3)
            g.box(c(40, 20), lx, desk - 40, 2, 38)
            for (j in 0 until 15) g.box(if (j > 12) 0xFFF0C0.o else 0xF0A848.o, lx - 6 - j * 0.7f, desk - 54f + j, 14 + j * 1.4f)
            // A plant.
            val px = (W * 0.92f).roundToInt()
            for (i in 0 until 13) {
                val a = -PI.toFloat() * (0.08f + i / 12f * 0.84f)
                for (k in 0 until 20 + (i * 7) % 13) g.box(if (i % 2 == 1) green else leaf, px + cos(a) * k, desk - 16 + sin(a) * k + k * k / 70f, 2f, 2f)
            }
            for (j in 0 until 17) g.box(if (j < 3) 0xD9805A.o else 0xB8623F.o, px - 9 + j / 5f, desk - 16f + j, 19 - j / 5f * 2)
            // A tape player.
            g.box(c(46, 34, 10), tx, desk - 25, 52, 25)
            g.box(c(58, 34, 10), tx, desk - 25, 52, 2)
            g.box(c(28, 34, 10), tx + 8, desk - 31, 36, 2)
            g.box(c(28, 34, 10), tx + 8, desk - 31, 2, 6)
            g.box(c(28, 34, 10), tx + 42, desk - 31, 2, 6)
            for (i in intArrayOf(10, 41)) { g.disc(c(14, 30, 10), tx + i, desk - 11, 7); g.disc(c(24, 30, 10), tx + i, desk - 11, 3) }
            g.box(c(10, 40, 0), tx + 19, desk - 21, 14, 17)
            // A cup.
            val cup = c(84, 30, 20)
            g.box(cup, mx, desk - 10, 12, 10)
            g.box(c(70, 30, 20), mx, desk - 2, 12, 2)
            g.box(cup, mx + 12, desk - 8, 3, 1); g.box(cup, mx + 14, desk - 8, 1, 5); g.box(cup, mx + 12, desk - 4, 3, 1)
            // Books, lying down.
            for ((i, b) in listOf(30 to 0xB8523F, 26 to 0x3F7F8F, 28 to 0xD9A24F).withIndex()) {
                g.box(b.second.o, W * 0.8f - b.first / 2 + i, desk - 5f - i * 5, b.first.toFloat(), 5f)
                g.box(0xFFFFFF.o(0.25f), W * 0.8f - b.first / 2 + i, desk - 5f - i * 5, b.first.toFloat())
            }
            // Paper.
            for (j in 0 until 9) g.box(c(88, 24, 20), W * 0.44f + j, desk + 6f + j, 30f)
            for (j in 0 until 3) g.box(c(60, 24, 20), W * 0.44f + 6 + j * 2, desk + 8f + j * 2, 17f)
        }
        val wet = drops(12, 90); val run = drops(5, 18); val bulbs = (W - 20) / 15
        val cx = x0 + (w * 0.42f).roundToInt()
        val fur = 0xD98A52.o; val dark = 0x8A4F30.o; val stripe = 0xB3683A.o
        return { g, t, p ->
            g.put(city, x0.toFloat(), y0.toFloat())
            g.save()
            g.translate(x0.toFloat(), y0.toFloat())
            g.lit(far, t, 0.45f)
            g.lit(near, t + 90, 0.4f)
            g.restore()
            val flash = t % 23
            if (flash < 0.12f || (flash > 0.24f && flash < 0.32f)) g.box(0xFFFFFF.o(0.22f), x0, y0, w, h)
            g.rain(wet, t, c(78, 50, 0, 0.5f), x0, y0, w, h)
            for (d in run) {
                val k = (t * 0.07f * d.pace + d.at) % 1; val y = y0 + (k + 0.03f * sin(k * 40)) * h
                g.box(c(86, 50, 0, 0.28f), x0 + d.x * w, y - 9, 1f, 9f)
                g.box(c(92, 50, 0, 0.8f), x0 + d.x * w, y, 1f, 2f)
            }
            g.put(inside)
            // Fairy lights over the window.
            for (i in 0 until bulbs) {
                val x = 10 + i * 15; val y = 5 + (sin(i % 6 / 6f * PI.toFloat()) * 5).roundToInt(); val on = (i + flr(t * 1.4f)) % 3 > 0
                for (k in 0 until 15) g.box(c(30, 30), x + k, 5 + (sin((i + k / 15f) % 6 / 6 * PI.toFloat()) * 5).roundToInt())
                g.box(if (on) WARM[i % 4] else c(38, 40, 20), x, y + 1, 2, 3)
                if (on) g.box(0xFFD278.o(0.2f), x - 1, y, 4, 5)
            }
            // The cat breathes, looks up now and then, and flicks its tail.
            val up = t % 11 > 8.6f && t % 0.9f > 0.08f; val breath = if (sin(t * 1.7f) > 0.3f) 1 else 0
            g.box(fur, cx + 12, sill - 8 - breath, 7, 2)
            g.sprite(CAT, cx.toFloat(), sill - 8f) { when (it) { 'x' -> fur; 'e' -> if (up) 0x2A2030.o else dark; else -> dark } }
            for (k in intArrayOf(12, 15, 18)) g.box(stripe, cx + k, sill - 7, 1, 3)
            val flick = sin(t * 1.1f) * (if (t % 7 > 4) 4f else 1.5f)
            for (k in 0 until 16) g.box(if (k % 5 > 3) stripe else fur, cx + 19 + sin(k / 6f) * 2 + flick * k * k / 256, sill - 2f + k, 2f)
            g.steam(mx + 5f, desk - 12f, t, 22f)
            for (i in 0 until 5) {
                val n = 2 + ((if (p.level > 0) p.level * 11 else 2f) * (0.5f + 0.5f * abs(sin(t * (3 + i) + i * 2)))).roundToInt()
                g.box(if (i % 2 == 1) 0xFF7F8F.o else 0xFFD35A.o, tx + 20 + i * 2.5f, desk - 5f - n, 2f, n.toFloat())
            }
        }
    }

    // ------------------------------------------------ the last train, over the river

    private class Star(val x: Float, val y: Float, val at: Float)

    fun train(): PixelFrame {
        val water = 158; val rail = 122; val q = Dice(11)
        val copy = Bitmap.createBitmap(W * FINE, H * FINE, Bitmap.Config.ARGB_8888); val onCopy = Canvas(copy)
        var far = emptyList<Light>(); var near = emptyList<Light>()
        val back = picture(W, H) { g ->
            g.fade(0, 0, W, water, c(7, 60, -34), c(12, 60, -24), c(20, 60, -6), c(32, 60, 18), c(46, 62, 34))
            g.milky(Dice(5), W * 0.8f, 96f, c(82, 50, 10, 0.8f), c(50, 60, 0, 0.35f))
            g.streaks(Dice(6), W, 48, 84, 9, c(44, 50, 20, 0.35f))
            g.halo(c(70, 60, 10), W * 0.72f, 40f, 46, 0.4f)
            g.disc(c(90, 60, 20), W * 0.72f, 40f, 15f)
            for ((x, y, r) in listOf(Triple(-5, -4, 3), Triple(4, 3, 4), Triple(-3, 7, 2), Triple(7, -6, 2))) g.disc(c(82, 50, 20), W * 0.72f + x, 40f + y, r.toFloat())
            far = g.houses(q, -6, W, water, 44, 88, intArrayOf(c(20, 54, 2), c(18, 54, -4)), c(26, 54, 6))
            near = g.houses(q, -10, W, water, 18, 54, intArrayOf(c(11, 54, -14), c(9, 54, -20)), c(17, 52, -8), 3)
        }
        val low = Bitmap.createBitmap(back, 0, 60 * FINE, W * FINE, (water - 60) * FINE)
        val bank = picture(W, H) { g ->
            val dark = c(4, 44, -24); val rim = c(30, 48, 10); val at = (W * 0.2f).roundToInt()
            for (x in 0 until W) g.box(dark, x.toFloat(), H - 9 - 13 * max(0f, 1 - abs(x - at) / (W * 0.3f)).pow(0.6f) - (if (x % 7 == 0) 2 else 0), 1f, 40f)
            for (i in 0 until W / 5) { val x = ((sin(i * 77.7f) * 0.5f + 0.5f) * W).roundToInt(); for (k in 0 until 5 + (i * 7) % 11) g.box(dark, x + k * k / 40f, H - 9f - k) }
            // A bench under a lamp, two who watch the trains, and their cat.
            val y = H - 24
            g.box(dark, at - 17, y - 5, 36, 2)
            g.box(dark, at - 17, y - 11, 36, 2)
            for (x in intArrayOf(-15, 15)) g.box(dark, at + x, y - 11, 2, 14)
            for ((x, tall) in listOf(-9 to 15, 0 to 13)) {
                g.box(dark, at + x, y - tall, 7, tall - 4)
                g.disc(dark, at + x + 3, y - tall - 3, 3)
                g.box(rim, at + x + 6, y - tall - 5, 1, 4)
                g.box(rim, at + x + 7, y - tall + 1, 1, 7)
            }
            g.sprite(listOf("x.x..", "xxx..", "xxx..", "xxxx.", "xxxxx"), at + 11f, y - 10f) { dark }
            g.box(dark, at + 32, y - 48, 2, 52)
            g.box(dark, at + 24, y - 49, 10, 2)
            g.box(0xFFE2A0.o, at + 24, y - 47, 5, 2)
            g.halo(0xFFC978.o, at + 26f, y - 44f, 26, 0.5f)
        }
        val signs = listOf(Triple(0.12f, 96, 0xFF7F9C.o), Triple(0.38f, 88, 0x7FE6FF.o), Triple(0.62f, 92, 0xFFD35A.o), Triple(0.88f, 86, 0xFF7F9C.o))
        val bridge = picture(W, H) { g ->
            val dark = c(6, 44, -20); val edge = c(24, 46, 0)
            g.box(dark, 0, rail, W, 6)
            g.box(edge, 0, rail, W, 1)
            for (x in -10 until W step 46) {
                g.box(dark, x, rail + 6, 7, water - rail - 6)
                g.box(edge, x, rail + 6, 1, water - rail - 6)
                for (k in 0 until 8) { g.box(dark, x - 8 + k, rail + 6, 1, k); g.box(dark, x + 14 - k, rail + 6, 1, k) }
                g.box(dark, x + 3, rail - 26, 2, 26)
                g.box(dark, x - 2, rail - 24, 12, 1)
            }
            g.box(dark, 0, rail - 25, W, 1)
        }
        val many = 5; val long = 62
        val cars = picture(many * long, 20) { g ->
            val r = Dice(8); val who = 0x4A3850.o
            for (i in 0 until many) {
                val x = i * long
                g.box(c(74, 26, 10), x, 1, long - 2, 17)
                g.box(c(88, 26, 10), x, 1, long - 2, 2)
                g.box(c(56, 70, 0), x, 13, long - 2, 2)
                g.box(c(30, 30, 0), x + 2, 18, long - 6, 2)
                g.box(c(20, 30, 0), x + long - 2, 5, 2, 12)
                for (k in 0 until 7) {
                    val door = k == 2 || k == 5; val a = x + 4 + k * 8
                    g.box(0xFFE9A8.o, a, if (door) 4 else 5, if (door) 4 else 6, if (door) 13 else 6)
                    if (!door && r() < 0.6f) { g.box(who, a + 1 + r() * 2, 7f, 3f, 4f); g.box(who, a + 2, 6) }
                }
            }
            g.box(0xFFF6D0.o, 0, 10, 2, 3)
        }
        val stars = List(120) { Star(q() * W, q().pow(1.5f) * 92, q()) }
        return { g, t, p ->
            g.put(back)
            for (s in stars) if (sin(t * (0.6f + s.at) + s.at * 60) > -0.5f) { val big = if (s.at > 0.8f) 1f else DOT; g.box(c(88, 40, 0, if (s.at > 0.5f) 1f else 0.6f), s.x, s.y, big, big) }
            val star = t % 17 / 0.9f // one falls now and then
            if (star < 1) for (k in 0 until 9) g.box(0xFFFFFF.o((1 - k / 9f) * (1 - star)), W * 0.2f + star * 70 - k * 2, 14 + star * 26 - k * 0.7f, 2f)
            // Back over the houses only: the stars must not shine through them.
            g.put(low, 0f, 60f)
            g.lit(far, t, 0.42f)
            g.lit(near, t + 50, 0.4f)
            signs.forEachIndexed { i, (x, y, col) -> // signs on the houses
                g.box(c(5, 40, -20), x * W - 1, y - 1f, 7f, 22f)
                if ((t * 0.7f + i) % 7 > 0.3f) for (k in 0 until 4) { g.box(col, x * W + (k % 2), y + 1f + k * 5, if (k % 2 == 1) 3f else 5f, 3f); g.box(col, x * W + 2, y + 1f + k * 5, 1f, 4f) }
            }
            val go = W + many * long; val x = W - (t * 74) % (go * 1.7f)
            if (x > -many * long) {
                g.put(cars, x.roundToInt().toFloat(), rail - 19f + (if (flr(t * 6) % 5 != 0) 0 else 1))
                if (t % 1.3f < 0.09f) { g.box(0xE8F6FF.o, x + 90, rail - 26f, 3f, 3f); g.box(0xBFE6FF.o, x + 88, rail - 25f, 7f) }
            }
            g.put(bridge)
            g.mirror(copy, onCopy, water, H - water, t, 3f, c(9, 60, -10, 0.45f), 1.5f)
            g.box(c(50, 50, 10, 0.5f), 0, water, W, 1)
            for (i in 0 until 40) {
                val a = sin(i * 91.7f) * 0.5f + 0.5f; val y = water + 3 + (i * 17) % (H - water - 4); val on = sin(t * 1.3f + i * 2.4f)
                if (on > 0.2f) g.box(c(76, 60, 16, 0.3f + p.level * 0.4f), a * W + sin(t * 0.3f + i) * 6, y.toFloat(), 3 + on * 6)
            }
            g.put(bank)
        }
    }

    // ------------------------------------------------ the sun goes down over the sea

    private fun cloud(seed: Long, w: Int, colours: IntArray) = picture(w, 20) { g ->
        colours.forEachIndexed { i, colour ->
            val r = Dice(seed)
            for (k in 0 until 8) {
                val s = sin(k / 7f * PI.toFloat())
                val y = 14 + i * 2 - s * 4 * r()
                g.disc(colour, 8 + k / 7f * (w - 17), y, max(1f, 3 + s * (3 + r() * 5) - i * 1.5f), 0.8f)
            }
        }
        g.clear(0, 17, w, 3)
    }

    fun coast(): PixelFrame {
        val sea = 122; val sand = H - 32; val sx = (W * 0.6f).roundToInt(); val sy = 104; val big = 40; val q = Dice(21)
        val back = picture(W, H) { g ->
            g.fade(0, 0, W, sea, c(13, 58, -46), c(24, 58, -34), c(38, 62, -14), c(54, 72, 8), c(68, 82, 26))
            g.halo(0xFFD9A0.o, sx.toFloat(), sy.toFloat(), 92, 0.55f)
            g.streaks(Dice(14), W, 62, 116, 16, 0xFFBE96.o(0.4f))
            g.streaks(Dice(15), W, 88, 118, 9, c(40, 56, -24, 0.45f))
            for (j in -big..big) {
                val half = sqrt((big * big - j * j).toFloat()).roundToInt(); val down = (j + big) / (big * 2f)
                if (down > 0.45f && (j + big) % 9 < (down - 0.4f) * 9) continue // the stripes of an evening sun
                g.box(if (down < 0.3f) 0xFFF0B8.o else if (down < 0.55f) 0xFFD27A.o else if (down < 0.75f) 0xFFA964.o else 0xFF8468.o, sx - half, sy + j, half * 2 + 1)
            }
            g.ridge(c(30, 50, -22), (W * 0.44f).toInt(), sea) { x -> sea - (20 * max(0f, sin(x / W * 5.4f + 0.5f)) + 2 * sin(x / 11) + 4) * min(1f, 6 - x / (W * 0.44f / 6)) }
            g.ridge(c(22, 50, -30), (W * 0.27f).toInt(), sea) { x -> sea - 14 * max(0f, cos(x / W * 5.9f)) }
            g.fade(0, sea, W, H - sea, c(46, 60, 4), c(32, 58, -16), c(20, 56, -30), c(16, 56, -36))
            g.box(0xFFE2A8.o, 0, sea, W)
        }
        val lx = (W * 0.16f).roundToInt()
        val lighthouse = picture(W, H) { g ->
            val rock = c(14, 40, -30); val iron = c(16, 40, -30)
            g.box(rock, lx - 14, sea - 9, 30, 11)
            g.box(rock, lx - 9, sea - 13, 20, 5)
            for (j in 0 until 34) g.box(if (j / 7 % 2 == 1) 0xD8566A.o else 0xF4E4E0.o, lx - 3 - j / 16f, sea - 46f + j, 7 + j / 8f)
            g.box(iron, lx - 5, sea - 48, 11, 2)
            g.box(0xFFF3C0.o, lx - 2, sea - 54, 5, 6)
            g.box(iron, lx - 4, sea - 56, 9, 2)
            g.box(iron, lx - 1, sea - 59, 3, 3)
        }
        val palm = List(3) { lean ->
            picture(110, 150) { g ->
                val dark = c(8, 46, -40)
                fun tip(k: Int) = 34 + (k / 100f).pow(2) * (24 + lean)
                for (k in 0 until 100) g.box(if (k % 6 != 0) dark else c(16, 44, -30), tip(k), 148f - k, 5 - k / 40f)
                val x = tip(100); val y = 48f
                for (i in 0 until 9) {
                    val a = -2.95f + i * 0.34f; val far = 34 + (i % 3) * 5
                    for (k in 0 until far) {
                        val px = x + 2 + cos(a) * k * 1.05f + lean * (k / 34f); val py = y + sin(a) * k * 0.72f + k * k / 62f
                        g.box(dark, px, py, 2f, 2f)
                        if (k > 3) for (n in 0..1) g.box(dark, px - 1 + n * 0.8f, py, DOT, max(1f, (6 + (k * 5 + n * 3) % 4) * sin(k.toFloat() / far * PI.toFloat())))
                    }
                }
                g.disc(dark, x, y + 3, 3f)
                g.disc(dark, x + 5, y + 4, 2f)
            }
        }
        val things = picture(W, H) { g ->
            // An umbrella, a chair with a towel, and a basket, dark against the sea.
            val x = (W * 0.38f).roundToInt(); val y = H - 8; val dark = c(10, 46, -36)
            for (k in 0 until 40) g.box(dark, x + k * 0.12f, y - k.toFloat(), 2f)
            for (j in 0 until 13) {
                val half = (sqrt(1 - ((12 - j) / 13f).pow(2)) * 27).roundToInt()
                for (i in -half..half) {
                    val pale = flr((i.toFloat() / max(1, half) * 27 + 27) / 9) % 2 == 1
                    g.box(if (pale) (if (j < 4) 0xFFD9B0.o else 0xE9B08C.o) else if (j < 4) 0xE8606A.o else 0xA83F58.o, x + 5 + i, y - 51 + j)
                }
            }
            for (k in 0 until 20) { g.box(dark, x + 12f + k, y - 3 - k * 0.28f, 1f, 2f); if (k < 13) g.box(0xE9B08C.o, x + 31 + k * 0.6f, y - 9f - k, 3f) }
            g.box(dark, x + 15, y - 3, 1, 6)
            g.box(dark, x + 30, y - 8, 1, 11)
            g.box(0x8A5A4A.o, x - 16, y - 7, 11, 8)
            g.box(0xB87A5A.o, x - 16, y - 7, 11, 2)
            for ((a, b, col) in listOf(Triple(0.52f, 4, 0xFFD9B0.o), Triple(0.68f, 9, 0xE8606A.o), Triple(0.24f, 6, 0xFFD9B0.o), Triple(0.8f, 3, 0xFFE9D0.o))) { g.box(col, a * W, H - b.toFloat(), 3f, 2f); g.box(col, a * W + 1, H - b - 1f) }
        }
        val shades = intArrayOf(c(50, 56, -18), c(66, 66, 4), c(84, 76, 22))
        class Cloud(val pic: Bitmap, val y: Float, val pace: Float, val at: Float)
        val sky = listOf(Triple(70, 22, 1f), Triple(54, 44, 0.7f), Triple(90, 62, 1.2f), Triple(44, 14, 0.5f), Triple(62, 78, 0.8f)).mapIndexed { i, (w, y, pace) -> Cloud(cloud(i + 3L, w, shades), y.toFloat(), pace, q()) }
        val glints = List(130) { Star(q() - 0.5f, q().pow(1.4f), q() * TAU) }
        val gull = c(12, 40, -40)
        return { g, t, p ->
            g.put(back)
            for (s in sky) g.put(s.pic, (s.at * (W + 100) + t * 2.6f * s.pace) % (W + 100) - 95, s.y)
            g.put(lighthouse)
            val beam = sin(t * 0.5f)
            for (k in 4 until 74) if (mixed(k, k shr 1, 0.5f - k / 170f)) g.box(0xFFF4C8.o(0.6f), lx + k * beam, sea - 52 - k * 0.05f, 1f, 1 + k * abs(beam) / 14)
            for (i in 0 until 4) {
                val x = (t * 7 + i * 13) % (W * 1.5f) - 20; val y = 40 + i * 5 + sin(t * 0.6f + i) * 4; val wing = if (flr(t * 5 + i) % 4 < 2) 1 else -1
                for (k in -3..3) g.box(gull, x + k, y - (if (abs(k) > 1) wing else 0) - (if (abs(k) > 2) wing else 0))
            }
            // The sun on the water: wide at the front, narrow at the back.
            for (s in glints) {
                val on = sin(t * 1.9f + s.at)
                if (on < -0.2f) continue
                val wide = (16 + s.y * 80) * (1 + p.kick * 0.2f)
                g.box(if (s.y < 0.35f) 0xFFE2A0.o else if (on > 0.6f) 0xFFC98A.o else 0xF59A7A.o, sx + s.x * wide * 2, sea + 2 + s.y * (sand - sea), 2 + (1 + on) * (1 + s.y * 4))
            }
            for (i in 0 until 26) g.box(c(58, 60, 6, 0.5f), (i * 71 + t * (3 + i % 3)) % (W + 30) - 20, sea + 6f + (i * 23) % (sand - sea - 8), 6f + i % 5 * 2)
            val sail = 0xFFF1E0.o; val shade = 0xF3C9B8.o; val hull = c(16, 46, -30)
            g.sprite(BOAT, (t * 2.2f + W * 0.36f) % (W + 40) - 20, sea + 3f + (sin(t * 1.4f) * 1.2f).roundToInt()) { when (it) { 's' -> sail; 'z' -> shade; else -> hull } }
            // The wave comes up the beach and draws back.
            val up = sin(t * 0.55f) * 5
            for (i in 0 until W) {
                val x = i.toFloat(); val line = sand + 10 + sin(x / 41) * 4
                val edge = sand + 5 - up + sin(x / 17 + t * 0.4f) * 2.5f + sin(x / 41) * 4
                g.box(c(30, 44, 6), x, line + 1, 1f, 40f)
                if (edge < line + 1) g.box(c(22, 40, 0), x, edge, 1f, 13f)
                g.box(c(40, 44, 14), x, line + 6, 1f, 40f)
                g.box(0xFFF6EC.o(0.85f), x, edge, 1f, if (sin(x * 1.7f) > 0.4f) 3f else 2f)
            }
            g.put(things)
            val lean = 1 + (sin(t * 0.8f) * 1.2f).roundToInt()
            g.put(palm[lean.coerceIn(0, 2)], (W * 0.9f - 70).roundToInt().toFloat(), 62f)
            g.save()
            g.scale(-1f, 1f)
            g.put(palm[(2 - lean).coerceIn(0, 2)], -(W * 0.03f + 74).roundToInt().toFloat(), 84f)
            g.restore()
        }
    }

    // ------------------------------------------------ a waterfall in the woods, with fireflies

    private class Thread(val at: Float, val pace: Float, val end: Int)
    private class Fly(val x: Float, val y: Float, val at: Float, val pace: Float)

    private fun Canvas.tree(x: Int, y: Int, s: Int, dark: Int, light: Int) {
        box(dark, x - 1, y - 4, 3, 6)
        for (n in 0 until s * FINE) {
            val j = n * DOT; val layer = j % 9 / 9f; val half = j * 0.26f + layer * 3 + (n * 7 + x) % 3 * DOT // needles, not a saw
            box(dark, x + 0.5f - half, y - s + j, half * 2, DOT)
            if (layer < 0.4f) box(light, x + 0.5f - half, y - s + j, half * 0.7f, DOT)
            else if (n % 5 == 0) box(light, x + half * 0.2f, y - s + j, 1f, DOT)
        }
    }

    fun falls(): PixelFrame {
        val mid = (W * 0.56f).roundToInt(); val wide = (W * 0.12f).coerceIn(34f, 60f).roundToInt(); val lip = 46; val pool = 156; val q = Dice(33)
        val green = 0x3F8F63.o; val leaf = 0x2C6F55.o
        val back = picture(W, H) { g ->
            g.fade(0, 0, W, H, c(10, 52, -34), c(18, 52, -20), c(30, 52, 0), c(42, 50, 14))
            g.halo(c(80, 50, 10), W * 0.3f, 34f, 54, 0.4f)
            g.disc(c(92, 50, 20), W * 0.3f, 34f, 12f)
            g.ridge(c(30, 44, 0), W, H) { x -> 62 - 22 * sin(x / W * 4 + 0.6f) - 3 * sin(x / 9) }
            g.ridge(c(24, 46, -6), W, H) { x -> 78 - 20 * sin(x / W * 5 + 2.6f) - 3 * sin(x / 7) }
            repeat(26) { g.tree((q() * W).toInt(), (92 + q() * 14).toInt(), (26 + q() * 18).toInt(), c(18, 48, -10), c(24, 48, -4)) }
            // The cliff, in blocks.
            g.ridge(c(15, 38, -14), W, H) { x -> lip + 6 + abs(x - mid) * 0.36f - 6 * (sin(x / 13) + sin(x / 29)).roundToInt() }
            repeat(420) {
                val x = q() * W; val y = 60 + q() * 100
                if (y >= lip + 22 + abs(x - mid) * 0.36f) {
                    val a = 4 + q() * 9
                    g.box(if (q() < 0.5f) c(20, 38, -10) else c(11, 40, -18), x, y, a, 2 + q() * 3)
                    if (q() < 0.3f) g.box(c(28, 38, -4), x, y, a)
                }
            }
            repeat(90) {
                val x = q() * W; val y = lip + 12 + abs(x - mid) * 0.36f
                if (abs(x - mid) > wide / 2 + 4) {
                    g.box(if (q() < 0.5f) green else leaf, x, y - 3 + q() * 4, 5 + q() * 8, 3 + q() * 3)
                    if (q() < 0.4f) g.box(leaf, x + 2, y, 1f, 6 + q() * 12)
                }
            }
            g.fade(0, pool, W, H - pool, c(34, 54, 0), c(22, 54, -12), c(14, 52, -22))
            g.streaks(Dice(9), W, 18, 48, 6, c(52, 46, 8, 0.3f))
            // Moonlight comes down between the trees.
            for ((x, much) in listOf(0.3f to 0.42f, 0.41f to 0.3f, 0.2f to 0.26f)) for (y in 48 until pool) for (k in 0 until (12 + (y - 48) * 0.16f).toInt()) {
                val at = x * W + k + (y - 48) * 0.3f
                if (mixed(at.toInt(), y, much * (1 - (y - 48) / 120f))) g.box(c(76, 50, 6, 0.2f), at, y.toFloat())
            }
            // Plants on the ledges.
            repeat(46) {
                val x = q() * W; val y = 84 + q() * 62
                if (abs(x - mid) >= wide * 0.8f) {
                    val long = 4 + q() * 9; val col = if (q() < 0.5f) leaf else 0x245A4C.o
                    g.box(col, x - 2, y, 6f, 2f)
                    for (k in 0..2) g.box(col, x - 2 + k * 2, y + 2, 1f, long * (0.4f + q() * 0.6f))
                }
            }
        }
        val front = picture(W, H) { g ->
            for ((x, y, s) in listOf(Triple(0.03f, 210, 118), Triple(0.12f, 214, 84), Triple(0.21f, 222, 62), Triple(0.95f, 212, 126), Triple(0.87f, 218, 80), Triple(0.79f, 224, 56))) g.tree((x * W).roundToInt(), y, s, c(7, 46, -26), c(12, 46, -20))
            for (x in 0 until W) {
                val y = H - 9 - 16 * (x.toFloat() / W * 2 - 1).pow(2) - 2 * sin(x / 6f)
                g.box(c(8, 44, -26), x.toFloat(), y, 1f, 60f)
                if (x * 7 % 5 < 2) g.box(c(13, 46, -18), x.toFloat(), y - 3 - x * 13 % 4, 1f, 5f)
            }
            for ((x, r) in listOf(-0.62f to 9, 0.66f to 11, 0.35f to 6)) { g.disc(c(18, 34, -14), mid + x * wide * 1.4f, pool + 4f, r.toFloat(), 0.6f); g.disc(c(28, 34, -8), mid + x * wide * 1.4f - 1, pool + 2f, r - 3f, 0.4f) }
        }
        val threads = List(wide) { i -> Thread(q() * 60, 62 + q() * 34, (sin(i / 5f) * 2 + q() * 2).roundToInt()) }
        val flies = List(26) { Fly(q(), q(), q() * TAU, 0.3f + q() * 0.4f) }
        val fur = 0xB9825A.o; val dim = 0x80563F.o; val eye = 0x2A2030.o
        return { g, t, p ->
            g.put(back)
            threads.forEachIndexed { i, s ->
                val k = i / (wide - 1f) - 0.5f; val top = lip + 5 + s.end + (k * k * 14).roundToInt(); val one = top + 34 + i * 7 % 5; val two = one + 36
                fun at(y: Int) = mid + k * wide * (if (y < one) 0.72f else if (y < two) 0.94f else 1.16f) // each step it falls over makes it wider
                val tone = if (abs(k) > 0.43f) c(48, 28, 0) else if (abs(k + 0.12f) < 0.13f || abs(k - 0.3f) < 0.07f) c(56, 32, 0) else c(68, 28, 4)
                g.box(tone, at(top), top.toFloat(), 2f, one - top.toFloat())
                g.box(tone, at(one), one.toFloat(), 2f, two - one.toFloat())
                g.box(tone, at(two), two.toFloat(), 2f, pool - two.toFloat())
                for (y in top - (60 - (t * s.pace + s.at) % 60).toInt() until pool step 30 + i % 4 * 5) {
                    val a = max(top, y); val b = min(pool, y + 13 + i % 5 * 2)
                    if (b > a) g.box(if (i % 3 != 0) c(90, 30, 6) else c(50, 30, -4), at(a), a.toFloat(), 1f, b - a.toFloat())
                }
                if ((i + flr(t * 9)) % 4 != 0) for (y in intArrayOf(one, two)) g.box(c(95, 24, 6), at(y), y - 1f + (i * 5 + flr(t * 7)) % 3, 2f, 2f)
            }
            for (i in 0 until 44) { // foam where it lands
                val w = 3 + i * 5 % 6
                g.box(if (i % 3 != 0) WHITE else c(80, 34, 6), mid + sin(i * 12.9f) * 0.5f * wide * 1.3f - w / 2f, pool - 3 + i * 3 % 7 + sin(t * 5 + i * 2), w.toFloat(), 2f)
            }
            // A thin second fall over the ledges, and the moon in the pool.
            val by = mid - (wide * 1.5f).roundToInt()
            for (y in 92 until pool) g.box(if ((y - flr(t * 52)) and 15 < 9) c(74, 28, 4) else c(52, 28, 0), by + (if (y > 122) -5 else 0) + (y shr 3) % 2, y, if (y == 122) 9 else 4)
            for (i in 0 until 18) {
                val on = sin(t * 1.6f + i * 1.9f)
                if (on > -0.5f) g.box(c(84, 50, 10, 0.5f), W * 0.3f + sin(t + i) * 3 - 5 - on * 4, pool + 4f + i * 2, 6 + on * 8)
            }
            for (i in 0 until 26) { // spray hangs over the foot of the fall
                val k = (t * 0.1f + i / 26f) % 1
                g.box(0xDCECFF.o(0.2f * sin(k * PI.toFloat())), mid + sin(i * 51.7f) * wide * (0.6f + k * 0.7f) - 5, pool - 2 - k * 26, 10f, 3f)
            }
            for (i in 0 until 3) for (side in intArrayOf(-1, 1)) { // rings run out over the pool
                val f = (t * 0.35f + i / 3f) % 1; val half = wide * (0.5f + f * 1.4f)
                g.box(c(70, 54, 4, (1 - f) * 0.6f), mid + side * half * 0.6f - half * 0.25f, pool + 5 + f * 26, half * 0.5f)
            }
            for (i in 0 until 46) {
                val f = (t * (0.7f + i % 5 * 0.12f) + i * 0.37f) % 1
                g.box(0xFFFFFF.o((1 - f) * 0.7f), mid + sin(i * 33.3f) * wide * (0.5f + f * 0.35f), pool + 3 - sin(f * PI.toFloat()) * (6 + i % 4 * 4), 2f, 2f)
            }
            g.put(front)
            // A deer at the water: it drinks, then looks up.
            val dx = (W * 0.34f).roundToInt(); val dy = H - 34; val up = t % 16 > 9
            g.box(fur, dx, dy, 17, 7)
            g.box(dim, dx, dy + 5, 17, 2)
            for (k in intArrayOf(1, 4, 12, 15)) g.box(if (k % 3 != 0) fur else dim, dx + k, dy + 7, 2, 11)
            g.box(0xF0DCC0.o, dx + 16, dy + 1 - (if (sin(t * 5) > 0.92f) 1 else 0), 2, 3)
            for (k in 0 until 8) g.box(fur, dx - 1 - k * 0.6f, if (up) dy - k.toFloat() else dy + 2f + k, 4f, 2f)
            val hx = dx - 9; val hy = if (up) dy - 11 else dy + 9
            g.box(fur, hx, hy, 7, 4)
            g.box(eye, hx + 3, hy + 1)
            g.box(eye, hx, hy + 2)
            g.box(fur, hx + 6, hy - 2, 2, 2)
            for (k in intArrayOf(3, 6)) { g.box(dim, hx + k, hy - 6, 1, 6); g.box(dim, hx + k - 1, hy - 5) }
            for (f in flies) {
                val on = sin(t * f.pace * 4 + f.at) + p.kick * 0.5f
                if (on < 0) continue
                val x = f.x * W + sin(t * f.pace + f.at) * 16; val y = 92 + f.y * 108 + sin(t * f.pace * 1.7f + f.at * 2) * 8
                if (on > 0.5f) g.box(0xFFE278.o(0.28f), x - 1, y - 1, 3f, 3f)
                g.box(0xFFF0A0.o, x, y)
            }
        }
    }

    // ------------------------------------------------ a noodle shop on a wet street

    fun shop(): PixelFrame {
        val road = 166; val q = Dice(17)
        val copy = Bitmap.createBitmap(W * FINE, H * FINE, Bitmap.Config.ARGB_8888); val onCopy = Canvas(copy)
        val w = 150; val x0 = (W * 0.58f - w / 2).roundToInt(); val top = 74
        var far = emptyList<Light>(); var side = emptyList<Light>()
        val dark = c(8, 30)
        val back = picture(W, H) { g ->
            g.fade(0, 0, W, road, c(7, 56, -30), c(12, 56, -20), c(20, 54, 0), c(28, 54, 16))
            far = g.houses(q, -4, W, road, 70, 126, intArrayOf(c(13, 48, -10), c(15, 48, -4)), c(20, 48, 0))
            val wall = intArrayOf(c(9, 44, -18), c(11, 44, -14))
            side = g.houses(q, -10, x0 - 16, road, 84, 122, wall, c(17, 44, -8), 5) + g.houses(q, x0 + w + 8, W, road, 70, 112, wall, c(17, 44, -8), 5)
            // No lit windows behind the pole, the machine and the shop.
            side = side.filter { (it.x < x0 - 40 || it.x > x0 + w) && abs(it.x - W * 0.16f) > 7 }
            far = far.filter { it.y < 52 && abs(it.x - W * 0.16f) > 5 }
            g.halo(0xFF9A5A.o, x0 + w / 2f, 128f, 118, 0.42f)
            // The shop.
            g.box(c(15, 40, 6), x0, top - 22, w, road - top + 22)
            g.box(c(24, 40, 10), x0, top - 22, w, 2)
            for (j in top - 16 until top + 14 step 5) g.box(c(12, 40, 4), x0, j, w, 1)
            g.fade(x0 + 8, top + 26, w - 50, 46, 0xE79A50.o, 0xD97F45.o, 0xB9603C.o)
            for (i in 0 until 8) g.box(intArrayOf(0xB8523F.o, 0x7A4A5A.o, 0xE9D8B8.o)[i % 3], x0 + 14 + i * 11, top + 32, 6, 7)
            g.box(0x8A4A3A.o, x0 + 10, top + 39, w - 54, 2)
            g.box(c(20, 44, 12), x0 + 4, top + 66, w - 42, 26)
            g.box(0xC9834F.o, x0 + 2, top + 64, w - 38, 3)
            for (i in 0 until 6) g.box(c(14, 44, 10), x0 + 10 + i * 18, top + 72, 1, 18)
            for (i in 0..3) { g.box(0xD8566A.o, x0 + 15 + i * 25, road - 14, 13, 3); g.box(dark, x0 + 20 + i * 25, road - 11, 2, 11) }
            // The door.
            g.box(0xFFCF86.o, x0 + w - 36, top + 30, 26, road - top - 30)
            for (i in intArrayOf(0, 12, 24)) g.box(c(12, 40, 8), x0 + w - 36 + i, top + 30, 2, road - top - 30)
            for (j in top + 30 until road step 15) g.box(c(12, 40, 8), x0 + w - 36, j, 26, 1)
            // The striped roof.
            for (i in 0 until w + 12) {
                val red = i / 9 % 2 == 0; val dip = if (i % 9 == 0 || i % 9 == 8) 0 else 2
                g.box(if (red) 0xD24B5A.o else 0xF3E6D4.o, x0 - 6 + i, top + 12, 1, 10 + dip)
                g.box(if (red) 0x9C3348.o else 0xCDB9B0.o, x0 - 6 + i, top + 19, 1, 3 + dip)
            }
            // A machine with drinks.
            val vx = x0 - 34
            g.box(0x4F86C9.o, vx, road - 46, 24, 46)
            g.box(0x79AEE6.o, vx, road - 46, 24, 2)
            g.box(0xEAF6FF.o, vx + 3, road - 41, 18, 22)
            val cans = intArrayOf(0xE0596A.o, 0x58A86A.o, 0xE8B04A.o, 0x5A6AD0.o, 0xC06AC0.o)
            for (i in 0 until 10) g.box(cans[i * 3 % 5], vx + 4 + i % 5 * 3.4f, road - 38f + i / 5 * 10, 2f, 6f)
            g.box(0x22304A.o, vx + 4, road - 12, 16, 6)
            // A pole with wires.
            val px = (W * 0.16f).roundToInt(); val pole = c(6, 34, -20)
            g.box(pole, px, 22, 4, road - 22)
            g.box(pole, px - 12, 30, 28, 2)
            g.box(pole, px - 9, 40, 22, 2)
            g.box(c(24, 30, 0), px + 4, 58, 8, 13)
            for ((y, sag) in listOf(29 to 24, 39 to 17, 31 to 34)) for (x in 0 until W) g.box(pole, x.toFloat(), y + sag * (0.25f - ((x - px + W * 2) % (W * 0.8f) / (W * 0.8f) - 0.5f).pow(2)) * 2)
            g.box(c(26, 24, 0), 0, road - 2, W, 2)
            // A bicycle by the door.
            val bx = x0 + w + 14; val frame = 0xE8B04A.o
            for (k in intArrayOf(0, 19)) for (i in 0 until 24) g.box(c(50, 24, 10), bx + k + cos(i / 24f * TAU) * 6, road - 9 + sin(i / 24f * TAU) * 6)
            for (k in 0..10) { g.box(frame, bx + k.toFloat(), road - 9 - k * 0.8f); g.box(frame, bx + 10 + k * 0.6f, road - 9 - k * 0.9f); g.box(frame, bx + 5 + k, road - 16); g.box(frame, bx + 19 - k * 0.3f, road - 9f - k) }
            g.box(dark, bx + 2, road - 19, 6, 2)
            g.box(dark, bx + 14, road - 20, 5, 1)
        }
        val tall = (W * 0.93f).roundToInt()
        val wet = drops(9, 130)
        val blue = 0x7FE6FF.o; val rose = 0xFF7F9C.o; val white = 0xE8DDD0.o; val night = 0x2A2030.o
        return { g, t, p ->
            g.put(back)
            g.lit(side, t, 0.35f)
            g.lit(far, t + 30, 0.3f)
            // A tall sign on the next house.
            g.box(c(6, 40, -10), tall - 2, 62, 13, 58)
            g.box(0x7FE6FF.o(0.12f), tall - 8, 56, 25, 70)
            for (i in 0 until 4) {
                val on = if (flr(t * 1.5f) % 5 == i) 0xD8FBFF.o else if (i % 2 == 1) rose else blue; val y = 66 + i * 13
                g.box(on, tall, y, 9, 1); g.box(on, tall + 4, y - 1, 1, 10); g.box(on, tall + 1, y + 4, 7, 1); g.box(on, tall, y + 8, if (i % 2 == 1) 9 else 4, 1)
                if (i % 2 == 1) g.box(on, tall + 8, y, 1, 9)
            }
            // The sign: one tube is loose.
            val off = t % 9 > 8.3f && flr(t * 14) % 2 == 1; val sx = x0 + 34; val sy = top - 16
            g.box(c(7, 40, -10), sx - 4, sy - 3, 74, 22)
            if (!off) g.box(0xFF6E8C.o(0.16f), sx - 7, sy - 6, 80, 28)
            val pink = if (off) 0x6A3448.o else if (p.kick > 0.5f) 0xFFD0DA.o else rose
            // A bowl, two sticks and three waves of steam in light tubes.
            g.box(pink, sx + 2, sy + 7, 20, 2)
            for (j in 0 until 7) { g.box(pink, sx + 3 + j * 0.9f, sy + 9f + j, 2f); g.box(pink, sx + 19 - j * 0.9f, sy + 9f + j, 2f) }
            g.box(pink, sx + 8, sy + 15, 8, 2)
            for (i in 0 until 3) for (j in 0 until 6) g.box(blue, sx + 6 + i * 5 + sin(j * 1.3f + flr(t * 4) * 1.6f) * 1.2f, sy + j - 1f)
            g.sprite(NOODLE, sx + 30f, sy + 3f) { blue }
            g.box(pink, sx + 30, sy + 12, 32, 1)
            // The cook goes to and fro behind the counter.
            val cx = (x0 + 34 + sin(t * 0.35f) * 24).roundToInt(); val bob = flr(t * 3) % 2
            g.box(0x5A3348.o, cx, top + 46 + bob, 14, 18 - bob)
            g.box(0xFFD9B8.o, cx + 3, top + 41 + bob, 8, 6)
            for (i in intArrayOf(5, 8)) g.box(0x3A2030.o, cx + i, top + 43 + bob)
            g.box(0xFFF6EA.o, cx + 2, top + 37 + bob, 10, 4)
            g.box(0x5A3348.o, cx + (if (bob == 1) 12 else 13), top + 50, 7, 3)
            for (i in 0..1) g.steam(x0 + 26f + i * 46, top + 62f, t + i * 3, 26f, 3f)
            // Cloths over the counter.
            for (i in 0 until 5) g.box(if (i % 2 == 1) 0x3F5FA8.o else 0x4A6FC0.o, x0 + 9 + i * 20, top + 24, 18, 8 + (sin(t * 1.5f + i) * 1.2f).roundToInt())
            // Lanterns in the wind.
            for (i in 0 until 3) {
                val x = x0 + (if (i == 0) -2 else if (i == 1) w - 42 else w + 1) + (sin(t * 1.2f + i * 1.3f) * 1.6f).roundToInt(); val y = top + 26
                g.box(0xFF7850.o(0.18f), x - 8, y - 4, 17, 22)
                g.box(dark, x, y - 5, 1, 5)
                g.disc(0xE8503F.o, x, y + 6, 5, 1.2f)
                g.box(0xFFB070.o, x - 2, y + 2, 4, 9)
                g.box(dark, x - 2, y, 5, 1)
                g.box(dark, x - 2, y + 12, 5, 1)
            }
            // Someone goes home under an umbrella.
            val go = ((t * 9) % (W * 1.7f) - 30).roundToInt(); val step = flr(t * 5) % 2
            if (go < W + 20) {
                g.box(0x3C3450.o, go + 4, road - 25, 9, 16)
                g.box(0xE2B48E.o, go + 6, road - 31, 6, 6)
                g.box(night, go + 5, road - 32, 7, 3)
                g.box(0x22304A.o, go + (if (step == 1) 4 else 6), road - 9, 3, 9)
                g.box(0x22304A.o, go + (if (step == 1) 10 else 8), road - 9, 3, 9 - step)
                g.box(0xD9D2E0.o, go + 14, road - 41, 1, 22)
                for (j in 0 until 8) { val half = (sqrt(1 - ((7 - j) / 8f).pow(2)) * 15).roundToInt(); g.box(if (j < 3) 0xFFD35A.o else 0xD99A35.o, go + 13 - half, road - 49 + j, half * 2 + 1) }
            }
            val kx = x0 - 52; val tail = if (sin(t * 1.6f) > 0) 1 else 0
            g.sprite(CAT_UP, kx.toFloat(), road - 8f) { if (it == 'e' && t % 4 >= 0.15f) night else white }
            g.box(white, kx + 6, road - 3 - tail * 2, 2 + tail, 2)
            g.mirror(copy, onCopy, road, H - road, t, 2f, c(8, 50, -14, 0.5f), 1.3f)
            for (i in 0 until 24) { // drops burst on the street
                val k = (t * 1.7f + i * 0.41f) % 1; val a = sin(i * 57.3f + flr(t * 1.7f + i * 0.41f) * 9.1f) * 0.5f + 0.5f
                if (k < 0.5f) g.box(c(84, 40, 0, 0.6f - k), a * W - k * 6, road + 4f + i * 11 % (H - road - 6), 1 + k * 12)
            }
            g.rain(wet, t, c(82, 40, 0, 0.4f), 0, 0, W, H, 7)
        }
    }
}
