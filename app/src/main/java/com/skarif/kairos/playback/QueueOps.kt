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
