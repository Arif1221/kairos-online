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

    @Test fun oldAndNewVersionsGetAlong() {
        fun word(s: String) = RemoteWord.parse("""{"n":"w","seq":2,$s}""", "w", 1)?.second
        assertEquals(RemoteWord.Unknown, word(""""is":"fly"""")) // from a newer one: passed over, not a reason to hang up
        assertNull(word(""""was":"fly""""))
        val old = word(""""is":"state","song":null,"playing":false,"pos":0,"dur":0,"vol":1,"index":0""") as RemoteWord.State
        assertEquals(emptySet<String>(), old.can)
        val new = word(""""is":"state","song":null,"playing":false,"pos":0,"dur":0,"vol":1,"index":0,"shuf":true,"rep":"one","liked":true,"can":["queue","sync"]""") as RemoteWord.State
        assertEquals(listOf(true, "one", true, setOf("queue", "sync")), listOf(new.shuffle, new.repeat, new.liked, new.can))
        assertEquals(RemoteWord.Step(null), word(""""is":"sync","off":true"""))
        assertEquals(RemoteWord.Step(StepWord.Same("x")), word(""""is":"sync","same":"x""""))
        assertEquals(RemoteWord.Step(StepWord.Sorry), word(""""is":"sync","sorry":true"""))
        assertEquals(RemoteWord.Unknown, word(""""is":"sync","later":1"""))
        assertEquals(RemoteWord.ListPiece(Piece("a", 0, 1, "{}")), word(""""is":"list","id":"a","i":0,"of":1,"d":"{}""""))
        assertEquals("next", (word(""""is":"do","do":"next"""") as RemoteWord.Steer).what)
    }
}
