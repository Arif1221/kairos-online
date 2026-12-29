package com.skarif.kairos.online

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteTest {
    private fun song(n: Int) = onlineSong("song000000$n", "S$n", "A", 1000, "", null)

    @Test fun readsTheCodeOfAPc() {
        val a = TogetherInvite.create()
        val pc = RemotePc.parse("kairos://pair/${a.text().substringAfter("kairos-together:")}#MY%20PC")!!
        assertEquals(a.room, pc.pair.room)
        assertArrayEquals(a.key, pc.pair.key)
        assertEquals("MY PC", pc.name)
        assertNull(RemotePc.parse(a.text())) // an invite of Listen together isn't one
    }

    @Test fun wordsCountOnceAndOnlyOnTheirLine() {
        val give = """{"n":"w","seq":2,"is":"give"}"""
        assertEquals(2L to RemoteWord.Give, RemoteWord.parse(give, "w", 1))
        assertNull(RemoteWord.parse(give, "w", 2))
        assertNull(RemoteWord.parse(give, "other", 1))
        assertNull(RemoteWord.parse("""{"n":"w","seq":2,"is":"take","songs":[{"id":"../x","t":"","a":""}],"index":0,"pos":0}""", "w", 1))
        assertNull(RemoteWord.parse("junk", "w", 1))
    }

    @Test fun onlyOnlineSongsGoToThePc() {
        val file = song(9).copy(volume = "external")
        val list = listOf(file, song(1), file, song(2), song(3))
        val (songs, at) = songsForPc(list, 3)!!
        assertEquals(listOf("S1", "S2", "S3"), songs.map { it.title })
        assertEquals(1, at)
        assertNull(songsForPc(list, 0))
        assertEquals(50, songsForPc(List(900) { song(it % 9) }, 700)!!.second)
    }

    @Test fun thePlaceMovesOnlyWhilePlaying() {
        val v = RemoteView(RemotePc(TogetherInvite.create(), "PC"), playing = true, posMs = 1000, durMs = 5000, at = 100)
        assertEquals(1500, v.positionAt(600))
        assertEquals(5000, v.positionAt(60_000))
        assertEquals(1000, v.copy(playing = false).positionAt(600))
    }
}
