package com.skarif.kairos.data

import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

/** What Kairos takes from the listening it has kept. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileTest {
    private val day = 86_400_000L
    private val now = 1000 * day + 20 * 3_600_000L
    private fun s(id: String, artist: String, ms: Long = 200_000, art: String? = null): SongEntity = onlineSong(id, id, artist, ms, ContentFilter.VIDEO_ALBUM, art)
    private fun plays(s: SongEntity, times: Int, daysAgo: Int, much: Double = 1.0) = List(times) { Listen(s.id, now - daysAgo * day - it * 1000, much) }
    private fun of(songs: List<SongEntity>, plays: List<Listen>, liked: Set<Long> = emptySet(), saved: Set<Long> = emptySet(), artists: Set<String> = emptySet()) =
        profile(plays, songs.associateBy { it.id }, liked, saved, artists, now)
    private fun Profile.ids() = songs.map { it.song.fileName }

    @Test fun `months of listening count, not only the last days`() {
        val old = s("old", "Anna"); val lately = s("lately", "Ben"); val once = s("once", "Cleo"); val gone = s("gone", "Dora")
        val p = of(listOf(old, lately, once, gone), plays(old, 80, 150) + plays(lately, 6, 1) + plays(once, 1, 2) + plays(gone, 1, 400))
        assertEquals(setOf("old", "lately"), p.ids().take(2).toSet())
        assertEquals("gone", p.ids().last())
        assertTrue("a song played 80 times leads one played once", p.songs[1].weight > 2 * p.songs[2].weight)
    }

    @Test fun `one song on repeat does not drown the rest`() {
        val loop = s("loop", "Anna"); val good = s("good", "Ben")
        val p = of(listOf(loop, good), plays(loop, 500, 3) + plays(good, 10, 3))
        assertTrue(p.songs[0].weight < 3 * p.songs[1].weight)
    }

    @Test fun `skips count against a song, and likes and playlists fill in for plays`() {
        val a = s("a", "Anna"); val b = s("b", "Ben"); val liked = s("liked", "Cleo"); val saved = s("saved", "Dora")
        val p = of(listOf(a, b, liked, saved), plays(a, 3, 5) + plays(b, 1, 5) + plays(b, 5, 4, -1.0), setOf(liked.id), setOf(saved.id))
        assertEquals(listOf("a", "liked", "saved"), p.ids())
        assertTrue(p.artists.getValue("ben") < 0)
        assertTrue(p.artists.getValue("anna") > 0)
        assertTrue("a liked artist you haven't played", of(emptyList(), emptyList(), artists = setOf("eve")).artists.getValue("eve") > 0.3)
    }

    @Test fun `hour-long mixes start nothing, and nothing stored gives nothing`() {
        val mix = s("mix", "DJ", ms = 3_600_000)
        assertTrue(of(listOf(mix), plays(mix, 9, 1)).songs.isEmpty())
        assertTrue(of(emptyList(), plays(mix, 9, 1)).seeds(emptyList(), now, 0, ZoneOffset.UTC).isEmpty())
    }

    @Test fun `starting songs spread over your artists, the song of this hour among the first`() {
        val songs = (0 until 40).map { s("s$it", "Artist $it") }
        val morning = s("hour", "Max")
        val all = songs + morning
        val plays = songs.flatMapIndexed { i, x -> plays(x, 60 - i, 10).map { it.copy(at = it.at - 9 * 3_600_000L) } } + plays(morning, 5, 200)
        val p = of(all, plays)
        val byId = all.associateBy { it.id }
        val first = p.seeds(plays, now, 0, ZoneOffset.UTC).map { it.song.fileName }
        assertEquals(17, first.size)
        assertEquals((0 until 5).map { "s$it" } + "hour", first.take(6))
        assertTrue(byId.isNotEmpty())
        val next = p.seeds(plays, now, 4, ZoneOffset.UTC).map { it.song.fileName }
        assertEquals("the ones you love most stay", first.take(13), next.take(13))
        assertFalse("others take turns", first.drop(13).any { it in next.drop(13) })
    }

    @Test fun `someone who plays one artist gets several starting songs of theirs`() {
        val anna = (0 until 10).map { s("a$it", "Anna") }
        val ben = s("ben", "Ben")
        val plays = anna.flatMap { plays(it, 30, 4) } + plays(ben, 2, 4)
        val out = of(anna + ben, plays).seeds(plays, now, 0, ZoneOffset.UTC).map { it.song.fileName }
        assertTrue("$out", out.count { it.startsWith("a") } >= 5)
        assertTrue("$out", out.indexOf("ben") in 1..4)
    }

    @Test fun `songs a label uploaded are not one artist`() {
        val label = (0 until 6).map { s("v$it", "Label", art = "https://i.ytimg.com/vi/v$it/x.jpg") }
        val anna = s("a", "Anna")
        val plays = label.flatMap { plays(it, 10, 4) } + plays(anna, 9, 4)
        val p = of(label + anna, plays)
        val seeds = p.seeds(plays, now, 0, ZoneOffset.UTC)
        assertEquals("none counts half for being by the label", label.map { it.fileName }.toSet(), seeds.take(6).map { it.song.fileName }.toSet())
        assertFalse("label" in p.artists)
    }

    @Test fun `picks you finish raise the song they go with, skipped and ignored ones lower it`() {
        val log = (0 until 6).map { Shown(it.toLong(), 100, 1, now) } + (10 until 16).map { Shown(it.toLong(), 200, 1, now) } +
            (20 until 26).map { Shown(it.toLong(), 300, 2, now) } + Shown(30, 400, 0, now)
        val trust = trust(log, (0 until 6).map { Listen(it.toLong(), now) } + (10 until 16).map { Listen(it.toLong(), now, -1.0) }, emptySet())
        assertTrue(trust.getValue(100) > 1.3)
        assertTrue(trust.getValue(200) < 0.7)
        assertTrue(trust.getValue(300) in 0.5..0.95)
        assertEquals("listed but never looked at says nothing", 1.0, trust[400] ?: 1.0, 0.0)
        assertTrue(trust.values.all { it in 0.5..2.0 })
    }
}
