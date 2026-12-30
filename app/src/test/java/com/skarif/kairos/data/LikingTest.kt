package com.skarif.kairos.data

import com.skarif.kairos.data.db.PlayEventEntity
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.onlineSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LikingTest {
    private val day = 86_400_000L
    private val now = 1_000 * day
    private fun s(id: String, artist: String): SongEntity = onlineSong(id, id, artist, 200_000, "", null)
    private fun e(s: SongEntity, at: Long, ms: Long, done: Boolean = false) = PlayEventEntity(songId = s.id, startedAt = at, listenedMs = ms, completed = done)
    private val a = s("a", "Anna")
    private val b = s("b", "Ben")
    private val byId = listOf(a, b).associateBy { it.id }
    private fun taste(l: List<Listen>, songs: Map<Long, SongEntity> = byId, at: Long = now) = Taste(emptyMap(), emptySet(), mapOf("anna" to 1L, "ben" to 1L), liking = liking(l, songs, at))

    @Test fun `left early is a skip only when another song follows`() {
        val got = listens(listOf(e(a, now, 8_000), e(b, now + 9_000, 200_000, true), e(a, now + day, 100_000), e(b, now + 2 * day, 8_000)), byId)
        // The last one is where you stopped, not a skip.
        assertEquals(listOf(a.id to -1.0, b.id to 1.0, a.id to 0.5), got.map { it.id to it.much })
        assertEquals(1, listens(listOf(e(a, now, 8_000), e(b, now + day, 200_000, true)), byId).size)
    }

    @Test fun `finished songs weigh more than half ones, skips less, and skips fade`() {
        val full = taste(listOf(Listen(a.id, now)))
        val half = taste(listOf(Listen(a.id, now, 0.5)))
        val skip = taste(listOf(Listen(a.id, now, -1.0)))
        assertTrue(full.fit(a) > half.fit(a) && half.fit(a) > 1 && skip.fit(a) < 0.6)
        // A little against the artist's other songs, and nearly gone after two months.
        assertTrue(skip.fit(s("a2", "Anna")).let { it in 0.85..0.99 })
        assertTrue(taste(listOf(Listen(a.id, now, -1.0)), at = now + 60 * day).fit(a) > 0.95)
        assertEquals(1.0, taste(emptyList()).fit(a), 0.0)
    }

    @Test fun `the mix follows the session, your taste and leaves out what is queued`() {
        val liked = s("liked", "Ben")
        val skipped = s("skipped", "Cleo")
        val shared = s("shared", "Dora")
        val hidden = s("hidden", "Eli")
        val queued = s("queued", "Fay")
        val first = listOf(skipped, queued, hidden) + (0 until 6).map { s("n$it", "New $it") } + shared + liked
        val taste = taste(listOf(Listen(skipped.id, now, -1.0), Listen(skipped.id, now, -1.0)) + List(5) { Listen(b.id, now) }, byId + (skipped.id to skipped))
        val out = rankMixes(listOf(first, listOf(shared)), taste, 15, setOf(SongMatch.titleKey("queued")), setOf(hidden.id), now)
        assertEquals(shared, out.first()) // in both lists
        assertTrue(out.indexOf(liked) in 1..2)
        for (x in listOf(skipped, queued, hidden)) assertFalse(x.title, x in out)
        assertEquals(8, out.size)
    }

    @Test fun `no artist twice in a row while others are left, and one in five is new`() {
        val known = (0 until 20).map { s("k$it", if (it % 2 == 0) "Anna" else "Ben") }
        val fresh = (0 until 15).map { s("f$it", "Someone $it") }
        val out = rankMixes(listOf(known + fresh), taste(List(9) { Listen(a.id, now) }), 15, emptySet(), emptySet(), now)
        assertEquals(15, out.size)
        assertTrue(out.chunked(5).all { five -> five.any { it in fresh } })
        assertTrue(out.zipWithNext().all { (x, y) -> x.artist != y.artist })
    }
}
