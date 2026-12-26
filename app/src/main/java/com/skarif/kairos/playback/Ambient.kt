package com.skarif.kairos.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.Settings
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How loud the song has been lately, measured by [DspAudioSink] only while sounds play over it. */
object SongLevel {
    @Volatile var wanted = false
    /** Mean square before the volume controls; 0 is not known yet. */
    @Volatile var strength = 0.0
        private set

    /** Takes some seconds to change its mind: a quiet verse isn't a quiet song. */
    fun heard(meanSquare: Double, seconds: Double) {
        if (meanSquare < 1e-5) return // a pause between songs
        strength = if (strength == 0.0) meanSquare else strength + (meanSquare - strength) * (1 - exp(-seconds / 5))
    }
}

/**
 * Plays the sounds of the mix (see AmbientSounds.kt) beside the song: they start, pause and fade with the music, and
 * stay under a quiet one. In Zen they play alone. They have an audio track of their own, so the song isn't touched.
 */
class Ambient(context: Context, private val scope: CoroutineScope, settings: StateFlow<Settings>, zen: Flow<ZenSound>) {
    private class Want(val mix: Mix, val loud: Float, val alone: Boolean)

    private val folder = File(context.cacheDir, "sounds")
    /** Set by the playback service. */
    val songPlaying = MutableStateFlow(false)
    /** A sound is being made for the first time, which takes some seconds. */
    val making = MutableStateFlow(false)

    @Volatile private var want = Want(emptyMap(), 0f, false)
    private val loops = ConcurrentHashMap<AmbientSound, ShortBuffer>()
    private val asked = mutableSetOf<AmbientSound>()
    private val one = Mutex() // one sound is made at a time: each needs tens of MB while it is
    private val lock = Any()
    private var player: Thread? = null

    init {
        scope.launch {
            combine(settings, zen, songPlaying, OutputGain.sleep) { s, z, playing, sleep ->
                when {
                    z.on -> Want(s.zenMix, if (z.going) s.zenVolume * s.zenVolume * z.fade else 0f, true)
                    playing && s.outputMode != OutputMode.BIT_PERFECT -> Want(s.moodMix, sleep, false)
                    else -> Want(s.moodMix, 0f, false)
                }
            }.distinctUntilChanged { a, b -> a.mix == b.mix && a.loud == b.loud && a.alone == b.alone }.collect(::apply)
        }
    }

    private fun apply(w: Want) {
        val heard = w.loud > 0 && w.mix.isNotEmpty()
        SongLevel.wanted = heard && !w.alone
        if (heard) w.mix.keys.forEach(::ready)
        synchronized(lock) {
            want = w
            if (heard && player == null) player = thread(name = "ambient") { play() }
        }
    }

    /** Has the sound ready to play: from its file, made first if there is none yet. */
    private fun ready(id: AmbientSound) {
        synchronized(asked) { if (!asked.add(id)) return }
        scope.launch(Dispatchers.IO) {
            val file = File(folder, "${id.name.lowercase()}-$VERSION.pcm")
            val made = runCatching {
                if (file.exists()) map(file) else one.withLock {
                    making.value = true
                    try { make(id, file) } finally { making.value = false }
                }
            }.onFailure { Log.w("KairosAmbient", "No ${id.name}", it) }.getOrNull()
            if (made != null) loops[id] = made else synchronized(asked) { asked -= id }
        }
    }

    private fun make(id: AmbientSound, file: File): ShortBuffer {
        val (l, r) = makeSound(id)
        val bytes = ByteBuffer.allocateDirect(l.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in l.indices) { bytes.putShort((l[i] * 32767).toInt().toShort()); bytes.putShort((r[i] * 32767).toInt().toShort()) }
        bytes.flip()
        return runCatching {
            folder.mkdirs()
            // Under another name until it is whole: half a file would play as a click and silence.
            val part = File(folder, "${file.name}.part")
            part.outputStream().channel.use { while (bytes.hasRemaining()) it.write(bytes) }
            check(part.renameTo(file))
            map(file)
        }.getOrElse { bytes.rewind(); bytes.asShortBuffer() } // no room on the phone: it lives in memory
    }

    /** The file as memory: Android reads what is played and forgets it again by itself. */
    private fun map(file: File): ShortBuffer = RandomAccessFile(file, "r").use {
        it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    }

    private class Voice(val loop: ShortBuffer) {
        var at = (Math.random() * (loop.limit() / 2)).toInt() * 2 // not the same thunder first every time
        var gain = 0f
    }

    private fun track(): AudioTrack {
        val format = AudioFormat.Builder().setSampleRate(AMBIENT_RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val least = AudioTrack.getMinBufferSize(AMBIENT_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(format).setBufferSizeInBytes(maxOf(least, AMBIENT_RATE / 5 * 8)).setTransferMode(AudioTrack.MODE_STREAM).build().apply { play() }
    }

    /** The sound thread: runs while something is heard, and ends itself a moment after it has faded. */
    private fun play() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val voices = HashMap<AmbientSound, Voice>()
        val block = FloatArray(BLOCK * 2)
        val raw = ShortArray(BLOCK * 2)
        var master = 0f
        var seat = 0.5f // keeps them under a quiet song
        var quiet = 0
        var out: AudioTrack? = null
        try {
            out = track()
            while (true) {
                val w = want
                for (id in w.mix.keys) if (id !in voices) loops[id]?.let { voices[id] = Voice(it) }
                block.fill(0f)
                val each = voices.entries.iterator()
                while (each.hasNext()) {
                    val (id, v) = each.next()
                    val level = (w.mix[id] ?: 0) / 100f
                    val from = v.gain
                    v.gain += (level * level * 3.6f - from) * VOICE_GLIDE
                    if (level == 0f && v.gain < 1e-4f) { each.remove(); continue }
                    val step = (v.gain - from) / BLOCK
                    val end = v.loop.limit()
                    var got = 0
                    while (got < raw.size) {
                        val n = minOf(raw.size - got, end - v.at)
                        v.loop.position(v.at); v.loop.get(raw, got, n)
                        got += n; v.at = (v.at + n) % end
                    }
                    for (i in 0 until BLOCK) {
                        val g = (from + step * i) / 32768f
                        block[i * 2] += raw[i * 2] * g
                        block[i * 2 + 1] += raw[i * 2 + 1] * g
                    }
                }
                val heard = SongLevel.strength * OutputGain.replay.value * OutputGain.replay.value
                val sit = if (w.alone) 1f else if (heard > 0) under(heard).toFloat() else 0.5f
                val a = master * seat
                master += (w.loud - master) * MASTER_GLIDE
                seat += (sit - seat) * (if (w.alone) MASTER_GLIDE else SEAT_GLIDE)
                val step = (master * seat - a) / BLOCK
                // Several sounds at full can add up to more than the speakers take, so the loudest moments are rounded off.
                for (i in block.indices) {
                    val x = block[i].coerceIn(-3f, 3f); val xx = x * x
                    block[i] = x * (27 + xx) / (27 + 9 * xx) * (a + step * (i shr 1)) // as good as tanh, for a tenth of the work
                }
                if (out!!.write(block, 0, block.size, AudioTrack.WRITE_BLOCKING) < 0) { // the output went away
                    out.release()
                    out = null
                    Thread.sleep(200)
                    out = track()
                }
                quiet = if (w.loud > 0 && w.mix.isNotEmpty()) 0 else quiet + 1
                if (quiet > REST) synchronized(lock) { if (want === w) { player = null; return } }
            }
        } catch (e: Exception) {
            Log.w("KairosAmbient", "Sounds stopped", e)
            synchronized(lock) { player = null }
        } finally {
            runCatching { out?.pause(); out?.flush() }
            runCatching { out?.release() }
        }
    }

    private companion object {
        /** Part of the files' names: a changed sound needs a new number. */
        const val VERSION = 1
        const val BLOCK = AMBIENT_RATE / 50
        const val REST = 125 // blocks, 2.5 s
        fun glide(seconds: Double) = (1 - exp(-0.02 / seconds)).toFloat()
        val MASTER_GLIDE = glide(0.35)
        val VOICE_GLIDE = glide(0.2)
        val SEAT_GLIDE = glide(0.8)
    }
}
