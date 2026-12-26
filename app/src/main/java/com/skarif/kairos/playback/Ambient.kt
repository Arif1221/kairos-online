package com.skarif.kairos.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Process
import android.util.Log
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.Settings
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlin.math.pow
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

    /** A quiet verse isn't a quiet song, so the sounds go down slowly; they come back up with it at once. */
    fun heard(meanSquare: Double, seconds: Double) {
        if (meanSquare < 1e-5) return // a pause between songs
        strength = if (strength == 0.0) meanSquare else strength + (meanSquare - strength) * (1 - exp(-seconds / if (meanSquare > strength) 0.85 else 7.3))
    }
}

/**
 * Plays the sounds of the mix (see AmbientSounds.kt) beside the song: they start, pause and fade with the music, and
 * stay under a quiet one. In Zen they play alone. They have an audio track of their own, so the song isn't touched.
 */
class Ambient(private val context: Context, private val scope: CoroutineScope, settings: StateFlow<Settings>, zen: Flow<ZenSound>) {
    /** [push]: into the soft top, which makes them louder without a peak. */
    private data class Want(val mix: Mix, val loud: Float, val push: Float, val alone: Boolean)

    private val folder = File(context.cacheDir, "sounds")
    /** Set by the playback service. */
    val songPlaying = MutableStateFlow(false)
    /** A sound is unpacked for the first time, which takes a second or two. */
    val making = MutableStateFlow(false)

    @Volatile private var want = Want(emptyMap(), 0f, 1f, false)
    private val loops = ConcurrentHashMap<AmbientSound, List<ShortBuffer>>()
    private val asked = mutableSetOf<AmbientSound>()
    private val one = Mutex() // one sound is unpacked at a time
    private val lock = Any()
    private var player: Thread? = null

    init {
        scope.launch {
            combine(settings, zen, songPlaying, OutputGain.sleep) { s, z, playing, sleep ->
                val push = (s.moodBlend / 50f).pow(1.2f)
                when {
                    z.on -> Want(s.zenMix, if (z.going) s.zenVolume * s.zenVolume * z.fade else 0f, 0.6f, true)
                    playing && s.outputMode != OutputMode.BIT_PERFECT -> Want(s.moodMix, sleep, push, false)
                    else -> Want(s.moodMix, 0f, push, false)
                }
            }.distinctUntilChanged().collect(::apply)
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

    /** Has the sound ready to play: from its files, unpacked first if there are none yet. */
    private fun ready(id: AmbientSound) {
        synchronized(asked) { if (!asked.add(id)) return }
        scope.launch(Dispatchers.IO) {
            val made = runCatching {
                id.secs.mapIndexed { i, secs ->
                    val name = id.name.lowercase() + if (i == 0) "" else "$i"
                    val file = File(folder, "$name-$VERSION.pcm")
                    if (file.exists()) map(file) else one.withLock {
                        making.value = true
                        try { unpack("sounds/$name.webm", secs, file); map(file) } finally { making.value = false }
                    }
                }
            }.onFailure { Log.w("KairosAmbient", "No ${id.name}", it) }.getOrNull()
            if (made != null) { loops[id] = made; tidy() } else synchronized(asked) { asked -= id }
        }
    }

    /** Decodes a recording to [file]: only the part that goes round, 16 bits, left and right. Played from Opus it would have to be decoded the whole night. */
    private fun unpack(asset: String, secs: Double, file: File) {
        folder.mkdirs()
        // Under another name until it is whole: half a file would play as a click and silence.
        val part = File(folder, "${file.name}.part")
        val reader = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            context.assets.openFd(asset).use { reader.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val format = reader.getTrackFormat(0)
            check(format.getInteger(MediaFormat.KEY_SAMPLE_RATE) == AMBIENT_RATE && format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 2) { "$asset is $format" }
            reader.selectTrack(0)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!).apply { configure(format, null, null, 0); start() }
            var skip = (LEAD * AMBIENT_RATE).toLong() * 4; var left = (secs * AMBIENT_RATE).toLong() * 4
            val info = MediaCodec.BufferInfo()
            part.outputStream().channel.use { out ->
                var fed = false
                while (left > 0) {
                    if (!fed) codec.dequeueInputBuffer(10_000).takeIf { it >= 0 }?.let { i ->
                        val n = reader.readSampleData(codec.getInputBuffer(i)!!, 0)
                        fed = n < 0
                        codec.queueInputBuffer(i, 0, maxOf(n, 0), maxOf(reader.sampleTime, 0), if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        reader.advance()
                    }
                    val i = codec.dequeueOutputBuffer(info, 10_000)
                    if (i < 0) continue
                    val pcm = codec.getOutputBuffer(i)!!
                    val from = minOf(skip, info.size.toLong()); skip -= from
                    val n = minOf(left, info.size - from); left -= n
                    pcm.position(info.offset + from.toInt()); pcm.limit(pcm.position() + n.toInt())
                    while (pcm.hasRemaining()) out.write(pcm)
                    codec.releaseOutputBuffer(i, false)
                    check(left == 0L || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM == 0) { "$asset is too short" }
                }
            }
            check(part.renameTo(file))
        } finally { part.delete(); runCatching { codec?.release() }; reader.release() }
    }

    /** Unpacked, all of them would take 250 MB: those heard longest ago go, and are unpacked again when they are wanted. */
    private fun tidy() {
        val used = want.mix.keys.flatMapTo(HashSet()) { id -> id.secs.indices.map { i -> id.name.lowercase() + (if (i == 0) "" else "$i") + "-$VERSION.pcm" } }
        val now = System.currentTimeMillis()
        val files = folder.listFiles().orEmpty().filter { !it.name.endsWith(".part") }
        files.filter { it.name in used }.forEach { it.setLastModified(now) }
        var room = files.sumOf { it.length() }
        for (f in files.filter { it.name !in used }.sortedBy { it.lastModified() }) {
            if (room <= KEEP) break
            room -= f.length()
            // What is mapped can be read until it is let go.
            AmbientSound.entries.firstOrNull { f.name.startsWith(it.name.lowercase()) }?.let { id -> loops.remove(id); synchronized(asked) { asked -= id } }
            f.delete()
        }
    }

    /** The file as memory: Android reads what is played and forgets it again by itself. */
    private fun map(file: File): ShortBuffer = RandomAccessFile(file, "r").use {
        it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    }

    private class Voice(tune: Boolean, val loops: List<ShortBuffer>) {
        // Not the same thunder first every time, but music from its beginning.
        val at = IntArray(loops.size) { if (tune) 0 else (Math.random() * (loops[it].limit() / 2)).toInt() * 2 }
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
        var seat = 0.8f // keeps them under a quiet song
        var quiet = 0
        var out: AudioTrack? = null
        try {
            out = track()
            while (true) {
                val w = want
                for (id in w.mix.keys) if (id !in voices) loops[id]?.let { voices[id] = Voice(id.tune, it) }
                block.fill(0f)
                val each = voices.entries.iterator()
                while (each.hasNext()) {
                    val (id, v) = each.next()
                    val level = w.mix[id] ?: 0
                    val from = v.gain
                    v.gain += (id.gain(level) * w.push - from) * VOICE_GLIDE
                    if (level == 0 && v.gain < 1e-4f) { each.remove(); continue }
                    val step = (v.gain - from) / BLOCK
                    for ((k, loop) in v.loops.withIndex()) {
                        val end = loop.limit()
                        var got = 0
                        while (got < raw.size) {
                            val n = minOf(raw.size - got, end - v.at[k])
                            loop.position(v.at[k]); loop.get(raw, got, n)
                            got += n; v.at[k] = (v.at[k] + n) % end
                        }
                        for (i in 0 until BLOCK) {
                            val g = (from + step * i) / 32768f
                            block[i * 2] += raw[i * 2] * g
                            block[i * 2 + 1] += raw[i * 2 + 1] * g
                        }
                    }
                }
                val heard = SongLevel.strength * OutputGain.replay.value * OutputGain.replay.value
                val sit = if (w.alone) 1f else if (heard > 0) under(heard).toFloat() else 0.8f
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
        const val VERSION = 2
        /** Samples a second of every recording. */
        const val AMBIENT_RATE = 48_000
        const val KEEP = 160L shl 20
        const val BLOCK = AMBIENT_RATE / 50
        const val REST = 125 // blocks, 2.5 s
        fun glide(seconds: Double) = (1 - exp(-0.02 / seconds)).toFloat()
        val MASTER_GLIDE = glide(0.35)
        val VOICE_GLIDE = glide(0.5) // one place goes as the next comes
        val SEAT_GLIDE = glide(0.8)
    }
}
