package com.skarif.kairos.ui.screens

import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.ui.graphics.drawscope.withTransform
import com.skarif.kairos.ui.scenes.SceneMenu
import com.skarif.kairos.data.SceneMode
import com.skarif.kairos.ui.theme.LocalPlayerColors
import com.skarif.kairos.ui.scenes.rememberScenePick
import com.skarif.kairos.ui.scenes.SceneOver
import com.skarif.kairos.ui.scenes.Scene
import com.skarif.kairos.ui.player.LocalPlayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import com.skarif.kairos.ui.components.depth
import com.skarif.kairos.ui.components.glassBar
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.skarif.kairos.ui.components.pressScale
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.lyrics.WordFill
import androidx.compose.ui.text.style.TextAlign
import com.skarif.kairos.ui.LyricsState
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlin.math.abs
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ripple
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import com.skarif.kairos.data.KeepScreenOn
import com.skarif.kairos.data.LyricsAlign
import com.skarif.kairos.data.OnlineLyricsType
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ShareCard
import com.skarif.kairos.ui.motion.Motion
import kotlin.math.exp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.data.db.contentUri

// Follow the theme, like every other page: dark text on the light background, white on the dark one.
private val Glass: Color @Composable get() = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) Color.Transparent else if (P.colors.dark) Color(0x2EFFFFFF) else Color(0x66FFFFFF) // white, not black: a dark wash over a cover looks dirty
/** The round buttons on the lyrics page: flat discs in Lime, bare icons in Midnight, the soft glass otherwise. */
private val ButtonGlass: Color @Composable get() = when (P.style.template) {
    com.skarif.kairos.data.AppTemplate.LIME -> P.colors.chip
    com.skarif.kairos.data.AppTemplate.MIDNIGHT, com.skarif.kairos.data.AppTemplate.MONO -> Color.Transparent
    else -> Glass
}
private val Dim: Color @Composable get() = P.colors.text.copy(alpha = 0.7f)
private val Fg: Color @Composable get() = P.colors.text

/** The tools and search panels: the same clear glass as the player's tools bar. */
@Composable
private fun Modifier.panelGlass(): Modifier =
    if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) clip(Shapes.item) else glassBar(Shapes.item)

/**
 * Immersive lyrics over the player's blurred-cover background, in the theme's colours, with a
 * karaoke fill that sweeps across the current line. Timing controls hide behind the options button.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LyricsPane(vm: MainViewModel, onBack: () -> Unit, onQueue: () -> Unit, onCollapse: () -> Unit) {
    val base = P.colors
    val song by vm.currentSong.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val state by vm.lyrics.collectAsStateWithLifecycle()
    val offset by vm.lyricsOffset.collectAsStateWithLifecycle()
    val translation by vm.lyricsTranslation.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Keep the screen awake while reading along, unless the setting is "Never". ("While playing" also
    // keeps it on everywhere else while music plays; the app root handles that.)
    val keepOn = settings.keepScreenOn != KeepScreenOn.NEVER
    val view = LocalView.current
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    var options by rememberSaveable { mutableStateOf(false) }
    var getPanel by rememberSaveable { mutableStateOf(false) }
    // The mode pill open as a choice of Lines / Kinetic.
    var picking by rememberSaveable { mutableStateOf(false) }
    // The editor covers the pane until it is saved or left.
    var editing by rememberSaveable { mutableStateOf(false) }
    val downloading by vm.lyricsDownloading.collectAsStateWithLifecycle()
    val sourceNames = settings.lyricsProviders.joinToString(", ") { it.label }
    // Romanization is done on this phone, so it is just a list the same length as the lines. Off the
    // main thread: transliterating every line of a song while drawing stalled the page on each new song.
    val romanized by produceState<List<String>?>(null, state, settings.showRomanization) {
        val l = (state as? LyricsState.Ready)?.lyrics
        value = if (l == null || !settings.showRomanization) null
        else withContext(Dispatchers.Default) { vm.romanizeLines(l.lines.map { it.text }) }
    }
    // Saving an .lrc beside the song needs a folder you allow once (Android's own picker).
    val pickLyricsFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) vm.grantLyricsFolderAndSave(uri) }
    val fromOnline = (state as? LyricsState.Ready)?.lyrics?.source == Lyrics.SOURCE_ONLINE
    // ---- A scene to watch: picked with the picture button, or because this song has no words.
    val wordless = remember(state) { (state as? LyricsState.Ready)?.lyrics?.let(::isWordless) == true }
    val noWords = wordless || (state is LyricsState.None && !downloading)
    val sceneMode = settings.look.sceneMode
    /** The scene has the page to itself. */
    val scene = sceneMode == SceneMode.ONLY || (settings.look.sceneNoLyrics && noWords)
    /** And all of the page, fewer controls. */
    var sceneBig by rememberSaveable { mutableStateOf(false) }
    val big = sceneBig && scene
    /** The words lie over it. */
    val behind = !scene && sceneMode == SceneMode.BEHIND
    val fullScene = behind || big
    var sceneMenu by rememberSaveable { mutableStateOf(false) }
    // Full screen: only the words. The controls leave after a moment and a tap brings them back, as in Zen.
    var fullAsked by rememberSaveable { mutableStateOf(false) }
    val full = fullAsked && !scene && state !is LyricsState.None
    var controls by remember { mutableStateOf(false) }
    var touched by remember { mutableIntStateOf(0) }
    fun fullScreen(on: Boolean) { fullAsked = on; controls = false; options = false; getPanel = false; picking = false; sceneMenu = false }
    val patient = androidx.compose.ui.platform.LocalAccessibilityManager.current
    val context = LocalContext.current
    LaunchedEffect(full, controls, touched) {
        if (!full) return@LaunchedEffect
        // With a screen reader there is no telling a tap from a look around: the controls stay.
        val reader = (context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager)?.isTouchExplorationEnabled == true
        if (reader) { controls = true; return@LaunchedEffect }
        if (controls) { delay(patient?.calculateRecommendedTimeoutMillis(REST_MS, containsControls = true) ?: REST_MS); controls = false }
    }
    androidx.activity.compose.BackHandler(sceneMenu) { sceneMenu = false }
    if (full) { PhoneBars(controls); androidx.activity.compose.BackHandler { fullScreen(false) } }
    val controlsIn = animateFloatAsState(if (full && controls) 1f else 0f, tween(if (controls) 220 else 500), label = "fullControls")
    val pick = rememberScenePick(song?.id ?: 0L, settings.look) { id -> vm.updateSettings { it.copy(look = it.look.copy(scene = id)) } }
    val player = LocalPlayer.current
    DisposableEffect(fullScene) {
        player.sceneTop = fullScene
        onDispose { player.sceneTop = false }
    }
    // Over a full-page scene everything is white, whatever the theme.
    val c = if (!fullScene) base else base.copy(
        dark = true, text = Color.White, muted = Color.White.copy(alpha = 0.78f), chip = Color.White.copy(alpha = 0.18f),
        ink = Color.White, inkFg = Color.Black, card = Color(0xFF1D1B25), sheet = Color(0xFF1D1B25),
    )
    DisposableEffect(full, controls) {
        player.coverAway = full && !controls // the small cover of the header is drawn by the player layer
        onDispose { player.coverAway = false }
    }
    val fullButton: @Composable () -> Unit = {
        CircleButton(if (full) Ic.FitFrame else Ic.FillFrame, if (full) "Leave full screen" else "Full screen", { fullScreen(!full) }, size = 44.dp, container = ButtonGlass, content = Fg)
    }
    val header: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircleButton(Ic.Down, if (full) "Back to the lyrics page" else "Back to now playing", if (full) ({ fullScreen(false) }) else onBack, size = 44.dp, container = ButtonGlass, content = Fg)
            // The player layer draws the cover here (it shrinks from the big hero into this spot).
            Spacer(Modifier.size(40.dp))
            Crossfade((song?.title ?: "") to (song?.artist ?: ""), Modifier.weight(1f), tween(300), label = "lyricsTitle") { (title, artist) ->
                Column {
                    Text(title, style = T.title, color = Fg, maxLines = 1, modifier = Modifier.liveMarquee())
                    Text(artist, style = T.small.copy(fontSize = 12.sp), color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!big && !full) CircleButton(
                if (getPanel) Ic.Close else Ic.Search, if (getPanel) "Hide lyrics search" else "Find lyrics",
                { getPanel = !getPanel; if (getPanel) options = false },
                size = 44.dp, container = if (getPanel) c.ink else ButtonGlass, content = if (getPanel) c.inkFg else Fg,
            )
            // For plain lyrics too: they can be edited, and timed in the editor.
            if (state is LyricsState.Ready && !scene && !full) {
                CircleButton(
                    if (options) Ic.Close else Ic.Sliders, if (options) "Hide lyrics options" else "Lyrics timing and editing", { options = !options; if (options) getPanel = false },
                    size = 44.dp, container = if (options) c.ink else ButtonGlass, content = if (options) c.inkFg else Fg,
                )
            }
        }
    }
    val seek: @Composable () -> Unit = {
        val s = song
        if (s != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Mono: the same thin line as its player, not the animated scene.
            if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) MonoSeek(vm, now.durationMs.takeIf { it > 0 } ?: s.durationMs, Modifier.weight(1f))
            else LiveWaveformSeek(vm, now.durationMs.takeIf { it > 0 } ?: s.durationMs, s.id, Modifier.weight(1f), barsHeight = 22.dp, bars = 32)
            if (!scene && state is LyricsState.Ready) fullButton()
        }
    }
    CompositionLocalProvider(LocalPlayerColors provides c) {
    // The player's own background (the blurred cover) shows through, as on the main player.
    Box(Modifier.fillMaxSize()) {
        if (fullScene) {
            // Words need a darker picture than none. While you choose one, they step back and it is shown in full light.
            val calm by animateFloatAsState(if (behind && !sceneMenu) 1f else 0f, tween(350), label = "calm")
            Scene(pick.id, now.isPlaying, settings.seekMotion.speed, Modifier.fillMaxSize(), visible = LocalPlayerVisible.current.value, blur = settings.look.sceneBlur)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.3f), 0.2f to Color.Transparent, 0.75f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.4f))))
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = 0.15f * calm) })
        }
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(!full, enter = expandVertically(tween(320)) + fadeIn(tween(320)), exit = shrinkVertically(tween(320)) + fadeOut(tween(160))) {
                Box(Modifier.statusBarsPadding()) { header() }
            }

            // Find lyrics: every chosen source searched at once with words you can change, each answer shown as it comes.
            AnimatedVisibility(getPanel && !big, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                LyricsFinder(vm, song, sourceNames, downloading, onDone = { getPanel = false })
            }

            val ready = (state as? LyricsState.Ready)?.lyrics
            AnimatedVisibility(options && !scene && ready != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                if (ready != null) LyricsTools(
                    vm, ready, offset, translated = translation != null,
                    onEdit = { editing = true; options = false },
                    // A streamed song has no file to put an .lrc next to.
                    onSaveLrc = if (fromOnline && song?.isOnline == false) ({ vm.saveLyricsFile { vm.notify("Pick the folder this song is in"); pickLyricsFolder.launch(null) } }) else null,
                    onRemove = if (fromOnline) ({ vm.removeDownloadedLyrics(); options = false }) else null,
                )
            }

            // The fade sits on the lines themselves (see edgeFade), not this box, so the share and
            // video bars drawn over the lines stay fully solid.
            val words by animateFloatAsState(if (behind && sceneMenu) 0f else 1f, tween(250), label = "words")
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(full) {
                    if (!full) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        touched++
                        if (controls) return@awaitEachGesture // then a tap on a line plays from it, as usual
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            val p = e.changes.firstOrNull { it.id == down.id } ?: break
                            if ((p.position - down.position).getDistance() > viewConfiguration.touchSlop) break // reading ahead
                            if (!p.pressed) { p.consume(); controls = true; break }
                        }
                    }
                },
            ) {
                if (scene) {
                    val offerFetch = !settings.fetchLyricsOnline && !settings.offlineMode
                    // Why there are no words, and what to do about it. Nothing when you chose to watch.
                    val say: @Composable () -> Unit = {
                        if (noWords) {
                            Text(if (wordless) "Just the music, no words" else "No lyrics for this song yet", style = T.label, color = Color.White, textAlign = TextAlign.Center)
                            if (!wordless) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (offerFetch) ScenePill("Turn on fetching") { vm.updateSettings { it.copy(fetchLyricsOnline = true) } }
                                ScenePill("Search") { getPanel = true; options = false; sceneBig = false }
                                if (!offerFetch) ScenePill("Get time-synced") { vm.downloadLyrics(OnlineLyricsType.SYNCED) }
                            }
                        }
                    }
                    if (fullScene) SceneOver(pick, full = true, onFull = { sceneBig = false }, shade = false, top = say)
                    else Box(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 4.dp).clip(Shapes.card)) {
                        Scene(pick.id, now.isPlaying, settings.seekMotion.speed, Modifier.fillMaxSize(), visible = LocalPlayerVisible.current.value, blur = settings.look.sceneBlur)
                        SceneOver(pick, full = false, onFull = { sceneBig = true; getPanel = false; options = false }, top = say)
                    }
                } else Crossfade(state, Modifier.fillMaxSize(), tween(350), label = "lyricsOf") { st -> when (st) { // the menu lies over this, see below
                    LyricsState.Loading -> Message("Looking for lyrics…")
                    LyricsState.None -> if (downloading) Message("Searching $sourceNames…") else Column {
                        // Fetching is off: that is the likely reason, so offer it here. Turning it on looks this song up at once.
                        val offerFetch = !settings.fetchLyricsOnline && !settings.offlineMode
                        EmptyState(
                            Ic.Lyrics, "No lyrics yet",
                            if (offerFetch) "Fetching lyrics online is turned off. Turn it on and Kairos finds them by itself."
                            else "Search for them, or put a .lrc file with the same name next to the song.",
                        )
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            if (offerFetch) SmallPill("Turn on fetching", "Turn on Fetch lyrics online") { vm.updateSettings { it.copy(fetchLyricsOnline = true) } }
                            SmallPill("Search", "Search your lyrics sources") { getPanel = true; options = false }
                            if (!offerFetch) SmallPill("Get time-synced", "Download time-synced lyrics") { vm.downloadLyrics(OnlineLyricsType.SYNCED) }
                        }
                    }
                    is LyricsState.Ready -> Box(Modifier.fillMaxSize().graphicsLayer { alpha = words }) { if (settings.look.lyricsKinetic && st.lyrics.synced) Box(Modifier.fillMaxSize().edgeFade(controlsIn::value)) { KineticLyrics(vm, st.lyrics, offset, rememberLivePosition(vm)) }
                    else LyricsList(vm, st.lyrics, offset, c.accent, translation, romanized, settings.romanizationAsMain, controls = controlsIn::value, full = full) { t -> vm.seekTo(t) } }
                } }
                // Over the page, not above it: pushing the page up would change the scene's size.
                if (sceneMenu) Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close the scene menu") { sceneMenu = false })
                androidx.compose.animation.AnimatedVisibility(
                    sceneMenu, Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp),
                    enter = fadeIn(tween(160)) + androidx.compose.animation.slideInVertically(Motion.snappy()) { it / 6 },
                    exit = fadeOut(tween(120)) + androidx.compose.animation.slideOutVertically(tween(160)) { it / 8 },
                ) {
                    SceneMenu(
                        settings.look, pick, modes = !(noWords && settings.look.sceneNoLyrics), clear = fullScene,
                        onMode = { m -> sceneBig = false; vm.updateSettings { it.copy(look = it.look.copy(sceneMode = m)) } },
                        onScene = { id -> pick.reset(); vm.updateSettings { it.copy(look = it.look.copy(scene = id)) } },
                        onBlur = { v -> vm.updateSettings { it.copy(look = it.look.copy(sceneBlur = v)) } },
                        if (fullScene) Modifier else Modifier.depth(Shapes.card),
                    )
                }
            }

            // Compact transport. Under a scene that fills the page only the seek bar and skip buttons step away;
            // Queue, the scene button and play/pause stay, so the way back is always in reach.
            AnimatedVisibility(!full, enter = expandVertically(tween(320)) + fadeIn(tween(320)), exit = shrinkVertically(tween(320)) + fadeOut(tween(160))) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(top = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedVisibility(!big, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { seek() }
                val synced = (state as? LyricsState.Ready)?.lyrics?.synced == true
                val mode = if (settings.look.lyricsKinetic && synced) LyricsMode.KINETIC else LyricsMode.LINES
                if (picking && !scene) ModePicker(mode, synced, settings.look.kineticStyle, { k ->
                    vm.updateSettings { it.copy(look = it.look.copy(kineticStyle = k)) }
                }, { m ->
                    // Kinetic keeps the picker open, so a style can be chosen right away.
                    picking = m == LyricsMode.KINETIC
                    if ((m == LyricsMode.KINETIC) != settings.look.lyricsKinetic) vm.updateSettings { it.copy(look = it.look.copy(lyricsKinetic = m == LyricsMode.KINETIC)) }
                }, { picking = false })
                else androidx.compose.foundation.layout.BoxWithConstraints {
                    // Seven things in one row: the mode's name only where there is room for it, and less air on a narrow phone.
                    val roomy = maxWidth >= 392.dp
                    val narrow = maxWidth < 336.dp
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (narrow) 2.dp else 8.dp)) {
                    CircleButton(Ic.Queue, "Queue", onQueue, size = 48.dp, container = Glass, content = Fg)
                    if (state is LyricsState.Ready && !scene) ModePill(mode, named = roomy, tight = narrow) { picking = true }
                    // Stays down while its menu is open or a scene is on.
                    val down = sceneMenu || scene || behind
                    CircleButton(
                        if (sceneMenu) Ic.Close else Ic.Scene, if (sceneMenu) "Close the scene menu" else "Lyrics or a scene",
                        { sceneMenu = !sceneMenu; if (sceneMenu) { options = false; getPanel = false } },
                        size = 48.dp, container = if (down) c.ink else Glass, content = if (down) c.inkFg else Fg,
                    )
                    Box(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!big) CircleButton(Ic.Prev, "Previous song", vm::previous, size = 48.dp, container = Glass, content = Fg)
                        CircleButton(
                            if (now.isPlaying) Ic.Pause else Ic.Play, if (now.isPlaying) "Pause" else "Play", vm::toggle,
                            size = if (big) 48.dp else 56.dp, container = c.ink, content = c.inkFg, // as on the main player
                        )
                        if (!big) CircleButton(Ic.Next, "Next song", vm::next, size = 48.dp, container = Glass, content = Fg)
                    }
                    }
                }
            }
            }
        }
        // Full screen: the controls lie over the words (which fade out under them), so nothing moves when they come and go.
        if (full) {
            val bars = WindowInsets.systemBarsIgnoringVisibility
            AnimatedVisibility(controls, Modifier.align(Alignment.TopCenter), enter = fadeIn(tween(220)), exit = fadeOut(tween(500))) {
                Box(Modifier.windowInsetsPadding(bars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) { header() }
            }
            AnimatedVisibility(controls, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(220)), exit = fadeOut(tween(500))) {
                Column(
                    Modifier.windowInsetsPadding(bars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(horizontal = 18.dp).padding(bottom = 14.dp)
                        // Any touch keeps them for another moment.
                        .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); touched++ } } },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    seek()
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircleButton(Ic.Prev, "Previous song", vm::previous, size = 48.dp, container = Glass, content = Fg)
                        CircleButton(if (now.isPlaying) Ic.Pause else Ic.Play, if (now.isPlaying) "Pause" else "Play", vm::toggle, size = 56.dp, container = c.ink, content = c.inkFg)
                        CircleButton(Ic.Next, "Next song", vm::next, size = 48.dp, container = Glass, content = Fg)
                    }
                }
            }
        }
        // The editor covers the pane until it is saved or left.
        if (editing && state is LyricsState.Ready) {
            LyricsEditorScreen(vm, (state as LyricsState.Ready).lyrics) { editing = false }
        }
    }
    }
}

/** Some services mark a song without words by one word, or by timed lines with nothing in them. */
internal fun isWordless(l: Lyrics): Boolean {
    val words = l.lines.map { it.text.trim() }.filter { t -> t.any(Char::isLetterOrDigit) }
    return words.isEmpty() || (words.size == 1 && words[0].trim { !it.isLetterOrDigit() }.equals("instrumental", ignoreCase = true))
}

/** A button on a scene: white on the picture in every theme. */
@Composable
private fun ScenePill(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).clip(Shapes.pill).background(Color.White.copy(alpha = 0.2f)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.smallBold, color = Color.White, maxLines = 1) }
}

/**
 * The staggered "wave" when lyrics move on, as in Apple Music: the list jumps to the new line
 * at once, then every line is drawn where it was and springs into place, each a little later
 * than the one above it. One frame clock drives all lines; each reads it in its draw phase.
 */
@Stable
private class Cascade {
    /** One move of the list: how far it jumped, the line it moved to, and when (-1 = not drawn yet, time 0). */
    class Wave(val distance: Float, val anchor: Int, var startNanos: Long = -1L)

    // Waves add up: a new line while the last wave still moves starts a second wave on top, so every line
    // carries on from where it is on screen. (Taking the leftover from one line made all the others snap.)
    var waves by mutableStateOf(emptyList<Wave>())
    var nowNanos by mutableLongStateOf(0L)

    fun add(distance: Float, anchor: Int) { if (distance != 0f) waves = waves + Wave(distance, anchor) }

    /** Moves the clock on; a new wave starts now, a finished one is dropped. */
    fun tick(frameNanos: Long) {
        nowNanos = frameNanos
        waves.forEach { if (it.startNanos < 0) it.startNanos = frameNanos }
        if (waves.any { frameNanos - it.startNanos > DONE_NANOS }) waves = waves.filter { frameNanos - it.startNanos <= DONE_NANOS }
    }

    /** Critically damped spring (no overshoot), response 0.72 s, delayed per line behind each wave's anchor. */
    fun offsetFor(index: Int): Float {
        var sum = 0f
        for (wave in waves) {
            // The lines the list moves away from go first and the rest follow, so gaps open and never close up:
            // moving up, lines below the anchor wait; moving down (a seek back), lines above it wait.
            // Delaying the lines below on a move down made them drift up into the lines above.
            val behind = if (wave.distance > 0) index - wave.anchor else wave.anchor - index
            val delay = behind.coerceIn(0, 9) * 0.055f
            val elapsed = if (wave.startNanos < 0) 0f else (nowNanos - wave.startNanos) / 1e9f // not whole ms: at full speed those are uneven steps
            val t = (elapsed - delay).coerceAtLeast(0f)
            val w = (2 * Math.PI / 0.72).toFloat()
            sum += wave.distance * (1 + w * t) * exp(-w * t)
        }
        return sum
    }

    private companion object { const val DONE_NANOS = 1_700_000_000L }
}

/** What a line should look like now. [lit]: how far it is the one being sung, 0 to 1. */
private data class LinePose(val alpha: Float, val scale: Float, val blur: Float, val lit: Float)

/** A line's look on its way to its [LinePose], read only while drawing: when the song moves on, no line is built anew. */
private class LineLook(p: LinePose) {
    val alpha = Animatable(p.alpha); val scale = Animatable(p.scale); val blur = Animatable(p.blur); val lit = Animatable(p.lit)

    suspend fun follow(animate: Boolean, pose: () -> LinePose) = coroutineScope {
        snapshotFlow(pose).collect { p ->
            if (animate) {
                launch { alpha.animateTo(p.alpha, Motion.ios(0.6f)) }
                launch { scale.animateTo(p.scale, Motion.ios(0.7f, 0.9f)) }
                launch { blur.animateTo(p.blur, Motion.ios(0.6f)) }
                launch { lit.animateTo(p.lit, Motion.ios(0.55f)) }
            } else { alpha.snapTo(p.alpha); scale.snapTo(p.scale); blur.snapTo(p.blur); lit.snapTo(p.lit) }
        }
    }
}

/** The page moves on this long before a line is sung, so the line is in its place when the voice comes in. */
private const val LEAD_MS = 180L

/**
 * Apple Music-style lyrics: big bold lines, the current one bright, the rest dimmed and blurred
 * more the further they are from it. Lines move in a staggered wave, the current line fills as
 * it is sung, and instrumental breaks show three breathing dots. Scroll by hand to read ahead:
 * following pauses and every line comes into focus until you stop for a few seconds.
 * Tap any line to play from there.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LyricsList(
    vm: MainViewModel, lyrics: Lyrics, offsetMs: Long, accent: Color,
    translation: List<String>? = null, romanized: List<String>? = null, romanizeAsMain: Boolean = false,
    position: State<Long> = rememberLivePosition(vm),
    /** Full screen: how far its controls are in (the lines fade out under them); selecting lines waits for the normal page. */
    controls: () -> Float = { 0f }, full: Boolean = false, onSeek: (Long) -> Unit,
) {
    val list = rememberLazyListState()
    // Size, spacing and alignment of the lines: Settings > Lyrics > Lyrics page.
    val lyricsLook = vm.settings.collectAsStateWithLifecycle().value.look
    val tpl = P.style.template
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Long-press a line: a share card with the line over the blurred cover, in the album's colour.
    fun shareLines(text: String, timeMs: Long? = null) {
        val song = vm.currentSong.value ?: return
        scope.launch {
            val cover = vm.cover(song)
            val bmp = withContext(Dispatchers.Default) {
                ShareCard.render(ctx, cover, accent.toArgb(), "Lyrics", text, song.title, song.artist, lyrics = true, template = tpl, timeMs = timeMs)
            }
            ShareCard.share(ctx, bmp, "${song.title} lyrics")
        }
    }
    // Long-press lines, then Video: the Make a video screen for them (see VideoMaker).
    var makeVideo by remember { mutableStateOf<IntRange?>(null) }
    // Positive offset means the lyrics should show later, so compare against an earlier position.
    val current by remember(lyrics, offsetMs, lyricsLook.lyricsAnimations) {
        derivedStateOf { if (lyrics.synced) lyrics.shownAt(position.value - offsetMs + if (lyricsLook.lyricsAnimations) LEAD_MS else 0) else -1 }
    }
    var viewport by remember { mutableIntStateOf(0) }
    val cascade = remember { Cascade() }
    // One item above the lines: the intro dots (synced) or the "not synced" note.
    val header = 1

    // Reading ahead: a drag pauses following and unblurs; 3 s after the last touch it resumes.
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var browsing by remember { mutableStateOf(false) }
    // Sharing several lines: long-press starts a selection, taps add or remove lines (up to 8).
    val picked = remember(lyrics) { mutableStateListOf<Int>() }
    val selecting = picked.isNotEmpty()
    fun toggle(i: Int) {
        if (i in picked) picked.remove(i) else if (picked.size < 8) picked.add(i)
        else vm.notify("Up to 8 lines on one card")
    }
    LaunchedEffect(dragged) {
        if (dragged) browsing = true
        else if (browsing) { delay(3000); browsing = false }
    }

    // The first time the page finds its line it jumps there: gliding from the top through every line made opening it lag.
    var placed by remember(lyrics) { mutableStateOf(false) }
    // The line is followed here, not read by the page: that would build every line anew just as the wave starts.
    LaunchedEffect(lyrics, offsetMs, browsing, selecting, viewport, lyricsLook.lyricsAutoScroll, lyricsLook.lyricsAnimations) {
        snapshotFlow { current }.collectLatest { now ->
        // Auto-scroll off: the list stays where the reader left it.
        if (!lyricsLook.lyricsAutoScroll || now < 0 || browsing || selecting || viewport == 0) return@collectLatest
        val target = now + header
        val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
        if (info == null) {
            // Off screen (back from reading ahead, or a seek): glide there, unless animations are off.
            if (lyricsLook.lyricsAnimations && placed) list.animateScrollToItem(target, -(viewport / 3)) else list.scrollToItem(target, -(viewport / 3))
            placed = true
            return@collectLatest
        }
        val d = (info.offset - viewport / 3).toFloat()
        if (!placed) { placed = true; list.scrollBy(d); return@collectLatest }
        if (abs(d) < 1f) return@collectLatest
        // Animations off: jump to the new line, no staggered wave.
        if (!lyricsLook.lyricsAnimations) {
            list.scrollBy(d)
            return@collectLatest
        }
        // Use how far the list really moved: at the top of the song it can't scroll up, and
        // offsetting by the full distance made the first lines jump up, then slide back.
        // scrollBy doesn't wait for a frame, so the frame that shows the scrolled list already
        // has the new wave at time 0 (full offset): no one-frame jump.
        val moved = list.scrollBy(d)
        cascade.add(moved, target)
        }
    }
    // The wave's clock runs on its own, so a wave always finishes: when it ran inside the effect
    // above, starting to read ahead cancelled it and left the lines stuck halfway.
    // Restarted whenever waves appear, cancelled when they are gone. (Keyed on a value read in composition, a
    // wave added in the same frame the last one ended found the clock stopped, and froze lines mid-move.)
    LaunchedEffect(cascade) {
        androidx.compose.runtime.snapshotFlow { cascade.waves.isNotEmpty() }.collectLatest { active ->
            if (active) while (true) withFrameNanos(cascade::tick)
        }
    }

    Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().clipToBounds().edgeFade(controls).onSizeChanged { viewport = it.height }) {
    LazyColumn(
        state = list,
        // Taller than what is seen, above and below. The list jumps to the next line at once while the wave still
        // glides, and it only keeps lines inside its own bounds: a line that was at the edge used to vanish
        // the moment the list jumped, instead of gliding out.
        modifier = Modifier.fillMaxWidth().layout { m, c ->
            val more = EDGE_ROOM.roundToPx()
            val seen = c.maxHeight
            val p = m.measure(c.copy(minHeight = seen + 2 * more, maxHeight = seen + 2 * more))
            layout(p.width, seen) { p.place(0, -more) }
        },
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 64.dp + EDGE_ROOM, bottom = 260.dp + EDGE_ROOM),
        verticalArrangement = Arrangement.spacedBy(if (lyrics.synced) 8.dp else 14.dp),
    ) {
        item(key = "header", contentType = "header") {
            if (!lyrics.synced) {
                Text("These lyrics aren't time-synced.", Modifier.padding(horizontal = 12.dp), style = T.small, color = Dim)
            } else {
                // Intro: dots until the first line, if the song starts with music only.
                // Always the same height (the dots only fade): if this space collapsed when the singing
                // started, every line jumped up at that exact moment.
                val first = lyrics.lines.firstOrNull()?.timeMs?.plus(offsetMs) ?: 0L
                val waiting by remember(lyrics, offsetMs, lyricsLook.lyricsAnimations) { derivedStateOf { current < 0 } }
                val intro = first > 3_000 && waiting
                val introAlpha by animateFloatAsState(if (intro) 1f else 0f, tween(300), label = "intro")
                Box(Modifier.fillMaxWidth(), contentAlignment = lyricsLook.lyricsAlign.side()) {
                    BreathingDots(position, 0L, first, Modifier.padding(horizontal = 12.dp, vertical = 8.dp).graphicsLayer { alpha = introAlpha })
                }
            }
        }
        itemsIndexed(lyrics.lines, key = { i, _ -> i }, contentType = { _, l -> if (l.text.isBlank()) "break" else "line" }) { i, line ->
            if (!lyrics.synced) {
                val align = lyricsLook.lyricsAlign.text()
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Text(
                        line.text.ifEmpty { " " }, Modifier.fillMaxWidth(),
                        style = T.body.copy(
                            fontSize = 22.sp * lyricsLook.lyricsScale, lineHeight = 31.sp * lyricsLook.lyricsScale * lyricsLook.lyricsSpacing,
                            fontWeight = FontWeight.SemiBold, textAlign = align,
                        ),
                        color = Fg,
                    )
                    SecondaryLines(line.text, translation?.getOrNull(i), romanized?.getOrNull(i), align, lyricsLook.lyricsScale)
                }
                return@itemsIndexed
            }
            val start = line.timeMs + offsetMs
            val end = lyrics.lines.getOrNull(i + 1)?.timeMs?.plus(offsetMs) ?: (start + 10_000) // the last line: the sweep still ends when its words do
            val isCur by remember(lyrics, offsetMs, lyricsLook.lyricsAnimations, i) { derivedStateOf { i == current } }
            // A second singer sits on the other side; backing vocals ("(oh oh)") are smaller and softer.
            val align = if (lyrics.duet && line.voice == 2) {
                if (lyricsLook.lyricsAlign == LyricsAlign.RIGHT) TextAlign.Start else TextAlign.End
            } else lyricsLook.lyricsAlign.text()
            val bg = line.isBackground()
            // Brightness, size and blur by distance from the line being sung; everything sharp while browsing. That line is
            // clearly the biggest. All are set at the big size and drawn smaller, so growing
            // never wraps a line anew.
            val pose = {
                val sung = i == current; val far = abs(i - current); val open = browsing || picked.isNotEmpty()
                LinePose(
                    alpha = when { i in picked -> 1f; open -> 0.8f; sung -> 1f; i < current -> 0.28f; else -> (0.46f - 0.05f * (far - 1)).coerceAtLeast(0.24f) },
                    scale = if (sung) 1f else 0.7f,
                    blur = if (!lyricsLook.lyricsBlur || open || sung) 0f else far.coerceAtMost(4) * 1.1f,
                    lit = if (sung) 1f else 0f,
                )
            }
            val look = remember(lyrics, i) { LineLook(androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation(pose)) }
            LaunchedEffect(look, offsetMs, lyricsLook.lyricsBlur, lyricsLook.lyricsAnimations) { look.follow(lyricsLook.lyricsAnimations, pose) }
            val itemIndex = i + header
            val lineMod = Modifier
                .fillMaxWidth()
                // One layer for the move, size and brightness, always of the same kind, current line or not: switching
                // kinds left the line blank for a frame.
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    translationY = cascade.offsetFor(itemIndex)
                    scaleX = look.scale.value; scaleY = look.scale.value
                    transformOrigin = TransformOrigin(when (align) { TextAlign.End -> 1f; TextAlign.Center -> 0.5f; else -> 0f }, 0.5f)
                    this.alpha = look.alpha.value * (if (bg) 0.75f else 1f)
                }
                // The blur has its own layer inside, which stands still in it: on the one that moves, every line was blurred anew
                // in every frame of the wave, and the picture behind the words stuttered. Both stay Offscreen: a line whose
                // blur steps is drawn out of step with the wave without the outer one, and blinks without the inner one.
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    // Whole pixels, each effect made once and shared (see blurEffect), so moving costs no new effect.
                    val r = if (Build.VERSION.SDK_INT >= 31 && lyricsLook.lyricsBlur) kotlin.math.round(look.blur.value.dp.toPx()) else 0f
                    renderEffect = if (r >= 1f) blurEffect(r) else null
                }
                .clip(Shapes.art)
                .background(if (i !in picked) Color.Transparent else if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) accent.copy(alpha = 0.12f) else Glass)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = if (selecting) "Select this line" else "Play from this line",
                    onClick = { if (selecting) { if (line.text.isNotBlank()) toggle(i) } else onSeek(start) },
                    onLongClickLabel = "Share lines",
                    onLongClick = if (line.text.isBlank() || full) null else ({
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        toggle(i)
                    }),
                )
                .padding(horizontal = 12.dp, vertical = 6.dp * lyricsLook.lyricsSpacing) // 12: the box of a picked line stands clear of its words
                .then(if (isCur) Modifier.semantics { heading() } else Modifier)

            if (line.text.isBlank()) {
                // An instrumental break: dots while it lasts, a small gap otherwise.
                // Fixed height too; only the dots fade in and out.
                val dotsAlpha by animateFloatAsState(if (isCur) 1f else 0f, tween(300), label = "breakDots")
                // Only the break being sung keeps its dots (and their endless breathing) alive: every
                // other break would otherwise tick the frame clock forever, even while paused.
                Box(lineMod.height(34.dp), contentAlignment = lyricsLook.lyricsAlign.side()) {
                    if (isCur || dotsAlpha > 0.01f) BreathingDots(position, start, end, Modifier.graphicsLayer { this.alpha = dotsAlpha })
                }
                return@itemsIndexed
            }
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            // Romanization as the main text: the fill sweeps evenly (the word times belong to
            // the original words, not the Latin ones), so the line is drawn without word times.
            val mainText = if (romanizeAsMain) romanized?.getOrNull(i) ?: line.text else line.text
            val fillLine = if (mainText != line.text) LyricLine(line.timeMs, mainText, line.voice, null, null, -1) else line
            Column(lineMod) {
                Text(
                    mainText,
                    Modifier.fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        // Always in the chain, on or off: adding it when a line became current rebuilt the layer under it,
                        // and the line was blank for a frame.
                        .karaoke({ look.lit.value }, position, start, end, fillLine, offsetMs, motion = lyricsLook.lyricsAnimations) { layout }
                        // The text is recorded once into its own layer and replayed: the sweep above
                        // redraws every frame, but the glyphs aren't laid out or redrawn.
                        .graphicsLayer(),
                    // One weight for every line: switching weight re-wraps the text and makes it jump.
                    // No glow or shadow on the sung line: the karaoke dim alone makes it read first.
                    style = T.h1.copy(
                        fontSize = (if (full) 48.sp else 44.sp) * (if (bg) 0.72f else 1f) * lyricsLook.lyricsScale,
                        // Rows about 1.23 times the type: tighter rows (52 / 40 sp) were shorter than the heavy font's
                        // own height, so a wrapped line's rows ran into each other.
                        lineHeight = (if (full) 59.sp else 54.sp) * (if (bg) 0.72f else 1f) * lyricsLook.lyricsScale,
                        // Each template's voice: Kairos heavy, Lime semi-bold, Midnight light and airy, Lavender bold.
                        fontWeight = when (P.style.template) {
                            com.skarif.kairos.data.AppTemplate.LIME -> if (bg) FontWeight.Medium else FontWeight.SemiBold
                            com.skarif.kairos.data.AppTemplate.MIDNIGHT -> if (bg) FontWeight.Light else FontWeight.Normal
                            com.skarif.kairos.data.AppTemplate.KAIROS -> if (bg) FontWeight.Bold else FontWeight.ExtraBold
                            com.skarif.kairos.data.AppTemplate.MONO -> if (bg) FontWeight.Medium else FontWeight.Bold
                            com.skarif.kairos.data.AppTemplate.STAGE -> FontWeight.Normal // Bebas has one weight
                        },
                        letterSpacing = if (P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT) (-0.2).sp else (-0.6).sp,
                        textAlign = align,
                    ),
                    color = Fg,
                    onTextLayout = { layout = it },
                )
                SecondaryLines(mainText, translation?.getOrNull(i), if (romanizeAsMain) null else romanized?.getOrNull(i), align, lyricsLook.lyricsScale)
            }
        }
    }
    }
    // The share bar while lines are selected.
    AnimatedVisibility(
        selecting, Modifier.align(Alignment.BottomCenter),
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom), exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 12.dp).fillMaxWidth()
                .depth(RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(P.colors.sheet).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (picked.size == 1) "1 line" else "${picked.size} lines", Modifier.weight(1f).padding(start = 12.dp),
                style = T.title, color = P.colors.text,
            )
            Pill("Cancel", { picked.clear() })
            if (lyrics.synced) Pill("Video", {
                val range = picked.min()..picked.max()
                picked.clear()
                makeVideo = range
            }, icon = Ic.Play)
            Pill("Share", {
                shareLines(picked.sorted().joinToString("\n") { lyrics.lines[it].text }, picked.minOrNull()?.takeIf { lyrics.synced }?.let { lyrics.lines[it].timeMs })
                picked.clear()
            }, accent = true, icon = Ic.Share)
        }
    }
    makeVideo?.let { r -> VideoMakerScreen(vm, lyrics, r, offsetMs, position, accent) { makeVideo = null } }
    }
}

/** The setting as a text alignment. */
internal fun LyricsAlign.text() = when (this) { LyricsAlign.LEFT -> TextAlign.Start; LyricsAlign.CENTER -> TextAlign.Center; LyricsAlign.RIGHT -> TextAlign.End }

/** The same for the breathing dots. */
private fun LyricsAlign.side() = when (this) { LyricsAlign.LEFT -> Alignment.CenterStart; LyricsAlign.CENTER -> Alignment.Center; LyricsAlign.RIGHT -> Alignment.CenterEnd }

/** How far the list runs on past each edge: more than the longest usual jump (a line of four rows). */
private val EDGE_ROOM = 240.dp

/** Lines fade out at the top and bottom edges instead of being cut off. */
private fun Modifier.edgeFade(/** 0..1: how far full screen's controls are in; the lines end short of them. */ controls: () -> Float = { 0f }): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val top = 96.dp.toPx() * controls() / size.height
        val foot = 150.dp.toPx() * controls() / size.height
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, top to Color.Transparent, (top + 0.12f) to Color.Black, (0.9f - foot) to Color.Black, (1f - foot) to Color.Transparent, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/** Blur effects by whole-pixel radius, made once and shared by every line. */
private val blurEffects = HashMap<Int, androidx.compose.ui.graphics.RenderEffect>()
private fun blurEffect(r: Float): androidx.compose.ui.graphics.RenderEffect =
    blurEffects.getOrPut(r.toInt()) { BlurEffect(r, r, TileMode.Decal) }

/**
 * Apple Music's interlude: three dots that light up one by one over the break and breathe
 * gently, then swell and fade just before the singing comes back.
 */
@Composable
private fun BreathingDots(position: State<Long>, startMs: Long, endMs: Long, modifier: Modifier = Modifier) {
    val color = Fg
    Box(
        modifier.size(width = 88.dp, height = 34.dp).graphicsLayer {
            val span = (endMs - startMs).coerceAtLeast(1).toFloat()
            val p = ((position.value - startMs) / span).coerceIn(0f, 1f)
            // Last 10%: swell up and fade out, handing over to the next line.
            val outro = ((p - 0.9f) / 0.1f).coerceIn(0f, 1f)
            // By the song's clock, so they rest, and cost nothing, while it is paused.
            val s = (1f + 0.08f * kotlin.math.sin(position.value % 2800L / 1400f * kotlin.math.PI.toFloat())) * (1f + 0.25f * outro)
            scaleX = s; scaleY = s
            alpha = 1f - outro
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        }.drawWithContent {
            val span = (endMs - startMs).coerceAtLeast(1).toFloat()
            val p = ((position.value - startMs) / span).coerceIn(0f, 1f)
            val r = 7.dp.toPx()
            for (k in 0..2) {
                // Each dot fills over its third of the break.
                val lit = ((p * 3f) - k).coerceIn(0f, 1f)
                drawCircle(color.copy(alpha = 0.25f + 0.75f * lit), r, Offset(r + k * (r * 2 + 8.dp.toPx()), size.height / 2))
            }
        },
    )
}

/**
 * Sung part stays white, the rest is dimmed. Position is read in the draw phase, so the sweep
 * redraws every tick without recomposing the list.
 *
 * With word times ([WordFill]) the edge follows the singer word by word and is done when the last
 * word ends, even if the next line is a long way off. Without them it sweeps evenly across the
 * line's whole time, as it always did.
 */
private fun Modifier.karaoke(
    /** Comes and goes softly: words settle and the shade fades, instead of all at once when the next line starts. */
    lit: () -> Float, position: State<Long>, startMs: Long, endMs: Long,
    line: LyricLine, offsetMs: Long,
    motion: Boolean,
    layout: () -> TextLayoutResult?,
): Modifier = drawWithContent {
    val on = lit().coerceIn(0f, 1f)
    if (on < 0.01f) { drawContent(); return@drawWithContent }
    val lw = layout()
    if (lw == null || !motion || !line.hasWords() || !drawWords(lw, line, position.value - offsetMs, endMs - offsetMs, on)) drawContent()
    val l = layout() ?: return@drawWithContent
    val shade = 0.52f * on
    fun dim(x: Float, top: Float, h: Float, /** The row's end; the soft edge narrows towards it, so its last letters don't light up in a jump. */ end: Float, feathered: Boolean) {
        val feather = minOf(44.dp.toPx(), (end - x).coerceAtLeast(0f) * 1.4f + 1f)
        if (feathered) {
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = x - feather, endX = x),
                topLeft = Offset(x - feather, top), size = Size(feather, h), blendMode = BlendMode.DstOut, alpha = shade,
            )
        }
        drawRect(Color.Black, topLeft = Offset(x, top), size = Size(size.width - x, h), blendMode = BlendMode.DstOut, alpha = shade)
    }

    val sung = WordFill.charAt(line, position.value - offsetMs, endMs - offsetMs)
    if (sung != null) {
        val len = line.text.length
        if (len == 0 || sung >= len) return@drawWithContent // all of it has been sung
        val whole = sung.toInt().coerceIn(0, len - 1)
        val row = l.getLineForOffset(whole)
        val x0 = l.getHorizontalPosition(whole, true)
        val next = whole + 1
        // Inside the word, move between this letter and the next; at a line wrap, run to the end of the row.
        val x1 = if (l.getLineForOffset(next) == row) l.getHorizontalPosition(next, true) else l.getLineRight(row)
        val x = x0 + (x1 - x0) * (sung - whole)
        for (i in row until l.lineCount) {
            val top = l.getLineTop(i)
            val h = l.getLineBottom(i) - top
            if (i == row) dim(x, top, h, l.getLineRight(i), feathered = x > l.getLineLeft(row)) else dim(l.getLineLeft(i), top, h, l.getLineRight(i), feathered = false)
        }
        return@drawWithContent
    }

    // Fill the wrapped lines one after another, start to finish, like reading, over about the time
    // the line takes to sing (not the whole gap to the next line).
    val span = (WordFill.evenEndMs(line.text, startMs, endMs) - startMs).coerceAtLeast(1).toFloat()
    val p = ((position.value - startMs) / span).coerceIn(0f, 1f)
    val widths = FloatArray(l.lineCount) { l.getLineRight(it) - l.getLineLeft(it) }
    var fill = widths.sum() * p
    for (i in 0 until l.lineCount) {
        val left = l.getLineLeft(i)
        val top = l.getLineTop(i)
        val h = l.getLineBottom(i) - top
        val covered = fill.coerceIn(0f, widths[i])
        fill -= widths[i]
        if (covered >= widths[i]) continue
        dim(left + covered, top, h, left + widths[i], feathered = covered > 0f)
    }
}

/**
 * Word-by-word motion for a line with word times, like Apple Music: each word rises a little while
 * it is sung and settles back once it's done. No glow: sung words read crisp (no text shadows).
 *
 * The line is still one Text recorded once into a layer; each word is that layer replayed through a
 * clip around the word, moved up by the word's own lift. A replay is a display-list draw, not a new
 * layout, so this costs a handful of draw calls per frame for the one current line.
 * Returns false (draw the plain line) for right-to-left text, where the clip order would be wrong.
 */
private fun ContentDrawScope.drawWords(l: TextLayoutResult, line: LyricLine, pos: Long, lineEnd: Long, lit: Float): Boolean {
    val text = line.text
    val starts = line.wordStarts
    val chars = line.wordChars
    val n = starts.size
    if (n == 0 || text.isEmpty() || l.getParagraphDirection(0) == ResolvedTextDirection.Rtl) return false
    val liftMax = 3.dp.toPx()
    val rows = l.lineCount
    val covered = BooleanArray(rows)
    fun rowTop(r: Int) = if (r == 0) 0f else l.getLineTop(r)
    fun rowBottom(r: Int) = if (r == rows - 1) size.height else l.getLineBottom(r)
    for (k in 0 until n) {
        val from = chars[k].coerceIn(0, text.length)
        if (from >= text.length) continue
        val row = l.getLineForOffset(from)
        covered[row] = true
        val prevSameRow = k > 0 && chars[k - 1] in 0 until text.length && l.getLineForOffset(chars[k - 1]) == row
        val nextChar = if (k + 1 < n) chars[k + 1] else -1
        val nextSameRow = nextChar in 0 until text.length && l.getLineForOffset(nextChar) == row
        val left = if (prevSameRow) l.getHorizontalPosition(from, true) else 0f
        val right = if (nextSameRow) l.getHorizontalPosition(nextChar, true) else size.width
        if (right <= left) continue
        val t0 = starts[k]
        val t1 = when {
            k + 1 < n -> starts[k + 1]
            line.wordsEndMs > t0 -> line.wordsEndMs
            else -> minOf(lineEnd, t0 + WordFill.LAST_WORD_MS).coerceAtLeast(t0 + 1)
        }
        val pw = ((pos - t0).toFloat() / (t1 - t0).coerceAtLeast(1)).coerceIn(0f, 1f)
        // Up with the singing (ease out), then back down over 0.6 s once the word is over.
        val up = 1f - (1f - pw) * (1f - pw) * (1f - pw)
        val after = ((pos - t1) / 600f).coerceIn(0f, 1f)
        val down = (1f - after * after * (3f - 2f * after)) * lit
        val dy = -liftMax * up * down
        val top = rowTop(row)
        val bottom = rowBottom(row)
        // It also swells a little, a word held long a little more, from its own foot.
        val swell = 1f + (0.025f + 0.035f * ((t1 - t0 - 300) / 1200f).coerceIn(0f, 1f)) * up * down
        withTransform({ scale(swell, swell, Offset((left + right) / 2, bottom)) }) {
            clipRect(left, top, right, bottom) { translate(0f, dy) { this@drawWords.drawContent() } }
        }
    }
    // Rows where no word starts (leading text before the first timed word): drawn as they are.
    for (r in 0 until rows) if (!covered[r]) clipRect(0f, rowTop(r), size.width, rowBottom(r)) { this@drawWords.drawContent() }
    return true
}

/** How the lyrics are shown: the scrolling lines, or kinetic type. */
private enum class LyricsMode(val label: String, val description: String) {
    LINES("Lines", "Scrolling lines"), KINETIC("Kinetic", "Word by word, like a reel edit"),
}

/** The mode pill: "Aa" and the mode it is in, filled with the album's colour unless it is the plain lines. Tap to choose. */
@Composable
private fun ModePill(mode: LyricsMode, named: Boolean = true, tight: Boolean = false, onClick: () -> Unit) {
    val c = P.colors
    val on = mode != LyricsMode.LINES
    val bg by animateColorAsState(if (on) c.accent else Glass, tween(200), label = "modeBg")
    val fg = if (on) c.onAccent else Fg
    val press = remember { MutableInteractionSource() }
    Row(
        Modifier.height(48.dp).pressScale(press).clip(Shapes.pill).background(bg)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = "Choose how lyrics are shown", onClick = onClick)
            .padding(horizontal = if (tight) 12.dp else 16.dp)
            .semantics { contentDescription = "Lyrics shown as ${mode.label}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Aa", style = T.title.copy(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp), color = fg)
        if (named) Text(mode.label, style = T.smallBold, color = fg)
    }
}

/**
 * The mode pill opened: the modes side by side, the current one filled. Kinetic needs synced lyrics;
 * while it is on, its styles sit above as preview tiles.
 */
@Composable
private fun ModePicker(
    mode: LyricsMode, synced: Boolean, style: com.skarif.kairos.data.KineticStyle,
    onStyle: (com.skarif.kairos.data.KineticStyle) -> Unit, onPick: (LyricsMode) -> Unit, onClose: () -> Unit,
) {
    val c = P.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    AnimatedVisibility(mode == LyricsMode.KINETIC, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(Modifier.panelGlass().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KineticStylePicker(style, onStyle)
            Text(style.description, Modifier.padding(horizontal = 4.dp), style = T.small, color = Dim)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).height(48.dp).clip(Shapes.pill).background(Glass).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LyricsMode.entries.forEach { m ->
                val enabled = m != LyricsMode.KINETIC || synced
                val sel = m == mode
                Box(
                    Modifier.weight(1f).fillMaxSize().clip(Shapes.pill).background(if (sel) c.accent else Color.Transparent)
                        .clickable(enabled = enabled, role = Role.RadioButton, onClickLabel = m.description) { onPick(m) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(m.label, style = T.smallBold, color = (if (sel) c.onAccent else Fg).copy(alpha = if (enabled) 1f else 0.4f))
                }
            }
        }
        CircleButton(Ic.Close, "Close", onClose, size = 48.dp, container = Glass, content = Fg)
    }
    }
}

/**
 * The lines under a lyric line: its translation, then its romanization, when they exist and
 * differ from the line itself. Smaller and dimmer, never part of the karaoke fill.
 */
@Composable
private fun SecondaryLines(mainText: String, translation: String?, romanized: String?, align: TextAlign, scale: Float) {
    translation?.takeIf { it.isNotBlank() && it != mainText }?.let {
        Text(
            it, Modifier.fillMaxWidth().padding(top = 4.dp),
            style = T.body.copy(fontSize = 20.sp * scale, lineHeight = 26.sp * scale, fontWeight = FontWeight.SemiBold, textAlign = align),
            color = Dim,
        )
    }
    romanized?.takeIf { it.isNotBlank() && it != mainText && it != translation }?.let {
        Text(
            it, Modifier.fillMaxWidth().padding(top = 2.dp),
            style = T.body.copy(fontSize = 20.sp * scale, lineHeight = 26.sp * scale, fontWeight = FontWeight.SemiBold, textAlign = align),
            color = Dim,
        )
    }
}

@Composable
private fun Message(text: String) {
    Text(text, Modifier.padding(24.dp), style = T.body, color = Dim)
}

@Composable
private fun SmallPill(text: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(40.dp)
            .pressScale(press, 0.94f)
            .clip(Shapes.medium)
            .background(Glass)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = description, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = T.smallBold, color = Fg, maxLines = 1)
    }
}

/**
 * The lyrics on screen: where they come from, their timing (synced lyrics only), and what can be done
 * with them. Stacked in rows, so a long source name never squeezes the buttons.
 */
@Composable
private fun LyricsTools(
    vm: MainViewModel, lyrics: Lyrics, offset: Long, translated: Boolean,
    onEdit: () -> Unit, onSaveLrc: (() -> Unit)?, onRemove: (() -> Unit)?,
) {
    Column(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth().panelGlass().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column {
            Text(
                when (lyrics.source) {
                    Lyrics.SOURCE_EMBEDDED -> "From the song's tags"
                    Lyrics.SOURCE_EDITED -> "Edited by you"
                    Lyrics.SOURCE_ONLINE -> "From ${lyrics.provider ?: "online"}"
                    else -> "From the .lrc file"
                },
                style = T.title.copy(fontSize = 14.sp), color = Fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                (if (lyrics.hasWordTiming()) "Word by word" else if (lyrics.synced) "Time-synced" else "Plain text, not timed") + if (translated) " · Translated" else "",
                style = T.small, color = Dim,
            )
        }
        if (lyrics.synced) {
            Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (offset == 0L) "Timing: not changed" else "Timing: %.1f s %s".format(abs(offset) / 1000f, if (offset > 0) "later" else "earlier"),
                    Modifier.weight(1f), style = T.title.copy(fontSize = 14.sp, fontFeatureSettings = "tnum"), color = Fg,
                )
                if (offset != 0L) SmallPill("Reset", "Reset lyrics timing") { vm.resetLyricsTiming() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ms in listOf(-500L, -100L, 100L, 500L)) {
                    val s = "%.1f s".format(abs(ms) / 1000f)
                    SmallPill((if (ms < 0) "−" else "+") + s, "Show lyrics $s ${if (ms < 0) "earlier" else "later"}", Modifier.weight(1f)) { vm.nudgeLyrics(ms) }
                }
            }
            Text("Lyrics behind the singer: tap −. Ahead of the singer: tap +.", style = T.small, color = Dim)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallPill("Edit lyrics", "Fix the words or timing by hand", onClick = onEdit)
            if (onSaveLrc != null) SmallPill("Save .lrc", "Save lyrics as a file next to the song", onClick = onSaveLrc)
            if (onRemove != null) SmallPill("Remove", "Remove downloaded lyrics", onClick = onRemove)
        }
    }
}

/**
 * Find lyrics: the song's title and artist, ready to change when the tags are off, searched on
 * every chosen source at once. Each source gets a row that shows it searching, then what it has
 * (word-synced, time-synced or plain, with the first lines) or that it has nothing. Tap a result
 * to use it. The quick downloads (best match, no choosing) sit above the results.
 */
@Composable
private fun LyricsFinder(
    vm: MainViewModel, song: com.skarif.kairos.data.db.SongEntity?, sourceNames: String, downloading: Boolean, onDone: () -> Unit,
) {
    val hits by vm.lyricsHits.collectAsStateWithLifecycle()
    var title by rememberSaveable(song?.id) { mutableStateOf(song?.title.orEmpty()) }
    var artist by rememberSaveable(song?.id) { mutableStateOf(song?.artist.orEmpty()) }
    fun search() = vm.searchLyrics(title, artist)
    // Opening it searches straight away with the song's own tags; a new song starts over.
    LaunchedEffect(song?.id) { search() }
    Column(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth().heightIn(max = 460.dp).panelGlass()
            .verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SearchField(title, { title = it }, "Song title", container = P.colors.card, height = 48.dp, onSubmit = ::search)
        SearchField(artist, { artist = it }, "Artist", container = P.colors.card, height = 48.dp, onSubmit = ::search)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("From $sourceNames", Modifier.weight(1f), style = T.small, color = Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Pill("Search", ::search, accent = true, icon = Ic.Search)
        }
        Text(
            if (downloading) "Getting the best match…" else "Take the best match, or pick a result below:",
            style = T.small, color = Dim,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallPill("Best time-synced", "Download the best time-synced lyrics") { vm.downloadLyrics(OnlineLyricsType.SYNCED); onDone() }
            SmallPill("Best plain", "Download the best plain lyrics") { vm.downloadLyrics(OnlineLyricsType.PLAIN); onDone() }
        }
        hits.forEach { hit -> LyricsHitRow(hit) { vm.useLyrics(hit); onDone() } }
    }
}

/** One source's answer: searching, what it found (kind, size, first lines), nothing, or unreachable. */
@Composable
private fun LyricsHitRow(hit: com.skarif.kairos.ui.LyricsHit, onUse: () -> Unit) {
    val found = hit.found
    // Parsed once per answer, for the kind, the line count and the first few lines.
    val parsed = remember(found) {
        found?.let { f -> (f.synced ?: f.plain)?.let { com.skarif.kairos.lyrics.LrcParser.parse(it, Lyrics.SOURCE_ONLINE) } }
    }
    val lines = parsed?.lines?.filter { it.text.isNotBlank() }.orEmpty()
    val status = when {
        hit.searching -> "Searching…"
        hit.failed -> "Couldn't reach it"
        found == null || lines.isEmpty() -> "Nothing found"
        else -> (if (found.words || parsed?.hasWordTiming() == true) "Word-synced" else if (parsed?.synced == true) "Time-synced" else "Plain text") +
            " · ${lines.size} lines"
    }
    val usable = !hit.searching && lines.isNotEmpty()
    Column(
        Modifier.fillMaxWidth().clip(Shapes.medium).background(P.colors.card.copy(alpha = if (usable) 1f else 0.5f))
            .then(if (usable) Modifier.clickable(role = Role.Button, onClickLabel = "Use these lyrics", onClick = onUse) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(hit.provider.label, Modifier.weight(1f), style = T.title.copy(fontSize = 14.sp), color = Fg, maxLines = 1)
            if (hit.searching) androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), color = Fg, strokeWidth = 1.8.dp)
            Text(status, style = T.small, color = Dim, maxLines = 1)
        }
        if (usable) Text(
            lines.take(3).joinToString("\n") { it.text }, style = T.small, color = Dim, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
    }
}
