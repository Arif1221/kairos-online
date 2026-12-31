package com.skarif.kairos.data

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TurnedDownTest {
    private val file = File.createTempFile("picks", ".json").apply { delete(); deleteOnExit() }

    /** As 0.9.4.33 wrote it. */
    private val saved = """{"at":5,"turn":2,"songs":[{"t":"s","id":"x","title":"x","artist":"Xavi","album":"","ms":200000,"why":"b","by":"Ben","from":3}],"no":[[-7,"nora"],[-8,"eli"]],"shown":[[1,2,3,4]]}"""

    @Test fun whatWasTurnedDownIsStillThereAndABackupAddsToIt() {
        file.writeText(saved)
        assertEquals(listOf(-7L to "nora", -8L to "eli"), TurnedDown(file).all())
        assertEquals("reading changes nothing", saved, file.readText())

        TurnedDown(file).merge(listOf(-7L to "nora", 0L to "eli", 0L to "ben", -9L to "ann"))
        assertEquals(listOf(0L to "ben", -9L to "ann", -7L to "nora", -8L to "eli").toSet(), TurnedDown(file).all().toSet())
        assertEquals("the rest of the file stays", 1, JSONObject(file.readText()).getJSONArray("songs").length())
    }

    @Test fun itStaysWhenTheListeningHistoryIsDeleted() {
        file.writeText(saved)
        TurnedDown(file).forgetPicks()
        assertEquals(listOf(-7L to "nora", -8L to "eli"), TurnedDown(file).all())
        val left = JSONObject(file.readText())
        assertEquals(0, left.getJSONArray("songs").length())
        assertFalse(left.has("shown"))
    }

    @Test fun aPhoneThatNeverHadItTakesABackupToo() {
        assertEquals(emptyList<Pair<Long, String>>(), TurnedDown(file).all())
        TurnedDown(file).forgetPicks()
        assertFalse(file.exists())
        TurnedDown(file).merge(listOf(-7L to "nora"))
        assertEquals(listOf(-7L to "nora"), TurnedDown(file).all())
        assertEquals("0.9.4.33 can read it", 0, JSONObject(file.readText()).getInt("turn"))
    }
}
