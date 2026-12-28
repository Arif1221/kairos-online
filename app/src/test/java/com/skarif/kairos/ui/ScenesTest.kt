package com.skarif.kairos.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import com.skarif.kairos.data.Look
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.data.SceneKind
import com.skarif.kairos.ui.scenes.ScenePulse
import com.skarif.kairos.ui.scenes.makeScene
import com.skarif.kairos.ui.scenes.moodScene
import com.skarif.kairos.ui.scenes.ownColour
import com.skarif.kairos.ui.scenes.sceneOf
import com.skarif.kairos.ui.scenes.wallpaperOf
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

    @Test fun aSceneLosesDetailOnlyOnASlowChip() {
        fun ok(took: Long, since: Long, moved: Float) = com.skarif.kairos.ui.scenes.keepsUp(took, since, moved)
        assertTrue("quick", ok(9, 33, 0.033f))
        assertTrue("quick, though the page itself is slow", ok(9, 80, 0.08f))
        assertTrue("paused, the chip idles along", ok(43, 100, 0.035f))
        assertTrue("every other step is missed", !ok(40, 66, 0.066f))
        assertTrue("busy all the time", !ok(95, 100, 0.035f))
    }

    @Test fun theLightBlurKeepsColoursAndSoftensEdges() {
        val w = 9; val h = 7
        val flat = IntArray(w * h) { 0xFF20C0F0.toInt() }
        com.skarif.kairos.ui.components.lightBlur(flat, IntArray(w * h), w, h)
        assertTrue("a plain colour stays, to its edges", flat.all { it == 0xFF20C0F0.toInt() })
        val dot = IntArray(w * h) { 0xFF000000.toInt() }.also { it[3 * w + 4] = 0xFFFFFFFF.toInt() }
        com.skarif.kairos.ui.components.lightBlur(dot, IntArray(w * h), w, h)
        assertEquals(0xFF242424.toInt(), dot[3 * w + 4]) // 255 x 6/16 x 6/16
        val half = IntArray(w * h) { 0xFF000000.toInt() }.also { it[3 * w + 4] = 0xFFFFFFFF.toInt() }
        com.skarif.kairos.ui.components.lightBlur(half, IntArray(w * h), w, h, half = true)
        assertEquals("half as soft keeps more of it", 0xFF8F8F8F.toInt(), half[3 * w + 4]) // 255 x 12/16 x 12/16
        assertEquals("the same to every side", 1, listOf(3 * w + 3, 3 * w + 5, 2 * w + 4, 4 * w + 4).map { dot[it] }.toSet().size)
    }

    @Test fun aGifOfOnesOwnIsNeverPickedForASong() {
        for (song in 0L..200L) {
            assertTrue(sceneOf(song).kind != SceneKind.OWN)
            assertTrue(com.skarif.kairos.ui.scenes.wallpaperOf(song).kind != SceneKind.OWN)
        }
    }

    @Test fun thePaleOnesForTheLightThemeArePale() {
        for (id in SceneId.of(SceneKind.CRAYON)) {
            fun light(day: Boolean): Double {
                val b = Bitmap.createBitmap(180, 390, Bitmap.Config.ARGB_8888)
                makeScene(id, 180f, 390f, 0xFFB03060.toInt(), day, 0xFFE0A040.toInt()).draw(Canvas(b), 20f, 0f, ScenePulse())
                // For looking at them: a folder to put the pictures in.
                System.getenv("KAIROS_SCENE_PICTURES")?.let { java.io.File(it, "$id-${if (day) "day" else "night"}.png").outputStream().use { o -> b.compress(Bitmap.CompressFormat.PNG, 100, o) } }
                var sum = 0.0
                for (y in 0 until 390 step 5) for (x in 0 until 180 step 5) sum += android.graphics.Color.luminance(b.getPixel(x, y))
                return sum / (78 * 36)
            }
            assertTrue("$id by day is lighter", light(true) > light(false) + 0.1)
        }
    }

    @Test fun aSceneIsInTheTwoColoursOfTheAlbum() {
        val hsv = FloatArray(3)
        for ((name, main, second) in listOf(Triple("blue", 0xFF2C78C4.toInt(), 0xFFE0A040.toInt()), Triple("grey", 0xFF777777.toInt(), 0xFF777777.toInt())))
            for (id in SceneId.entries.filter { it.kind != SceneKind.LIVE && it.kind != SceneKind.STILL }) { // these need a graphics chip
                val b = Bitmap.createBitmap(180, 390, Bitmap.Config.ARGB_8888)
                makeScene(id, 180f, 390f, main, second = second).draw(Canvas(b), 20f, 0f, ScenePulse())
                System.getenv("KAIROS_SCENE_PICTURES")?.let { java.io.File(it, "$id-$name.png").outputStream().use { o -> b.compress(Bitmap.CompressFormat.PNG, 100, o) } }
                var strange = 0; var all = 0
                for (y in 0 until 390 step 3) for (x in 0 until 180 step 3) {
                    android.graphics.Color.colorToHSV(b.getPixel(x, y), hsv); all++
                    if (hsv[1] * hsv[2] < 0.25f) continue // no colour to speak of
                    // Greens to violets in a blue and gold picture that are neither, or any colour in a grey one.
                    if (name == "grey" || hsv[0] in 70f..175f || hsv[0] in 245f..345f) strange++
                }
                assertTrue("$id, $name: $strange of $all dots are not the album's", strange < all * 0.03)
            }
    }

    @Test fun zenScenesHaveTheirOwnColours() {
        val folder = System.getenv("KAIROS_SCENE_PICTURES")
        val seen = com.skarif.kairos.playback.MOODS.keys.filter { it != "Off" }.map { moodScene(it) }
        assertEquals("every mood has a picture of its own", seen.size, seen.toSet().size)
        for (id in seen) {
            val b = Bitmap.createBitmap(180, 390, Bitmap.Config.ARGB_8888)
            makeScene(id, 180f, 390f, ownColour(id)).draw(Canvas(b), 20f, 0f, ScenePulse())
            folder?.let { java.io.File(it, "$id-own.png").outputStream().use { o -> b.compress(Bitmap.CompressFormat.PNG, 100, o) } }
        }
    }

    @Test fun aSongKeepsItsSceneAndEverySceneComesUp() {
        assertEquals(sceneOf(42), sceneOf(42))
        assertEquals((SceneId.of(SceneKind.MUSIC) + SceneId.of(SceneKind.LIVE)).toSet(), (-500L..500L).map(::sceneOf).toSet())
        // Behind the app: never a music or pixel scene, they have no day.
        assertEquals(SceneId.entries.filter { it.kind == SceneKind.LIVE || it.kind == SceneKind.CRAYON }.toSet(), (-200L..200L).map(::wallpaperOf).toSet())
        assertTrue("what stands in by day stays", SceneId.entries.all { it.inDay() == it.inDay().inDay() })
    }

    @Test fun everyLiveSceneIsInTheApp() {
        fun there(name: String) = java.io.File("src/main/assets/scenes/$name").length() > 0
        for (id in SceneId.of(SceneKind.LIVE) + SceneId.of(SceneKind.STILL)) {
            val name = id.name.lowercase(); val scene = com.skarif.kairos.ui.scenes.LIVE.getValue(id)
            assertTrue("$name.glsl", there("$name.glsl"))
            if (scene.pictured(own = true)) assertTrue("$name.webp", there("$name.webp"))
            if (scene.pictured(own = true) && id.inDay() == id) assertTrue("$name-day.webp", there("$name-day.webp"))
        }
    }

    @Test fun theChoicesSurviveSaving() {
        val l = Look(scene = SceneId.FIRE, lyricsScene = true)
        assertEquals(l, Look.fromJson(l.toJson()))
        assertEquals(null, Look.fromJson(Look().toJson()).scene)
        // Saved by 0.9.4.30, which had three modes.
        assertTrue(Look.fromJson("""{"sceneMode":"BEHIND"}""").lyricsScene)
        assertFalse(Look.fromJson("""{"sceneMode":"LYRICS"}""").lyricsScene)
    }

    @Test fun oneWordInstrumentalIsNotLyrics() {
        fun of(vararg t: String) = Lyrics(true, t.mapIndexed { i, s -> LyricLine(i * 1000L, s) }, Lyrics.SOURCE_ONLINE)
        assertTrue(isWordless(of("[Instrumental]")))
        assertTrue(isWordless(of("\u266a", "")))
        assertFalse(isWordless(of("Instrumental in his downfall")))
        assertFalse(isWordless(of("Hello", "world")))
    }
}
