package com.skarif.kairos.data

import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.OnlineKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentFilterTest {
    private fun song(title: String, album: String = "YouTube Music", ms: Long = 200_000, online: Boolean = true) = SongEntity(
        id = title.hashCode().toLong(), title = title, artist = "A", album = album, albumId = 0, durationMs = ms, track = 0, year = 0,
        folder = "", fileName = title, volume = if (online) ONLINE_VOLUME else "external_primary", mimeType = "audio/opus",
        sizeBytes = 0, dateAddedSec = 0, bitrate = 0,
    )

    private val all = ContentPrefs(true, true, true)

    @Test fun nothingIsHiddenByDefault() {
        assertFalse(ContentPrefs().any)
        assertTrue(ContentFilter.keep(song("Song (Explicit)", ms = 5 * 3_600_000L), ContentPrefs()))
    }

    @Test fun explicitLabelsAreRecognised() {
        listOf("Song (Explicit)", "Song [Explicit]", "Song (explicit)", "Song - Explicit", "Song (Dirty)").forEach {
            assertTrue(it, ContentFilter.isExplicit(song(it)))
        }
    }

    @Test fun plainTitlesAreNotExplicit() {
        listOf("Explicit Content", "Song", "Song (Clean)", "Song (Radio Edit)").forEach { assertFalse(it, ContentFilter.isExplicit(song(it))) }
    }

    @Test fun videosAreToldFromSongsByTheirAlbum() {
        assertTrue(ContentFilter.isVideoSong(song("x", album = ContentFilter.VIDEO_ALBUM)))
        assertFalse(ContentFilter.isVideoSong(song("x", album = "YouTube Music")))
    }

    @Test fun nonMusicalByTitleAndLength() {
        assertTrue(ContentFilter.isNonMusical(song("Joe Rogan Podcast #12")))
        assertTrue(ContentFilter.isNonMusical(song("Artist interview about the album")))
        assertTrue(ContentFilter.isNonMusical(song("Rain sounds", ms = 4 * 3_600_000L)))
        assertTrue(ContentFilter.isNonMusical(song("How to play Kesariya on guitar")))
        assertTrue(ContentFilter.isNonMusical(song("Breaking News at 9")))
        listOf("Kesariya", "How to Save a Life", "Bad News").forEach { assertFalse(it, ContentFilter.isNonMusical(song(it))) }
        assertFalse(ContentFilter.isNonMusical(song("Full album mix", ms = 70 * 60_000L)))
    }

    @Test fun songsOnThePhoneAreNeverFiltered() {
        assertTrue(ContentFilter.keep(song("Song (Explicit)", album = "YouTube", online = false), all))
    }

    @Test fun theVideosTabKeepsVideosEvenWhenVideoSongsAreHidden() {
        val v = OnlineItem.Track(song("clip", album = ContentFilter.VIDEO_ALBUM))
        val p = ContentPrefs(hideVideoSongs = true)
        assertEquals(1, ContentFilter.items(listOf(v), p, OnlineKind.VIDEOS).size)
        assertEquals(0, ContentFilter.items(listOf(v), p, OnlineKind.SONGS).size)
    }

    @Test fun nonSongItemsPassThrough() {
        val a = OnlineItem.Artist("id", "Name", null, null)
        assertEquals(listOf<OnlineItem>(a), ContentFilter.items(listOf(a), all, OnlineKind.SONGS))
    }
}
