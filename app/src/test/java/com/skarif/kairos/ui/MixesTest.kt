package com.skarif.kairos.ui

import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.onlineSong
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Collections

/** The lists picks are chosen from: few lookups, kept a week. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MixesTest {
    private val file = File.createTempFile("mixes", ".json").apply { delete() }
    private val asked = Collections.synchronizedList(ArrayList<String>())
    private var up = true
    private var works = true
    @After fun done() { file.delete() }

    private fun song(id: String, artist: String = "By $id", art: String = "https://lh3.googleusercontent.com/$id") = onlineSong(id, id, artist, 200_000, ContentFilter.VIDEO_ALBUM, art)
    private val seeds = (0 until 20).map { song("seed$it") }
    private fun mixes(allowed: (List<SongEntity>) -> List<SongEntity> = { it }) = Mixes(
        file, { s -> asked += s.fileName; if (works) listOf(song("a${s.fileName}"), song("b${s.fileName}")) else emptyList() }, { v -> song("clean", "Anna").copy(title = v.title) }, { up }, allowed,
    )
    private val week = 7 * 86_400_000L

    @Test fun `ten the first time, six a time after that, none once all are there, and again after a week`() = runBlocking {
        assertEquals(10, mixes().of(seeds, 1000).size)
        assertEquals(16, mixes().of(seeds, 2000).size)
        assertEquals("the first ones first", seeds.take(16).map { it.fileName }.toSet(), asked.toSet())
        assertEquals(20, mixes().of(seeds, 3000).size)
        asked.clear()
        assertEquals(20, mixes().of(seeds, 4000).size)
        assertTrue(asked.isEmpty())
        mixes().of(seeds, 1500 + week)
        assertEquals(6, asked.size)
    }

    @Test fun `without a connection there is nothing, and what was kept stays`() = runBlocking {
        mixes().of(seeds.take(3), 1000)
        up = false
        assertTrue(mixes().of(seeds.take(3), 2000).isEmpty())
        up = true; works = false
        assertTrue("every lookup failed", mixes().of(seeds.take(4), 2000).isEmpty())
        works = true
        asked.clear()
        assertEquals(3, mixes().of(seeds.take(3), 3000).size)
        assertTrue(asked.isEmpty())
    }

    @Test fun `a list survives being saved, with who sings the song it is for`() = runBlocking {
        val upload = song("video", "Label", "https://i.ytimg.com/vi/video/x.jpg")
        mixes().of(listOf(upload, seeds[0]), 1000)
        val m = mixes().of(listOf(upload, seeds[0]), 2000)
        assertEquals("Anna", m.getValue(upload.id).by)
        assertEquals("By seed0", m.getValue(seeds[0].id).by)
        assertEquals(listOf("aseed0", "bseed0"), m.getValue(seeds[0].id).songs.map { it.fileName })
        mixes().replace(mapOf(song("aseed0").id to song("better")))
        assertEquals(listOf("better", "bseed0"), mixes().of(seeds.take(1), 3000).values.single().songs.map { it.fileName })
    }

    @Test fun `settings changed since still count, a broken file is started again, and clearing empties it`() = runBlocking {
        mixes().of(seeds.take(1), 1000)
        assertEquals(1, mixes { l -> l.filter { it.fileName != "aseed0" } }.of(seeds.take(1), 2000).values.single().songs.size)
        file.writeText("{broken")
        assertEquals(1, mixes().of(seeds.take(1), 3000).size)
        mixes().clear()
        asked.clear()
        mixes().of(seeds.take(1), 4000)
        assertEquals(1, asked.size)
    }
}
