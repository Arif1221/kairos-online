package com.skarif.kairos.online

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotifyWebApiPageTest {
    @Test fun readsTracksAndTotal() {
        val body = """{"total":250,"items":[
            {"track":{"name":"Blinding Lights","duration_ms":200040,"artists":[{"name":"The Weeknd"}]}},
            {"track":null},
            {"track":{"name":"Stay","duration_ms":141805,"artists":[{"name":"The Kid LAROI"},{"name":"Justin Bieber"}]}}
        ]}"""
        val (tracks, total) = SpotifyImport.parseWebApiPage(body)!!
        assertEquals(250, total)
        assertEquals(2, tracks.size)
        assertEquals("The Kid LAROI, Justin Bieber", tracks[1].artist)
    }

    @org.junit.Test
    fun tokenFoundOutsideTheUsualPlace() {
        val tok = "BQ" + "a".repeat(60)
        val html = """<script id="__NEXT_DATA__" type="application/json">{"props":{"x":{"accessToken":"$tok"}}}</script>"""
        org.junit.Assert.assertEquals(tok, SpotifyImport.accessToken(html))
    }
}
