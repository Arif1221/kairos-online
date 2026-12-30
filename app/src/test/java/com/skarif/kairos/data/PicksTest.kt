package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
import com.skarif.kairos.ui.screens.rulerSpots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PicksTest {
    private val noTaste = Taste(emptyMap(), emptySet(), emptyMap())
    private fun s(id: String, artist: String, title: String = id, ms: Long = 200_000): SongEntity = onlineSong(id, title, artist, ms, "", null)
    private val a = s("a", "Anna")
    private val b = s("b", "Ben")
    private val liked = s("liked", "Quinn")
    private val no = s("no", "Nora")
    private val first = listOf(a, s("a2", "Anna", "a (Official Video)"), s("long", "Lou", ms = 4_000_000), no, liked) +
        (0 until 8).map { s("x$it", "Xavi") } + s("both", "Yara")
    private val found = listOf(a to first, b to listOf(s("z", "Zoe"), s("both", "Yara")))
    private val known = listOf(a, b, liked).map(::songKey).toSet()

    @Test fun `picks are new, varied and name the song they go with`() {
        val old = Picks(no = listOf(no.id to "nora"))
        val out = choosePicks(found, known, noTaste, old)
        val ids = out.map { it.song.fileName }
        for (gone in listOf("a", "a2", "long", "no", "liked")) assertFalse("$gone in $ids", gone in ids)
        assertEquals(10, ids.size)
        assertEquals("b" to "Ben", out.first { it.song.fileName == "z" }.let { it.why to it.by })
        // Shown before: others first.
        val next = choosePicks(found, known, noTaste, Picks(songs = out.filter { it.song.fileName == "x0" }))
        assertNotEquals("x0", next.first { it.song.artist == "Xavi" }.song.fileName)
    }

    @Test fun `one seed per artist, and the song of this hour`() {
        val day = 86_400_000L
        val now = 100 * day + 8 * 3_600_000L
        val songs = listOf(a, b, s("loud", "ANNA"), s("m", "Mia"), s("n", "Noa"), s("o", "Oto"), s("p", "Pia"), s("morning", "Max"))
        val byId = songs.associateBy { it.id }
        // Six artists played last night, most to least; one always at eight, long ago.
        val plays = songs.take(7).flatMapIndexed { i, x -> List(8 - i) { Listen(x.id, now - 10 * 3_600_000L) } } + List(5) { Listen(songs.last().id, now - (40 + it) * day) }
        val seeds = pickSeeds(plays, byId, emptySet(), now, 0, ZoneOffset.UTC).map { it.fileName }
        assertEquals(listOf("a", "b", "m"), seeds.take(3))
        assertFalse("loud" in seeds)
        assertEquals("morning", seeds.last())
        assertEquals(6, seeds.size)
        assertTrue(pickSeeds(emptyList(), byId, emptySet(), now, 0).isEmpty())
    }

    @Test fun `picks survive being saved, and not for me is remembered`() {
        val p = Picks(5, 2, listOf(Pick(a, "b", "Ben"), Pick(no, "b", "Ben"))).without(no)
        val back = Picks.of(p.json())
        assertEquals(listOf(a.id), back.songs.map { it.song.id })
        assertEquals("Ben", back.songs[0].by)
        assertEquals(listOf(no.id to "nora"), back.no)
        assertEquals(5L to 2, back.at to back.turn)
    }

    @Test fun `the ruler has a step per label`() {
        val (names, spots) = rulerSpots(listOf("A", "A", "B", "C", "C"))
        assertEquals(listOf("A", "B", "C"), names)
        assertEquals(listOf(0f, 0.5f, 1f, 2f, 2.5f), spots.toList())
    }
}
