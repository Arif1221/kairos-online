package com.skarif.kairos.ui

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.Pick
import com.skarif.kairos.data.Picks
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
import kotlinx.coroutines.CompletableDeferred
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

/** The two lists of the record shelf, made end to end with a made-up source. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SongPicksTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file = File.createTempFile("picks", ".json").apply { delete() }
    @After fun done() { scope.cancel(); file.delete(); kept.delete() }

    private fun song(id: String, artist: String, title: String = id) = onlineSong(id, title, artist, 200_000, ContentFilter.VIDEO_ALBUM, "https://lh3.googleusercontent.com/$id=w60-h60")
    private fun video(id: String, channel: String, title: String = id) = onlineSong(id, title, channel, 200_000, ContentFilter.VIDEO_ALBUM, "https://i.ytimg.com/vi/$id/hq720.jpg")
    private val seed = song("seed", "Anna")
    private val kept = File.createTempFile("mixes", ".json").apply { delete() }
    private val asked = Collections.synchronizedList(ArrayList<String>())

    private fun input(plays: Boolean = true) = PickInput(
        if (plays) listOf(Listen(seed.id, System.currentTimeMillis())) else emptyList(), mapOf(seed.id to seed), emptyList(), emptySet(), emptySet(),
        Taste(if (plays) mapOf(seed.id to 1) else emptyMap(), emptySet(), if (plays) mapOf("anna" to 1L, "label" to 1L) else emptyMap()), emptySet(),
    )

    private fun picks(mix: List<SongEntity>, songs: Map<String, SongEntity> = emptyMap(), newArtists: Boolean = false, plays: Boolean = true, beside: List<SongEntity> = emptyList(), file: File = this.file) =
        SongPicks(scope, file, { input(plays) }, Mixes(kept, { mix }, { v -> asked += v.fileName; songs[v.fileName] }), {}, newArtists, { Picks(songs = beside.map { Pick(it, "", "") }) })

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

    @Test fun `the first picks show at once, and the songs take over when they are found`() = runBlocking {
        val gate = CompletableDeferred<SongEntity?>()
        val made = SongPicks(scope, file, { input() }, Mixes(kept, { listOf(video("v", "Label", "Tide")) }, { gate.await() }), {})
        made.refresh(online = true)
        val first = withTimeout(10_000) { made.picks.first { it.songs.isNotEmpty() } }
        assertEquals("v", first.songs.single().song.fileName)
        gate.complete(song("clean", "Bella", "Tide"))
        val then = withTimeout(10_000) { made.picks.first { it.songs.single().song.fileName == "clean" } }
        assertEquals("the same list, so the row stays where it is", first.at, then.at)
    }

    @Test fun `a song you know is not picked because a label uploaded it`() {
        val out = picks(listOf(video("v", "Label", "seed"), song("s", "Cleo")), mapOf("v" to song("again", "Anna", "seed"))).made()
        assertEquals(listOf("s"), out.map { it.song.fileName })
    }

    @Test fun `explore holds only artists you have not played, whoever uploaded them`() {
        val mix = listOf(
            video("1", "Label", "One"), video("2", "Label", "Two"), video("3", "New label", "Three"), video("4", "Label", "Four"),
            song("5", "Anna"), song("6", "Eli"), song("7", "Fay"),
        )
        val songs = mapOf("1" to song("11", "Bella", "One"), "2" to song("12", "Anna", "Two"), "3" to song("13", "Anna", "Three"))
        val out = picks(mix, songs, newArtists = true, beside = listOf(song("7", "Fay"))).made()
        assertEquals(setOf("11", "6"), out.map { it.song.fileName }.toSet())
        assertTrue(out.all { it.why == "seed" && it.by == "Anna" })
    }

    @Test fun `explore shows what it has found while it looks for more`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val mix = (0 until 8).map { video("v$it", "Channel $it", "Song $it") }
        val made = SongPicks(scope, file, { input() }, Mixes(kept, { mix }, { v ->
            if (v.fileName.drop(1).toInt() >= 4) gate.await()
            song("s${v.fileName}", "Singer ${v.fileName}", v.title)
        }), {}, newArtists = true)
        made.refresh(online = true)
        assertEquals(4, withTimeout(10_000) { made.picks.first { it.songs.isNotEmpty() } }.songs.size)
        assertTrue(made.busy.value)
        gate.complete(Unit)
        assertEquals(8, withTimeout(10_000) { made.picks.first { it.songs.size > 4 } }.songs.size)
    }

    @Test fun `explore keeps its list without a connection, and never falls back to the phone's songs`() {
        val made = picks(listOf(song("6", "Eli")), newArtists = true)
        assertEquals(1, made.made().size)
        assertEquals(1, made.made(online = false).size)
        // A file of its own: the list above may still be on its way to the first one, and would be read back.
        assertTrue(picks(emptyList(), newArtists = true, plays = false, file = File(file.path + ".none")).made().isEmpty())
    }

    @Test fun `looking up stops once the list is full`() {
        val mix = (0 until 48).map { video("v$it", "Channel $it", "Song $it") }
        val songs = mix.associate { it.fileName to song("s${it.fileName}", "Singer ${it.fileName}", it.title) }
        val out = picks(mix, songs, newArtists = true).made()
        assertEquals(24, out.size)
        assertTrue("${asked.size} looked up", asked.size in 24..28)
    }

    @Test fun `not for me takes the record away until undone`() {
        val made = picks(listOf(song("6", "Eli"), song("7", "Fay")), newArtists = true)
        val eli = made.made().first { it.song.fileName == "6" }.song
        val undo = made.notForMe(eli)
        assertFalse(made.picks.value.songs.any { it.song.id == eli.id })
        undo()
        assertTrue(made.picks.value.songs.any { it.song.id == eli.id })
    }

    @Test fun `a song found for a video is not looked up again`() {
        val mix = listOf(video("v", "Label", "Tide"), song("s", "Cleo"))
        val songs = mapOf("v" to song("clean", "Bella", "Tide"))
        picks(mix, songs).made()
        file.delete()
        assertEquals(setOf("clean", "s"), picks(mix, songs).made().map { it.song.fileName }.toSet())
        assertEquals(listOf("v"), asked.toList())
    }

    @Test fun `records you keep passing over make room, and clearing your history forgets them but not the turned down`() = runBlocking {
        val made = picks(listOf(song("6", "Eli"), song("7", "Fay"), song("8", "Gus")))
        val eli = made.made().first { it.song.fileName == "6" }.song
        made.looked(eli); made.looked(eli)
        assertEquals("once per list", 1, made.picks.value.shown.first { it.id == eli.id }.times)
        assertEquals("both logged though only one was looked at", 3, made.picks.value.shown.size)
        made.notForMe(made.picks.value.songs.first { it.song.fileName == "7" }.song)
        made.forget()
        assertTrue(made.picks.value.shown.isEmpty() && made.picks.value.songs.isEmpty())
        assertEquals(1, made.picks.value.no.size)
    }
}
