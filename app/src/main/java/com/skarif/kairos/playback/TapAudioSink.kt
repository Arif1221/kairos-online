package com.skarif.kairos.playback

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Wraps the real audio sink and listens to the PCM it is given. It never changes the audio: it only
 * reads the bytes the sink consumed. It sits in front of the sink, so it also sees 24-bit and float
 * audio (Hi-Res and Bit-perfect), which a normal ExoPlayer AudioProcessor would not.
 * Compressed pass-through and offload are not PCM, so nothing is analysed there.
 */
@UnstableApi
class TapAudioSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private val analyzer = SpectrumAnalyzer()
    private var encoding = C.ENCODING_INVALID
    private var channels = 0

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        super.configure(audioSinkConfig)
        val f = audioSinkConfig.format
        val pcm = MimeTypes.AUDIO_RAW == f.sampleMimeType && f.channelCount > 0 && f.sampleRate > 0
        encoding = if (pcm) f.pcmEncoding else C.ENCODING_INVALID
        channels = f.channelCount
        if (pcm) analyzer.configure(f.sampleRate)
        AudioLevels.clear()
    }

    override fun flush() {
        super.flush()
        analyzer.reset()
        AudioLevels.clear()
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val start = buffer.position()
        val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        // Only the bytes the sink took this call: the same buffer comes back until it is used up.
        if (AudioLevels.wanted && encoding != C.ENCODING_INVALID) {
            val end = buffer.position()
            if (end > start) runCatching { analyse(buffer, start, end) }
        }
        return done
    }

    private fun analyse(buffer: ByteBuffer, start: Int, end: Int) {
        val b = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val bytes = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> return
        }
        val frame = bytes * channels
        var p = start
        while (p + frame <= end) {
            var sum = 0f
            for (c in 0 until channels) sum += sample(b, p + c * bytes)
            p += frame
            if (analyzer.push(sum / channels)) AudioLevels.push(analyzer)
        }
    }

    private fun sample(b: ByteBuffer, at: Int): Float = when (encoding) {
        C.ENCODING_PCM_16BIT -> b.getShort(at) / 32768f
        C.ENCODING_PCM_24BIT ->
            ((b.get(at + 2).toInt() shl 16) or ((b.get(at + 1).toInt() and 0xFF) shl 8) or (b.get(at).toInt() and 0xFF)) / 8388608f
        C.ENCODING_PCM_32BIT -> b.getInt(at) / 2147483648f
        else -> b.getFloat(at)
    }
}
