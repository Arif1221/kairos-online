package com.skarif.kairos.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.SurfaceView
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.VideoQuality
import com.skarif.kairos.ui.LyricsState
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.screens.PhoneBars
import com.skarif.kairos.ui.screens.rememberLivePosition
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What a drag over the video does, by where it starts and which way it goes first. */
internal enum class VideoDrag { SEEK, BRIGHTNESS, VOLUME, LEAVE, NONE }

/** Sideways seeks. Up and down: brightness on the left, volume on the right (as in VLC); down the middle leaves (as in YouTube). */
internal fun videoDrag(dx: Float, dy: Float, startX: Float, width: Float): VideoDrag = when {
    abs(dx) > abs(dy) -> VideoDrag.SEEK
    startX < width * 0.35f -> VideoDrag.BRIGHTNESS
    startX > width * 0.65f -> VideoDrag.VOLUME
    dy > 0 -> VideoDrag.LEAVE
    else -> VideoDrag.NONE
}

/** Where a sideways drag of [dx] lands: the whole width is two minutes, or all of a shorter video. */
internal fun seekTarget(from: Long, dx: Float, width: Float, duration: Long): Long =
    (from + (dx / width.coerceAtLeast(1f) * minOf(duration, 120_000L)).toLong()).coerceIn(0L, (duration - 500).coerceAtLeast(0L))

/** Whether a phone held at [degrees] is upright (true), on its side (false) or in between (null). */
internal fun uprightAt(degrees: Int): Boolean? = when {
    degrees == OrientationEventListener.ORIENTATION_UNKNOWN -> null
    degrees <= 20 || degrees >= 340 -> true
    degrees in 60..120 || degrees in 240..300 -> false
    else -> null
}

private val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.5f, 0.75f)
private const val SKIP_MS = 10_000L

/**
 * The video over the whole screen. It opens with the button on the cover or by turning the phone on its side while a video
 * plays, and closes with Back, a swipe down, or turning the phone upright again. Always composed: it also holds the phone's rotation.
 */
@Composable
fun VideoFullHost(vm: MainViewModel, ctrl: PlayerController) {
    val context = LocalContext.current
    val activity = remember(context) { generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() } ?: return
    val config = LocalConfiguration.current
    val landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lying by rememberUpdatedState(landscape)
    val phone = config.smallestScreenWidthDp < 600 // a tablet is not turned for a video
    val wantsVideo by vm.wantsVideo.collectAsStateWithLifecycle()
    val size by vm.videoSize.collectAsStateWithLifecycle()
    val wide = videoRatio(size) >= 1f
    val scope = rememberCoroutineScope()
    /** Kept upright after leaving with the phone still on its side, until it is upright too. */
    var held by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf<Job?>(null) }
    fun turns() = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

    fun leave() {
        if (leaving?.isActive == true) return
        leaving = scope.launch {
            if (phone) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                // The player comes back once the phone's picture has turned, so it is never seen lying down.
                withTimeoutOrNull(900) { snapshotFlow { lying }.first { !it } }
                if (turns()) held = true else activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            locked = false
            ctrl.videoFull = false
        }
    }

    LaunchedEffect(landscape, wantsVideo) {
        if (landscape && phone && !held && !ctrl.videoFull && wantsVideo && ctrl.isOpen && ctrl.page == PlayerPage.MAIN) ctrl.videoFull = true
    }
    LaunchedEffect(ctrl.videoFull, wide) {
        if (!ctrl.videoFull || !phone || leaving?.isActive == true) return@LaunchedEffect
        held = false
        activity.requestedOrientation = if (wide) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    val leaveNow by rememberUpdatedState(::leave)
    val canTurnBack by rememberUpdatedState(ctrl.videoFull && wide && !locked)
    if (phone && (ctrl.videoFull || held)) DisposableEffect(activity) {
        var wasLying = false
        val sensor = object : OrientationEventListener(activity) {
            override fun onOrientationChanged(degrees: Int) {
                val upright = uprightAt(degrees) ?: return
                if (!upright) wasLying = true
                else if (held) { held = false; activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
                else if (wasLying && canTurnBack && turns()) leaveNow()
            }
        }
        sensor.enable()
        onDispose { sensor.disable() }
    }
    // The next song has no video, or it couldn't be played: back to the player, which says so.
    val fellBack by vm.videoFellBack.collectAsStateWithLifecycle()
    val song by vm.currentSong.collectAsStateWithLifecycle()
    LaunchedEffect(ctrl.videoFull, wantsVideo, fellBack, song == null) {
        if (!ctrl.videoFull) return@LaunchedEffect
        if (!fellBack && song != null) { if (wantsVideo) return@LaunchedEffect; delay(8_000) }
        leave()
    }
    if (ctrl.videoFull) VideoFull(vm, activity, videoRatio(size), locked, { locked = it }, ::leave)
}

/**
 * For what fills the screen under a full-screen video: it is not drawn, and keeps the size it had. It was laid out anew for the
 * turned phone and again on the way back, and drawn with every step of a swipe over the video.
 */
@Composable
fun Modifier.awayUnderVideo(ctrl: PlayerController): Modifier {
    val upright = remember { arrayOfNulls<Constraints>(1) }
    return layout { m, limits ->
        val full = ctrl.videoFull
        val p = m.measure(if (full) upright[0] ?: limits else limits.also { upright[0] = it })
        layout(limits.maxWidth, limits.maxHeight) { if (!full) p.place(0, 0) }
    }
}

/** The short note in the middle of the picture: what a gesture is doing. [level] draws a bar, 0 to 1. */
private data class Hud(val text: String, val icon: ImageVector? = null, val level: Float? = null, val side: Int = 0)

@Composable
private fun VideoFull(vm: MainViewModel, activity: Activity, ratio: Float, locked: Boolean, onLock: (Boolean) -> Unit, onLeave: () -> Unit) {
    val now by vm.now.collectAsStateWithLifecycle()
    val song by vm.currentSong.collectAsStateWithLifecycle()
    val firstFrame by vm.videoFirstFrame.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lyricsState by vm.lyrics.collectAsStateWithLifecycle()
    val lyricsOffset by vm.lyricsOffset.collectAsStateWithLifecycle()
    val synced = (lyricsState as? LyricsState.Ready)?.lyrics?.takeIf { it.synced && !it.isEmpty() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val audio = remember { activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var controls by remember { mutableStateOf(true) }
    var touched by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    /** The picture qualities are showing in place of the play button. */
    var choosing by remember { mutableStateOf(false) }
    var fill by remember { mutableStateOf(false) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    var hudHeld by remember { mutableStateOf(false) }

    LaunchedEffect(controls, touched, now.isPlaying, scrubbing) {
        // Someone using TalkBack needs longer than this to reach a button.
        val explored = (activity.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager).isTouchExplorationEnabled
        if (controls && !scrubbing && !explored && (now.isPlaying || locked)) { delay(3_000); controls = false; choosing = false }
    }
    // Not read here: every step of a swipe composed the whole player anew.
    LaunchedEffect(Unit) { snapshotFlow { hud to hudHeld }.collectLatest { (h, held) -> if (h != null && !held) { delay(650); hud = null } } }

    PhoneBars(false)
    BackHandler { if (locked) controls = true else onLeave() }
    DisposableEffect(now.isPlaying) { view.keepScreenOn = now.isPlaying; onDispose { view.keepScreenOn = false } }
    DisposableEffect(activity) {
        val window = activity.window
        val cutout = window.attributes.layoutInDisplayCutoutMode
        window.attributes = window.attributes.also { it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        onDispose {
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode = cutout
                it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    // A SurfaceView, unlike on the cover: nothing here clips or moves it, so the screen can show the video straight from the
    // decoder. The graphics chip has nothing to draw while the buttons are away.
    val surface = remember { SurfaceView(activity) }
    DisposableEffect(surface) {
        vm.attachVideo(surface)
        // A paused video draws nothing on a new surface by itself.
        if (!vm.isPlaying.value) vm.seekTo(vm.position.value)
        onDispose {
            vm.detachVideo(surface)
            if (!vm.isPlaying.value) vm.seekTo(vm.position.value)
        }
    }

    fun skip(side: Int, times: Int) {
        val duration = vm.now.value.durationMs
        vm.seekTo((vm.position.value + side * SKIP_MS).coerceIn(0L, (duration - 500).coerceAtLeast(0L)))
        hud = Hud(if (side < 0) "« ${times * 10} s" else "${times * 10} s »", side = side)
    }
    val isLocked by rememberUpdatedState(locked)
    val leave by rememberUpdatedState(onLeave)

    Box(Modifier.fillMaxSize().background(Color.Black).clipToBounds()) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val byWidth = (maxWidth / maxHeight < ratio) != fill
            AndroidView(
                factory = { surface },
                modifier = if (byWidth) Modifier.requiredSize(maxWidth, maxWidth / ratio) else Modifier.requiredSize(maxHeight * ratio, maxHeight),
            )
        }

        // ---- The gestures, all in one place so that one touch is never two of them.
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                var lastTap = 0L
                var lastSkip = 0L
                var skipSide = 0
                var skips = 0
                var single: Job? = null
                val slop = viewConfiguration.touchSlop
                val edge = 28.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // The phone's own swipes start at the edges.
                    val inside = down.position.y in edge..(size.height - edge)
                    var drag: VideoDrag? = null
                    var pinched = false
                    var holding = false
                    var zoom = 1f
                    val speed = vm.now.value.speed
                    var level = 0f
                    val from = vm.position.value
                    var to = from
                    var at = down.position
                    var cancelled = false
                    try {
                        while (true) {
                            val waiting = drag == null && !pinched && !holding && !isLocked
                            val event = if (!waiting) awaitPointerEvent() else try {
                                withTimeout((viewConfiguration.longPressTimeoutMillis - (android.os.SystemClock.uptimeMillis() - down.uptimeMillis)).coerceAtLeast(1)) { awaitPointerEvent() }
                            } catch (_: PointerEventTimeoutCancellationException) {
                                if (!vm.now.value.isPlaying) { drag = VideoDrag.NONE; continue }
                                holding = true; hudHeld = true; controls = false
                                vm.setSpeed(2f)
                                hud = Hud("2×", Ic.Speed)
                                continue
                            }
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) { cancelled = event.changes.any { it.isConsumed }; break }
                            if (isLocked || holding) continue
                            if (pressed.size > 1 && drag == null) pinched = true
                            if (pinched) { zoom *= event.calculateZoom(); continue }
                            at = pressed.first().position
                            val moved = at - down.position
                            if (drag == null && moved.getDistance() > slop) {
                                drag = if (inside) videoDrag(moved.x, moved.y, down.position.x, size.width.toFloat()) else VideoDrag.NONE
                                hudHeld = drag != VideoDrag.NONE && drag != VideoDrag.LEAVE
                                level = when (drag) {
                                    VideoDrag.BRIGHTNESS -> brightnessOf(activity)
                                    VideoDrag.VOLUME -> audio.getStreamVolume(AudioManager.STREAM_MUSIC) / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
                                    else -> 0f
                                }
                            }
                            // Two thirds of the height is the whole way.
                            fun reached() = (level - moved.y / (size.height * 0.66f)).coerceIn(0f, 1f)
                            when (drag) {
                                VideoDrag.SEEK -> {
                                    to = seekTarget(from, moved.x, size.width.toFloat(), vm.now.value.durationMs)
                                    hud = Hud("${formatTime(to)}   ${if (to < from) "−" else "+"}${formatTime(abs(to - from))}")
                                }
                                VideoDrag.BRIGHTNESS -> reached().let { v ->
                                    activity.window.attributes = activity.window.attributes.also { it.screenBrightness = v.coerceAtLeast(0.01f) }
                                    hud = Hud("${(v * 100).roundToInt()}%", Ic.Sun, v)
                                }
                                VideoDrag.VOLUME -> reached().let { v ->
                                    val step = (v * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt()
                                    if (step != audio.getStreamVolume(AudioManager.STREAM_MUSIC)) audio.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                                    hud = Hud("${(v * 100).roundToInt()}%", if (step == 0) Ic.VolumeLow else Ic.VolumeHigh, v)
                                }
                                else -> Unit
                            }
                        }
                    } finally {
                        if (holding) vm.setSpeed(speed)
                        hudHeld = false
                    }
                    if (cancelled || holding) return@awaitEachGesture
                    if (pinched) {
                        if (abs(zoom - 1f) > 0.08f) { fill = zoom > 1f; hud = Hud(if (fill) "Fills the screen" else "Whole picture") }
                        return@awaitEachGesture
                    }
                    when (drag) {
                        VideoDrag.SEEK -> { vm.seekTo(to); return@awaitEachGesture }
                        VideoDrag.LEAVE -> { if (at.y - down.position.y > size.height * 0.2f) leave(); return@awaitEachGesture }
                        null -> Unit
                        else -> return@awaitEachGesture
                    }
                    // ---- A tap
                    val time = down.uptimeMillis
                    val side = if (at.x < size.width * 0.35f) -1 else if (at.x > size.width * 0.65f) 1 else 0
                    val again = time - lastSkip < 700 && side == skipSide && side != 0
                    if (!isLocked && (again || time - lastTap < 300)) {
                        single?.cancel()
                        lastTap = 0L
                        if (side == 0) vm.toggle() else {
                            skips = if (again) skips + 1 else 1
                            skipSide = side; lastSkip = time
                            skip(side, skips)
                        }
                    } else {
                        lastTap = time
                        single = scope.launch { if (!isLocked) delay(300); controls = !controls }
                    }
                }
            },
        )

        if (synced != null && settings.videoSubtitles && firstFrame) VideoSubtitle(
            vm, synced, lyricsOffset,
            Modifier.align(Alignment.BottomCenter).padding(bottom = if (controls && !locked) 84.dp else 20.dp), T.h2,
        )
        if (!firstFrame) CircularProgressIndicator(Modifier.align(Alignment.Center).size(if (controls) 92.dp else 44.dp), color = Color.White, strokeWidth = 3.dp)

        AnimatedVisibility(controls && !locked, Modifier.fillMaxSize(), enter = fadeIn(tween(160)), exit = fadeOut(tween(200))) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.65f), 0.3f to Color.Black.copy(alpha = 0.2f), 0.65f to Color.Black.copy(alpha = 0.2f), 1f to Color.Black.copy(alpha = 0.75f)))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                // The two bars keep clear of the camera; the middle stays in the middle.
                val clear = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout)
                @Composable fun Key(icon: ImageVector, label: String, on: Boolean = false, onClick: () -> Unit) = CircleButton(
                    icon, label, { touched++; onClick() }, size = 44.dp,
                    container = if (on) Color.White.copy(alpha = 0.85f) else Color.Transparent, content = if (on) Color.Black else Color.White, iconSize = 22.dp,
                )
                @Composable fun Word(text: String, label: String, on: Boolean = false, onClick: () -> Unit) = Box(
                    Modifier.size(64.dp, 44.dp).clip(CircleShape).background(if (on) Color.White.copy(alpha = 0.85f) else Color.Transparent).clickable(onClickLabel = label, role = Role.Button) { touched++; onClick() },
                    contentAlignment = Alignment.Center,
                ) { Text(text, style = T.smallBold, color = if (on) Color.Black else Color.White) }
                Row(clear, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Key(Ic.Down, "Leave full screen") { onLeave() }
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(song?.title.orEmpty(), style = T.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song?.artist.orEmpty(), style = T.small, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (synced != null) Key(Ic.Lyrics, if (settings.videoSubtitles) "Hide lyrics subtitles" else "Show lyrics as subtitles", settings.videoSubtitles) {
                        vm.updateSettings { it.copy(videoSubtitles = !it.videoSubtitles) }
                    }
                    Word(settings.videoQuality.label, "Picture quality", on = choosing) { choosing = !choosing }
                    val speed = now.speed
                    Word("${if (speed % 1f == 0f) speed.toInt() else speed}×", "Change speed") {
                        vm.setSpeed(SPEEDS[(SPEEDS.indexOfFirst { abs(it - speed) < 0.01f } + 1) % SPEEDS.size])
                    }
                    Key(Ic.Lock, "Lock the screen") { onLock(true) }
                }
                if (choosing) Row(Modifier.align(Alignment.Center).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    VideoQuality.entries.forEach { q -> Word(q.label, "Show the video in this quality", on = q == settings.videoQuality) { choosing = false; vm.switchVideoQuality(q) } }
                } else Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                    @Composable fun Skip(icon: ImageVector, label: String, onClick: () -> Unit) =
                        CircleButton(icon, label, { touched++; onClick() }, size = 48.dp, container = Color.Black.copy(alpha = 0.45f), content = Color.White, iconSize = 22.dp)
                    Skip(Ic.Prev, "Previous song") { vm.previousTrack() }
                    CircleButton(
                        if (now.isPlaying) Ic.Pause else Ic.Play, if (now.isPlaying) "Pause" else "Play", { touched++; vm.toggle() },
                        size = 72.dp, container = Color.Black.copy(alpha = 0.45f), content = Color.White, iconSize = 32.dp,
                    )
                    Skip(Ic.Next, "Next song") { vm.next() }
                }
                Column(Modifier.align(Alignment.BottomCenter).then(clear)) {
                    val position = rememberLivePosition(vm, 60L)
                    var scrub by remember { mutableFloatStateOf(-1f) }
                    val duration = now.durationMs
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VideoTime(position, duration, { scrub }, Modifier.weight(1f))
                        Word(if (fill) "Fit" else "Fill", if (fill) "Show the whole picture" else "Fill the screen") { fill = !fill }
                        Key(Ic.FitFrame, "Leave full screen") { onLeave() }
                    }
                    VideoSeek(position, duration, { scrub }, { scrub = it; scrubbing = it >= 0f }) { vm.seekTo(it) }
                }
            }
        }
        AnimatedVisibility(controls && locked, Modifier.align(Alignment.TopEnd), enter = fadeIn(tween(160)), exit = fadeOut(tween(200))) {
            CircleButton(
                Ic.Lock, "Unlock the screen", { onLock(false); controls = true; touched++ },
                Modifier.windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 20.dp, vertical = 12.dp),
                size = 52.dp, container = Color.White.copy(alpha = 0.9f), content = Color.Black, iconSize = 24.dp,
            )
        }

        HudNote { hud }
    }
}

@Composable
private fun BoxScope.HudNote(hud: () -> Hud?) {
    hud()?.let { h ->
        Column(
            Modifier.align(when { h.side < 0 -> Alignment.CenterStart; h.side > 0 -> Alignment.CenterEnd; h.level != null || h.icon != null -> Alignment.TopCenter; else -> Alignment.Center })
                .padding(horizontal = 72.dp, vertical = 28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                h.icon?.let { Icon(it, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                h.level?.let { v ->
                    Box(Modifier.size(120.dp, 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)).drawBehind { drawRect(Color.White, size = Size(size.width * v, size.height)) })
                }
                Text(h.text, style = T.title, color = Color.White, maxLines = 1)
            }
        }
    }
}

/** How bright the window is now: its own setting, or else the phone's. */
private fun brightnessOf(activity: Activity): Float = activity.window.attributes.screenBrightness.takeIf { it >= 0f }
    ?: (Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(0f, 1f)

/** "1:23 / 3:45". Alone, so that only this is composed when a second passes. */
@Composable
private fun VideoTime(position: State<Long>, duration: Long, scrub: () -> Float, modifier: Modifier) {
    val second by remember(duration) { derivedStateOf { (scrub().takeIf { it >= 0f }?.let { (it * duration).toLong() } ?: position.value) / 1000 } }
    Text("${formatTime(second * 1000)} / ${formatTime(duration)}", modifier, style = T.smallStrong, color = Color.White)
}

/** A plain thin line, as on YouTube, that grows under the finger. Its place is read while drawing only. */
@Composable
private fun VideoSeek(position: State<Long>, duration: Long, scrub: () -> Float, onScrub: (Float) -> Unit, onSeek: (Long) -> Unit) {
    val accent = P.colors.accent
    val total by rememberUpdatedState(duration.coerceAtLeast(1L))
    Box(
        Modifier.fillMaxWidth().height(32.dp)
            .semantics {
                contentDescription = "Position in the video"
                stateDescription = formatTime(position.value / 1000 * 1000)
                progressBarRangeInfo = ProgressBarRangeInfo((position.value / 1000 * 1000f / total).coerceIn(0f, 1f), 0f..1f)
                setProgress { onSeek((it * total).toLong()); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var at = down.position.x
                    var ended = false
                    try {
                        onScrub((at / size.width).coerceIn(0f, 1f))
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) { ended = !change.isConsumed; break }
                            at = change.position.x
                            change.consume()
                            onScrub((at / size.width).coerceIn(0f, 1f))
                        }
                        if (ended) onSeek(((at / size.width).coerceIn(0f, 1f) * total).toLong())
                    } finally { onScrub(-1f) }
                }
            }
            .drawBehind {
                val held = scrub()
                val part = if (held >= 0f) held else (position.value.toFloat() / total).coerceIn(0f, 1f)
                val h = (if (held >= 0f) 6.dp else 3.dp).toPx()
                val top = Offset(0f, center.y - h / 2)
                drawRoundRect(Color.White.copy(alpha = 0.35f), top, Size(size.width, h), CornerRadius(h / 2))
                drawRoundRect(accent, top, Size(size.width * part, h), CornerRadius(h / 2))
                drawCircle(accent, (if (held >= 0f) 9.dp else 6.dp).toPx(), Offset(size.width * part, center.y))
            },
    )
}
