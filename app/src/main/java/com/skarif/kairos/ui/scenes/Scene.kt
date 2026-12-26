package com.skarif.kairos.ui.scenes

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.data.SceneMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.material3.ripple
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.Look
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.data.SceneKind
import com.skarif.kairos.playback.AudioLevels
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.BEAT_NANOS
import com.skarif.kairos.ui.components.SCENE_STEP_NANOS
import com.skarif.kairos.ui.components.sceneInks
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Shows where a scene hasn't been painted yet. */
private val NIGHT = Color(0xFF0B0A10)
/** Dots in one frame; past that a scene is made a little smaller and stretched. */
private const val MOST = 1.1e6f
private const val FADE_S = 0.9f
private const val SETTLE_MS = 90L
/** How fast a scene goes on while the music is paused. */
internal const val IDLE_PACE = 0.35f

/** The clock, the feel of the music and the pictures of one [Scene]. Used by one thread at a time. */
internal class SceneRun {
    class Made(val frame: SceneFrame, val w: Float, val h: Float)

    var made: Made? = null
    /** The scene before this one, standing still while the new one melts in over it. */
    var old: Made? = null
    var fade = 1f
    private var t = 20f
    private var step = 0f
    var pace = 0f
    private val pulse = ScenePulse()
    private val raw = FloatArray(AudioLevels.BANDS)

    fun show(next: Made) { old = made; made = next; fade = 0f }

    /** Nothing moves and nothing melts in: no frames are needed until something changes. */
    val resting get() = pace < 0.01f && fade >= 1f

    fun advance(dt: Float, going: Boolean, speed: Float, idle: Float = 0f) {
        pace += ((if (going) 1f else idle) - pace) * (1 - exp(-dt / 0.35f))
        step += dt * pace * speed
        if (fade < 1f) { fade = (fade + dt / FADE_S).coerceAtMost(1f); if (fade == 1f) old = null }
        listen(dt, going)
    }

    /** Follows the music softly: a scene sways, it doesn't twitch. With no readable sound it keeps a quiet beat of its own. */
    private fun listen(dt: Float, going: Boolean) {
        val live = going && AudioLevels.readBands(raw)
        fun near(now: Float, goal: Float, slow: Float) = now + (goal - now) * (1 - exp(-dt / slow))
        val since = t % BEAT
        var sum = 0f
        for (i in pulse.bands.indices) {
            val goal = when {
                live -> { val a = i * raw.size / pulse.bands.size; val b = (i + 1) * raw.size / pulse.bands.size; var n = 0f; for (k in a until b) n += raw[k]; n / (b - a) }
                going -> 0.3f + 0.25f * sin(t * (2.1f + (i * 7) % 5) + i * 1.9f) * exp(-since * 2)
                else -> 0f
            }
            pulse.bands[i] = near(pulse.bands[i], goal, 0.14f)
            sum += goal
        }
        pulse.level = near(pulse.level, sum / pulse.bands.size, 0.28f)
        val kick = if (live) AudioLevels.kick() else if (going) exp(-since / 0.17f) * 0.5f else 0f
        pulse.kick = near(pulse.kick, kick * 1.7f, 0.085f).coerceIn(0f, 1.2f)
    }

    fun draw(g: android.graphics.Canvas, w: Float, h: Float) {
        val now = made ?: return
        // The step is used once: a redraw for another reason moves nothing.
        val dt = step; step = 0f; t += dt
        // Made for this size, or (while the page is still changing size) stretched to cover it.
        fun one(m: Made, dt: Float) {
            val k = maxOf(w / m.w, h / m.h)
            g.save(); g.translate((w - m.w * k) / 2, (h - m.h * k) / 2); g.scale(k, k); m.frame.draw(g, t, dt, pulse); g.restore()
        }
        old?.let { one(it, 0f) }
        if (fade < 1f) {
            g.saveLayerAlpha(null, (fade * 255).toInt())
            one(now, dt)
            g.restore()
        } else one(now, dt)
    }

    private companion object { const val BEAT = 60f / 96f }
}

/** What is seen of a scene until it is painted. [dim]: under words it will be darker. */
private class StillPicture(id: SceneId, dim: Boolean) {
    private val b = pictureOf(id)
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { if (dim) colorFilter = android.graphics.LightingColorFilter(0x999999, 0) }
    val made = SceneRun.Made({ g, _, _, _ -> g.drawBitmap(b, 0f, 0f, paint) }, b.width.toFloat(), b.height.toFloat())
}

/**
 * A drawn scene that moves with the music, in the colours of the cover. While the music is paused it goes on slowly; in battery saver it
 * is a still picture that asks for no frames at all, and in Zen, where it is what one came for, it goes slowly. Soft ([blur], 0 to 1) under words and buttons; only Zen shows it sharp. With [idle] (nothing to play) it goes on by itself.
 */
@Composable
fun Scene(id: SceneId, playing: Boolean, speed: Float, modifier: Modifier = Modifier, idle: Boolean = false, visible: Boolean = true, /** Instead of the cover's. */ colour: Int? = null, blur: Float = Look.DEFAULT_SCENE_BLUR) {
    val inks: Pair<Int, Int?> = if (colour != null) colour to null else sceneInks()
    val run = remember { SceneRun() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var made by remember { mutableIntStateOf(0) }
    val tick = remember { mutableIntStateOf(0) }
    val gif = if (id.kind == SceneKind.OWN) OwnGifs.version else 0
    LaunchedEffect(id, size, inks, gif) {
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        if (run.made == null && LIVE[id]?.pictured(own = colour != null) == true) withContext(Painting) { runCatching { StillPicture(id, dim = colour == null) }.getOrNull() }?.let { run.show(it.made); run.fade = 1f; made++ }
        else if (run.made != null) delay(SETTLE_MS) // a panel sliding or a quick run of arrows: paint once, for where it ends
        val scale = sqrt(size.width.toFloat() * size.height / MOST).coerceAtLeast(1f)
        val w = size.width / scale; val h = size.height / scale
        val frame = withContext(Painting) { makeScene(id, w, h, inks.first, second = inks.second) }
        run.show(SceneRun.Made(frame, w, h))
        made++
    }
    val saver = com.skarif.kairos.ui.components.rememberBatterySaver()
    val going = (playing || idle) && visible && !saver
    val slow = if (saver && !idle || speed <= 0f) 0f else IDLE_PACE
    val soften = blur >= 0.025f
    DisposableEffect(going && playing) {
        val on = going && playing
        if (on) AudioLevels.acquire()
        onDispose { if (on) AudioLevels.release() }
    }
    LaunchedEffect(going, made, speed, visible, soften, slow) {
        if (made == 0 || !visible) return@LaunchedEffect
        // As often as its picture changes, and smoothly while one melts into the next.
        val step = when (id.kind) { SceneKind.MUSIC -> if (soften) BEAT_NANOS else SCENE_STEP_NANOS; SceneKind.PIXEL -> 2 * BEAT_NANOS; else -> BEAT_NANOS }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            @Suppress("NAME_SHADOWING") val step = if (going) step else maxOf(step, 3 * BEAT_NANOS) // slow, a third of the steps are as fine
            if (if (run.fade < 1f || step < BEAT_NANOS) now - last < SCENE_STEP_NANOS else now / step == last / step) continue
            run.advance(((now - last) / 1e9f).coerceAtMost(0.1f), going && speed > 0f, speed, slow)
            last = now
            tick.intValue++
            // Come to rest and nothing melting in: no more frames until something changes.
            if ((!going || speed <= 0f) && run.resting) { run.made?.frame?.rest(); break }
        }
    }
    // Blurred, a picture a third of the size looks the same and takes a ninth of the work.
    // On Android 9 to 11, which has no live blur, being stretched is what softens it.
    val small = if (soften) 3 else 1
    val soft = remember(size, blur) {
        val r = minOf(size.width, size.height) * 0.1f * blur / small
        if (soften && r > 0f) BlurEffect(r, r, TileMode.Clamp) else null
    }
    Canvas(
        modifier.background(NIGHT).onSizeChanged { size = it }
            .semantics { contentDescription = "${id.label}, moving with the music" }
            .clipToBounds()
            .layout { m, c ->
                val p = m.measure(Constraints.fixed((c.maxWidth + small - 1) / small, (c.maxHeight + small - 1) / small))
                layout(c.maxWidth, c.maxHeight) {
                    // Its own picture, so the light that is added stays inside it.
                    p.placeWithLayer(0, 0) {
                        compositingStrategy = CompositingStrategy.Offscreen; clip = true
                        transformOrigin = TransformOrigin(0f, 0f); scaleX = small.toFloat(); scaleY = small.toFloat()
                        renderEffect = soft
                    }
                }
            },
    ) {
        tick.intValue
        val w = this.size.width; val h = this.size.height
        drawIntoCanvas { run.draw(it.nativeCanvas, w, h) }
    }
}

/** Each song keeps its own scene. */
internal fun sceneOf(songId: Long): SceneId = keptBy(songId, SceneId.of(SceneKind.MUSIC) + SceneId.of(SceneKind.LIVE))

/** And its own wallpaper: one of those that move. */
internal fun wallpaperOf(songId: Long): SceneId = keptBy(songId, SceneId.of(SceneKind.LIVE) + SceneId.of(SceneKind.CRAYON))

private fun keptBy(songId: Long, from: List<SceneId>): SceneId {
    var n = 7
    for (ch in songId.toString()) n = n * 31 + ch.code
    return from[(n.toLong() and 0xFFFFFFFFL).mod(from.size)]
}

/** Which scene is showing, and the arrows that change it. */
class ScenePick(val id: SceneId, /** The song's own. */ val own: SceneId = id, /** Back to the song's own, after looking around with the arrows. */ val reset: () -> Unit = {}, val go: (Int) -> Unit)

/**
 * The scene picked in Settings, or this song's own. While each song has its own, the arrows look around without
 * changing the setting, and the next song starts with its own again; with one picked, they pick another.
 */
@Composable
fun rememberScenePick(songId: Long, look: Look, onPick: (SceneId) -> Unit): ScenePick {
    var other by remember(songId) { mutableStateOf<SceneId?>(null) }
    val own = sceneOf(songId)
    val id = look.scene ?: other ?: own
    return ScenePick(id, own, reset = { other = null }) { by ->
        val all = SceneId.entries.filter { it.kind in SceneKind.WITH_MUSIC }
        val next = all[(all.indexOf(id) + by).mod(all.size)]
        if (look.scene == null) other = next else onPick(next)
    }
}

/** What lies over a scene: [top] in the shade above, the arrows and the scene's name below. A tap hides or shows the lower part. */
@Composable
fun BoxScope.SceneOver(pick: ScenePick, full: Boolean, onFull: (() -> Unit)?, shade: Boolean = true, top: @Composable () -> Unit = {}) {
    var shown by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(shown, pick.id) { if (shown) { delay(5_000); shown = false } }
    Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null, onClickLabel = if (shown) "Hide the scene's buttons" else "Show the scene's buttons") { shown = !shown })
    Column(
        Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .then(if (shade) Modifier.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent))) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { top() }
    AnimatedVisibility(shown, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(200)), exit = fadeOut(tween(300))) {
        Row(
            Modifier.fillMaxWidth()
                .then(if (shade) Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))) else Modifier)
                .padding(start = 8.dp, end = 8.dp, top = 36.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onFull != null) Spacer(Modifier.size(48.dp)) // keeps the name in the middle
            CircleButton(Ic.Back, "Previous scene", { shown = true; pick.go(-1) }, size = 48.dp, container = Color.Transparent, content = Color.White)
            Text(
                pick.id.label, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = T.label, color = Color.White,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            CircleButton(Ic.Chevron, "Next scene", { shown = true; pick.go(1) }, size = 48.dp, container = Color.Transparent, content = Color.White)
            if (onFull != null) CircleButton(
                if (full) Ic.FitFrame else Ic.FillFrame, if (full) "Back to the small scene" else "Full page", onFull,
                size = 48.dp, container = Color.Transparent, content = Color.White,
            )
        }
    }
}

/**
 * The picture button's menu: words, picture or both, and which picture. [modes] is false where a song has no words,
 * because then only the scene can be chosen. [clear]: it lies on the scene itself, so it is dark glass over it.
 */
@Composable
fun SceneMenu(look: Look, pick: ScenePick, modes: Boolean, clear: Boolean, onMode: (SceneMode) -> Unit, onScene: (SceneId?) -> Unit, onBlur: (Float) -> Unit, modifier: Modifier = Modifier) {
    val c = P.colors
    Column(
        modifier.fillMaxWidth().clip(Shapes.card).background(if (clear) Color.Black.copy(alpha = 0.5f) else c.sheet.copy(alpha = 1f))
            .then(if (clear) Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), Shapes.card) else Modifier)
            .clickable(interactionSource = null, indication = null) {} // a tap between the buttons doesn't close it
            .animateContentSize().padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (modes) Segmented(SceneMode.entries.map { it.label }, look.sceneMode.ordinal, { onMode(SceneMode.entries[it]) }, Modifier.padding(horizontal = 14.dp))
        if (!modes || look.sceneMode != SceneMode.LYRICS) ScenePicker(SceneKind.WITH_MUSIC, look.scene, SceneId.OWN_LYRICS, bySong = pick.own, side = 14.dp, strip = true, onPick = onScene)
        if (!modes || look.sceneMode != SceneMode.LYRICS) Column(Modifier.padding(horizontal = 14.dp)) { com.skarif.kairos.ui.screens.BlurSlider("Scene blur", look.sceneBlur, onBlur) }
    }
}

/** Now playing with nothing in it: a scene that goes on by itself, and one button to start some music. */
@Composable
fun NothingPlayingScreen(vm: MainViewModel, onBack: () -> Unit, onPlay: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val song by vm.currentSong.collectAsStateWithLifecycle()
    // Music started: this page has done its job.
    LaunchedEffect(song != null) { if (song != null) onBack() }
    // Another scene each day, so it isn't always the same empty page.
    val pick = rememberScenePick(remember { System.currentTimeMillis() / 86_400_000L }, s.look) { id -> vm.updateSettings { it.copy(look = it.look.copy(scene = id)) } }
    Box(Modifier.fillMaxSize().background(NIGHT)) {
        Scene(pick.id, playing = false, speed = s.seekMotion.speed, Modifier.fillMaxSize(), idle = true, blur = s.look.sceneBlur)
        // Shaded right to the edges, under the phone's own bars too.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.4f to Color.Transparent, 0.8f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SceneOver(pick, full = true, onFull = null, shade = false) {
                Spacer(Modifier.size(56.dp))
                Text("Nothing is playing", style = T.h1, color = Color.White, textAlign = TextAlign.Center)
                Text("Watch for a while, or start something.", style = T.body, color = Color.White.copy(alpha = 0.84f), textAlign = TextAlign.Center)
                Pill("Play something for me", onPlay, icon = Ic.Play, accent = true)
            }
            CircleButton(Ic.Back, "Back", onBack, Modifier.padding(12.dp), size = 48.dp, container = Color.White.copy(alpha = 0.18f), content = Color.White)
        }
    }
}
