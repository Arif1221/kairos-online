package com.skarif.kairos.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What the service allows at the end of the song that plays: how long the next one may sound over it, or 0. */
object Crossfade { @Volatile var seamUs = 0L }

/**
 * Crossfade with one player: the next song really starts while this one fades.
 *
 * Decoding is far quicker than playing, so this sink reads ahead: it takes up to [Crossfade.seamUs] more than
 * the real sink has room for and keeps it waiting here. When a song's sound ends, what still waits is its last
 * seconds; the next song's first ones are mixed into them as they come. Nothing is ever held back on purpose,
 * so starting and seeking are as quick as without it, and a next song that comes late only overlaps less.
 *
 * The mixed sound carries the next song's own time, so the player moves on to it where it begins to be heard,
 * and its clock is right. The ears hear even loudness: the two go along a quarter circle (equal power).
 */
@UnstableApi
class CrossfadeSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private class Piece(val data: ByteBuffer, val ptsUs: Long, val count: Int, val frame: Int)
    private object Seam

    /** In playing order: [Piece]s, the settings of a new song, and [Seam]s between songs. */
    private val line = ArrayDeque<Any>()
    private val spare = ArrayDeque<ByteBuffer>()
    private var waiting = 0 // frames in [line]
    private var format: Format? = null // what comes in now; null: not ours to touch
    private var tail: FloatArray? = null // the song that fades, from its end as it stood
    private var tailAt = 0 // in samples
    private var endUs = 0L // where what was taken so far ends
    private var through = false // a piece is half taken by the real sink, without us
    private var ending = false
    private var told = false

    private val frame get() = format!!.let { it.channelCount * size(it) }
    private fun size(f: Format) = if (f.pcmEncoding == C.ENCODING_PCM_FLOAT) 4 else 2

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val f = audioSinkConfig.format
        val ours = MimeTypes.AUDIO_RAW == f.sampleMimeType && f.channelCount in 1..2 && f.sampleRate > 0 && (f.pcmEncoding == C.ENCODING_PCM_16BIT || f.pcmEncoding == C.ENCODING_PCM_FLOAT)
        val was = format
        val t = tail
        if (t != null && was != null) {
            // The next song may come at another rate, or in mono: the one that fades follows it.
            if (ours) { tail = fit(t, tailAt, was, f); tailAt = 0 } else letGo()
        }
        format = if (ours) f else null
        if (line.isEmpty()) super.configure(audioSinkConfig) else line.addLast(audioSinkConfig)
    }

    override fun handleDiscontinuity() {
        letGo() // a song shorter than its own fade
        val f = format
        val most = if (f == null) 0 else (Crossfade.seamUs * f.sampleRate / 1_000_000).toInt()
        if (f != null && most > 0 && waiting >= f.sampleRate / 4 && line.all { it is Piece } && !through) takeTail(minOf(waiting, most), f)
        if (line.isEmpty()) super.handleDiscontinuity() else line.addLast(Seam)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        ending = false; told = false
        drain()
        val f = format
        if (through || line.isEmpty() && tail == null && (f == null || Crossfade.seamUs == 0L)) {
            return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount).also { through = !it }
        }
        if (f == null) return false // once what waits has gone
        if (waiting > Crossfade.seamUs * f.sampleRate / 1_000_000 + f.sampleRate / 10) return false
        if (!buffer.hasRemaining()) return true
        val frames = buffer.remaining() / frame
        val piece = room(buffer.remaining())
        piece.put(buffer); piece.flip()
        tail?.let { mix(it, piece, f, frames) }
        add(piece, presentationTimeUs, encodedAccessUnitCount, frames)
        drain()
        return true
    }

    /** The last [frames] of what waits become the song that fades. */
    private fun takeTail(frames: Int, f: Format) {
        val out = FloatArray(frames * f.channelCount)
        var left = out.size
        while (left > 0) {
            val p = line.removeLast() as Piece
            val n = p.data.remaining() / size(f)
            val take = minOf(n, left)
            for (i in 0 until take) out[left - 1 - i] = sample(p.data, p.data.limit() - (i + 1) * size(f), f)
            left -= take
            waiting -= n / f.channelCount
            if (take < n) { p.data.limit(p.data.limit() - take * size(f)); line.addLast(p); waiting += (n - take) / f.channelCount } else spare.addLast(p.data)
        }
        tail = out; tailAt = 0; endUs -= frames * 1_000_000L / f.sampleRate
    }

    private fun mix(t: FloatArray, piece: ByteBuffer, f: Format, frames: Int) {
        val n = minOf(frames * f.channelCount, t.size - tailAt)
        for (i in 0 until n) {
            val a = ((tailAt + i) / f.channelCount).toFloat() / (t.size / f.channelCount) * (PI.toFloat() / 2)
            val at = i * size(f)
            write(piece, at, sample(piece, at, f) * sin(a) + t[tailAt + i] * cos(a), f)
        }
        tailAt += n
        if (tailAt >= t.size) tail = null
    }

    /** The next song ended, or never came: what is left of the fading one goes out by itself. */
    private fun letGo() {
        val t = tail ?: return
        val f = format ?: return
        tail = null
        val piece = room((t.size - tailAt) * size(f))
        for (i in tailAt until t.size) write(piece, (i - tailAt) * size(f), t[i] * cos((i / f.channelCount).toFloat() / (t.size / f.channelCount) * (PI.toFloat() / 2)), f)
        piece.limit((t.size - tailAt) * size(f))
        add(piece, endUs, 1, (t.size - tailAt) / f.channelCount)
    }

    private fun add(piece: ByteBuffer, pts: Long, count: Int, frames: Int) { line.addLast(Piece(piece, pts, count, frame)); waiting += frames; endUs = pts + frames * 1_000_000L / format!!.sampleRate }

    /** As much of what waits as the real sink takes now. */
    private fun drain() {
        while (true) {
            when (val next = line.firstOrNull() ?: return) {
                is AudioSink.AudioSinkConfig -> super.configure(next)
                Seam -> super.handleDiscontinuity()
                is Piece -> {
                    val before = next.data.remaining()
                    val done = super.handleBuffer(next.data, next.ptsUs, next.count)
                    waiting -= (before - next.data.remaining()) / next.frame
                    if (!done) return
                    if (spare.size < 1500) spare.addLast(next.data)
                }
            }
            line.removeFirst()
        }
    }

    override fun playToEndOfStream() { ending = true; finish() }
    private fun finish() {
        letGo(); drain()
        if (line.isEmpty() && !told) { told = true; super.playToEndOfStream() }
    }

    // The player asks for these all the time, also when it has nothing new to give.
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        // What goes wrong here comes back on the next piece, where the player expects it.
        runCatching { if (ending) finish() else drain() }
        return super.getCurrentPositionUs(sourceEnded)
    }
    override fun hasPendingData(): Boolean = line.isNotEmpty() || super.hasPendingData()
    override fun isEnded(): Boolean = line.isEmpty() && tail == null && (!ending || told) && super.isEnded()

    private fun clear() {
        // A new song's settings that still waited are its own, whatever became of the sound before it.
        val last = line.lastOrNull { it is AudioSink.AudioSinkConfig } as? AudioSink.AudioSinkConfig
        line.forEach { if (it is Piece && spare.size < 1500) spare.addLast(it.data) }
        line.clear(); waiting = 0; tail = null; through = false; ending = false; told = false
        last?.let { super.configure(it) }
    }
    override fun flush() { clear(); super.flush() }
    override fun reset() { clear(); spare.clear(); super.reset() }

    private fun room(bytes: Int): ByteBuffer {
        val b = spare.removeFirstOrNull()?.takeIf { it.capacity() >= bytes } ?: ByteBuffer.allocateDirect(maxOf(bytes, 4096))
        b.clear(); b.order(ByteOrder.LITTLE_ENDIAN)
        return b
    }

    private fun sample(b: ByteBuffer, at: Int, f: Format) = if (size(f) == 4) b.getFloat(at) else b.getShort(at) / 32768f
    private fun write(b: ByteBuffer, at: Int, v: Float, f: Format) { if (size(f) == 4) b.putFloat(at, v) else b.putShort(at, Math.round(v * 32768f).coerceIn(-32768, 32767).toShort()) }

    /** [t] from [at] on, at [to]'s rate and channels. */
    private fun fit(t: FloatArray, at: Int, from: Format, to: Format): FloatArray {
        if (from.sampleRate == to.sampleRate && from.channelCount == to.channelCount && at == 0) return t
        val frames = (t.size - at) / from.channelCount
        val n = (frames.toLong() * to.sampleRate / from.sampleRate).toInt()
        val out = FloatArray(n * to.channelCount)
        fun get(i: Int, c: Int): Float {
            val k = at + i.coerceAtMost(frames - 1) * from.channelCount
            return if (from.channelCount == to.channelCount) t[k + c] else if (from.channelCount == 1) t[k] else (t[k] + t[k + 1]) / 2
        }
        for (i in 0 until n) {
            val p = i.toDouble() * from.sampleRate / to.sampleRate
            val k = p.toInt(); val x = (p - k).toFloat()
            for (c in 0 until to.channelCount) out[i * to.channelCount + c] = get(k, c) * (1 - x) + get(k + 1, c) * x
        }
        return out
    }
}
