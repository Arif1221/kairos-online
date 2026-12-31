package com.skarif.kairos.ui

import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.ui.screens.MOODS
import com.skarif.kairos.ui.screens.NEW
import com.skarif.kairos.ui.screens.homeParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRefreshTest {
    private fun shelf(key: String, from: String) = Shelf(key, from, null, ShelfStyle.CARDS, listOf(OnlineItem.Artist("$key-$from", from, null, null)))
    private val old = listOf("picks", "more:Banjaare", "artists", "lists", "new", "charts").map { shelf(it, "old") }
    private fun said(shelves: List<Shelf>) = shelves.map { "${it.key} ${it.title}" }

    @Test fun `new releases and charts stay when only they fail`() {
        val got = listOf("picks", "more:Banjaare", "artists", "lists").map { shelf(it, "fresh") }
        assertEquals(
            listOf("picks fresh", "more:Banjaare fresh", "artists fresh", "lists fresh", "new old", "charts old"),
            said(keepShelves(old, got, setOf("new", "charts"))),
        )
    }

    @Test fun `every shelf survives a refresh that gets just one other`() {
        for (one in old) {
            val got = listOf(shelf(one.key, "fresh"))
            val kept = keepShelves(old, got, old.map { it.key.substringBefore(':') }.toSet() - one.key.substringBefore(':'))
            assertEquals(old.map { it.key }, kept.map { it.key })
            assertEquals(listOf(one.key), kept.filter { it.title == "fresh" }.map { it.key })
        }
    }

    @Test fun `another top artist takes the old one's place, and stays out when their songs can't be had`() {
        val b = shelf("more:Navjot Ahuja", "fresh")
        assertEquals(listOf("more:Navjot Ahuja"), keepShelves(old, listOf(b), emptySet()).map { it.key })
        assertEquals(listOf("more:Banjaare", "artists"), keepShelves(old, listOf(shelf("artists", "fresh")), setOf("more")).map { it.key })
    }

    @Test fun `a shelf that wasn't asked for goes`() =
        assertEquals(listOf("picks"), keepShelves(old, listOf(shelf("picks", "fresh")), emptySet()).map { it.key })

    @Test fun `with nothing from before there is only what came`() =
        assertEquals(listOf("artists"), keepShelves(emptyList(), listOf(shelf("artists", "fresh")), setOf("new", "charts")).map { it.key })

    @Test fun `half a refresh is tried again soon, then less and less often`() {
        assertEquals(listOf(30L, 60L, 120L, 240L, 240L, 240L), (1..6).map { retryAfter(it) / 60_000 })
        val min = 60_000L
        assertFalse(homeIsDue(now = 129 * min, at = 1, misses = 1, tried = 100 * min, newPart = true))
        assertTrue(homeIsDue(now = 130 * min, at = 1, misses = 1, tried = 100 * min, newPart = false))
        assertTrue("the phone's clock was set back", homeIsDue(now = 50 * min, at = 1, misses = 1, tried = 100 * min, newPart = false))
    }

    @Test fun `a whole refresh lasts three hours or to the next part of the day`() {
        val min = 60_000L
        assertFalse(homeIsDue(now = 180 * min, at = 0, misses = 0, tried = 0, newPart = false))
        assertTrue(homeIsDue(now = 181 * min, at = 0, misses = 0, tried = 0, newPart = false))
        assertTrue(homeIsDue(now = 1 * min, at = 0, misses = 0, tried = 0, newPart = true))
    }

    @Test fun `New and Moods are always there`() {
        for (yours in listOf(true, false)) assertTrue(homeParts(yours).containsAll(listOf(NEW, MOODS)))
        assertEquals(3, homeParts(hasYours = false).size)
    }
}
