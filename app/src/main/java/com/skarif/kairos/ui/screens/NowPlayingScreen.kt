package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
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
import com.skarif.kairos.ui.motion.rememberIosFling
import com.skarif.kairos.ui.player.CoverLayout
import com.skarif.kairos.ui.player.PlayerController
import com.skarif.kairos.ui.player.PlayerPage
import kotlin.math.abs
import kotlin.math.atan2
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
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
    val scope = rememberCoroutineScope()
    val tracker = remember { VelocityTracker() }
    var axis by remember { mutableIntStateOf(0) } // 0 undecided, 1 sideways, 2 down
    val liked = s.id in favs
    val from by vm.playingFrom.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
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
    val barContainer = if (card) c.card else Color(0x59000000)
    val barContent = if (card) c.text else Color.White
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var speedDialog by remember { mutableStateOf(false) }
    var videoHelp by remember { mutableStateOf<VideoState?>(null) }
    var videoPicker by remember { mutableStateOf(false) }
    if (videoPicker) VideoPickerDialog(vm, s) { videoPicker = false }
    val onlineNav = LocalOnlineNav.current
    if (menu) PlayerMenu(vm, s, onAlbum, { a -> onOpenCollection("artist:$a") }, onSleep, onEqualizer) { menu = false }
    if (speedDialog) SpeedDialog(vm) { speedDialog = false }
    videoHelp?.let { st ->
        val err = st as? VideoState.Error
        val isError = err != null
        KairosDialog(
            onDismissRequest = { videoHelp = null },
            containerColor = c.sheet,
            title = {
                Text(
                    if (isError) "Couldn't check for video" else "No matching video found",
                    color = c.text,
                )
            },
            text = {
                Text(
                    if (err != null) {
                        "${err.reason ?: "Kairos couldn't check YouTube for a video right now."} You can retry, or pick a video yourself."
                    } else {
                        "No music video matched \"${s.title}\" automatically.\n\nPick one yourself from the search results, and Kairos will remember it for this song."
                    },
                    color = c.muted,
                    style = T.body,
                )
            },
            // Pick a video: search right here and choose one, instead of leaving the player.
            confirmButton = {
                TextButton({
                    videoHelp = null
                    videoPicker = true
                }) { Text("Pick a video", color = c.accent) }
            },
            dismissButton = {
                TextButton({
                    videoHelp = null
                    vm.retryVideoCheck(s)
                }) { Text("Retry", color = c.muted) }
                TextButton({
                    videoHelp = null
                    ctrl.collapse()
                    onlineNav.search("${s.title} ${s.artist}".trim(), OnlineKind.VIDEOS)
                }) { Text("Search tab", color = c.muted) }
            },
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
    Column(Modifier.fillMaxSize().nestedScroll(pullToClose).verticalScroll(ctrl.mainScroll, flingBehavior = rememberIosFling()).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(coverBottom + 16.dp)) {
            Box(Modifier.fillMaxWidth().height(coverBottom).then(if (card) Modifier else Modifier.clip(RoundedCornerShape(bottomStart = 46.dp, bottomEnd = 46.dp)))) {
                Box(
                    // Card: only the card itself takes the cover's gestures.
                    (if (card) Modifier.align(Alignment.TopCenter).padding(top = statusDp + CoverLayout.CARD_BAR_DP.dp).size(sideDp) else Modifier.fillMaxSize())
                        // Long-press the cover: vinyl mode on or off (not over a video).
                        // Double-tap a video: fill the cover, or fit it whole.
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { if (wantsVideoNow.value) ctrl.videoFill = !ctrl.videoFill },
                                onLongPress = {
                                    if (wantsVideoNow.value) return@detectTapGestures
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ctrl.vinyl = !ctrl.vinyl
                                },
                            )
                        }
                        .pointerInput(s.id, hasPrev, hasNext, ctrl.vinyl) {
                            // Vinyl: turn the record to scrub. One full turn is 10 seconds of music.
                            var turned = 0f
                            detectDragGestures(
                                onDragStart = { tracker.resetTracking(); axis = 0; turned = 0f; if (ctrl.vinyl) ctrl.vinylHeld = true },
                                onDragEnd = {
                                    val v = tracker.calculateVelocity()
                                    if (ctrl.vinyl) {
                                        ctrl.vinylHeld = false
                                        val to = vm.position.value + (turned / 360f * 10_000f).toLong()
                                        vm.seekTo(to.coerceIn(0L, (vm.now.value.durationMs - 500).coerceAtLeast(0L)))
                                    } else if (axis == 2) {
                                        ctrl.settle(v.y)
                                    } else {
                                        // Shared swipe rule: 72 dp or a quick flick, same as everywhere else.
                                        val dir = Swipe.decide(ctrl.skipX.value, v.x, density)
                                        onSkip(dir, v.x)
                                    }
                                },
                                onDragCancel = {
                                    if (ctrl.vinyl) ctrl.vinylHeld = false
                                    else if (axis == 2) ctrl.settle(0f) else onSkip(0, 0f)
                                },
                            ) { change, amount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                if (ctrl.vinyl) {
                                    // The angle the finger swept around the record's centre.
                                    val c0 = Offset(size.width / 2f, size.height / 2f)
                                    fun deg(o: Offset) = Math.toDegrees(atan2((o.y - c0.y).toDouble(), (o.x - c0.x).toDouble())).toFloat()
                                    var d = deg(change.position) - deg(change.previousPosition)
                                    if (d > 180f) d -= 360f else if (d < -180f) d += 360f
                                    turned += d
                                    ctrl.vinylAngle += d
                                    return@detectDragGestures
                                }
                                // Lock to one direction from the first movement: change song or close, never both.
                                if (axis == 0) axis = if (abs(amount.x) >= abs(amount.y)) 1 else 2
                                if (axis == 1) {
                                    // Resist at the ends of the queue.
                                    val nx = ctrl.skipX.value + amount.x
                                    val edge = (nx > 0 && !hasPrev) || (nx < 0 && !hasNext)
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) { ctrl.skipX.snapTo(if (edge) ctrl.skipX.value + amount.x * 0.3f else nx) }
                                } else {
                                    ctrl.dragBy(amount.y)
                                }
                            }
                        },
                )
                // Scrims keep the buttons and the title readable on any cover, light or dark.
                if (!card) Box(
                    Modifier.fillMaxWidth().height(150.dp).align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent))),
                )
                if (!wantsVideo && !card) Box(
                    Modifier.fillMaxWidth().height(240.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000), Color(0xC7000000)))),
                )
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleButton(Ic.Down, "Close player", { ctrl.collapse() }, container = barContainer, content = barContent)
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
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PLAYING FROM", style = T.kicker, color = barContent.copy(alpha = 0.8f))
                            Text(from ?: s.album, style = T.smallStrong, color = barContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    CircleButton(Ic.More, "More options", { menu = true }, container = barContainer, content = barContent)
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
                if (wantsVideo) Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 12.dp + (if (card) insetDp else 0.dp), bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasSyncedLyrics) CircleButton(
                        icon = Ic.Lyrics,
                        contentDescription = if (settings.videoSubtitles) "Hide lyrics subtitles" else "Show lyrics as subtitles",
                        onClick = { vm.updateSettings { it.copy(videoSubtitles = !it.videoSubtitles) } },
                        size = 40.dp,
                        container = if (settings.videoSubtitles) Color(0xB3FFFFFF) else Color(0x80000000),
                        content = if (settings.videoSubtitles) Color.Black else Color.White,
                        iconSize = 19.dp,
                    )
                    CircleButton(
                        icon = if (ctrl.videoFill) Ic.FillFrame else Ic.FitFrame,
                        contentDescription = if (ctrl.videoFill) "Video fills cover; switch to fit" else "Video fits cover; switch to fill",
                        onClick = { ctrl.videoFill = !ctrl.videoFill },
                        size = 40.dp,
                        container = Color(0x80000000),
                        content = Color.White,
                        iconSize = 19.dp,
                    )
                }
                if (!wantsVideo && !card) Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 34.dp, end = 110.dp),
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
                    if (realAlbum) Text(
                        "Open album", color = Color.White, style = T.small.copy(textDecoration = TextDecoration.Underline),
                        modifier = Modifier.clickable(role = Role.Button) { onAlbum(s.albumId) },
                    )
                }
            }
        }

            Column(
                // At least as tall as the rest of the first page, so the weighted spacer below can push the tools to the bottom.
                Modifier.fillMaxWidth().heightIn(min = (fit.pageDp.dp - (coverBottom + 16.dp)).coerceAtLeast(0.dp)).padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp * k),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Title first, then the artist under it (Spotify, Apple Music): the song is what you look for.
                    Text(
                        s.title, color = c.text, style = T.h2.copy(fontSize = (30f * k.coerceIn(0.82f, 1f)).sp, lineHeight = (34f * k.coerceIn(0.82f, 1f)).sp), textAlign = TextAlign.Start, maxLines = 1,
                        modifier = Modifier.liveMarquee(),
                    )
                    Text(
                        s.artist, color = c.muted, textAlign = TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = T.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(Shapes.small)
                            .cardClick("Open artist") {
                                // One artist: straight there. Several ("A, B & C"): pick which one.
                                val all = splitArtists(s.artist)
                                if (all.size == 1) onOpenCollection("artist:${all.first()}") else artistPick = all
                            }.padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                    )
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
                // Only the heart sits beside the title (it's about this song); Download is in the tools bar.
                CircleButton(
                    if (liked) Ic.HeartFilled else Ic.Heart,
                    if (liked) "Remove from favourites" else "Add to favourites",
                    { vm.toggleFavorite(s.id) },
                    // A step smaller than the transport buttons: secondary actions, not the main ones.
                    size = 46.dp * k, container = if (liked) c.accent else c.card, content = if (liked) c.onAccent else c.text, iconSize = 22.dp * k,
                )
                }
                // WaveformSeek already renders elapsed and remaining time below the bars.
                // Keep a single timestamp row to avoid the duplicated labels in the player.
                if (settings.look.visualizer != VisualizerStyle.OFF) {
                    AudioVisualizer(
                        settings.look.visualizer, playing = now.isPlaying && LocalPlayerVisible.current.value,
                        height = 56.dp * k,
                    )
                }
                LiveWaveformSeek(vm, now.durationMs.takeIf { it > 0 } ?: s.durationMs, s.id, barsHeight = 66.dp * k, seekCap = (settings.look.seekHeightDp * k).dp)
                // Spare room is shared evenly: above the controls, and between the volume and the tools bar.
                // The controls and the volume stay together as one block.
                Spacer(Modifier.weight(0.5f))
                val repeatMode = now.repeatMode
                PlayerControls(
                    settings.look.controls, now.isPlaying, vm::previous, vm::toggle, vm::next,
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
                            if (repeatMode == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat,
                            when (repeatMode) {
                                Player.REPEAT_MODE_ONE -> "Repeat one song"
                                Player.REPEAT_MODE_ALL -> "Repeat all"
                                else -> "Repeat off"
                            },
                            repeatMode != Player.REPEAT_MODE_OFF, vm::cycleRepeat,
                            scale = k,
                        )
                    },
                )
                // The phone's volume, right under the controls it belongs with.
                VolumeSlider(Modifier.padding(horizontal = 6.dp), scale = k)
                // The rest of the spare room, so the tools bar (and the details line under it) always sit at the
                // bottom of the screen, whatever its height.
                Spacer(Modifier.weight(0.5f))
                // The tools, together in one bar where the thumb rests.
                Row(
                    Modifier.fillMaxWidth()
                        .glassBar(Shapes.item)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    DockItem(Ic.Lyrics, "Lyrics", false, k, onLyrics)
                    DockItem(Ic.Queue, "Queue", false, k, onQueue)
                    DockItem(Ic.Radio, "Radio", false, k) { vm.startRadio(s) }
                    DockItem(Ic.Clock, "Timer", sleep.active, k, onSleep)
                    // Online songs: Download here (Share is in the ••• menu). Songs on this phone: Share.
                    if (s.volume == ONLINE_VOLUME && vm.onlineName != null) DockDownload(vm, s, k)
                    else DockItem(Ic.Share, "Share", false, k) { shareSong(ctx, s) }
                }
                // Track details: plain centred text, no chips. Find video, Smart shuffle and the speed show
                // on a second line only when they apply, and can still be tapped.
                run {
                    // Audio / Video is the switch on the cover and the length is under the seek bar, so
                    // neither is repeated here. The bit depth and rate are what the phone outputs, and say so.
                    val sourceKind = if (s.volume == ONLINE_VOLUME) "Online" else "On this phone"
                    Text(
                        listOfNotNull(
                            sourceKind,
                            s.formatLabel().ifBlank { null },
                            now.output?.let { "Output $it" },
                        ).joinToString("  ·  "),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp + maxOf(
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), 16.dp,
                        )),
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = T.small.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.muted,
                    )
                    val noVideo = showToggle && (videoState is VideoState.Unavailable || videoState is VideoState.Error)
                    val sped = abs(now.speed - 1f) > 0.01f
                    if (noVideo || settings.smartShuffle || sped) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
                            val link = T.smallStrong
                            if (noVideo) Text("Find video", style = link, color = c.accent, modifier = Modifier.clickable(role = Role.Button) { videoHelp = videoState })
                            if (settings.smartShuffle) Text("Smart shuffle on", style = link, color = c.accent, modifier = Modifier.clickable(role = Role.Button) { vm.updateSettings { it.copy(smartShuffle = !it.smartShuffle) } })
                            if (sped) Text(speedLabel(now.speed), style = link, color = c.accent, modifier = Modifier.clickable(role = Role.Button) { speedDialog = true })
                        }
                    }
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
            if (cardsReady) NowPlayingCards(vm, s, onQueue = onQueue, onLyrics = onLyrics, onOpenCollection = onOpenCollection)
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
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.size(48.dp * scale)
            .clip(CircleShape)
            .background(if (active) c.ink else Color.Transparent)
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
        Icon(icon, description, tint = if (active) c.inkFg else c.text, modifier = Modifier.size(26.dp * scale))
        if (badge) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(10.dp)
                .clip(CircleShape).background(c.accent)
                .border(1.5.dp, if (active) c.ink else c.bg, CircleShape),
        )
    }
}

/** One tool in the bar under the transport buttons; they share the width equally. */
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
        Modifier.weight(1f)
            .then(PressScaleHolder.modifier(press, 0.94f))
            .clip(Shapes.art)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(vertical = 9.dp * scale),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp * scale),
    ) {
        Icon(icon, null, tint = if (active) c.accent else c.text, modifier = Modifier.size(25.dp * scale))
        Text(label, style = T.small, color = if (active) c.accent else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The tools bar's Download slot: the same download button (ring while it runs, check when done), as a dock item. */
@Composable
private fun RowScope.DockDownload(vm: MainViewModel, song: SongEntity, scale: Float) {
    val c = P.colors
    Column(
        // Same height and icon size as the other tool items: a 34 dp button with a 25 dp icon.
        Modifier.weight(1f).padding(vertical = 7.dp * scale),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DownloadButton(vm, song, 34.dp * scale, container = Color.Transparent, content = c.text, iconSize = 25.dp * scale)
        Text("Download", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Song | Video, at the top of the cover. Video is greyed out (with a spinner while the video is
 * being looked for) when the song has none, so the switch never jumps in and out.
 */
@Composable
private fun ModeToggle(state: VideoState, video: Boolean, onSelect: (Boolean) -> Unit, onUnavailable: (VideoState) -> Unit) {
    val videoReady = state is VideoState.Available
    val canExplain = state is VideoState.Unavailable || state is VideoState.Error
    Row(
        Modifier.clip(CircleShape)
            .background(Color(0x59000000))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeSegment("Audio", selected = !video, enabled = true, dimmed = false, busy = false) { onSelect(false) }
        ModeSegment(
            "Video",
            selected = video,
            enabled = videoReady || canExplain,
            dimmed = !videoReady,
            busy = state is VideoState.Checking,
            hint = videoReady && !video,
        ) {
            if (videoReady) onSelect(true) else if (canExplain) onUnavailable(state)
        }
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, enabled: Boolean, dimmed: Boolean, busy: Boolean, hint: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.Transparent)
            .selectable(selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            label, style = T.smallStrong,
            color = if (selected) Color.Black else Color.White.copy(alpha = if (!dimmed) 1f else 0.50f),
        )
        // A video exists for this song and isn't showing: a small accent dot says "tap me".
        if (hint) Box(Modifier.size(6.dp).clip(CircleShape).background(P.colors.accent))
        if (busy) CircularProgressIndicator(
            modifier = Modifier.size(11.dp), strokeWidth = 1.5.dp, color = Color.White.copy(alpha = 0.8f),
        )
    }
}


/**
 * Choose a song's video by hand. Used when the automatic match found nothing (or the wrong clip):
 * the same YouTube video search the Search tab uses, right inside the player. The choice is kept
 * for this song and the player switches to Video as soon as it is ready.
 */
@Composable
private fun VideoPickerDialog(vm: MainViewModel, song: SongEntity, onDismiss: () -> Unit) {
    val c = P.colors
    var results by remember(song.id) { mutableStateOf<List<SongEntity>?>(null) }
    var failed by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id) {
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
        title = { Text("Pick a video", color = c.text) },
        text = {
            val list = results
            when {
                failed -> Text("Couldn't search YouTube right now. Check the connection and try again.", color = c.muted, style = T.body)
                list == null -> CircularProgressIndicator(
                    modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = c.accent,
                )
                list.isEmpty() -> Text("No videos came up for this song.", color = c.muted, style = T.body)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val shown = list.take(12)
                    items(shown.size) { i ->
                        val v = shown[i]
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(Shapes.small)
                                .clickable {
                                    vm.chooseVideo(song, v.fileName)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(v.title, color = c.text, style = T.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(v.artist, if (v.durationMs > 0) formatTime(v.durationMs) else "").filter { it.isNotBlank() }.joinToString(" · "),
                                color = c.muted, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel", color = c.muted) } },
    )
}
