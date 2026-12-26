package com.skarif.kairos.playback

import com.skarif.kairos.data.Settings
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientSoundsTest {
    @Test fun everySoundIsInTheAppAndCredited() {
        val credits = File("../CREDITS.md").readText()
        val files = AmbientSound.entries.flatMap { id -> id.secs.indices.map { i -> id.name.lowercase() + (if (i == 0) "" else "$i") + ".webm" } }
        assertEquals(files.sorted(), File("src/main/assets/sounds").list()!!.sorted())
        val ours = setOf(AmbientSound.VINYL, AmbientSound.WHITE, AmbientSound.FOREST).map { it.name.lowercase() }
        for (f in files) if (ours.none(f::startsWith)) assertTrue("$f has no credit", "`$f`" in credits)
        assertEquals("each is in one group", AmbientSound.entries.toList(), SOUND_KINDS.flatMap { it.second })
    }

    @Test fun mixesSurviveSavingAndDropWhatIsUnknown() {
        for (m in MOODS.values) assertEquals(m, decodeMix(encodeMix(m)))
        assertEquals(mapOf(AmbientSound.RAIN to 100), decodeMix("RAIN:900,FROGS:20,WIND:0,FIRE:-4,STORM,,WAVES:x"))
        assertEquals("Study", moodName(ASIDE.getValue("Study")))
        assertNull(moodName(mapOf(AmbientSound.HUM to 35)))
    }

    @Test fun noTwoMoodsReadTheSame() {
        for (list in listOf(MOODS, ASIDE)) assertEquals(list.size, list.values.toSet().size)
        assertEquals(MOODS.size, MOODS.values.map { heard(it) }.toSet().size)
        assertTrue("no music beside a song", ASIDE.values.none { m -> m.keys.any { it.tune } })
        assertEquals("Zen has them all", MOODS.keys - "Off", ZEN_KINDS.flatMap { it.second }.toSet())
    }

    @Test fun soundsGoDownForAQuietSongOnly() {
        assertEquals(1.0, under(0.2), 1e-6)
        assertTrue(under(0.001) in 0.5..0.6)
    }

    @Test fun everyMoodIsThereBesideASongAndChangesItAndOffBringsYourOwnBack() {
        assertEquals(MOODS.keys, ASIDE.keys)
        assertEquals(MOODS.keys - "Off", AIRS.keys)
        assertEquals("each its own", AIRS.size, AIRS.values.toSet().size)
        assertTrue(AIRS.values.all { it.reverb in com.skarif.kairos.data.REVERBS.indices && it.amount in 1..10 })
        val mine = Air(SongTone.NORMAL, 5, 7)
        fun Settings.air() = Air(songTone, reverb, reverbAmount)
        val start = Settings(reverb = mine.reverb, reverbAmount = mine.amount)
        val two = start.withMood("Deep sea").also { assertEquals(AIRS["Deep sea"], it.air()) }.withMood("Study")
        assertEquals(listOf(AIRS["Study"], mine), listOf(two.air(), two.moodOwn))
        assertEquals(start, two.withMood("Off"))
        assertEquals("only the sounds", start.copy(moodFeel = false, moodMix = ASIDE.getValue("Deep sea")), start.withMoodFeel(false).withMood("Deep sea"))
        // The switch works on the mood that is on, and gives your sound back from a mix of your own.
        assertEquals(mine, two.withMoodFeel(false).air())
        assertEquals(two, two.withMoodFeel(false).withMoodFeel(true))
        val mixed = two.copy(moodMix = mapOf(AmbientSound.FIRE to 20)).withMoodFeel(false)
        assertEquals(listOf(mine, null, mapOf(AmbientSound.FIRE to 20)), listOf(mixed.air(), mixed.moodOwn, mixed.moodMix))
        assertEquals(mine, decodeAir(encodeAir(mine)))
        for (bad in listOf(null, "", "WARM,99,3", "MOON,1,1", "WARM,1")) assertNull(decodeAir(bad))
    }

    @Test fun soundsAreAsLoudAtTheSameNumber() {
        assertEquals(AmbientSound.RAIN.gain(100) / 2, AmbientSound.RAIN.gain(50), 1e-6f)
        assertTrue("the quiet recording is lifted", AmbientSound.VINYL.gain(50) > 2 * AmbientSound.WAVES.gain(50))
        assertEquals(0f, AmbientSound.RAIN.gain(0), 0f)
    }

    @Test fun pausingZenKeepsTheTimeLeft() {
        val min = 60_000L
        var z = ZenState(on = true).play(0).timer(15, 0)
        assertEquals(15, z.minutesLeft(0))
        z = z.pause(5 * min)
        assertEquals(10, z.minutesLeft(500 * min))
        z = z.play(500 * min)
        assertEquals(10, z.minutesLeft(500 * min))
        assertEquals(0, z.leftAt(511 * min))
        assertEquals(30, z.pause(501 * min).timer(30, 502 * min).minutesLeft(600 * min))
        assertEquals(0, z.timer(0, 505 * min).leftAt(506 * min))
    }
}
