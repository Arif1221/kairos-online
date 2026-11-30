package com.skarif.kairos.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DeezerImportTest {
    @Test fun playlistMeta() {
        val m = DeezerImport.parseMeta("""{"id":1,"title":"Bollywood Hits","nb_tracks":57,"creator":{"id":9,"name":"Deezer Editors"},"picture_xl":"https://img/x.jpg"}""")
        assertEquals("Bollywood Hits", m.name)
        assertEquals("Deezer Editors", m.owner)
        assertEquals("https://img/x.jpg", m.cover)
        assertEquals(57, m.total)
    }

    @Test fun albumMetaUsesTheArtistAsOwner() {
        val m = DeezerImport.parseMeta("""{"id":2,"title":"Discovery","nb_tracks":14,"artist":{"name":"Daft Punk"},"cover_xl":"https://img/c.jpg"}""")
        assertEquals("Daft Punk", m.owner)
        assertEquals("https://img/c.jpg", m.cover)
    }

    @Test fun tracksAreReadWithLengthInMilliseconds() {
        val p = DeezerImport.parseTracks(
            """{"data":[{"title":"One More Time","duration":320,"artist":{"name":"Daft Punk"}},{"title":"","duration":1},{"title":"Aerodynamic","duration":212,"artist":{"name":"Daft Punk"}}],"total":14,"next":"https://api.deezer.com/x"}""",
        )
        assertEquals(2, p.tracks.size)
        assertEquals(SpotifyImport.Track("One More Time", "Daft Punk", 320_000), p.tracks[0])
        assertEquals(14, p.total)
        assertTrue(p.hasNext)
    }

    @Test fun theLastPageHasNoNext() {
        val p = DeezerImport.parseTracks("""{"data":[{"title":"A","duration":1,"artist":{"name":"B"}}],"total":1}""")
        assertFalse(p.hasNext)
    }

    @Test fun aTrackWithoutAnArtistStillComesIn() {
        assertEquals("", DeezerImport.parseTracks("""{"data":[{"title":"A","duration":60}]}""").tracks.single().artist)
    }

    @Test fun aPrivatePlaylistGivesAFriendlyMessage() {
        try {
            DeezerImport.parseMeta("""{"error":{"type":"DataException","message":"no data","code":800}}""")
            fail("expected an error")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("public"))
        }
    }

    @Test fun otherErrorsAreReported() {
        try {
            DeezerImport.parseTracks("""{"error":{"type":"Exception","message":"Quota limit exceeded","code":4}}""")
            fail("expected an error")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("Quota"))
        }
    }

    @Test fun missingTitleIsAnError() {
        try { DeezerImport.parseMeta("""{"id":1}"""); fail() } catch (e: IllegalStateException) { assertNull(null) }
    }
}
