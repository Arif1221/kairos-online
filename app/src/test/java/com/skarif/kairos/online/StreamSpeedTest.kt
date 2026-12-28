package com.skarif.kairos.online

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.StreamTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StreamSpeedTest {
    private var t = 1_000_000L
    private val speed = StreamSpeed { t }
    private val source = ByteArrayDataSource(ByteArray(1))
    private val spec = DataSpec(Uri.parse("https://example.com"))

    /** [kb] at [kbps], in reads of 8 kB. */
    private fun load(kb: Int, kbps: Int) = repeat(kb / 8) { t += 8L * 8 * 1024 / kbps; speed.onBytesTransferred(source, spec, true, 8 * 1024) }

    private fun tier() = StreamTier.pick(Settings(autoStreamQuality = true), metered = false, measuredBps = speed.estimate)

    @Test fun theRestBetweenLoadsIsNotSlowness() {
        // A song of four minutes on fast Wi-Fi: a minute ahead, then a little whenever some of it has been played.
        load(1200, 20_000)
        repeat(6) { t += 30_000; load(600, 20_000) }
        assertEquals(StreamQuality.HIGH, tier())
    }

    @Test fun aSlowConnectionIsStillSlow() {
        load(1000, 200)
        assertEquals(StreamQuality.LOW, tier())
        load(4000, 5_000)
        assertEquals("and a better one is noticed", StreamQuality.HIGH, tier())
    }

    @Test fun tooLittleTellsNothing() {
        load(64, 100)
        assertNull(speed.estimate)
    }
}
