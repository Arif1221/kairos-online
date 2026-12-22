package com.skarif.kairos.online

import com.skarif.kairos.online.MusicLink.Service.*
import com.skarif.kairos.online.MusicLink.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicLinksTest {
    private fun p(s: String) = MusicLinks.parse(s)

    @Test fun youTubeSongs() {
        val song = Song(YOUTUBE, "dQw4w9WgXcQ")
        for (l in listOf(
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ&si=abc", "https://youtu.be/dQw4w9WgXcQ?si=x", "https://m.youtube.com/watch?app=desktop&v=dQw4w9WgXcQ",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ", "Listen to this! https://youtu.be/dQw4w9WgXcQ", "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RDdQw4w9WgXcQ",
        )) assertEquals(l, song, p(l))
        assertNull(p("https://www.youtube.com/watch?v=short"))
    }

    @Test fun otherSongs() {
        assertEquals(Song(SPOTIFY, "34gCuhDGsG4bRPIf9bb02f"), p("https://open.spotify.com/intl-de/track/34gCuhDGsG4bRPIf9bb02f?si=1"))
        assertEquals(Song(SPOTIFY, "34gCuhDGsG4bRPIf9bb02f"), p("spotify:track:34gCuhDGsG4bRPIf9bb02f"))
        assertEquals(Song(DEEZER, "3135556"), p("https://www.deezer.com/en/track/3135556"))
        assertEquals(Song(APPLE, "1708308990", "in"), p("https://music.apple.com/in/album/welcome-to-new-york/1708308989?i=1708308990"))
        assertEquals(Song(APPLE, "1708308990"), p("https://music.apple.com/us/song/welcome-to-new-york/1708308990"))
    }

    @Test fun listsArtistsAndTheRest() {
        assertEquals(MusicLink.Songs(PlaylistLink.YouTube("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf")), p("https://music.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"))
        assertEquals(MusicLink.Songs(PlaylistLink.Apple("album", "https://music.apple.com/us/album/1708308989")), p("https://music.apple.com/us/album/1989/1708308989"))
        assertEquals(MusicLink.Artist("https://www.youtube.com/channel/UC0C-w0YjGpqDXGB8IHb662A"), p("https://music.youtube.com/channel/UC0C-w0YjGpqDXGB8IHb662A?si=2"))
        assertEquals(MusicLink.Artist("https://www.youtube.com/@EdSheeran"), p("https://www.youtube.com/@EdSheeran"))
        assertEquals(MusicLink.Search("ed sheeran"), p("https://music.youtube.com/search?q=ed+sheeran"))
        assertEquals(MusicLink.Short("https://spotify.link/AbC123xyz"), p("https://spotify.link/AbC123xyz"))
        assertNull(p("https://example.com/watch?v=dQw4w9WgXcQ")); assertNull(p("hello")); assertNull(p(""))
    }

    private fun page(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun applePlaylistPage() {
        val s = AppleImport.parse(page("apple_playlist.html"))
        assertEquals("Today’s Hits", s.name)
        assertEquals(3, s.tracks.size)
        assertEquals(SpotifyImport.Track("Housewife", "Tate McRae", 208810), s.tracks[0])
        assertTrue(s.cover, s.cover!!.startsWith("https://") && "{" !in s.cover!!)
        assertFalse("3 of 50 is not all of it", s.full)
    }

    @Test fun songPages() {
        assertEquals(SpotifyImport.Track("Thinking out Loud", "Ed Sheeran", 281560), SpotifyImport.parseSong(page("spotify_track.html")))
        assertEquals(SpotifyImport.Track("Harder", "Daft Punk", 226_000), DeezerImport.parseSong("""{"title":"Harder","artist":{"name":"Daft Punk"},"duration":226}"""))
        assertNull(AppleImport.parseSong("""{"resultCount":0,"results":[]}"""))
        assertNull(SpotifyImport.parseSong("<html></html>"))
    }

    @Test fun listsFromExportSites() {
        val csv = "\uFEFFTrack URI,Track Name,Album Name,Artist Name(s),Track Duration (ms)\r\nspotify:track:1,\"Hello, \"\"World\"\"\",X,\"A, B\",1000\r\n,Perfect,Y,Ed Sheeran,2000\r\n"
        assertEquals(listOf(SpotifyImport.Track("Hello, \"World\"", "A, B", 1000), SpotifyImport.Track("Perfect", "Ed Sheeran", 2000)), ListImport.parse(csv))
        assertEquals(listOf(SpotifyImport.Track("Perfect", "Ed Sheeran", 0)), ListImport.parse("title;artist;album\nPerfect;Ed Sheeran;Divide"))
    }

    @Test fun listsFromFilesAndText() {
        assertEquals(
            listOf(SpotifyImport.Track("Perfect", "Ed Sheeran", 263_000), SpotifyImport.Track("Halo", "Beyoncé", 0)),
            ListImport.parse("#EXTM3U\n#EXTINF:263,Ed Sheeran - Perfect\n/music/01.mp3\nC:\\Music\\Beyoncé - Halo.mp3"),
        )
        assertEquals(
            listOf(SpotifyImport.Track("Tum Hi Ho", "Arijit Singh", 0), SpotifyImport.Track("Anti-Hero", "Taylor Swift", 0), SpotifyImport.Track("Kesariya", "", 0)),
            ListImport.parse("1. Arijit Singh - Tum Hi Ho\n2) Taylor Swift – Anti-Hero\n\nKesariya"),
        )
        assertTrue(ListImport.looksLikeList("A - B\nC - D")); assertFalse(ListImport.looksLikeList("just one line"))
    }
}
