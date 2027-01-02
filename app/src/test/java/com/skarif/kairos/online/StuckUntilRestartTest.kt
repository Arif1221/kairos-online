package com.skarif.kairos.online

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.data.StreamQuality
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/**
 * 1 January 2027: search worked, every song sat at 0:00, and closing the app cured it. Kairos remembers for an hour who
 * YouTube says it is (the "visitor"), and every song's address is given to that visitor. Once the sound is refused to it, only
 * a restart made Kairos ask again.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StuckUntilRestartTest {
    private val yt = FakeYouTube()
    private var given = ""
    private var refused = "nobody"

    @Before fun ready() {
        youtubePace.onNetwork("test ${System.nanoTime()}")
        yt.open()
        // Another test's made-up YouTube also began with visitor 1: kept from there, the new one would have the refused one's name.
        NewPipeDownloader.forgetVisitor()
        YouTubeMusic.sounds = DataSource.Factory {
            val real = ByteArrayDataSource(ByteArray(1000))
            object : DataSource by real {
                override fun open(dataSpec: DataSpec): Long {
                    given = dataSpec.uri.getQueryParameter("visitor").orEmpty()
                    if (given == refused) throw HttpDataSource.InvalidResponseCodeException(403, null, null, emptyMap(), dataSpec, ByteArray(0))
                    return real.open(dataSpec)
                }
            }
        }
    }
    @After fun done() { YouTubeMusic.sounds = null }

    /** All the player does for a song before it skips it: four loads, and four more with the address forgotten. */
    private fun play(name: String): IOException? {
        val uri = YouTubeMusic.audioUri(FakeYouTube.videoId("stuck $name"))
        var last: IOException? = null
        repeat(2) {
            repeat(4) {
                val source = YouTubeMusic.dataSourceFactory(ApplicationProvider.getApplicationContext()) { StreamQuality.NORMAL }.createDataSource()
                try { source.open(DataSpec(uri)); return null } catch (e: IOException) { last = e } finally { source.close() }
            }
            YouTubeMusic.forgetStream(uri)
        }
        return last
    }

    @Test fun `songs play again without a restart after YouTube stops taking the app for who it was`() {
        assertNull(play("before"))
        assertTrue("the address says who it was given to: $given", given.startsWith("visitor-"))
        refused = given
        yt.asked.clear()
        val first = play("after")
        println("COUNT the first song after the visitor was refused: ${yt.asked.size} requests, ${first ?: "it plays"}")
        assertNull(first)
        yt.asked.clear()
        assertNull("and the next one", play("next"))
        assertTrue("with no more asking than usual: ${yt.asked}", yt.asked.size <= 3)
    }
}
