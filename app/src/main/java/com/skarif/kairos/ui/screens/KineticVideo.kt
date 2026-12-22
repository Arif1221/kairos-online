package com.skarif.kairos.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Movie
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
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateUtils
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
import com.skarif.kairos.ui.components.stillBlur
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The video's shape. All are 1080 wide; a phone that can't encode that falls back to two thirds. */
enum class VideoSize(val label: String, val ratio: String, val w: Int, val h: Int) {
    STORY("Story", "9:16", 1080, 1920),
    POST("Post", "4:5", 1080, 1350),
    SQUARE("Square", "1:1", 1080, 1080),
}

/** How sharp the video is: its width (the height follows the size's shape) and how much detail it may keep. */
enum class VideoQuality(val label: String, val sub: String, val width: Int) {
    STANDARD("Standard", "720p", 720),
    HIGH("High", "1080p", 1080),
}

/** What is behind the words. */
enum class VideoBackground(val label: String) { BLUR("Blur"), COVER("Cover"), COLOUR("Album colour"), OWN("Your own") }

/** A photo, GIF or video from the phone, for [VideoBackground.OWN]. */
class OwnMedia(val uri: Uri, val kind: Kind) {
    enum class Kind { IMAGE, GIF, VIDEO }
    companion object {
        fun of(context: Context, uri: Uri): OwnMedia? {
            val type = context.contentResolver.getType(uri) ?: return null
            return when {
                type == "image/gif" -> OwnMedia(uri, Kind.GIF)
                type.startsWith("image/") -> OwnMedia(uri, Kind.IMAGE)
                type.startsWith("video/") -> OwnMedia(uri, Kind.VIDEO)
                else -> null
            }
        }
    }
}

/**
 * Picked lyric lines as a shareable kinetic video: an MP4 (Story, Post or Square) with the words moving
 * exactly as on the lyrics page ([KineticPlayer] draws them), over the cover blurred the way the app blurs
 * it, the plain cover, the album colour or your own photo, GIF or video, with the song's own audio.
 *
 * Every frame is drawn by a [FrameArtist], which the maker's live preview uses too, so what you see is what
 * you get. Frames are drawn straight onto the encoder's surface on the GPU; a phone that can't do that gets
 * the older way (drawn on a bitmap and converted to YUV by hand). The audio is decoded, faded in and out,
 * and encoded to AAC. Run it off the main thread; cancelling the coroutine stops it.
 */
object KineticVideo {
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
        val align: com.skarif.kairos.data.LyricsAlign,
        val motion: Boolean,
        /** The song's audio (a content or file uri), or null for a silent video. */
        val audio: Uri?,
        val size: VideoSize = VideoSize.STORY,
        val background: VideoBackground = VideoBackground.BLUR,
        val own: OwnMedia? = null,
        /** The Blur background's amount (the app's own setting), 0..1. */
        val blur: Float = 0.5f,
        /** What sits around the words: the cover and song at the top, the progress line and time, the app's name. */
        val showSong: Boolean = true,
        val showProgress: Boolean = true,
        val showBrand: Boolean = true,
        val quality: VideoQuality = VideoQuality.HIGH,
        /** 30 or 60 frames a second. 60 is smoother and takes about twice as long to make. */
        val fps: Int = 30,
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
    suspend fun render(context: Context, input: Input, out: File, progress: (Float) -> Unit): Boolean {
        val span = window(input.lyrics, input.first, input.last)
        val durUs = (span.last - span.first) * 1000
        // Audio first (small, kept in memory), so both tracks can be added before the muxer starts.
        val audio = input.audio?.let { uri ->
            runCatching { encodeAudio(context, uri, (span.first + input.offsetMs) * 1000, durUs) }.getOrNull()
        }
        progress(0.05f)
        // Some encoders refuse 1080 wide; two thirds of it is supported nearly everywhere.
        var lastError: Throwable? = null
        val full = input.quality.width to input.size.h * input.quality.width / input.size.w
        // Encoders want even sides.
        for ((w, h) in listOf(full, full.first * 2 / 3 to full.second * 2 / 3).map { (a, b) -> (a and 1.inv()) to (b and 1.inv()) }.distinct()) {
            for (onSurface in listOf(true, false)) {
                try {
                    FrameArtist(context, input, w, h).use { artist ->
                        encodeVideo(artist, onSurface, audio, out) { progress(0.05f + 0.95f * it) }
                    }
                    return audio != null
                } catch (e: kotlinx.coroutines.CancellationException) {
                    out.delete(); throw e
                } catch (e: Exception) {
                    lastError = e; out.delete()
                }
            }
        }
        throw lastError ?: IllegalStateException("No video encoder")
    }

    private class Sample(val data: ByteArray, val ptsUs: Long, val flags: Int)
    private class Encoded(val format: MediaFormat, val samples: List<Sample>)

    /**
     * Encodes [artist]'s frames. [onSurface]: drawn with the GPU straight onto the encoder's input surface
     * (fast); otherwise drawn on a bitmap and handed over as YUV (slow, but works on every encoder).
     */
    private suspend fun encodeVideo(artist: FrameArtist, onSurface: Boolean, audio: Encoded?, out: File, progress: (Float) -> Unit) {
        val w = artist.w; val h = artist.h
        val FPS = artist.fps
        val frames = ((artist.span.last - artist.span.first) * FPS / 1000).toInt().coerceAtLeast(1)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                if (onSurface) MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface else MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
            )
            // About 0.16 bits a pixel each frame: 10 Mb/s for 1080p at 30, twice that at 60.
            setInteger(MediaFormat.KEY_BIT_RATE, (w.toLong() * h * FPS / 6).toInt().coerceIn(4_000_000, 24_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            // No reordered frames: on the surface path each output frame is given its time in order (below).
            setInteger("max-bframes", 0)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxing = false
        var videoTrack = -1
        var surface: android.view.Surface? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            if (onSurface) surface = codec.createInputSurface()
            codec.start()
            val info = MediaCodec.BufferInfo()
            var outFrame = 0L
            // When each frame went to the surface (the encoder stamps it with that same clock), to give it its own time back.
            val postedNs = LongArray(frames + 1)
            var match = 0
            var lastMatch = -1
            // Takes what the encoder has finished. [wait]: until the end of the stream.
            fun drain(wait: Boolean) {
                while (true) {
                    val i = codec.dequeueOutputBuffer(info, if (wait) 10_000 else 0)
                    when {
                        i == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!wait) return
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
                                // A surface stamps frames with the wall clock; the video's own timeline is frame n at n / FPS.
                                // Matched by that stamp, so a frame the encoder skipped leaves a gap instead of shifting the rest.
                                if (onSurface) {
                                    val ns = info.presentationTimeUs * 1000
                                    while (match < frames && kotlin.math.abs(postedNs[match + 1] - ns) <= kotlin.math.abs(postedNs[match] - ns)) match++
                                    if (outFrame > 0 && match <= lastMatch) match = minOf(lastMatch + 1, frames) // times must only go forward
                                    lastMatch = match
                                    info.presentationTimeUs = match * 1_000_000L / FPS
                                    outFrame++
                                }
                                buf.position(info.offset); buf.limit(info.offset + info.size)
                                muxer.writeSampleData(videoTrack, buf, info)
                            }
                            codec.releaseOutputBuffer(i, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                        }
                    }
                }
            }

            if (surface != null) {
                for (n in 0..frames) {
                    currentCoroutineContext().ensureActive()
                    val cv = surface.lockHardwareCanvas()
                    try { artist.draw(cv, n * 1000L / FPS) } finally { surface.unlockCanvasAndPost(cv); postedNs[n] = System.nanoTime() }
                    // Keep the encoder at most a few frames behind: fed faster than it works, some encoders skip frames.
                    val deadline = System.nanoTime() + 60_000_000L
                    do { drain(false); if (outFrame >= n - 3) break; Thread.sleep(1) } while (System.nanoTime() < deadline)
                    progress(n.toFloat() / frames)
                }
                codec.signalEndOfInputStream()
            } else {
                val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(frame)
                val argb = IntArray(w * h)
                for (n in 0..frames) {
                    currentCoroutineContext().ensureActive()
                    val ms = n * 1000L / FPS
                    artist.draw(canvas, ms)
                    frame.getPixels(argb, 0, w, 0, 0, w, h)
                    var idx: Int
                    while (true) {
                        idx = codec.dequeueInputBuffer(10_000)
                        if (idx >= 0) break
                        drain(false)
                    }
                    writeYuv(codec.getInputImage(idx)!!, argb, w, h)
                    codec.queueInputBuffer(idx, 0, w * h * 3 / 2, ms * 1000, if (n == frames) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    drain(false)
                    progress(n.toFloat() / frames)
                }
            }
            drain(true)
            check(outFrame > 0 || !onSurface) { "The encoder gave no frames from its surface" }
        } finally {
            runCatching { codec.stop() }
            codec.release()
            surface?.release()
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
