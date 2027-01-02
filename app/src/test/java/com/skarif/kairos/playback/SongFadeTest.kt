package com.skarif.kairos.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongFadeTest {


    @Test fun overlapsAsLongAsAskedButNeverMostOfAShortSong() {
        assertEquals(6_000L, SongFade.seam(6_000, 200_000, 180_000, false))
        assertEquals(6_000L, SongFade.seam(6_000, 200_000, 0, false)) // the next one's length isn't known yet
        assertEquals(3_000L, SongFade.seam(6_000, 9_000, 180_000, false))
        assertEquals(3_000L, SongFade.seam(6_000, 200_000, 9_000, false))
    }

    @Test fun leavesAlbumsAndStationsAlone() {
        assertEquals(0L, SongFade.seam(6_000, 200_000, 180_000, true))
        assertEquals(0L, SongFade.seam(6_000, Long.MIN_VALUE + 1, 180_000, false))
        assertEquals(0L, SongFade.seam(0, 200_000, 180_000, false))
    }

    @Test fun secondsAreClamped() {
        assertEquals(0, SongFade.clampSeconds(0))
        assertEquals(0, SongFade.clampSeconds(-3))
        assertEquals(1, SongFade.clampSeconds(1))
        assertEquals(12, SongFade.clampSeconds(99))
    }

    @Test fun sameAlbumIgnoresCaseAndSpacesButNeedsBothNames() {
        assertTrue(SongFade.sameAlbum("Random Access Memories", " random access memories "))
        assertFalse(SongFade.sameAlbum("A", "B"))
        assertFalse(SongFade.sameAlbum(null, "A"))
        assertFalse(SongFade.sameAlbum("", ""))
    }
}
