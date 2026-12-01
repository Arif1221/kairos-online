package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamTierTest {
    private val auto = Settings(autoStreamQuality = true, dataSaverOnMobile = false)

    @Test fun autoFollowsMeasuredSpeed() {
        assertEquals(StreamQuality.HIGH, StreamTier.pick(auto, metered = false, measuredBps = 2_000_000))
        assertEquals(StreamQuality.NORMAL, StreamTier.pick(auto, metered = false, measuredBps = 400_000))
        assertEquals(StreamQuality.LOW, StreamTier.pick(auto, metered = false, measuredBps = 100_000))
    }

    @Test fun autoWithoutMeasurementGuessesByNetwork() {
        assertEquals(StreamQuality.HIGH, StreamTier.pick(auto, metered = false, measuredBps = null))
        assertEquals(StreamQuality.NORMAL, StreamTier.pick(auto, metered = true, measuredBps = null))
    }

    @Test fun dataSaverAndFixedChoiceWin() {
        assertEquals(StreamQuality.LOW, StreamTier.pick(auto.copy(dataSaverOnMobile = true), metered = true, measuredBps = 5_000_000))
        assertEquals(StreamQuality.NORMAL, StreamTier.pick(auto.copy(autoStreamQuality = false, streamQuality = StreamQuality.NORMAL), false, 5_000_000))
        assertEquals(StreamQuality.HIGH, StreamTier.forDownload(auto))
    }
}
