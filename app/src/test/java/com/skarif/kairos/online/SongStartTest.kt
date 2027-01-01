package com.skarif.kairos.online

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.data.StreamQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException

/** A song that can't start says so soon, and says why; with the real extractor and a made-up YouTube. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SongStartTest {
    private val yt = FakeYouTube()
    private val file = ByteArray(1000) { it.toByte() }
    /** How often the sound was asked for, and what becomes of it. */
    private var opens = 0
    private var sound: (DataSpec) -> Unit = {}

    @Before fun ready() {
        youtubePace.onNetwork("test ${System.nanoTime()}")
        yt.open()
        YouTubeMusic.addressMs = 1_500
        YouTubeMusic.sounds = DataSource.Factory {
            val real = ByteArrayDataSource(file)
            object : DataSource by real {
                override fun open(dataSpec: DataSpec): Long { opens++; sound(dataSpec); return real.open(dataSpec) }
            }
        }
        load("warm") // what the extractor asks once per start of the app
        yt.asked.clear(); opens = 0
    }
    @After fun done() { YouTubeMusic.addressMs = 18_000; YouTubeMusic.sounds = null; yt.silent.set(0) }

    private fun id(name: String) = FakeYouTube.videoId("start $name")

    /** One load as the player does it. Returns what went wrong, or null. */
    private fun load(name: String): IOException? {
        val source = YouTubeMusic.dataSourceFactory(ApplicationProvider.getApplicationContext()) { StreamQuality.NORMAL }.createDataSource()
        return try {
            source.open(DataSpec(YouTubeMusic.audioUri(id(name))))
            assertTrue(source.read(ByteArray(100), 0, 100) > 0)
            null
        } catch (e: IOException) { e } finally { source.close() }
    }

    private fun delay(name: String, error: IOException, count: Int): Long {
        val spec = DataSpec(Uri.parse(name))
        return SongRetries().getRetryDelayMsFor(LoadErrorHandlingPolicy.LoadErrorInfo(LoadEventInfo(1, spec, 0), MediaLoadData(C.DATA_TYPE_MEDIA), error, count))
    }

    /** The player's loads until it stops with an error or plays, and the service's one more round after that. */
    private fun play(name: String): IOException? {
        var last: IOException? = null
        repeat(2) {
            for (n in 1..4) {
                last = load(name) ?: return null
                if (n == 4 || delay("kairos-yt:${id(name)}", last!!, n) == C.TIME_UNSET) break
            }
            YouTubeMusic.forgetStream(YouTubeMusic.audioUri(id(name)))
        }
        return last
    }

    private fun why(e: Throwable?) = generateSequence(e) { it.cause }.toList()

    @Test fun `a song starts with three requests`() {
        assertEquals(null, load("fine"))
        assertEquals(3, yt.asked.size)
        assertEquals(Waiting.SLOW, YouTubeMusic.waitingFor(id("fine")))
    }

    @Test fun `when YouTube never answers the song gives up, and says so`() {
        yt.silent.set(1000)
        val t = System.nanoTime()
        val e = play("silent")
        val ms = (System.nanoTime() - t) / 1_000_000
        println("COUNT a song YouTube never answers for: ${yt.asked.size} requests, $ms ms with 1500 ms for an address")
        assertTrue("$e", why(e).any { it is NoAnswerException })
        assertTrue("two rounds of 1.5 s and a little: $ms ms", ms < 8_000)
        assertEquals(Waiting.ADDRESS, YouTubeMusic.waitingFor(id("silent")))
        assertEquals("the sound isn't asked for without an address", 0, opens)
    }

    @Test fun `one lost answer is asked for again`() {
        YouTubeMusic.addressMs = 30_000 // the first request uses its ten seconds
        yt.silent.set(1)
        assertEquals(null, load("lost once"))
    }

    @Test fun `a tap isn't held up by the same song getting ready in the background`() {
        yt.silent.set(1000)
        val background = CoroutineScope(Dispatchers.IO).launch { youtubePace.at(Urgency.SOON) { runCatching { YouTubeMusic.song(id("both")) } } }
        while (yt.asked.isEmpty()) Thread.sleep(5)
        val t = System.nanoTime()
        assertTrue(why(load("both")).any { it is NoAnswerException })
        assertTrue((System.nanoTime() - t) / 1_000_000 < 5_000)
        background.cancel()
    }

    @Test fun `a sound that is always refused isn't asked for endlessly`() {
        sound = { throw HttpDataSource.InvalidResponseCodeException(403, null, null, emptyMap(), it, ByteArray(0)) }
        val e = play("refused")
        println("COUNT a song whose sound is always refused: ${yt.asked.size} requests, $opens tries")
        assertTrue("$e", why(e).any { it is SoundRefusedException })
        assertTrue("${yt.asked.size} requests", yt.asked.size <= 24)
        assertEquals(Waiting.REFUSED, YouTubeMusic.waitingFor(id("refused")))
    }

    @Test fun `a refused address is replaced, and the song plays`() {
        sound = { if (opens < 3) throw HttpDataSource.InvalidResponseCodeException(403, null, null, emptyMap(), it, ByteArray(0)) }
        assertEquals(null, load("second address"))
        assertEquals(3, opens)
        assertEquals(Waiting.SLOW, YouTubeMusic.waitingFor(id("second address")))
    }

    @Test fun `a silent connection gets two chances, a radio station the usual patience`() {
        val lost = IOException(SocketTimeoutException())
        assertTrue(delay("kairos-yt:a", lost, 1) != C.TIME_UNSET)
        assertEquals(C.TIME_UNSET, delay("kairos-yt:a", lost, 2))
        assertEquals(C.TIME_UNSET, delay("kairos-ytv:a", lost, 2))
        assertTrue(delay("https://station.test/a", lost, 3) != C.TIME_UNSET)
        assertTrue("another error keeps the player's own retries", delay("kairos-yt:a", IOException("reset"), 3) != C.TIME_UNSET)
    }

    @Test fun `the notice says what is known`() {
        assertEquals("YouTube hasn't answered yet. Still trying to load the song…", waitNotice(Waiting.ADDRESS, "song"))
        for (w in Waiting.entries + null) assertTrue("connection" !in waitNotice(w, "song"))
    }
}
