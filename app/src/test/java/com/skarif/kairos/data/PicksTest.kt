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

    @Test fun `picks survive being saved, and not for me is remembered`() {
        val p = Picks(5, 2, listOf(Pick(a, "b", "Ben"), Pick(no, "b", "Ben"))).without(no)
        val back = Picks.of(p.json())
        assertEquals(listOf(a.id), back.songs.map { it.song.id })
        assertEquals("Ben", back.songs[0].by)
        assertEquals(listOf(no.id to "nora"), back.no)
        assertEquals(5L to 2, back.at to back.turn)
    }

    @Test fun `a list saved by an older Kairos still opens`() {
        val old = """{"at":5,"turn":2,"songs":[{"t":"s","id":"x","title":"x","artist":"Xavi","album":"","ms":200000,"why":"b","by":"Ben"}],"no":[[7,"nora"]]}"""
        val p = Picks.of(old)
        assertEquals(1, p.songs.size)
        assertEquals(listOf(7L to "nora"), p.no)
        assertTrue(p.shown.isEmpty())
        assertEquals("chosen the old way: made again at once", 0L, p.at)
        val now = Picks.of(p.copy(shown = listOf(Shown(1, 2, 3, 4))).json())
        assertEquals(listOf(Shown(1, 2, 3, 4)), now.shown)
    }

    @Test fun `a pick passed over makes room, and after three times stays away for a month`() {
        val now = 100 * 86_400_000L
        val list = listOf(a to (0 until 30).map { s("p$it", "Artist $it") })
        fun with(times: Int, daysAgo: Int) = rankPicks(list, emptySet(), noTaste, Picks(shown = listOf(Shown(list[0].second[0].id, 0, times, now - daysAgo * 86_400_000L))), 24, now = now).map { it.song.fileName }
        assertTrue("listed lately, though not looked at", with(0, 1).first() != "p0")
        assertEquals("p0", with(0, 8).first())
        assertTrue("p0" in with(1, 1) && with(1, 1).first() != "p0")
        assertFalse("p0" in with(3, 10))
        val few = listOf(a to list[0].second.take(2))
        assertEquals("even with little else to show", listOf("p1"), rankPicks(few, emptySet(), noTaste, Picks(shown = listOf(Shown(list[0].second[0].id, 0, 3, now - 10 * 86_400_000L))), now = now).map { it.song.fileName })
        assertEquals("p0", with(3, 40).first())
    }

    @Test fun `a pick you skipped does not come straight back`() {
        val one = s("one", "Uma")
        val skipped = Taste(emptyMap(), emptySet(), emptyMap(), liking = Liking(songs = mapOf(one.id to -0.9)))
        assertFalse(rankPicks(listOf(a to listOf(one, s("two", "Vic"))), emptySet(), skipped, Picks()).any { it.song.id == one.id })
    }

    @Test fun `looking at a record counts once per list`() {
        val p = Picks(at = 9, songs = listOf(Pick(a, "b", "Ben", from = 3))).logged(null)
        assertEquals(listOf(Shown(a.id, 3, 0, 9)), p.shown)
        val seen = p.looked(a, 50).looked(a, 60)
        assertEquals(1, seen.shown.single().times)
        assertEquals(2, seen.copy(at = 55).looked(a, 70).shown.single().times)
        assertTrue("a song that isn't in the list", p.looked(b, 50) === p)
    }

    @Test fun `one artist or one reason can't fill the shelf`() {
        val xavi = a to (0 until 40).map { s("x$it", "Xavi") }
        val many = b to (0 until 40).map { s("m$it", "Mixed $it") }
        val out = rankPicks(listOf(xavi, many, s("c", "Cleo") to (0 until 40).map { s("c$it", "Third $it") }), emptySet(), noTaste, Picks())
        assertEquals(24, out.size)
        assertTrue(out.count { it.song.artist == "Xavi" } <= 4)
        assertTrue(out.groupingBy { it.why }.eachCount().toString(), out.groupingBy { it.why }.eachCount().values.max() <= 12)
        // Nothing else to show: the limits give way.
        assertEquals(24, rankPicks(listOf(xavi), emptySet(), noTaste, Picks()).size)
    }

    @Test fun `what several of your songs lead to comes before what one does, and love weighs`() {
        val both = s("shared", "Yara")
        val out = rankPicks(listOf(a to listOf(s("only", "Zed"), both), b to listOf(s("other", "Wim"), both)), emptySet(), noTaste, Picks())
        assertEquals("shared", out.first().song.fileName)
        val love = rankPicks(listOf(a to listOf(s("only", "Zed")), b to listOf(s("other", "Wim"))), emptySet(), noTaste, Picks(), weights = listOf(0.2, 1.0))
        assertEquals("other", love.first().song.fileName)
    }

    @Test fun `the reason is a song whose list really has the pick, the one you love most of about equal ones`() {
        val x = s("x", "Xavi")
        val out = rankPicks(listOf(a to listOf(s("y", "Yara"), x), b to listOf(x)), emptySet(), noTaste, Picks(), weights = listOf(1.0, 1.0)).first { it.song.id == x.id }
        assertEquals("a" to a.id, out.why to out.from)
        val far = rankPicks(listOf(a to (0 until 30).map { s("f$it", "F$it") } + x, b to listOf(x)), emptySet(), noTaste, Picks(), weights = listOf(1.0, 1.0)).first { it.song.id == x.id }
        assertEquals("b", far.why)
    }

    @Test fun `an artist you loved long ago lifts their songs, a label does not`() {
        val list = listOf(a to listOf(s("n", "Nils"), s("e", "Eve"), video("v", "Label")))
        val out = rankPicks(list, emptySet(), Taste(emptyMap(), emptySet(), emptyMap(), liking = Liking(artists = mapOf("label" to 9.0))), Picks(), artists = mapOf("eve" to 0.9))
        assertEquals(listOf("e", "n", "v"), out.map { it.song.fileName })
    }

    @Test fun `the ruler has a step per label`() {
        val (names, spots) = rulerSpots(listOf("A", "A", "B", "C", "C"))
        assertEquals(listOf("A", "B", "C"), names)
        assertEquals(listOf(0f, 0.5f, 1f, 2f, 2.5f), spots.toList())
    }

    /** As a mix gives it: the video's own picture, and the channel for an artist. */
    private fun video(id: String, channel: String, title: String = id, ms: Long = 200_000) = onlineSong(id, title, channel, ms, ContentFilter.VIDEO_ALBUM, "https://i.ytimg.com/vi/$id/hq720.jpg")
    private fun proper(id: String, artist: String, title: String = id, ms: Long = 200_000) = onlineSong(id, title, artist, ms, ContentFilter.VIDEO_ALBUM, "https://lh3.googleusercontent.com/$id=w60-h60-l90-rj")

    @Test fun `a video is told from the song itself`() {
        assertTrue(video("v", "Label").isVideoUpload)
        assertFalse(proper("p", "Anna").isVideoUpload)
        assertFalse(onlineSong("t", "t", "Anna", 1, "YouTube Music", "https://i.ytimg.com/vi/t/hq720.jpg").isVideoUpload)
    }

    @Test fun `only the same song may stand in for a video`() {
        val v = video("v", "Label", "Tide", 250_000)
        val song = proper("p", "Anna", "Tide (From \"Shore\")", 240_000)
        assertEquals(song, songOf(v, song))
        assertEquals(null, songOf(v, null))
        assertEquals("another title", null, songOf(v, proper("p", "Anna", "Tides")))
        assertEquals("a short cut", null, songOf(v, proper("p", "Anna", "Tide", 90_000)))
        assertEquals("a long mix", null, songOf(v, proper("p", "Anna", "Tide", 600_000)))
        assertEquals("another video", null, songOf(v, video("w", "Label", "Tide", 250_000)))
        assertEquals("explicit where the video isn't", null, songOf(v, proper("p", "Anna", "Tide (Explicit)", 250_000)))
    }

    @Test fun `new artists leaves out everyone you know, but keeps videos to look up`() {
        val taste = Taste(emptyMap(), emptySet(), mapOf("ben" to 1L, "label" to 1L))
        val mix = listOf(s("1", "Ben"), s("2", "Cleo"), s("3", "Dora, Ben"), video("4", "Label"), s("5", "Eli"), s("6", "Fay"), s("7", "Unknown artist"))
        val out = newArtistPool(listOf(a to mix), setOf(songKey(s("6", "Fay"))), taste, Picks(), heard = setOf("eli"))
        assertEquals(setOf("2", "4"), out.map { it.song.fileName }.toSet())
    }

    @Test fun `records that go with the same song stand together, the most loved first`() {
        val picks = listOf(Pick(s("z", "Zoe"), "b", "Ben"), Pick(s("x", "Xavi"), "a", "Anna"), Pick(s("y", "Yara"), "b", "Ben"))
        assertEquals(listOf("x", "z", "y"), picks.together(found).map { it.song.fileName })
    }

    @Test fun `an artist of yours has one place on the ruler, whichever songs of theirs led there`() {
        val lists = listOf(a to emptyList<SongEntity>(), b to emptyList(), s("a9", "Anna") to emptyList())
        val picks = listOf(Pick(s("1", "Uma"), "a9", "Anna"), Pick(s("2", "Vic"), "b", "Ben"), Pick(s("3", "Wim"), "a", "Anna"))
        assertEquals(listOf("3", "1", "2"), picks.together(lists).map { it.song.fileName })
    }
}
