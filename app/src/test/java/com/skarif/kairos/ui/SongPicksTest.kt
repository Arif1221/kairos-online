package com.skarif.kairos.ui

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Collections

/** The songs picked for you, made end to end with a made-up source. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SongPicksTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file = File.createTempFile("picks", ".json").apply { delete() }
    @After fun done() { scope.cancel(); file.delete() }

    private fun song(id: String, artist: String, title: String = id) = onlineSong(id, title, artist, 200_000, ContentFilter.VIDEO_ALBUM, "https://lh3.googleusercontent.com/$id=w60-h60")
    private fun video(id: String, channel: String, title: String = id) = onlineSong(id, title, channel, 200_000, ContentFilter.VIDEO_ALBUM, "https://i.ytimg.com/vi/$id/hq720.jpg")
    private val seed = song("seed", "Anna")
    private val asked = Collections.synchronizedList(ArrayList<String>())

    private fun input() = PickInput(
        listOf(Listen(seed.id, System.currentTimeMillis())), mapOf(seed.id to seed), emptyList(), emptySet(), emptySet(),
        Taste(mapOf(seed.id to 1), emptySet(), mapOf("anna" to 1L, "label" to 1L)), emptySet(),
    )

    private fun picks(mix: List<SongEntity>, songs: Map<String, SongEntity> = emptyMap()) =
        SongPicks(scope, file, { input() }, { mix }, {}, { v -> asked += v.fileName; songs[v.fileName] })

    private fun SongPicks.made(online: Boolean = true) = runBlocking {
        refresh(online)
        withTimeout(10_000) { busy.first { !it } }
        picks.value.songs
    }

    @Test fun `a video gives way to the song itself, and only videos are looked up`() {
        val clean = song("clean", "Bella", "Tide")
        val out = picks(listOf(video("v", "Label", "Tide"), video("w", "Label", "Wave"), song("s", "Cleo")), mapOf("v" to clean)).made()
        assertEquals(setOf("clean", "w", "s"), out.map { it.song.fileName }.toSet())
        assertEquals("Bella", out.first { it.song.id == clean.id }.song.artist)
        assertEquals(setOf("v", "w"), asked.toSet())
    }

    @Test fun `a song you know is not picked because a label uploaded it`() {
        val out = picks(listOf(video("v", "Label", "seed"), song("s", "Cleo")), mapOf("v" to song("again", "Anna", "seed"))).made()
        assertEquals(listOf("s"), out.map { it.song.fileName })
    }

    @Test fun `looking up stops once the list is full`() {
        val mix = (0 until 40).map { video("v$it", "Channel $it", "Song $it") }
        val songs = mix.associate { it.fileName to song("s${it.fileName}", "Singer ${it.fileName}", it.title) }
        val out = picks(mix, songs).made()
        assertEquals(24, out.size)
        assertTrue("${asked.size} looked up", asked.size in 24..28)
    }

    @Test fun `not for me takes the record away until undone`() {
        val made = picks(listOf(song("6", "Eli"), song("7", "Fay")))
        val eli = made.made().first { it.song.fileName == "6" }.song
        val undo = made.notForMe(eli)
        assertFalse(made.picks.value.songs.any { it.song.id == eli.id })
        undo()
        assertTrue(made.picks.value.songs.any { it.song.id == eli.id })
    }
}
