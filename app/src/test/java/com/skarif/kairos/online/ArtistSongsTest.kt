package com.skarif.kairos.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtistSongsTest {
    @Test fun theListWithAllSongsIsFoundOnTheArtistsPage() {
        val page = """{"musicShelfRenderer":{"title":{"runs":[{"text":"Top songs","navigationEndpoint":{"browseEndpoint":{"browseId":"VLOLAK5uy_mUoB7-_x"}}}]}},""" +
            """"musicCarouselShelfRenderer":{"playlistId":"OLAK5uy_other","browseId":"MPREb_abc"}}"""
        assertEquals("OLAK5uy_mUoB7-_x", songListIn(page))
    }

    @Test fun aChannelThatIsNoArtistHasNone() = assertNull(songListIn("""{"browseId":"VLPL123","playlistId":"OLAK5uy_other"}"""))
}
