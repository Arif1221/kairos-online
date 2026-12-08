package com.skarif.kairos.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueOpsTest {
    @Test fun runsAreMergedAndHighestFirst() {
        assertEquals(listOf(8..9, 4..6, 1..1), removalRuns(listOf(1, 4, 5, 6, 8, 9)))
    }

    @Test fun runsIgnoreOrderAndDuplicates() {
        assertEquals(listOf(5..7, 2..3), removalRuns(listOf(7, 2, 6, 3, 5, 5)))
    }

    @Test fun nothingToRemoveGivesNoRuns() {
        assertTrue(removalRuns(emptyList()).isEmpty())
    }

    @Test fun removingRunsInOrderRemovesTheRightSongs() {
        // Simulate the player: remove each run from a list the way removeMediaItems does.
        val queue = (0..9).toMutableList()
        for (r in removalRuns(listOf(1, 2, 6, 8))) repeat(r.last - r.first + 1) { queue.removeAt(r.first) }
        assertEquals(listOf(0, 3, 4, 5, 7, 9), queue)
    }

    @Test fun keysStayWithTheSongWhenAnEarlierRowIsRemoved() {
        val before = stableQueueKeys(listOf(10, 20, 30, 40))
        val after = stableQueueKeys(listOf(10, 30, 40))
        assertEquals(before[2], after[1])
        assertEquals(before[3], after[2])
    }

    @Test fun theSameSongTwiceGetsTwoDifferentKeys() {
        val keys = stableQueueKeys(listOf(7, 8, 7, 7))
        assertEquals(4, keys.toSet().size)
    }

    @Test fun restoreGoesBackToTheOldSlotWhenNothingElseChanged() {
        assertEquals(3, restoreSlot(oldIndex = 3, sizeAfterRemoval = 9, sizeNow = 9, currentIndex = 0))
    }

    @Test fun aRestoredQueueStartsAtTheSameSongWhenEarlierOnesAreGone() {
        val here = setOf(-2L, 3L, -4L)
        assertEquals(1 to true, restoredStart(listOf(1L, -2L, 3L, -4L), 2, here::contains))
        // The saved song itself is gone: the next one left, from its start.
        assertEquals(1 to false, restoredStart(listOf(-2L, 9L, 3L), 1, here::contains))
    }

    @Test fun reshuffleSplitsByPlayOrderNotListOrder() {
        // Shuffled order, playing item 4: everything after it in play order is still to come, also items listed before it.
        assertEquals(listOf(2, 0) to listOf(1, 3), splitAround(listOf(2, 0, 4, 1, 3), 4))
    }

    @Test fun aListenIsJudgedByItsOwnSongsLength() {
        assertEquals(200_000L, listenLength(0, countedId = 7, playerId = 7, playerMs = 200_000))
        // The player is already on the next song, or doesn't know the length: keep what we had.
        assertEquals(200_000L, listenLength(200_000, countedId = 7, playerId = 8, playerMs = 600_000))
        assertEquals(200_000L, listenLength(200_000, countedId = 7, playerId = 7, playerMs = -1))
    }

    @Test fun ticksWriteOftenOnlyAtTheStart() {
        assertEquals(listOf(15, 30, 150), (15..180 step 15).fold(listOf<Int>()) { w, t ->
            if (listenSaveDue(t * 1000L, (w.lastOrNull() ?: 0) * 1000L)) w + t else w
        })
    }

    @Test fun restoreFallsBackToAfterTheCurrentSongWhenTheQueueChanged() {
        assertEquals(5, restoreSlot(oldIndex = 3, sizeAfterRemoval = 9, sizeNow = 12, currentIndex = 4))
        assertEquals(1, restoreSlot(oldIndex = 3, sizeAfterRemoval = 9, sizeNow = 1, currentIndex = 0))
    }
}
