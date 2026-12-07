package com.skarif.kairos.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.skarif.kairos.R
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.KineticStyle
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.ui.components.BLUR_STILL_RADIUS
import com.skarif.kairos.ui.components.BLUR_STILL_SIDE
import com.skarif.kairos.ui.components.blurredTiny
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Picked lyric lines as a shareable kinetic video: a 1080x1920 (9:16 story) MP4 with the words
 * moving exactly as on the lyrics page ([KineticPlayer] draws each frame), over the blurred cover,
 * with the song's own audio for those lines when it is a file on the phone.
 *
 * Made with the phone's own encoders (MediaCodec + MediaMuxer), no library. Frames are drawn on a
 * bitmap and handed to the H.264 encoder as YUV with exact timestamps; the audio is decoded, faded
 * in and out, and encoded to AAC. Run it off the main thread; cancelling the coroutine stops it.
 */
object KineticVideo {
    private const val FPS = 30
    /** Stories cap at about this; a longer pick is cut here. */
    const val MAX_MS = 30_000L
    private const val LEAD_MS = 500L
    private const val TAIL_MS = 700L

    data class Input(
        val lyrics: Lyrics,
        val first: Int,
        val last: Int,
        /** Lyrics timing offset: a line at lyrics time t plays at song time t + offset. */
        val offsetMs: Long,
        val cover: Bitmap?,
        val accent: Int,
        val title: String,
        val artist: String,
        val style: KineticStyle,
        val template: AppTemplate,
        val family: FontFamily,
        val scale: Float,
        val centered: Boolean,
        val motion: Boolean,
        /** The song's file (content uri), or null for a silent video (streamed songs). */
        val audio: Uri?,
    )

    /** The time span of the lines, in lyrics time: a little before the first, to just after the last (capped). */
    fun window(lyrics: Lyrics, first: Int, last: Int): LongRange {
        val start = (lyrics.lines[first].timeMs - LEAD_MS).coerceAtLeast(0)
        val lastEnd = lyrics.lines.getOrNull(last + 1)?.timeMs ?: (lyrics.lines[last].timeMs + 4000)
        return start..minOf(lastEnd + TAIL_MS, start + MAX_MS)
    }

    /** The album colour lifted to a bright tone, so it reads on the video's dark background. */
    internal fun brightAccent(argb: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, hsv)
        hsv[1] = hsv[1].coerceAtMost(0.75f)
        hsv[2] = hsv[2].coerceAtLeast(0.92f)
        return android.graphics.Color.HSVToColor(hsv)
    }

    /** Renders the video into [out]. [progress] gets 0..1. Returns whether it has the song's audio. */
    suspend fun render(context: Context, input0: Input, out: File, progress: (Float) -> Unit): Boolean {
        val input = input0.copy(accent = brightAccent(input0.accent))
        val span = window(input.lyrics, input.first, input.last)
        val durUs = (span.last - span.first) * 1000
        // Audio first (small, kept in memory), so both tracks can be added before the muxer starts.
        val audio = input.audio?.let { uri ->
            runCatching { encodeAudio(context, uri, (span.first + input.offsetMs) * 1000, durUs) }.getOrNull()
        }
        progress(0.05f)
        // Some encoders refuse 1080x1920; 720x1280 is supported nearly everywhere.
        var lastError: Throwable? = null
        for ((w, h) in listOf(1080 to 1920, 720 to 1280)) {
            try {
                encodeVideo(context, input, span, w, h, audio, out) { progress(0.05f + 0.95f * it) }
                return audio != null
            } catch (e: kotlinx.coroutines.CancellationException) {
                out.delete(); throw e
            } catch (e: Exception) {
                lastError = e; out.delete()
            }
        }
        throw lastError ?: IllegalStateException("No video encoder")
    }

    private class Sample(val data: ByteArray, val ptsUs: Long, val flags: Int)
    private class Encoded(val format: MediaFormat, val samples: List<Sample>)

    private suspend fun encodeVideo(
        context: Context, input: Input, span: LongRange, w: Int, h: Int, audio: Encoded?, out: File, progress: (Float) -> Unit,
    ) {
        val frames = ((span.last - span.first) * FPS / 1000).toInt().coerceAtLeast(1)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, if (w >= 1080) 10_000_000 else 6_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxing = false
        var videoTrack = -1
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            // A phone-sized layout: the frame is as wide as a 392 dp screen, so the words sit as on the page.
            val density = Density(w / 392f)
            val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
            val accent = Color(input.accent)
            val ink = Ink(
                Color.White, Color.White, Color.Black, accent,
                underline = input.template == AppTemplate.MIDNIGHT, square = input.template == AppTemplate.MONO,
            )
            val pad = 28 * density.density
            val maxW = w - 2 * pad
            val player = KineticPlayer(
                input.lyrics, measurer, density, input.template, input.style, input.family, 40.sp * input.scale,
                input.centered, ink, input.motion, pad, maxW, h * 0.5f, input.first..input.last,
            )
            val background = background(context, input, w, h)
            val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(frame)
            val composeCanvas = androidx.compose.ui.graphics.Canvas(canvas)
            val drawScope = CanvasDrawScope()
            val argb = IntArray(w * h)
            val barPaint = Paint().apply { color = input.accent }
            val info = MediaCodec.BufferInfo()

            fun drain(end: Boolean) {
                while (true) {
                    val i = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
                    when {
                        i == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end) return
                        i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrack = muxer.addTrack(codec.outputFormat)
                            val audioTrack = audio?.let { muxer.addTrack(it.format) }
                            muxer.start(); muxing = true
                            if (audio != null && audioTrack != null) {
                                val ai = MediaCodec.BufferInfo()
                                for (s in audio.samples) {
                                    ai.set(0, s.data.size, s.ptsUs, s.flags)
                                    muxer.writeSampleData(audioTrack, ByteBuffer.wrap(s.data), ai)
                                }
                            }
                        }
                        i >= 0 -> {
                            val buf = codec.getOutputBuffer(i)!!
                            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && muxing) {
                                buf.position(info.offset); buf.limit(info.offset + info.size)
                                muxer.writeSampleData(videoTrack, buf, info)
                            }
                            codec.releaseOutputBuffer(i, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                        }
                    }
                }
            }

            for (n in 0..frames) {
                currentCoroutineContext().ensureActive()
                val ms = n * 1000L / FPS
                canvas.drawBitmap(background, 0f, 0f, null)
                drawScope.draw(density, LayoutDirection.Ltr, composeCanvas, Size(w.toFloat(), h.toFloat())) {
                    with(player) { frame(span.first + ms) }
                }
                // A thin progress line along the bottom, in the album colour.
                canvas.drawRect(0f, h - 6f * density.density, w * n.toFloat() / frames, h.toFloat(), barPaint)
                frame.getPixels(argb, 0, w, 0, 0, w, h)
                var idx: Int
                while (true) {
                    idx = codec.dequeueInputBuffer(10_000)
                    if (idx >= 0) break
                    drain(false)
                }
                writeYuv(codec.getInputImage(idx)!!, argb, w, h)
                val last = n == frames
                codec.queueInputBuffer(idx, 0, w * h * 3 / 2, ms * 1000, if (last) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                drain(false)
                progress(n.toFloat() / frames)
            }
            drain(true)
        } finally {
            runCatching { codec.stop() }
            codec.release()
            if (muxing) runCatching { muxer.stop() }
            muxer.release()
        }
    }

    /** ARGB pixels into the encoder's YUV 4:2:0 image (BT.601 limited range), whatever its plane layout. */
    private fun writeYuv(image: Image, argb: IntArray, w: Int, h: Int) {
        val planes = image.planes
        val y = planes[0]
        val yBuf = y.buffer
        val row = ByteArray(w)
        for (r in 0 until h) {
            val o = r * w
            for (x in 0 until w) {
                val p = argb[o + x]
                val red = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
                row[x] = (((66 * red + 129 * g + 25 * b + 128) shr 8) + 16).toByte()
            }
            if (y.pixelStride == 1) { yBuf.position(r * y.rowStride); yBuf.put(row) }
            else for (x in 0 until w) yBuf.put(r * y.rowStride + x * y.pixelStride, row[x])
        }
        val u = planes[1]; val v = planes[2]
        val uBuf = u.buffer; val vBuf = v.buffer
        for (r in 0 until h / 2) {
            for (x in 0 until w / 2) {
                val p = argb[(2 * r) * w + 2 * x]
                val red = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
                uBuf.put(r * u.rowStride + x * u.pixelStride, (((-38 * red - 74 * g + 112 * b + 128) shr 8) + 128).toByte())
                vBuf.put(r * v.rowStride + x * v.pixelStride, (((112 * red - 94 * g - 18 * b + 128) shr 8) + 128).toByte())
            }
        }
    }

    /** The still part of every frame: the blurred cover, darkened toward the bottom, and the song along the foot. */
    private fun background(context: Context, input: Input, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        cv.drawColor(0xFF111112.toInt())
        val k = w / 1080f
        input.cover?.let { cover ->
            val blurred = blurredTiny(cover, side = BLUR_STILL_SIDE, radius = BLUR_STILL_RADIUS).asAndroidBitmap()
            val side = h * 1.1f
            cv.drawBitmap(blurred, null, RectF((w - side) / 2, (h - side) / 2, (w + side) / 2, (h + side) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0x66000000, 0xD9000000.toInt(), Shader.TileMode.CLAMP)
        })
        val font = runCatching { ResourcesCompat.getFont(context, R.font.urbanist) }.getOrNull() ?: Typeface.DEFAULT
        val pad = 84f * k
        val thumb = 132f * k
        val ty = h - 150f * k - thumb
        val cover = input.cover
        if (cover != null) {
            val r = RectF(pad, ty, pad + thumb, ty + thumb)
            cv.save()
            cv.clipPath(Path().apply { addRoundRect(r, 22f * k, 22f * k, Path.Direction.CW) })
            val s = minOf(cover.width, cover.height)
            cv.drawBitmap(cover, Rect((cover.width - s) / 2, (cover.height - s) / 2, (cover.width + s) / 2, (cover.height + s) / 2), r, Paint(Paint.FILTER_BITMAP_FLAG))
            cv.restore()
        }
        val tx = if (cover != null) pad + thumb + 32f * k else pad
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); textSize = 44f * k; color = -1 }
        val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textSize = 34f * k; color = 0xB3FFFFFF.toInt() }
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); textSize = 38f * k; color = input.accent }
        val maxTextW = w - pad - tx - 200f * k
        cv.drawText(TextUtils.ellipsize(input.title, name, maxTextW, TextUtils.TruncateAt.END).toString(), tx, ty + 58f * k, name)
        cv.drawText(TextUtils.ellipsize(input.artist, sub, maxTextW, TextUtils.TruncateAt.END).toString(), tx, ty + 108f * k, sub)
        cv.drawText("Kairos", w - pad - brand.measureText("Kairos"), ty + 108f * k, brand)
        return bmp
    }

    /**
     * The song from [fromUs] for [durUs] as AAC: decoded to 16-bit PCM, faded in and out so the clip
     * doesn't start or stop with a click, and encoded again. Null when the file has no usable audio.
     */
    private suspend fun encodeAudio(context: Context, uri: Uri, fromUs: Long, durUs: Long): Encoded? {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(context, uri, null)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            val inFormat = ex.getTrackFormat(track)
            ex.selectTrack(track)
            ex.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val pcm = ByteArrayOutputStream()
            var rate = inFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val toUs = fromUs + durUs
            val dec = MediaCodec.createDecoderByType(inFormat.getString(MediaFormat.KEY_MIME)!!)
            try {
                dec.configure(inFormat, null, null, 0)
                dec.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var done = false
                while (!done) {
                    currentCoroutineContext().ensureActive()
                    if (!inputDone) {
                        val i = dec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
                            if (n < 0 || ex.sampleTime > toUs) {
                                dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true
                            } else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                        }
                    }
                    val o = dec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        rate = dec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = dec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else if (o >= 0) {
                        // shortcut: whole decoded buffers before the start are skipped (about 20 ms off at most).
                        if (info.size > 0 && info.presentationTimeUs >= fromUs && info.presentationTimeUs < toUs) {
                            val b = dec.getOutputBuffer(o)!!
                            b.position(info.offset); b.limit(info.offset + info.size)
                            val bytes = ByteArray(info.size); b.get(bytes); pcm.write(bytes)
                        }
                        dec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || info.presentationTimeUs >= toUs) done = true
                    }
                }
            } finally { runCatching { dec.stop() }; dec.release() }
            if (channels !in 1..2 || pcm.size() == 0) return null
            val samples = ByteBuffer.wrap(pcm.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
            fade(samples, rate, channels)
            return encodeAac(samples, rate, channels)
        } finally { ex.release() }
    }

    /** 0.3 s fade in, 0.8 s fade out, on 16-bit PCM in place. */
    internal fun fade(pcm: ByteBuffer, rate: Int, channels: Int) {
        val frames = pcm.capacity() / (2 * channels)
        val fadeIn = (rate * 0.3).toInt().coerceAtMost(frames / 2)
        val fadeOut = (rate * 0.8).toInt().coerceAtMost(frames / 2)
        for (f in 0 until frames) {
            val g = when {
                f < fadeIn -> f.toFloat() / fadeIn
                f >= frames - fadeOut -> (frames - 1 - f).toFloat() / fadeOut
                else -> continue
            }
            for (c in 0 until channels) {
                val at = (f * channels + c) * 2
                pcm.putShort(at, (pcm.getShort(at) * g).toInt().toShort())
            }
        }
    }

    private suspend fun encodeAac(pcm: ByteBuffer, rate: Int, channels: Int): Encoded {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val out = ArrayList<Sample>()
        var outFormat: MediaFormat? = null
        try {
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()
            val info = MediaCodec.BufferInfo()
            val bytesPerFrame = 2 * channels
            var read = 0
            var inputDone = false
            while (true) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val i = enc.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = enc.getInputBuffer(i)!!
                        val n = minOf(buf.capacity(), pcm.capacity() - read) / bytesPerFrame * bytesPerFrame
                        val pts = read.toLong() / bytesPerFrame * 1_000_000 / rate
                        if (n <= 0) { enc.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true }
                        else {
                            pcm.limit(read + n); pcm.position(read); buf.put(pcm); pcm.limit(pcm.capacity())
                            enc.queueInputBuffer(i, 0, n, pts, 0); read += n
                        }
                    }
                }
                val o = enc.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) outFormat = enc.outputFormat
                else if (o >= 0) {
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0) {
                        val b = enc.getOutputBuffer(o)!!
                        b.position(info.offset); b.limit(info.offset + info.size)
                        out += Sample(ByteArray(info.size).also { b.get(it) }, info.presentationTimeUs, info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME)
                    }
                    enc.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally { runCatching { enc.stop() }; enc.release() }
        return Encoded(outFormat ?: error("AAC encoder gave no format"), out)
    }
}
