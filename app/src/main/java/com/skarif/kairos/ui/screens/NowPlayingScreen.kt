package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.theme.OnTop
import androidx.compose.animation.core.LinearEasing
import com.skarif.kairos.online.ListenTogether
import androidx.compose.ui.graphics.BlendMode
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.isRadio
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import com.skarif.kairos.ui.components.liquidGlass
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import com.skarif.kairos.ui.theme.LocalPlayerColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.State
import com.skarif.kairos.data.ControlStyle
import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import com.skarif.kairos.ui.components.Pill
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.runtime.produceState
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.gestures.detectDragGestures
import com.skarif.kairos.ui.components.detectSidewaysFirst
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.components.glassBar
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.formatLabel
import kotlinx.coroutines.launch
import com.skarif.kairos.online.VideoState
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.media3.common.Player
import com.skarif.kairos.data.PlayerLayout
import com.skarif.kairos.data.VisualizerStyle
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.perf.PerfLog
import com.skarif.kairos.ui.LyricsState
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.AudioVisualizer
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.PlayerControls
import com.skarif.kairos.ui.components.PressScaleHolder
import com.skarif.kairos.ui.components.ShakeDetector
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.VolumeSlider
import com.skarif.kairos.ui.motion.PlayerMotion
import com.skarif.kairos.ui.motion.Swipe
import com.skarif.kairos.ui.player.CoverLayout
import com.skarif.kairos.ui.player.PlayerController
import com.skarif.kairos.ui.player.PlayerPage
import kotlin.math.abs
import kotlin.math.atan2
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * The full player's main page. The cover itself is drawn by the player layer underneath, so it
 * can morph from the mini player; this page draws everything on top of it and handles the
 * cover's gestures: sideways to change song, down to close.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingPane(
    vm: MainViewModel,
    ctrl: PlayerController,
    fit: CoverLayout.Fit,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    onEqualizer: () -> Unit,
    onSleep: () -> Unit,
    onMoods: () -> Unit,
    onAlbum: (Long) -> Unit,
    onOpenCollection: (String) -> Unit,
    onSkip: (dir: Int, velocityX: Float) -> Unit,
    hasPrev: Boolean,
    hasNext: Boolean,
) {
    val c = P.colors
    val song by vm.currentSong.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    // Shake the phone to reshuffle what's coming up; only while this page is actually showing.
    val haptic = LocalHapticFeedback.current
    var artistPick by remember { mutableStateOf<List<String>?>(null) }
    ShakeDetector(LocalPlayerVisible.current.value && ctrl.page == PlayerPage.MAIN) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        vm.reshuffle()
    }
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    // Song / Video: the video is only looked for while the player is open, and the picture is dropped
    // (back to the sound, same second) when the player closes or the app goes to the background.
    val videoState by vm.videoState.collectAsStateWithLifecycle()
    val wantsVideo by vm.wantsVideo.collectAsStateWithLifecycle()
    val wantsVideoNow = rememberUpdatedState(wantsVideo)
    // Video was on, but this song has none: the player has already gone back to the sound; a small note
    // says so for a few seconds and offers to look for a video.
    val videoFellBack by vm.videoFellBack.collectAsStateWithLifecycle()
    val lyricsState by vm.lyrics.collectAsStateWithLifecycle()
    val hasSyncedLyrics = (lyricsState as? LyricsState.Ready)?.lyrics?.let { it.synced && !it.isEmpty() } == true
    val s = song ?: return
    val showToggle = vm.onlineName != null && s.volume == ONLINE_VOLUME
    // Must match the cover rectangle in PlayerSheet: both take it from CoverLayout.fit.
    val heroHeight = fit.heroDp.dp
    val k = fit.scale // everything under the cover is sized by this (see CoverLayout.fit)
    val liked = s.id in favs
    val from by vm.playingFrom.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Over a playing video the cover's buttons fade away after a few seconds; a tap brings them back.
    var chromeShown by remember { mutableStateOf(true) }
    var chromeTouched by remember { mutableIntStateOf(0) } // a tap on a cover button starts the wait again
    LaunchedEffect(chromeShown, chromeTouched, wantsVideo, now.playWhenReady, videoFellBack, settings.videoAutoHide) {
        if (chromeShown && settings.videoAutoHide && wantsVideo && now.playWhenReady && !videoFellBack) { delay(3_500); chromeShown = false }
    }
    val chrome = chromeShown || !settings.videoAutoHide || !wantsVideo || videoFellBack
    // Layout: Classic = full-width hero; Card = inset rounded cover with the info below. Must match PlayerSheet (see CoverLayout).
    val card = settings.look.layout == PlayerLayout.CARD
    val screenCfg = LocalConfiguration.current
    val statusDp: Dp = with(LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    val sideDp: Dp = fit.cardSideDp.dp
    val insetDp: Dp = ((screenCfg.screenWidthDp.dp - sideDp) / 2f).coerceAtLeast(0.dp)
    val coverBottom: Dp = if (card) statusDp + CoverLayout.CARD_BAR_DP.dp + sideDp else heroHeight
    // Buttons sit on the cover in Classic (dark glass, white), and on the page in Card.
    // Mono: a square-cornered cover with nothing over it but the bar and the seek line on its edge.
    val mono = P.style.template == com.skarif.kairos.data.AppTemplate.MONO
    // Stage: the cover edge to edge with square corners, no caption on it; it meets the page along its foot.
    val stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    // Mono: bare ink icons, on a faint paper disc so they still read on a dark cover.
    val barContainer = if (mono) c.bg.copy(alpha = 0.55f) else if (stage) Color(0x33000000) else if (card || onNightPage()) c.card else Color(0x59000000)
    val barRim = if (stage) Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape) else Modifier
    val barContent = if (card || mono) c.text else Color.White
    val barIcon = if (onNightPage()) c.text else barContent
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var speedDialog by remember { mutableStateOf(false) }
    var videoHelp by remember { mutableStateOf<VideoState?>(null) }
    var videoPicker by remember { mutableStateOf(false) }
    if (videoPicker) VideoPickerDialog(vm, s) { videoPicker = false }
    val onlineNav = LocalOnlineNav.current
    var togetherSheet by remember { mutableStateOf(false) }
    if (togetherSheet) ListenTogetherSheet(vm) { togetherSheet = false }
    if (menu) PlayerMenu(vm, s, onAlbum, { a -> onOpenCollection("artist:$a") }, onEqualizer) { menu = false }
    if (speedDialog) SpeedDialog(vm) { speedDialog = false }
    videoHelp?.let { st ->
        val err = st as? VideoState.Error
        // What to do about a song with no video, as the app's usual sheet (it was a plain dialog).
        ActionSheet(
            title = if (err != null) "Couldn't check for a video" else "No video for this song",
            subtitle = err?.reason ?: if (err != null) "YouTube didn't answer. Try again, or pick a video yourself."
            else "Only official music videos play here: lyric videos and still covers are skipped.",
            art = {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(c.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(Ic.Video, null, tint = c.accent, modifier = Modifier.size(24.dp))
                }
            },
            quick = listOf(
                SheetAction("Pick a video", Ic.Search) { videoPicker = true },
                SheetAction(if (err != null) "Retry" else "Check again", Ic.Refresh) { vm.retryVideoCheck(s) },
            ),
            groups = listOf(listOf(
                SheetAction("Search in Videos", Ic.Video) {
                    ctrl.collapse()
                    onlineNav.search("${s.title} ${s.artist}".trim(), OnlineKind.VIDEOS)
                },
            )),
            onDismiss = { videoHelp = null },
        )
    }

    // Pulling down anywhere on the player closes it once the page is scrolled to the top,
    // with the same swipe rule as the cover (before, only the cover could be dragged).
    val pullToClose = remember(ctrl) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Already pulling the sheet: keep moving it both ways instead of scrolling.
                if (ctrl.dragging && source == NestedScrollSource.UserInput) {
                    ctrl.dragBy(available.y)
                    return available.copy(x = 0f)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    ctrl.dragBy(available.y)
                    return available.copy(x = 0f)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (ctrl.dragging) { ctrl.settle(available.y); return available }
                return Velocity.Zero
            }
        }
    }
    // Previous / play / next with shuffle and repeat, shared by every layout.
    val transport: @Composable (ControlStyle) -> Unit = { style ->
            PlayerControls(
                style, now.isPlaying, vm::previous, vm::toggle, vm::next,
                // Shuffle and repeat flank the transport. Tap Shuffle: Smart shuffle (with a dot), then
                // normal shuffle, then off.
                leading = {
                    ModeButton(
                        Ic.Shuffle,
                        when {
                            settings.smartShuffle -> "Smart shuffle on. Tap for normal shuffle"
                            now.shuffle -> "Shuffle on. Tap to turn off"
                            else -> "Shuffle off. Tap for Smart shuffle"
                        },
                        now.shuffle || settings.smartShuffle, vm::cycleShuffle,
                        badge = settings.smartShuffle, scale = k,
                    )
                },
                scale = k,
                trailing = {
                    ModeButton(
                        if (now.repeatMode == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat,
                        when (now.repeatMode) {
                            Player.REPEAT_MODE_ONE -> "Repeat one song"
                            Player.REPEAT_MODE_ALL -> "Repeat all"
                            else -> "Repeat off"
                        },
                        now.repeatMode != Player.REPEAT_MODE_OFF, vm::cycleRepeat,
                        scale = k,
                    )
                },
            )
    }
    val orbit = settings.look.layout == PlayerLayout.ORBIT
    val mood = settings.moodMix.isNotEmpty() || settings.songTone != com.skarif.kairos.playback.SongTone.NORMAL
    // Scrolled: the cards fade out under the clock instead of running through it. At the top it costs nothing.
    val scrolled by remember(ctrl) { derivedStateOf { ctrl.mainScroll.value > 0 } }
    val clock = WindowInsets.statusBars
    // Frosted white needs the page under it, which a layer of its own would hide: there the page's shade lies over the cards instead.
    val shade = if (com.skarif.kairos.ui.theme.LocalTopLayer.current != null) P.colors.bg else null
    val underClock = if (shade != null) Modifier.drawWithContent {
        drawContent()
        val h = clock.getTop(this) * 1.5f
        if (scrolled && h > 0f) drawRect(Brush.verticalGradient(0f to shade.copy(alpha = 0.6f), 1f to Color.Transparent, endY = h), size = size.copy(height = h))
    } else Modifier
        .graphicsLayer { compositingStrategy = if (scrolled) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
        .drawWithContent {
            drawContent()
            val h = clock.getTop(this).toFloat()
            if (scrolled && h > 0f) drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black, endY = h * 1.3f), size = size.copy(height = h * 1.3f), blendMode = BlendMode.DstIn)
        }
    Column(Modifier.fillMaxSize().then(underClock).nestedScroll(pullToClose).verticalScroll(ctrl.mainScroll).navigationBarsPadding()) {
        if (s.isStream) {
            StreamFirstPage(vm, ctrl, s, fit.pageDp, liked, onQueue, onEqualizer, onSleep, onMenu = { menu = true })
        } else if (orbit) {
            OrbitFirstPage(
                vm, ctrl, s, fit.pageDp, liked, onSkip, hasPrev, hasNext, onLyrics, onQueue, onEqualizer, onSleep, onMoods, mood,
                onMenu = { menu = true },
                toggle = {
                    if (showToggle) ModeToggle(
                        videoState, wantsVideo,
                        onSelect = { video -> if (video) ctrl.vinyl = false; vm.setVideo(video) },
                        onUnavailable = { st -> videoHelp = st },
                    )
                },
                controls = { transport(ControlStyle.GLYPH) },
            )
        } else if (settings.look.layout == PlayerLayout.SPOTLIGHT) {
            SpotFirstPage(
                vm, ctrl, s, fit.pageDp, liked, onSkip, hasPrev, hasNext, onLyrics, onQueue,
                onMenu = { menu = true },
                onArtist = {
                    val all = splitArtists(s.artist)
                    if (all.size == 1) onOpenCollection("artist:${all.first()}") else menu = true
                },
                toggle = {
                    if (showToggle) ModeToggle(
                        videoState, wantsVideo,
                        onSelect = { video -> if (video) ctrl.vinyl = false; vm.setVideo(video) },
                        onUnavailable = { st -> videoHelp = st },
                    )
                },
            )
        } else if (settings.look.layout == PlayerLayout.PHOTO) {
            PhotoFirstPage(
                vm, ctrl, s, fit.pageDp, liked, from, onSkip, hasPrev, hasNext, onLyrics, onQueue, onMoods,
                onMenu = { menu = true },
                toggle = {
                    if (showToggle) ModeToggle(
                        videoState, wantsVideo,
                        onSelect = { video -> if (video) ctrl.vinyl = false; vm.setVideo(video) },
                        onUnavailable = { st -> videoHelp = st },
                    )
                },
            )
        } else {
        Box(Modifier.fillMaxWidth().height(coverBottom + 16.dp)) {
            Box(Modifier.fillMaxWidth().height(coverBottom).then(if (card || mono || stage) Modifier else Modifier.clip(RoundedCornerShape(bottomStart = 46.dp, bottomEnd = 46.dp)))) {
                Box(
                    // Card: only the card itself takes the cover's gestures.
                    (if (card) Modifier.align(Alignment.TopCenter).padding(top = statusDp + CoverLayout.CARD_BAR_DP.dp).size(sideDp) else Modifier.fillMaxSize())
                        // Long-press the cover: vinyl mode on or off (not over a video).
                        // Double-tap a video: fill the cover, or fit it whole.
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { if (wantsVideoNow.value) { chromeShown = !chromeShown; chromeTouched++ } },
                                onDoubleTap = { if (wantsVideoNow.value) ctrl.videoFill = !ctrl.videoFill },
                                onLongPress = {
                                    if (wantsVideoNow.value) return@detectTapGestures
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ctrl.vinyl = !ctrl.vinyl
                                },
                            )
                        }
                        // Two gestures, never both on one drag:
                        //  - Vinyl: turn the record to scrub (one full turn is 10 seconds of music).
                        //  - Otherwise: a sideways swipe changes song. Only sideways: the cover no longer
                        //    takes vertical drags, so those scroll the player (and pull it closed from the
                        //    top) like anywhere else. Before, any drag on the cover was taken, its direction
                        //    guessed from the first few pixels, and an upward drag closed the player instead
                        //    of scrolling it.
                        .pointerInput(s.id, hasPrev, hasNext, ctrl.vinyl) {
                            if (ctrl.vinyl) {
                                var turned = 0f
                                detectDragGestures(
                                    onDragStart = { turned = 0f; ctrl.vinylHeld = true },
                                    onDragEnd = {
                                        ctrl.vinylHeld = false
                                        val to = vm.position.value + (turned / 360f * 10_000f).toLong()
                                        vm.seekTo(to.coerceIn(0L, (vm.now.value.durationMs - 500).coerceAtLeast(0L)))
                                    },
                                    onDragCancel = { ctrl.vinylHeld = false },
                                ) { change, _ ->
                                    change.consume()
                                    val c0 = Offset(size.width / 2f, size.height / 2f)
                                    fun deg(o: Offset) = Math.toDegrees(atan2((o.y - c0.y).toDouble(), (o.x - c0.x).toDouble())).toFloat()
                                    var d = deg(change.position) - deg(change.previousPosition)
                                    if (d > 180f) d -= 360f else if (d < -180f) d += 360f
                                    turned += d
                                    ctrl.vinylAngle += d
                                }
                                return@pointerInput
                            }
                            // Sideways first: also right after a flick of the page, while it is still gliding
                            // (the page used to swallow that swipe; see detectSidewaysFirst).
                            detectSidewaysFirst(
                                onDrag = { dx ->
                                    // Resist at the ends of the queue.
                                    val nx = ctrl.skipX.value + dx
                                    val edge = (nx > 0 && !hasPrev) || (nx < 0 && !hasNext)
                                    ctrl.skipX.snapNow(if (edge) ctrl.skipX.value + dx * 0.3f else nx)
                                },
                                // Shared swipe rule: 72 dp or a quick flick, same as everywhere else.
                                onEnd = { vx -> onSkip(Swipe.decide(ctrl.skipX.value, vx, density), vx) },
                                onCancel = { onSkip(0, 0f) },
                            )
                        },
                )
                // Scrims keep the buttons and the title readable on any cover, light or dark.
                // Shown quickly, hidden slowly.
                val chromeIn = fadeIn(tween(250))
                val chromeOut = fadeOut(tween(1_200))
                if (!card && !mono) androidx.compose.animation.AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), chromeIn, chromeOut) {
                    Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent))))
                }
                if (stage && !wantsVideo) Box(
                    Modifier.fillMaxWidth().height(130.dp).align(Alignment.BottomCenter)
                        // The picture sinks into the page at its foot, so the facts read on any cover and there is no hard seam.
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.55f to c.bg.copy(alpha = if (c.dark) 0.42f else 0.55f), 1f to c.bg.copy(alpha = if (c.dark) 0.62f else 0.92f))),
                )
                if (stage) StageStats(vm, s, Modifier.align(Alignment.BottomCenter))
                if (!wantsVideo && !card && !mono && !stage) Box(
                    Modifier.fillMaxWidth().height(200.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000), Color(0xB3000000)))),
                )
                androidx.compose.animation.AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), chromeIn, chromeOut) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleButton(Ic.Down, "Close player", { ctrl.collapse() }, barRim, size = if (stage) 42.dp else 52.dp, container = barContainer, content = barIcon, iconSize = if (stage) 18.dp else 20.dp)
                    if (showToggle) {
                        // Online songs: Song | Video, like YouTube Music. ("Playing from" moves to the cover's caption.)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            ModeToggle(
                                videoState,
                                wantsVideo,
                                onSelect = { video ->
                                    if (video) ctrl.vinyl = false // a record and a video can't share the cover
                                    vm.setVideo(video)
                                },
                                onUnavailable = { st -> videoHelp = st },
                            )
                        }
                    } else {
                        // "Playing from": where this queue came from, like Spotify's header.
                        if (stage) Text(
                            "PLAYING FROM ${from ?: s.album}", Modifier.weight(1f), style = T.kicker.copy(fontSize = 18.sp, textAlign = TextAlign.Center),
                            color = barContent, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        ) else Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PLAYING FROM", style = T.kicker, color = barContent.copy(alpha = 0.8f))
                            Text(from ?: s.album, style = T.smallStrong, color = barContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // Listen together, in plain sight: lit while a session is on.
                    if (vm.onlineName != null) TogetherButton(
                        vm, { togetherSheet = true }, barRim, size = if (stage) 42.dp else 52.dp, iconSize = if (stage) 18.dp else 20.dp,
                        container = barContainer, content = barIcon,
                    )
                    if (stage) CircleButton(Ic.Share, "Share", { shareSong(ctx, s) }, barRim, size = 42.dp, container = barContainer, content = barIcon, iconSize = 18.dp)
                    else CircleButton(Ic.More, "More options", { menu = true }, barRim, container = barContainer, content = barIcon)
                }
                }
                // Video is on but this song has none (or the lookup failed): the cover keeps the artwork,
                // and a card on it says so and offers the way out. It stays until the song changes, a video
                // turns up, or the listener goes back to Audio (it used to be a 6 s toast that was easy to miss).
                androidx.compose.animation.AnimatedVisibility(
                    visible = videoFellBack && showToggle,
                    modifier = (if (card) Modifier.align(Alignment.BottomCenter).padding(bottom = (sideDp / 2 - 60.dp).coerceAtLeast(8.dp)) else Modifier.align(Alignment.Center)).padding(horizontal = 28.dp),
                    enter = fadeIn(tween(220)) +
                        scaleIn(tween(260), initialScale = 0.92f),
                    exit = fadeOut(tween(200)),
                ) {
                    val failed = videoState is VideoState.Error
                    Column(
                        Modifier.clip(Shapes.item).background(Color(0xB3000000))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), Shapes.item)
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Ic.Video, null, tint = Color.White, modifier = Modifier.size(26.dp))
                        Text(
                            if (failed) "Couldn't check for a video" else "No video for this song",
                            style = T.smallBold, color = Color.White, textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.clip(CircleShape).background(P.colors.accent)
                                    .clickable(role = Role.Button) { videoPicker = true }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) { Text("Find video", style = T.smallBold, color = P.colors.onAccent) }
                            // The way out: back to Audio, which closes this card (Video comes back when you pick it).
                            Box(
                                Modifier.clip(CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                    .clickable(role = Role.Button) { vm.setVideo(false) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) { Text("Keep audio", style = T.smallStrong, color = Color.White) }
                            if (failed) Box(
                                Modifier.clip(CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                    .clickable(role = Role.Button) { vm.retryVideoCheck(s) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) { Text("Retry", style = T.smallStrong, color = Color.White) }
                        }
                    }
                }
                // Video controls. They are drawn here, after the gesture layer, so they get the touches;
                // the video itself is drawn by the player layer underneath this page.
                // Bottom right, in a row like a video player's: captions, auto-hide, fill or fit. Kept clear of the
                // cover's rounded corner.
                if (wantsVideo) androidx.compose.animation.AnimatedVisibility(chrome, Modifier.align(Alignment.BottomEnd), chromeIn, chromeOut) { Row(
                    Modifier.padding(end = 18.dp + (if (card) insetDp else 0.dp), bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    @Composable fun VideoButton(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) = CircleButton(
                        icon = icon, contentDescription = label, onClick = { chromeTouched++; onClick() }, size = 40.dp,
                        container = if (on) Color(0xB3FFFFFF) else Color(0x80000000), content = if (on) Color.Black else Color.White, iconSize = 19.dp,
                    )
                    if (hasSyncedLyrics) VideoButton(
                        Ic.Lyrics, if (settings.videoSubtitles) "Hide lyrics subtitles" else "Show lyrics as subtitles", settings.videoSubtitles,
                    ) { vm.updateSettings { it.copy(videoSubtitles = !it.videoSubtitles) } }
                    VideoButton(
                        Ic.EyeOff, if (settings.videoAutoHide) "Keep buttons showing" else "Hide buttons while the video plays", settings.videoAutoHide,
                    ) { vm.updateSettings { it.copy(videoAutoHide = !it.videoAutoHide) } }
                    VideoButton(
                        if (ctrl.videoFill) Ic.FillFrame else Ic.FitFrame,
                        if (ctrl.videoFill) "Video fills cover; switch to fit" else "Video fits cover; switch to fill", false,
                    ) { ctrl.videoFill = !ctrl.videoFill }
                } }
                if (!wantsVideo && !card && !mono && !stage) Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 34.dp, end = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Online songs have no real album ("YouTube" is just the source): show only where it is playing
                    // from, and skip the album label, big title and "Open album".
                    val realAlbum = s.album.isNotBlank() && s.album != "YouTube" && s.album != "YouTube Music"
                    val shownFrom = from ?: s.album.takeIf { realAlbum }
                    if (showToggle && shownFrom != null) Text(
                        "Playing from $shownFrom", style = T.small, color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (realAlbum) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Ic.Music, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(if (s.year > 0) "${s.year}" else "Album", color = Color.White, style = T.smallStrong)
                    }
                    if (realAlbum) Text(
                        s.album, color = Color.White, style = T.big.copy(fontSize = 26.sp, lineHeight = 30.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Open album") { onAlbum(s.albumId) },
                    )
                    // A small frosted pill on the cover, not an underlined web link.
                    if (realAlbum) Text(
                        "Open album", color = Color.White, style = T.smallStrong,
                        modifier = Modifier.padding(top = 4.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .clickable(role = Role.Button) { onAlbum(s.albumId) }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
            // Mono: the seek line sits right on the cover's bottom edge.
            if (mono && !s.isRadio) MonoSeek(
                vm, now.durationMs.takeIf { it > 0 } ?: s.durationMs,
                Modifier.padding(top = coverBottom - 12.dp),
            )
        }

            Column(
                // At least as tall as the rest of the first page, so the weighted spacer below can push the tools to the bottom.
                Modifier.fillMaxWidth().heightIn(min = (fit.pageDp.dp - (coverBottom + 16.dp)).coerceAtLeast(0.dp)).padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp * k),
            ) {
                // Kairos: the heart is as tall as the title and artist lines together, measured from them.
                val kairosInfo = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS
                val density = LocalDensity.current
                var infoH by remember { mutableStateOf(0.dp) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    Modifier.weight(1f).then(if (kairosInfo) Modifier.onSizeChanged { infoH = with(density) { it.height.toDp() } } else Modifier),
                    horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Title first, then the artist under it (Spotify, Apple Music): the song is what you look for.
                    Crossfade(s.title, animationSpec = tween(300), label = "playerTitle") { title -> Text(
                        title, color = c.text, style = T.h2.copy(fontSize = ((if (stage) 44f else 30f) * k.coerceIn(0.82f, 1f)).sp, lineHeight = ((if (stage) 44f else 34f) * k.coerceIn(0.82f, 1f)).sp), textAlign = TextAlign.Start, maxLines = 1,
                        modifier = Modifier.liveMarquee(),
                    ) }
                    Crossfade((if (s.isRadio) now.streamTitle else null)
                            ?: if (stage && s.album.isNotBlank() && s.album != "YouTube" && s.album != "YouTube Music") "${s.artist} · ${s.album}" else s.artist,
                        animationSpec = tween(300), label = "playerArtist") { by -> Text(
                        by, color = c.muted, textAlign = TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = T.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(Shapes.small)
                            .cardClick("Open artist") {
                                if (s.isStream) return@cardClick
                                // One artist: straight there. Several ("A, B & C"): pick which one.
                                val all = splitArtists(s.artist)
                                if (all.size == 1) onOpenCollection("artist:${all.first()}") else artistPick = all
                            }.padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                    ) }
                    artistPick?.let { names ->
                        ActionSheet(
                            title = "Artists", subtitle = s.title,
                            art = { SongArt(vm, s, 52.dp, corner = 12.dp) },
                            groups = listOf(names.map { n -> SheetAction(n, Ic.Person) { onOpenCollection("artist:$n") } }),
                            onDismiss = { artistPick = null },
                        )
                    }
                    // Card layout: the cover has no caption on it, so the album goes under the title.
                    if (card && s.album.isNotBlank() && s.album != "YouTube" && s.album != "YouTube Music") Text(
                        s.album, color = c.muted, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start,
                        modifier = Modifier.clip(Shapes.small)
                            .cardClick("Open album") { onAlbum(s.albumId) }
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                    )
                }
                // Beside the title, right under the cover, is what is about this song: a small Download, and the heart.
                if (!stage && s.volume == ONLINE_VOLUME && vm.onlineName != null && !s.isStream) DownloadButton(vm, s, 44.dp * k, content = c.muted, iconSize = 22.dp * k)
                CircleButton(
                    if (liked) Ic.HeartFilled else Ic.Heart,
                    if (liked) "Remove from favourites" else "Add to favourites",
                    { vm.toggleFavorite(s.id) },
                    // A step smaller than the transport buttons: secondary actions, not the main ones.
                    size = if (kairosInfo && infoH > 0.dp) infoH else 46.dp * k,
                    container = if (mono || stage) Color.Transparent else if (liked) c.accent
                        else if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS && !onNightPage()) c.text.copy(alpha = 0.07f) else c.card,
                    content = if (mono) (if (liked) c.text else c.muted) else if (stage) c.text else if (liked) c.onAccent else c.text,
                    iconSize = (if (mono) 20.dp else if (stage) 26.dp else if (kairosInfo && infoH > 0.dp) infoH * 0.42f / k else 22.dp) * k,
                )
                if (stage) CircleButton(Ic.More, "More options", { menu = true }, size = 40.dp * k, container = Color.Transparent, content = c.muted, iconSize = 22.dp * k)
                }
                // WaveformSeek already renders elapsed and remaining time below the bars.
                // Keep a single timestamp row to avoid the duplicated labels in the player.
                if (settings.look.visualizer != VisualizerStyle.OFF) {
                    AudioVisualizer(
                        settings.look.visualizer, playing = now.isPlaying && LocalPlayerVisible.current.value,
                        height = 56.dp * k,
                    )
                }
                // Kairos: part of the spare room goes above the seek bar, so it sits nearer the controls it works with.
                val kairosSeek = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS && !card
                if (kairosSeek) Spacer(Modifier.weight(0.5f))
                if (s.isRadio) LiveBadge()
                else if (!mono) LiveWaveformSeek(
                    vm, now.durationMs.takeIf { it > 0 } ?: s.durationMs, s.id,
                    if (stage) Modifier.bleed(18.dp) else Modifier, barsHeight = (if (stage) 68 else 54).dp * k, seekCap = (settings.look.seekHeightDp * k).dp,
                )
                // Spare room is shared evenly: above the controls, and between the volume and the tools bar.
                // The controls and the volume stay together as one block.
                // Kairos: the same visible gap as between the controls and the volume bar (its 48 dp touch row centres a thin bar).
                if (kairosSeek) Spacer(Modifier.height(8.dp * k)) else Spacer(Modifier.weight(0.5f))
                val repeatMode = now.repeatMode
                transport(settings.look.controls)
                // The phone's volume, right under the controls it belongs with.
                // Clearly shorter than the seek bar: as wide as it, the two were taken for each other.
                if (!stage) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { VolumeSlider(Modifier.fillMaxWidth(0.6f), scale = k) }
                // The rest of the spare room, so the details lines and the tools bar under them always sit at the
                // bottom of the screen, whatever its height.
                Spacer(Modifier.weight(0.5f))
                val navPad = maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), 16.dp)
                // Track details: plain centred text, no chips. Above it, Find video, Smart shuffle and the speed
                // show when they apply, and can be tapped. Both sit above the tools bar, which stays at the very bottom.
                run {
                    // Audio / Video is the switch on the cover and the length is under the seek bar, so
                    // neither is repeated here. The bit depth and rate are what the phone outputs, and say so.
                    val sourceKind = if (s.volume == ONLINE_VOLUME) "Online" else "On this phone"
                    val noVideo = showToggle && (videoState is VideoState.Unavailable || videoState is VideoState.Error)
                    // While following a session the speed moves a little to stay in step: not the listener's speed.
                    val following = vm.together.collectAsStateWithLifecycle().value is ListenTogether.Mode.Following
                    val sped = abs(now.speed - 1f) > 0.01f && !following
                    // Always there, empty when nothing applies: a line that came and went made the player jump.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
                        val link = T.smallStrong
                        if (!noVideo && !settings.smartShuffle && !sped) Text(" ", style = link)
                        if (noVideo) Text("Find video", style = link, color = c.accent, modifier = Modifier.clickable(role = Role.Button) { videoHelp = videoState })
                        if (settings.smartShuffle) Text("Smart shuffle on", style = link, color = c.accent, modifier = Modifier.clickable(role = Role.Button) { vm.updateSettings { it.copy(smartShuffle = !it.smartShuffle) } })
                        if (sped) Text(speedLabel(now.speed), style = link, color = c.accent, modifier = Modifier.clickable(role = Role.Button) { speedDialog = true })
                    }
                    if (!stage) Text(
                        listOfNotNull(
                            sourceKind,
                            s.formatLabel().ifBlank { null },
                            now.output?.let { "Output $it" },
                        ).joinToString("  ·  "),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = T.small.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.muted,
                    )
                }
                // Stage: four bare icons, like its reference. Radio, Timer and Share are in the ••• menu and the top bar.
                // The tools are the last thing on the page, kept clear of the gesture bar.
                if (stage) Row(Modifier.padding(bottom = navPad + 10.dp).fillMaxWidth().padding(horizontal = 30.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    CircleButton(Ic.Mic, "Lyrics", onLyrics, size = 48.dp, container = Color.Transparent, content = c.muted, iconSize = 22.dp)
                    CircleButton(Ic.Sliders, "Equalizer", onEqualizer, size = 48.dp, container = Color.Transparent, content = c.muted, iconSize = 22.dp)
                    CircleButton(Ic.Moon, "Moods", onMoods, size = 48.dp, container = Color.Transparent, content = if (mood) c.text else c.muted, iconSize = 22.dp)
                    CircleButton(Ic.Queue, "Queue", onQueue, size = 48.dp, container = Color.Transparent, content = c.muted, iconSize = 22.dp)
                } else
                // The tools, together in one bar where the thumb rests: the five used most. Radio and Share are in the ••• menu.
                OnTop { Row(
                    Modifier.padding(bottom = navPad + 10.dp).fillMaxWidth()
                        .then(if (mono) Modifier.clip(Shapes.item).background(c.card) else Modifier.glassBar(Shapes.item))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    DockItem(Ic.Lyrics, "Lyrics", false, k, onLyrics)
                    DockItem(Ic.Queue, "Queue", false, k, onQueue)
                    DockItem(Ic.Moon, "Moods", mood, k, onMoods)
                    DockItem(Ic.Clock, "Timer", sleep.active, k, onSleep)
                    DockItem(Ic.Sliders, "EQ", false, k, onEqualizer)
                } }
            }
        }
            // The cards below the fold are composed after the player has finished opening, so the
            // opening animation's first frames only have the visible part of the player to build.
            var cardsReady by remember { mutableStateOf(false) }
            val shown = LocalPlayerVisible.current.value
            LaunchedEffect(shown) {
                if (shown && !cardsReady) {
                    delay(150)
                    snapshotFlow { PlayerMotion.animating }.first { !it }
                    PerfLog.state("player cards", "building")
                    cardsReady = true
                    delay(300)
                    PerfLog.state("player cards", null)
                }
            }
            if (cardsReady && !s.isStream) NowPlayingCards(vm, s, onQueue = onQueue, onLyrics = onLyrics, onOpenCollection = onOpenCollection)
    }
}

/**
 * Shuffle or repeat beside the transport buttons. [badge] is a small dot (Smart shuffle is on);
 * long-press runs [onLongClick].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModeButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
    badge: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    scale: Float = 1f,
) {
    val c = P.colors
    val mono = P.style.template == com.skarif.kairos.data.AppTemplate.MONO
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.size(48.dp * scale)
            .clip(CircleShape)
            .background(if (active && !mono) c.ink else Color.Transparent)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick?.let { lc ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        lc()
                    }
                },
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Mono: thin grey glyphs; on is ink, off is grey, no filled circle.
        Icon(icon, description, tint = if (mono) (if (active) c.text else c.muted) else if (active) c.inkFg else c.text, modifier = Modifier.size((if (mono) 20.dp else 26.dp) * scale))
        if (badge) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(10.dp)
                .clip(CircleShape).background(c.accent)
                .border(1.5.dp, if (active && !mono) c.ink else c.bg, CircleShape),
        )
    }
}

/** One tool in the bar under the transport buttons; a longer label gets more of the width, so that they all fit on a narrow phone. */
@Composable
private fun RowScope.DockItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    scale: Float = 1f,
    onClick: () -> Unit,
) {
    val c = P.colors
    val press = remember { MutableInteractionSource() }
    Column(
        Modifier.weight(label.length + 4f)
            .then(PressScaleHolder.modifier(press, 0.94f))
            .clip(Shapes.art)
            // A chip, not the accent colour: that is a dim grey with a grey cover, and "on" looked switched off.
            .background(if (active) c.text.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(vertical = 9.dp * scale),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp * scale),
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(25.dp * scale))
        Text(label, style = T.small, color = if (active) c.text else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Audio | Video, at the top of the cover. A white pill slides (on a spring) to the chosen half.
 * Video is only choosable once a video was found: while it's being looked for its label shimmers;
 * with no video it stays dimmed, the pill can't go there, and a tap gives a little shake and opens
 * the options to find one. A found video that isn't showing gets a dot that pulses a few times.
 */
@Composable
private fun ModeToggle(state: VideoState, video: Boolean, onSelect: (Boolean) -> Unit, onUnavailable: (VideoState) -> Unit) {
    val videoReady = state is VideoState.Available
    val checking = state is VideoState.Checking
    val canExplain = state is VideoState.Unavailable || state is VideoState.Error
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var audioBox by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var videoBox by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val target = if (video) videoBox else audioBox
    val pillSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 480f)
    val left = remember { Animatable(0f) }
    val wide = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (target.width <= 0f) return@LaunchedEffect
        // The first placement lands at once; after that the pill slides.
        if (wide.value <= 0f) { left.snapTo(target.left); wide.snapTo(target.width); return@LaunchedEffect }
        launch { wide.animateTo(target.width, pillSpring) }
        left.animateTo(target.left, pillSpring)
    }
    val pillLeft by left.asState()
    val pillWidth by wide.asState()
    // The pill stretches a little toward where it's going while it travels, like a drop of liquid.
    val travel = abs(pillLeft - target.left)
    val shake = remember { Animatable(0f) }
    // White in the light theme, like the round buttons beside it.
    val white = onNightPage()
    Row(
        Modifier.clip(CircleShape)
            .background(if (white) com.skarif.kairos.ui.components.onPageFill() else Color(0x59000000))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(3.dp)
            .drawBehind {
                if (pillWidth <= 0f) return@drawBehind
                val stretch = (travel * 0.35f).coerceAtMost(size.height * 0.6f)
                val l = if (target.left > pillLeft) pillLeft else pillLeft - stretch
                drawRoundRect(
                    if (white) Color(0xFF151515) else Color.White, topLeft = Offset(l, 0f), size = Size(pillWidth + stretch, size.height),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeSegment(
            "Audio", Ic.Music, selected = !video, available = true, checking = false, hint = false,
            modifier = Modifier.onPlaced { audioBox = androidx.compose.ui.geometry.Rect(it.positionInParent(), it.size.toSize()) },
        ) {
            // Also when Audio already shows: Video may still be chosen with this song having none, and this is
            // how you say "audio is fine", which closes the "No video for this song" card.
            if (video) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelect(false)
        }
        ModeSegment(
            "Video", Ic.Video, selected = video, available = videoReady, checking = checking, hint = videoReady && !video,
            modifier = Modifier
                .onPlaced { videoBox = androidx.compose.ui.geometry.Rect(it.positionInParent(), it.size.toSize()) }
                .graphicsLayer { translationX = shake.value },
        ) {
            when {
                videoReady -> if (!video) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(true) }
                canExplain -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        for (x in listOf(7f, -6f, 4f, -2f, 0f)) shake.animateTo(x, tween(45))
                    }
                    onUnavailable(state)
                }
                else -> {} // still looking
            }
        }
    }
}

@Composable
private fun ModeSegment(
    label: String, icon: ImageVector, selected: Boolean, available: Boolean, checking: Boolean, hint: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val words = if (onNightPage()) Color(0xFF151515) else Color.White
    val fg by animateColorAsState(
        when { selected -> if (words == Color.White) Color.Black else Color.White; available -> words; else -> words.copy(alpha = 0.42f) },
        tween(220), label = "segmentColor",
    )
    // Looking for the video: the label breathes instead of a spinner squeezed next to it.
    val shimmer = if (checking) {
        val t = rememberInfiniteTransition(label = "videoCheck")
        t.animateFloat(0.35f, 0.95f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "videoCheckAlpha").value
    } else 1f
    // On a narrow phone both words don't fit beside the round buttons: the one not chosen is just its picture.
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 392
    val named = selected || !narrow
    val press = remember { MutableInteractionSource() }
    Row(
        modifier
            .then(PressScaleHolder.modifier(press, 0.92f))
            .clip(CircleShape)
            .selectable(selected = selected, interactionSource = press, indication = null, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (narrow) 11.dp else 14.dp, vertical = 7.dp)
            .graphicsLayer { alpha = shimmer },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, if (named) null else label, tint = fg, modifier = Modifier.size(15.dp))
        if (named) Text(label, style = T.smallStrong, color = fg, maxLines = 1, softWrap = false)
        // A video was found and isn't showing: an accent dot that sends out a few rings, then rests.
        val dot by animateFloatAsState(if (hint) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "videoDot")
        val ring = remember { Animatable(0f) }
        LaunchedEffect(hint) {
            ring.snapTo(0f)
            if (hint) repeat(3) { ring.snapTo(0f); ring.animateTo(1f, tween(1000, easing = LinearOutSlowInEasing)) }
            ring.snapTo(0f)
        }
        if (dot > 0.01f) {
            val accent = P.colors.accent
            Box(
                Modifier.size(6.dp).graphicsLayer { scaleX = dot; scaleY = dot }.drawBehind {
                    val p = ring.value
                    if (p > 0f) drawCircle(accent.copy(alpha = 0.6f * (1f - p)), radius = size.minDimension / 2f * (1f + 2.2f * p))
                    drawCircle(accent)
                },
            )
        }
    }
}


/**
 * Choose a song's video by hand. Used when the automatic match found nothing (or the wrong clip):
 * the same YouTube video search the Search tab uses, right inside the player. The choice is kept
 * for this song and the player switches to Video as soon as it is ready.
 */
@Composable
internal fun VideoPickerDialog(vm: MainViewModel, song: SongEntity, onDismiss: () -> Unit) {
    val c = P.colors
    val state by vm.videoState.collectAsStateWithLifecycle()
    val current = (state as? VideoState.Available)?.takeIf { it.songId == song.id }?.videoId
    var results by remember(song.id) { mutableStateOf<List<SongEntity>?>(null) }
    var failed by remember(song.id) { mutableStateOf(false) }
    var attempt by remember(song.id) { mutableIntStateOf(0) }
    LaunchedEffect(song.id, attempt) {
        failed = false
        results = null
        try {
            results = vm.videoChoices(song)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    KairosDialog(
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Pick a video", color = c.text)
                Text("${song.title} · ${song.artist}", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            val list = results
            // A plain Column: the dialog's text slot already scrolls, and a LazyColumn inside a
            // scrolling box gets an endless height and crashes the app as soon as results arrive.
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    failed -> {
                        Text("Couldn't search YouTube right now. Check the connection and try again.", color = c.muted, style = T.body)
                        Pill("Try again", { attempt++ }, icon = Ic.Refresh)
                    }
                    list == null -> repeat(4) { k ->
                        // Placeholder rows while searching, the same shape as the results.
                        val t = rememberInfiniteTransition(label = "pickerSkeleton")
                        val a by t.animateFloat(0.35f, 0.75f, infiniteRepeatable(tween(650, delayMillis = k * 90), RepeatMode.Reverse), label = "pickerSkeletonAlpha")
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).graphicsLayer { alpha = a }, verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(width = 84.dp, height = 48.dp).clip(Shapes.small).background(c.chip))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.fillMaxWidth(0.9f).height(12.dp).clip(CircleShape).background(c.chip))
                                Box(Modifier.fillMaxWidth(0.5f).height(10.dp).clip(CircleShape).background(c.chip))
                            }
                        }
                    }
                    list.isEmpty() -> Text("No videos came up for this song.", color = c.muted, style = T.body)
                    else -> for (v in list.take(12)) {
                        val chosen = v.fileName == current
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(Shapes.small)
                                .background(if (chosen) c.accent.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable(role = Role.Button) {
                                    if (!chosen) vm.chooseVideo(song, v.fileName)
                                    onDismiss()
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // A wide thumbnail with the length on it, like YouTube's.
                            Box(Modifier.size(width = 84.dp, height = 48.dp).clip(Shapes.small).background(c.chip)) {
                                RemoteArtWide(vm, v.artUrl, Modifier.matchParentSize())
                                if (v.durationMs > 0) Text(
                                    formatTime(v.durationMs), style = T.small.copy(fontSize = 10.sp), color = Color.White,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp)
                                        .clip(RoundedCornerShape(4.dp)).background(Color(0xB3000000)).padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(v.title, color = c.text, style = T.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(v.artist, color = c.muted, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (chosen) Icon(Ic.Check, "Playing this video", tint = c.accent, modifier = Modifier.padding(start = 8.dp).size(20.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Close", color = c.muted) } },
    )
}

/** A video thumbnail, kept wide (16:9) instead of cropped to a square like song art. */
@Composable
private fun RemoteArtWide(vm: MainViewModel, url: String?, modifier: Modifier) {
    val bmp by produceState<android.graphics.Bitmap?>(null, url) { value = url?.let { vm.remoteArt(it, 160) } }
    bmp?.let { Image(remember(it) { it.asImageBitmap() }, null, modifier, contentScale = ContentScale.Crop) }
}


/**
 * The Orbit player (the Midnight template), laid out like its reference: a plain bar (close, the
 * Audio | Video switch, menu), the title in light type with the heart, the round cover inside a
 * frosted glass ring whose arc is the progress (drag along it to seek) with the time under it, the
 * transport as plain glyphs, and a floating glass dock with the cover in the middle.
 *
 * The cover itself is drawn by the player sheet (it moves between pages and the mini player); this
 * page draws the ring around it and must put it where CoverLayout.orbit* says, as the sheet does.
 */
@Composable
private fun OrbitFirstPage(
    vm: MainViewModel, ctrl: PlayerController, s: SongEntity, pageDp: Float, liked: Boolean,
    onSkip: (dir: Int, velocityX: Float) -> Unit, hasPrev: Boolean, hasNext: Boolean,
    onLyrics: () -> Unit, onQueue: () -> Unit, onEqualizer: () -> Unit, onSleep: () -> Unit, onMoods: () -> Unit, mood: Boolean,
    onMenu: () -> Unit, toggle: @Composable () -> Unit, controls: @Composable () -> Unit,
) {
    val c = P.colors
    val density = LocalDensity.current
    val statusDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val wDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val ringDp = CoverLayout.orbitRingDp(wDp, pageDp)
    val coverDp = CoverLayout.orbitCoverDp(wDp, pageDp)
    // The whole screen tall, so the cards below (Lyrics, Up next) start under the screen edge, not over the player.
    Column(Modifier.fillMaxWidth().height(pageDp.dp)) {
        Spacer(Modifier.height(statusDp))
        Box(Modifier.fillMaxWidth().height(CoverLayout.ORBIT_BAR_DP.dp).padding(horizontal = 10.dp)) {
            OrbitIcon(Ic.Down, "Close player", Modifier.align(Alignment.CenterStart)) { ctrl.collapse() }
            Box(Modifier.align(Alignment.Center)) {
                // The grab handle, with the Audio | Video switch under it for online songs.
                Box(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).size(36.dp, 4.dp).clip(CircleShape).background(c.text.copy(alpha = 0.3f)))
                toggle()
            }
            OrbitIcon(Ic.More, "More options", Modifier.align(Alignment.CenterEnd), onClick = onMenu)
        }
        Row(
            Modifier.fillMaxWidth().height(CoverLayout.ORBIT_TITLE_DP.dp).padding(start = 24.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    s.title, style = T.h1.copy(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp),
                    color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(s.artist, style = T.bodyLarge.copy(fontWeight = FontWeight.Normal), color = c.text.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OrbitIcon(Ic.Moon, "Moods", tint = if (mood) c.accent else c.text, onClick = onMoods)
            OrbitIcon(if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Remove from favourites" else "Add to favourites", tint = if (liked) c.accent else c.text) {
                vm.toggleFavorite(s.id)
            }
        }
        Spacer(Modifier.height(18.dp))
        OrbitRing(vm, s, ringDp, coverDp, ctrl, onSkip, hasPrev, hasNext)
        // The ring is the seek bar (with the time under the cover), so there's no second one here.
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(horizontal = 22.dp)) { controls() }
        // The volume under the controls, as its own line.
        Box(Modifier.padding(horizontal = 34.dp).padding(top = 10.dp)) { SimpleVolume() }
        Spacer(Modifier.weight(0.7f))
        OrbitDock(vm, s, Modifier.padding(horizontal = 18.dp), onHome = { ctrl.collapse() }, onQueue = onQueue, onLyrics = onLyrics, onEqualizer = onEqualizer, onSleep = onSleep)
        Spacer(Modifier.height(16.dp + navDp))
    }
}

@Composable
private fun OrbitIcon(icon: ImageVector, description: String, modifier: Modifier = Modifier, tint: Color = P.colors.text, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier.size(46.dp).then(PressScaleHolder.modifier(press, 0.88f)).clip(CircleShape)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(24.dp)) }
}

/**
 * The frosted glass ring round the cover. Its arc is the song's progress, starting at the bottom and
 * running clockwise, with the time under the ring. Drag along the ring to seek; swipe the cover sideways to
 * change song.
 */
@Composable
private fun OrbitRing(
    vm: MainViewModel, s: SongEntity, ringDp: Float, coverDp: Float, ctrl: PlayerController,
    onSkip: (dir: Int, velocityX: Float) -> Unit, hasPrev: Boolean, hasNext: Boolean,
) {
    val c = P.colors
    val now by vm.now.collectAsStateWithLifecycle()
    val duration = (now.durationMs.takeIf { it > 0 } ?: s.durationMs).coerceAtLeast(1L)
    val position = rememberLivePosition(vm, quarterPixelMs(duration, length = 2.5f))
    // While a finger drags the ring: where it is (0..1); the song jumps there on release.
    var scrub by remember { mutableStateOf<Float?>(null) }
    val shown by remember(duration) { derivedStateOf { scrub?.let { (it * duration).toLong() } ?: position.value } }
    val seconds by remember { derivedStateOf { shown / 1000 } }
    val arcTop = lerp(c.accent, Color.White, 0.55f)
    val density = LocalDensity.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.fillMaxWidth().height(ringDp.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(ringDp.dp).graphicsLayer { }.pointerInput(duration) {
                val outer = size.width / 2f
                val inner = with(density) { coverDp.dp.toPx() } / 2f
                val centre = Offset(size.width / 2f, size.height / 2f)
                fun frac(p: Offset): Float {
                    val d = p - centre
                    // 0 at the bottom, growing clockwise (screen y points down).
                    val deg = Math.toDegrees(atan2(d.y.toDouble(), d.x.toDouble())).toFloat()
                    return (((deg - 90f) % 360f + 360f) % 360f) / 360f
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dist = (down.position - centre).getDistance()
                    if (dist < inner || dist > outer + 12.dp.toPx()) return@awaitEachGesture
                    down.consume()
                    scrub = frac(down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        scrub = frac(ch.position)
                        ch.consume()
                    }
                    scrub?.let { vm.seekTo((it * duration).toLong()) }
                    scrub = null
                }
            },
        ) {
            val outer = size.minDimension / 2f
            val inner = coverDp.dp.toPx() / 2f
            // Frosted glass: a milky fill (brighter at the top-left, where light hits), a fine bright rim.
            val glass = Path().apply {
                fillType = PathFillType.EvenOdd
                addOval(Rect(center, outer))
                addOval(Rect(center, inner))
            }
            drawPath(glass, Color.White.copy(alpha = 0.07f))
            drawPath(glass, Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.16f), 0.5f to Color.White.copy(alpha = 0.02f), 1f to Color.White.copy(alpha = 0.08f),
                start = Offset(0f, 0f), end = Offset(size.width, size.height),
            ))
            drawCircle(Color.White.copy(alpha = 0.32f), outer - 0.6.dp.toPx(), style = Stroke(1.2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.16f), inner + 1.dp.toPx(), style = Stroke(1.dp.toPx()))
            // The progress, along the ring a little in from its edge.
            val arcR = outer - (outer - inner) * 0.32f
            val f = if (s.isRadio) 0f else (shown.toFloat() / duration).coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = 0.07f), arcR, style = Stroke(3.dp.toPx()))
            if (f > 0f) {
                drawArc(
                    Brush.sweepGradient(listOf(c.fixed.accent.copy(alpha = 0.5f), arcTop, Color.White, c.fixed.accent.copy(alpha = 0.5f)), center),
                    startAngle = 90f, sweepAngle = 360f * f, useCenter = false,
                    topLeft = Offset(center.x - arcR, center.y - arcR), size = Size(arcR * 2, arcR * 2),
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
                val end = Math.toRadians((90f + 360f * f).toDouble())
                val knob = Offset(center.x + arcR * cos(end).toFloat(), center.y + arcR * sin(end).toFloat())
                drawCircle(Color.White.copy(alpha = 0.25f), (if (scrub != null) 11.dp else 7.dp).toPx(), knob)
                drawCircle(Color.White, 3.5.dp.toPx(), knob)
            }
        }
        // The cover's own gestures: a sideways swipe changes song (the sheet draws the cover itself).
        Box(
            Modifier.size(coverDp.dp).clip(CircleShape).pointerInput(s.id, hasPrev, hasNext) {
                detectSidewaysFirst(
                    onDrag = { dx ->
                        val nx = ctrl.skipX.value + dx
                        val edge = (nx > 0 && !hasPrev) || (nx < 0 && !hasNext)
                        ctrl.skipX.snapNow(if (edge) ctrl.skipX.value + dx * 0.3f else nx)
                    },
                    onEnd = { vx -> onSkip(Swipe.decide(ctrl.skipX.value, vx, density.density), vx) },
                    onCancel = { onSkip(0, 0f) },
                )
            },
        )
    }
        // Under the ring, not on it: there it sat on top of the progress arc. Now with the song's length too.
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (s.isRadio) "LIVE" else formatTime(seconds * 1000), style = T.num.copy(fontSize = 14.sp), color = c.text)
            if (!s.isRadio) Text("/ " + formatTime(duration), style = T.num.copy(fontSize = 14.sp), color = c.muted)
        }
    }
}

/** The floating glass dock of the Orbit player: close, queue, the cover (lyrics), equalizer, sleep timer. */
@Composable
private fun OrbitDock(
    vm: MainViewModel, s: SongEntity, modifier: Modifier,
    onHome: () -> Unit, onQueue: () -> Unit, onLyrics: () -> Unit, onEqualizer: () -> Unit, onSleep: () -> Unit,
) {
    val c = P.colors
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    OnTop { Row(
        modifier.fillMaxWidth().height(68.dp).glassBar(RoundedCornerShape(34.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        OrbitIcon(Ic.Home, "Close player", tint = c.text.copy(alpha = 0.75f), onClick = onHome)
        OrbitIcon(Ic.Queue, "Queue", tint = c.text.copy(alpha = 0.75f), onClick = onQueue)
        // The cover as a glowing orb: tap to pause or play.
        val now by vm.now.collectAsStateWithLifecycle()
        Box(
            Modifier.size(50.dp).semantics { contentDescription = if (now.isPlaying) "Pause" else "Play" }.drawBehind {
                val r = size.minDimension * 0.78f
                drawCircle(Brush.radialGradient(0.55f to c.fixed.accent.copy(alpha = 0.5f), 1f to Color.Transparent, center = center, radius = r), r)
            }
                .clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable(role = Role.Button, onClickLabel = if (now.isPlaying) "Pause" else "Play") { vm.toggle() },
        ) { SongArt(vm, s, 50.dp, corner = 25.dp) }
        OrbitIcon(Ic.Lyrics, "Lyrics", tint = c.text.copy(alpha = 0.75f), onClick = onLyrics)
        OrbitIcon(Ic.Clock, "Sleep timer", tint = if (sleep.active) c.accent else c.text.copy(alpha = 0.75f), onClick = onSleep)
    } }
}


/** A circular arrow with "20" in it: back or forward 20 seconds. */
@Composable
internal fun SkipTwenty(forward: Boolean, seconds: Int = 20, tint: Color = P.colors.text, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier.size(52.dp).then(PressScaleHolder.modifier(press, 0.88f)).clip(CircleShape)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = if (forward) "Forward $seconds seconds" else "Back $seconds seconds", onClick = onClick)
            .drawBehind {
                val sw = 1.8.dp.toPx()
                val r = size.minDimension / 2f - 9.dp.toPx()
                val tl = Offset(center.x - r, center.y - r)
                // An open circle with a small arrowhead at the top, turning the way it skips.
                drawArc(tint, if (forward) -60f else -120f, if (forward) 300f else -300f, false, tl, Size(r * 2, r * 2), style = Stroke(sw, cap = StrokeCap.Round))
                val tip = Offset(center.x + (if (forward) r * 0.5f else -r * 0.5f), center.y - r * 0.87f)
                val dir = if (forward) 1f else -1f
                drawLine(tint, tip, tip + Offset(-5.dp.toPx() * dir, -4.dp.toPx()), sw, StrokeCap.Round)
                drawLine(tint, tip, tip + Offset(-5.dp.toPx() * dir, 4.dp.toPx()), sw, StrokeCap.Round)
            },
        contentAlignment = Alignment.Center,
    ) { Text("$seconds", style = T.smallBold.copy(fontSize = 11.sp), color = tint) }
}


/**
 * The Photo player: the cover fills the screen and melts
 * into its own colour toward the bottom; over it, glass round buttons, a glass chip saying where the
 * music comes from, the title in large light type, a glass volume pill, a thin progress line and
 * glass 10-second skips around a white play button. Everything over the picture is white.
 */
@Composable
private fun PhotoFirstPage(
    vm: MainViewModel, ctrl: PlayerController, s: SongEntity, pageDp: Float, liked: Boolean, from: String?,
    onSkip: (dir: Int, velocityX: Float) -> Unit, hasPrev: Boolean, hasNext: Boolean,
    onLyrics: () -> Unit, onQueue: () -> Unit, onMoods: () -> Unit, onMenu: () -> Unit, toggle: @Composable () -> Unit,
) {
    val base = P.colors
    // White on the picture, whatever the theme.
    val c = base.fixed.copy(text = Color.White, muted = Color.White.copy(alpha = 0.78f), card = Color.White.copy(alpha = 0.18f), chip = Color.White.copy(alpha = 0.18f), line = Color.White.copy(alpha = 0.55f))
    val density = LocalDensity.current
    val statusDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val now by vm.now.collectAsStateWithLifecycle()
    val duration = (now.durationMs.takeIf { it > 0 } ?: s.durationMs).coerceAtLeast(1L)
    val position = rememberLivePosition(vm, quarterPixelMs(duration))
    // The album colour, deepened so white text reads on it, is what the picture melts into.
    val melt = lerp(base.accent, Color.Black, 0.25f)
    CompositionLocalProvider(LocalPlayerColors provides c, com.skarif.kairos.ui.theme.LocalTopLayer provides null) {
        Box(
            Modifier.fillMaxWidth().height(pageDp.dp)
                .drawBehind {
                    // Over the cover (drawn underneath by the sheet): clear at the top, the album colour at the bottom.
                    drawRect(Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.18f), 0.16f to Color.Transparent, 0.42f to Color.Transparent,
                        // Solid by the cover's own edge, or that edge shows as a line.
                        0.72f to melt.copy(alpha = 0.86f), CoverLayout.PHOTO_SHARE - 0.02f to melt, 1f to melt,
                    ), size = Size(size.width, size.height + navDp.toPx()))
                    // Below the first page the colour fades away behind the cards instead of stopping at a line.
                    val foot = size.height + navDp.toPx()
                    drawRect(
                        Brush.verticalGradient(listOf(melt, melt.copy(alpha = 0f)), startY = foot, endY = foot + 140.dp.toPx()),
                        topLeft = Offset(0f, foot), size = Size(size.width, 140.dp.toPx()),
                    )
                }
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
                Spacer(Modifier.height(statusDp + 8.dp))
                Box(Modifier.fillMaxWidth().height(56.dp)) {
                    CircleButton(Ic.Down, "Close player", { ctrl.collapse() }, Modifier.align(Alignment.CenterStart), size = 52.dp, container = c.chip, content = Color.White)
                    Box(Modifier.align(Alignment.Center)) { toggle() }
                    CircleButton(Ic.More, "More options", onMenu, Modifier.align(Alignment.CenterEnd), size = 52.dp, container = c.chip, content = Color.White)
                }
                // The open picture: a sideways swipe here changes song (not over the volume or the buttons).
                Box(Modifier.weight(1f).fillMaxWidth().pointerInput(s.id, hasPrev, hasNext) {
                    detectSidewaysFirst(
                        onDrag = { dx ->
                            val nx = ctrl.skipX.value + dx
                            val edge = (nx > 0 && !hasPrev) || (nx < 0 && !hasNext)
                            ctrl.skipX.snapNow(if (edge) ctrl.skipX.value + dx * 0.3f else nx)
                        },
                        onEnd = { vx -> onSkip(Swipe.decide(ctrl.skipX.value, vx, density.density), vx) },
                        onCancel = { onSkip(0, 0f) },
                    )
                })
                // Where it's playing from, as a glass chip.
                Text(
                    (from ?: s.album).ifBlank { "Now playing" }, style = T.small, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.liquidGlass(CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = T.h1.copy(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text((if (s.isRadio) now.streamTitle else null) ?: s.artist, style = T.body, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OrbitIcon(Ic.Moon, "Moods", tint = Color.White, onClick = onMoods)
                    OrbitIcon(if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Remove from favourites" else "Add to favourites", tint = Color.White) { vm.toggleFavorite(s.id) }
                }
                Spacer(Modifier.height(18.dp))
                GlassVolume()
                Spacer(Modifier.height(12.dp))
                if (s.isRadio) LiveBadge(Color.White) else PhotoProgress(position, duration) { vm.seekTo(it) }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    OrbitIcon(Ic.Lyrics, "Lyrics", tint = Color.White, onClick = onLyrics)
                    Spacer(Modifier.weight(1f))
                    GlassRing { SkipTwenty(forward = false, seconds = 10, tint = Color.White) { vm.seekTo((position.value - 10_000).coerceAtLeast(0)) } }
                    Spacer(Modifier.width(10.dp))
                    val press = remember { MutableInteractionSource() }
                    Box(
                        Modifier.size(64.dp).then(PressScaleHolder.modifier(press, 0.92f)).clip(CircleShape).background(Color.White)
                            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = if (now.isPlaying) "Pause" else "Play") { vm.toggle() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Crossfade(now.isPlaying, label = "photoPlay") { playing ->
                            Icon(if (playing) Ic.Pause else Ic.Play, null, tint = Color(0xFF161915), modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    GlassRing { SkipTwenty(forward = true, seconds = 10, tint = Color.White) { vm.seekTo((position.value + 10_000).coerceAtMost(duration)) } }
                    Spacer(Modifier.weight(1f))
                    OrbitIcon(Ic.Queue, "Queue", tint = Color.White, onClick = onQueue)
                }
                Spacer(Modifier.height(18.dp))
                Spacer(Modifier.height(14.dp + navDp))
            }
        }
    }
}

/** A glass circle with a bright rim around a small button. */
@Composable
private fun GlassRing(content: @Composable () -> Unit) {
    Box(
        Modifier.size(56.dp).liquidGlass(CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * The phone's volume as a glass pill: "Volume" at the start, a brighter glass part up to the level
 * with its percentage, dots along the rest and "100%" at the end. Drag or tap along it to set it.
 */
@Composable
private fun GlassVolume() {
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val max = remember { audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var level by remember { mutableFloatStateOf(audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max) }
    var dragging by remember { mutableStateOf(false) }
    // Follows the phone's volume keys while it shows (cheap: one number, twice a second).
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) level = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max
            kotlinx.coroutines.delay(500)
        }
    }
    fun set(f: Float) {
        level = f.coerceIn(0f, 1f)
        audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (level * max).roundToInt(), 0)
    }
    val shown by animateFloatAsState(level, tween(120), label = "glassVolume")
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(52.dp).liquidGlass(CircleShape, Color.White.copy(alpha = 0.1f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    dragging = true
                    set(down.position.x / size.width)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        set(ch.position.x / size.width)
                        ch.consume()
                    }
                    dragging = false
                }
            },
    ) {
        val full = maxWidth
        val fill = (full * shown).coerceAtLeast(110.dp).coerceAtMost(full)
        // The level: a brighter glass pill.
        Box(Modifier.width(fill).fillMaxHeight().liquidGlass(CircleShape, Color.White.copy(alpha = 0.2f)))
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Volume", style = T.small, color = Color.White)
            Spacer(Modifier.weight(1f))
            Text("100%", style = T.small, color = Color.White)
        }
        Text(
            "${(shown * 100).roundToInt()}%", style = T.small, color = Color.White,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = (fill - 52.dp).coerceAtLeast(70.dp)),
        )
        Canvas(Modifier.fillMaxSize()) {
            // Dots on the part above the level.
            val from = fill.toPx() + 12.dp.toPx()
            val to = size.width - 64.dp.toPx()
            var x = from
            while (x < to) { drawCircle(Color.White.copy(alpha = 0.7f), 2.dp.toPx(), Offset(x, size.height / 2f)); x += 22.dp.toPx() }
        }
    }
}

/** A thin white progress line on glass, with the times at its ends. Drag to seek. */
@Composable
private fun PhotoProgress(position: State<Long>, duration: Long, onSeek: (Long) -> Unit) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    val shown by remember(duration) { derivedStateOf { scrub?.let { (it * duration).toLong() } ?: position.value } }
    val seconds by remember { derivedStateOf { shown / 1000 } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(formatTime(seconds * 1000), style = T.num, color = Color.White.copy(alpha = 0.85f))
        Canvas(
            Modifier.weight(1f).height(24.dp).pointerInput(duration) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scrub = (down.position.x / size.width).coerceIn(0f, 1f)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        scrub = (ch.position.x / size.width).coerceIn(0f, 1f)
                        ch.consume()
                    }
                    scrub?.let { onSeek((it * duration).toLong()) }
                    scrub = null
                }
            },
        ) {
            val th = 3.dp.toPx()
            val y = size.height / 2f
            val f = (shown.toFloat() / duration).coerceIn(0f, 1f)
            drawLine(Color.White.copy(alpha = 0.3f), Offset(0f, y), Offset(size.width, y), th, StrokeCap.Round)
            drawLine(Color.White, Offset(0f, y), Offset(size.width * f, y), th, StrokeCap.Round)
            drawCircle(Color.White, (if (scrub != null) 8.dp else 5.dp).toPx(), Offset(size.width * f, y))
        }
        Text(formatTime(duration), style = T.num, color = Color.White.copy(alpha = 0.85f))
    }
}


/** A plain volume line between a quiet and a loud speaker: drag or tap along it. */
@Composable
private fun SimpleVolume() {
    val c = P.colors
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val max = remember { audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var level by remember { mutableFloatStateOf(audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) level = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max
            kotlinx.coroutines.delay(500)
        }
    }
    fun set(f: Float) {
        level = f.coerceIn(0f, 1f)
        audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (level * max).roundToInt(), 0)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Ic.VolumeLow, "Volume", tint = c.text.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
        Canvas(
            Modifier.weight(1f).height(28.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    dragging = true
                    set(down.position.x / size.width)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        set(ch.position.x / size.width)
                        ch.consume()
                    }
                    dragging = false
                }
            },
        ) {
            val th = 3.dp.toPx()
            val y = size.height / 2f
            drawLine(c.fixed.text.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), th, StrokeCap.Round)
            drawLine(c.fixed.text.copy(alpha = 0.9f), Offset(0f, y), Offset(size.width * level, y), th, StrokeCap.Round)
            drawCircle(c.fixed.text, (if (dragging) 8.dp else 5.dp).toPx(), Offset(size.width * level, y))
        }
        Icon(Ic.VolumeHigh, null, tint = c.text.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
    }
}

/**
 * Stage: a line of facts between the cover and the title (format, length, your plays), with a
 * hairline under it running edge to edge, like its reference.
 */
@Composable
private fun StageStats(vm: MainViewModel, s: SongEntity, modifier: Modifier = Modifier) {
    val c = P.colors
    val plays by vm.playCounts.collectAsStateWithLifecycle()
    val n = plays[s.id] ?: 0
    val facts = listOfNotNull(
        s.formatLabel().ifBlank { null }?.let { Ic.Wave to it },
        s.durationMs.takeIf { it > 0 }?.let { Ic.Clock to formatTime(it) },
        Ic.Play to (if (n == 1) "1 play" else "$n plays"),
    )
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            facts.forEach { (icon, text) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(icon, null, tint = c.text, modifier = Modifier.size(15.dp))
                    Text(text, style = T.small.copy(fontFeatureSettings = "tnum"), color = c.text, maxLines = 1)
                }
            }
        }
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(c.line))
    }
}

/** Past the page's side margins of [inset], so a piece (the Stage waveform) runs edge to edge. */
private fun Modifier.bleed(inset: Dp): Modifier = layout { m, k ->
    val extra = (inset * 2).roundToPx()
    val p = m.measure(k.copy(minWidth = k.maxWidth + extra, maxWidth = k.maxWidth + extra))
    layout(k.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

/**
 * The top bar's Listen together button. Off: a plain button. On: the album colour, a ring that slowly breathes out
 * from it, and a small count of friends listening.
 */
@Composable
private fun TogetherButton(
    vm: MainViewModel, onClick: () -> Unit, modifier: Modifier, size: Dp, iconSize: Dp, container: Color, content: Color,
) {
    val c = P.colors
    val mode by vm.together.collectAsStateWithLifecycle()
    val listeners by vm.togetherListeners.collectAsStateWithLifecycle()
    val on = mode != ListenTogether.Mode.Off
    val label = when {
        !on -> "Listen together"
        listeners > 0 -> "Listen together is on, $listeners listening"
        else -> "Listen together is on"
    }
    var breathe = 1f
    Box(contentAlignment = Alignment.Center) {
        if (on) {
            // Only while a session is on: no animation runs otherwise.
            val pulse = rememberInfiniteTransition(label = "together")
            val t by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "ring")
            val b by pulse.animateFloat(1f, 1.07f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "breathe")
            breathe = b
            // A soft glow behind, and two rings rippling out in turn: plain to see on any cover, light or dark.
            Box(Modifier.size(size).graphicsLayer { scaleX = 1.15f * b; scaleY = 1.15f * b }.clip(CircleShape).background(c.accent.copy(alpha = 0.28f)))
            for (phase in listOf(0f, 0.5f)) {
                val p = (t + phase) % 1f
                Box(
                    Modifier.size(size).graphicsLayer { scaleX = 1f + 0.7f * p; scaleY = 1f + 0.7f * p; alpha = 1f - p }
                        .border(3.dp, c.accent, CircleShape),
                )
            }
        }
        CircleButton(
            Ic.Together, label, onClick, modifier.graphicsLayer { scaleX = breathe; scaleY = breathe }, size = size, iconSize = iconSize,
            container = if (on) c.accent else container, content = if (on) c.onAccent else content,
        )
        if (on && listeners > 0) Box(
            Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(c.onAccent).border(1.5.dp, c.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("$listeners", style = T.small.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = c.accent) }
    }
}
