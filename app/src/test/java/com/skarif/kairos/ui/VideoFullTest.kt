package com.skarif.kairos.ui

import com.skarif.kairos.ui.player.VideoDrag
import com.skarif.kairos.ui.player.seekTarget
import com.skarif.kairos.ui.player.uprightAt
import com.skarif.kairos.ui.player.videoDrag
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoFullTest {
    @Test fun `a drag does what its place and direction say`() {
        assertEquals(VideoDrag.SEEK, videoDrag(30f, 5f, 100f, 1000f))
        assertEquals(VideoDrag.BRIGHTNESS, videoDrag(5f, -30f, 100f, 1000f))
        assertEquals(VideoDrag.VOLUME, videoDrag(5f, 30f, 900f, 1000f))
        assertEquals(VideoDrag.LEAVE, videoDrag(5f, 30f, 500f, 1000f))
        assertEquals(VideoDrag.NONE, videoDrag(5f, -30f, 500f, 1000f))
    }

    @Test fun `seeking stays inside the video`() {
        assertEquals(160_000L, seekTarget(100_000, 500f, 1000f, 300_000))
        assertEquals(0L, seekTarget(10_000, -1000f, 1000f, 300_000))
        assertEquals(29_500L, seekTarget(20_000, 1000f, 1000f, 30_000))
        assertEquals(0L, seekTarget(0, 500f, 1000f, 0)) // not known yet
    }

    @Test fun `upright, on its side, or neither`() {
        assertEquals(true, uprightAt(350)); assertEquals(true, uprightAt(10))
        assertEquals(false, uprightAt(90)); assertEquals(false, uprightAt(270))
        assertEquals(null, uprightAt(45)); assertEquals(null, uprightAt(180)); assertEquals(null, uprightAt(-1))
    }
}
