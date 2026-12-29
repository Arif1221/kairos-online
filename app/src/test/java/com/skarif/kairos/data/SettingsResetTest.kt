package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsResetTest {
    @Test fun `a reset keeps what is yours and nothing else`() {
        val mine = Settings(
            onboarded = true, listenBrainzToken = "t", scrobble = true, hiddenSongs = setOf("1"), pinnedPlaylists = setOf("2"),
            look = Look(bgImageVersion = 3, fontVersion = 2, news = 5, zenSeen = true),
        )
        val changed = mine.copy(
            offlineMode = true, eqEnabled = true, bassBoost = 5, seekStyle = SeekStyle.BARS,
            look = mine.look.copy(background = BackgroundMode.AURORA, uiScale = 1.2f),
        )
        assertEquals(mine, changed.reset())
    }
}
