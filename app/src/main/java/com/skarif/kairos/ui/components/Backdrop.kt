package com.skarif.kairos.ui.components

import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.clipPath
import android.os.Build
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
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
import androidx.compose.ui.graphics.isSupported
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import com.skarif.kairos.playback.AudioLevels
import kotlin.math.sin
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.DEFAULT_BACKGROUND_GLOW
import com.skarif.kairos.ui.theme.P
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalWindowInfo
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.data.SceneKind
import com.skarif.kairos.ui.scenes.SceneRun
import com.skarif.kairos.ui.scenes.makeScene
import kotlin.math.ceil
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

/** The current and previous blurred covers, shared by every page and the player. */
@Stable
class BackdropState {
    /** Something else fills the screen (Zen, a scene behind the lyrics): the wallpaper waits. */
    var covered by mutableStateOf(false)
    /** The player is open over the pages: they aren't drawn again for each step of a moving background. */
    var pagesHidden by mutableStateOf(false)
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
    /** Settings > Background > Veil, a multiplier on every wash drawn over the cover. Read only while drawing. */
    internal var veil by mutableFloatStateOf(1f)
    /** Settings > Blur > Effect; only the Blur look reads it. Read only while drawing. */
    internal var effect by mutableStateOf(com.skarif.kairos.data.BlurEffect.SOFT)
    /** Two vivid colours taken from the current and previous cover; drawn as soft drifting glows. */
    var tints by mutableStateOf<CoverTints?>(null)
        internal set
    var previousTints by mutableStateOf<CoverTints?>(null)
        internal set
    /** The cover's first colour, fading over from the last song's. Read only while drawing. */
    val tintNow: Color? get() = tints?.a?.let { to -> androidx.compose.ui.graphics.lerp(previousTints?.a ?: to, to, fade.value) }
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

    /** The newest picture of the [BackgroundMode.SCENE] wallpaper. Read only while drawing. */
    internal var wall by mutableStateOf<ImageBitmap?>(null)
    /** Settings > Background > Colour, for the wallpaper: the other looks have it baked in. */
    internal var wallColor by mutableStateOf<ColorFilter?>(null)

    /** Lyrics lie on it: the wallpaper goes further out of focus, so that only the words are sharp. */
    internal var reading by mutableStateOf(false)

    /** Bass pulse 0..1 for the Reactive glow. Read only while drawing. */
    internal var pulse by mutableFloatStateOf(0f)

    /** When something in the app last scrolled (System.nanoTime). Plain field: nothing recomposes for it. */
    @Volatile internal var lastScrollNanos: Long = 0L

    /** Rests the moving background until cancelled: a page or the menu is sliding and needs the chip. */
    internal suspend fun holdStill(): Nothing { while (true) { lastScrollNanos = System.nanoTime(); withFrameNanos { } } }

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

/** How much of the page's colour the light theme takes out. Higher = greyer. */
private const val DAY_CALM = 0.35f

// How much of the theme's veil is drawn over the living cover (was 0.58 / 0.20 / 0.30 / 0.28 before the Dec 2026 trim).
// Lower = more cover colour shows through; raise VEIL_MID if text over a very bright cover gets hard to read.
private const val VEIL_EDGE = 0.46f
private const val VEIL_MID = 0.15f
private const val VEIL_MID_PURE = 0.23f
private const val VEIL_LIGHT = 0.21f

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

/** The backdrop's motion clock steps at most this often (see [KeepBackdrop]). */
private const val MOTION_STEP_NANOS = 40_000_000L

/** The same while nothing is playing: the idle drift is slow enough that half the redraws look identical. */
private const val IDLE_STEP_NANOS = 60_000_000L

/*
 * Dark theme: a picture behind the pages is as bright as it is. Only its own bright parts, where white words would be lost, are held
 * back: nothing up to *_FROM (how light a spot is, 0..1), rising to *_MOST on pure white. A shade over all of it made every one murky.
 * The scenes' lights are small and pass by; a cover can be white all over.
 */
internal const val SCENE_FROM = 0.38f
internal const val SCENE_MOST = 0.22f
internal const val COVER_FROM = 0.36f
internal const val COVER_MOST = 0.32f
/** A pale cover also gets darker toward the bottom, where the player's times and buttons are. */
private const val COVER_FOOT = 0.38f

/** Background glow and Veil as one strength of that shade: 1 as they come, 0 none at all. */
internal fun shadeStrength(glow: Float, veil: Float): Float = veil * (0.15f + 1.7f * (1f - glow)) / (0.15f + 1.7f * (1f - DEFAULT_BACKGROUND_GLOW))

/**
 * Turns a picture into its own shade: black, and as thick as the picture is light there. All in the one filter, with nothing left to the
 * alpha it is drawn at: whether that comes before or after a filter is the phone's business.
 */
internal fun shadeOf(from: Float, most: Float): ColorFilter {
    val k = most / (1f - from)
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.2126f * k, 0.7152f * k, 0.0722f * k, 0f, -255f * from * k)))
}

/** How strongly the cover colours show behind the pages (1 = the old, stronger look). */
private const val COLOUR_STRENGTH = 0.85f

/** Wake this much before a step is due, so the frame that carries it isn't missed. */
private const val FRAME_SLACK_MS = 8L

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

/** Whether the phone is in battery saver. */
@Composable
internal fun rememberBatterySaver(): Boolean {
    val context = LocalContext.current.applicationContext
    val power = remember { context.getSystemService(android.os.PowerManager::class.java) }
    return produceState(power.isPowerSaveMode) {
        val told = object : android.content.BroadcastReceiver() { override fun onReceive(c: android.content.Context, i: android.content.Intent) { value = power.isPowerSaveMode } }
        context.registerReceiver(told, android.content.IntentFilter(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        value = power.isPowerSaveMode
        awaitDispose { context.unregisterReceiver(told) }
    }.value
}

/** Whether the phone has become hot enough to slow itself down: what moves only for its looks then takes it easy. */
@Composable
internal fun rememberHot(): Boolean {
    val slowed = rememberSlowed()
    if (android.os.Build.VERSION.SDK_INT < 29) return slowed
    val context = LocalContext.current.applicationContext
    return slowed or produceState(false) {
        val power = context.getSystemService(android.os.PowerManager::class.java)
        val told = android.os.PowerManager.OnThermalStatusChangedListener { value = it >= android.os.PowerManager.THERMAL_STATUS_MODERATE }
        power.addThermalStatusListener(told) // tells how it is now, too
        awaitDispose { power.removeThermalStatusListener(told) }
    }.value
}

/** The same, from the speed limit on the fastest processor core: some phones slow down for heat and still tell apps they are cool. */
@Composable
private fun rememberSlowed(): Boolean {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    return produceState(false, lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                val limit = withContext(Dispatchers.IO) { fastestCoreLimit() }
                val now = slowed(limit, value)
                if (now != value) { android.util.Log.i("KairosHeat", "slowed=$now, the fastest core may use $limit"); value = now }
                delay(10_000)
            }
        }
    }.value
}

/** How much of its full speed the fastest core may use now, 0..1; null when the phone won't tell. */
private fun fastestCoreLimit(): Float? = runCatching {
    fun read(core: File, name: String) = File(core, "cpufreq/$name").readText().trim().toLong()
    File("/sys/devices/system/cpu").listFiles { f -> f.name.matches(Regex("cpu\\d+")) }!!
        .mapNotNull { runCatching { read(it, "cpuinfo_max_freq") to read(it, "scaling_max_freq") }.getOrNull() }
        .maxBy { it.first }.let { (full, now) -> now.toFloat() / full }
}.getOrNull()

/** Slowed below three quarters, and until it is nearly back: one limit for both would switch to and fro. */
internal fun slowed(limit: Float?, before: Boolean): Boolean = limit != null && limit < if (before) 0.88f else 0.75f

/** Keeps [BackdropState] in step with the playing song's artwork. Call once, at the app root. */
@Composable
fun KeepBackdrop(
    state: BackdropState, art: Bitmap?, enabled: Boolean, playing: Boolean = false, glow: Float = DEFAULT_BACKGROUND_GLOW,
    mode: BackgroundMode = BackgroundMode.BLUR,
    /** The saved background picture for [BackgroundMode.IMAGE]; [imageVersion] changes when it is replaced. */
    imageFile: File? = null, imageVersion: Int = 0,
    /** Pulse the glow with the bass (needs live audio; see [AudioLevels]). */
    reactive: Boolean = false,
    /** Settings > Background: veil multiplier, Blur-look blur 0..1, and saturation (1 = as built). */
    veil: Float = 1f, blur: Float = com.skarif.kairos.data.Look.DEFAULT_BG_BLUR, color: Float = 1f,
    effect: com.skarif.kairos.data.BlurEffect = com.skarif.kairos.data.BlurEffect.FROSTED,
    wallpaper: SceneId = SceneId.SILK, /** In the cover's colours, not its own. */ wallAlbum: Boolean = true, wallBlur: Float = com.skarif.kairos.data.Look.DEFAULT_SCENE_BLUR,
) {
    val pictureCache = remember { DecodedPicture() }
    if (mode != BackgroundMode.IMAGE) pictureCache.clear() // don't hold it for other looks
    state.enabled = enabled
    state.glow = glow.coerceIn(0f, 1f)
    state.veil = veil.coerceAtLeast(0f)
    state.effect = effect
    val c = P.colors
    val dark = c.dark
    val lit = litPictures()
    val saver = rememberBatterySaver() // then it is a still picture
    @Suppress("NAME_SHADOWING") val playing = playing && !saver
    if (enabled && mode == BackgroundMode.SCENE) PaintScene(wallpaper, if (wallAlbum) sceneInks(state.tints) else com.skarif.kairos.ui.scenes.ownColour(wallpaper) to null, dark, playing, reactive, wallBlur, hold = { state.covered }, scrolled = { if (com.skarif.kairos.ui.motion.PlayerMotion.animating) System.nanoTime() else state.lastScrollNanos }, reading = state.reading) { state.wall = it }
    else SideEffect { state.wall = null }
    LaunchedEffect(color) { state.wallColor = if (color == 1f) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(color) }) }
    // The living background: ticks at about 30 fps while music plays (15 when paused), and the frame
    // clock stops when the app isn't visible, so this costs nothing in the background.
    LaunchedEffect(playing, enabled, art, mode, reactive) {
        // Only Aurora moves; Gradient, Blur and the others are still, so they cost no frames at all.
        if (!enabled || mode != BackgroundMode.AURORA) { state.speed = 0f; state.pulse = 0f; return@LaunchedEffect }
        // Paused, and already at rest: nothing to animate.
        if (!playing && IDLE_SPEED == 0f && state.speed == 0f && state.pulse == 0f) return@LaunchedEffect
        val live = reactive && playing
        if (live) AudioLevels.acquire()
        try {
            var last = withFrameNanos { it }
            while (true) {
                // Write the clock only every ~30 ms (30 fps on 60/90/120 Hz screens): each write
                // redraws every visible backdrop. Time still advances by what really elapsed.
                // Sleep until then instead of waking on every refresh (up to 120 a second) just to skip it.
                // While a list scrolls the drift is slowed anyway, so it steps at the idle rate and leaves the frames to the scroll.
                val busy = System.nanoTime() - state.lastScrollNanos < SCROLL_IDLE_NANOS
                delay((if (playing && !busy) MOTION_STEP_NANOS else IDLE_STEP_NANOS) / 1_000_000 - FRAME_SLACK_MS)
                val now = withFrameNanos { it }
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
    val plain = if (mode == BackgroundMode.SCENE && art == null) c.accent else null // a song without a cover: the theme's colour, whenever that is known
    LaunchedEffect(art, enabled, dark, lit, mode, imageFile, imageVersion, blur, color, effect, plain) {
        // Tints are read from the plain blur; the colour boost is then baked into the bitmap once,
        // so drawing never runs a saturation filter over a full-screen texture again.
        val built = if (!enabled || (art == null && mode != BackgroundMode.IMAGE && mode != BackgroundMode.SOLID && mode != BackgroundMode.SCENE)) null else withContext(Dispatchers.Default) {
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
                        val shown = if (lit) pic.asImageBitmap() else tone(pic.asImageBitmap())
                        val tiny = blurredTiny(pic)
                        Built(shown, coverTints(tiny), lumaOf(shown), BackgroundMode.IMAGE)
                    } else art?.let { blurred(it, BackgroundMode.BLUR) } // no picture (yet, or the file is gone): the usual look
                }
                // No picture to prepare: the page is the plain theme colour.
                BackgroundMode.SOLID -> Built(ImageBitmap(1, 1), ambientTints(Color.Gray), 0.5f, BackgroundMode.SOLID)
                // The picture itself is painted by [Wallpaper]; here only the colours it is painted in.
                BackgroundMode.SCENE -> Built(ImageBitmap(1, 1), art?.let { coverTints(blurredTiny(it)) } ?: ambientTints(plain ?: c.fixed.accent), if (dark) 0.25f else 0.85f, BackgroundMode.SCENE)
                // Only the cover's colours are read; the soft blobs are drawn live (see drawOrbit).
                BackgroundMode.AURORA -> {
                    val tiny = blurredTiny(art!!)
                    Built(ImageBitmap(1, 1), coverTints(tiny), lumaOf(tiny), BackgroundMode.AURORA)
                }
                BackgroundMode.ARTWORK -> {
                    // The cover itself, recognisable: enough pixels to fill a screen without looking blurred
                    // (192 px was blown up into a smear), and a gentler lift in the light theme, so it isn't
                    // washed into the same pale tint as the other looks.
                    val soft = if (lit) blurredTiny(art!!, side = 420, radius = 1) else if (dark) dimmed(blurredTiny(art!!, side = 420, radius = 1), DARK_CEILING, DARK_FLOOR)
                    // Light theme: as Blur, light tones of the cover's own colours.
                    else lightened(blurredTiny(art!!, side = 420, radius = 1))
                    Built(saturated(soft, 1.1f), coverTints(blurredTiny(art)), lumaOf(soft), BackgroundMode.ARTWORK)
                }
                // Blur: the cover, softly blurred and still, like the lyric share card: shrunk to 64 px with a
                // light blur, then spread over the screen, so its shapes stay readable as soft forms.
                BackgroundMode.BLUR -> {
                    // The share card's kind of blur: a small, lightly softened cover.
                    // Same 64 px soft cover, then raised to 256 px and smoothed once more, so stretching it
                    // over a whole screen doesn't show the small picture's pixels as blocks.
                    val side = blurSide(blur)
                    val tinyBlur = blurredTiny(art!!, side = side, radius = BLUR_STILL_RADIUS)
                    // Fractal glass needs more pixels: its flutes' edges must stay crisp once stretched.
                    val soft = smoothedUp(tinyBlur, if (effect == com.skarif.kairos.data.BlurEffect.FRACTAL) 768 else maxOf(BLUR_SMOOTH_SIDE, side * 2))
                    val finished = when (effect) {
                        com.skarif.kairos.data.BlurEffect.SOFT -> {
                            // A far wider blur of the same cover at the same size, for the bloom.
                            val n = soft.width
                            val wide = smoothedUp(blurredTiny(art, side = 12, radius = 1), n).asAndroidBitmap()
                            val wpx = IntArray(n * n).also { wide.getPixels(it, 0, n, 0, 0, n, n) }
                            withPixels(saturated(soft, 1.15f)) { px, _ -> BlurEffects.soft(px, wpx, glow = if (dark) 0.16f else 0.1f) }
                        }
                        com.skarif.kairos.data.BlurEffect.FRACTAL -> withPixels(soft) { px, n -> BlurEffects.fractal(px, n, strips = 34) }
                        // Their glass goes on last, below: its glints must stay crisp and unwashed.
                        com.skarif.kairos.data.BlurEffect.FROSTED, com.skarif.kairos.data.BlurEffect.TEXTURED, com.skarif.kairos.data.BlurEffect.RAIN -> saturated(soft, 1.2f)
                        com.skarif.kairos.data.BlurEffect.SMOKE -> withPixels(saturated(soft, 1.4f)) { px, n -> BlurEffects.smoke(px, n, dark) }
                    }
                    // Light theme: raised to light tones of its own colours, with no white mixed in.
                    val shown = if (dark) saturated(finished, 1.12f) else lightened(finished)
                    val glass = when (effect) {
                        com.skarif.kairos.data.BlurEffect.FROSTED -> BlurEffects.frostedGlass
                        com.skarif.kairos.data.BlurEffect.TEXTURED -> BlurEffects.texturedGlass
                        com.skarif.kairos.data.BlurEffect.RAIN -> BlurEffects.rainGlass
                        else -> null
                    }
                    val seen = if (glass == null) shown else withPixels(shown, GLASS_SIDE) { px, n -> BlurEffects.behind(glass, px, n, GLASS_SIDE) }
                    Built(seen, coverTints(soft), lumaOf(shown), BackgroundMode.BLUR)
                }
                else -> blurred(art!!, mode)
            }?.let { b ->
                // Settings > Background > Colour: baked in once here, like the looks' own boost.
                if (color == 1f) b
                else Built(if (b.image.width > 1) saturated(b.image, color) else b.image, b.tints.saturated(color), b.luma, b.mode)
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
}

/** Rows of dots of the wallpaper: blurred it needs few, but with fewer than this the blur showed as blocks once it filled the screen. */
private const val WALL_ROWS = 480
private const val SHARP_ROWS = 800
/** Half rows more of blur while lyrics are read: takes the edge off thin streaks, and the picture stays itself. */
private const val READING_SOFT = 2

/**
 * Paints a scene that lies behind words, softly blurred ([blur], 0 to 1) so that the page on it stays calm, off the main thread: behind the app and behind
 * the lyrics. While the music rests, or the phone is hot, it moves on slowly, and in battery saver not at all. Thirty even steps a second: at half of that,
 * or with steps of uneven length, it was seen to stutter. It waits while nobody sees it ([hold]) and while a list moves ([scrolled]: when one last did).
 */
@Composable
internal fun PaintScene(
    id: SceneId, inks: Pair<Int, Int?>, dark: Boolean, playing: Boolean, reactive: Boolean, blur: Float,
    hold: () -> Boolean, scrolled: () -> Long = { 0L }, /** It goes further out of focus, softly. */ reading: Boolean = false, show: (ImageBitmap) -> Unit,
) {
    val screen = LocalWindowInfo.current.containerSize
    val run = remember { SceneRun() }
    var made by remember { mutableIntStateOf(0) }
    val was = remember { arrayOfNulls<SceneId>(1) }
    val saver = rememberBatterySaver(); val hot = rememberHot()
    if (screen.width == 0 || screen.height == 0) return
    val gif = if (id.kind == SceneKind.OWN) com.skarif.kairos.ui.scenes.OwnGifs.version else 0
    @Suppress("NAME_SHADOWING") val playing = playing && !saver && !hot
    val idle = if (saver) 0f else com.skarif.kairos.ui.scenes.IDLE_PACE
    // Rows for a phone held upright; on its side it has as many columns.
    val long = maxOf(screen.width, screen.height)
    val rows = minOf(long, if (blur < 0.025f) SHARP_ROWS else WALL_ROWS)
    // Counted in half rows, a step of the slider each.
    val soft = (((blur * 20).roundToInt() + if (reading) READING_SOFT else 0) * rows / WALL_ROWS.toFloat()).roundToInt()
    /** How soft it is right now, on its way to [soft]. */
    val softNow = remember { intArrayOf(-1) }
    val w = ceil(screen.width * rows / long.toFloat()).toInt(); val h = ceil(screen.height * rows / long.toFloat()).toInt()
    LaunchedEffect(run, id, w, h, inks, dark, gif) {
        // The song's colours arrive in steps (the cover, then its tints): paint once, for the last of them.
        // Another scene was picked by hand: only as long as a quick run of taps needs.
        if (run.made != null) delay(if (was[0] == id) 300 else 90)
        val frame = async(com.skarif.kairos.ui.scenes.Painting) { makeScene(id, w.toFloat(), h.toFloat(), inks.first, day = !dark, inks.second) }
        // A detailed one can take the chip a second or two the first time, and the old one can't move meanwhile: a picture of it comes at once.
        if (was[0] != id && withTimeoutOrNull(150) { frame.join() } == null)
            withContext(com.skarif.kairos.ui.scenes.Painting) { com.skarif.kairos.ui.scenes.stillOf(id) }?.let { run.show(it); made++ }
        was[0] = id
        run.show(SceneRun.Made(frame.await(), w.toFloat(), h.toFloat()))
        made++
    }
    LaunchedEffect(run, made, playing, reactive, w, h, soft, idle) {
        if (made == 0) return@LaunchedEffect
        val live = reactive && playing
        if (live) AudioLevels.acquire()
        try {
            // Two in turn: the one on screen is never painted on.
            val pages = List(2) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
            if (softNow[0] < 0) softNow[0] = soft
            val px = IntArray(if (soft == 0 && softNow[0] == 0) 0 else w * h); val tmp = IntArray(px.size)
            var tick = withFrameNanos { it }
            /** The beat the last picture was for. */
            var beat = tick / BEAT_NANOS
            var n = 0
            while (true) {
                if (n > 0 && hold()) { snapshotFlow(hold).first { !it }; tick = withFrameNanos { it }; beat = tick / BEAT_NANOS }
                // While a list scrolls, the eye is on it and the chip is needed there: the picture holds still, then drifts on.
                if (n > 0 && run.fade >= 1f && System.nanoTime() - scrolled() < SCROLL_IDLE_NANOS) {
                    while (System.nanoTime() - scrolled() < SCROLL_IDLE_NANOS) delay(50)
                    tick = withFrameNanos { it }; beat = tick / BEAT_NANOS
                }
                // Painted for the moment it will be seen, not for the moment it was painted: that varies, and showed as a tremble.
                // A hot phone gets a third of the steps. A paused song keeps them all: slow as it goes then, with fewer it was seen to stutter.
                val due = tick / BEAT_NANOS + if (n == 0) 0 else if (hot && run.pace <= idle + 0.02f && run.fade >= 1f) 3 else 1
                val dt = ((due - beat) * BEAT_NANOS / 1e9f).coerceIn(0f, 0.1f)
                beat = due
                val page = pages[n++ % 2]
                withContext(com.skarif.kairos.ui.scenes.Painting) {
                    run.advance(dt, playing, 1f, idle)
                    run.draw(Canvas(page), w.toFloat(), h.toFloat())
                    softNow[0] += (soft - softNow[0]).coerceIn(-1, 1)
                    @Suppress("NAME_SHADOWING") val soft = softNow[0]
                    if (soft == 0) return@withContext
                    page.getPixels(px, 0, w, 0, 0, w, h)
                    if (soft <= 2) lightBlur(px, tmp, w, h, half = soft == 1) else repeat(2) {
                        boxPass(px, tmp, w, (soft + it) / 2, horizontal = true, h)
                        boxPass(tmp, px, w, (soft + it) / 2, horizontal = false, h)
                    }
                    page.setPixels(px, 0, w, 0, 0, w, h)
                }
                // Shown on the beat the other moving things use, so they share a frame. No beats while the app isn't on screen.
                delay(((due * BEAT_NANOS - System.nanoTime()) / 1_000_000 - 4).coerceAtLeast(0))
                do { tick = withFrameNanos { it } } while (tick / BEAT_NANOS < due)
                Turn.take(tick)
                show(page.asImageBitmap())
                if (!playing && run.resting && softNow[0] == soft) break
            }
        } finally {
            if (live) AudioLevels.release()
        }
    }
}

/** The album's two colours for the drawn scenes: the one that fills most of the cover, and the glow colour furthest from it. Mono has none. */
@Composable
internal fun sceneInks(tints: CoverTints? = LocalBackdrop.current.tints): Pair<Int, Int> {
    if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) return Color.Black.toArgb() to Color.Black.toArgb()
    val main = (com.skarif.kairos.ui.theme.LocalCoverColor.current ?: tints?.a ?: P.colors.accent).toArgb()
    return main to secondInk(main, tints)
}

internal fun secondInk(main: Int, tints: CoverTints?): Int {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(main, hsv)
    if (tints == null || hsv[1] * hsv[2] < 0.08f) return main // a grey cover stays grey
    val hue = hsv[0]
    fun far(c: Color): Float { android.graphics.Color.colorToHSV(c.toArgb(), hsv); val d = abs(hsv[0] - hue); return minOf(d, 360 - d) }
    return (if (far(tints.a) > far(tints.b)) tints.a else tints.b).toArgb()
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
    val back = LocalBackdrop.current
    val shared = LocalSharedBlur.current // its bar and its background are that one
    Box(modifier.fillMaxSize()) {
        val openedAt = remember { android.os.SystemClock.uptimeMillis() }
        CompositionLocalProvider(LocalGlass provides glass, com.skarif.kairos.ui.motion.LocalPageOpenedAt provides openedAt) {
            // Wallpaper and page are recorded together, so the small title bar blurs both, as the dock does.
            // Always, not only while the bar shows: the change-over was a hitch in the middle of a scroll.
            Box(
                Modifier.matchParentSize().drawWithContent {
                    if (glass.title != null && shared == null) {
                        source.record { this@drawWithContent.drawContent() }
                        drawLayer(source)
                    } else drawContent()
                },
            ) {
                // Offscreen: the backdrop is rendered into its own texture and only re-rendered when it
                // changes (motion tick, new cover). Without it Android re-executes all of its full-screen
                // draws on every frame of anything on top, such as a scrolling list, even while it is still.
                // The light theme has that picture already, for its bars.
                Box(
                    if (shared != null) Modifier.matchParentSize().drawBehind { if (!back.pagesHidden) drawLayer(shared) }
                    else Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.backdrop { if (back.pagesHidden) 0f else 1f },
                )
                Box(Modifier.matchParentSize(), content = content)
            }
            if (glass.title != null) GlassTitleBar(glass)
        }
    }
}

/** [hue] made fuller and as bright as [top]. A dark yellow looks olive, so yellows lean to gold. */
internal fun richTint(hue: Color, top: Float): Color {
    val most = maxOf(hue.red, hue.green, hue.blue)
    val least = minOf(hue.red, hue.green, hue.blue)
    if (most - least < 0.08f) return Color(top * 0.8f, top * 0.8f, top * 0.8f) // a grey cover stays grey
    val low = least * 0.7f
    fun full(v: Float) = ((v - low) / (most - low) * top).coerceIn(0f, 1f)
    val gold = if (hue.red >= hue.green && hue.green > hue.blue) 0.86f else 1f
    return Color(full(hue.red), full(hue.green) * gold, full(hue.blue))
}

/** How full the glass's colour gets: fuller than this a red or a green one glows beside the page. */
private const val GLASS_COLOUR = 0.55f

/**
 * The dark theme's glass: a deep tone of [hue]. Grey laid over a coloured page takes its colour out and looks dirty; this has the
 * page's own. [light] is how bright it looks (all hues the same, so white words read as well on yellow as on blue). A grey hue stays grey.
 */
internal fun deepGlass(hue: Color, light: Float): Color {
    val most = maxOf(hue.red, hue.green, hue.blue)
    val range = most - minOf(hue.red, hue.green, hue.blue)
    if (range < 0.08f) return Color(light, light, light)
    val full = minOf(range / most, GLASS_COLOUR)
    fun tone(v: Float) = 1f - full * (most - v) / range
    // A dark yellow looks olive: it leans to gold.
    val gold = if (hue.red >= hue.green && hue.green > hue.blue) 1f - 0.12f * (hue.green - hue.blue) / range else 1f
    val r = tone(hue.red); val g = tone(hue.green) * gold; val b = tone(hue.blue)
    val k = light / (0.2126f * r + 0.7152f * g + 0.0722f * b)
    return Color((r * k).coerceAtMost(1f), (g * k).coerceAtMost(1f), (b * k).coerceAtMost(1f))
}

/** Draws the backdrop behind this element. [alpha] is read while drawing. */
@Composable
fun Modifier.backdrop(alpha: () -> Float = { 1f }): Modifier {
    val c = P.colors
    val state = LocalBackdrop.current
    // The light theme's page: the same picture by day, without the shade the dark theme lays over it.
    val day = com.skarif.kairos.ui.theme.LocalTopLayer.current != null
    val litPictures = litPictures()
    return drawWithCache {
        val step = 20.dp.toPx().toInt().coerceAtLeast(4)
        // Light dots on dark, grey on light: the old grey dots read as noise on a dark page.
        val tile = dotTile(step, 1.1.dp.toPx(), c.fixed.dots)
        val dots = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        // Fine grain for the frosted Gradient: what makes it read as frosted glass, not flat colour.
        val grain = ShaderBrush(ImageShader(grainTile(c.fixed.dark), TileMode.Repeated, TileMode.Repeated))
        // (The saturation boost that keeps the cover colours vivid under the theme wash is baked
        // into the cover bitmap, see KeepBackdrop.)
        // Pure black is the theme with the darkest wash; keep enough contrast while letting colour waves show.
        val pure = c.fixed.bg == Color.Black
        // With no cover to take colour from, the theme accent tints the page instead (not on pure black, whose point is no light).
        val ambient = ambientTints(c.fixed.accent)
        onDrawBehind {
            val a = alpha().coerceIn(0f, 1f)
            if (a <= 0f) return@onDrawBehind
            drawRect(c.fixed.bg, alpha = a)
            val cur = state.current
            val hasCover = cur != null || state.previous != null
            // (The light theme is never pure black: with nothing playing its page was, under white cards.)
            if (state.enabled && state.mode != BackgroundMode.SOLID && (hasCover || !pure || day)) {
                val f = state.fade.value
                // The colour layers only, a little under full strength; the page colour shows through (no extra veil).
                val lit = litPictures && hasCover && (state.mode == BackgroundMode.SCENE || state.mode == BackgroundMode.BLUR || state.mode == BackgroundMode.ARTWORK || state.mode == BackgroundMode.IMAGE)
                val strength = if (lit) shadeStrength(state.glow, state.veil) else 0f
                val ca = if (lit) a else a * COLOUR_STRENGTH
                val t = state.phase
                /** A picture, and over it its own shade. */
                fun lay(img: ImageBitmap, alpha: Float, draw: DrawScope.(ImageBitmap, Float, ColorFilter?) -> Unit) {
                    draw(img, alpha, if (state.mode == BackgroundMode.SCENE) state.wallColor else null)
                    val most = (if (state.mode == BackgroundMode.SCENE) SCENE_MOST else COVER_MOST) * strength.coerceAtMost(1.5f) * alpha
                    if (most > 0f) draw(img, 1f, shadeOf(if (state.mode == BackgroundMode.SCENE) SCENE_FROM else COVER_FROM, most))
                }
                if (hasCover) {
                    when (state.mode) {
                        // Still looks: the cover (or the chosen picture) as it is, or just its colours as a gradient.
                        // The old look stays at full strength and the new one fades in on top: fading both
                        // at once would let the page colour show through halfway.
                        BackgroundMode.ARTWORK, BackgroundMode.IMAGE -> {
                            state.older?.let { lay(it, ca, filling) }
                            state.previous?.let { lay(it, ca * state.previousBase, filling) }
                            cur?.let { lay(it, ca * f, filling) }
                        }
                        BackgroundMode.GRADIENT -> {
                            // Still: always drawn at the same moment of its old drift.
                            state.previousTints?.let { drawFrostedGradient(it, ca * state.previousBase * (1f - f), 0f, c.fixed.dark, state.glow) }
                            state.tints?.let { drawFrostedGradient(it, ca * f, 0f, c.fixed.dark, state.glow) }
                            drawRect(grain, alpha = ca * (if (c.fixed.dark) 0.55f else 0.4f))
                        }
                        BackgroundMode.AURORA -> {
                            state.previousTints?.let { drawOrbit(it, ca * state.previousBase * (1f - f), t, c.fixed.dark, state.glow, state.pulse) }
                            state.tints?.let { drawOrbit(it, ca * f, t, c.fixed.dark, state.glow, state.pulse) }
                        }
                        // It melts from one song's colours to the next by itself.
                        BackgroundMode.SCENE -> state.wall?.let { lay(it, a * f, filling) }
                        // Solid has nothing to draw over the page colour (and the branch above skips it).
                        BackgroundMode.SOLID -> Unit
                        BackgroundMode.BLUR -> {
                            // Still, no drift: the soft cover spread a little past the screen, as on the share card.
                            state.older?.let { lay(it, ca, softly) }
                            state.previous?.let { lay(it, ca * state.previousBase, softly) }
                            cur?.let { lay(it, ca * f, softly) }
                        }
                    }
                } else {
                    drawTints(ambient, ca, t, c.fixed.dark, state.glow, 0.75f)
                }
                // Each look gets its own share of the veil, so they don't all fade into the same wash:
                // a picture needs the least, the drifting blur (the busiest) the most.
                val lookVeil = when (state.mode) {
                    BackgroundMode.ARTWORK, BackgroundMode.IMAGE -> 0.45f
                    BackgroundMode.SCENE -> if (c.fixed.dark) 0.22f else 0.15f // its nights are dark already, and its days bright
                    BackgroundMode.GRADIENT -> 0.7f
                    BackgroundMode.AURORA -> 0.5f
                    // Blur is shaded like the share card (see below), so only a trace of the veil.
                    BackgroundMode.BLUR -> 0.15f
                    else -> 1f
                }
                // White text lies right on the wallpaper, and its suns and moons are bright.
                if (c.fixed.dark && !day && !lit && state.mode == BackgroundMode.SCENE) drawRect(Color.Black, alpha = (a * 0.1f * state.veil).coerceIn(0f, 0.9f))
                if (lit) {
                    // Settings above what they come with: a plain wash of the theme on top.
                    if (strength > 1f) drawRect(c.fixed.veil, alpha = (a * 0.3f * (strength - 1f)).coerceIn(0f, 1f))
                    val foot = if (state.mode == BackgroundMode.SCENE) 0f else COVER_FOOT * ((state.luma - 0.3f) / 0.3f).coerceIn(0f, 1f) * strength.coerceAtMost(1.5f)
                    if (foot > 0f) drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = foot)), alpha = a)
                } else if (c.fixed.dark) {
                    // A thin veil so the cover's colour can bloom through. It stays heavier only at
                    // the top and bottom edges, where the status bar, titles and dock need contrast.
                    // glow 0.5 keeps the constants as they are (default is a little lower, so a little heavier); 1 leaves only a trace, 0 doubles them.
                    val k = (0.15f + 1.7f * (1f - state.glow)) * lookVeil * state.veil * (if (day) 0.4f else 1f)
                    val mid = (if (pure) VEIL_MID_PURE else VEIL_MID) * k
                    val edge = VEIL_EDGE * k
                    drawRect(
                        Brush.verticalGradient(
                            0f to c.fixed.veil.copy(alpha = (c.fixed.veil.alpha * edge).coerceIn(0f, 1f)),
                            0.45f to c.fixed.veil.copy(alpha = (c.fixed.veil.alpha * mid).coerceIn(0f, 1f)),
                            1f to c.fixed.veil.copy(alpha = (c.fixed.veil.alpha * edge).coerceIn(0f, 1f)),
                        ),
                        alpha = a,
                    )
                } else drawRect(c.fixed.veil, alpha = (a * VEIL_LIGHT * lookVeil * state.veil * (0.15f + 1.7f * (1f - state.glow))).coerceIn(0f, 1f))
                if (day) {
                    // The words on the page are white. So a dark cover is made brighter, a pale one deeper in the song's own colour
                    // (multiplied: a plain shade would only make it beige), and a clear wash of that colour lights up the blacks.
                    val pale = ((state.luma - 0.25f) / 0.25f).coerceIn(0f, 1f)
                    val lift = 0.15f * (1f - pale)
                    if (lift > 0f) drawRect(Color(lift, lift, lift), alpha = a, blendMode = BlendMode.ColorDodge)
                    val rich = richTint(state.tintNow ?: c.fixed.accent, 0.66f - 0.04f * pale)
                    if (pale > 0f) drawRect(androidx.compose.ui.graphics.lerp(Color.White, rich, 0.8f * pale), alpha = a, blendMode = BlendMode.Multiply)
                    drawRect(rich, alpha = a * 0.36f)
                    // Calmer: some of the colour taken out, its light left alone. More light here instead made a red cover glare.
                    if (BlendMode.Saturation.isSupported()) drawRect(Color.Gray, alpha = a * DAY_CALM, blendMode = BlendMode.Saturation)
                    drawRect(Color.White, alpha = a * 0.05f)
                }
                // Blur on Stage: clear at the top, deeper toward the bottom, and a soft vignette
                // that pulls the eye to the middle, like a lens. On all: a whisper of film grain, which also
                // hides the banding a stretched blur shows on big screens.
                if (state.mode == BackgroundMode.BLUR && hasCover) {
                    if (c.fixed.dark && !day && !lit) {
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = (0.06f * state.veil).coerceIn(0f, 1f)),
                                0.55f to Color.Black.copy(alpha = (0.16f * state.veil).coerceIn(0f, 1f)),
                                1f to Color.Black.copy(alpha = (0.52f * state.veil).coerceIn(0f, 1f)),
                            ), alpha = a,
                        )
                        drawRect(
                            Brush.radialGradient(
                                0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = (0.42f * state.veil).coerceIn(0f, 1f)),
                                center = center, radius = size.maxDimension * 0.75f,
                            ), alpha = a,
                        )
                    }
                    when (state.effect) {
                        // Soft: a faint studio light from above, so the page looks lit rather than flat.
                        com.skarif.kairos.data.BlurEffect.SOFT -> {
                            drawRect(
                                Brush.radialGradient(
                                    0f to Color.White.copy(alpha = if (c.fixed.dark) 0.07f else 0.05f), 1f to Color.Transparent,
                                    center = Offset(size.width * 0.5f, -size.height * 0.08f), radius = size.maxDimension * 0.7f,
                                ), alpha = a,
                            )
                            // Enough grain to see: the surface is what makes a blur read as glass.
                            drawRect(grain, alpha = a * 0.5f)
                        }
                        else -> drawRect(grain, alpha = a * (if (c.fixed.dark) 0.32f else 0.22f))
                    }
                }
                // Settings > Background > Veil above 100%: a plain wash of the theme colour on top, so the
                // slider's upper half visibly calms every look (the built-in veils above are light by design).
                if (state.veil > 1f) drawRect(c.fixed.bg, alpha = (a * 0.55f * (state.veil - 1f)).coerceIn(0f, 1f))
            }
            // The dot pattern is for the plain looks; over a picture or the ribbons it flattened every
            // look into the same dotted wash.
            if (state.mode == BackgroundMode.SOLID || !state.enabled) drawRect(dots, alpha = a)
        }
    }
}

/** The dark theme shows its pictures as bright as they are. Not Stage: a dark stage is its look. The light theme has a way of its own. */
@Composable
private fun litPictures() = P.colors.dark && com.skarif.kairos.ui.theme.LocalTopLayer.current == null && P.style.template != com.skarif.kairos.data.AppTemplate.STAGE

/** A finished background look: the bitmap to draw, the glow colours, how bright it is, and which look it is for. */
private class Built(val image: ImageBitmap, val tints: CoverTints, val luma: Float, val mode: BackgroundMode)

/** The picture filling the screen, centred and cropped (not stretched), without any drift. */
internal fun DrawScope.drawStill(img: ImageBitmap, alpha: Float, filter: ColorFilter? = null) {
    if (alpha <= 0f) return
    val k = maxOf(size.width / img.width, size.height / img.height)
    val w = (img.width * k).toInt()
    val h = (img.height * k).toInt()
    clipRect {
        drawImage(
            img, dstOffset = IntOffset(((size.width - w) / 2f).toInt(), ((size.height - h) / 2f).toInt()),
            dstSize = IntSize(w, h), alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.Medium,
        )
    }
}

/** Blur: the softened cover filling the screen, centred and no larger than it must be, so as many of its shapes as possible show (still). */
private fun DrawScope.drawSoftCover(img: ImageBitmap, alpha: Float, filter: ColorFilter? = null) {
    if (alpha <= 0f) return
    val side = maxOf(size.width, size.height)
    clipRect {
        drawImage(
            img, dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
            dstSize = IntSize(side.toInt(), side.toInt()), alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.High,
        )
    }
}

private val filling: DrawScope.(ImageBitmap, Float, ColorFilter?) -> Unit = { img, alpha, filter -> drawStill(img, alpha, filter) }
private val softly: DrawScope.(ImageBitmap, Float, ColorFilter?) -> Unit = { img, alpha, filter -> drawSoftCover(img, alpha, filter) }

/**
 * Gradient: the cover's colours as a slowly moving frosted wash. A soft top-to-bottom gradient with
 * three large colour pools drifting over it on long, unrelated loops (so it never visibly repeats),
 * and a fine grain on top (drawn by the caller) that gives it the look of frosted glass.
 */
private fun DrawScope.drawFrostedGradient(t: CoverTints, alpha: Float, time: Float, dark: Boolean, glow: Float) {
    if (alpha <= 0f) return
    val tau = 2f * PI.toFloat()
    val k = (if (dark) 0.78f else 0.82f) * alpha * (0.6f + 0.4f * glow)
    val w = size.width
    val h = size.height
    // A mesh gradient: a deep base in the cover's own colours, then four large soft pools placed like
    // a studio backdrop (key colour high on one side, the second colour across from it, a third low),
    // so the colours meet in smooth curves instead of a straight top-to-bottom fade.
    val deep = if (dark) 0.55f else 0f
    fun shade(c: Color) = if (dark) lerp(c, Color.Black, deep) else lerp(c, Color.White, 0.25f)
    drawRect(Brush.linearGradient(listOf(shade(t.a).copy(alpha = k), shade(t.c).copy(alpha = k)), Offset(0f, 0f), Offset(w, h)))
    val r = maxOf(w, h) * 0.7f
    val pools = listOf(
        Triple(t.a, Offset(w * (0.12f + 0.06f * sin(time * tau / 23f)), h * (0.18f + 0.05f * sin(time * tau / 17f + 1f))), 1f),
        Triple(t.b, Offset(w * (0.95f + 0.05f * sin(time * tau / 19f + 2f)), h * (0.48f + 0.06f * sin(time * tau / 29f + 0.5f))), 0.9f),
        Triple(t.c, Offset(w * (0.2f + 0.08f * sin(time * tau / 31f + 4f)), h * (0.95f + 0.03f * sin(time * tau / 13f + 3f))), 0.85f),
        Triple(lerp(t.a, t.b, 0.5f), Offset(w * 0.55f, h * 0.62f), 0.45f),
    )
    for ((color, centre, weight) in pools) {
        drawCircle(Brush.radialGradient(0f to color.copy(alpha = k * weight), 0.6f to color.copy(alpha = k * weight * 0.35f), 1f to Color.Transparent, center = centre, radius = r), r, centre)
    }
    // A soft diagonal sheen, like light across frosted glass.
    drawRect(
        Brush.linearGradient(
            0.25f to Color.Transparent, 0.42f to Color.White.copy(alpha = (if (dark) 0.05f else 0.12f) * alpha), 0.6f to Color.Transparent,
            start = Offset(0f, 0f), end = Offset(w, h),
        ),
    )
    // Edges settle into shadow (dark) or light (light), so the colour seems to glow from within.
    drawRect(
        Brush.radialGradient(
            0.5f to Color.Transparent, 1f to (if (dark) Color.Black.copy(alpha = 0.38f * alpha) else Color.White.copy(alpha = 0.22f * alpha)),
            center = Offset(w / 2f, h * 0.45f), radius = maxOf(w, h) * 0.8f,
        ),
    )
}

/**
 * Aurora: two glowing orbs circling each other like a pair of stars, seen a little from above (so
 * the orbit is an ellipse and the nearer orb is bigger and brighter), with their light reflected
 * from beneath: wide soft pools of each orb's colour along the bottom of the screen that follow
 * them as they go round. One turn takes 36 s at full speed; the beat makes them swell slightly.
 */
private fun DrawScope.drawOrbit(t: CoverTints, alpha: Float, time: Float, dark: Boolean, glow: Float, pulse: Float) {
    if (alpha <= 0f) return
    val tau = 2f * PI.toFloat()
    val w = size.width
    val h = size.height
    val strength = (if (dark) 0.9f else 0.65f) * (0.5f + 0.5f * glow) * alpha * (1f + PULSE_GAIN * pulse)
    val centre = Offset(w * 0.5f, h * 0.42f)
    val orbitX = w * 0.30f
    val orbitY = h * 0.07f
    val angle = time * tau / 36f
    // In the dark theme light adds up (like light in space); in the light theme it's a gentle wash.
    val blend = if (dark) BlendMode.Plus else BlendMode.SrcOver
    val core = minOf(w, h) * 0.34f
    for ((i, color) in listOf(t.a, t.b).withIndex()) {
        val a = angle + i * PI.toFloat()
        val depth = (sin(a) + 1f) / 2f // 1 = in front, 0 = behind
        val p = Offset(centre.x + orbitX * kotlin.math.cos(a), centre.y + orbitY * sin(a))
        val size = core * (0.78f + 0.32f * depth) * (1f + 0.06f * pulse)
        val bright = strength * (0.6f + 0.4f * depth)
        // Wide halo, then the bright body of the orb.
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = bright * 0.35f), Color.Transparent), p, size * 2.6f), size * 2.6f, p, blendMode = blend)
        drawCircle(
            Brush.radialGradient(0f to color.copy(alpha = bright), 0.45f to color.copy(alpha = bright * 0.55f), 1f to Color.Transparent, center = p, radius = size),
            size, p, blendMode = blend,
        )
        // Its light on the "floor": a flattened pool at the bottom, under the orb.
        val floor = Offset(p.x, h * 1.02f)
        val fr = w * 0.75f
        drawOval(
            Brush.radialGradient(listOf(color.copy(alpha = bright * 0.55f), Color.Transparent), floor, fr),
            topLeft = Offset(floor.x - fr, floor.y - fr * 0.45f), size = Size(fr * 2f, fr * 0.9f), blendMode = blend,
        )
    }
}

/** A small tile of random grain: light specks in the dark theme, dark ones in the light theme. */
private fun grainTile(dark: Boolean): ImageBitmap = if (dark) grainOnDark else grainOnLight
// Made once and kept (36 KB each): every page that opened made its own again.
private val grainOnDark by lazy { bakeGrain(true) }
private val grainOnLight by lazy { bakeGrain(false) }
/** The same grain, for the light theme's frosted white. */
internal val frostGrain by lazy { ImageShader(grainOnLight, TileMode.Repeated, TileMode.Repeated) }

private fun bakeGrain(dark: Boolean): ImageBitmap {
    val side = 96
    val px = IntArray(side * side)
    val rnd = java.util.Random(7)
    for (i in px.indices) {
        val v = rnd.nextInt(256)
        val a = (rnd.nextFloat() * rnd.nextFloat() * 38).toInt()
        px[i] = if (dark) android.graphics.Color.argb(a, 255, 255, 255) else android.graphics.Color.argb(a, v / 4, v / 4, v / 4)
    }
    return Bitmap.createBitmap(px, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Three glow colours: the cover's main hue, a second and a third. */
@Stable
class CoverTints(val a: Color, val b: Color, val c: Color = b) {
    /** The same colours with their saturation scaled by [k] (1 = unchanged). */
    fun saturated(k: Float): CoverTints {
        fun s(x: Color): Color {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(x.toArgb(), hsv)
            hsv[1] = (hsv[1] * k).coerceIn(0f, 1f)
            return Color(android.graphics.Color.HSVToColor((x.alpha * 255).toInt(), hsv))
        }
        return CoverTints(s(a), s(b), s(c))
    }
}

/**
 * Settings > Background > Blur (0..1) as the Blur look's sample size: fewer pixels, softer. Geometric, so
 * every step of the slider looks like the same amount of change: 0 = 320 px (the cover nearly sharp),
 * 0.5 (the default) = 94 px, 1 = 28 px (soft forms; fewer pixels left only a colour gradient).
 */
internal fun blurSide(blur: Float): Int = (320.0 * Math.pow(28.0 / 320.0, blur.coerceIn(0f, 1f).toDouble())).toInt().coerceIn(28, 320)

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
    lastDots?.let { (k, tile) -> if (k == Triple(step, radius, color)) return tile }
    val bmp = Bitmap.createBitmap(step, step, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.argb((color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt()) }
    canvas.drawCircle(step / 2f, step / 2f, radius, paint)
    return bmp.asImageBitmap().also { lastDots = Triple(step, radius, color) to it }
}

/** The dots drawn last: the same for every page until the theme changes. */
private var lastDots: Pair<Triple<Int, Float, Color>, ImageBitmap>? = null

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

/** [img] with HSV value remapped from 0..1 to [floor]..1: hue and saturation stay, darkness goes. */
/** The still Blur: a small, well-softened cover (see BackgroundMode.BLUR). Shared with the lyric share card. */
internal const val BLUR_STILL_SIDE = 64
internal const val BLUR_STILL_RADIUS = 1

/** Light theme Blur and Artwork: [img] in light tones of its own colours, so dark text reads on it. */
internal fun lightened(img: ImageBitmap): ImageBitmap {
    val w = img.width
    val h = img.height
    val px = IntArray(w * h)
    img.readPixels(px)
    val cast = BlurEffects.cast(px)
    for (i in px.indices) px[i] = BlurEffects.light(px[i], cast)
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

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

/** The Blur background's soft cover at [blur] (0..1, the Amount setting), as the app draws it, without its effect. The lyric video uses it. */
internal fun stillBlur(art: Bitmap, blur: Float): ImageBitmap {
    val side = blurSide(blur)
    return saturated(smoothedUp(blurredTiny(art, side = side, radius = BLUR_STILL_RADIUS), maxOf(BLUR_SMOOTH_SIDE, side * 2)), 1.15f)
}

/** Runs [f] over [img]'s pixels (square) and returns the result as a new picture, [side] px wide. */
private fun withPixels(img: ImageBitmap, side: Int = img.width, f: (IntArray, Int) -> IntArray): ImageBitmap {
    val b = img.asAndroidBitmap()
    val n = b.width
    val px = IntArray(n * n)
    b.getPixels(px, 0, n, 0, 0, n, n)
    return Bitmap.createBitmap(f(px, n), side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** The still Blur is drawn from this size: big enough that a full screen shows no blocks. */
private const val BLUR_SMOOTH_SIDE = 256

/** The same behind a glass surface, whose small bumps and drops need more pixels (about 6 MB a picture). */
private const val GLASS_SIDE = 1200

/**
 * [img] (square) scaled up to [side] and smoothed with a light blur there, which only rounds off the
 * steps between the small picture's pixels: the shapes stay as they were. A ±1 dither stops the dark
 * gradients from banding once the screen stretches it again.
 */
internal fun smoothedUp(img: ImageBitmap, side: Int): ImageBitmap {
    val big = Bitmap.createScaledBitmap(img.asAndroidBitmap(), side, side, true)
    val px = IntArray(side * side)
    big.getPixels(px, 0, side, 0, 0, side, side)
    val tmp = IntArray(px.size)
    val r = maxOf(1, side / img.width) // about one small pixel
    repeat(2) {
        boxPass(px, tmp, side, r, horizontal = true)
        boxPass(tmp, px, side, r, horizontal = false)
    }
    val rnd = java.util.Random(7)
    for (i in px.indices) {
        val d = rnd.nextInt(3) - 1
        if (d == 0) continue
        val p = px[i]
        val rr = (((p shr 16) and 255) + d).coerceIn(0, 255)
        val g = (((p shr 8) and 255) + d).coerceIn(0, 255)
        val b = ((p and 255) + d).coerceIn(0, 255)
        px[i] = (p and 0xFF000000.toInt()) or (rr shl 16) or (g shl 8) or b
    }
    if (big !== img.asAndroidBitmap()) big.recycle()
    return Bitmap.createBitmap(px, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** One way of a blur over a picture [w] wide and [h] high. */
/** About two passes of [boxPass] with radius 1 over an opaque picture, but several times faster: 1 4 6 4 1 each way, two colours at once. [half] is half as soft: 0 2 12 2 0. */
internal fun lightBlur(px: IntArray, tmp: IntArray, w: Int, h: Int, half: Boolean = false) {
    val far = if (half) 0 else 1; val near = if (half) 2 else 4; val mid = if (half) 12 else 6
    fun pass(src: IntArray, dst: IntArray, step: Int, across: Boolean) {
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val at = if (across) x else y
            val last = if (across) w - 1 else h - 1
            val b = if (at >= 1) i - step else i; val a = if (at >= 2) b - step else b
            val d = if (at < last) i + step else i; val e = if (at < last - 1) d + step else d
            val p = src[a]; val q = src[b]; val r = src[i]; val s = src[d]; val t = src[e]
            val redBlue = far * ((p and 0xFF00FF) + (t and 0xFF00FF)) + near * ((q and 0xFF00FF) + (s and 0xFF00FF)) + mid * (r and 0xFF00FF) + 0x80008
            val green = far * ((p and 0xFF00) + (t and 0xFF00)) + near * ((q and 0xFF00) + (s and 0xFF00)) + mid * (r and 0xFF00) + 0x800
            dst[i] = 0xFF000000.toInt() or (redBlue ushr 4 and 0xFF00FF) or (green ushr 4 and 0xFF00)
        }
    }
    pass(px, tmp, 1, true)
    pass(tmp, px, w, false)
}

internal fun boxPass(src: IntArray, dst: IntArray, w: Int, r: Int, horizontal: Boolean, h: Int = w) {
    val win = 2 * r + 1
    val n = if (horizontal) w else h
    for (line in 0 until if (horizontal) h else w) {
        // Half a step up, so that it rounds: cut off, each pass took half a level of light, and a background goes through four to eight.
        var a = win / 2; var rr = a; var g = a; var b = a
        fun at(i: Int): Int {
            val k = i.coerceIn(0, n - 1)
            return if (horizontal) src[line * w + k] else src[k * w + line]
        }
        for (i in -r..r) { val p = at(i); a += p ushr 24; rr += (p shr 16) and 255; g += (p shr 8) and 255; b += p and 255 }
        for (i in 0 until n) {
            val o = if (horizontal) line * w + i else i * w + line
            dst[o] = ((a / win) shl 24) or ((rr / win) shl 16) or ((g / win) shl 8) or (b / win)
            val add = at(i + r + 1); val sub = at(i - r)
            a += (add ushr 24) - (sub ushr 24)
            rr += ((add shr 16) and 255) - ((sub shr 16) and 255)
            g += ((add shr 8) and 255) - ((sub shr 8) and 255)
            b += (add and 255) - (sub and 255)
        }
    }
}
