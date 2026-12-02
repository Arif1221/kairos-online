package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The "Add to playlist" picker's rules: what's ticked, what Save adds and removes, no duplicates. */
class PlaylistOpsTest {
    @Test fun holdingCountsAllSomeNone() {
        assertEquals(2, PlaylistOps.holding(listOf(1, 2, 3), listOf(2, 3)))
        assertEquals(1, PlaylistOps.holding(listOf(1, 2), listOf(2, 9)))
        assertEquals(0, PlaylistOps.holding(listOf(1), listOf(5, 6)))
        assertEquals(0, PlaylistOps.holding(listOf(1), emptyList()))
    }

    @Test fun addingNeverDuplicates() {
        assertEquals(listOf(1L, 2, 3, 4), PlaylistOps.apply(listOf(1, 2, 3), listOf(3, 4, 4), add = true))
    }

    @Test fun removingTakesEveryCopyOut() {
        assertEquals(listOf(1L, 3), PlaylistOps.apply(listOf(1, 2, 3, 2), listOf(2), add = false))
    }

    @Test fun saveAddsOnlyWhereNeededAndRemovesOnlyWhereThere() {
        val start = mapOf(10L to 2, 11L to 1, 12L to 0, 13L to 0)
        // Ticked: 10 (already full: nothing to do), 11 (partial: add the rest), 12 (add).
        // Unticked: 13 (had none: nothing), 10 is left alone.
        val (add, remove) = PlaylistOps.changes(start, mapOf(10L to true, 11L to true, 12L to true, 13L to false))
        assertEquals(setOf(11L, 12L), add)
        assertEquals(emptySet<Long>(), remove)
        val (add2, remove2) = PlaylistOps.changes(start, mapOf(10L to false, 11L to false))
        assertEquals(emptySet<Long>(), add2)
        assertEquals(setOf(10L, 11L), remove2)
    }
}
