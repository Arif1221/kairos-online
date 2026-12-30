package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.OnTop
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.scenes.Scene
import com.skarif.kairos.ui.scenes.ScenePicture
import com.skarif.kairos.ui.scenes.ownColour
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.theme.T
import java.time.LocalDate
import kotlinx.coroutines.launch

internal class Novelty(val scene: SceneId, val title: String, val text: String, val kicker: String = "NEW IN KAIROS", /** Drawn over the scene. */ val over: (@Composable () -> Unit)? = null)

/** Only while it is still a new year: someone who updates in spring gets just the news. */
private val NEW_YEAR = Novelty(
    SceneId.LANTERNS, "Happy New Year",
    "Thank you for listening with Kairos. And sorry for so many updates in such a short time, we know it was a bother. May 2027 be full of good songs.", "WELCOME, 2027",
)
internal fun novelties(today: LocalDate) = if (today < LocalDate.of(2027, 2, 1)) listOf(NEW_YEAR) + NOVELTIES else NOVELTIES

/** For [com.skarif.kairos.data.NEWS]: change both together. */
private val NOVELTIES = listOf(
    Novelty(
        SceneId.EMBER, "Picked for you",
        "Home opens with a row of records you don't have yet, and each says which song of yours it goes with. Kairos learns as you listen, here and in what plays next: finish a song and more like it comes, skip one and it steps back, and there's always someone new. All of it stays on your phone.",
        over = { Sleeves() },
    ),
    Novelty(SceneId.GROVE, "Meet Zen", "The music rests and the world gets quiet: 22 places to look at, with real rain, birds, waves or a soft piano, and a ring of light to breathe with. It's the lotus on Home, and a widget for your home screen."),
    Novelty(
        SceneId.LIQUID, "Your PC and your phone, one Kairos",
        "Scan a code in Kairos on your Windows PC and this phone is its remote. Tap either one and the music goes there, at the same second. It's My devices in the menu. And a Listen together invite is a link now: your friend taps it and Kairos opens.",
        over = { Pair() },
    ),
    Novelty(SceneId.SILK, "Clear glass, moving colours", "The light theme is new: clear glass that the picture shines through. And 17 backgrounds move behind it, silk, smoke, northern lights, in each cover's colours. Or bring your own GIF. It's Background in the menu."),
    Novelty(SceneId.DEEP, "Video and lyrics, all of the screen", "Turn the phone and the video fills it: double-tap to skip, hold for double speed, swipe for brightness and volume. Lyrics have a bigger line, and a button that clears everything else away."),
    Novelty(SceneId.ROOM, "A mood beside the music", "Real rain, birds or a crackling fire under any song, which then sounds as if it played there: underwater, or on an old radio. Tap Moods on the player, or mix your own: tap a sound to add it, slide across it for its volume."),
    Novelty(SceneId.LIGHTS, "Calmer all over", "Plain words instead of rows of buttons, a smaller dock, and volume, speed, equalizer and sleep timer together under Sound on the player. Online songs no longer stutter or get skipped, loud ones no longer distort, and the phone stays cooler."),
)

/** Records out of a shelf, as at the top of Home. */
@Composable
private fun Sleeves() = Box(Modifier.size(234.dp, 132.dp)) {
    listOf(SceneId.OCEAN to 118.dp, SceneId.MEADOW to 84.dp).forEach { (scene, x) ->
        Box(Modifier.offset(x, 10.dp).graphicsLayer { rotationY = -38f; cameraDistance = 9f }.size(112.dp).clip(RoundedCornerShape(3.dp))) {
            ScenePicture(scene, day = false, own = true, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
        }
    }
    Canvas(Modifier.offset(54.dp, 5.dp).size(122.dp)) {
        drawCircle(Color(0xFF0E0E11))
        for (k in 5..9) drawCircle(Color.White.copy(alpha = 0.08f), size.minDimension / 2 * k / 10f, style = Stroke(1f))
        drawCircle(Color(0xFFE2714B), size.minDimension * 0.18f)
        drawCircle(Color(0xFF0E0E11), size.minDimension * 0.02f)
    }
    Box(Modifier.graphicsLayer { rotationY = 8f; rotationZ = -2f }.size(132.dp).clip(RoundedCornerShape(3.dp))) {
        ScenePicture(SceneId.GRAMOPHONE, day = false, own = true, Modifier.fillMaxSize())
    }
}

/** A PC and a phone with the same picture on. */
@Composable
private fun Pair() = Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
    listOf(true, false).forEach { pc ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DevicePic(big = pc, there = true, playing = pc) { ScenePicture(SceneId.GRAMOPHONE, day = false, own = true, Modifier.fillMaxSize()) }
        }
    }
}

@Composable
private fun Words(n: Novelty, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(n.kicker, style = T.kicker, color = P.colors.muted)
    Text(n.title, style = T.h1, color = P.colors.text)
    Text(n.text, style = T.body, color = P.colors.muted)
}

/** Once after an update that has something to show; never for someone new, who has just seen the app introduced. */
@Composable
fun WhatsNew(onZen: () -> Unit, onDone: () -> Unit) {
    val c = P.colors
    val news = remember { novelties(LocalDate.now()) }
    val pages = rememberPagerState { news.size }
    val scope = rememberCoroutineScope()
    val last = pages.currentPage == news.lastIndex
    Dialog(onDone, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        BoxWithConstraints(Modifier.padding(20.dp).widthIn(max = 420.dp)) {
            val room = maxHeight
            OnTop { Column(Modifier.fillMaxWidth().clip(Shapes.card).background(c.sheet.copy(alpha = 1f))) {
                Box {
                    HorizontalPager(pages, Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { i ->
                        val n = news[i]
                        Column {
                            Box(contentAlignment = Alignment.Center) {
                                Scene(n.scene, playing = false, speed = 1f, Modifier.fillMaxWidth().height((room * 0.42f).coerceIn(120.dp, 300.dp)), idle = i == pages.settledPage, colour = ownColour(n.scene))
                                n.over?.invoke()
                            }
                            Box(Modifier.heightIn(max = (room * 0.4f).coerceAtLeast(150.dp)).verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 20.dp)) {
                                // Every page is as tall as the longest one, or the card and its button jump from page to page.
                                news.forEach { if (it !== n) Words(it, Modifier.alpha(0f).clearAndSetSemantics { }) }
                                Words(n)
                            }
                        }
                    }
                    CircleButton(Ic.Close, "Close", onDone, Modifier.align(Alignment.TopEnd).padding(10.dp), size = 48.dp, container = Color.Black.copy(alpha = 0.35f), content = Color.White)
                }
                Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f).semantics { contentDescription = "${pages.currentPage + 1} of ${news.size}" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        news.indices.forEach { Box(Modifier.size(7.dp).clip(CircleShape).background(if (it == pages.currentPage) c.text else c.line)) }
                    }
                    if (last) Pill("Try Zen", onZen, icon = Ic.Zen)
                    Pill(if (last) "Done" else "Next", { if (last) onDone() else scope.launch { pages.animateScrollToPage(pages.currentPage + 1) } }, accent = true)
                }
            } }
        }
    }
}
