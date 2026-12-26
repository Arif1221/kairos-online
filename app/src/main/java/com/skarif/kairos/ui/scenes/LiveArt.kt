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
import android.opengl.GLES30
import android.opengl.GLUtils
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.graphics.ColorUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Where the photos of [LiveScene.picture] are; set as the app starts. */
@Volatile internal var sceneResources: Resources? = null

/**
 * A live wallpaper: the graphics chip works it out dot by dot on a thread of its own, and a frame only shows the
 * newest picture. Without a chip that can, it is a still wash of the scene's colours. [still]: painted once, in full detail.
 */
internal class LiveArt(private val scene: LiveScene, private val o: Kit, private val day: Boolean, still: Boolean = false) : SceneFrame {
    private val inks = if (!day) scene.night.map { (l, s, turn) -> o.c(l, s, turn) } else scene.day.map { (l, s, turn) ->
        // Silk by day was nearly white: deeper, unless the cover is grey, which would only get gloomy.
        var light = if (still) l else l * 1.1f - 10
        light += (100 - light) * 0.35f * (1 - o.rich)
        // A blue is darker to the eye than a yellow of the same lightness, and dark words lie on it.
        while (light < 97 && Color.luminance(o.day(light, s * 0.95f, turn)) < DAY_FLOOR) light++
        o.day(light, s * 0.95f, turn)
    }.mapIndexed { i, album ->
        var c = scene.real?.let { ColorUtils.blendARGB(it[i], album, ALBUM_HINT) } ?: album
        while (Color.luminance(c) < DAY_FLOOR) c = ColorUtils.blendARGB(c, Color.WHITE, 0.03f)
        c
    }
    private val colours = parts(inks)
    private val lamp = parts(listOf(o.rgba(255, 190, 96, 1f)))
    private fun parts(of: List<Int>) = FloatArray(of.size * 3) { i -> val c = of[i / 3]; when (i % 3) { 0 -> Color.red(c); 1 -> Color.green(c); else -> Color.blue(c) } / 255f }
    private val k = min(1f, sqrt((if (still) STILL_MOST else if (scene.picture != 0) PHOTO_MOST else MOST) / (o.w * o.h)))
    @Volatile private var w = (o.w * k).toInt().coerceAtLeast(1)
    @Volatile private var h = (o.h * k).toInt().coerceAtLeast(1)

    /** The newest picture, upside down as the chip gives it. */
    @Volatile private var shown: Bitmap? = null
    private var spare: Bitmap? = null
    private val busy = AtomicBoolean()
    private var asked = -1f
    private var last = 0L
    private var lastT = 0f
    /** How many pictures in a row took nearly all the time there was. */
    private var behind = 0
    private val box = RectF(0f, 0f, o.w, o.h)

    init { runCatching { CHIP.submit { render(20f, 0f, 0f) }.get() } }

    private fun render(t: Float, level: Float, kick: Float) {
        val began = SystemClock.elapsedRealtime()
        val since = began - last; last = began
        val moved = t - lastT; lastT = t
        val into = spare?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (!Chip.draw(scene, into, t, level, kick, day, colours, lamp, o.album)) return
        spare = shown
        shown = into
        // A slow chip gets fewer dots rather than a picture that stutters.
        // Only one that can't keep up, picture after picture: a single hitch, as a page opens, once cost a scene its detail for good.
        behind = if (keepsUp(SystemClock.elapsedRealtime() - began, since, moved)) 0 else behind + 1
        if (behind >= 12 && w * h > 60_000) { behind = 0; w = (w * 0.8f).toInt(); h = (h * 0.8f).toInt() }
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
        const val STILL_MOST = 1.3e6f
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
    private const val TAG = "KairosWallpaper"
    private var ready = false
    private var broken = false
    private val programs = HashMap<LiveScene, Int>()
    private val photos = HashMap<Int, Int>()
    private var target = 0 to 0
    private var pixels: ByteBuffer = ByteBuffer.allocate(0)

    fun draw(scene: LiveScene, into: Bitmap, t: Float, level: Float, kick: Float, day: Boolean, colours: FloatArray, lamp: FloatArray, album: Boolean): Boolean {
        if (broken) return false
        try {
            if (!ready) start()
            val w = into.width; val h = into.height
            if (target != w to h) {
                GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_RGBA8, w, h)
                GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_RENDERBUFFER, buffer)
                check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) { "no picture of $w x $h" }
                pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
                target = w to h
            }
            val all = programs.getOrPut(scene) { build(scene) }
            fun at(name: String) = GLES30.glGetUniformLocation(all, name)
            GLES30.glViewport(0, 0, w, h)
            GLES30.glUseProgram(all)
            if (scene.picture != 0) GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photos.getOrPut(scene.picture) { photo(scene.picture) })
            GLES30.glUniform2f(at("R"), w.toFloat(), h.toFloat())
            GLES30.glUniform1f(at("T"), t)
            GLES30.glUniform1f(at("L"), level)
            GLES30.glUniform1f(at("K"), kick)
            GLES30.glUniform1f(at("D"), if (day) 1f else 0f)
            GLES30.glUniform3fv(at("C"), 7, colours, 0)
            GLES30.glUniform3fv(at("G"), 1, lamp, 0)
            GLES30.glUniform1f(at("A"), if (album) 1f else 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            pixels.rewind()
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
            val error = GLES30.glGetError()
            check(error == GLES30.GL_NO_ERROR && pixels.get(3).toInt() != 0) { "nothing drawn, error $error" }
            into.copyPixelsFromBuffer(pixels)
            return true
        } catch (e: Throwable) { // no such chip, or its driver gave up: the last picture stays
            Log.w(TAG, "No live wallpaper", e)
            broken = true
            return false
        }
    }

    private var buffer = 0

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
        val id = IntArray(1)
        GLES30.glGenFramebuffers(1, id, 0); GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, id[0])
        GLES30.glGenRenderbuffers(1, id, 0); GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, id[0])
        buffer = id[0]
        ready = true
    }

    private fun photo(res: Int): Int {
        val pic = checkNotNull(BitmapFactory.decodeResource(sceneResources, res, BitmapFactory.Options().apply { inScaled = false })) { "no photo" }
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        for (side in listOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, side, GLES30.GL_CLAMP_TO_EDGE)
        for (size in listOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, size, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, pic, 0)
        pic.recycle()
        return id[0]
    }

    private fun build(scene: LiveScene): Int {
        val all = GLES30.glCreateProgram()
        for ((kind, code) in listOf(GLES30.GL_VERTEX_SHADER to CORNERS, GLES30.GL_FRAGMENT_SHADER to LIVE_HEAD + scene.code + LIVE_TAIL)) {
            val part = GLES30.glCreateShader(kind)
            GLES30.glShaderSource(part, code)
            GLES30.glCompileShader(part)
            val ok = IntArray(1)
            GLES30.glGetShaderiv(part, GLES30.GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { GLES30.glGetShaderInfoLog(part) }
            GLES30.glAttachShader(all, part)
        }
        GLES30.glLinkProgram(all)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(all, GLES30.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { GLES30.glGetProgramInfoLog(all) }
        return all
    }

    private const val CORNERS = "#version 300 es\nvoid main() { gl_Position = vec4(gl_VertexID == 1 ? 3 : -1, gl_VertexID == 2 ? 3 : -1, 0, 1); }"
}
