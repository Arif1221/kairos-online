package com.skarif.kairos.ui.scenes

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.skarif.kairos.data.SceneId
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

/** Where the shaders and photos of [LiveScene] are; set as the app starts. */
@Volatile internal var sceneResources: Resources? = null

/** Where painted sheets are kept, so a phone needs its second or two for each only once. An update has new ones: the name has its time. */
@Volatile internal var sceneCache: File? = null
internal const val SHEETS = "scenes-"

/** How much of the album's colours a place with colours of its own takes on. */
internal const val ALBUM_HINT = 0.22f

/**
 * A live wallpaper: the graphics chip works it out dot by dot on a thread of its own, and a frame only shows the
 * newest picture. Without a chip that can, it is a still wash of the scene's colours.
 */
internal class LiveArt(id: SceneId, private val o: Kit, private val day: Boolean) : SceneFrame {
    private val scene = LIVE.getValue(id)
    private val inks = scene.colours.map { (l, s, turn) ->
        if (!day) return@map o.c(l, s, turn)
        var light = 58 + l * 0.4f
        light += (100 - light) * 0.35f * (1 - o.rich) // a grey cover would only get gloomy
        // A blue is darker to the eye than a yellow of the same lightness, and dark words lie on it.
        while (light < 97 && Color.luminance(o.day(light, s * 1.1f, turn)) < DAY_FLOOR) light++
        o.day(light, s * 1.1f, turn)
    }
    private val look = Chip.Look(
        id, scene, day, if (scene.move != null && !o.album) FloatArray(21) /* its own */ else FloatArray(inks.size * 3) { i -> val c = inks[i / 3]; when (i % 3) { 0 -> Color.red(c); 1 -> Color.green(c); else -> Color.blue(c) } / 255f },
        if (o.album && (scene.place || scene.photo != null)) ALBUM_HINT else 0f, keep = scene.place || !o.album,
    )
    private val k = min(1f, sqrt((if (scene.photo != null) PHOTO_MOST else if (scene.place) PLACE_MOST else MOST) / (o.w * o.h)))
    @Volatile private var w = (o.w * k).toInt().coerceAtLeast(1)
    @Volatile private var h = (o.h * k).toInt().coerceAtLeast(1)

    /** The newest picture, upside down as the chip gives it. */
    @Volatile private var shown: Bitmap? = null
    private var spare: Bitmap? = null
    private val busy = AtomicBoolean()
    private var asked = -1f
    private var last = 0L
    private var lastT = 0f
    /** Goes up by two with each picture that took nearly all the time there was, and down by one with each that did not. */
    private var behind = 0
    private val box = RectF(0f, 0f, o.w, o.h)

    init { runCatching { CHIP.submit { render(20f, 0f, 0f) }.get() } }

    private fun render(t: Float, level: Float, kick: Float) {
        val began = SystemClock.elapsedRealtime()
        val since = began - last; last = began
        val moved = t - lastT; lastT = t
        val into = spare?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (!Chip.draw(look, into, t, level, kick)) return
        spare = shown
        shown = into
        // A slow chip gets fewer dots rather than a picture that stutters.
        // Only one where a good third come late, for a while: a single hitch, as a page opens, once cost a scene its detail for good.
        behind = if (keepsUp(SystemClock.elapsedRealtime() - began, since, moved)) (behind - 1).coerceAtLeast(0) else behind + 2
        if (behind >= 24 && w * h > 60_000) { behind = 0; w = (w * 0.8f).toInt(); h = (h * 0.8f).toInt() }
    }

    override fun draw(g: Canvas, t: Float, dt: Float, p: ScenePulse) {
        if (shown != null && t != asked && Looper.myLooper() != Looper.getMainLooper()) {
            // Painted off the main thread, there is time to wait for the picture of this very moment.
            asked = t
            val level = p.level; val kick = p.kick
            runCatching { CHIP.submit { render(t, level, kick) }.get() }
        } else if (shown != null && abs(t - asked) >= STEP && busy.compareAndSet(false, true)) {
            asked = t
            val level = p.level; val kick = p.kick
            CHIP.execute { try { render(t, level, kick) } finally { busy.set(false) } }
        }
        val b = shown
        if (b == null) with(o) { g.wash(0f, 0f, w, h, 0f to inks[0], 0.33f to inks[1], 0.66f to inks[2], 1f to inks[3]) }
        else {
            g.save(); g.scale(1f, -1f, 0f, o.h / 2)
            g.drawBitmap(b, null, box, o.pic)
            g.restore()
        }
    }

    private companion object {
        const val MOST = 3e5f
        /** Most of a place is on its sheets, so its frames are quick. */
        const val PLACE_MOST = 4.5e5f
        /** A photo shows it sooner when it has few dots. */
        const val PHOTO_MOST = 3.6e5f
        /** The least light of a colour by day: black words on it stay well readable. */
        const val DAY_FLOOR = 0.27f
        /** Less than one of the 33 ms steps scenes move in, or every other one would be left out. */
        const val STEP = 1 / 50f
        /** All wallpapers share one chip, and it may only be used from one thread. */
        val CHIP = Executors.newSingleThreadExecutor { r -> Thread(r, "wallpaper").apply { isDaemon = true } }
    }
}

/**
 * Whether the chip is quick enough: a picture took [took] ms, came [since] ms after the one before, and the scene [moved] on that many
 * seconds between them. In steps of more than 0.05 s it stutters. While paused steps come seldom but are small, and the chip runs slower.
 */
internal fun keepsUp(took: Long, since: Long, moved: Float) = took < 20 || took <= since * 0.85f && moved <= 0.05f

/** OpenGL without a window. Only for the wallpaper thread. */
private object Chip {
    /** A scene in its colours. [hint]: how much of the album is in one that has its own. [keep]: it will come again just like this, so its sheets are saved. */
    class Look(val id: SceneId, val scene: LiveScene, val day: Boolean, val colours: FloatArray, val hint: Float, val keep: Boolean)

    /** What the sheets of a scene were painted for. */
    private data class Sheets(val id: SceneId, val w: Int, val h: Int, val day: Boolean, val colours: List<Float>)
    private enum class Part { MAIN, SHEET, BITS }

    private const val TAG = "KairosWallpaper"
    /** Sheets kept: the one on screen, the one before it, and what is chosen from. */
    private const val KEEP = 4
    /** A sheet can take the chip a second. In strips, so that the page gets its turn in between. */
    private const val STRIPS = 32
    /** Bytes of saved sheets; past that the ones not seen for longest go. */
    private const val SAVED = 64L shl 20
    private var ready = false
    /** The ones this chip can't draw: another may still work. */
    private val broken = HashSet<SceneId>()
    private val programs = HashMap<Pair<LiveScene, Part>, Int>()
    private val photos = HashMap<Int, Int>()
    private val sheets = LinkedHashMap<Sheets, IntArray>(8, 0.75f, true)
    private var target = 0 to 0
    private var pixels: ByteBuffer = ByteBuffer.allocate(0)
    private var page = 0
    private var easel = 0
    private var buffer = 0

    fun draw(look: Look, into: Bitmap, t: Float, level: Float, kick: Float): Boolean {
        if (look.id in broken) return false
        try {
            if (!ready) start()
            val w = into.width; val h = into.height
            if (target != w to h) {
                glRenderbufferStorage(GL_RENDERBUFFER, GL_RGBA8, w, h)
                glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, buffer)
                check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "no picture of $w x $h" }
                pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
                target = w to h
            }
            val scene = look.scene
            val v = view(scene, w, h)
            // The size of the whole scene, in dots as large as those of the picture.
            val high = h / (2 * v[3]); val wide = high * 2 * maxOf(EDGE, v[2])
            fun use(part: Part, dotsW: Int): Int {
                val all = programs.getOrPut(scene to part) { build(look, part) }
                fun at(name: String) = glGetUniformLocation(all, name)
                glUseProgram(all)
                glUniform2f(at("R"), wide, high); glUniform2f(at("S"), dotsW.toFloat(), h.toFloat()); glUniform4fv(at("V"), 1, v, 0)
                glUniform1f(at("T"), t * scene.pace); glUniform1f(at("L"), level); glUniform1f(at("K"), kick); glUniform1f(at("D"), if (look.day) 1f else 0f); glUniform1f(at("M"), look.hint)
                glUniform3fv(at("C"), 7, look.colours, 0)
                glUniform1i(at("A"), 0); glUniform1i(at("B"), 1); glUniform1i(at("P"), 2)
                return all
            }
            if (scene.sheets > 0 || scene.move != null) {
                val name = look.id.name.lowercase()
                val key = if (scene.move != null) Sheets(look.id, 0, 0, false, emptyList()) else Sheets(look.id, w, h, look.day && !scene.place, if (scene.place) emptyList() else look.colours.asList())
                val made = sheets[key] ?: (if (scene.move != null) IntArray(2) { n -> photo(checkNotNull(sceneResources).assets.open("scenes/$name$n.webp").use(BitmapFactory::decodeStream)) } else IntArray(scene.sheets) { n ->
                    val sheetW = ceil(wide).toInt()
                    // Only what is seen of it, and a little more: it sways.
                    val margin = sheetW * 0.03f
                    val from = if (n == 1 && scene.rolls) 0 else (((v[0] - v[2]) / (wide / high) + 0.5f) * sheetW - margin).toInt().coerceAtLeast(0)
                    val to = if (n == 1 && scene.rolls) sheetW else ceil(((v[0] + v[2]) / (wide / high) + 0.5f) * sheetW + margin).toInt().coerceAtMost(sheetW)
                    val file = if (look.keep) sceneCache?.let { File(it, "${look.id}-$n-$w-$h-${key.day}-${key.colours.hashCode()}") } else null
                    paint(n, sheetW, h, from, to, file) { glUniform1i(glGetUniformLocation(use(Part.SHEET, sheetW), "N"), n) }
                }).also {
                    sheets[key] = it
                    if (sheets.size > KEEP) sheets.entries.first().let { (old, them) -> glDeleteTextures(them.size, them, 0); sheets.remove(old) }
                }
                made.forEachIndexed { i, id -> glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, id) }
            }
            scene.photo?.let { (night, day) ->
                val res = if (look.day) day else night
                glActiveTexture(GL_TEXTURE2)
                glBindTexture(GL_TEXTURE_2D, photos.getOrPut(res) { photo(BitmapFactory.decodeResource(sceneResources, res, BitmapFactory.Options().apply { inScaled = false })) })
            }
            glViewport(0, 0, w, h)
            use(Part.MAIN, w)
            glDrawArrays(GL_TRIANGLES, 0, 3)
            if (scene.bits > 0) {
                use(Part.BITS, w)
                glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
                glColorMask(true, true, true, false) // what flies is see-through, the picture isn't
                glDrawArraysInstanced(GL_TRIANGLE_STRIP, 0, 4, scene.bits)
                glDisable(GL_BLEND); glColorMask(true, true, true, true)
            }
            pixels.rewind()
            glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
            val error = glGetError()
            check(error == GL_NO_ERROR && pixels.get(3).toInt() != 0) { "nothing drawn, error $error" }
            into.copyPixelsFromBuffer(pixels)
            return true
        } catch (e: Throwable) { // no such chip, or its driver gave up: the last picture stays
            Log.w(TAG, "No live wallpaper: ${look.id}", e)
            broken += look.id
            return false
        }
    }

    /** What is seen of a scene in a picture of [w] by [h]: its middle, and half its width and height. */
    private fun view(scene: LiveScene, w: Int, h: Int): FloatArray {
        val shape = w / h.toFloat()
        val zoom = (scene.wide / shape).coerceIn(1f, MOST_SKY)
        val half = shape * zoom / 2
        val edge = maxOf(EDGE, half)
        return floatArrayOf(scene.at.coerceIn(half - edge, edge - half), 0.5f + (zoom - 1) * (scene.low - 0.5f), half, zoom / 2)
    }
    /** Half the width of a scene, on the desktop's 16 by 9. */
    private const val EDGE = 8 / 9f
    private const val MOST_SKY = 1.6f

    /** Paints sheet [n], from column [from] to [to], or takes it from [saved]. */
    private fun paint(n: Int, w: Int, h: Int, from: Int, to: Int, saved: File?, use: () -> Unit): Int {
        val id = texture(if (n == 1) GL_REPEAT else GL_CLAMP_TO_EDGE)
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA8, w, h)
        val bytes = (to - from) * h * 4
        if (saved != null && saved.length() == bytes.toLong()) {
            val all = saved.inputStream().channel.use { it.map(FileChannel.MapMode.READ_ONLY, 0, bytes.toLong()) }
            glTexSubImage2D(GL_TEXTURE_2D, 0, from, 0, to - from, h, GL_RGBA, GL_UNSIGNED_BYTE, all)
            saved.setLastModified(System.currentTimeMillis())
            return id
        }
        glBindFramebuffer(GL_FRAMEBUFFER, easel)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, id, 0)
        try {
            check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "no sheet of $w x $h" }
            // The code reads both sheets, also while one is painted: then from an empty place.
            for (i in 0..1) { glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, 0) }
            glViewport(0, 0, w, h)
            use()
            glEnable(GL_SCISSOR_TEST)
            for (i in 0 until STRIPS) {
                val y = h * i / STRIPS
                glScissor(from, y, to - from, h * (i + 1) / STRIPS - y)
                glDrawArrays(GL_TRIANGLES, 0, 3)
                glFinish()
            }
            if (saved != null) runCatching { // a full phone only means it is painted again next time
                val all = ByteBuffer.allocateDirect(bytes)
                glReadPixels(from, 0, to - from, h, GL_RGBA, GL_UNSIGNED_BYTE, all)
                val folder = saved.parentFile!!.apply { mkdirs() }
                val part = File(folder, "part")
                part.outputStream().channel.use { out -> while (all.hasRemaining()) out.write(all) }
                part.renameTo(saved)
                var room = SAVED
                folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.forEach { room -= it.length(); if (room < 0) it.delete() }
            }
        } finally { glDisable(GL_SCISSOR_TEST); glBindFramebuffer(GL_FRAMEBUFFER, page) }
        return id
    }

    private fun start() {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "no display" }
        val config = arrayOfNulls<EGLConfig>(1)
        val n = IntArray(1)
        // 0x40: OpenGL ES 3.
        EGL14.eglChooseConfig(display, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE), 0, config, 0, 1, n, 0)
        check(n[0] > 0) { "no OpenGL ES 3" }
        // The page goes first: 0x3100 to 0x3103 is a low place in the chip's queue.
        val yields = EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS).orEmpty().contains("EGL_IMG_context_priority")
        val context = EGL14.eglCreateContext(display, config[0], EGL14.EGL_NO_CONTEXT, if (yields) intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, 0x3100, 0x3103, EGL14.EGL_NONE) else intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        val surface = EGL14.eglCreatePbufferSurface(display, config[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "no context" }
        val id = IntArray(2)
        glGenFramebuffers(2, id, 0); page = id[0]; easel = id[1]
        glBindFramebuffer(GL_FRAMEBUFFER, page)
        glGenRenderbuffers(1, id, 0); glBindRenderbuffer(GL_RENDERBUFFER, id[0])
        buffer = id[0]
        sceneCache?.let { now -> now.parentFile?.listFiles { f -> f.name.startsWith(SHEETS) && f != now }?.forEach { it.deleteRecursively() } }
        ready = true
    }

    private fun texture(across: Int): Int {
        val id = IntArray(1)
        glGenTextures(1, id, 0); glBindTexture(GL_TEXTURE_2D, id[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, across); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        for (size in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, size, GL_LINEAR)
        return id[0]
    }

    private fun photo(read: Bitmap?): Int {
        val pic = checkNotNull(read) { "no photo" }
        val id = texture(GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, pic, 0)
        pic.recycle()
        return id
    }

    private fun build(look: Look, part: Part): Int {
        fun file(name: String) = checkNotNull(sceneResources).assets.open("scenes/$name.glsl").use { it.reader().readText() }
        val place = look.scene.place
        val head = "#version 300 es\n" + (if (place) "#define PLACE\n" else "") + file("head") + (if (place) file("place") else "") + (look.scene.move?.let { it + file("pic") } ?: file(look.id.name.lowercase()))
        val all = glCreateProgram()
        val codes = when (part) {
            Part.MAIN -> CORNERS to head + file("look") + file("main")
            Part.SHEET -> CORNERS to head + file("sheet")
            Part.BITS -> head + file("spot") to head + file("look") + file("bit")
        }
        for ((kind, code) in listOf(GL_VERTEX_SHADER to codes.first, GL_FRAGMENT_SHADER to codes.second)) {
            val shader = glCreateShader(kind)
            glShaderSource(shader, code)
            glCompileShader(shader)
            val ok = IntArray(1)
            glGetShaderiv(shader, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "${look.id} $part: ${glGetShaderInfoLog(shader)}" }
            glAttachShader(all, shader)
            glDeleteShader(shader)
        }
        glLinkProgram(all)
        val ok = IntArray(1)
        glGetProgramiv(all, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "${look.id} $part: ${glGetProgramInfoLog(all)}" }
        return all
    }

    private const val CORNERS = "#version 300 es\nvoid main() { gl_Position = vec4(gl_VertexID == 1 ? 3 : -1, gl_VertexID == 2 ? 3 : -1, 0, 1); }"
}
