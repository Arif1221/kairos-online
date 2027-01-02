package com.skarif.kairos.online

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.lang.reflect.Proxy

class SavedAnswersTest {
    @get:Rule val folder = TemporaryFolder()
    private var clock = 1_000_000_000_000
    private var asked = 0
    private var refused = false
    private var old = 0L
    private val song = onlineSong("song0000001", "Tide", "Anna", 200_000, "Sea", "https://x/y")
    private val list = OnlineItem.Collection("https://l", "Mix", "Anna", null, false, 3)

    private inner class Source(real: OnlineMusic) : OnlineMusic by real {
        private fun <T> got(v: T): T { asked++; if (refused) throw IOException("refused"); return v }
        override suspend fun search(query: String, kind: OnlineKind, after: OnlinePage?) =
            got(if (after == null) OnlinePage(listOf(OnlineItem.Track(song), list), "next") else OnlinePage(listOf(OnlineItem.Track(song.copy(id = 9, fileName = "song0000009"))), null))
        override suspend fun collection(id: String) = got(OnlineCollection("Mix", null, null, false, listOf(song)))
        override suspend fun artist(id: String, name: String) = got(OnlineArtist("Anna", null, listOf(song), listOf(list)))
    }
    /** As after a restart: nothing in memory. */
    private fun open(): OnlineMusic {
        val nothing = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(OnlineMusic::class.java)) { _, _, _ -> error("not asked for here") } as OnlineMusic
        return SavedAnswers(Source(nothing), folder.root, { clock }) { old = it }
    }
    @Before fun ready() = youtubePace.onNetwork("saved ${System.nanoTime()}")

    @Test fun `opening the app again costs nothing`() = runBlocking {
        open().let { it.search("Tide", OnlineKind.SONGS); it.collection("c"); it.artist("a", "Anna") }
        assertEquals(3, asked)
        val again = open()
        val page = again.search("tide ", OnlineKind.SONGS)
        assertEquals(listOf<OnlineItem>(OnlineItem.Track(song.copy(dateAddedSec = (page.items[0] as OnlineItem.Track).song.dateAddedSec)), list), page.items)
        assertEquals("Mix", again.collection("c").title)
        assertEquals(listOf(list), again.artist("a", "Anna").collections)
        assertEquals(3, asked)
        // The next page is still there, without what was shown.
        assertTrue(page.hasMore)
        assertEquals(listOf("t:song0000009"), again.search("tide", OnlineKind.SONGS, page).items.map { it.key })
    }

    @Test fun `a refusal shows the last answer, however old, and says so`() = runBlocking {
        open().search("Tide", OnlineKind.SONGS)
        clock += 3 * 24 * 3600_000L
        open().search("Tide", OnlineKind.SONGS)
        assertEquals("a day later it is asked again", 2, asked)
        clock += 30 * 24 * 3600_000L; refused = true
        assertEquals(2, open().search("Tide", OnlineKind.SONGS).items.size)
        assertEquals(1_000_000_000_000 + 3 * 24 * 3600_000L, old)
        assertEquals("refused", runCatching { open().search("never asked", OnlineKind.SONGS) }.exceptionOrNull()?.message)
    }

    @Test fun `a damaged file is asked for again`() = runBlocking {
        open().collection("c")
        folder.root.listFiles()!!.single().writeText("{\"at\":")
        assertEquals("Mix", open().collection("c").title)
        assertEquals(2, asked)
    }
}
