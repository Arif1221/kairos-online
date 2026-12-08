package com.skarif.kairos.playback

/**
 * Runs of neighbouring numbers in [indices], highest run first. Removing them in this order never
 * shifts a run that is still to be removed, and a whole run goes in one call instead of one per song.
 */
fun removalRuns(indices: Collection<Int>): List<IntRange> {
    val sorted = indices.distinct().sorted()
    if (sorted.isEmpty()) return emptyList()
    val runs = ArrayList<IntRange>()
    var start = sorted[0]
    var prev = start
    for (i in 1 until sorted.size) {
        val v = sorted[i]
        if (v != prev + 1) { runs += start..prev; start = v }
        prev = v
    }
    runs += start..prev
    return runs.asReversed()
}

/**
 * One key per queue row that stays with the song when rows move or others are removed: the song's id
 * plus which copy of it this is (the same song can be in the queue twice). A row's position in the
 * queue is not a usable key, because every row after a removal would then become a different song.
 */
fun stableQueueKeys(songIds: List<Long>): List<String> {
    val seen = HashMap<Long, Int>()
    return songIds.map { id ->
        val n = (seen[id] ?: 0) + 1
        seen[id] = n
        "$id#$n"
    }
}

/**
 * Where an undone removal goes back: its old slot if the queue is still the size it was right after
 * the removal (so nothing else was edited), otherwise right after the current song, which is always valid.
 */
fun restoreSlot(oldIndex: Int, sizeAfterRemoval: Int, sizeNow: Int, currentIndex: Int): Int =
    if (sizeNow == sizeAfterRemoval) oldIndex.coerceIn(0, sizeNow) else (currentIndex + 1).coerceIn(0, sizeNow)

/**
 * Where a saved queue starts again once songs that no longer exist are left out: the saved song's new
 * place, or the next song that is still there. Second: true if the saved song itself is still there.
 */
fun restoredStart(ids: List<Long>, index: Int, exists: (Long) -> Boolean): Pair<Int, Boolean> =
    ids.take(index.coerceAtLeast(0)).count(exists) to (ids.getOrNull(index)?.let(exists) == true)

/** [order] (the play order) split around [current]: what has played, and what is still to come. */
fun splitAround(order: List<Int>, current: Int): Pair<List<Int>, List<Int>> {
    val at = order.indexOf(current)
    return order.take(at.coerceAtLeast(0)) to order.drop(at + 1)
}

/**
 * The length to judge a listen by. When a song changes, the player already reports the next song's
 * length, so a length is only taken while the player is still on the song being counted.
 */
fun listenLength(known: Long, countedId: Long?, playerId: Long?, playerMs: Long): Long =
    if (countedId != null && countedId == playerId && playerMs > 0) playerMs else known

/**
 * True when the 15 s tick should write the listen again. Every write makes the app read the whole play
 * log, so after the first 45 s (a play counts from 30 s) it is once in two minutes.
 */
fun listenSaveDue(totalMs: Long, savedMs: Long): Boolean = totalMs < 45_000 || totalMs - savedMs >= 120_000
