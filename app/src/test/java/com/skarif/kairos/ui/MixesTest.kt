package com.skarif.kairos.ui

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The songs picks are chosen from: whatever came, kept on the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MixesTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file = File.createTempFile("mixes", ".json").apply { delete() }
    private var now = 1_000_000_000_000L
    @After fun done() { scope.cancel(); file.delete() }

    private fun song(id: String, artist: String = "By $id", title: String = id, art: String = "https://lh3.googleusercontent.com/$id") = onlineSong(id, title, artist, 200_000, ContentFilter.VIDEO_ALBUM, art)
    private fun video(id: String, title: String) = song(id, "Label", title, "https://i.ytimg.com/vi/$id/x.jpg")
    private fun mixes(allowed: (List<SongEntity>) -> List<SongEntity> = { it }) = Mixes(scope, file, allowed) { now }
    private fun Kept.names(vararg seeds: SongEntity) = of(seeds.toList()).values.map { (_, l) -> l.map { it.fileName } }
    private val a = song("a", "Anna")
    private val b = song("b", "Ben")

    @Test fun `what came is there at once, and after a restart`() = runBlocking {
        val m = mixes()
        m.sent(a, listOf(song("1"), song("2")))
        assertEquals(listOf(listOf("1", "2")), m.all().names(a, b))
        assertEquals(listOf(listOf("1", "2")), mixes().all().names(a, b))
    }

    @Test fun `it is saved by itself, without anyone asking`() = runBlocking {
        mixes().sent(a, listOf(song("1")))
        withTimeout(20_000) { while (!file.exists()) delay(100) }
        assertEquals(listOf(listOf("1")), mixes().all().names(a))
    }

    @Test fun `the lists 0_9_4_33 kept are used as they are, with who sings the song they are for`() = runBlocking {
        val upload = video("v", "Tide")
        fun track(id: String) = """{"t":"s","id":"$id","title":"$id","artist":"By $id","album":"","ms":200000}"""
        file.writeText("""[{"seed":${upload.id},"at":${now - 8 * DAY},"by":"Anna","songs":[${track("1")},${track("2")}]}]""")
        val kept = mixes().all()
        assertEquals(listOf(listOf("1", "2")), kept.names(upload))
        assertEquals("Anna", kept.of(listOf(upload)).values.single().first.artist)
        // A newer list for it keeps the name that was found.
        mixes().apply { sent(upload, listOf(song("3"))); assertEquals("Anna", all().of(listOf(upload)).values.single().first.artist) }
        assertEquals(listOf(listOf("3")), mixes().all().names(upload))
    }

    @Test fun `a broken file is started again`() = runBlocking {
        file.writeText("{broken")
        assertTrue(mixes().all().names(a).isEmpty())
        mixes().apply { sent(a, listOf(song("1"))); all() }
        assertEquals(listOf(listOf("1")), mixes().all().names(a))
    }

    @Test fun `songs that were only shown go with their own artist, once`() = runBlocking {
        val m = mixes()
        m.sent(null, listOf(song("more", "Anna"), song("else", "Zed"), video("v", "Tide")))
        val kept = m.all()
        assertTrue(kept.has(a))
        assertFalse(kept.has(b))
        assertFalse("nothing but the song itself", kept.has(song("else", "Zed")))
        assertEquals(listOf(listOf("more")), kept.names(a, song("a2", "Anna"), b))
    }

    @Test fun `a video is known by the song that came another time`() = runBlocking {
        val m = mixes()
        m.sent(a, listOf(video("v", "Tide"), video("w", "Wave")))
        m.sent(null, listOf(song("tide", "Bella", "Tide")))
        val kept = m.all()
        assertEquals("Bella", kept.song(video("v", "Tide"))?.artist)
        assertEquals(null, kept.song(video("w", "Wave")))
    }

    @Test fun `it stays small, and old lists go`() = runBlocking {
        val m = mixes()
        for (i in 0 until 70) { now += 1000; m.sent(song("s$i"), listOf(song("x$i"))) }
        for (i in 0 until 40) m.sent(null, (0 until 20).map { song("n$i-$it") })
        m.all()
        val all = JSONArray(file.readText())
        assertEquals(61, all.length())
        assertEquals(600, all.getJSONObject(60).getJSONArray("songs").length())
        assertTrue("the newest stay", m.all().has(song("s69")) && !m.all().has(song("s0")))
        now += 61 * DAY
        assertFalse(mixes().all().has(song("s69")))
    }

    @Test fun `settings changed since still count, and clearing empties it`() = runBlocking {
        mixes().apply { sent(a, listOf(song("1"), song("2"))); all() }
        assertEquals(listOf(listOf("2")), mixes { l -> l.filter { it.fileName != "1" } }.all().names(a))
        mixes().apply { sent(b, listOf(song("3"))); clear(); assertTrue(all().names(a, b).isEmpty()) }
        assertFalse(file.exists())
    }

    private companion object { const val DAY = 86_400_000L }
}
