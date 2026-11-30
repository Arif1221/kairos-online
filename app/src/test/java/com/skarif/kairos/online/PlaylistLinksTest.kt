package com.skarif.kairos.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistLinksTest {
    @Test fun spotify() = assertEquals(
        PlaylistLink.Spotify("playlist", "37i9dQZF1DXcBWIGoYBM5M"),
        PlaylistLinks.parse("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc"),
    )

    @Test fun youTubeMusicPlaylist() = assertEquals(
        PlaylistLink.YouTube("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"),
        PlaylistLinks.parse("https://music.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf&si=xyz"),
    )

    @Test fun youTubeAlbumAndWatchLinks() {
        assertEquals(PlaylistLink.YouTube("OLAK5uy_kAbCdEfGhIjK"), PlaylistLinks.parse("https://music.youtube.com/playlist?list=OLAK5uy_kAbCdEfGhIjK"))
        assertEquals(PlaylistLink.YouTube("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"), PlaylistLinks.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"))
        assertEquals(PlaylistLink.YouTube("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"), PlaylistLinks.parse("https://youtu.be/dQw4w9WgXcQ?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"))
    }

    @Test fun aSingleVideoIsNotAPlaylist() = assertNull(PlaylistLinks.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

    @Test fun deezer() {
        assertEquals(PlaylistLink.Deezer("playlist", "1313621735"), PlaylistLinks.parse("https://www.deezer.com/en/playlist/1313621735"))
        assertEquals(PlaylistLink.Deezer("album", "302127"), PlaylistLinks.parse("see https://www.deezer.com/album/302127?utm_source=x"))
        assertEquals(PlaylistLink.Deezer("playlist", "42"), PlaylistLinks.parse("https://www.deezer.com/pt-br/playlist/42"))
    }

    @Test fun deezerShortLinks() {
        assertEquals(PlaylistLink.DeezerShort("https://link.deezer.com/s/32abcDEF123"), PlaylistLinks.parse("https://link.deezer.com/s/32abcDEF123"))
        assertEquals(PlaylistLink.DeezerShort("https://deezer.page.link/AbC123xyz"), PlaylistLinks.parse("Listen: https://deezer.page.link/AbC123xyz"))
    }

    @Test fun deezerTracksAndArtistsAreNotPlaylists() {
        assertNull(PlaylistLinks.parse("https://www.deezer.com/track/3135556"))
        assertNull(PlaylistLinks.parse("https://www.deezer.com/artist/27"))
    }

    @Test fun appleMusicIsRecognisedButNotSupported() =
        assertEquals(PlaylistLink.AppleMusic, PlaylistLinks.parse("https://music.apple.com/in/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb"))

    @Test fun nonsense() {
        assertNull(PlaylistLinks.parse(""))
        assertNull(PlaylistLinks.parse("hello world"))
    }
}
