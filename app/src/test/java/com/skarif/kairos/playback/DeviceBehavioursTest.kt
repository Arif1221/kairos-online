package com.skarif.kairos.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceBehavioursTest {
    private val none = PauseOnMute.Action.None
    private val pause = PauseOnMute.Action.Pause
    private val resume = PauseOnMute.Action.Resume

    @Test fun muteWhilePlayingPausesAndUnmuteResumes() {
        val m = PauseOnMute()
        assertEquals(none, m.onVolume(muted = false, enabled = true, playing = true)) // baseline
        assertEquals(pause, m.onVolume(muted = true, enabled = true, playing = true))
        assertEquals(resume, m.onVolume(muted = false, enabled = true, playing = false))
    }

    @Test fun neverResumesWhatItDidNotPause() {
        val m = PauseOnMute()
        m.onVolume(muted = true, enabled = true, playing = false) // starts muted, nothing playing
        assertEquals(none, m.onVolume(muted = false, enabled = true, playing = false))
    }

    @Test fun aUserPauseBetweenMuteAndUnmuteCancelsTheResume() {
        val m = PauseOnMute()
        m.onVolume(false, true, true)
        assertEquals(pause, m.onVolume(true, true, true))
        m.release() // the user pressed play, then pause, or another app took over
        assertEquals(none, m.onVolume(false, true, false))
    }

    @Test fun startingAtVolumeZeroIsOnlyABaseline() {
        val m = PauseOnMute()
        assertEquals(none, m.onVolume(muted = true, enabled = true, playing = true))
    }

    @Test fun offDoesNothingAndForgetsAHold() {
        val m = PauseOnMute()
        m.onVolume(false, true, true)
        assertEquals(pause, m.onVolume(true, true, true))
        assertEquals(none, m.onVolume(false, enabled = false, playing = false))
        // Turned on again later: the old hold is gone.
        assertEquals(none, m.onVolume(true, true, false))
        assertEquals(none, m.onVolume(false, true, false))
    }

    @Test fun repeatedReadingsOfTheSameStateAreQuiet() {
        val m = PauseOnMute()
        m.onVolume(false, true, true)
        assertEquals(none, m.onVolume(false, true, true))
        assertEquals(pause, m.onVolume(true, true, true))
        assertEquals(none, m.onVolume(true, true, false))
    }

    @Test fun routeResumesOnceInsideTheWindow() {
        val r = RouteResume(windowMs = 1_000)
        r.onRouteLost(now = 10_000)
        assertTrue(r.onRouteAdded(10_500, enabled = true, playing = false))
        assertFalse("asks only once", r.onRouteAdded(10_600, enabled = true, playing = false))
    }

    @Test fun routeDoesNotResumeAfterTheWindowOrWhenOffOrWhenPlaying() {
        val r = RouteResume(windowMs = 1_000)
        r.onRouteLost(10_000)
        assertFalse(r.onRouteAdded(12_000, true, false))
        r.onRouteLost(20_000)
        assertFalse(r.onRouteAdded(20_100, enabled = false, playing = false))
        r.onRouteLost(30_000)
        assertFalse(r.onRouteAdded(30_100, enabled = true, playing = true))
    }

    @Test fun aUserTakingOverCancelsTheResume() {
        val r = RouteResume(windowMs = 1_000)
        r.onRouteLost(10_000)
        r.onTakenOver()
        assertFalse(r.onRouteAdded(10_100, true, false))
    }

    @Test fun neverLostMeansNeverResume() {
        assertFalse(RouteResume().onRouteAdded(5_000, true, false))
    }
}
