package com.skarif.kairos.data

/**
 * The pure rules behind the "Add to playlist" picker, kept apart from the UI and the database so
 * they can be tested.
 */
object PlaylistOps {
    /** How much of [songIds] a playlist already has: 2 every one, 1 some, 0 none. */
    fun holding(playlist: List<Long>, songIds: List<Long>): Int {
        val want = songIds.distinct()
        if (want.isEmpty()) return 0
        val have = playlist.toHashSet()
        return when (want.count { it in have }) { want.size -> 2; 0 -> 0; else -> 1 }
    }

    /**
     * What the picker's Save does, from where each playlist started ([start], see [holding]) and the
     * ticks the person changed ([ticked]): playlists to add to (ticked, and not already holding all
     * of them) and playlists to remove from (unticked, and holding some).
     */
    fun changes(start: Map<Long, Int>, ticked: Map<Long, Boolean>): Pair<Set<Long>, Set<Long>> {
        val addTo = ticked.filter { (id, on) -> on && start[id] != 2 }.keys
        val removeFrom = ticked.filter { (id, on) -> !on && (start[id] ?: 0) > 0 }.keys
        return addTo to removeFrom
    }

    /** A playlist's new song list: [songIds] appended once each (never twice), or taken out. */
    fun apply(playlist: List<Long>, songIds: List<Long>, add: Boolean): List<Long> {
        val want = songIds.distinct()
        return if (add) playlist + want.filter { it !in playlist } else playlist.filter { it !in want }
    }
}
