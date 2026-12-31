package com.skarif.kairos.ui

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.Pick
import com.skarif.kairos.data.Picks
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The two lists of the record shelf, made end to end with a made-up source. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SongPicksTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file = File.createTempFile("picks", ".json").apply { delete() }
    @After fun done() { scope.cancel(); for (f in listOf(file, kept)) listOf("", ".none", ".explore", ".some").forEach { File(f.path + it).delete() } }

    private fun song(id: String, artist: String, title: String = id) = onlineSong(id, title, artist, 200_000, ContentFilter.VIDEO_ALBUM, "https://lh3.googleusercontent.com/$id=w60-h60")
    private fun video(id: String, channel: String, title: String = id) = onlineSong(id, title, channel, 200_000, ContentFilter.VIDEO_ALBUM, "https://i.ytimg.com/vi/$id/hq720.jpg")
    private val seed = song("seed", "Anna")
    private val kept = File.createTempFile("mixes", ".json").apply { delete() }

    private fun input(plays: Boolean = true) = PickInput(
        if (plays) listOf(Listen(seed.id, System.currentTimeMillis())) else emptyList(), mapOf(seed.id to seed), emptyList(), emptySet(), emptySet(),
        Taste(if (plays) mapOf(seed.id to 1) else emptyMap(), emptySet(), if (plays) mapOf("anna" to 1L, "label" to 1L) else emptyMap()), emptySet(),
    )

    private fun picks(mix: List<SongEntity>, songs: Map<String, SongEntity> = emptyMap(), newArtists: Boolean = false, plays: Boolean = true, beside: List<SongEntity> = emptyList(), file: File = this.file) =
        SongPicks(scope, file, { input(plays) }, came(mix, songs.values.toList()), {}, newArtists, { Picks(songs = beside.map { Pick(it, "", "") }) })

    /** What came from the source before: the radio of [seed], and [others] in searches or on pages. */
    private fun came(mix: List<SongEntity>, others: List<SongEntity> = emptyList()) = Mixes(scope, kept).apply { sent(seed, mix); others.chunked(20).forEach { sent(null, it) } }

    private fun SongPicks.made(online: Boolean = true) = runBlocking {
        refresh(online)
        withTimeout(10_000) { busy.first { !it } }
        picks.value.songs
    }

    /** Asked again until it is so: a refresh while the last one is just ending does nothing. */
    private fun SongPicks.until(so: (Picks) -> Boolean) = runBlocking { withTimeout(10_000) { while (!so(picks.value)) { refresh(online = true); delay(30) } } }

    @Test fun `a video gives way to the song itself when that came too, and stays when it did not`() {
        val clean = song("clean", "Bella", "Tide")
        val out = picks(listOf(video("v", "Label", "Tide"), video("w", "Label", "Wave"), song("s", "Cleo")), mapOf("v" to clean)).made()
        assertEquals(setOf("clean", "w", "s"), out.map { it.song.fileName }.toSet())
        assertEquals("Bella", out.first { it.song.id == clean.id }.song.artist)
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

    @Test fun `explore keeps its list without a connection, and never falls back to the phone's songs`() {
        val made = picks(listOf(song("6", "Eli")), newArtists = true)
        assertEquals(1, made.made().size)
        assertEquals(1, made.made(online = false).size)
        // A file of its own: the list above may still be on its way to the first one, and would be read back.
        assertTrue(picks(emptyList(), newArtists = true, plays = false, file = File(file.path + ".none")).made().isEmpty())
    }

    @Test fun `explore leaves out a label's video when nobody knows who sings it`() {
        val out = picks(listOf(video("1", "Label two", "One"), song("6", "Eli")), newArtists = true).made()
        assertEquals(listOf("6"), out.map { it.song.fileName })
    }

    @Test fun `not for me takes the record away until undone`() {
        val made = picks(listOf(song("6", "Eli"), song("7", "Fay")), newArtists = true)
        val eli = made.made().first { it.song.fileName == "6" }.song
        val undo = made.notForMe(eli)
        assertFalse(made.picks.value.songs.any { it.song.id == eli.id })
        undo()
        assertTrue(made.picks.value.songs.any { it.song.id == eli.id })
    }

    @Test fun `songs of an artist you love count from wherever they came, songs of others do not`() {
        val out = SongPicks(scope, file, { input() }, came(emptyList(), listOf(song("more", "Anna"), song("other", "Zed"))), {}).made()
        assertEquals(listOf("more"), out.map { it.song.fileName })
        assertEquals("seed" to "Anna", out.single().why to out.single().by)
    }

    @Test fun `with nothing to choose from Home's rows stand there, and the first list makes the first picks`() {
        val mixes = Mixes(scope, kept)
        val made = SongPicks(scope, file, { input() }, mixes, {}, home = { true })
        assertTrue(made.made().isEmpty() && made.thin)
        mixes.sent(seed, listOf(song("6", "Eli")))
        made.until { it.songs.map { p -> p.song.fileName } == listOf("6") }
        // Still too few: more to choose from is used at once, but nothing changes while there is no more.
        val turn = made.picks.value.turn
        repeat(5) { made.refresh(online = true); Thread.sleep(50) }
        assertEquals(turn, made.picks.value.turn)
        mixes.sent(seed, listOf(song("6", "Eli"), song("7", "Fay")))
        made.until { it.songs.size == 2 }
    }

    @Test fun `Picked for you holds up to 30 songs, Explore 24, and what is shown stays in place while more songs are added`() {
        val mixes = came((0 until 50).map { song("m$it", "Artist $it") })
        val picked = SongPicks(scope, file, { input() }, mixes, {})
        assertEquals(30, picked.made().size)
        assertEquals(24, picks((0 until 50).map { song("m$it", "Artist $it") }, newArtists = true, file = File(file.path + ".explore")).made().size)

        val few = Mixes(scope, File(kept.path + ".some")).apply { sent(seed, (0 until 15).map { song("s$it", "Artist $it") }) }
        val some = SongPicks(scope, File(file.path + ".some"), { input() }, few, {})
        val was = some.made()
        assertEquals(15, was.size)
        val at = some.picks.value.at
        few.sent(seed, (0 until 40).map { song("s$it", "Artist $it") })
        some.until { it.songs.size == 30 }
        val full = some.picks.value
        assertEquals("the same songs first, in the same order", was, full.songs.take(15))
        assertEquals(30, full.songs.distinctBy { it.song.id }.size)
        assertEquals("still made anew when it is due", at, full.at)
        few.sent(seed, (0 until 50).map { song("s$it", "Artist $it") })
        repeat(5) { some.refresh(online = true); Thread.sleep(50) }
        assertEquals("a full list stays", full.songs, some.picks.value.songs)
    }

    @Test fun `a song that was only shown or suggested is not one you love`() {
        // In the database because it was queued, with a list of its own, but never played.
        val queued = song("queued", "Quinn")
        val mixes = Mixes(scope, kept).apply { sent(queued, listOf(song("6", "Eli"))) }
        val none = PickInput(emptyList(), mapOf(queued.id to queued), emptyList(), emptySet(), emptySet(), Taste(emptyMap(), emptySet(), emptyMap()), emptySet())
        assertTrue(SongPicks(scope, file, { none }, mixes, {}, home = { true }).made().isEmpty())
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
