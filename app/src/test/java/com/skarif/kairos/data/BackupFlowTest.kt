package com.skarif.kairos.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.PlayEventEntity
import com.skarif.kairos.data.db.PlayerDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Backup and restore, end to end: back up one phone's favourites, playlists and plays, restore onto
 * an empty one whose songs have different ids, and check everything comes back on the right songs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupFlowTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private lateinit var oldPhone: PlayerDatabase
    private lateinit var newPhone: PlayerDatabase
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Before fun open() {
        oldPhone = Room.inMemoryDatabaseBuilder(ctx, PlayerDatabase::class.java).allowMainThreadQueries().build()
        newPhone = Room.inMemoryDatabaseBuilder(ctx, PlayerDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() { oldPhone.close(); newPhone.close(); scope.cancel() }

    @Test fun restoreBringsFavouritesPlaylistsAndPlaysBackOnTheSameSongs() = runTest {
        val settings = SettingsStore(ctx, scope)
        val oldSongs = (1L..4L).map { song(it, title = "Track $it") }
        oldPhone.songs().upsertAll(oldSongs)
        oldPhone.favorites().add(FavoriteEntity(2, 1_000))
        oldPhone.playlists().create("Evening", listOf(3L, 1L))
        oldPhone.playEvents().insert(PlayEventEntity(songId = 3, startedAt = 5_000, listenedMs = 120_000, completed = true))

        val json = Backup(oldPhone, settings).export(oldSongs, appVersion = "test")
        val preview = Backup(oldPhone, settings).preview(json)
        assertEquals(1, preview.favourites)
        assertEquals(1, preview.playlists)
        assertEquals(1, preview.plays)

        // The same files on the new phone get new MediaStore ids; one song is missing there.
        val newSongs = oldSongs.filter { it.id != 4L }.map { it.copy(id = it.id + 100) }
        newPhone.songs().upsertAll(newSongs)
        val result = Backup(newPhone, settings).restore(json, newSongs, parts = Backup.Parts(settings = false))

        assertEquals(1, result.favourites)
        assertEquals(1, result.playlists)
        assertEquals(listOf(102L), newPhone.favorites().all().map { it.songId })
        val list = newPhone.playlists().allLists().single()
        assertEquals("Evening", list.name)
        assertEquals(listOf(103L, 101L), newPhone.playlists().allItems().sortedBy { it.position }.map { it.songId })
        assertTrue(result.plays >= 1)
    }

    @Test fun pinsPlaylistOrderAndLikesComeBack() = runTest {
        val settings = SettingsStore(ctx, scope)
        val oldId = oldPhone.playlists().create("Evening", emptyList())
        settings.update { it.copy(pinnedPlaylists = setOf("$oldId"), playlistsOrder = PlaylistsOrder.entries.last()) }
        val likes = JSONObject().put("artists", JSONArray().put(JSONObject().put("t", "a").put("id", "x").put("name", "X")))
        val json = Backup(oldPhone, settings).export(emptyList(), likes = likes)

        settings.update { it.copy(pinnedPlaylists = emptySet(), playlistsOrder = PlaylistsOrder.entries.first()) }
        newPhone.playlists().create("Other", emptyList()) // so the restored playlist gets another id
        var restored: JSONObject? = null
        Backup(newPhone, settings).restore(json, emptyList(), mergeLikes = { restored = it })

        val newId = newPhone.playlists().allLists().single { it.name == "Evening" }.id
        assertEquals(setOf("$newId"), settings.load().pinnedPlaylists)
        assertEquals(PlaylistsOrder.entries.last(), settings.load().playlistsOrder)
        assertEquals(likes.toString(), restored.toString())
    }

    @Test fun notABackupIsRefused() = runTest {
        val settings = SettingsStore(ctx, scope)
        val failed = runCatching { Backup(newPhone, settings).restore("""{"app":"Other"}""", emptyList()) }
        assertTrue(failed.isFailure)
    }
}
