package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** lrc.red search answers go through [LyricsMatch] like every other service's. */
class LrcRedMatchTest {
    private fun candidates() = listOf(
        LyricsMatch.Candidate("Yellow", "Coldplay", 266.0, "timed-url"),
        LyricsMatch.Candidate("Yellow", "Coldplay", 266.0, "plain-url"),
        LyricsMatch.Candidate("Yellow Submarine", "The Beatles", 160.0, "wrong-song"),
    )

    @Test fun theRightSongWins() {
        assertEquals("timed-url", LyricsMatch.best("Yellow", "Coldplay", 266.7, candidates()))
    }

    @Test fun aSongMoreThanThreeSecondsOffIsRefused() {
        assertNull(LyricsMatch.best("Yellow", "Coldplay", 200.0, candidates()))
    }

    @Test fun aDifferentTitleIsRefused() {
        assertNull(LyricsMatch.best("Fix You", "Coldplay", 266.7, candidates()))
    }
}
