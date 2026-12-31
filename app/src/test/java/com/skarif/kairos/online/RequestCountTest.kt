package com.skarif.kairos.online

import com.skarif.kairos.data.ContentPrefs
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.Mixes
import com.skarif.kairos.ui.PickInput
import com.skarif.kairos.ui.ShelfTab
import com.skarif.kairos.ui.SongPicks
import com.skarif.kairos.ui.shelfTabs
import com.skarif.kairos.ui.shownTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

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
        most(10, "Home, all shelves") { home() }
        most(3, "a mood") { source.search("chill playlist", OnlineKind.PLAYLISTS); source.search("chill songs", OnlineKind.SONGS) }
        most(8, "Home on a fresh install") {
            source.search("top hits 2027", OnlineKind.SONGS)
            listOf("Arijit", "Taylor").forEach { source.search(it, OnlineKind.ARTISTS) }
            listOf("top hits 2027", "top 50 2028").forEach { source.search(it, OnlineKind.PLAYLISTS) }
            source.search("new songs January 2028", OnlineKind.SONGS)
        }
    }

    @Test fun `picks ask for nothing, online or in a pause`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val files = List(3) { File.createTempFile("count", ".json").apply { delete() } }
        try {
            val mixes = Mixes(scope, files[0])
            val door = FilteredOnlineMusic(YouTubeMusic, mixes::sent) { ContentPrefs() }
            val seeds = (0 until 4).map { song("Played$it", "Singer$it") }
            most(4, "four songs' radios, asked for by playing them") { seeds.forEach { door.radio(it) } }
            val now = System.currentTimeMillis()
            val input = PickInput(
                seeds.map { Listen(it.id, now) }, seeds.associateBy { it.id }, emptyList(), emptySet(), emptySet(),
                Taste(seeds.associate { it.id to 1 }, emptySet(), seeds.associate { it.artist.lowercase() to 1L }), emptySet(),
            )
            val picked = SongPicks(scope, files[1], { input }, mixes, {})
            val explore = SongPicks(scope, files[2], { input }, mixes, {}, newArtists = true, beside = { picked.picks.value })
            suspend fun SongPicks.make() { val was = picks.value.turn; withTimeout(20_000) { while (picks.value.turn == was) { refresh(true, force = true); delay(50) } } }
            most(0, "Picked for you and Explore") { picked.make(); explore.make() }
            assertEquals(30, picked.picks.value.songs.size)
            assertEquals(24, explore.picks.value.songs.size)
            yt.tooMany = true
            runBlocking { runCatching { door.search("Refused picks", OnlineKind.SONGS) } }
            assertTrue(youtubePace.resting)
            val turn = picked.picks.value.turn
            most(0, "Picked for you and Explore in a pause") { picked.make(); explore.make() }
            assertTrue("made again all the same", picked.picks.value.turn > turn)
            assertEquals(30, picked.picks.value.songs.size)
        } finally { scope.cancel(); files.forEach { it.delete() } }
    }

    /** The shelf as RecordShelf shows it: with no picks Explore leads, and with nothing found it has Home's rows. */
    @Test fun `someone new sees Home's songs, and picks after the first song`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val files = List(3) { File.createTempFile("new", ".json").apply { delete() } }
        try {
            val mixes = Mixes(scope, files[0])
            val door = FilteredOnlineMusic(YouTubeMusic, mixes::sent) { ContentPrefs() }
            val first = song("First", "Nina")
            val played = java.util.concurrent.CopyOnWriteArrayList<SongEntity>()
            val input = {
                PickInput(
                    played.map { Listen(it.id, System.currentTimeMillis()) }, played.associateBy { it.id }, emptyList(), emptySet(), emptySet(),
                    Taste(played.associate { it.id to 1 }, emptySet(), played.associate { it.artist.lowercase() to 1L }), emptySet(),
                )
            }
            val picked = SongPicks(scope, files[1], { input() }, mixes, {}, home = { true }, plays = { played.size })
            val explore = SongPicks(scope, files[2], { input() }, mixes, {}, newArtists = true, beside = { picked.picks.value }, plays = { played.size })
            suspend fun SongPicks.settle() { refresh(true); withTimeout(20_000) { busy.first { !it } } }
            fun shelf() = shelfTabs(picked.picks.value.songs.isNotEmpty(), finding = false, last = played.isNotEmpty(), explore = true)

            most(8, "someone new opens Home") {
                door.search("top hits 2029", OnlineKind.SONGS)
                listOf("Arijit Singh", "Taylor Swift").forEach { door.search(it, OnlineKind.ARTISTS) }
                listOf("top hits 2029", "top 50 2029").forEach { door.search(it, OnlineKind.PLAYLISTS) }
                door.search("new songs January 2029", OnlineKind.SONGS)
            }
            most(0, "their Picked for you and Explore") { picked.settle(); explore.settle() }
            assertTrue(picked.picks.value.songs.isEmpty() && explore.picks.value.songs.isEmpty())
            assertEquals("Home's songs, under Explore", listOf(ShelfTab.EXPLORE), shelf())

            most(4, "their first song, found by searching: its address and what plays next") { YouTubeMusic.song(first.fileName); door.radio(first) }
            played += first
            most(0, "Picked for you and Explore after it") {
                withTimeout(20_000) { while (picked.picks.value.songs.isEmpty()) { picked.refresh(true); delay(30) } }
                explore.refresh(true); delay(500)
            }
            println("COUNT after the first song: ${picked.picks.value.songs.size} picked, ${explore.picks.value.songs.size} in Explore")
            assertEquals("all 25 that came with it", 25, picked.picks.value.songs.size)
            assertTrue(picked.picks.value.songs.all { it.why == first.title && it.by == "Nina" })
            assertTrue("none left over, so Explore still has Home's songs", explore.picks.value.songs.isEmpty())
            assertEquals(ShelfTab.PICKED, shownTab(ShelfTab.PICKED, shelf()))

            val second = song("Second", "Omar")
            most(1, "a second song's radio") { door.radio(second) }
            val before = picked.picks.value.songs
            most(0, "asked before that play counts") { picked.settle(); delay(300) }
            assertEquals(before, picked.picks.value.songs)
            played += second
            most(0, "Picked for you and Explore after the second song") {
                withTimeout(20_000) { while (picked.picks.value.songs.size < 30) { picked.refresh(true); delay(30) } }
                withTimeout(20_000) { while (explore.picks.value.songs.isEmpty()) { explore.refresh(true); delay(30) } }
            }
            println("COUNT after the second song: ${picked.picks.value.songs.size} picked, ${explore.picks.value.songs.size} in Explore")
            assertEquals("what was there stays in place", before, picked.picks.value.songs.take(25))
            assertEquals(30, picked.picks.value.songs.size)
            assertEquals("the second song's others", 20, explore.picks.value.songs.size)
        } finally { scope.cancel(); files.forEach { it.delete() } }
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
        listOf("HomeA", "HomeB").forEach { source.radio(song(it)) }
        source.search("Bella", OnlineKind.SONGS)
        listOf("Cleo", "Dora").forEach { source.search(it, OnlineKind.ARTISTS) }
        listOf("Bella hits", "top 50 2027").forEach { source.search(it, OnlineKind.PLAYLISTS) }
        source.search("new songs January 2027", OnlineKind.SONGS)
    }
}
