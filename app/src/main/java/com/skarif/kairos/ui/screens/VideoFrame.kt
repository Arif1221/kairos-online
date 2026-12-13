package com.skarif.kairos.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateUtils
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.skarif.kairos.R
import com.skarif.kairos.ui.components.stillBlur
import com.skarif.kairos.ui.components.formatTime

/**
 * Draws one frame of the lyric video at a time, for the export and the maker's live preview alike:
 * the background, a light shade at the foot, the cover and song at the top, the words in the middle
 * (by [KineticPlayer], as on the lyrics page), and a progress line with the time along the foot.
 *
 * Laid out for a 1080 px wide frame and scaled to [w]; the words are sized as on a 392 dp phone screen.
 * Building it does the slow work (blur, decoding); [draw] is cheap, except for a GIF or video background.
 */
internal class FrameArtist(context: Context, private val input: KineticVideo.Input, val w: Int, val h: Int) : AutoCloseable {
    val span = KineticVideo.window(input.lyrics, input.first, input.last)
    val durationMs = span.last - span.first
    val fps = input.fps
    private val k = w / 1080f
    private val accent = KineticVideo.brightAccent(input.accent)

    // The words' band: under the song at the top, over the progress line at the foot.
    private val pad = 72f * k
    private val thumb = 150f * k
    // With the song or the foot hidden, the words get that room too.
    private val bandTop = if (input.showSong) pad + thumb + 40f * k else pad
    private val footY = h - 120f * k
    private val bandH = ((if (input.showProgress || input.showBrand) footY - 70f * k else h - pad) - bandTop).coerceAtLeast(h * 0.3f)
    private val density = Density(w / 392f)
    private val player = KineticPlayer(
        input.lyrics, TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr), density,
        input.template, input.style, input.family, 40.sp * input.scale, input.centered,
        Ink(Color.White, Color(accent)), input.motion, 28 * density.density, w - 56 * density.density, bandH * 0.85f,
        input.first..input.last,
    )
    private val drawScope = CanvasDrawScope()

    private val font = runCatching { ResourcesCompat.getFont(context, R.font.urbanist) }.getOrNull() ?: Typeface.DEFAULT
    private val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textSize = 32f * k; color = 0xCCFFFFFF.toInt(); fontFeatureSettings = "tnum" }
    private val trackPaint = Paint().apply { color = 0x38FFFFFF }
    private val fillPaint = Paint().apply { color = -1 }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    // A GIF or video background changes every frame; anything else is drawn once into [still].
    private val gif: Movie?
    private val gifFrame: Bitmap?
    private val video: VideoFrames?
    private val still: Bitmap
    /** The preview fetches GIF and video frames off the main thread and hands them over here. */
    @Volatile var liveBack: Bitmap? = null
    /** True in the preview: [draw] then only uses [liveBack] for a GIF or video, never decodes. */
    var preview = false

    init {
        val own = input.own.takeIf { input.background == VideoBackground.OWN }
        gif = if (own?.kind == OwnMedia.Kind.GIF) runCatching {
            context.contentResolver.openInputStream(own.uri)?.use { Movie.decodeStream(it) }
        }.getOrNull()?.takeIf { it.width() > 0 && it.height() > 0 } else null
        gifFrame = gif?.let { Bitmap.createBitmap(it.width(), it.height(), Bitmap.Config.ARGB_8888) }
        video = if (own?.kind == OwnMedia.Kind.VIDEO) runCatching { VideoFrames(context, own) }.getOrNull()?.takeIf { it.ok } else null
        val image = if (own?.kind == OwnMedia.Kind.IMAGE) runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, own.uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                // No bigger than the frame needs.
                val s = maxOf(w.toFloat() / info.size.width, h.toFloat() / info.size.height).coerceAtMost(1f)
                d.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
            }
        }.getOrNull() else null
        still = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
            val cv = Canvas(b)
            val moving = gif != null || video != null
            if (!moving) drawStillBack(cv, image)
            // Over a photo or a busy picture the words need a touch more shade than over a blur.
            val sharp = input.background == VideoBackground.COVER || own != null
            if (!moving && sharp) cv.drawColor(0x2E000000)
            if (!moving) drawOverlay(cv, context, sharp)
        }
    }

    /** The overlay alone (shade, song, brand), for a moving background: drawn over each of its frames. */
    private val overlay: Bitmap? = if (gif != null || video != null) Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        val cv = Canvas(it)
        cv.drawColor(0x2E000000)
        drawOverlay(cv, context, true)
    } else null

    private fun drawStillBack(cv: Canvas, image: Bitmap?) {
        cv.drawColor(0xFF111112.toInt())
        val cover = input.cover
        when {
            image != null -> cropInto(cv, image)
            input.background == VideoBackground.COLOUR || cover == null -> colourBack(cv)
            input.background == VideoBackground.COVER -> cropInto(cv, cover)
            else -> {
                // The app's own Blur: a square soft cover over the whole frame, a little larger so its edge never shows.
                val soft = stillBlur(cover, input.blur).asAndroidBitmap()
                val side = maxOf(w, h) * 1.1f
                cv.drawBitmap(soft, null, RectF((w - side) / 2, (h - side) / 2, (w + side) / 2, (h + side) / 2), bitmapPaint)
            }
        }
    }

    /** The album colour, deep at the foot and lighter at the top, so the white words read on it. */
    private fun colourBack(cv: Canvas) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(input.accent, hsv)
        val top = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1].coerceIn(0.35f, 0.8f), 0.62f))
        val foot = android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + 20f) % 360f, hsv[1].coerceIn(0.35f, 0.85f), 0.22f))
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, w * 0.35f, h.toFloat(), top, foot, Shader.TileMode.CLAMP) })
    }

    /** [src] scaled to fill the frame, centred, the overflow cut off. */
    private fun cropInto(cv: Canvas, src: Bitmap) {
        val s = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val dw = src.width * s; val dh = src.height * s
        cv.drawBitmap(src, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), bitmapPaint)
    }

    /** The parts that never move: shades, the cover and song at the top, the brand at the foot. */
    private fun drawOverlay(cv: Canvas, context: Context, sharp: Boolean) {
        // A soft shade under the song at the top, and a deeper one under the words and the foot.
        cv.drawRect(0f, 0f, w.toFloat(), h * 0.3f, Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.3f, if (sharp) 0x66000000 else 0x40000000, 0, Shader.TileMode.CLAMP)
        })
        cv.drawRect(0f, h * 0.4f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, h * 0.4f, 0f, h.toFloat(), 0, if (sharp) 0xA6000000.toInt() else 0x80000000.toInt(), Shader.TileMode.CLAMP)
        })
        val cover = input.cover
        if (input.showBrand) {
            val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); textSize = 32f * k; color = 0xB3FFFFFF.toInt() }
            val label = context.getString(R.string.app_name)
            cv.drawText(label, w - pad - brand.measureText(label), footY + 62f * k, brand)
        }
        if (!input.showSong) return
        if (cover != null) {
            val r = RectF(pad, pad, pad + thumb, pad + thumb)
            val corner = 30f * k
            cv.save()
            cv.clipPath(Path().apply { addRoundRect(r, corner, corner, Path.Direction.CW) })
            val s = minOf(cover.width, cover.height)
            cv.drawBitmap(cover, Rect((cover.width - s) / 2, (cover.height - s) / 2, (cover.width + s) / 2, (cover.height + s) / 2), r, bitmapPaint)
            cv.restore()
            cv.drawRoundRect(r, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * k; color = 0x33FFFFFF })
        }
        val tx = if (cover != null) pad + thumb + 32f * k else pad
        val maxTextW = w - pad - tx
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); textSize = 50f * k; color = -1 }
        val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textSize = 40f * k; color = 0xC7FFFFFF.toInt() }
        val mid = pad + thumb / 2
        cv.drawText(TextUtils.ellipsize(input.title, name, maxTextW, TextUtils.TruncateAt.END).toString(), tx, mid - 8f * k, name)
        cv.drawText(TextUtils.ellipsize(input.artist, sub, maxTextW, TextUtils.TruncateAt.END).toString(), tx, mid + 46f * k, sub)
    }

    /** Draws the frame [ms] into the video (0 = its start) onto [cv]. */
    fun draw(cv: Canvas, ms: Long) {
        val moving = backFrame(ms)
        if (moving != null) {
            cv.drawColor(0xFF111112.toInt())
            cropInto(cv, moving)
            cv.drawBitmap(overlay!!, 0f, 0f, null)
        } else cv.drawBitmap(still, 0f, 0f, null)
        // The words, in their band.
        val composeCanvas = androidx.compose.ui.graphics.Canvas(cv)
        drawScope.draw(density, LayoutDirection.Ltr, composeCanvas, Size(w.toFloat(), h.toFloat())) {
            translate(0f, bandTop) {
                // The player centres the words on its own height, so it is given the band as its whole canvas.
                drawContext.size = Size(w.toFloat(), bandH)
                with(player) { frame(span.first + ms) }
            }
        }
        // Progress and the time.
        if (!input.showProgress) return
        val lineH = 6f * k
        val x1 = w - pad
        val f = (ms.toFloat() / durationMs).coerceIn(0f, 1f)
        cv.drawRoundRect(pad, footY, x1, footY + lineH, lineH / 2, lineH / 2, trackPaint)
        cv.drawRoundRect(pad, footY, pad + (x1 - pad) * f, footY + lineH, lineH / 2, lineH / 2, fillPaint)
        cv.drawText(formatTime((span.first + input.offsetMs + ms).coerceAtLeast(0)), pad, footY + 62f * k, timePaint)
    }

    /** The GIF or video frame for [ms], or null for a still background. In the preview, only what was handed over. */
    fun backFrame(ms: Long): Bitmap? {
        if (gif == null && video == null) return null
        if (preview) return liveBack
        return decodeBack(ms)
    }

    /** Decodes the GIF or video frame for [ms]. Slow: the preview calls it off the main thread. */
    fun decodeBack(ms: Long): Bitmap? {
        gif?.let { m ->
            val d = m.duration().takeIf { it > 0 } ?: 1000
            m.setTime((ms % d).toInt())
            gifFrame!!.eraseColor(0)
            m.draw(Canvas(gifFrame), 0f, 0f)
            return gifFrame
        }
        return video?.at(ms)
    }

    /** Whether the background moves (a GIF or video), so the preview knows to fetch its frames. */
    val moves: Boolean get() = gif != null || video != null

    override fun close() { video?.close() }
}

/**
 * A video's frames, looped, fetched a few at a time in order (far quicker than seeking to each one).
 * shortcut: frames are picked by index from the clip's frame count, so a variable frame rate drifts a little; fine for a background.
 */
private class VideoFrames(context: Context, own: OwnMedia) : AutoCloseable {
    private val r = MediaMetadataRetriever().apply { setDataSource(context, own.uri) }
    private val count = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0
    private val durMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    val ok = count > 0 && durMs > 0
    private var start = -1
    private var batch: List<Bitmap> = emptyList()

    fun at(ms: Long): Bitmap? {
        if (!ok) return null
        val i = ((ms % durMs) * count / durMs).toInt().coerceIn(0, count - 1)
        if (i !in start until start + batch.size) {
            batch = runCatching { r.getFramesAtIndex(i, minOf(BATCH, count - i)) }.getOrNull().orEmpty()
            start = i
        }
        return batch.getOrNull(i - start)
    }

    override fun close() { runCatching { r.release() } }

    private companion object { const val BATCH = 8 }
}
