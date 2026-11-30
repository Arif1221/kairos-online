package com.skarif.kairos.data

import com.skarif.kairos.ui.screens.songLengthText
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsMigrationTest {
    // Keep screen on: the old on/off switch becomes the three choices.
    @Test fun anOldSwitchOnMeansWithLyrics() = assertEquals(KeepScreenOn.LYRICS, KeepScreenOn.fromStored(null, true))
    @Test fun anOldSwitchOffMeansNever() = assertEquals(KeepScreenOn.NEVER, KeepScreenOn.fromStored(null, false))
    @Test fun nothingStoredIsWithLyricsAsItAlwaysWas() = assertEquals(KeepScreenOn.LYRICS, KeepScreenOn.fromStored(null, null))
    @Test fun aStoredChoiceBeatsTheOldSwitch() {
        assertEquals(KeepScreenOn.ALWAYS, KeepScreenOn.fromStored("ALWAYS", false))
        assertEquals(KeepScreenOn.NEVER, KeepScreenOn.fromStored("NEVER", true))
    }
    @Test fun anUnknownStoredNameFallsBackToTheOldSwitch() {
        assertEquals(KeepScreenOn.NEVER, KeepScreenOn.fromStored("FOREVER", false))
        assertEquals(KeepScreenOn.LYRICS, KeepScreenOn.fromStored("FOREVER", null))
    }

    // Minimum song length: the old "Skip short files" switch (30 s or none) becomes a number of seconds.
    @Test fun anOldSwitchOnMeansThirtySeconds() = assertEquals(30, minSongSecondsFrom(null, true))
    @Test fun anOldSwitchOffMeansNone() = assertEquals(0, minSongSecondsFrom(null, false))
    @Test fun nothingStoredIsThirtySecondsAsItAlwaysWas() = assertEquals(30, minSongSecondsFrom(null, null))
    @Test fun aStoredNumberBeatsTheOldSwitch() = assertEquals(45, minSongSecondsFrom(45, false))
    @Test fun theNumberIsKeptInRange() {
        assertEquals(0, minSongSecondsFrom(-9, null))
        assertEquals(MAX_MIN_SONG_SECONDS, minSongSecondsFrom(99_999, null))
    }
    @Test fun theLibraryScanGetsMilliseconds() {
        assertEquals(0L, Settings(minSongSeconds = 0).minDurationMs)
        assertEquals(45_000L, Settings(minSongSeconds = 45).minDurationMs)
        assertEquals(MAX_MIN_SONG_SECONDS * 1000L, Settings(minSongSeconds = 100_000).minDurationMs)
    }

    @Test fun songLengthReadsNaturally() {
        assertEquals("Off", songLengthText(0))
        assertEquals("45 s", songLengthText(45))
        assertEquals("2 min", songLengthText(120))
        assertEquals("1 min 30 s", songLengthText(90))
    }
}
