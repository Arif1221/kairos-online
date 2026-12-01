package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsProvidersTest {
    @Test fun nothingStoredIsEverySourceWordTimedFirst() = assertEquals(
        listOf(LyricsProviderId.NETEASE, LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB, LyricsProviderId.LRCRED, LyricsProviderId.LYRICS_OVH, LyricsProviderId.YOUTUBE_MUSIC),
        LyricsProviderId.decode(null),
    )

    @Test fun theOrderIsKept() {
        val list = listOf(LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB, LyricsProviderId.NETEASE)
        assertEquals(list, LyricsProviderId.decode(LyricsProviderId.encode(list)))
    }

    @Test fun unknownNamesAndRepeatsAreDropped() {
        assertEquals(listOf(LyricsProviderId.NETEASE, LyricsProviderId.LRCLIB), LyricsProviderId.decode("NETEASE, GENIUS,NETEASE,LRCLIB"))
    }

    @Test fun anEmptyOrUnreadableListFallsBackToTheDefault() {
        assertEquals(LyricsProviderId.DEFAULT, LyricsProviderId.decode(""))
        assertEquals(LyricsProviderId.DEFAULT, LyricsProviderId.decode("GENIUS,,"))
    }

    @Test fun everyServiceHasAHostAndLabelForTheSettingsPage() {
        LyricsProviderId.entries.forEach { assertTrue(it.label.isNotBlank() && '.' in it.host && it.note.isNotBlank()) }
    }

    @Test fun missRetryGrowsAndNeverIsForever() {
        val ms = MissRetry.entries.map { it.ms }
        assertEquals(ms.sorted(), ms)
        assertEquals(Long.MAX_VALUE, MissRetry.NEVER.ms)
    }
}
