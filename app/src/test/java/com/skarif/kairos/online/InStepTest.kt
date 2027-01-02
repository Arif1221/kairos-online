package com.skarif.kairos.online

import com.skarif.kairos.data.db.SongEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class InStepTest {
    private fun song(n: Int) = onlineSong("song00000%02d".format(n), "S$n", "A", 100_000, "", null)
    private fun ids(l: List<SongEntity>) = l.map { it.fileName.takeLast(2).toInt() }

    /** A device: what its library shows, and its note of it. */
    private inner class Device {
        var doc = LibraryDoc()
        var likes = listOf<SongEntity>()
        var lists = listOf<MyList>()
        fun look(now: Long): LibraryDoc { doc = doc.notice(likes, lists, now); return doc }
        fun take(theirs: LibraryDoc, now: Long) {
            doc = LibraryDoc.merge(look(now), theirs).first
            likes = doc.liked()
            lists = doc.lists.values.filter { it.live }.map { MyList(it.id, it.name, it.made, it.tracks()) }
        }
        fun shown() = ids(likes) to lists.map { it.name to ids(it.songs) }.sortedBy { it.toString() }
    }
    private fun meet(a: Device, b: Device, now: Long) {
        val x = LibraryDoc.parse(a.look(now).json(), now)!!; val y = LibraryDoc.parse(b.look(now).json(), now)!!
        a.take(y, now); b.take(x, now)
        assertEquals(a.doc.sign(), b.doc.sign())
    }

    @Test fun theFirstTimeNothingIsLostAndListsOfOneNameBecomeOne() {
        val a = Device(); val b = Device()
        a.likes = listOf(song(1), song(2)); b.likes = listOf(song(3))
        a.lists = listOf(MyList("a1", "Gym", 5, listOf(song(1), song(2)))); b.lists = listOf(MyList("b1", "gym ", 4, listOf(song(2), song(9))))
        meet(a, b, 1000)
        assertEquals(listOf(1, 2, 3), ids(a.likes).sorted())
        assertEquals(listOf(1, 2, 9), ids(a.lists.single().songs).sorted())
    }

    @Test fun theLaterChangeWinsSongBySong() {
        val a = Device(); val b = Device()
        a.lists = listOf(MyList("l", "Mix", 1, listOf(song(1), song(2), song(3))), MyList("m", "Old", 1, listOf(song(1))))
        meet(a, b, 1000)
        a.lists = listOf(a.lists.first { it.id == "l" }.copy(songs = listOf(song(3), song(1)))); a.look(2000)
        b.lists = b.lists.map { if (it.id == "l") it.copy(name = "Night mix", songs = it.songs + song(4)) else it }; b.look(3000)
        meet(a, b, 4000)
        assertEquals(listOf("Night mix" to listOf(3, 1, 4)), a.lists.map { it.name to ids(it.songs) })
    }

    @Test fun whateverIsChangedOnThreeDevicesTheyEndUpTheSame() {
        val r = Random(7)
        repeat(60) { round ->
            val all = List(3) { Device() }
            var now = 1000L; var made = 0
            repeat(40) {
                now += 1 + r.nextInt(50)
                val d = all[r.nextInt(3)]; val l = d.lists.randomOrNull(r)
                fun change(f: (MyList) -> MyList) { if (l != null) d.lists = d.lists.map { if (it === l) f(it) else it } }
                val s = song(r.nextInt(20))
                when (r.nextInt(8)) {
                    0 -> d.likes = if (d.likes.any { it.fileName == s.fileName }) d.likes.filter { it.fileName != s.fileName } else listOf(s) + d.likes
                    1 -> d.lists += MyList("n$round-${made++}", "List ${r.nextInt(4)}", now, listOf(s))
                    2 -> change { it.copy(name = "List ${r.nextInt(4)}") }
                    3 -> d.lists = d.lists.filter { it !== l }
                    4 -> change { p -> if (p.songs.any { it.fileName == s.fileName }) p else p.copy(songs = p.songs + s) }
                    5 -> change { it.copy(songs = it.songs.drop(1)) }
                    6 -> change { it.copy(songs = it.songs.reversed()) }
                    7 -> all[r.nextInt(3)].let { if (it !== d) meet(d, it, now) }
                }
                d.look(now)
            }
            for ((i, j) in listOf(0 to 1, 1 to 2, 0 to 1, 1 to 2, 0 to 1, 0 to 2)) meet(all[i], all[j], ++now)
            assertEquals("round $round", all[0].shown(), all[1].shown())
            assertEquals("round $round", all[1].shown(), all[2].shown())
        }
    }

    @Test fun aPhoneAndAPcReadEachOthersLibraryTheSameWay() {
        val o = JSONObject(javaClass.getResource("/instep.json")!!.readText())
        val a = LibraryDoc.parse(o.getJSONObject("a").toString(), 1_000_000_000_000)!!; val b = LibraryDoc.parse(o.getJSONObject("b").toString(), 1_000_000_000_000)!!
        val (doc, renamed) = LibraryDoc.merge(a, b)
        assertEquals(o.getString("sign"), doc.sign())
        assertEquals(o.getJSONObject("renamed").let { r -> r.keys().asSequence().associateWith(r::getString) }, renamed)
        assertEquals(o.getString("sign"), LibraryDoc.merge(b, a).first.sign())
    }

    @Test fun filesKeepTheirPlaceAndLongTextsTravelInParts() {
        val own = { t: String -> t.startsWith("f") }
        assertEquals(listOf("f0", "b", "f2", "c", "a", "f1"), weave(listOf("f0", "a", "f1", "b", "f2"), listOf("b", "c", "a"), own))
        val text = "é".repeat(400_000); val join = Joiner()
        val got = inParts(text, "x").map(join::add)
        assertEquals(List<String?>(got.size - 1) { null } + text, got); assertTrue(got.size > 2)
        assertNull(join.add(Piece("y", 1, 2, "")))
        assertNull(LibraryDoc.parse("{}", 1))
    }
}
