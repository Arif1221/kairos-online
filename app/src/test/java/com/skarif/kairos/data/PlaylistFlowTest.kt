package com.skarif.kairos.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.data.db.PlayerDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Add to playlist, end to end against the real database: make a playlist, pick songs into it twice
 * (no duplicates), untick it (songs leave), select-and-remove, Undo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaylistFlowTest {
    private lateinit var db: PlayerDatabase

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PlayerDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    private suspend fun ids(pid: Long) = db.playlists().allItems().filter { it.playlistId == pid }.sortedBy { it.position }.map { it.songId }

    /** What the view model's applyPlaylistPicks does, through the same rules. */
    private suspend fun save(pid: Long, songs: List<Long>, ticked: Boolean) {
        val before = ids(pid)
        val (add, remove) = PlaylistOps.changes(mapOf(pid to PlaylistOps.holding(before, songs)), mapOf(pid to ticked))
        if (pid in add || pid in remove) db.playlists().replaceSongs(pid, PlaylistOps.apply(before, songs, add = pid in add))
    }

    @Test fun pickTwiceNeverDuplicatesThenUntickRemoves() = runTest {
        db.songs().upsertAll((1L..5L).map { song(it) })
        val pid = db.playlists().create("Road trip", listOf(1L, 2L))
        save(pid, listOf(2L, 3L), ticked = true)
        assertEquals(listOf(1L, 2L, 3L), ids(pid))
        save(pid, listOf(3L, 4L), ticked = true)
        assertEquals(listOf(1L, 2L, 3L, 4L), ids(pid))
        save(pid, listOf(1L, 4L), ticked = false)
        assertEquals(listOf(2L, 3L), ids(pid))
    }

    @Test fun selectedSongsRemoveTogetherAndUndoBringsThemBack() = runTest {
        db.songs().upsertAll((1L..6L).map { song(it) })
        val pid = db.playlists().create("Mix", listOf(1L, 2L, 3L, 4L, 5L))
        val before = ids(pid)
        // Select rows 1 and 3 (songs 2 and 4) and remove them, as SelectionBar's Remove does.
        db.playlists().replaceSongs(pid, before.filterIndexed { i, _ -> i !in setOf(1, 3) })
        assertEquals(listOf(1L, 3L, 5L), ids(pid))
        db.playlists().replaceSongs(pid, before) // Undo
        assertEquals(before, ids(pid))
    }

    @Test fun editsKeepSongsTheScreenCannotShow() = runTest {
        // 9 and 8 are on an SD card that is out; the screen shows 1, 2, 3.
        val pid = db.playlists().create("Mix", listOf(1L, 9L, 2L, 8L, 3L))
        val full = db.playlists().songIds(pid)
        val shown = setOf(1L, 2L, 3L)
        assertEquals(listOf(1L, 9L, 8L, 3L), PlaylistOps.removeShown(full, shown, setOf(1)))
        assertEquals(listOf(3L, 9L, 2L, 8L, 1L), PlaylistOps.reorderShown(full, shown, listOf(3L, 2L, 1L)))
    }
}
