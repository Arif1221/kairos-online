package com.skarif.kairos.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongFadeTest {
    private val song = 200_000L
    private val fade = 4_000L

    private fun g(pos: Long, dur: Long = song, inn: Boolean = true, out: Boolean = true) = SongFade.gain(pos, dur, fade, inn, out)

    @Test fun startsSilentAndReachesFullLevel() {
        assertEquals(0f, g(0), 0.001f)
        assertEquals(1f, g(fade), 0.001f)
        assertEquals(1f, g(100_000), 0f)
    }

    @Test fun endsSilent() {
        assertEquals(1f, g(song - fade), 0.001f)
        assertEquals(0f, g(song), 0.001f)
    }

    @Test fun halfWayThroughTheFadeIsLouderThanHalfLevelBecauseItIsEqualPower() {
        // A straight line would give 0.5 here; the quarter sine gives about 0.707 (-3 dB).
        assertEquals(0.707f, g(fade / 2), 0.01f)
        assertTrue(g(fade / 2) > 0.6f)
    }

    @Test fun neverFallsOutsideZeroToOneAndRisesTowardsTheMiddle() {
        var last = -1f
        for (p in 0..fade step 100) {
            val v = g(p)
            assertTrue(v in 0f..1f)
            assertTrue("not rising at $p", v >= last)
            last = v
        }
    }

    @Test fun anEndThatIsSwitchedOffIsLeftAlone() {
        assertEquals(1f, g(0, inn = false), 0f)
        assertEquals(1f, g(song, out = false), 0f)
        // ...while the other end still fades.
        assertEquals(0f, g(song, inn = false), 0.001f)
    }

    @Test fun aShortSongIsNotFadedAtAll() {
        // Under three fades long (12 s here): mostly fade, so skipped.
        assertEquals(1f, g(0, dur = 11_000), 0f)
        assertEquals(0f, g(0, dur = 12_000), 0.001f)
    }

    @Test fun offMeansFullLevelEverywhere() {
        assertEquals(1f, SongFade.gain(0, song, 0, true, true), 0f)
        assertEquals(1f, SongFade.gain(1_000, song, -5, true, true), 0f)
    }

    @Test fun unknownLengthIsNeverFaded() {
        assertEquals(1f, SongFade.gain(1_000, -1, fade, true, true), 0f)
        assertEquals(1f, SongFade.gain(1_000, 0, fade, true, true), 0f)
    }

    @Test fun secondsAreClamped() {
        assertEquals(0, SongFade.clampSeconds(0))
        assertEquals(0, SongFade.clampSeconds(-3))
        assertEquals(1, SongFade.clampSeconds(1))
        assertEquals(8, SongFade.clampSeconds(99))
    }

    @Test fun sameAlbumIgnoresCaseAndSpacesButNeedsBothNames() {
        assertTrue(SongFade.sameAlbum("Random Access Memories", " random access memories "))
        assertFalse(SongFade.sameAlbum("A", "B"))
        assertFalse(SongFade.sameAlbum(null, "A"))
        assertFalse(SongFade.sameAlbum("", ""))
    }
}
