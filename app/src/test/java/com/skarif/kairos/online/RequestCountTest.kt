package com.skarif.kairos.online

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.ContentPrefs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** How many requests YouTube gets for what a listener does, counted at the door with the real extractor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RequestCountTest {
    private val yt = FakeYouTube()
    @Volatile private var clock = System.currentTimeMillis()
    private val source = FilteredOnlineMusic(YouTubeMusic) { ContentPrefs() }

    private fun song(name: String, by: String = "Anna") = onlineSong(FakeYouTube.videoId(name), name, by, 200_000, YouTubeMusic.name, "https://lh3.googleusercontent.com/$name")

    private fun count(what: String, block: suspend () -> Unit): Int {
        yt.asked.clear()
        runBlocking { block() }
        val n = yt.asked.size
        println("COUNT $what: $n ${yt.asked.groupingBy { it }.eachCount()}")
        return n
    }

    /** The pace's own clock: its gaps take no time here. */
    @Before fun warm() {
        youtubePace.now = { clock }
        youtubePace.sleep = { clock += it }
        youtubePace.onNetwork("test ${System.nanoTime()}") // no pause left over from another test
        yt.open()
        // What the extractor asks once per start of the app isn't part of any count.
        runBlocking { YouTubeMusic.search("warm up", OnlineKind.SONGS); YouTubeMusic.search("warm up", OnlineKind.VIDEOS); YouTubeMusic.song(song("Warm").fileName) }
    }
    @After fun done() { youtubePace.now = System::currentTimeMillis; youtubePace.sleep = Thread::sleep }

    private fun most(n: Int, what: String, block: suspend () -> Unit) { val got = count(what, block); assertTrue("$what: $got requests, $n at most", got <= n) }

    @Test fun `each thing a listener does stays cheap`() {
        most(1, "one song search") { source.search("Tide Anna", OnlineKind.SONGS) }
        most(2, "one album and playlist search") { source.search("Tide Anna", OnlineKind.PLAYLISTS) }
        most(1, "one artist search") { source.search("Best Anna", OnlineKind.ARTISTS) }
        most(1, "one radio") { source.radio(song("Radio")) }
        most(3, "a song's address") { YouTubeMusic.song(song("Address").fileName) }
        most(6, "a song's music video") { assertNotNull(YouTubeMusic.videoFor(song("Movie"))) }
        most(2, "a song's lyrics on YouTube") { YouTubeMusic.lyricsFor("Words", "Anna", song("Words").fileName) }
        most(30, "ten songs in a row, video off") { for (i in 0 until 10) YouTubeMusic.song(song("Row$i").fileName) }
        most(0, "the same searches again") { source.search("Tide Anna", OnlineKind.SONGS); source.search("Best Anna", OnlineKind.ARTISTS) }
        most(13, "Home, all shelves") { home() }
        most(3, "a mood") { mood("chill") }
        most(1, "autoplay after the last song") { source.radio(song("Last")) }
        most(10, "Home on a fresh install") {
            source.search("top hits 2027", OnlineKind.SONGS)
            listOf("Arijit", "Taylor", "Diljit", "Weeknd").forEach { source.search(it, OnlineKind.ARTISTS) }
            listOf("top hits 2027", "top 50 2028").forEach { source.search(it, OnlineKind.PLAYLISTS) }
            source.search("new songs January 2028", OnlineKind.SONGS)
        }
    }

    @Test fun `after a refusal nothing is asked in the background, and a tap is tried once`() {
        yt.tooMany = true
        most(1, "a search that is refused") { assertTrue(runCatching { source.search("Refused Anna", OnlineKind.SONGS) }.isFailure) }
        most(0, "searched again at once") { assertTrue(runCatching { source.search("Refused Anna", OnlineKind.SONGS) }.exceptionOrNull() is RestingException) }
        clock += 60_000
        most(0, "Home in the pause") { youtubePace.at(Urgency.LATER) { runCatching { home() }; assertTrue(!youtubePace.open) } }
        most(1, "tapped a minute later") { runCatching { YouTubeMusic.song(song("Refused").fileName) } }
    }

    @Test fun `a web page instead of an answer is a refusal, and says so`() {
        yt.webPage = true
        most(1, "a search answered with a web page") {
            val e = runCatching { source.search("Page Anna", OnlineKind.SONGS) }.exceptionOrNull()
            assertTrue("$e", e is RefusedException && "HTTP 403 from music.youtube.com" in e.message.orEmpty())
        }
        assertTrue(youtubePace.resting)
        yt.webPage = false
        youtubePace.onNetwork("another network")
        most(1, "the same on another network") { youtubePace.at(Urgency.LATER) { source.search("Page Anna", OnlineKind.SONGS) } }
    }

    @Test fun `a radio has the songs with their covers and singers`() {
        val songs = runBlocking { source.radio(song("Queue")) }
        assertEquals(25, songs.size)
        assertTrue(songs.all { it.artist.startsWith("Label") && it.durationMs == 200_000L && it.album == YouTubeMusic.name && it.artUrl!!.endsWith("=w1080-h1080-l90-rj") })
        assertTrue(songsInQueue("{}", "").isEmpty() && songsInQueue("<html>", "").isEmpty())
    }

    @Test fun `being asked to prove you're no bot is a refusal too`() {
        yt.notABot = true
        most(1, "a song that needs a sign-in") { assertTrue(runCatching { YouTubeMusic.song(song("Bot").fileName) }.isFailure) }
        assertTrue(youtubePace.resting)
    }

    /** What OnlineFeatures.buildExplore asks for someone who has played four artists or more. */
    private suspend fun home() {
        listOf("HomeA", "HomeB", "HomeC").forEach { source.radio(song(it)) }
        source.search("Bella", OnlineKind.SONGS)
        listOf("Bella", "Cleo", "Dora", "Emil").forEach { source.search(it, OnlineKind.ARTISTS) }
        listOf("Bella hits", "top 50 2027").forEach { source.search(it, OnlineKind.PLAYLISTS) }
        source.search("new songs January 2027", OnlineKind.SONGS)
    }

    /** What OnlineFeatures.selectMood asks for. */
    private suspend fun mood(words: String) {
        source.search("$words playlist", OnlineKind.PLAYLISTS)
        source.search("$words songs", OnlineKind.SONGS)
    }
}
