package com.skarif.kairos.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import com.skarif.kairos.data.Look
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.data.SceneMode
import com.skarif.kairos.ui.scenes.ScenePulse
import com.skarif.kairos.ui.scenes.makeScene
import com.skarif.kairos.ui.scenes.sceneOf
import com.skarif.kairos.ui.screens.isWordless
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScenesTest {
    @Test fun everySceneDrawsAtAnySizeAndKeepsGoing() {
        val p = ScenePulse()
        for (id in SceneId.entries) for ((w, h) in listOf(360 to 640, 900 to 300, 60 to 60)) for (accent in listOf(0xFFB03060.toInt(), 0xFF000000.toInt())) {
            val scene = makeScene(id, w.toFloat(), h.toFloat(), accent)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            repeat(40) { i ->
                p.kick = if (i % 10 == 0) 1.2f else 0f; p.level = 0.5f; p.bands.fill(0.6f)
                scene.draw(Canvas(b), 20f + i * 0.5f, 0.5f, p)
            }
            val seen = HashSet<Int>()
            for (y in 0 until h step 7) for (x in 0 until w step 7) seen += b.getPixel(x, y)
            assertTrue("$id $w x $h is one flat colour", seen.size > 5)
        }
    }

    @Test fun aSongKeepsItsSceneAndEverySceneComesUp() {
        assertEquals(sceneOf(42), sceneOf(42))
        assertEquals(SceneId.entries.toSet(), (-200L..200L).map(::sceneOf).toSet())
    }

    @Test fun theChoicesSurviveSaving() {
        val l = Look(scene = SceneId.FIRE, sceneNoLyrics = false, sceneMode = SceneMode.BEHIND)
        assertEquals(l, Look.fromJson(l.toJson()))
        assertEquals(null, Look.fromJson(Look().toJson()).scene)
    }

    @Test fun oneWordInstrumentalIsNotLyrics() {
        fun of(vararg t: String) = Lyrics(true, t.mapIndexed { i, s -> LyricLine(i * 1000L, s) }, Lyrics.SOURCE_ONLINE)
        assertTrue(isWordless(of("[Instrumental]")))
        assertTrue(isWordless(of("\u266a", "")))
        assertFalse(isWordless(of("Instrumental in his downfall")))
        assertFalse(isWordless(of("Hello", "world")))
    }
}
