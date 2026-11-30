package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsPickTest {
    private val words = LyricsFound("[00:01.000]<00:01.000>a<00:02.000>", null, "NETEASE", words = true)
    private val synced = LyricsFound("[00:01.000]a", "a", "LRCLIB")
    private val plain = LyricsFound(null, "a", "LYRICS_OVH")

    @Test fun wordByWordBeatsLineSyncedBeatsPlainWhenSyncedIsWanted() {
        assertTrue(LyricsPick.score(words, true, true) > LyricsPick.score(synced, true, true))
        assertTrue(LyricsPick.score(synced, true, true) > LyricsPick.score(plain, true, true))
        assertTrue(LyricsPick.score(plain, true, true) > LyricsPick.score(null, true, true))
    }

    @Test fun withWordsOffWordTimedIsJustSynced() {
        assertEquals(LyricsPick.score(synced, true, false), LyricsPick.score(words, true, false))
    }

    @Test fun plainIsWhatPlainModeWants() {
        assertTrue(LyricsPick.score(plain, false, true) > LyricsPick.score(words, false, true))
        assertEquals(LyricsPick.top(false, true), LyricsPick.score(plain, false, true))
    }

    @Test fun theTopScoreStopsTheSearch() {
        assertEquals(LyricsPick.top(true, true), LyricsPick.score(words, true, true))
        assertTrue(LyricsPick.score(synced, true, true) < LyricsPick.top(true, true)) // keep looking for words
        assertEquals(LyricsPick.top(true, false), LyricsPick.score(synced, true, false)) // line timing is enough
    }

    @Test fun betterKeepsTheEarlierProviderOnATie() {
        val other = synced.copy(source = "KUGOU")
        assertSame(synced, LyricsPick.better(synced, other, true, true))
        assertSame(words, LyricsPick.better(synced, words, true, true))
        assertSame(synced, LyricsPick.better(null, synced, true, true))
        assertNull(LyricsPick.better(null, null, true, true))
    }
}
