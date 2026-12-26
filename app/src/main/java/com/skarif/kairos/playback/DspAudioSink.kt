package com.skarif.kairos.playback

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Runs [KairosDsp] on the decoded audio and hands the result to the real sink. It sits in front of the
 * sink because ExoPlayer skips its own audio processors for Hi-Res (float) output.
 *
 * 16-bit songs leave as 16-bit (dithered after processing), so the sink's skip-silence and speed
 * processing still work on them; 24-bit, 32-bit and float songs leave as float, keeping their resolution.
 * Bit-perfect output and anything that is not PCM go through untouched.
 */
@UnstableApi
class DspAudioSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private var inEncoding = C.ENCODING_INVALID // INVALID: pass through
    private var outFloat = false
    private var channels = 0
    private var dsp: KairosDsp? = null
    private var work = FloatArray(0)
    private var out: ByteBuffer = ByteBuffer.allocateDirect(0)
    private var outPts = 0L
    private var outCount = 1
    private var seed = 0x2545F491
    private var lastRand = 0f

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val f = audioSinkConfig.format
        val pcm = MimeTypes.AUDIO_RAW == f.sampleMimeType && f.channelCount > 0 && f.sampleRate > 0 && f.pcmEncoding in SUPPORTED
        out.position(out.limit())
        if (!pcm || KairosDsp.params.bypass) {
            inEncoding = C.ENCODING_INVALID
            super.configure(audioSinkConfig)
            return
        }
        inEncoding = f.pcmEncoding
        channels = f.channelCount
        outFloat = inEncoding != C.ENCODING_PCM_16BIT
        if (dsp?.let { it.rate == f.sampleRate && it.channels == channels } != true) dsp = KairosDsp(f.sampleRate, channels)
        val outFormat = f.buildUpon().setPcmEncoding(if (outFloat) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT).build()
        @Suppress("DEPRECATION")
        super.configure(
            AudioSink.AudioSinkConfig.Builder(outFormat)
                .setPreferredBufferSizeOverride(audioSinkConfig.preferredBufferSizeOverride)
                .setOutputChannelMapping(audioSinkConfig.outputChannelMapping)
                .setTimeline(audioSinkConfig.timeline)
                .setMediaPeriodId(audioSinkConfig.mediaPeriodId)
                .build(),
        )
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (inEncoding == C.ENCODING_INVALID) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        // The renderer offers the same buffer again until it is taken: it is converted once, all of it,
        // and our copy is fed to the sink until the sink has taken all of that.
        if (!out.hasRemaining()) {
            if (!buffer.hasRemaining()) return true
            convert(buffer)
            outPts = presentationTimeUs
            outCount = encodedAccessUnitCount
        }
        super.handleBuffer(out, outPts, outCount)
        return !out.hasRemaining()
    }

    override fun playToEndOfStream() {
        if (out.hasRemaining()) {
            super.handleBuffer(out, outPts, outCount)
            if (out.hasRemaining()) return // called again until the sink is done
        }
        super.playToEndOfStream()
    }

    override fun isEnded(): Boolean = !out.hasRemaining() && super.isEnded()
    override fun hasPendingData(): Boolean = out.hasRemaining() || super.hasPendingData()

    override fun flush() {
        out.position(out.limit())
        dsp?.reset()
        super.flush()
    }

    override fun reset() {
        out.position(out.limit())
        dsp?.reset()
        super.reset()
    }

    private fun convert(buffer: ByteBuffer) {
        val b = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val bytes = when (inEncoding) { C.ENCODING_PCM_16BIT -> 2; C.ENCODING_PCM_24BIT -> 3; else -> 4 }
        val samples = buffer.remaining() / bytes
        val frames = samples / channels
        val n = frames * channels
        if (work.size < n) work = FloatArray(n)
        var p = buffer.position()
        for (i in 0 until n) {
            work[i] = when (inEncoding) {
                C.ENCODING_PCM_16BIT -> b.getShort(p) / 32768f
                C.ENCODING_PCM_24BIT -> ((b.get(p + 2).toInt() shl 16) or ((b.get(p + 1).toInt() and 0xFF) shl 8) or (b.get(p).toInt() and 0xFF)) / 8388608f
                C.ENCODING_PCM_32BIT -> (b.getInt(p) / 2147483648.0).toFloat()
                else -> b.getFloat(p)
            }
            p += bytes
        }
        buffer.position(buffer.limit())
        val engine = dsp!!
        // Always run, even when flat, so the limiter's small delay never comes and goes mid-song.
        val touched = engine.process(work, frames)
        if (SongLevel.wanted && n > 0) {
            var sum = 0.0
            for (i in 0 until n) sum += work[i].toDouble() * work[i]
            SongLevel.heard(sum / n, frames.toDouble() / engine.rate)
        }

        val need = n * if (outFloat) 4 else 2
        if (out.capacity() < need) out = ByteBuffer.allocateDirect(need * 2)
        out.clear()
        out.order(ByteOrder.LITTLE_ENDIAN)
        if (outFloat) {
            for (i in 0 until n) out.putFloat(work[i])
        } else if (!touched) {
            for (i in 0 until n) out.putShort((work[i] * 32768f).toInt().coerceIn(-32768, 32767).toShort()) // exactly the samples that came in
        } else {
            // Dither: the processed signal has more detail than 16 bits; this turns the rounding into a faint hiss instead of distortion.
            // High-passed TPDF (this random minus the last one): the same masking of rounding, with its hiss
            // moved up to where the ear hears it least.
            for (i in 0 until n) {
                val r = rand()
                out.putShort(Math.round(work[i] * 32768f + r - lastRand).coerceIn(-32768, 32767).toShort())
                lastRand = r
            }
        }
        out.flip()
    }

    /** Uniform in 0..1, cheap enough for every sample. */
    private fun rand(): Float {
        seed = seed xor (seed shl 13); seed = seed xor (seed ushr 17); seed = seed xor (seed shl 5)
        return (seed ushr 8) / 16777216f
    }

    private companion object {
        val SUPPORTED = setOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT)
    }
}
