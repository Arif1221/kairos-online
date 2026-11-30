package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrobbleCoreTest {
    private val min = 60_000L

    @Test fun countsAfterHalfTheSong() {
        assertFalse(ScrobbleRule.due(89_000, 180_000))
        assertTrue(ScrobbleRule.due(90_000, 180_000))
    }

    @Test fun aLongSongCountsAfterFourMinutes() {
        assertFalse(ScrobbleRule.due(4 * min - 1, 20 * min))
        assertTrue(ScrobbleRule.due(4 * min, 20 * min))
    }

    @Test fun songsUnderThirtySecondsNeverCount() {
        assertFalse(ScrobbleRule.due(29_000, 29_000))
        assertTrue(ScrobbleRule.due(15_000, 30_000))
    }

    @Test fun unknownLengthNeverCounts() {
        assertFalse(ScrobbleRule.due(10 * min, 0))
        assertFalse(ScrobbleRule.nowPlayingDue(10_000, 0))
    }

    @Test fun nowPlayingWaitsFiveSeconds() {
        assertFalse(ScrobbleRule.nowPlayingDue(4_999, 200_000))
        assertTrue(ScrobbleRule.nowPlayingDue(5_000, 200_000))
    }

    @Test fun listenCarriesTheFieldsAndTheTime() {
        val j = ScrobbleJson.listen(1_700_000_000, "Daft Punk", "Get Lucky", "Random Access Memories", 369_000, "0.9.4.3")
        assertEquals(
            """{"listened_at":1700000000,"track_metadata":{"artist_name":"Daft Punk","track_name":"Get Lucky","release_name":"Random Access Memories","additional_info":{"media_player":"Kairos","submission_client":"Kairos","submission_client_version":"0.9.4.3","duration_ms":369000}}}""",
            j,
        )
    }

    @Test fun nowPlayingHasNoTime() {
        assertFalse(ScrobbleJson.listen(null, "A", "B", "", 0, "1").contains("listened_at"))
    }

    @Test fun noAlbumAndNoLengthLeaveTheirFieldsOut() {
        val j = ScrobbleJson.listen(5, "A", "B", "YouTube", 0, "1")
        assertFalse(j.contains("release_name")); assertFalse(j.contains("duration_ms"))
    }

    @Test fun topicChannelsBecomeTheArtist() {
        assertEquals("Daft Punk", ScrobbleJson.cleanArtist("Daft Punk - Topic"))
        assertEquals("Topic", ScrobbleJson.cleanArtist("Topic"))
        assertEquals("Beyoncé", ScrobbleJson.cleanArtist("Beyoncé"))
    }

    @Test fun quotesBackslashesAndNewlinesAreEscaped() {
        assertEquals("\"a\\\"b\\\\c\\nd\\te\"", ScrobbleJson.quote("a\"b\\c\nd\te"))
        assertEquals("\"\\u0001\"", ScrobbleJson.quote("\u0001"))
    }

    @Test fun unicodeIsKeptAsIs() {
        assertEquals("\"তুমি হিন্দি 日本語\"", ScrobbleJson.quote("তুমি হিন্দি 日本語"))
    }

    @Test fun payloadWrapsTheListens() {
        assertEquals("""{"listen_type":"import","payload":[{"a":1},{"b":2}]}""", ScrobbleJson.payload("import", listOf("""{"a":1}""", """{"b":2}""")))
    }
}
