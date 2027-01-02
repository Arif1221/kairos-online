package com.skarif.kairos.online

import androidx.room.Room
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.PlayerDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Two phones' databases, kept the same through the texts that would go over the Wi-Fi. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryInStepTest {
    @get:Rule val folder = TemporaryFolder()
    private var time = 1_800_000_000_000
    private val open = ArrayList<PlayerDatabase>()
    private inner class Device(name: String) {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), PlayerDatabase::class.java).allowMainThreadQueries().build().also { open += it }
        val dir = folder.newFolder(name)
        val liked = LikedOnline(RuntimeEnvironment.getApplication(), "liked $name ${System.nanoTime()}")
        var lib = LibraryInStep(dir, db, liked) { ++time }
        suspend fun lists() = db.playlists().allLists().associate { it.name to db.playlists().songIds(it.id) }
        suspend fun likes() = db.favorites().observeIds().first()
    }
    private fun song(n: Int) = onlineSong("song00000%02d".format(n), "S$n", "A", 100_000, "", null)
    private val file = song(50).copy(id = 77, volume = "external", fileName = "mine.mp3")
    private suspend fun meet(a: Device, b: Device) {
        var (from, to) = a to b
        var text: String? = a.lib.text().first
        var n = 0
        while (text != null) { text = to.lib.take(text)!!.answer; from = to.also { to = from }; check(++n < 5) { "they never stop" } }
    }
    @After fun close() = open.forEach { it.close() }

    @Test fun `playlists and likes become the same, and files stay where they are`() = runBlocking {
        val a = Device("a"); val b = Device("b")
        a.db.songs().upsertAll(listOf(song(1), song(2), file))
        a.db.favorites().add(FavoriteEntity(song(1).id, 5)); a.db.favorites().add(FavoriteEntity(file.id, 6))
        val mix = a.db.playlists().create("Mix", listOf(song(1).id, file.id, song(2).id))
        a.db.playlists().create("Only files", listOf(file.id))
        b.db.songs().upsertAll(listOf(song(3))); b.db.favorites().add(FavoriteEntity(song(3).id, 9))
        meet(a, b)
        assertEquals(mapOf("Mix" to listOf(song(1).id, song(2).id)), b.lists())
        assertEquals(setOf(song(1).id, song(3).id, file.id), a.likes().toSet())
        assertEquals(setOf(song(1).id, song(3).id), b.likes().toSet())
        // Changed on both, and one of them was closed in between.
        b.lib = LibraryInStep(b.dir, b.db, b.liked) { ++time }
        val theirs = b.db.playlists().allLists().single().id
        b.db.playlists().replaceSongs(theirs, listOf(song(2).id, song(3).id, song(1).id)); b.db.favorites().remove(song(1).id)
        a.db.playlists().rename(mix, "Night mix")
        meet(a, b)
        assertEquals(listOf(song(2).id, song(3).id, song(1).id, file.id), a.lists()["Night mix"])
        assertEquals(listOf(song(2).id, song(3).id, song(1).id), b.lists()["Night mix"])
        assertEquals(setOf(song(3).id, file.id), a.likes().toSet())
        assertEquals(listOf(file.id), a.lists()["Only files"])
    }

    @Test fun `a deleted playlist goes on both and can come back`() = runBlocking {
        val a = Device("a"); val b = Device("b")
        a.db.songs().upsertAll(listOf(song(1)))
        val id = a.db.playlists().create("Mix", listOf(song(1).id))
        meet(a, b)
        a.db.playlists().delete(id)
        meet(b, a)
        assertEquals(emptyMap<String, Any>(), b.lists())
        val gone = b.lib.deleted.value.single()
        assertEquals("Mix", gone.name)
        b.lib.restore(gone.id)
        meet(a, b)
        assertEquals(mapOf("Mix" to listOf(song(1).id)), a.lists())
        assertEquals(b.lists(), a.lists())
        assertEquals(emptyList<Any>(), a.lib.deleted.value)
        assertNull(a.lib.take("not a library"))
    }
}
