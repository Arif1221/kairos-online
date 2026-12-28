package com.skarif.kairos.ui.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.*
import com.skarif.kairos.lyrics.*
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
/** While the lyrics glide to another line, no line may blink out or be cut off at an edge between two frames. */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h560dp-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyricsGlideTest { @get:org.junit.Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val t = listOf("We walked until the lights went quiet", "And every window knew our names", "Paper lanterns", "Over the harbour, over the water, all the way to morning", "Carry me home", "Slow now, slow now", "The ferry leaves at seven and the city sleeps", "Hold on", "Count the bridges one by one", "Carry me home again", "We were never lost", "Only late")
    private val l = LrcParser.parse(t.mapIndexed { i, s -> "[00:%02d.00]%s".format(i * 4 + 1, s) }.joinToString("\n"), "t")
    private fun go(from: Long, to: Long) {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<PlayerApp>()
        for (x in listOf(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE, androidx.media3.session.MediaLibraryService.SERVICE_INTERFACE)) shadowOf(app).declareActionUnbindable(x)
        shadowOf(app).declareComponentUnbindable(android.content.ComponentName(app, com.skarif.kairos.playback.PlaybackService::class.java))
        val vm = MainViewModel(app); compose.mainClock.autoAdvance = false; val pos = androidx.compose.runtime.mutableLongStateOf(from)
        compose.setContent { PlayerTheme(Settings(), null) { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) { // the words are white, in the light theme too
             LyricsList(vm, l, 0L, P.colors.accent, position = pos) {} } } }
        repeat(30) { compose.mainClock.advanceTimeBy(100); shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(20) }
        fun ink(): Long {
            val b = compose.onRoot().captureToImage().asAndroidBitmap(); val px = IntArray(b.width * b.height)
            b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
            return px.sumOf { (it and 0xFF).toLong() }
        }
        pos.longValue = to
        compose.mainClock.advanceTimeByFrame()
        var last = ink(); var pace = 1.0 // a long line fading out for a short one loses a lot of ink, but evenly; a blink is a jump
        for (f in 2..30) {
            compose.mainClock.advanceTimeByFrame()
            val now = ink()
            org.junit.Assert.assertTrue("frame $f lost text: $last -> $now", now > last * (pace - 0.04))
            pace = minOf(1.0, now.toDouble() / last); last = now
        }
    }
    @org.junit.Test fun toTheNextLine() = go(13_500, 17_100); @org.junit.Test fun seekingBack() = go(25_500, 17_100)
}
