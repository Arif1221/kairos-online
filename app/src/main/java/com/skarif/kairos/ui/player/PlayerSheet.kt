package com.skarif.kairos.ui.player

import com.skarif.kairos.ui.components.frostBar
import androidx.compose.ui.graphics.layer.drawLayer
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.components.LocalAppLayer
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.isRadio
import com.skarif.kairos.ui.components.drawFrost
import com.skarif.kairos.ui.components.frostTint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.sign
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.first
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.backdrop
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.motion.Swipe
import com.skarif.kairos.ui.screens.LyricsPane
import com.skarif.kairos.ui.screens.NowPlayingPane
import com.skarif.kairos.ui.screens.QueuePane
import com.skarif.kairos.ui.screens.rememberCoverNow
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skarif.kairos.data.PlayerLayout
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.data.VisualizerStyle
import com.skarif.kairos.perf.PerfLog
import com.skarif.kairos.ui.LyricsState
import com.skarif.kairos.ui.motion.PlayerMotion
import com.skarif.kairos.ui.screens.LocalPlayerVisible
import com.skarif.kairos.ui.screens.PlayerMenu
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

enum class PlayerPage { MAIN, LYRICS, QUEUE }

/**
 * The cover's sideways offset. Unlike an Animatable it can be moved *synchronously* during
 * composition: when a new song arrives, the offset is corrected in the same frame the new covers
 * are drawn in. With an Animatable the correction ran one frame later, so for one frame the middle
 * slot showed the wrong cover (the flash on swipe) or the new cover centred (the jump on Next).
 */
@Stable
class SkipOffset {
    var value by mutableFloatStateOf(0f)
        private set
    /** Speed of the running slide, px/s, so a correction can carry it on. */
    var velocity = 0f
        private set
    private var job: Job? = null
    /** True while a slide runs, so heavy work (the recolour) can wait for it. */
    var running by mutableStateOf(false)
        private set

    /** Stops any slide and sets the offset now. Safe to call from composition or a gesture. */
    fun snapNow(x: Float) { stop(); value = x; velocity = 0f }

    /** Stops the running slide (its coroutine ends), keeping where it is and how fast it went. */
    fun stop() { job?.cancel(); job = null; running = false }

    /** Moves the offset by [dx] now, stopping the running slide; the caller restarts it. */
    fun shiftNow(dx: Float) { stop(); value += dx }

    suspend fun animateTo(target: Float, spec: AnimationSpec<Float>, initialVelocity: Float = velocity) {
        stop()
        val me = currentCoroutineContext()[Job]
        job = me
        running = true
        try {
            animate(value, target, initialVelocity, spec) { v, vel -> value = v; velocity = vel }
            velocity = 0f
        } finally {
            if (job === me) { job = null; running = false }
        }
    }
}

/**
 * The player is one surface with a single [progress]: 0 is the mini player above the dock,
 * 1 is full screen. Fingers, buttons and the back gesture all move the same number, so the
 * mini player, the cover and the full player are always one connected thing.
 */
@Stable
class PlayerController(private val scope: CoroutineScope) {
    val progress = Animatable(0f)
    var page by mutableStateOf(PlayerPage.MAIN)
    /** Sideways offset of the cover while swiping between songs. */
    val skipX = SkipOffset()
    /**
     * A cover swipe changed song and is waiting for the new song to arrive: -1 next, 1 previous while
     * the cover is still sliding; -2 / 2 once the slide has finished.
     */
    internal var pendingSkip = 0
    /** Video defaults to filling/cropping the cover; double-tap switches to fit-the-whole-frame. */
    var videoFill by mutableStateOf(true)
    /** The video has the whole screen, see [VideoFullHost]. */
    var videoFull by mutableStateOf(false)
    /** A full-page scene is showing: its sky is dark in every theme, so the status bar needs light icons. */
    var sceneTop by mutableStateOf(false)
    /** Full-screen lyrics have hidden their header, and with it the small cover. */
    var coverAway by mutableStateOf(false)
    /** Vinyl mode: the cover becomes a spinning record (long-press the cover). */
    var vinyl by mutableStateOf(false)
    /** The record's angle in degrees. Read only while drawing. */
    var vinylAngle by mutableFloatStateOf(0f)
    /** True while a finger turns the record; the motor lets go meanwhile. */
    internal var vinylHeld = false
    /** Platter speed in degrees a second, kept across play/pause so it spins up and down smoothly. */
    internal var vinylSpeed = 0f
    /** Width of the hero cover, one swipe step. Set by the sheet. */
    internal var coverWidth = 1f
    /** Scroll of the full player, so the cover scrolls with the page. */
    val mainScroll = ScrollState(0)
    /** Pixels between collapsed and expanded, so a drag of N pixels moves the sheet N pixels. */
    internal var rangePx = 1f

    val isOpen: Boolean get() = progress.targetValue > 0.5f

    /** True while a finger is moving the player. */
    var dragging by mutableStateOf(false)
        private set
    /** How far the mini player is pulled down (px): far enough and let go clears what's playing. */
    var clearPull by mutableFloatStateOf(0f)

    /** Where the current drag started, to measure it against the shared swipe rule. */
    private var dragStart: Float? = null
    /** Screen density, set by the sheet, for the swipe rule. */
    internal var density = 1f

    // Only one animation drives the player at a time; a new one replaces the old.
    private var job: Job? = null
    private fun run(block: suspend CoroutineScope.() -> Unit) {
        job?.cancel()
        job = scope.launch(block = block)
    }

    /** Asks the sheet to build the full player now (before it is visible). */
    var warmRequested by mutableStateOf(false)
    /** The full player has been built at least once. */
    var pagesBuilt by mutableStateOf(false)

    fun expand(to: PlayerPage = PlayerPage.MAIN) {
        // Already open or opening on this page (a double tap on the dock or mini player): leave the
        // running spring alone; restarting it would drop its velocity and stutter.
        if (isOpen && page == to && !dragging) return
        page = to
        run {
            // First open since the app started: build the player while it is still closed, let
            // two frames pass, then start the spring. Building it inside the animation's first
            // frame is what made it skip from closed to almost open.
            if (!pagesBuilt) {
                warmRequested = true
                withTimeoutOrNull(800) { snapshotFlow { pagesBuilt }.first { it } }
                withFrameNanos { }
                withFrameNanos { }
            }
            progress.animateTo(1f, Motion.sheet())
        }
    }

    fun collapse() = run {
        dragging = false
        progress.animateTo(0f, Motion.sheet())
        page = PlayerPage.MAIN
        mainScroll.scrollTo(0)
    }

    fun dragBy(dyPx: Float) {
        if (!dragging) dragStart = progress.value
        dragging = true
        job?.cancel()
        // Undispatched: the snap happens now, in order, never after a later settle().
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.snapTo((progress.value - dyPx / rangePx).coerceIn(0f, 1f))
        }
    }

    /** Predictive back: the sheet follows the back gesture down, up to a third of the way. */
    fun backProgress(fraction: Float) {
        dragging = true
        job?.cancel()
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(1f - 0.33f * fraction.coerceIn(0f, 1f)) }
    }

    /** The back gesture was cancelled: spring back open. */
    fun backCancel() {
        dragging = false
        run { progress.animateTo(1f, Motion.sheet()) }
    }

    /**
     * Ends a drag with the shared swipe rule ([Swipe]): from open, 72 dp down or a flick closes;
     * from closed, 72 dp up or a flick opens. Anything less springs back. Not after a drag
     * (a half-open player left behind), whichever side is closer.
     */
    fun settle(velocityY: Float) {
        val start = dragStart
        dragging = false
        dragStart = null
        val movedDownPx = start?.let { (it - progress.value) * rangePx } ?: 0f
        val dir = Swipe.decide(movedDownPx, velocityY, density) // 1 = down
        val target = when {
            start == null -> if (progress.value > 0.5f) 1f else 0f
            start > 0.5f -> if (dir == 1) 0f else 1f
            else -> if (dir == -1) 1f else 0f
        }
        run {
            progress.animateTo(target, Motion.sheet(), initialVelocity = -velocityY / rangePx)
            if (target == 0f) { page = PlayerPage.MAIN; mainScroll.scrollTo(0) }
        }
    }
}

val LocalPlayer = staticCompositionLocalOf<PlayerController> { error("No player") }

/** Places a child at a rectangle computed at layout time, so moving it never recomposes. */
private fun Modifier.placeAt(rect: () -> Rect): Modifier = layout { measurable, constraints ->
    val r = rect()
    val w = r.width.roundToInt().coerceAtLeast(1)
    val h = r.height.roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
}

/** How far open the sheet is when its own background has faded in and covers the mini player's glass. */
private const val BACK_IN = 0.5f

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)

/**
 * The player layer. Sits above every page; [miniBottomPx] is how far above the screen's bottom
 * edge the mini player rests (higher when the dock is showing).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerSheet(
    vm: MainViewModel,
    ctrl: PlayerController,
    /** Read while placing and drawing, not here: read here, its glide to another page rebuilt the whole player on every frame. */
    miniBottomPx: () -> Float,
    /** Kairos: 1 = the mini player rests on the bottom panel and has no glass of its own, 0 = it floats as a card. */
    inPanel: () -> Float,
    onAlbum: (Long) -> Unit,
    onOpenCollection: (String) -> Unit,
    onSleep: () -> Unit,
    onEqualizer: () -> Unit,
    onSound: () -> Unit,
    onMoods: () -> Unit,
    onSaveQueue: () -> Unit,
) {
    val c = P.colors
    val song by vm.currentSong.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val art by vm.artwork.collectAsStateWithLifecycle()
    val wantsVideo by vm.wantsVideo.collectAsStateWithLifecycle()
    val s = song
    LaunchedEffect(s == null) { if (s == null) ctrl.progress.snapTo(0f) }
    if (s == null) return
    // Cleared: the player slides away with its last song still on it, not cut off.
    if (now.queueSize == 0) LaunchedEffect(Unit) { ctrl.collapse() }

    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    // Classic: the cover is a full-width hero. Card: an inset rounded square (see CoverLayout).
    val playerSettings by vm.settings.collectAsStateWithLifecycle()
    val card = playerSettings.look.layout == PlayerLayout.CARD
    val orbit = playerSettings.look.layout == PlayerLayout.ORBIT
    val photo = playerSettings.look.layout == PlayerLayout.PHOTO
    val spot = playerSettings.look.layout == PlayerLayout.SPOTLIGHT
    // Mono: the hero cover has square corners.
    val squareHero = P.style.template == com.skarif.kairos.data.AppTemplate.MONO || P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    val roundThumb = P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT // round covers everywhere
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val clearPx = with(LocalDensity.current) { 56.dp.toPx() }

    val songMap by vm.songMap.collectAsStateWithLifecycle()
    val prevSong = now.queue.getOrNull(now.queuePosition - 1)?.let { songMap[it.songId] }
    val nextSong = now.queue.getOrNull(now.queuePosition + 1)?.let { songMap[it.songId] }
    val curImg = rememberCoverNow(vm, s)
    val artImg = remember(art) { art?.asImageBitmap() }
    val prevImg = rememberCoverNow(vm, prevSong)
    val nextImg = rememberCoverNow(vm, nextSong)
    // The covers just shown, by song: when Next makes the neighbour the current song, its picture
    // is already here, so the cover in the middle doesn't flash the old song's art (the fallback
    // below) while the new one loads.
    val shownCovers = remember { HashMap<Long, ImageBitmap>() }
    listOf(s to curImg, prevSong to prevImg, nextSong to nextImg).forEach { (song, img) -> if (song != null && img != null) shownCovers[song.id] = img }
    if (shownCovers.size > 8) shownCovers.keys.retainAll(setOfNotNull(s.id, prevSong?.id, nextSong?.id))
    // A swipe changes song the moment you let go, while the cover is still sliding. When the new
    // song arrives, the neighbour that was sliding in *is* the current cover now: shift the offset
    // by one cover width so nothing jumps, and finish the slide from there with the same speed.
    // (Before, the song changed only after the slide had finished: 0.6-0.8 s later than the buttons.)
    val lastQueuePos = remember { intArrayOf(now.queuePosition) }
    val seenSong = remember { longArrayOf(s.id) }
    // Runs in composition, so the offset is right in the very frame the new covers are drawn.
    // Read without observing: progress changes every frame and must not recompose this.
    val arriving = Snapshot.withoutReadObservation {
        if (seenSong[0] == s.id) return@withoutReadObservation false
        seenSong[0] = s.id
        val dir = ctrl.pendingSkip
        ctrl.pendingSkip = 0
        val step = now.queuePosition - lastQueuePos[0]
        lastQueuePos[0] = now.queuePosition
        val width = ctrl.coverWidth.coerceAtLeast(1f)
        if (dir != 0) {
            // A swipe: the neighbour sliding in *is* the current cover now. Shift by one cover width
            // so nothing moves on screen; the slide carries on from there (or is already centred).
            ctrl.skipX.shiftNow(-sign(dir.toFloat()) * width)
            abs(dir) == 1
        } else if (abs(step) == 1 && ctrl.progress.value > 0.98f && ctrl.page == PlayerPage.MAIN && !wantsVideo && !ctrl.vinyl) {
            // Next/previous button or the song ending: the new cover slides in from its side, from
            // wherever the cover is now, so pressing Next again mid-slide continues the motion.
            ctrl.skipX.shiftNow(step * width)
            true
        } else {
            ctrl.skipX.snapNow(0f)
            false
        }
    }
    LaunchedEffect(s.id) {
        if (arriving) ctrl.skipX.animateTo(0f, Motion.sheet())
    }

    val open by remember { derivedStateOf { ctrl.progress.value > 0.001f } }
    // What the view model is told: open only once the sheet has finished opening (closed as soon as
    // it is fully down). Telling it on the first frame started the video lookup, video rendering and,
    // with Video chosen, the swap to the video stream (a decoder set-up) in the middle of the opening
    // animation: the "player lags out of nowhere" stutter, only when Video was on and ready.
    var settledOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { ctrl.progress.value }.collect { p ->
            if (p >= 0.999f) settledOpen = true else if (p <= 0.001f) settledOpen = false
        }
    }
    // Track player open/close at the PlayerSheet level (not inside NowPlayingPane) so switching
    // between Main, Lyrics, and Queue never drops or restarts the active video stream.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settledOpen) {
        vm.setPlayerOpen(settledOpen)
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> vm.pauseVideoForBackground()
                Lifecycle.Event.ON_START -> vm.resumeVideoIfPreferred()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Long-press on the mini player: the full player's menu, without opening the player.
    var miniMenu by remember { mutableStateOf(false) }
    if (miniMenu) PlayerMenu(
        vm, s, onAlbum, { a -> onOpenCollection("artist:$a") }, onEqualizer,
    ) { miniMenu = false }
    // Safety net: if anything ever leaves the player resting half open, finish the move.
    LaunchedEffect(ctrl) {
        // Only wakes when motion stops, not on every frame of it.
        snapshotFlow { !ctrl.progress.isRunning && !ctrl.dragging }
            .collect { still -> val v = ctrl.progress.value; if (still && v > 0.001f && v < 0.999f) ctrl.settle(0f) }
    }
    // Back closes the player interactively: a back swipe pulls the sheet down under your thumb
    // (predictive back), and letting go either finishes closing or springs it back open.
    // On a lyrics or queue page, back returns to the main player.
    // Stays enabled a moment after the player closes: the system keeps animating the back gesture
    // after it was committed, and calling a handler that was already disabled crashes
    // ("This input is not added to any dispatcher").
    val backEnabled = remember { mutableStateOf(false) }
    // Android gives back to the handler that was registered last. This one is registered when the app
    // starts, so a screen opened later (a Settings page has its own back handler) would otherwise take
    // back from the player opened on top of it. Registering again each time the player opens puts it first.
    var backOrder by remember { mutableIntStateOf(0) }
    LaunchedEffect(ctrl.isOpen) {
        if (ctrl.isOpen) { backEnabled.value = true; backOrder++ } else { delay(600); backEnabled.value = false }
    }
    key(backOrder) {
        PredictiveBackHandler(enabled = backEnabled.value) { events ->
            val onMain = ctrl.page == PlayerPage.MAIN
            try {
                events.collect { e -> if (onMain) ctrl.backProgress(e.progress) }
                if (onMain) ctrl.collapse() else ctrl.page = PlayerPage.MAIN
            } catch (e: CancellationException) {
                if (onMain) ctrl.backCancel()
                throw e
            }
        }
    }

    // Publish "the player is animating" for work that should wait (see PlayerMotion).
    LaunchedEffect(ctrl) {
        snapshotFlow { ctrl.progress.isRunning || ctrl.dragging || ctrl.skipX.running }
            .collect {
                PlayerMotion.animating = it
                PerfLog.state(
                    "player",
                    when { !it -> null; ctrl.dragging -> "dragging"; ctrl.skipX.running -> "cover slide"; ctrl.progress.targetValue > 0.5f -> "opening"; else -> "closing" },
                )
            }
    }
    BoxWithConstraints(Modifier.awayUnderVideo(ctrl).fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val px = { d: Float -> with(density) { d.dp.toPx() } }
        // One "slot" is how far a swipe moves the cover: the whole width for the hero, the card plus a gap for the card.
        // The cover's size comes from how much room the page has once everything under it fits (see CoverLayout.fit).
        val fit = CoverLayout.fit(
            windowDp = h / density.density, widthDp = w / density.density,
            statusDp = statusTop / density.density, navDp = WindowInsets.navigationBars.getBottom(density) / density.density,
            card = card, seekSettingDp = playerSettings.look.seekHeightDp.toFloat(),
            barsStyle = playerSettings.seekStyle == SeekStyle.BARS,
            controlsDp = CoverLayout.controlsDp(playerSettings.look.controls),
            visualizer = playerSettings.look.visualizer != VisualizerStyle.OFF,
            fontScale = density.fontScale,
            stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE && playerSettings.seekStyle == SeekStyle.BARS,
        )
        val heroHeightPx = px(fit.heroDp)
        val cardSidePx = px(fit.cardSideDp)
        val wDp = w / density.density
        val hDp = h / density.density
        val orbitCoverPx = px(CoverLayout.orbitCoverDp(wDp, hDp))
        val orbitCentrePx = px(CoverLayout.orbitCentreDp(statusTop / density.density, wDp, hDp))
        val spotCoverPx = px(CoverLayout.spotCoverDp(wDp, hDp))
        val spotCentrePx = px(CoverLayout.spotCentreDp(statusTop / density.density, wDp, hDp))
        val slotPx = if (orbit) px(CoverLayout.orbitSlotDp(wDp)) else if (card) cardSidePx + px(CoverLayout.CARD_GAP_DP) else w
        ctrl.coverWidth = slotPx
        // Kairos: floating, the mini player is as wide and as round as the cards.
        val asCard = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS
        val miniH = if (asCard) px(PANEL_ROW.value) else px(64f)
        val miniArt = miniH - px(16f) // 8 dp clear all round
        val miniRound = if (asCard) com.skarif.kairos.ui.theme.Radius.item.value else 30f
        fun inset() = if (asCard) mix(px(18f), px(10f), inPanel()) else px(14f)
        fun miniTop() = h - miniBottomPx() - miniH
        LaunchedEffect(h, miniH) { snapshotFlow { miniTop() }.collect { ctrl.rangePx = it.coerceAtLeast(1f) } }
        ctrl.density = LocalDensity.current.density

        fun sheetRect(p: Float): Rect { val top = miniTop(); return Rect(mix(inset(), 0f, p), mix(top, 0f, p), mix(w - inset(), w, p), mix(top + miniH, h, p)) }

        /** What the sheet paints: on the panel that is the whole panel, so all of it rises as the player opens (its foot stays below the screen). */
        fun surfaceRect(p: Float): Rect {
            val r = sheetRect(p)
            val k = if (asCard) inPanel() else 0f
            return Rect(mix(r.left, 0f, k), r.top - px(6f) * k * (1f - p), mix(r.right, w, k), mix(r.bottom, h + px(miniRound), k))
        }

        // Where the cover sits on each page of the full player; animated when the page changes.
        fun pageTarget(page: PlayerPage) = when (page) {
            PlayerPage.MAIN ->
                if (photo) Rect(0f, 0f, w, h * CoverLayout.PHOTO_SHARE)
                else if (spot) {
                    val r = spotCoverPx / 2f
                    Rect(w / 2f - r, spotCentrePx - r, w / 2f + r, spotCentrePx + r)
                }
                else if (orbit) {
                    val r = orbitCoverPx / 2f
                    Rect(w / 2f - r, orbitCentrePx - r, w / 2f + r, orbitCentrePx + r)
                } else if (card) {
                    val left = (w - cardSidePx) / 2f
                    val top = statusTop + px(CoverLayout.CARD_BAR_DP)
                    Rect(left, top, left + cardSidePx, top + cardSidePx)
                } else Rect(0f, 0f, w, heroHeightPx)
            PlayerPage.LYRICS -> Rect(px(74f), statusTop + px(14f), px(74f + 40f), statusTop + px(54f))
            PlayerPage.QUEUE -> Rect(px(30f), statusTop + px(82f), px(30f + 56f), statusTop + px(138f))
        }
        fun pageCorners(page: PlayerPage) = when (page) {
            PlayerPage.MAIN -> if (photo) Offset(0f, 0f)
                else if (spot) Offset(spotCoverPx / 2f, spotCoverPx / 2f)
                else if (orbit) Offset(orbitCoverPx / 2f, orbitCoverPx / 2f)
                else if (card) Offset(px(CoverLayout.CARD_RADIUS_DP), px(CoverLayout.CARD_RADIUS_DP))
                else Offset(0f, if (squareHero) 0f else px(46f)) // (top, bottom)
            // The small cover on the other pages, in the template's own cover shape.
            PlayerPage.LYRICS -> if (roundThumb) Offset(px(20f), px(20f)) else if (squareHero) Offset(px(4f), px(4f)) else Offset(px(12f), px(12f))
            PlayerPage.QUEUE -> if (roundThumb) Offset(px(28f), px(28f)) else if (squareHero) Offset(px(6f), px(6f)) else Offset(px(18f), px(18f))
        }
        val pageRect = remember { Animatable(pageTarget(ctrl.page), Rect.VectorConverter) }
        val pageRadius = remember { Animatable(pageCorners(ctrl.page), Offset.VectorConverter) }
        // Keyed on everything the targets are measured from, Interface size (density) and the cover size included:
        // without them a size or layout change left the cover where the old layout had it.
        LaunchedEffect(ctrl.page, w, h, card, orbit, photo, spot, squareHero, ctrl.density, heroHeightPx, cardSidePx, statusTop) {
            launch { pageRect.animateTo(pageTarget(ctrl.page), Motion.sheet()) }
            launch { pageRadius.animateTo(pageCorners(ctrl.page), Motion.sheet()) }
        }

        // The cover is part of the sheet. For most of an open or close it rides with the sheet at
        // its place on the page, exactly where the page content is; only over the last stretch, near the
        // mini player, does it shrink into the mini player's thumbnail. Before, it slid in a straight
        // line from the full player's spot to the thumbnail's the whole way, so mid-gesture it hung
        // away from the sheet (below it, over the title) and looked like a separate thing.
        fun artRect(): Rect {
            val p = ctrl.progress.value
            val sr = sheetRect(p)
            val mini = Rect(sr.left + px(8f), sr.top + px(8f), sr.left + px(8f) + miniArt, sr.top + px(8f) + miniArt)
            val onPage = pageRect.value.let { r ->
                if (ctrl.page == PlayerPage.MAIN) r.translate(0f, -ctrl.mainScroll.value.toFloat()) else r
            }
            // Where the page content is: the pages ride with the sheet's top edge (not scaled).
            val attached = onPage.translate(0f, sr.top)
            return lerp(mini, attached, coverAttach(p))
        }

        // Frosted mini player: with an app layer to blur, the mini surface is see-through glass
        // (tint chosen from the cover, see frostTint); without one it stays the old near-opaque colour.
        val appLayer = LocalAppLayer.current
        val shared = com.skarif.kairos.ui.components.LocalSharedBlur.current
        val miniFrost = rememberGraphicsLayer()
        // Mono: a flat paper card, no frost.
        // Only Mono's mini player is a flat card; the rest, Stage included, are frosted glass.
        val flatMini = P.style.template == com.skarif.kairos.data.AppTemplate.MONO
        // White in the light theme, also over its night page.
        val whiteMini = !c.dark || onNightPage()
        // On frosted white the sheen is only a hint, or the bar is much whiter than the cards.
        val sheen = if (onNightPage()) 0.10f else if (whiteMini) 0.50f else 0.10f
        val light = if (shared != null) com.skarif.kairos.ui.theme.LocalTopLayer.current?.glow else null
        val panelBg = com.skarif.kairos.ui.components.barTint(appLayer != null).copy(alpha = 1f)
        val miniBg = if (shared != null) c.bg.copy(alpha = 0f) else if (flatMini) c.mini else if (appLayer != null) frostTint(c.mini, true) else c.mini

        // 1. The surface: a floating card when collapsed, the whole screen when open. It is drawn
        // full size and clipped to the sheet's shape, so the blurred backdrop inside is drawn once
        // and only the clip moves: no re-render of the blur while the sheet grows.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = ctrl.progress.value
                    // A new shape each frame moves the clip; the content underneath is not redrawn.
                    shape = SheetShape(surfaceRect(p), mix(miniRound, 0f, p).coerceAtLeast(0f).dp.toPx())
                    clip = true
                    // On the panel its own glass only appears once it leaves it.
                    if (asCard) alpha = maxOf(1f - inPanel(), p / 0.012f).coerceIn(0f, 1f)
                    shadowElevation = mix(22f, 0f, p).dp.toPx() // lifted: a mini player should float
                },
        ) {
            if (shared != null) Box(
                // Never a picture of its own: Android paints a picture again on every frame if [shared] is in it and also elsewhere on the screen.
                Modifier.fillMaxSize().graphicsLayer {
                    val p = ctrl.progress.value
                    alpha = if (p >= BACK_IN) 0f else 1f // the background covers it
                }.drawBehind { frostBar(shared, light?.value ?: Color.White, white = com.skarif.kairos.ui.components.PANEL_WHITE, share = com.skarif.kairos.ui.components.PANEL_HUE) },
            )
            else if (appLayer != null) Box(
                Modifier.fillMaxSize().drawBehind {
                    val p = ctrl.progress.value
                    // Only the resting mini player is blurred: a growing sheet re-blurring each frame is what made opening lag.
                    if (p > 0.01f || flatMini) return@drawBehind
                    val r = sheetRect(p)
                    drawFrost(appLayer, miniFrost, r.left, r.top, r.left, r.top, r.width, r.height, 22.dp.toPx())
                },
            )
            Box(
                Modifier.fillMaxSize()
                    .drawBehind {
                        val p = ctrl.progress.value
                        if (p >= BACK_IN) return@drawBehind
                        // The glass tint firms up to solid within the first 1% of the drag, so dropping the blur doesn't pop.
                        val firm = if (shared != null) miniBg else miniBg.copy(alpha = miniBg.alpha + (1f - miniBg.alpha) * (p / 0.01f).coerceIn(0f, 1f))
                        // Off the panel: from the panel's own grey, not the floating card's black.
                        val rest = if (asCard && shared == null) lerp(firm, panelBg, inPanel()) else firm
                        drawRect(lerp(rest, c.fixed.bg, p))
                        // Depth while it rests: a soft light on top fading to a faint shade at the bottom,
                        // and a hairline edge, so it reads as a raised pane rather than a flat strip.
                        // Mono is flat: no sheen on the mini player.
                        val lift = if (flatMini) 0f else (1f - (p / 0.3f).coerceIn(0f, 1f)) * (if (asCard) 1f - inPanel() else 1f)
                        if (lift > 0f) {
                            val r = sheetRect(p)
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = sheen * lift),
                                    0.55f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = (if (!whiteMini) 0.18f else 0.07f) * lift),
                                    startY = r.top, endY = r.bottom,
                                ),
                                topLeft = Offset(r.left, r.top),
                                size = Size(r.width, r.height),
                            )
                            val inset = 0.5.dp.toPx()
                            drawRoundRect(
                                (if (!whiteMini) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.70f)).copy(alpha = (if (!whiteMini) 0.14f else 0.70f) * lift),
                                topLeft = Offset(r.left + inset, r.top + inset),
                                size = Size(r.width - 2 * inset, r.height - 2 * inset),
                                cornerRadius = CornerRadius(miniRound.dp.toPx() - inset),
                                style = Stroke(1.dp.toPx()),
                            )
                        }
                    },
            )
            // The background as one picture that only fades in: painted anew for each frame of the opening, it was what made it lag.
            // [shared] is that picture already. A second one around it was painted on every frame of the app, also with the player closed.
            val fading = Modifier.fillMaxSize().graphicsLayer { alpha = (ctrl.progress.value / BACK_IN).coerceIn(0f, 1f); compositingStrategy = if (shared != null) CompositingStrategy.ModulateAlpha else CompositingStrategy.Offscreen }
            val up by remember(ctrl) { derivedStateOf { ctrl.progress.value > 0f } }
            Box(if (shared != null) fading.drawBehind { if (up) drawLayer(shared) } else fading.backdrop { if (open) 1f else 0f })
        }
        // Spotlight: the cover's own colours, blurred, light the top of the page and sink into it under the title.
        if (spot) SpotGlow(
            art,
            Modifier.fillMaxWidth().height((hDp * CoverLayout.SPOT_GLOW_SHARE).dp).graphicsLayer {
                val p = ctrl.progress.value
                alpha = if (ctrl.page == PlayerPage.MAIN) ((p - 0.45f) / 0.55f).coerceIn(0f, 1f) else 0f
                translationY = sheetRect(p).top - ctrl.mainScroll.value
            },
        )
        // Touch area and mini content, sized to the sheet.
        Box(
            Modifier
                .placeAt { sheetRect(ctrl.progress.value) }
                .draggable(
                    rememberDraggableState { dy ->
                        // Down from the resting mini player pulls it toward clearing; up opens the player as before.
                        if (ctrl.progress.value == 0f && !ctrl.progress.isRunning && (dy > 0f || ctrl.clearPull > 0f)) {
                            ctrl.clearPull = (ctrl.clearPull + dy).coerceAtLeast(0f)
                        } else ctrl.dragBy(dy)
                    },
                    Orientation.Vertical,
                    enabled = !ctrl.isOpen || ctrl.progress.isRunning,
                    onDragStopped = { v ->
                        if (ctrl.clearPull > 0f) {
                            val clear = ctrl.clearPull > clearPx || v > 1800f
                            if (clear) { haptics.performHapticFeedback(HapticFeedbackType.LongPress); vm.clearPlaying() }
                            animate(ctrl.clearPull, 0f, animationSpec = Motion.spatial()) { x, _ -> ctrl.clearPull = x }
                        } else ctrl.settle(v)
                    },
                )
                .combinedClickable(
                    enabled = !ctrl.isOpen, role = Role.Button, onClickLabel = "Open player",
                    interactionSource = null, indication = null,
                    onLongClickLabel = "Song options",
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        miniMenu = true
                    },
                ) { ctrl.expand() },
        ) {
            // Always measured at the resting mini size. The box around it grows with every frame of the
            // opening; without this, the whole mini row (texts, buttons) was measured again each frame
            // for a row that has faded out by a quarter of the way.
            val miniHi = miniH.roundToInt().coerceAtLeast(1)
            Box(
                Modifier.layout { m, c ->
                    val miniW = (w - 2 * inset()).roundToInt().coerceAtLeast(1)
                    val pl = m.measure(Constraints.fixed(miniW, miniHi))
                    layout(c.maxWidth, c.maxHeight) { pl.place(0, 0) }
                },
            ) {
                MiniContent(vm, ctrl, s.id, s.title, (if (s.isRadio) now.streamTitle else null) ?: s.artist, now.isPlaying, now.durationMs.takeIf { it > 0 } ?: s.durationMs)
            }
        }

        // 2. The cover, morphing between the mini player, the hero and each page's thumbnail.
        // Neighbours sit either side for swiping between songs.
        // Apple Music's touch: the cover settles back a little while paused and springs forward on play.
        // No overshoot: a bounce past full size pushed the cover out of its frame on play.
        // Vinyl: 33 1/3 rpm = 200 degrees a second while playing; spins down to a stop on pause
        // (a real platter doesn't stop dead). Only the angle state changes, read while drawing.
        val vinylT by animateFloatAsState(
            if (ctrl.vinyl) 1f else 0f, Motion.spatial(), label = "vinylMorph",
        )
        // The spin is scaled by how open the sheet is, so it is invisible while closed: don't tick every frame then.
        val saver = com.skarif.kairos.ui.components.rememberBatterySaver()
        LaunchedEffect(ctrl.vinyl, now.isPlaying, open, saver) {
            if (!ctrl.vinyl || !open) return@LaunchedEffect
            var last = withFrameNanos { it }
            while (true) {
                val t = withFrameNanos { it }
                if (saver && t - last < com.skarif.kairos.ui.components.BEAT_NANOS - 2_000_000) continue // 30 a second
                val dt = (t - last) / 1e9f
                last = t
                val target = if (now.isPlaying) 200f else 0f
                ctrl.vinylSpeed += (target - ctrl.vinylSpeed) * (dt * 3f).coerceAtMost(1f)
                if (!ctrl.vinylHeld) ctrl.vinylAngle = (ctrl.vinylAngle + ctrl.vinylSpeed * dt) % 360f
                if (!now.isPlaying && ctrl.vinylSpeed < 1f) { ctrl.vinylSpeed = 0f; break }
            }
        }
        val pauseScale by animateFloatAsState(
            if (now.isPlaying) 1f else 0.94f, Motion.ios(0.45f, 1f), label = "pauseScale",
        )
        val streamPage = s?.isStream == true
        val coverThere = animateFloatAsState(if (ctrl.coverAway) 0f else 1f, tween(if (ctrl.coverAway) 500 else 220), label = "coverThere")
        @Composable
        fun cover(img: ImageBitmap?, offset: Int, desc: String?) {
            Box(
                Modifier
                    // On the queue and lyrics pages the cover sits inside the page's header card, which
                    // has its own background; draw the cover above the page there, or the card hides it.
                    // On the main player it stays below, so the buttons over the hero stay on top.
                    .zIndex(if (offset == 0 && ctrl.page != PlayerPage.MAIN) 2f else 0f)
                    .placeAt { artRect() }
                    .graphicsLayer {
                        val p = ctrl.progress.value
                        val corners = pageRadius.value
                        val miniR = (if (roundThumb) 24.dp else if (squareHero) 8.dp else 14.dp).toPx()
                        // Springs can overshoot a little; a corner radius must never go below zero.
                        val e = coverAttach(p)
                        val top = mix(miniR, corners.x, e).coerceAtLeast(0f)
                        val bottom = mix(miniR, corners.y, e).coerceAtLeast(0f)
                        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
                        clip = true
                        translationX = if (offset == 0) ctrl.skipX.value else ctrl.skipX.value + offset * ctrl.coverWidth
                        val vt = if (offset == 0 && ctrl.page == PlayerPage.MAIN) vinylT * p.coerceIn(0f, 1f) else 0f
                        if (vt > 0.001f) {
                            // Morph the cover into a disc in the middle of the hero, then spin it.
                            shape = VinylShape(vt, top, bottom)
                            rotationZ = ctrl.vinylAngle * vt
                            shadowElevation = 20.dp.toPx() * vt
                        } else if (offset == 0 && ctrl.page == PlayerPage.MAIN && !wantsVideo && card) {
                            // Card layout: shrink toward the centre while paused, only once the player is open.
                            // Not the full-width cover: shrunk, it uncovered the dark layer behind it as a
                            // bezel around the art. Not video either: a picture that shrinks on pause looks like a glitch.
                            val k = ((1f - pauseScale) / 0.06f).coerceIn(0f, 1f) * p.coerceIn(0f, 1f)
                            val s = (1f - 0.06f * k).coerceAtMost(1f)
                            scaleX = s; scaleY = s
                            // Paused, the square top corners round off to match the bottom ones, like a
                            // card. Only the top changes, gradually; the bottom keeps its radius, so no
                            // corner ever jumps from one frame to the next.
                            val t = mix(top, bottom, k).coerceAtLeast(0f)
                            shape = RoundedCornerShape(topStart = t, topEnd = t, bottomStart = bottom, bottomEnd = bottom)
                        }
                        // The card floats a little above the page.
                        if ((card || orbit) && ctrl.page == PlayerPage.MAIN) shadowElevation = maxOf(shadowElevation, 16.dp.toPx() * p.coerceIn(0f, 1f))
                        // Neighbours belong to the open player only: gone as soon as it's dragged down.
                        if (offset != 0) alpha = (0.55f + 0.45f * (1f - abs(translationX) / size.width)).coerceIn(0f, 1f) *
                            ((p - 0.97f) / 0.03f).coerceIn(0f, 1f)
                        // Orbit: the song in the middle is the big one; the neighbours wait smaller at the
                        // sides and grow as they slide in (and the outgoing one shrinks as it leaves).
                        // A station or podcast page draws its own logo or cassette: the cover fades out as the player opens.
                        if (offset == 0 && streamPage && ctrl.page == PlayerPage.MAIN) alpha = 1f - ((p - 0.55f) / 0.35f).coerceIn(0f, 1f)
                        if (offset == 0 && ctrl.page == PlayerPage.LYRICS) alpha = coverThere.value
                        if (orbit && ctrl.page == PlayerPage.MAIN) {
                            val d = (abs(translationX) / ctrl.coverWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val k = 1f - 0.32f * d
                            scaleX = k; scaleY = k
                        }
                    }
                    .background(c.accent)
                    .drawWithContent {
                        val vt = if (offset == 0 && ctrl.page == PlayerPage.MAIN) vinylT else 0f
                        if (vt > 0.001f) drawVinyl(vt, ctrl.vinylAngle) { this@drawWithContent.drawContent() } else drawContent()
                    },
            ) {
                if (img != null) FadingCover(img, desc, slides = offset != 0 || ctrl.isOpen && ctrl.page == PlayerPage.MAIN && !ctrl.vinyl)
                // Video mode: the video over the cover, on the hero only (not the small thumbnails of the other pages).
                // Video -> Audio: the picture fades out over the cover (its last frame stays on the
                // texture meanwhile) instead of being cut away.
                if (offset == 0) androidx.compose.animation.AnimatedVisibility(
                    visible = ctrl.page == PlayerPage.MAIN && wantsVideo,
                    enter = androidx.compose.animation.EnterTransition.None,
                    exit = fadeOut(tween(320)),
                ) { VideoLayer(vm, ctrl.videoFill, showSubtitles = ctrl.isOpen, away = ctrl.videoFull) }
            }
        }
        // Neighbours only once the cover has settled in the hero; during the move between pages
        // they used to show up beside the shrinking cover.
        val pagerOn = ctrl.page == PlayerPage.MAIN && open && !pageRect.isRunning && !ctrl.vinyl && !streamPage
        if (pagerOn && prevSong != null) cover(prevImg, -1, null)
        if (pagerOn && nextSong != null) cover(nextImg, 1, null)
        cover(curImg ?: shownCovers[s.id] ?: artImg, 0, "${s.album} cover")
        // The tonearm: doesn't turn with the record; rests on it while playing, lifts on pause.
        val armDown by animateFloatAsState(
            if (now.isPlaying) 1f else 0f, Motion.ios(0.6f, 1f), label = "tonearm",
        )
        if (ctrl.page == PlayerPage.MAIN && (ctrl.vinyl || vinylT > 0.001f)) {
            Box(
                Modifier.placeAt { artRect() }.drawBehind {
                    val a = (vinylT * ctrl.progress.value).coerceIn(0f, 1f)
                    if (a > 0.01f) drawTonearm(a, armDown)
                },
            )
        }

        // 3. The full player's pages, fading in over the last part of the opening.
        // Built ahead of time, a moment after a song is loaded, and only *placed* while the player
        // is open. Building them on the first frame of opening is what froze the animation
        // (it showed half-open, then fully open: "two frames").
        var warm by remember { mutableStateOf(false) }
        // After app start has settled, not during its first frames: wait until the main thread has
        // gone idle (nothing left to do), so it never lands on Home's first images or a scroll.
        LaunchedEffect(Unit) {
            delay(1500)
            awaitMainIdle()
            snapshotFlow { PlayerMotion.animating }.first { !it }
            warm = true
        }
        if (open || warm || ctrl.warmRequested) {
            SideEffect { ctrl.pagesBuilt = true }
            Box(
                Modifier.fillMaxSize()
                    .layout { m, c ->
                        val pl = m.measure(c)
                        layout(pl.width, pl.height) { if (ctrl.progress.value > 0.001f) pl.place(0, 0) }
                    }
                    .graphicsLayer {
                    val p = ctrl.progress.value
                    alpha = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    // Fade each drawing on its own instead of first painting the whole player (seek bar
                    // scene, visualizer, text) into an offscreen buffer every frame of the open and close.
                    // That buffer was the heaviest part of the animation; the overlaps it would blend are
                    // only visible in the instant the pages are half faded.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    // Ride with the sheet's top edge and stay inside it. Before, the pages stayed
                    // full screen and only faded, so dragging down showed them ghosted over Home.
                    val r = sheetRect(p)
                    translationY = r.top
                    shape = SheetShape(r.translate(0f, -r.top), mix(miniRound, 0f, p).coerceAtLeast(0f).dp.toPx())
                    clip = true
                },
            ) {
                val visibleState = remember { derivedStateOf { ctrl.progress.value > 0.001f && !ctrl.videoFull } }
                CompositionLocalProvider(LocalPlayerVisible provides visibleState) {
                AnimatedContent(
                    ctrl.page,
                    // Player, lyrics and queue: a quick crossfade while the cover glides to its new
                    // place, as in Apple Music. The cover carries the motion; the pages just swap.
                    transitionSpec = { fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
                    label = "playerPage",
                ) { page ->
                    when (page) {
                        PlayerPage.MAIN -> NowPlayingPane(
                            vm, ctrl, fit,
                            onLyrics = { ctrl.page = PlayerPage.LYRICS },
                            onQueue = { ctrl.page = PlayerPage.QUEUE },
                            onEqualizer = onEqualizer, onSleep = onSleep, onSound = onSound, onMoods = onMoods,
                            onAlbum = { id -> ctrl.collapse(); onAlbum(id) },
                            onOpenCollection = { k -> ctrl.collapse(); onOpenCollection(k) },
                            onSkip = { dir, vx ->
                                // Finish the swipe: slide the neighbour fully in, then change song.
                                scope.launch {
                                    val go = if (dir < 0) nextSong != null else prevSong != null
                                    if (go && dir != 0) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        // Change song now, as the buttons do; the slide carries on meanwhile.
                                        ctrl.pendingSkip = dir
                                        if (dir < 0) vm.next() else vm.previousTrack()
                                        ctrl.skipX.animateTo(dir * slotPx, Motion.sheet(), initialVelocity = vx)
                                        // Slide done before the song arrived: the neighbour is centred;
                                        // tell the arrival to just re-centre (see LaunchedEffect(s.id)).
                                        if (ctrl.pendingSkip == dir) ctrl.pendingSkip = dir * 2
                                    } else {
                                        ctrl.skipX.animateTo(0f, Motion.spatial(), initialVelocity = vx)
                                    }
                                }
                            },
                            hasPrev = prevSong != null, hasNext = nextSong != null,
                        )
                        PlayerPage.LYRICS -> LyricsPane(vm, onBack = { ctrl.page = PlayerPage.MAIN }, onQueue = { ctrl.page = PlayerPage.QUEUE }, onCollapse = { ctrl.collapse() })
                        PlayerPage.QUEUE -> QueuePane(
                            vm, onBack = { ctrl.page = PlayerPage.MAIN },
                            onSaveAsPlaylist = { ctrl.collapse(); onSaveQueue() },
                            onOpenAlbum = { id -> ctrl.collapse(); onAlbum(id) },
                        )
                    }
                }
                }
            }
        }
    }
}

/** The cover, fading over from the last one, unless it [slides] into place instead. */
@Composable
private fun FadingCover(img: ImageBitmap, desc: String?, slides: Boolean) {
    val last = remember { arrayOfNulls<ImageBitmap>(2) } // shown now, and under it
    if (last[0] !== img) { last[1] = if (slides) null else last[0]; last[0] = img }
    val fade = remember(img) { Animatable(if (last[1] == null) 1f else 0f) }
    LaunchedEffect(fade) { fade.animateTo(1f, tween(350)); last[1] = null }
    last[1]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    Image(img, desc, Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }, contentScale = ContentScale.Crop)
}

/** The song's cover as a soft light: blurred wide, a little dimmed for the white words on it, and gone at its foot. */
@Composable
private fun SpotGlow(art: android.graphics.Bitmap?, modifier: Modifier) {
    val bg = P.colors.bg
    val soft by androidx.compose.runtime.produceState<ImageBitmap?>(null, art) {
        // Keeps the last song's light until the new one is ready, then crossfades.
        if (art != null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.skarif.kairos.ui.components.smoothedUp(com.skarif.kairos.ui.components.blurredTiny(art, side = 24, radius = 2), 256)
        }
    }
    Box(modifier) {
        androidx.compose.animation.Crossfade(soft, animationSpec = tween(600), label = "spotGlow") { img ->
            if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(0f to bg.copy(alpha = 0.30f), 0.35f to bg.copy(alpha = 0.34f), 0.72f to bg.copy(alpha = 0.82f), 1f to bg))
        })
    }
}

/**
 * Kairos: how tall a row of the bottom panel is, the mini player's and the page buttons' alike. While you scroll the
 * one takes the other's place, so they have to be the same.
 */
internal val PANEL_ROW = 70.dp

/** Collapsed row: title, artist, play/pause, next, and a thin progress line. Fades out as it opens. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiniContent(vm: MainViewModel, ctrl: PlayerController, songId: Long, title: String, artist: String, playing: Boolean, durationMs: Long) {
    if (onNightPage()) { OnTop { MiniContent(vm, ctrl, songId, title, artist, playing, durationMs) }; return }
    val c = P.colors
    val dark = c.dark
    // Kairos: progress is a ring round the play button, not a line that looks like a seek bar.
    val ink = c.ink
    val ring = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS
    // Stage: the title in condensed capitals and a bare play icon, like its reference's slim mini player.
    val stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val liked = songId in favs
    val pos = vm.position.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val clearPx = with(LocalDensity.current) { 56.dp.toPx() }
    var nudge by remember { mutableFloatStateOf(0f) }
    val nudgeAnim = remember { Animatable(0f) }
    // The current synced lyric line replaces the artist while it plays (Settings > Lyrics in the mini player).
    val miniSettings by vm.settings.collectAsStateWithLifecycle()
    val lyricsState by vm.lyrics.collectAsStateWithLifecycle()
    val lyricsOffset by vm.lyricsOffset.collectAsStateWithLifecycle()
    val syncedLyrics = (lyricsState as? LyricsState.Ready)?.lyrics?.takeIf { it.synced && !it.isEmpty() }
    val subtitle by remember(syncedLyrics, miniSettings.miniLyrics, playing, lyricsOffset, artist) {
        derivedStateOf {
            val i = if (miniSettings.miniLyrics && playing && syncedLyrics != null) syncedLyrics.indexAt(pos.value - lyricsOffset) else -1
            (if (i >= 0) syncedLyrics?.lines?.get(i)?.text?.trim() else null).takeUnless { it.isNullOrEmpty() } ?: artist
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (ring) PANEL_ROW else 64.dp)
            .graphicsLayer {
                alpha = (1f - ctrl.progress.value * 4f).coerceIn(0f, 1f) * (1f - ctrl.clearPull / (clearPx * 1.6f)).coerceIn(0.2f, 1f)
                translationX = nudgeAnim.value
                translationY = ctrl.clearPull * 0.35f
            }
            .pointerInput(Unit) {
                // Swipe the mini player sideways to change song, with the shared swipe rule.
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val dir = Swipe.decide(nudge, tracker.calculateVelocity().x, density)
                        nudge = 0f
                        scope.launch {
                            if (dir != 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (dir < 0) vm.next() else vm.previousTrack()
                            }
                            nudgeAnim.animateTo(0f, Motion.spatial())
                        }
                    },
                    onDragCancel = { nudge = 0f; scope.launch { nudgeAnim.animateTo(0f, Motion.spatial()) } },
                ) { change, amount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    nudge += amount
                    scope.launch { nudgeAnim.snapTo(nudge * 0.5f) }
                }
            }
            .drawBehind {
                // Kairos: the mini player is a pill let into the bottom panel, like the dock's.
                if (ring && ctrl.progress.value < 0.25f) {
                    val inset = 12.dp.toPx(); val top = 4.dp.toPx()
                    val pill = androidx.compose.ui.geometry.RoundRect(inset, top, size.width - inset, size.height - top, androidx.compose.ui.geometry.CornerRadius(28.dp.toPx()))
                    drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(pill) }, if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.45f))
                    drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(pill) }, Color.White.copy(alpha = if (dark) 0.12f else 0.55f), style = Stroke(0.75.dp.toPx()))
                }
                // Invisible once the player is a quarter open: skip, and stop listening to the position meanwhile.
                if (ring || ctrl.progress.value >= 0.25f || !miniSettings.look.miniProgress || durationMs <= 0) return@drawBehind
                val p = pos.value.toFloat() / durationMs.coerceAtLeast(1)
                val y = size.height - 2.dp.toPx()
                val l = 22.dp.toPx()
                drawLine(c.fixed.line, Offset(l, y), Offset(size.width - l, y), 3.dp.toPx(), StrokeCap.Round)
                drawLine(c.fixed.accent, Offset(l, y), Offset(l + (size.width - 2 * l) * p.coerceIn(0f, 1f), y), 3.dp.toPx(), StrokeCap.Round)
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Spacer(Modifier.width(if (ring) PANEL_ROW - 16.dp else 48.dp)) // the cover is drawn here by the cover layer
            Column(Modifier.weight(1f)) {
                androidx.compose.animation.Crossfade(title, animationSpec = tween(300), label = "miniTitle") {
                    Text(it, style = if (stage) T.kicker.copy(fontSize = 20.sp, lineHeight = 21.sp) else if (ring) T.title.copy(fontSize = 17.5.sp, lineHeight = 22.sp) else T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // A new lyric line rolls up into place instead of swapping in hard.
                AnimatedContent(
                    subtitle,
                    transitionSpec = {
                        (fadeIn(tween(220)) + androidx.compose.animation.slideInVertically(tween(260)) { it / 2 })
                            .togetherWith(fadeOut(tween(160)) + androidx.compose.animation.slideOutVertically(tween(200)) { -it / 2 })
                    },
                    label = "miniLyric",
                ) { line ->
                    Text(line, style = if (ring) T.small.copy(fontSize = 14.sp, lineHeight = 18.sp) else T.small.copy(fontSize = 13.sp), color = if (line == artist) c.muted else lerp(c.accent, c.text, 0.45f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (ring && miniSettings.look.miniProgress && durationMs > 0) {
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.fixed.line)) {
                        Box(Modifier.fillMaxWidth((pos.value.toFloat() / durationMs).coerceIn(0f, 1f)).height(3.dp).background(c.fixed.accent))
                    }
                }
            }
            if (miniSettings.look.miniLike && !stage) CircleButton(
                if (liked) Ic.HeartFilled else Ic.Heart,
                if (liked) "Remove from favourites" else "Add to favourites",
                { vm.toggleFavorite(songId) },
                size = if (ring) 40.dp else 48.dp, container = Color.Transparent, content = if (liked) c.accent else c.text, iconSize = if (ring) 20.dp else 20.dp,
            )
            if (ring) CircleButton(Ic.Prev, "Previous song", vm::previousTrack, size = 40.dp, container = if (c.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.5f), iconSize = 18.dp)
            CircleButton(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", vm::toggle,
                if (!ring) Modifier else Modifier
                    .drawBehind {
                        val shows = miniSettings.look.miniProgress && durationMs > 0
                        drawCircle(ink, (if (shows) 21.5.dp else 25.5.dp).toPx())
                        if (!shows || ctrl.progress.value >= 0.25f) return@drawBehind
                        val line = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                        val r = 24.75.dp.toPx()
                        drawCircle(c.fixed.line, r, style = line)
                        drawArc(c.fixed.accent, -90f, 360f * (pos.value.toFloat() / durationMs).coerceIn(0f, 1f), false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = line)
                    },
                size = if (ring) 52.dp else 48.dp, container = if (stage || ring) Color.Transparent else c.ink, content = if (stage) c.text else c.inkFg, iconSize = if (stage) 24.dp else if (ring) 22.dp else 20.dp)
            if (miniSettings.look.miniNext) CircleButton(Ic.Next, "Next song", vm::next, size = if (ring) 40.dp else 48.dp, container = if (ring) (if (c.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.5f)) else Color.Transparent, iconSize = if (ring) 18.dp else 20.dp)
        }
    }
}

/** A rounded rectangle at a given position inside the layer: the player's clip. */
private data class SheetShape(val rect: Rect, val radius: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ) = Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}

/** The record's disc inside the cover's box: [t] 0 = the cover's own shape, 1 = a centred circle. */
private data class VinylShape(val t: Float, val top: Float, val bottom: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val d = minOf(size.width, size.height) * 0.84f
        val disc = Rect(Offset((size.width - d) / 2, (size.height - d) / 2), Size(d, d))
        val r = androidx.compose.ui.geometry.lerp(Rect(Offset.Zero, size).topLeft, disc.topLeft, t)
        val r2 = androidx.compose.ui.geometry.lerp(Rect(Offset.Zero, size).bottomRight, disc.bottomRight, t)
        val rr = Rect(r, r2)
        val tr = mix(top, d / 2, t)
        val br = mix(bottom, d / 2, t)
        return Outline.Rounded(
            RoundRect(
                rr, topLeft = CornerRadius(tr), topRight = CornerRadius(tr),
                bottomRight = CornerRadius(br), bottomLeft = CornerRadius(br),
            ),
        )
    }
}

/**
 * The record, drawn inside the cover's (rotating) layer. [t] is the morph: at 0 the plain cover,
 * at 1 a black disc whose paper label is the whole cover art, shrunk into the middle.
 * [angle] is the record's turn: the light's reflections are drawn turned back by it, so they stay
 * still while the grooves spin under them, which is what makes it read as spinning.
 */
private fun DrawScope.drawVinyl(t: Float, angle: Float, content: () -> Unit) {
    val d = minOf(size.width, size.height) * 0.84f
    val r = d / 2
    val c = center
    val a = t.coerceIn(0f, 1f)
    val labelR = r * 0.36f
    // Vinyl.
    drawCircle(Color(0xFF0C0C0E).copy(alpha = a), r, c)
    // Grooves: fine rings, a little lighter every few for the bands between tracks.
    var g = labelR + 6f
    var k = 0
    while (g < r - 3f) {
        drawCircle(Color.White.copy(alpha = (if (k % 9 == 0) 0.08f else 0.035f) * a), g, c, style = Stroke(1f))
        g += 4.5f; k++
    }
    // Reflections, held still against the spin.
    rotate(-angle, c) {
        drawCircle(
            Brush.sweepGradient(
                0f to Color.Transparent, 0.1f to Color.White.copy(alpha = 0.16f * a), 0.18f to Color.Transparent,
                0.5f to Color.Transparent, 0.6f to Color.White.copy(alpha = 0.12f * a), 0.68f to Color.Transparent, 1f to Color.Transparent,
                center = c,
            ),
            r, c,
        )
    }
    // The label: the whole cover, scaled from full size into the middle as the morph runs.
    val labelScale = 1f + ((labelR * 2) / minOf(size.width, size.height) * 1.02f - 1f) * a
    val clipR = mix(maxOf(size.width, size.height), labelR, a)
    clipPath(Path().apply { addOval(Rect(c, clipR)) }) {
        scale(labelScale, c) { content() }
    }
    // Label rim and the spindle hole.
    drawCircle(Color.Black.copy(alpha = 0.35f * a), labelR, c, style = Stroke(2f))
    drawCircle(Color(0xFFE9E9E4).copy(alpha = a), r * 0.035f, c)
    drawCircle(Color(0xFF0C0C0E).copy(alpha = a), r * 0.018f, c)
}

/** Tonearm in the hero's top-right: pivot, arm and headshell. [down] 1 = resting on the record. */
private fun DrawScope.drawTonearm(alpha: Float, down: Float) {
    val d = minOf(size.width, size.height) * 0.84f
    val r = d / 2
    val pivot = Offset(center.x + r * 0.98f, center.y - r * 0.92f)
    val len = r * 1.32f
    // Pointing down-left; lowering swings it in over the grooves.
    val deg = 112f + 24f * down
    val rad = Math.toRadians(deg.toDouble())
    val tip = Offset(pivot.x + (len * cos(rad)).toFloat(), pivot.y + (len * sin(rad)).toFloat())
    val metal = Color(0xFFD9D9D4).copy(alpha = alpha)
    val dark = Color(0xFF2A2A2C).copy(alpha = alpha)
    drawLine(Color.Black.copy(alpha = 0.25f * alpha), pivot + Offset(6f, 8f), tip + Offset(6f, 8f), 10f, StrokeCap.Round)
    drawLine(metal, pivot, tip, 7f, StrokeCap.Round)
    rotate(deg - 90f, tip) {
        drawRoundRect(dark, Offset(tip.x - 13f, tip.y - 4f), Size(26f, 34f), CornerRadius(5f))
    }
    drawCircle(dark, 26f, pivot)
    drawCircle(metal, 15f, pivot)
}

/**
 * How far the cover is from the mini player's thumbnail (0) to its place on the sheet (1), for
 * sheet progress [p]: it reaches its place on the sheet by 40% open and stays with it from there, eased so
 * the hand-over is smooth.
 */
private fun coverAttach(p: Float): Float {
    val t = (p / 0.4f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Suspends until the main thread's message queue has nothing left to run (or 3 s, at most). */
private suspend fun awaitMainIdle() {
    withTimeoutOrNull(3000) {
        kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
            val queue = android.os.Looper.getMainLooper().queue
            val handler = android.os.MessageQueue.IdleHandler { if (cont.isActive) cont.resume(Unit) {}; false }
            queue.addIdleHandler(handler)
            cont.invokeOnCancellation { queue.removeIdleHandler(handler) }
        }
    }
}
