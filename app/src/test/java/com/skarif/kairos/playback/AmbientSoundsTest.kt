package com.skarif.kairos.playback

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientSoundsTest {
    /** Each sound's length and loudness, and that its end runs on into its start. */
    @Test fun everySoundIsALoopAtItsLevel() {
        val made = mapOf(
            AmbientSound.RAIN to (30 to 0.09), AmbientSound.THUNDER to (56 to 0.078), AmbientSound.WAVES to (52 to 0.115), AmbientSound.WIND to (36 to 0.1),
            AmbientSound.FIRE to (32 to 0.055), AmbientSound.NIGHT to (32 to 0.032), AmbientSound.TRAIN to (24 to 0.08), AmbientSound.VINYL to (18 to 0.03),
            AmbientSound.HUM to (24 to 0.115), AmbientSound.FOREST to (32 to 0.085), AmbientSound.STORM to (56 to 0.105), AmbientSound.STREAM to (32 to 0.07),
        )
        for (id in AmbientSound.entries) {
            val (secs, level) = made.getValue(id)
            val sides = makeSound(id)
            for (x in sides) {
                assertEquals("$id", secs * AMBIENT_RATE, x.size)
                assertTrue("$id has only numbers", x.all { it.isFinite() && abs(it) <= 1f })
                val steps = (1 until x.size).maxOf { abs(x[it] - x[it - 1]) }
                assertTrue("$id clicks where it starts over", abs(x[0] - x.last()) <= steps)
            }
            val loud = sqrt(sides.sumOf { x -> x.sumOf { it.toDouble() * it } } / (2 * sides[0].size))
            assertEquals("$id", level, loud, level * 0.2)
            // Only on the builder's machine: the desktop app's own sounds, to compare with.
            System.getenv("KAIROS_DESKTOP_SOUNDS")?.let { dir ->
                val b = ByteBuffer.wrap(File(dir, "${id.name.lowercase()}.f32").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                val off = sides.indices.maxOf { s -> sides[s].indices.maxOf { abs(sides[s][it] - b.get(s * sides[s].size + it)) } }
                assertTrue("$id is $off off", off < 1e-3)
            }
        }
    }

    @Test fun mixesSurviveSavingAndDropWhatIsUnknown() {
        for (m in MOODS.values) assertEquals(m.mix, decodeMix(encodeMix(m.mix)))
        assertEquals(mapOf(AmbientSound.RAIN to 100), decodeMix("RAIN:900,FROGS:20,WIND:0,FIRE:-4,STORM,,WAVES:x"))
        assertEquals("Study", moodName(SongTone.LOFI, mapOf(AmbientSound.HUM to 35, AmbientSound.RAIN to 40)))
        assertNull(moodName(SongTone.NORMAL, mapOf(AmbientSound.HUM to 35)))
    }

    @Test fun soundsGoDownForAQuietSongOnly() {
        assertEquals(1.0, under(0.2), 1e-6)
        assertTrue(under(0.001) in 0.19..0.5)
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
