package com.skarif.kairos.online

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.ContentPrefs
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.songOf
import com.skarif.kairos.ui.Mixes
import com.skarif.kairos.ui.PickInput
import com.skarif.kairos.ui.SongPicks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
    private val source = FilteredOnlineMusic(YouTubeMusic) { ContentPrefs() }

    private fun song(name: String, by: String = "Anna") = onlineSong(FakeYouTube.videoId(name), name, by, 200_000, YouTubeMusic.name, "https://lh3.googleusercontent.com/$name")

    private fun count(what: String, block: suspend () -> Unit): Int {
        yt.asked.clear()
        runBlocking { block() }
        val n = yt.asked.size
        println("COUNT $what: $n ${yt.asked.groupingBy { it }.eachCount()}")
        return n
    }

    // What the extractor asks once per start of the app isn't part of any count.
    @Before fun warm() { yt.open(); runBlocking { YouTubeMusic.search("warm up", OnlineKind.SONGS); YouTubeMusic.search("warm up", OnlineKind.VIDEOS) } }

    @Test fun `print the counts`() {
        count("one song search") { source.search("Tide Anna", OnlineKind.SONGS) }
        count("one album and playlist search") { source.search("Tide Anna", OnlineKind.PLAYLISTS) }
        count("one artist search") { source.search("Best Anna", OnlineKind.ARTISTS) }
        count("one radio") { source.radio(song("Radio")) }
        count("a song's address") { YouTubeMusic.song(song("Address").fileName) }
        count("a song's music video") { println("COUNT video found: ${YouTubeMusic.videoFor(song("Movie"))}") }
        count("a song's lyrics on YouTube") { YouTubeMusic.lyricsFor("Words", "Anna", song("Words").fileName) }
        count("ten songs in a row, video off") {
            for (i in 0 until 10) { val s = song("Row$i"); YouTubeMusic.prefetchVideoMetadata(s, StreamQuality.NORMAL); YouTubeMusic.song(s.fileName) }
        }
        count("Home, all shelves") { home() }
        count("Picked for you, the first time") { picks() }
    }

    /** What OnlineFeatures.buildExplore asks for someone who has played four artists or more. */
    private suspend fun home() {
        listOf("HomeA", "HomeB").forEach { source.radio(song(it)) }
        source.search("Bella", OnlineKind.SONGS)
        listOf("Cleo", "Dora").forEach { source.search(it, OnlineKind.ARTISTS) }
        listOf("Bella hits", "Cleo hits", "top 50 2027").forEach { source.search(it, OnlineKind.PLAYLISTS) }
        listOf("Bella new song 2027", "Cleo new song 2027", "new songs January 2027").forEach { source.search(it, OnlineKind.SONGS) }
    }

    private suspend fun picks() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val files = List(2) { File.createTempFile("count", ".json").apply { delete() } }
        try {
            val seeds = (0 until 14).map { song("Seed$it", "Singer$it") }
            val now = System.currentTimeMillis()
            val plays = seeds.flatMapIndexed { i, s -> List(3) { Listen(s.id, now - i * 3600_000L - it * 86_400_000L) } }
            val input = PickInput(plays, seeds.associateBy { it.id }, emptyList(), emptySet(), emptySet(), Taste(seeds.associate { it.id to 3 }, emptySet(), emptyMap()), emptySet())
            val made = SongPicks(scope, files[0], { input }, Mixes(files[1], { source.radio(it) }, { v -> songOf(v, source.findSong(v.title, v.artist)) }), {})
            made.refresh(true)
            withTimeout(90_000) { made.busy.first { !it } }
            println("COUNT picks shown: ${made.picks.value.songs.size}, with a cover of their own: ${made.picks.value.songs.count { "googleusercontent" in it.song.artUrl.orEmpty() }}")
        } finally { scope.cancel(); files.forEach { it.delete() } }
    }
}
