package com.skarif.kairos.ui.components

import androidx.compose.ui.graphics.Path
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.skarif.kairos.ui.motion.PlayerMotion
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.exp
import com.skarif.kairos.playback.AudioLevels
import kotlin.math.sin
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.DEFAULT_BACKGROUND_GLOW
import com.skarif.kairos.ui.theme.P
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import java.io.File
import kotlin.math.abs

/*
 * The app's background: theme colour, the album cover heavily blurred, a wash, and a dot grid.
 *
 * Every page draws its own copy, so pages are opaque and can slide over each other the iOS way.
 * That is only cheap because nothing here is blurred live: the cover is shrunk to 64 px,
 * box-blurred and colour-boosted once per song on a background thread, then drawn stretched
 * (three slowly turning, overlapping textured squares, see [LiquidLayers]). The dots are one tiny tile repeated by a shader. No
 * RenderEffect, no Crossfade, no per-frame colour filter, the same on every Android version.
 *
 * Colour: the glows come from the cover's two most vivid, distinct hues (see [coverTints]), not
 * from an average, which turns a multi-coloured cover brown. With no cover (nothing playing, or a
 * song with no art) the page isn't left flat grey: soft glows in the theme's accent colour take over.
 *
 * The motion clock ticks at about 30 fps while music plays and about 15 fps when it doesn't, not at the
 * display's rate: the motion is slow (full turns take 32 to 60 s, and the idle drift is a tenth of that),
 * so 120 redraws a second of a full-screen, multi-layer backdrop bought nothing visible and cost a lot of GPU time.
 *
 * Changing songs crossfades by drawing the old cover at full strength and fading the new one in on top
 * (fading both at once lets the page colour show through halfway). A change that arrives mid-fade keeps
 * what is on screen and fades the newest cover in from there.
 */

/** How strongly the Gradient background shows the song's colours (1 = full). */
private const val GRADIENT_STRENGTH = 0.75f

/** The current and previous blurred covers, shared by every page and the player. */
@Stable
class BackdropState {
    var current by mutableStateOf<ImageBitmap?>(null)
        internal set
    var previous by mutableStateOf<ImageBitmap?>(null)
        internal set
    /** 0 → 1 while the new cover fades in over the old one. Read only while drawing. */
    internal val fade = Animatable(1f)
    /**
     * Opacity [previous] is drawn at under the new cover. 1 normally; less when a song change arrived
     * while the last fade was still running (the half-faded cover keeps exactly the opacity it had,
     * so quick skipping never pops). Read only while drawing.
     */
    internal var previousBase by mutableFloatStateOf(1f)
    /** The cover under [previous] after such an interrupted fade, drawn at full opacity. Read only while drawing. */
    internal var older by mutableStateOf<ImageBitmap?>(null)
    var enabled by mutableStateOf(true)
        internal set
    /** What [current] holds and how it is drawn. Changes together with [current], never alone. */
    var mode by mutableStateOf(BackgroundMode.BLUR)
        internal set
    /** Settings > Background glow, 0..1. Read only while drawing. */
    var glow by mutableFloatStateOf(DEFAULT_BACKGROUND_GLOW)
        internal set
    /** Two vivid colours taken from the current and previous cover; drawn as soft drifting glows. */
    var tints by mutableStateOf<CoverTints?>(null)
        internal set
    var previousTints by mutableStateOf<CoverTints?>(null)
        internal set
    /** Average brightness of the current cover, 0 (black) to 1 (white). Frosted bars use it to pick their tint. */
    var luma by mutableFloatStateOf(0.5f)
        internal set
    /**
     * Seconds of "living" motion: runs at full speed while music plays and at IDLE_SPEED when it
     * doesn't, so the cover keeps a slow drift on pause. Read only while drawing.
     */
    internal var phase by mutableFloatStateOf(0f)

    /** How fast the motion clock runs, 0..1. Eases up on play and down on pause or scroll, never jumps. Plain field. */
    internal var speed = 0f

    /** Bass pulse 0..1 for the Reactive glow. Read only while drawing. */
    internal var pulse by mutableFloatStateOf(0f)

    /** When something in the app last scrolled (System.nanoTime). Plain field: nothing recomposes for it. */
    @Volatile internal var lastScrollNanos: Long = 0L

    /**
     * Put this on the app root with Modifier.nestedScroll: every list below reports its drags and
     * flings through it, and the living motion pauses meanwhile so scrolling gets the whole GPU.
     * It consumes nothing.
     */
    internal val scrollWatch = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            lastScrollNanos = System.nanoTime()
            return Offset.Zero
        }
        override suspend fun onPreFling(available: Velocity): Velocity {
            lastScrollNanos = System.nanoTime()
            return Velocity.Zero
        }
    }
}

// How much of the theme's veil is drawn over the living cover (was 0.88 / 0.42 / 0.52 / 0.86 / 0.72).
// Lower = more cover colour shows through; raise VEIL_MID if text over a very bright cover gets hard to read.
private const val VEIL_EDGE = 0.58f
private const val VEIL_MID = 0.20f
private const val VEIL_MID_PURE = 0.30f
private const val VEIL_LIGHT = 0.28f

/**
 * Blur look only. The cover is shrunk to BLUR_SIDE px and box-blurred twice with this radius, so the
 * drifting layers read as soft clouds, not as pixel blocks. Raise BLUR_RADIUS for softer, lower for more detail.
 */
private const val BLUR_SIDE = 64
private const val BLUR_RADIUS = 4

/** Hues within this many degrees of one of the glow colours (up to three) keep their full colour... */
private const val HUE_KEEP_DEG = 30f
/** ...and beyond HUE_DROP_DEG they are muted to HUE_FLOOR of their saturation. In between it fades smoothly (no seams). */
private const val HUE_DROP_DEG = 75f
private const val HUE_FLOOR = 0.35f

/** Seconds for the drift to reach (about 63% of) full speed on play, and to coast to a stop on pause or scroll. */
private const val SPEED_UP_S = 0.45f
private const val SPEED_DOWN_S = 0.60f

/**
 * Share of full speed the drift keeps while nothing is playing, and while a list is scrolling (the lower of the two applies).
 * Before, both were 0: the page froze on pause and on every scroll, so Home and Library looked dead. 0f brings the old behaviour back.
 */
private const val IDLE_SPEED = 0.12f
private const val SCROLL_SPEED = 0.30f

/** Reactive glow: quick to rise with a beat, slow to fall, and how much a full beat adds to the glow's strength. */
private const val PULSE_ATTACK_S = 0.05f
private const val PULSE_RELEASE_S = 0.30f
private const val PULSE_GAIN = 0.5f

/** The backdrop's motion clock steps at most this often (see [rememberBackdrop]). */
private const val MOTION_STEP_NANOS = 28_000_000L

/** The same while nothing is playing: the idle drift is slow enough that half the redraws look identical. */
private const val IDLE_STEP_NANOS = 60_000_000L

/** The motion stays paused this long after the last scroll movement. */
private const val SCROLL_IDLE_NANOS = 250_000_000L

val LocalBackdrop = staticCompositionLocalOf { BackdropState() }

/** The decoded custom background picture, kept while its file and version stay the same. */
private class DecodedPicture {
    private var key: Pair<String, Int>? = null
    private var bitmap: Bitmap? = null

    /** Used from the main thread (clear) and background threads (load), so both take the lock. */
    @Synchronized
    fun load(file: File, version: Int): Bitmap? {
        val k = file.path to version
        if (key != k) {
            bitmap = BitmapFactory.decodeFile(file.path)
            key = k
        }
        return bitmap
    }

    @Synchronized
    fun clear() { key = null; bitmap = null }
}

/** Keeps [BackdropState] in step with the playing song's artwork. Call once, at the app root. */
@Composable
fun rememberBackdrop(
    art: Bitmap?, enabled: Boolean, playing: Boolean = false, glow: Float = DEFAULT_BACKGROUND_GLOW,
    mode: BackgroundMode = BackgroundMode.BLUR,
    /** The saved background picture for [BackgroundMode.IMAGE]; [imageVersion] changes when it is replaced. */
    imageFile: File? = null, imageVersion: Int = 0,
    /** Pulse the glow with the bass (needs live audio; see [AudioLevels]). */
    reactive: Boolean = false,
): BackdropState {
    val state = remember { BackdropState() }
    val pictureCache = remember { DecodedPicture() }
    if (mode != BackgroundMode.IMAGE) pictureCache.clear() // don't hold it for other looks
    state.enabled = enabled
    state.glow = glow.coerceIn(0f, 1f)
    val dark = P.colors.dark
    // The living background: ticks at about 30 fps while music plays (15 when paused), and the frame
    // clock stops when the app isn't visible, so this costs nothing in the background.
    LaunchedEffect(playing, enabled, art, mode, reactive) {
        // Only Blur and Aurora drift; the others are still, so they cost no frames at all.
        if (!enabled || (mode != BackgroundMode.BLUR && mode != BackgroundMode.AURORA)) { state.speed = 0f; state.pulse = 0f; return@LaunchedEffect }
        // Paused, and already at rest: nothing to animate.
        if (!playing && IDLE_SPEED == 0f && state.speed == 0f && state.pulse == 0f) return@LaunchedEffect
        val live = reactive && playing
        if (live) AudioLevels.acquire()
        try {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                // Write the clock only every ~30 ms (30 fps on 60/90/120 Hz screens): each write
                // redraws every visible backdrop. Time still advances by what really elapsed.
                if (now - last < (if (playing) MOTION_STEP_NANOS else IDLE_STEP_NANOS)) continue
                val dt = (now - last) / 1e9f
                last = now
                // Scrolling or paused: the drift coasts to a stop instead of freezing in one frame, and
                // eases back up afterwards, so it neither jumps nor stutters.
                val scrolling = now - state.lastScrollNanos < SCROLL_IDLE_NANOS
                val base = if (playing) 1f else IDLE_SPEED
                val target = if (scrolling) minOf(base, SCROLL_SPEED) else base
                state.speed += (target - state.speed) * (1f - exp(-dt / (if (target > state.speed) SPEED_UP_S else SPEED_DOWN_S)))
                if (target == 0f && state.speed < 0.002f) state.speed = 0f
                state.phase += dt * state.speed
                // The bass pulse: follows the beat when there is live audio, fades to nothing otherwise.
                val beat = if (live) AudioLevels.beat() else -1f
                val want = if (beat > 0f) beat else 0f
                state.pulse += (want - state.pulse) * (1f - exp(-dt / (if (want > state.pulse) PULSE_ATTACK_S else PULSE_RELEASE_S)))
                if (want == 0f && state.pulse < 0.002f) state.pulse = 0f
                if (!playing && IDLE_SPEED == 0f && state.speed == 0f && state.pulse == 0f) break
            }
        } finally {
            if (live) AudioLevels.release()
        }
    }
    LaunchedEffect(art, enabled, dark, mode, imageFile, imageVersion) {
        // Tints are read from the plain blur; the colour boost is then baked into the bitmap once,
        // so drawing never runs a saturation filter over a full-screen texture again.
        val built = if (!enabled || (art == null && mode != BackgroundMode.IMAGE && mode != BackgroundMode.SOLID)) null else withContext(Dispatchers.Default) {
            // Light theme: lift the cover's brightness (keeping hue and saturation), so a dark cover
            // becomes a bright pastel instead of a muddy grey-purple under the pale veil.
            // Dark theme, the mirror image: a bright cover is brought down to a deep, rich tone (no neon),
            // so both themes read as the same soft, tinted page.
            fun tone(img: ImageBitmap) = if (dark) dimmed(img, DARK_CEILING, DARK_FLOOR) else lifted(img, LIGHT_FLOOR)
            fun blurred(src: Bitmap, shownAs: BackgroundMode): Built {
                // Two blurs on purpose: the lightly blurred one is only for picking the glow colours (it
                // keeps small vivid accents); the heavily blurred one is what drifts across the screen.
                val tiny = blurredTiny(src)
                val tints = coverTints(tiny)
                val shown = tone(blurredTiny(src, side = BLUR_SIDE, radius = BLUR_RADIUS))
                // Keep only the cover's two main hues vivid, so a many-coloured cover doesn't become a rainbow.
                return Built(saturated(limitHues(shown, tints), 1.25f), tints, lumaOf(shown), shownAs)
            }
            when (mode) {
                BackgroundMode.IMAGE -> {
                    // The picture doesn't change with the song, so decode it once per file and version.
                    val pic = imageFile?.takeIf { it.exists() }?.let { f -> pictureCache.load(f, imageVersion) }
                    if (pic != null) {
                        val shown = tone(pic.asImageBitmap())
                        val tiny = blurredTiny(pic)
                        Built(shown, coverTints(tiny), lumaOf(shown), BackgroundMode.IMAGE)
                    } else art?.let { blurred(it, BackgroundMode.BLUR) } // no picture (yet, or the file is gone): the usual look
                }
                // No picture to prepare: the page is the plain theme colour.
                BackgroundMode.SOLID -> Built(ImageBitmap(1, 1), ambientTints(Color.Gray), 0.5f, BackgroundMode.SOLID)
                // Only the cover's colours are read; the soft blobs are drawn live (see drawAurora).
                BackgroundMode.AURORA -> {
                    val tiny = blurredTiny(art!!)
                    Built(ImageBitmap(1, 1), coverTints(tiny), lumaOf(tiny), BackgroundMode.AURORA)
                }
                BackgroundMode.ARTWORK -> {
                    // The cover itself, recognisable: enough pixels to fill a screen without looking blurred
                    // (192 px was blown up into a smear), and a gentler lift in the light theme, so it isn't
                    // washed into the same pale tint as the other looks.
                    val soft = if (dark) dimmed(blurredTiny(art!!, side = 420, radius = 1), DARK_CEILING, DARK_FLOOR)
                    else lifted(blurredTiny(art!!, side = 420, radius = 1), ARTWORK_LIGHT_FLOOR)
                    Built(saturated(soft, 1.1f), coverTints(blurredTiny(art)), lumaOf(soft), BackgroundMode.ARTWORK)
                }
                else -> blurred(art!!, mode)
            }
        }
        val next = built?.image
        if (next === state.current && (built == null || built.mode == state.mode)) {
            // Nothing new to show, but an earlier fade this run cut short must still finish, not stay half-done.
            if (state.fade.value < 1f) {
                state.fade.animateTo(1f, tween(300, easing = LinearEasing))
                state.previous = null; state.previousTints = null; state.older = null; state.previousBase = 1f
            }
            return@LaunchedEffect
        }
        // A change that arrives mid-fade: what is on screen is the old cover under the half-visible
        // current one. Keep exactly that (old at full, current at the opacity it had) and fade the new
        // cover in from nothing, so quick skipping doesn't pop.
        // The crossfade draws two or three full-screen pictures for 0.6 s, and the new one's first
        // draw uploads it to the GPU: wait until the cover has finished sliding / the player has
        // finished opening, so the two don't share frames.
        if (state.current != null) snapshotFlow { PlayerMotion.animating }.first { !it }
        val interrupted = state.fade.value < 1f
        state.older = if (interrupted) state.previous else null
        state.previousBase = if (interrupted) state.fade.value else 1f
        state.previous = state.current
        state.previousTints = state.tints
        state.current = next
        state.mode = built?.mode ?: mode
        state.tints = built?.tints
        state.luma = built?.luma ?: 0.5f
        state.fade.snapTo(0f)
        state.fade.animateTo(1f, tween(600, easing = LinearEasing))
        state.previous = null
        state.previousTints = null
        state.older = null
        state.previousBase = 1f
    }
    return state
}

/**
 * A page's background. Opaque; costs about as much as drawing one image. The backdrop sits in its
 * own layer under the content, so the living motion redraws that one image, never the page.
 */
@Composable
fun ScreenBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val source = rememberGraphicsLayer()
    val frost = rememberGraphicsLayer()
    val glass = remember(source, frost) { GlassState(source, frost) }
    Box(modifier.fillMaxSize()) {
        // Offscreen: the backdrop is rendered into its own texture and only re-rendered when it
        // changes (motion tick, new cover). Without it Android re-executes all of its full-screen
        // draws on every frame of anything on top, such as a scrolling list, even while it is still.
        Box(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.backdrop())
        CompositionLocalProvider(LocalGlass provides glass) {
            // The page is recorded into a layer only while the small title bar is showing (it is the
            // only thing that reads it). While hidden the page draws straight, as before the glass bar.
            Box(
                Modifier.matchParentSize().drawWithContent {
                    if (glass.title != null && glass.showBar) {
                        source.record { this@drawWithContent.drawContent() }
                        drawLayer(source)
                    } else drawContent()
                },
                content = content,
            )
            if (glass.title != null) GlassTitleBar(glass)
        }
    }
}

/** Draws the backdrop behind this element. [alpha] is read while drawing. */
@Composable
fun Modifier.backdrop(alpha: () -> Float = { 1f }): Modifier {
    val c = P.colors
    val state = LocalBackdrop.current
    return drawWithCache {
        val step = 20.dp.toPx().toInt().coerceAtLeast(4)
        // Light dots on dark, grey on light: the old grey dots read as noise on a dark page.
        val tile = dotTile(step, 1.1.dp.toPx(), c.dots)
        val dots = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        // (The saturation boost that keeps the cover colours vivid under the theme wash is baked
        // into the cover bitmap, see rememberBackdrop.)
        // Pure black is the theme with the darkest wash; keep enough contrast while letting colour waves show.
        val pure = c.bg == Color.Black
        // With no cover to take colour from, the theme accent tints the page instead (not on pure black, whose point is no light).
        val ambient = ambientTints(c.accent)
        onDrawBehind {
            val a = alpha().coerceIn(0f, 1f)
            if (a <= 0f) return@onDrawBehind
            drawRect(c.bg, alpha = a)
            val cur = state.current
            val hasCover = cur != null || state.previous != null
            if (state.enabled && state.mode != BackgroundMode.SOLID && (hasCover || !pure)) {
                val f = state.fade.value
                val t = state.phase
                if (hasCover) {
                    when (state.mode) {
                        // Still looks: the cover (or the chosen picture) as it is, or just its colours as a gradient.
                        // The old look stays at full strength and the new one fades in on top: fading both
                        // at once would let the page colour show through halfway.
                        BackgroundMode.ARTWORK, BackgroundMode.IMAGE -> {
                            state.older?.let { drawStill(it, a) }
                            state.previous?.let { drawStill(it, a * state.previousBase) }
                            cur?.let { drawStill(it, a * f) }
                        }
                        BackgroundMode.GRADIENT -> {
                            // Toned down: the song's colours at three quarters strength.
                            state.previousTints?.let { drawTintGradient(it, a * state.previousBase * GRADIENT_STRENGTH, c.dark) }
                            state.tints?.let { drawTintGradient(it, a * f * GRADIENT_STRENGTH, c.dark) }
                        }
                        BackgroundMode.AURORA -> {
                            if (f < 1f && state.older == null && (state.previous == null || state.previousBase < 1f) && !pure) drawTints(ambient, a, t, c.dark, state.glow, 0.75f)
                            state.previousTints?.let { drawAurora(it, a * state.previousBase * (1f - f), t, c.dark, state.glow, state.pulse) }
                            state.tints?.let { drawAurora(it, a * f, t, c.dark, state.glow, state.pulse) }
                        }
                        // Solid has nothing to draw over the page colour (and the branch above skips it).
                        BackgroundMode.SOLID -> Unit
                        BackgroundMode.BLUR -> {
                            // The first cover fades in over the idle glow instead of the glow vanishing first.
                            if (f < 1f && state.older == null && (state.previous == null || state.previousBase < 1f) && !pure) drawTints(ambient, a, t, c.dark, state.glow, 0.75f)
                            state.older?.let { drawCover(it, a, t) }
                            state.previous?.let { drawCover(it, a * state.previousBase, t) }
                            cur?.let { drawCover(it, a * f, t) }
                            // Soft colour glows from the cover, drifting slowly, under the veil so text stays readable.
                            state.previousTints?.let { drawTints(it, a * state.previousBase * (1f - f), t, c.dark, state.glow, pulse = state.pulse) }
                            state.tints?.let { drawTints(it, a * f, t, c.dark, state.glow, pulse = state.pulse) }
                        }
                    }
                } else {
                    drawTints(ambient, a, t, c.dark, state.glow, 0.75f)
                }
                // Each look gets its own share of the veil, so they don't all fade into the same wash:
                // a picture needs the least, the drifting blur (the busiest) the most.
                val lookVeil = when (state.mode) {
                    BackgroundMode.ARTWORK, BackgroundMode.IMAGE -> 0.45f
                    BackgroundMode.GRADIENT -> 0.7f
                    BackgroundMode.AURORA -> 0.7f
                    else -> 1f
                }
                if (c.dark) {
                    // A thin veil so the cover's colour can bloom through. It stays heavier only at
                    // the top and bottom edges, where the status bar, titles and dock need contrast.
                    // glow 0.5 keeps the constants as they are (default is a little lower, so a little heavier); 1 leaves only a trace, 0 doubles them.
                    val k = (0.15f + 1.7f * (1f - state.glow)) * lookVeil
                    val mid = (if (pure) VEIL_MID_PURE else VEIL_MID) * k
                    val edge = VEIL_EDGE * k
                    drawRect(
                        Brush.verticalGradient(
                            0f to c.veil.copy(alpha = (c.veil.alpha * edge).coerceIn(0f, 1f)),
                            0.45f to c.veil.copy(alpha = (c.veil.alpha * mid).coerceIn(0f, 1f)),
                            1f to c.veil.copy(alpha = (c.veil.alpha * edge).coerceIn(0f, 1f)),
                        ),
                        alpha = a,
                    )
                } else drawRect(c.veil, alpha = (a * VEIL_LIGHT * lookVeil * (0.15f + 1.7f * (1f - state.glow))).coerceIn(0f, 1f))
            }
            // The dot pattern is for the plain looks; over a picture or the ribbons it flattened every
            // look into the same dotted wash.
            if (state.mode == BackgroundMode.BLUR || state.mode == BackgroundMode.GRADIENT || state.mode == BackgroundMode.SOLID || !state.enabled) drawRect(dots, alpha = a)
        }
    }
}

/**
 * One copy of the blurred cover in the "liquid" background: where its centre sits (as a share of the screen,
 * from the middle), how long it takes to turn once, which way, how opaque it is, and how fast it breathes and drifts.
 */
private class LiquidLayer(
    val ox: Float, val oy: Float, val turnSeconds: Float, val clockwise: Boolean,
    val alpha: Float, val breathSeconds: Float, val driftSeconds: Float, val phase: Float,
)

/**
 * Three copies at different turning speeds (32 to 60 s per full turn, two one way, one the other). Stacked,
 * their colour patches slide over each other all the time and never fall into a repeating pattern, which is what
 * makes the background look liquid. This is our own drawing code: no per-frame blur, the cover was blurred once already, so a frame is
 * just three textured rectangles.
 */
private val LiquidLayers = listOf(
    LiquidLayer(0.00f, 0.00f, 60f, false, 1.00f, 7.0f, 11f, 0.0f),
    LiquidLayer(-0.10f, -0.08f, 42f, true, 0.65f, 6.0f, 9f, 2.1f),
    LiquidLayer(0.10f, 0.09f, 32f, true, 0.50f, 5.0f, 7f, 4.2f),
)

/** Each copy is this many times the screen's longer side, so a turning square always covers the whole screen. */
private const val LIQUID_REACH = 1.6f

/**
 * The cover as slowly turning, overlapping layers (see [LiquidLayers]). [t] is the motion clock in seconds: it
 * advances only while music plays, so everything stands still on pause. Every copy is big enough that its corners
 * never come into view, however it is turned.
 */
private fun DrawScope.drawCover(img: ImageBitmap, alpha: Float, t: Float = 0f, filter: ColorFilter? = null) {
    if (alpha <= 0f) return
    val tau = 2f * PI.toFloat()
    val reach = maxOf(size.width, size.height) * LIQUID_REACH
    clipRect {
        for (l in LiquidLayers) {
            val side = reach * (1f + 0.08f * sin(t * tau / l.breathSeconds + l.phase))
            val cx = size.width * (0.5f + l.ox) + size.width * 0.14f * sin(t * tau / l.driftSeconds + l.phase)
            val cy = size.height * (0.5f + l.oy) + size.height * 0.10f * sin(t * tau / (l.driftSeconds * 0.8f) + l.phase * 1.3f)
            // t modulo one turn keeps the angle exact however long the music has been playing.
            val turn = (t % l.turnSeconds) / l.turnSeconds * 360f
            rotate(if (l.clockwise) turn else -turn, pivot = Offset(cx, cy)) {
                drawImage(
                    img, dstOffset = IntOffset((cx - side / 2f).toInt(), (cy - side / 2f).toInt()),
                    dstSize = IntSize(side.toInt(), side.toInt()), alpha = alpha * l.alpha,
                    colorFilter = filter, filterQuality = FilterQuality.Low,
                )
            }
        }
    }
}

/** A finished background look: the bitmap to draw, the glow colours, how bright it is, and which look it is for. */
private class Built(val image: ImageBitmap, val tints: CoverTints, val luma: Float, val mode: BackgroundMode)

/** The picture filling the screen, centred and cropped (not stretched), without any drift. */
private fun DrawScope.drawStill(img: ImageBitmap, alpha: Float) {
    if (alpha <= 0f) return
    val k = maxOf(size.width / img.width, size.height / img.height)
    val w = (img.width * k).toInt()
    val h = (img.height * k).toInt()
    clipRect {
        drawImage(
            img, dstOffset = IntOffset(((size.width - w) / 2f).toInt(), ((size.height - h) / 2f).toInt()),
            dstSize = IntSize(w, h), alpha = alpha, filterQuality = FilterQuality.Medium,
        )
    }
}

/**
 * The cover's colours as one bold, still gradient from the top of the screen to the bottom: clean
 * bands of colour, no picture and no motion. Strong on purpose, so it can't be mistaken for the
 * soft drifting glow of Blur or Aurora.
 */
private fun DrawScope.drawTintGradient(t: CoverTints, alpha: Float, dark: Boolean) {
    if (alpha <= 0f) return
    val k = (if (dark) 0.85f else 0.9f) * alpha
    drawRect(
        Brush.verticalGradient(
            0f to t.a.copy(alpha = k), 0.55f to t.b.copy(alpha = k), 1f to t.c.copy(alpha = k),
        ),
    )
}

/** Three glow colours: the cover's main hue, a second and a third. */
@Stable
class CoverTints(val a: Color, val b: Color, val c: Color = b)

private const val HUE_BINS = 12

/** [c] with its hue turned by [degrees]. */
private fun hueShifted(c: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[0] = ((hsv[0] + degrees) % 360f + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Makes a picked colour glow-ready: a little more saturated, never dark. */
private fun finishTint(rgb: Int): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(rgb, hsv)
    hsv[1] = (hsv[1] * 1.2f).coerceAtMost(1f)
    hsv[2] = hsv[2].coerceIn(0.6f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * Picks up to three glow colours from the small blurred cover by hue. Pixels are sorted into 12
 * hue buckets, each pixel counting by how vivid it is (squared, so a dull mass can't outvote a
 * small bright accent). The heaviest bucket is the first colour; the second and third are the
 * heaviest buckets at least two steps (60 degrees) away from the ones already taken, so the glows are
 * truly different colours instead of three shades of one. A cover with only one hue gets its
 * neighbours on the colour wheel instead. The old version averaged the cover's two halves, which
 * turned any multi-coloured cover into the same muddy brown.
 */
internal fun coverTints(img: ImageBitmap): CoverTints {
    val w = img.width
    val h = img.height
    val px = IntArray(w * h)
    img.readPixels(px)
    val wt = DoubleArray(HUE_BINS)
    val sr = DoubleArray(HUE_BINS)
    val sg = DoubleArray(HUE_BINS)
    val sb = DoubleArray(HUE_BINS)
    val hsv = FloatArray(3)
    for (p in px) {
        android.graphics.Color.colorToHSV(p, hsv)
        val vivid = (hsv[1] * hsv[2]).toDouble()
        val weight = vivid * vivid + 0.005
        val bin = ((hsv[0] / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
        wt[bin] += weight
        sr[bin] += ((p shr 16) and 255) * weight
        sg[bin] += ((p shr 8) and 255) * weight
        sb[bin] += (p and 255) * weight
    }
    fun bucket(i: Int): Color =
        if (wt[i] <= 0.0) Color.Transparent
        else finishTint(android.graphics.Color.rgb((sr[i] / wt[i]).toInt(), (sg[i] / wt[i]).toInt(), (sb[i] / wt[i]).toInt()))
    fun apart(i: Int, j: Int): Boolean { val d = abs(i - j); return minOf(d, HUE_BINS - d) >= 2 }
    val first = wt.indices.maxByOrNull { wt[it] } ?: 0
    val second = wt.indices.filter { apart(it, first) }.maxByOrNull { wt[it] }
    val a = bucket(first)
    // A second hue joins only if it really shows (a quarter of the first's weight); a stray accent
    // would just add clutter, so otherwise the second glow is a close neighbour of the first.
    val min = wt[first] * 0.25
    val b = if (second != null && wt[second] > min) bucket(second) else hueShifted(a, 24f)
    val c = b // the third glow is no longer drawn
    return CoverTints(a, b, c)
}

/** Glow colours from the theme accent alone: the accent and its two neighbours on the colour wheel. */
internal fun ambientTints(accent: Color): CoverTints {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val s = if (hsv[1] < 0.12f) hsv[1] else hsv[1].coerceAtLeast(0.45f)
    val v = hsv[2].coerceIn(0.6f, 1f)
    fun at(d: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(((hsv[0] + d) % 360f + 360f) % 360f, s, v)))
    return CoverTints(at(0f), at(40f), at(-40f))
}

/**
 * Two big, soft radial glows (top-left and bottom-right) on slow Lissajous paths; they move only while music plays ([t] stands
 * still on pause). [boost] scales the strength (the no-cover glows are a little quieter).
 */
private fun DrawScope.drawTints(tints: CoverTints, alpha: Float, t: Float, dark: Boolean, glow: Float, boost: Float = 1f, pulse: Float = 0f) {
    if (alpha <= 0f) return
    val tau = 2f * PI.toFloat()
    // Less glow setting = heavier veil = quieter tints.
    val strength = (if (dark) 0.42f else 0.40f) * (0.4f + 0.6f * glow) * alpha * boost * (1f + PULSE_GAIN * pulse)
    val r = maxOf(size.width, size.height) * 0.8f
    val c1 = Offset(size.width * (0.28f + 0.30f * sin(t * tau / 8f)), size.height * (0.22f + 0.20f * sin(t * tau / 6f + 1.1f)))
    val c2 = Offset(size.width * (0.74f + 0.28f * sin(t * tau / 7f + 2.3f)), size.height * (0.78f + 0.20f * sin(t * tau / 5f + 0.4f)))
    drawCircle(brush = Brush.radialGradient(listOf(tints.a.copy(alpha = strength), Color.Transparent), center = c1, radius = r), radius = r, center = c1)
    drawCircle(brush = Brush.radialGradient(listOf(tints.b.copy(alpha = strength), Color.Transparent), center = c2, radius = r), radius = r, center = c2)
}

/**
 * The Aurora look: three big soft blobs of the cover's colours (its two glow colours and a mix of them) on slow
 * looping paths, so the page seems to breathe. Bigger and brighter than [drawTints], and no picture behind.
 * Each blob moves on its own period, so the pattern takes minutes to repeat.
 */
private fun DrawScope.drawAurora(tints: CoverTints, alpha: Float, t: Float, dark: Boolean, glow: Float, pulse: Float = 0f) {
    if (alpha <= 0f) return
    // Ribbons of light that sway across the page, like the northern lights: three long curved bands in
    // the cover's colours, soft at both edges. Its own shape, so it can't be mistaken for Blur's
    // drifting cover or Gradient's still bands (it used to be three round glows, much like Blur).
    val tau = 2f * PI.toFloat()
    val strength = (if (dark) 0.8f else 0.7f) * (0.45f + 0.55f * glow) * alpha * (1f + PULSE_GAIN * pulse)
    val w = size.width
    val h = size.height
    val ribbons = listOf(
        Triple(tints.a, 0.22f, 0f),
        Triple(tints.b, 0.50f, 2.2f),
        Triple(lerp(tints.a, tints.c, 0.5f), 0.78f, 4.1f),
    )
    val steps = 24
    for ((i, r) in ribbons.withIndex()) {
        val (color, yRel, phase) = r
        val thick = h * (0.16f + 0.04f * sin(t * tau / (9f + i) + phase))
        fun centre(x: Float) = h * yRel +
            h * 0.07f * sin(x / w * tau * 0.9f + t * tau / (13f + 2 * i) + phase) +
            h * 0.03f * sin(x / w * tau * 2.1f - t * tau / (7f + i) + phase * 1.7f)
        val path = Path().apply {
            moveTo(0f, centre(0f) - thick / 2f)
            for (k in 1..steps) { val x = w * k / steps; lineTo(x, centre(x) - thick / 2f) }
            for (k in steps downTo 0) { val x = w * k / steps; lineTo(x, centre(x) + thick / 2f) }
            close()
        }
        val top = h * yRel - h * 0.12f - thick
        val bottom = h * yRel + h * 0.12f + thick
        drawPath(
            path,
            Brush.verticalGradient(
                0f to Color.Transparent, 0.5f to color.copy(alpha = strength), 1f to Color.Transparent,
                startY = top, endY = bottom,
            ),
        )
    }
}

/** Shortest angular distance between two hues, 0..180 degrees. */
private fun hueGap(a: Float, b: Float): Float { val d = abs(a - b) % 360f; return if (d > 180f) 360f - d else d }

/**
 * [img] with every hue that is far from the cover's glow colours muted towards grey (value is untouched).
 * The fade is smooth, so there are no visible seams where one colour hands over to another, and the page ends up
 * with up to three clear colours plus neutrals instead of every hue the cover happens to contain.
 */
internal fun limitHues(img: ImageBitmap, tints: CoverTints): ImageBitmap {
    val ha = FloatArray(3).also { android.graphics.Color.colorToHSV(tints.a.toArgb(), it) }[0]
    val hb = FloatArray(3).also { android.graphics.Color.colorToHSV(tints.b.toArgb(), it) }[0]
    // The third glow colour is kept too, so a cover with three real colours isn't flattened to two plus grey.
    val hc = FloatArray(3).also { android.graphics.Color.colorToHSV(tints.c.toArgb(), it) }[0]
    val w = img.width
    val h = img.height
    val px = IntArray(w * h)
    img.readPixels(px)
    val hsv = FloatArray(3)
    for (i in px.indices) {
        android.graphics.Color.colorToHSV(px[i], hsv)
        val d = minOf(hueGap(hsv[0], ha), hueGap(hsv[0], hb), hueGap(hsv[0], hc))
        val t = ((d - HUE_KEEP_DEG) / (HUE_DROP_DEG - HUE_KEEP_DEG)).coerceIn(0f, 1f)
        val smooth = t * t * (3f - 2f * t)
        hsv[1] *= 1f - (1f - HUE_FLOOR) * smooth
        px[i] = android.graphics.Color.HSVToColor(px[i] ushr 24, hsv)
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun dotTile(step: Int, radius: Float, color: Color): ImageBitmap {
    val bmp = Bitmap.createBitmap(step, step, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.argb((color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt()) }
    canvas.drawCircle(step / 2f, step / 2f, radius, paint)
    return bmp.asImageBitmap()
}

/** Dark theme: the brightest a cover pixel may be (HSV value, 0..1). Lower for deeper, calmer colour. */
private const val DARK_CEILING = 0.86f

/**
 * Dark theme: the darkest a cover pixel may be (HSV value). A near-black cover otherwise gives a flat black
 * page with no colour at all; this keeps a trace of the cover's hue. Pure black (the black theme) is drawn
 * from its own colour, so this does not make that theme grey.
 */
private const val DARK_FLOOR = 0.10f

/** Light theme: the darkest a cover pixel may be (HSV value, 0..1). Raise for brighter, lower for more contrast. */
private const val LIGHT_FLOOR = 0.58f
/** Artwork's lift in the light theme: lighter than the others' so the picture still reads as the cover. */
private const val ARTWORK_LIGHT_FLOOR = 0.30f

/** [img] with HSV value remapped from 0..1 to [floor]..1: hue and saturation stay, darkness goes. */
internal fun lifted(img: ImageBitmap, floor: Float): ImageBitmap {
    val w = img.width
    val h = img.height
    val px = IntArray(w * h)
    img.readPixels(px)
    val hsv = FloatArray(3)
    for (i in px.indices) {
        android.graphics.Color.colorToHSV(px[i], hsv)
        hsv[2] = floor + (1f - floor) * hsv[2]
        px[i] = android.graphics.Color.HSVToColor(px[i] ushr 24, hsv)
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** [img] with HSV value remapped from 0..1 to [floor]..[ceiling]: hue and saturation stay, glare goes. */
internal fun dimmed(img: ImageBitmap, ceiling: Float, floor: Float = 0f): ImageBitmap {
    val w = img.width
    val h = img.height
    val px = IntArray(w * h)
    img.readPixels(px)
    val hsv = FloatArray(3)
    for (i in px.indices) {
        android.graphics.Color.colorToHSV(px[i], hsv)
        hsv[2] = floor + (ceiling - floor) * hsv[2]
        px[i] = android.graphics.Color.HSVToColor(px[i] ushr 24, hsv)
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Mean brightness of [img], 0..1 (Rec. 709 weights). */
internal fun lumaOf(img: ImageBitmap): Float {
    val px = IntArray(img.width * img.height)
    img.readPixels(px)
    var sum = 0.0
    for (p in px) sum += 0.2126 * ((p shr 16) and 255) + 0.7152 * ((p shr 8) and 255) + 0.0722 * (p and 255)
    return (sum / px.size / 255.0).toFloat()
}

/** [img] with its saturation scaled by [amount] (1 = unchanged), same luminance weights as ColorMatrix.setToSaturation. */
internal fun saturated(img: ImageBitmap, amount: Float): ImageBitmap {
    val w = img.width
    val h = img.height
    val px = IntArray(w * h)
    img.readPixels(px)
    for (i in px.indices) {
        val p = px[i]
        val r = (p shr 16) and 255
        val g = (p shr 8) and 255
        val b = p and 255
        val l = 0.213f * r + 0.715f * g + 0.072f * b
        val nr = (l + amount * (r - l)).toInt().coerceIn(0, 255)
        val ng = (l + amount * (g - l)).toInt().coerceIn(0, 255)
        val nb = (l + amount * (b - l)).toInt().coerceIn(0, 255)
        px[i] = (p and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * 64 px copy of [src], lightly box-blurred twice so distinct colour pockets remain visible
 * when animated across the screen.
 */
internal fun blurredTiny(src: Bitmap, side: Int = 64, radius: Int = 1): ImageBitmap {
    val small = Bitmap.createScaledBitmap(src, side, side, true)
    val px = IntArray(side * side)
    small.getPixels(px, 0, side, 0, 0, side, side)
    val tmp = IntArray(px.size)
    repeat(2) {
        boxPass(px, tmp, side, radius, horizontal = true)
        boxPass(tmp, px, side, radius, horizontal = false)
    }
    val out = Bitmap.createBitmap(px, side, side, Bitmap.Config.ARGB_8888)
    if (small !== src) small.recycle()
    return out.asImageBitmap()
}

private fun boxPass(src: IntArray, dst: IntArray, n: Int, r: Int, horizontal: Boolean) {
    val win = 2 * r + 1
    for (line in 0 until n) {
        var a = 0; var rr = 0; var g = 0; var b = 0
        fun at(i: Int): Int {
            val k = i.coerceIn(0, n - 1)
            return if (horizontal) src[line * n + k] else src[k * n + line]
        }
        for (i in -r..r) { val p = at(i); a += p ushr 24; rr += (p shr 16) and 255; g += (p shr 8) and 255; b += p and 255 }
        for (i in 0 until n) {
            val o = if (horizontal) line * n + i else i * n + line
            dst[o] = ((a / win) shl 24) or ((rr / win) shl 16) or ((g / win) shl 8) or (b / win)
            val add = at(i + r + 1); val sub = at(i - r)
            a += (add ushr 24) - (sub ushr 24)
            rr += ((add shr 16) and 255) - ((sub shr 16) and 255)
            g += ((add shr 8) and 255) - ((sub shr 8) and 255)
            b += (add and 255) - (sub and 255)
        }
    }
}
