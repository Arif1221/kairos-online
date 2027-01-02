package com.skarif.kairos.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.audio.AudioSink
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** The next song sounds over the end of this one, at the right time, and nothing of either goes missing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CrossfadeSinkTest {
    private val rate = 1000 // frames a second: numbers that are easy to follow
    /** What the phone would hear: every sample with the time it was given, and what else was asked, in order. */
    private val heard = ArrayList<Short>(); private val times = ArrayList<Long>(); private val asked = ArrayList<String>()
    private var space = Int.MAX_VALUE // frames the real sink takes before it is full
    private val real = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, m, a ->
        when (m.name) {
            "handleBuffer" -> {
                val b = (a[0] as ByteBuffer); val n = minOf(b.remaining() / 2, space)
                b.order(ByteOrder.LITTLE_ENDIAN)
                repeat(n) { times += (a[1] as Long) + it * 1_000_000L / rate; heard += b.short }
                if (space != Int.MAX_VALUE) space -= n
                !b.hasRemaining()
            }
            "hasPendingData", "isEnded" -> true
            "getCurrentPositionUs" -> 0L
            else -> { if (m.name in setOf("configure", "handleDiscontinuity", "playToEndOfStream", "flush")) asked += m.name + "@" + heard.size; if (m.returnType == Boolean::class.javaPrimitiveType) false else null }
        }
    } as AudioSink
    private val sink = CrossfadeSink(real)
    private fun settings(r: Int = rate) = AudioSink.AudioSinkConfig.Builder(Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setPcmEncoding(C.ENCODING_PCM_16BIT).setChannelCount(1).setSampleRate(r).build()).build()
    /** Offers [frames] of a song that is [level] all through, in pieces, as far as the sink takes them; gives how many it took. */
    private fun play(level: Int, frames: Int, fromUs: Long, done: Int = 0): Int {
        var at = done
        while (at < frames) {
            val n = minOf(50, frames - at)
            val b = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.LITTLE_ENDIAN).apply { repeat(n) { putShort(level.toShort()) }; flip() }
            if (!sink.handleBuffer(b, fromUs + at * 1_000_000L / rate, 1)) return at
            at += n
        }
        return at
    }
    @After fun off() { Crossfade.seamUs = 0 }

    @Test fun offItPassesEverythingOnAsItIs() {
        sink.configure(settings()); assertEquals(3000, play(1000, 3000, 0)); sink.handleDiscontinuity(); play(2000, 3000, 3_000_000); sink.playToEndOfStream()
        assertEquals(6000, heard.size); assertArrayEquals(ShortArray(3000) { 1000 } + ShortArray(3000) { 2000 }, heard.toShortArray())
        assertEquals(listOf("configure@0", "handleDiscontinuity@3000", "playToEndOfStream@6000"), asked)
    }

    @Test fun twoSongsOverlapAndNothingGoesMissing() {
        Crossfade.seamUs = 2_000_000
        sink.configure(settings())
        space = 1000 // the phone plays slowly: the rest waits here
        val took = play(10_000, 5000, 0)
        assertTrue("reads two seconds ahead, not more: $took", took in 3000..3200)
        assertEquals("what it has room for is played at once", 1000, heard.size)
        space = 2000; val all = play(10_000, 5000, 0, took); assertEquals(5000, all)
        val before = heard.size
        sink.handleDiscontinuity()
        space = Int.MAX_VALUE; play(-10_000, 5000, 5_000_000); sink.playToEndOfStream()
        val left = 5000 - before // what hadn't been played when the song ended
        val over = minOf(left, 2000)
        assertEquals("they share $over frames", 10_000 - over, heard.size)
        val start = 5000 - over
        assertEquals("the next song's clock starts where it begins to sound", 5_000_000L, times[start])
        assertEquals("handleDiscontinuity@$start", asked.single { it.startsWith("handleDisc") })
        assertEquals(10_000, heard[start - 1].toInt()); assertTrue("it begins with the first song alone", abs(heard[start] - 10_000) < 50)
        assertTrue("and ends with the second", abs(heard[start + over - 1] + 10_000) < 50); assertEquals(-10_000, heard.last().toInt())
        assertTrue("half way they are as loud as each other", abs(heard[start + over / 2].toInt()) < 60)
        for (i in start + 1 until heard.size) assertTrue("no jumps at $i", abs(heard[i] - heard[i - 1]) < 60 && times[i] > times[i - 1])
    }

    @Test fun aSeekDropsWhatWaitsAndTheLastSongEndsWhole() {
        Crossfade.seamUs = 2_000_000
        sink.configure(settings()); space = 100; play(5000, 1000, 0)
        sink.flush(); assertEquals(100, heard.size)
        Crossfade.seamUs = 0 // the last song of the queue
        space = 300; val at = play(7000, 1000, 9_000_000)
        space = Int.MAX_VALUE; play(7000, 1000, 9_000_000, at); sink.playToEndOfStream()
        assertTrue(sink.isEnded); assertEquals("playToEndOfStream@${heard.size}", asked.last()); assertTrue(heard.size >= 1050)
        assertEquals(7000, heard.last().toInt())
    }

    @Test fun anotherRateAndASongShorterThanTheFadeWork() {
        Crossfade.seamUs = 1_000_000
        sink.configure(settings()); space = 0; play(8000, 1000, 0); sink.handleDiscontinuity(); sink.configure(settings(2000))
        play(0, 300, 1_000_000) // ends before the fade does
        sink.playToEndOfStream(); assertTrue(!sink.isEnded)
        space = Int.MAX_VALUE; sink.playToEndOfStream(); assertTrue(sink.isEnded)
        assertEquals("the fading song, at the new rate", 2000, heard.size); assertTrue(heard.last() < 60)
    }
}
