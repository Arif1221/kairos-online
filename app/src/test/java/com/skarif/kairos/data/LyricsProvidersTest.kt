package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsProvidersTest {
    @Test fun nothingStoredIsEverySourceLrclibFirst() = assertEquals(
        listOf(LyricsProviderId.LRCLIB, LyricsProviderId.NETEASE, LyricsProviderId.KUGOU, LyricsProviderId.LRCRED, LyricsProviderId.LYRICS_OVH, LyricsProviderId.YOUTUBE_MUSIC),
        LyricsProviderId.decode(null),
    )

    @Test fun lrclibMovesUpAndStaysOffWhereItIsOff() {
        assertEquals(listOf(LyricsProviderId.LRCLIB, LyricsProviderId.KUGOU, LyricsProviderId.NETEASE), LyricsProviderId.lrclibFirst(listOf(LyricsProviderId.KUGOU, LyricsProviderId.LRCLIB, LyricsProviderId.NETEASE)))
        assertEquals(listOf(LyricsProviderId.KUGOU), LyricsProviderId.lrclibFirst(listOf(LyricsProviderId.KUGOU)))
    }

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

    @Test fun removedAndSecondBestLyricsAreLeftAloneForAWhile() {
        val o = OnlineLyrics.Options(LyricsProviderId.DEFAULT, wantSynced = true, wantWords = true, missTtlMs = 1_000)
        // Removed lyrics came straight back: the mark didn't count with more than one source.
        val removed = OnlineLyrics.Entry(null, at = 0, sig = OnlineLyrics.REMOVED)
        assertTrue(removed.fresh(o, 500))
        assertTrue(!removed.fresh(o, 2_000))
        // Plain lyrics found while the synced source was down are not kept for good.
        val plain = com.skarif.kairos.lyrics.LyricsFound(null, "words")
        assertTrue(!OnlineLyrics.Entry(plain, 0, o.sig, partial = true).fresh(o, 2_000))
        assertTrue(OnlineLyrics.Entry(plain, 0, o.sig).fresh(o, 2_000))
    }

    @Test fun missRetryGrowsAndNeverIsForever() {
        val ms = MissRetry.entries.map { it.ms }
        assertEquals(ms.sorted(), ms)
        assertEquals(Long.MAX_VALUE, MissRetry.NEVER.ms)
    }
}
