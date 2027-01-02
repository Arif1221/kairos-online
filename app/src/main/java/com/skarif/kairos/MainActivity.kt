package com.skarif.kairos

import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.size
import com.skarif.kairos.ui.screens.SongArt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import android.app.Activity
import com.skarif.kairos.ui.components.frosted
import androidx.compose.ui.graphics.layer.drawLayer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import com.skarif.kairos.ui.theme.T
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.navigation.compose.rememberNavController
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.OnlineFeatures
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.CoverTop
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.ProvideNavScope
import com.skarif.kairos.ui.screens.CollectionScreen
import com.skarif.kairos.ui.screens.FoldersScreen
import com.skarif.kairos.ui.screens.HomeScreen
import com.skarif.kairos.ui.screens.LibraryScreen
import com.skarif.kairos.ui.screens.MenuDrawer
import com.skarif.kairos.ui.screens.NewPlaylistScreen
import com.skarif.kairos.ui.screens.OnboardingScreen
import com.skarif.kairos.ui.screens.PlaylistsScreen
import com.skarif.kairos.ui.screens.SearchScreen
import com.skarif.kairos.ui.screens.SettingsScreen
import com.skarif.kairos.ui.screens.StatsScreen
import com.skarif.kairos.ui.screens.hasAudioPermission
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.PlayerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.player.LocalPlayer
import com.skarif.kairos.ui.player.PANEL_ROW
import com.skarif.kairos.ui.player.PlayerSheet
import com.skarif.kairos.ui.player.PlayerPage
import com.skarif.kairos.ui.player.PlayerController
import com.skarif.kairos.ui.player.awayUnderVideo
import com.skarif.kairos.ui.screens.SortSheet
import com.skarif.kairos.ui.screens.SleepTimerSheet
import com.skarif.kairos.ui.screens.ControlPanel
import com.skarif.kairos.ui.screens.PanelTab
import android.Manifest
import android.content.ClipData
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.TextButton
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skarif.kairos.data.AppTab
import com.skarif.kairos.data.BACKGROUND_IMAGE_FILE
import com.skarif.kairos.data.KeepScreenOn
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.normalize
import com.skarif.kairos.perf.PerfLog
import com.skarif.kairos.ui.components.EdgeGlowOverlay
import com.skarif.kairos.ui.components.Haptics
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.LocalAppLayer
import com.skarif.kairos.ui.components.LocalBackdrop
import com.skarif.kairos.ui.components.LocalSeekStyling
import com.skarif.kairos.ui.components.NoHaptics
import com.skarif.kairos.ui.components.SeekStyling
import com.skarif.kairos.ui.components.BackdropState
import com.skarif.kairos.ui.components.KeepBackdrop
import com.skarif.kairos.ui.components.rememberEdgeGlow
import com.skarif.kairos.ui.motion.PlayerMotion
import com.skarif.kairos.ui.screens.AlbumsScreen
import com.skarif.kairos.ui.screens.ArtistsScreen
import com.skarif.kairos.ui.screens.CollectionActionsSheet
import com.skarif.kairos.ui.screens.DownloadsScreen
import com.skarif.kairos.ui.screens.ExploreScreen
import com.skarif.kairos.ui.screens.LocalBottomClearance
import com.skarif.kairos.ui.screens.LocalCollectionMenu
import com.skarif.kairos.ui.screens.LocalOnlineNav
import com.skarif.kairos.ui.screens.NoticeBar
import com.skarif.kairos.ui.screens.OnlineNav
import com.skarif.kairos.ui.screens.PlaylistImportScreen
import com.skarif.kairos.ui.screens.REMOTE_PREFIX
import com.skarif.kairos.ui.screens.ShelfScreen
import com.skarif.kairos.ui.screens.UpdateDialog
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        preferRefresh(calm = getSystemService(android.os.PowerManager::class.java).isPowerSaveMode)
        if (savedInstanceState == null) { IncomingLinks.take(intent); openZen(intent) }
        // A first run (or a restore without the music permission) starts on the welcome screen.
        // Load asynchronously so we don't block the main thread on DataStore disk I/O in onCreate.
        // A fresh start plays the opening; coming back after rotation or a theme change doesn't.
        val opening = savedInstanceState == null
        // Android 12+: the phone's launch screen plays the needle drop (avd_opening) on its own render thread,
        // so it keeps moving while Kairos starts and builds its first page. It stays until that page is ready
        // (and has played for a moment), then hands over to the colour bloom drawn over the finished page.
        val systemOpening = opening && Build.VERSION.SDK_INT >= 31
        val launchedAt = SystemClock.uptimeMillis()
        var pageReady = false
        val handOver = mutableStateOf<Pair<Float, () -> Unit>?>(null)
        if (systemOpening) {
            val content = findViewById<View>(android.R.id.content)
            content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!pageReady || SystemClock.uptimeMillis() - launchedAt < 900) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            })
            splashScreen.setOnExitAnimationListener { view ->
                // Where the launch screen's record had turned to, so the bloom carries on from the same angle.
                // No start time when the launch screen had no animated icon (opened from a widget, for one): start at 0.
                val spun = view.iconAnimationStart?.let { (System.currentTimeMillis() - it.toEpochMilli()).coerceAtLeast(0) } ?: 0L
                handOver.value = (spun % 1600) / 1600f * 360f to { view.remove() }
            }
        }
        setContent {
            var start by remember { mutableStateOf<String?>(null) }
            var openingOn by remember { mutableStateOf(opening && !systemOpening) }
            // Before Android 12 the app waits under the opening until its colour covers the screen (see OpeningAnimation).
            var appOn by remember { mutableStateOf(!opening || systemOpening) }
            var haptics by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                val saved = withContext(Dispatchers.IO) {
                    (application as PlayerApp).container.settings.load()
                }
                haptics = saved.look.haptics
                val onboarded = saved.onboarded
                // Settings > Appearance > Navigation: the page Kairos opens on.
                val home = saved.look.startTab.route
                // Streaming needs no permission, so someone who skipped the library starts on Home too.
                start = if (onboarded) home else "onboarding"
            }
            val destination = start
            Box(Modifier.fillMaxSize()) {
                if (destination == null || !appOn) {
                    Box(Modifier.fillMaxSize().background(Color.Black))
                } else {
                    PlayerRoot(destination)
                    if (systemOpening) LaunchedEffect(Unit) {
                        // Ready once the page has settled (two frames in a row on time, or 600 ms at most), so the bloom runs smooth.
                        var last = withFrameNanos { it }
                        var calm = 0
                        val until = last + 600_000_000L
                        while (calm < 2 && last < until) {
                            val now = withFrameNanos { it }
                            calm = if (now - last < 20_000_000L) calm + 1 else 0
                            last = now
                        }
                        pageReady = true
                    }
                }
                handOver.value?.let { (angle, removeSplash) ->
                    com.skarif.kairos.ui.components.OpeningAnimation(ready = true, haptics = haptics, onCovered = {}, fromAngle = angle, onShown = removeSplash) { handOver.value = null }
                }
                if (openingOn) com.skarif.kairos.ui.components.OpeningAnimation(ready = destination != null && appOn, haptics = haptics, onCovered = { appOn = true }) { openingOn = false }
            }
        }
        PerfLog.install(window)
    }

    // A link tapped or shared while Kairos is already open.
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        IncomingLinks.take(intent)
        openZen(intent)
    }

    /** A tap on the Zen widget's picture. */
    private fun openZen(intent: android.content.Intent?) {
        if (intent?.action == com.skarif.kairos.playback.ZenService.OPEN) (application as PlayerApp).container.zen.open()
    }

    override fun onResume() { super.onResume(); PerfLog.setTracking(true) }
    override fun onPause() { super.onPause(); PerfLog.setTracking(false) }
}

/**
 * HyperOS (Xiaomi) and some other phones keep an app at 60 Hz on a 120 Hz screen unless it asks:
 * ask for the fastest mode at the current resolution, so scrolling and animations match the rest of the phone.
 * In battery saver, or slowed down by heat, for 60 instead ([calm]): half the pictures to draw, and the screen itself takes less.
 */
private fun Activity.preferRefresh(calm: Boolean, video: Boolean = false) {
    // A full-screen video asks for a rate that fits its own pictures (24 a second doesn't go into 60).
    if (video && !calm) { window.attributes = window.attributes.also { it.preferredDisplayModeId = 0 }; return }
    @Suppress("DEPRECATION")
    val d = runCatching { if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay }.getOrNull() ?: return
    val now = d.mode
    val modes = d.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
    val rate = refreshFor(modes.map { it.refreshRate }, calm)
    val best = modes.firstOrNull { it.refreshRate == rate } ?: return
    window.attributes = window.attributes.also { it.preferredDisplayModeId = best.modeId }
}

/** The fastest of [rates], or when [calm] the slowest that is still smooth. */
internal fun refreshFor(rates: List<Float>, calm: Boolean): Float? = (if (calm) rates.filter { it >= 59f }.minOrNull() else null) ?: rates.maxOrNull()

private val TABS = Motion.TABS

/** Screens whose top edge is dark in every theme. */
private val DARK_TOP = setOf("nothing", "collection/{key}", "online/artist/{id}?name={name}", "online/collection/{id}")

/** Bottom sheets opened over whatever is showing, including the player. */
private enum class Tool { SOUND, SLEEP, EQ, MOODS, BACKGROUND, SORT }


@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PlayerRoot(start: String, vm: MainViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Settings > About > Privacy: hide the app in the recents view and block screenshots.
    val hostWindow = run {
        var ctx = LocalContext.current
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        (ctx as? Activity)?.window
    }
    SideEffect {
        if (settings.look.blockScreenshots) hostWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else hostWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    // Settings > Audio > Keep screen on > "While playing": awake while music plays and the app is open.
    // (The lyrics page sets its own flag on its view, so the two never undo each other.)
    val saver = com.skarif.kairos.ui.components.rememberBatterySaver()
    // A chip slowed down by heat can't draw 120 pictures a second: they came late and unevenly, and trying kept it hot.
    val calm = com.skarif.kairos.ui.components.rememberHot() || saver
    SideEffect { Haptics.enabled = settings.look.haptics }
    // The window's own background only covers the moment before the first frame. After it, every page
    // paints the whole screen itself, so drop it: otherwise it is one more full-screen fill on every frame.
    LaunchedEffect(hostWindow) { withFrameNanos { }; hostWindow?.setBackgroundDrawable(null) }
    // Play/pause is watched in an effect, not read here: reading it here recomposed the app's root
    // (and checked everything under it) on every play and pause.
    val keepOn = settings.keepScreenOn == KeepScreenOn.ALWAYS
    LaunchedEffect(keepOn, hostWindow) {
        vm.isPlaying.collect { playing ->
            if (keepOn && playing) hostWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else hostWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val albumNow by vm.albumColors.collectAsStateWithLifecycle()
    // A new song's colours wait until the player has finished opening, so the two don't share frames.
    var album by remember { mutableStateOf(albumNow) }
    LaunchedEffect(albumNow) {
        if (album != null && albumNow != null) {
            delay(120) // a tap opens the player a moment after the song changes
            snapshotFlow { PlayerMotion.animating }.first { !it }
        }
        PerfLog.state("theme", "recolouring")
        album = albumNow
        delay(400)
        PerfLog.state("theme", null)
    }
    PlayerTheme(settings, album) {
        val context = LocalContext.current
        val nav = rememberNavController()
        val scope = rememberCoroutineScope()
        val player = remember { PlayerController(scope) }
        LaunchedEffect(hostWindow, calm, player.videoFull) { (hostWindow?.context as? Activity)?.preferRefresh(calm, player.videoFull) }
        var menuOpen by remember { mutableStateOf(false) }
        var tool by remember { mutableStateOf<Tool?>(null) }
        val sheetDepth = animateFloatAsState(if (tool != null) 1f else 0f, Motion.sheet(), label = "sheetDepth")
        // Which song it is belongs in lambdas and small parts: read here it would check the whole app on every change.
        val songNow = vm.currentSong.collectAsStateWithLifecycle()
        val song by songNow
        val hasSong by remember { derivedStateOf { songNow.value != null } }
        val zen by vm.zen.state.collectAsStateWithLifecycle()
        // MediaStore may have changed since last time; a rescan is cheap.
        LaunchedEffect(Unit) { if (hasAudioPermission(context)) vm.scanNow() }
        // Each time the app comes to the front: files may have been deleted in another app meanwhile.
        androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { vm.onlineUi.checkPhoneFiles(); onPauseOrDispose {} }
        // Online build on Android 9: saving a song to Music/Kairos needs the storage permission.
        val askStorage = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted -> if (!granted) vm.notify("Saving to the phone needs storage access") }
        // Never over first-run setup: the update prompt waits until onboarding is finished.
        val news = settings.onboarded && settings.look.news < com.skarif.kairos.data.NEWS
        if (vm.onlineName != null && settings.onboarded && !news) UpdateDialog(vm)
        if (vm.onlineName != null && settings.onboarded && !news && !zen.on) CountNotice(vm, settings)
        if (news && !zen.on) {
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(1_800); ready = true } // after the opening
            val seen = { vm.updateSettings { it.copy(look = it.look.copy(news = com.skarif.kairos.data.NEWS)) } }
            if (ready) com.skarif.kairos.ui.screens.WhatsNew(onZen = { seen(); vm.zen.open() }, onDone = seen)
        }
        // Said once when it is found on, so the stillness isn't taken for a fault, and once when it goes.
        var savingTold by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(saver, news, settings.onboarded) {
            if (news || !settings.onboarded || saver == savingTold) return@LaunchedEffect
            delay(1_500)
            savingTold = saver
            vm.notify(if (saver) "Battery saver is on: moving pictures and glass are resting" else "Battery saver is off: everything moves again")
        }
        LaunchedEffect(Unit) { vm.onlineUi.askStorage.collect { askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) } }
        fun openCollection(key: String) =
            // Online build: liked artists / albums are online pages, not library collections.
            if (key.startsWith("online:")) nav.push("online/liked/" + key.removePrefix("online:"))
            else nav.push("collection/" + Uri.encode(key))
        fun openAlbum(id: Long) = openCollection("album:$id")
        val openMenu = { menuOpen = true }
        val openScope = rememberCoroutineScope()
        // Open only once there is a song to show: the very first play used to start the opening
        // animation before the player existed, so it popped in halfway through.
        val onPcBar = vm.remote.onPc.collectAsStateWithLifecycle().value && vm.remote.view.collectAsStateWithLifecycle().value != null
        val openPlayer: () -> Unit = {
            openScope.launch {
                // The song went to the PC, so what opens is its remote, not this phone's player.
                if (vm.remote.onPc.value && vm.remote.view.value != null) { nav.push("laptop"); return@launch }
                // Wait briefly for a song that's just been started; with none, don't open. Opening
                // with no song once left the player "open" but not on screen, and the app behind it
                // stops drawing while the player covers it: a black screen.
                val s = withTimeoutOrNull(1500) { vm.currentSong.first { it != null } }
                if (s != null) player.expand() else vm.notify("Play a song first")
            }
        }
        // The dock's play button: with nothing loaded it starts something picked for you (the mix for
        // this time of day, or a taste-weighted shuffle of the library), then shows the player.
        val dockPlay: () -> Unit = {
            openScope.launch {
                if (vm.currentSong.value == null && !vm.playForYou()) { vm.notify("Add some music first"); return@launch }
                val s = withTimeoutOrNull(2500) { vm.currentSong.first { it != null } }
                if (s != null) player.expand()
            }
        }

        val entry by nav.currentBackStackEntryAsState()
        val navRoute = entry?.destination?.route
        // The dock's pages lie side by side in one place of the stack; a page taken off the dock is pushed like any other.
        val pages = settings.look.dockTabs.map { it.route }
        val pagesNow by androidx.compose.runtime.rememberUpdatedState(pages)
        val pager = androidx.compose.foundation.pager.rememberPagerState(pages.indexOf(start).coerceAtLeast(0)) { pagesNow.size }
        val glide = com.skarif.kairos.ui.components.rememberPageGlide(pager)
        // Settled: what hangs on the page (keyboard, menu, bars) changes once the swipe is over, never in the middle of it.
        val route = if (navRoute == "tabs") pages.getOrElse(pager.settledPage) { "home" } else navRoute
        val dockAt: () -> Float = remember(navRoute, glide) { { if (navRoute == "tabs") glide.at else Float.NaN } }
        fun openTab(r: String) {
            val i = pagesNow.indexOf(r)
            if (i < 0) { nav.push(r); return }
            openScope.launch { if (nav.currentDestination?.route == "tabs") glide.go(i) else { pager.requestScrollToPage(i); nav.popBackStack("tabs", false) } }
        }
        LaunchedEffect(route) { PerfLog.state("screen", route) }
        // The keyboard belongs to the field on the page it was opened on: changing page or pulling up
        // the player puts it away (it used to stay up over the next page or the player).
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val playerLeaving by remember { derivedStateOf { player.progress.value > 0.05f } }
        LaunchedEffect(route, playerLeaving) {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
        val playerUp by remember { derivedStateOf { player.progress.value > 0.5f } }
        // The player exists only with a song, and not during onboarding.
        val playerShown = route != null && route != "onboarding" && hasSong
        // Safety net: never leave the player "open" with nothing on screen to show it.
        // Whatever asks for it (the dock, the menu's Now playing or Queue), while there's no player to
        // show, any opening is undone at once.
        LaunchedEffect(playerShown) {
            if (playerShown) return@LaunchedEffect
            snapshotFlow { player.progress.value }.collect { if (it > 0f) player.progress.snapTo(0f) }
        }

        // Bar icons must contrast with what is behind them: the player's cover is dark at the top,
        // album pages too; everything else follows the theme.
        val view = LocalView.current
        val darkUi = P.colors.dark
        val windowBg = P.colors.bg.toArgb()
        // Until they scroll away: then the page is behind the icons, and that follows the theme.
        val coverGone by remember { derivedStateOf { player.mainScroll.value > player.coverWidth } }
        val darkPage = zen.on || com.skarif.kairos.ui.components.DarkTop.on
        val darkTop = com.skarif.kairos.ui.components.LightTop.count.let { it == 0 || playerUp || zen.on } && (darkUi || darkPage || if (playerUp) (player.page == PlayerPage.MAIN && !coverGone) || (player.page == PlayerPage.LYRICS && player.sceneTop) else route in DARK_TOP && !CoverTop.gone)
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as Activity).window
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTop
                    isAppearanceLightNavigationBars = !darkUi && !darkPage
                }
                // With 3-button navigation Android adds its own grey scrim, chosen from the PHONE's theme.
                // The app may be in the other one, so the app draws behind the bar itself.
                if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
                // What shows behind the app during rotation, resize and window animations.
                window.setBackgroundDrawable(ColorDrawable(windowBg))
            }
        }

        // Shown once after a crash, so the report can be copied and sent.
        var crash by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            crash = withContext(Dispatchers.IO) {
                File(context.filesDir, PlayerApp.CRASH_FILE).takeIf { it.exists() }?.readText()
            }
        }
        fun clearCrash() {
            crash = null
            scope.launch(Dispatchers.IO) { File(context.filesDir, PlayerApp.CRASH_FILE).delete() }
        }
        crash?.let { text ->
            val clipboard = LocalClipboard.current
            KairosDialog(
                onDismissRequest = ::clearCrash,
                containerColor = P.colors.sheet,
                title = { Text("Kairos stopped last time", color = P.colors.text) },
                text = {
                    Text(
                        text.take(1800), color = P.colors.muted,
                        style = TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    )
                },
                confirmButton = {
                    TextButton({
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Kairos crash", text))) }
                        clearCrash()
                    }) { Text("Copy report", color = P.colors.text) }
                },
                dismissButton = {
                    TextButton(::clearCrash) { Text("Close", color = P.colors.muted) }
                },
            )
        }

        // Every list gets the iOS rubber band instead of Android's stretch (ui/motion/Scroll.kt).
        var collectionMenu by remember { mutableStateOf<String?>(null) }
        val backdrop = remember { BackdropState() }
        SongBackdrop(vm, settings, backdrop)
        LaunchedEffect(backdrop, zen.on, route == "nothing") { // a scene of its own is over it
            snapshotFlow { zen.on || player.videoFull || route == "nothing" || player.sceneTop && player.page == PlayerPage.LYRICS && player.progress.value >= 1f }.collect { backdrop.covered = it }
        }
        LaunchedEffect(backdrop) { snapshotFlow { player.progress.value >= 1f }.collect { backdrop.pagesHidden = it } }
        // The app, recorded once so floating bars (dock, mini player) can blur what is under them.
        // Only while something floats over it, and only where real blur exists (Android 12+).
        val appLayer = rememberGraphicsLayer()
        // The light theme's white bars lie on the page's own blur instead.
        val pageBlur = rememberGraphicsLayer()
        val sharedBlur = pageBlur.takeIf { com.skarif.kairos.ui.theme.LocalTopLayer.current != null }
        // What the cards and headers lie on: the page's background, blurred once for all of them.
        val softLayer = rememberGraphicsLayer()
        val softPage = softLayer.takeIf { !saver && com.skarif.kairos.ui.components.wantsSoftPage(settings) }
        val appBlur = Build.VERSION.SDK_INT >= 31 && settings.look.frostedGlass && !saver && sharedBlur == null && (playerShown || route in TABS)
        val onlineNav = remember(nav) {
                OnlineNav(
                    search = { q, kind ->
                        vm.onlineUi.setSearchOnline(true)
                        vm.onlineUi.setKind(kind)
                        vm.setQuery(q)
                        player.collapse()
                        openTab("search")
                    },
                    collection = { id -> player.collapse(); nav.push("online/collection/${Uri.encode(id)}") },
                    artist = { id, name -> player.collapse(); nav.push("online/artist/${Uri.encode(id)}?name=${Uri.encode(name)}") },
                )
            }
        // How much taller Kairos' mini player and page buttons each are than the other templates'.
        val taller = if (settings.look.template == com.skarif.kairos.data.AppTemplate.KAIROS) PANEL_ROW - 64.dp else 0.dp
        CompositionLocalProvider(
            LocalPlayer provides player, LocalBackdrop provides backdrop,
            // Settings > Player > Haptics: off silences every Compose haptic call in the app at once.
            LocalHapticFeedback provides
                (if (settings.look.haptics) LocalHapticFeedback.current else NoHaptics),
            LocalSeekStyling provides SeekStyling(settings.look.edgeStyle, settings.look.outlineStyle),
            LocalAppLayer provides (if (appBlur) appLayer else null),
            com.skarif.kairos.ui.components.LocalSharedBlur provides sharedBlur,
            com.skarif.kairos.ui.components.LocalSoftPage provides softPage,
            // Mini player: 12 dp above the nav bar, 76 dp tall, plus a little air above it.
            LocalBottomClearance provides ((if (hasSong) 96.dp + taller else 0.dp) + if (onPcBar) 60.dp else 0.dp),
            // One long-press menu for every album, artist, genre, playlist and mix tile.
            LocalCollectionMenu provides { k -> collectionMenu = k },
            LocalOnlineNav provides onlineNav,
            com.skarif.kairos.ui.screens.LocalOpenPlayer provides openPlayer,
            com.skarif.kairos.ui.screens.LocalOpenTogether provides { player.collapse(); nav.push("together?invite=") },
        ) {
        // Links tapped or shared from other apps. During first-run setup they wait until it is finished.
        val setUp = settings.onboarded
        LaunchedEffect(setUp) {
            if (setUp && vm.onlineName != null) IncomingLinks.waiting.filterNotNull().collect { text ->
                IncomingLinks.waiting.value = null
                // A pairing link, or a friend's invite: each has a page of its own that asks before it does anything.
                if (text.startsWith(com.skarif.kairos.online.RemotePc.LINK)) { if (vm.remote.offer(text)) nav.push("devices") else vm.notify("That link isn't complete"); return@collect }
                if (com.skarif.kairos.online.TogetherInvite.parse(text) != null) { nav.push("together?invite=${Uri.encode(text)}"); return@collect }
                vm.notify("Opening link…")
                try {
                    when (val to = vm.onlineUi.openLink(text)) {
                        is OnlineFeatures.LinkTarget.Play -> { vm.play(listOf(to.song), 0, "Shared link"); openPlayer() }
                        is OnlineFeatures.LinkTarget.Collection -> onlineNav.collection(to.id)
                        is OnlineFeatures.LinkTarget.Artist -> onlineNav.artist(to.id, "")
                        is OnlineFeatures.LinkTarget.Search -> onlineNav.search(to.query, com.skarif.kairos.online.OnlineKind.SONGS)
                        is OnlineFeatures.LinkTarget.Import -> nav.push("online/spotify?link=${Uri.encode(to.link)}")
                    }
                } catch (e: IllegalStateException) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    vm.notify(e.message ?: "Couldn't open that link", isError = true)
                }
            }
        }
        // Black behind everything: what shows around the app when it sinks back behind the player.
        // nestedScroll(scrollWatch): the living background pauses while any list scrolls.
        // Only painted while the app has sunk back (it shows round its corners); otherwise every page covers it,
        // and a full-screen fill nobody sees still cost the GPU a pass on every frame.
        // Kairos: the mini player and the page buttons share one panel; while you scroll down only the song stays.
        val panel = settings.look.template == com.skarif.kairos.data.AppTemplate.KAIROS
        val slimDock = remember { mutableStateOf(false) }
        val turn = with(LocalDensity.current) { 24.dp.toPx() }
        val slimWatch = remember(turn) {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                private var run = 0f
                override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                    if (available.y > 0f) slimDock.value = false // at the top
                    if (consumed.y != 0f) {
                        run = if (run * consumed.y < 0f) consumed.y else run + consumed.y
                        if (run < -turn) slimDock.value = songNow.value != null else if (run > turn) slimDock.value = false
                    }
                    return Offset.Zero
                }
            }
        }
        LaunchedEffect(route, hasSong) { slimDock.value = false }
        val slim = remember { androidx.compose.animation.core.Animatable(0f) }
        // Watched here, not read by the app's own content: a turn of the scroll must not check the whole app.
        LaunchedEffect(panel) { snapshotFlow { panel && slimDock.value }.collectLatest { slim.animateTo(if (it) 1f else 0f, Motion.spatial()) } }
        val sinking by remember(player) { derivedStateOf { player.progress.value > 0f || sheetDepth.value > 0f } }
        Box(
            Modifier.fillMaxSize().nestedScroll(backdrop.scrollWatch).nestedScroll(slimWatch).drawBehind { if (sinking) drawRect(Color.Black) },
        ) {
            if (sharedBlur != null) com.skarif.kairos.ui.components.SharedBlur(sharedBlur)
            if (softPage != null) com.skarif.kairos.ui.components.SoftPage(softPage)
            NavHost(
                nav, startDestination = if (start == "onboarding") start else "tabs",
                // iOS sheet depth: as the player (or a sheet) comes up, the app behind sinks back,
                // rounds its corners and darkens. Darkening is drawn as a scrim, not alpha: alpha
                // on a full-screen layer forces an extra full-screen pass every frame. Once the
                // player covers it completely, the app isn't drawn at all.
                modifier = Modifier.awayUnderVideo(player)
                    .graphicsLayer {
                        val p = maxOf(player.progress.value.coerceIn(0f, 1f), sheetDepth.value * 0.6f)
                        // Skip drawing the app only while the player really covers it.
                        if (p >= 0.999f && playerShown) { alpha = 0f; return@graphicsLayer }
                        if (p > 0f) {
                            val sc = 1f - 0.06f * p
                            scaleX = sc; scaleY = sc
                            shape = RoundedCornerShape((24f * p).dp)
                            clip = true
                        }
                    }
                    .drawWithContent {
                        val p = maxOf(player.progress.value.coerceIn(0f, 1f), sheetDepth.value * 0.6f)
                        // Re-recorded only while nothing moves over it. While the player opens the last
                        // recording is simply replayed (a cheap display-list draw, no page redraw), and
                        // switching back to drawing the page directly would be a one-frame hitch.
                        if (appBlur) {
                            if (p == 0f || appLayer.size == IntSize.Zero) appLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(appLayer)
                        } else drawContent()
                        if (p > 0f) drawRect(Color.Black, alpha = 0.4f * p)
                    }
                    // Sinking back, the page is one picture that is scaled: drawn again at every size, all its soft shadows were blurred again too.
                    .graphicsLayer { compositingStrategy = if (sinking) androidx.compose.ui.graphics.CompositingStrategy.Offscreen else androidx.compose.ui.graphics.CompositingStrategy.Auto },
                enterTransition = Motion.enter,
                exitTransition = Motion.exit,
                popEnterTransition = Motion.popEnter,
                popExitTransition = Motion.popExit,
                // The back *gesture* has its own pair (Navigation 2.10); left unset it falls back to
                // Material's shrink-into-a-card. Use the same iOS slide, following the thumb.
                predictivePopEnterTransition = { _ -> Motion.popEnter(this) },
                predictivePopExitTransition = { _ -> Motion.popExit(this) },
            ) {
                screen("onboarding") {
                    OnboardingScreen(vm) {
                        nav.navigate("tabs") { popUpTo("onboarding") { inclusive = true } }
                    }
                }
                // One page of the dock.
                val tab: @Composable (String) -> Unit = { r ->
                    when (r) {
                        "home" -> {
                            // Two Homes on purpose: the usual Home (ExploreScreen) is built from
                            // streamed shelves and moods, Offline mode's Home (HomeScreen) from the local
                            // mixes, continue-listening and rediscover. Their section orders differ
                            // because the content sources differ; one Home would need a merged feed.
                            if (vm.onlineName != null) ExploreScreen(
                                vm, onMenu = openMenu, onOpenNowPlaying = openPlayer, onDownloads = { nav.push("downloads") },
                                onOpenCollection = ::openCollection,
                                onShelf = { k -> nav.push("online/shelf/" + Uri.encode(k)) },
                            ) else HomeScreen(
                                vm, onMenu = openMenu, onOpenCollection = ::openCollection,
                                onOpenNowPlaying = openPlayer, onPlaylists = { nav.push("playlists") },
                                onLibrary = { openTab("library") },
                            )
                        }
                        "library" -> {
                            LibraryScreen(
                                vm, onOpenNowPlaying = openPlayer, onSettings = { nav.push("settings") }, onMenu = openMenu,
                                onFolders = { nav.push("folders") }, onSort = { tool = Tool.SORT }, onOpenAlbum = ::openAlbum, onOpenCollection = ::openCollection,
                                onPlaylists = { nav.push("playlists") }, onDownloads = { nav.push("downloads") }, onRadio = { nav.push("radio") }, onPodcasts = { nav.push("podcasts") },
                                onOpenArtists = { nav.push("artists") }, onOpenAlbums = { nav.push("albums") },
                            )
                        }
                        "stats" -> { StatsScreen(vm, onMenu = openMenu, onOpenCollection = ::openCollection, onOpenNowPlaying = openPlayer) }
                        "search" -> {
                            SearchScreen(vm, onMenu = openMenu, onOpenCollection = ::openCollection, onOpenNowPlaying = openPlayer)
                        }
                    }
                }
                screen("tabs") {
                    // Back from another page of the dock goes to the first one before it leaves the app.
                    val first = pagesNow.indexOf(settings.look.startTab.route).coerceAtLeast(0)
                    androidx.activity.compose.BackHandler(pager.settledPage != first) { openScope.launch { glide.go(first) } }
                    com.skarif.kairos.ui.components.TabPager(pager, pagesNow) { tab(it) }
                }
                // Taken off the dock, and opened from the menu or from a page.
                for (t in TABS - "home") screen(t) { tab(t) }
                screen("artists") { ArtistsScreen(vm, onBack = { nav.back() }, onOpenCollection = ::openCollection, onOpenNowPlaying = openPlayer) }
                screen("albums") { AlbumsScreen(vm, onBack = { nav.back() }, onOpenCollection = ::openCollection) }
                screen("online/shelf/{key}") { e ->
                    ShelfScreen(vm, Uri.decode(e.arguments?.getString("key") ?: ""), onBack = { nav.back() }, onOpenNowPlaying = openPlayer)
                }
                screen("online/spotify?link={link}") { e ->
                    PlaylistImportScreen(
                        vm, onBack = { nav.back() }, onOpenPlaylist = { id -> openCollection("playlist:$id") },
                        startLink = e.arguments?.getString("link")?.let(Uri::decode)?.ifBlank { null },
                    )
                }
                // Library's Liked artists / Liked albums tiles: the same Artists and Albums pages, opened on their online side.
                screen("online/liked/{kind}") { e ->
                    if (e.arguments?.getString("kind") == "artists") ArtistsScreen(vm, onBack = { nav.back() }, onOpenCollection = ::openCollection, onOpenNowPlaying = openPlayer, startOnline = true)
                    else AlbumsScreen(vm, onBack = { nav.back() }, onOpenCollection = ::openCollection, startOnline = true)
                }
                screen("downloads") { DownloadsScreen(vm, onBack = { nav.back() }, onOpenNowPlaying = openPlayer) }
                screen("podcasts") {
                    com.skarif.kairos.ui.screens.PodcastsScreen(vm, onBack = { nav.back() }, onOpenNowPlaying = openPlayer) { p ->
                        nav.push("podcast?feed=${Uri.encode(p.feed)}&title=${Uri.encode(p.title)}&author=${Uri.encode(p.author)}&art=${Uri.encode(p.art.orEmpty())}")
                    }
                }
                screen("podcast?feed={feed}&title={title}&author={author}&art={art}") { e ->
                    fun arg(k: String) = Uri.decode(e.arguments?.getString(k) ?: "")
                    val p = com.skarif.kairos.online.Podcast(arg("feed"), arg("title"), arg("author"), arg("art").ifBlank { null })
                    com.skarif.kairos.ui.screens.PodcastScreen(vm, p, onBack = { nav.back() }, onOpenNowPlaying = openPlayer)
                }
                screen("together?invite={invite}") { e -> com.skarif.kairos.ui.screens.TogetherScreen(vm, e.arguments?.getString("invite").orEmpty(), onBack = { nav.back() }, onProfile = { nav.push("profile") }) }
                screen("profile") { com.skarif.kairos.ui.screens.ProfileScreen(vm, onBack = { nav.back() }) }
                screen("devices") { com.skarif.kairos.ui.screens.DevicesScreen(vm, onBack = { nav.back() }, onPlayer = { nav.push("laptop") }) }
                screen("laptop") {
                    com.skarif.kairos.ui.screens.LaptopScreen(
                        vm, onBack = { nav.back() }, onSearch = { nav.push("search") }, onDevices = { nav.back(); nav.push("devices") }, onSavePhoneQueue = { nav.push("newplaylist?fromQueue=true") },
                    )
                }
                screen("radio") { com.skarif.kairos.ui.screens.RadioScreen(vm, onBack = { nav.back() }, onOpenNowPlaying = openPlayer) }
                screen("online/collection/{id}") { e ->
                    val id = Uri.decode(e.arguments?.getString("id") ?: "")
                    // The same page as a library album or playlist, with the streaming side as its main list.
                    CollectionScreen(
                        vm, REMOTE_PREFIX + id, onBack = { nav.back() }, onOpenNowPlaying = openPlayer,
                        onOpenAlbum = ::openAlbum, onOpenCollection = ::openCollection,
                    )
                }
                screen("online/artist/{id}?name={name}") { e ->
                    val id = Uri.decode(e.arguments?.getString("id") ?: "")
                    val name = Uri.decode(e.arguments?.getString("name") ?: "")
                    // The same page as a library artist: this phone and the online source, one under the other.
                    CollectionScreen(
                        vm, "artist:" + name.ifBlank { id }, onBack = { nav.back() }, onOpenNowPlaying = openPlayer,
                        onOpenAlbum = ::openAlbum, onOpenCollection = ::openCollection, onlineId = id,
                    )
                }
                screen("playlists") {
                    PlaylistsScreen(vm, onBack = { nav.back() }, onNew = { nav.push("newplaylist?fromQueue=false") }, onOpenCollection = ::openCollection, onImport = { nav.push("online/spotify") })
                }
                screen("newplaylist?fromQueue={fromQueue}") { e ->
                    val fromQueue = e.arguments?.getString("fromQueue") == "true"
                    val initial = remember { if (fromQueue) vm.now.value.queue.map { it.songId } /* online songs have negative ids and belong in it too */ else emptyList() }
                    NewPlaylistScreen(vm, onDone = { nav.back() }, initialSongs = initial)
                }
                screen("collection/{key}") { e ->
                    val key = Uri.decode(e.arguments?.getString("key") ?: "")
                    CollectionScreen(vm, key, onBack = { nav.back() }, onOpenNowPlaying = openPlayer, onOpenAlbum = ::openAlbum, onOpenCollection = ::openCollection)
                }
                screen("settings") {
                    SettingsScreen(
                        vm, onBack = { nav.back() }, onFolders = { nav.push("folders") }, onEqualizer = { tool = Tool.EQ }, onSound = { tool = Tool.SOUND },
                        // Settings leaves the stack, so finishing the replay lands on Home, not back here.
                        onReplayOnboarding = { nav.navigate("onboarding") { popUpTo("settings") { inclusive = true } } },
                    )
                }
                screen("nothing") { com.skarif.kairos.ui.scenes.NothingPlayingScreen(vm, onBack = { nav.back() }, onPlay = dockPlay) }
                screen("folders") { FoldersScreen(vm, onBack = { nav.back() }) }
            }

            // Where the mini player rests: above the dock on tabs, near the bottom edge elsewhere.
            val showPlayer = playerShown
            val density = LocalDensity.current
            val navBar = WindowInsets.navigationBars.getBottom(density).toFloat()
            val dockGap = dockGap()
            val targetBottom = with(density) { if (route in TABS) (dockGap + if (panel) PANEL_ROW + PANEL_GAP else DOCK_HEIGHT + 8.dp).toPx() else navBar + 12.dp.toPx() }
            val miniRest = animateFloatAsState(targetBottom, Motion.spatial(), label = "miniBottom")
            val inPanel = animateFloatAsState(if (panel && route in TABS) 1f else 0f, Motion.spatial(), label = "inPanel")
            val songIn = animateFloatAsState(if (hasSong) 1f else 0f, Motion.spatial(), label = "songIn")
            // Scrolling: the page buttons sink away and the mini player comes down to where they were.
            val rowStep = with(density) { (PANEL_ROW + PANEL_GAP).toPx() }
            val miniBottom = remember(rowStep) { derivedStateOf { miniRest.value - rowStep * slim.value * inPanel.value } }

            // A soft fade from just above the mini player down to the bottom edge, so content
            // scrolling underneath recedes. It follows the mini player as it moves and fades out
            // as the player opens. Drawn under the dock and the player.
            // Over a cover in the light theme it is thinner and in the cover's colour: the plain page colour lay on it like milk.
            val fadeColors = P.colors
            val whiteBars = com.skarif.kairos.ui.theme.LocalTopLayer.current != null
            if (showPlayer && !whiteBars) { // over white cards a dark fade is only mud, and the white bars stand out without it
                Box(
                    Modifier.fillMaxSize().graphicsLayer().drawBehind {
                        val p = player.progress.value.coerceIn(0f, 1f)
                        if (p >= 1f) return@drawBehind
                        // Read here, not above: a new song's colours redraw this fade and nothing else.
                        val overCover = !fadeColors.fixed.dark && backdrop.current != null && backdrop.mode != com.skarif.kairos.data.BackgroundMode.SOLID
                        val fadeTo = if (overCover) androidx.compose.ui.graphics.lerp(fadeColors.fixed.bg, backdrop.tintNow ?: fadeColors.fixed.bg, 0.35f) else fadeColors.fixed.bg
                        val fadeK = if (!overCover) 1f else if (backdrop.mode == com.skarif.kairos.data.BackgroundMode.SCENE) 0.2f else 0.7f
                        val top = size.height - miniBottom.value - (if (panel) PANEL_ROW else 64.dp).toPx() - 48.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(
                                0f to fadeTo.copy(alpha = 0f), 0.35f to fadeTo.copy(alpha = 0.8f * fadeK), 1f to fadeTo.copy(alpha = 0.95f * fadeK),
                                startY = top, endY = size.height,
                            ),
                            topLeft = Offset(0f, top),
                            size = Size(size.width, size.height - top),
                            alpha = (1f - p) * (1f - inPanel.value).coerceIn(0f, 1f), // the panel needs none
                        )
                    },
                )
            }

            // Dock. It sinks away as the player opens, tied to the same progress as the player.
            AnimatedVisibility(
                route in TABS,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(Motion.spatial()) { it } + fadeIn(Motion.fadeIn()),
                exit = slideOutVertically(Motion.spatial()) { it } + fadeOut(Motion.fadeOut()),
            ) {
                val bg = P.colors.bg
                Column(
                    Modifier
                        .graphicsLayer {
                            val p = player.progress.value
                            translationY = p * size.height
                            alpha = 1f - p
                        }
                        // Soft fade behind the dock, so cards scrolling under it recede. With a song
                        // loaded the player layer draws this fade instead, so it moves with the mini player.
                        .drawBehind {
                            if (!hasSong && !panel) drawRect(
                                Brush.verticalGradient(
                                    0f to bg.copy(alpha = 0f), 0.3f to bg.copy(alpha = 0.8f), 1f to bg.copy(alpha = 0.95f),
                                    startY = -40.dp.toPx(), endY = size.height,
                                ),
                                topLeft = Offset(-size.width, -40.dp.toPx()),
                                size = Size(size.width * 3, size.height + 40.dp.toPx()),
                            )
                        }
                        .then(if (panel) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
                        .padding(bottom = dockGap)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Kairos: only the glass here. Its buttons are above the player's layer, or its rising sheet would cover them at once.
                    if (panel) {
                        com.skarif.kairos.ui.components.BottomPanel(
                            { (dockGap + PANEL_ROW + PANEL_TOP).toPx() + rowStep * songIn.value * (1f - slim.value) },
                            active = { player.progress.value < 0.01f },
                        )
                        return@Column
                    }
                    if (hasSong) Spacer(Modifier.height(62.dp)) // room for the mini player
                    Dock(at = dockAt, tabs = settings.look.dockTabs, onTab = { if (it == route) vm.reselectTab(it) else openTab(it) }, onNow = dockPlay, frostOn = { player.progress.value < 0.01f },
                        orb = if (settings.look.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT && hasSong) ({ SongArt(vm, song, 52.dp, corner = 26.dp) }) else null)
                }
            }

            // The player: mini player above the dock, the whole screen when open.
            if (showPlayer) {
                PlayerSheet(
                    vm, player, { miniBottom.value }, { inPanel.value.coerceIn(0f, 1f) },
                    onAlbum = { id -> if (song?.volume != ONLINE_VOLUME) openAlbum(id) },
                    onOpenCollection = { key ->
                        // An online song's artist isn't in the library: look them up online instead.
                        if (song?.volume == ONLINE_VOLUME && key.startsWith("artist:") &&
                            vm.artistByKey.value[normalize(key.removePrefix("artist:"))] == null
                        ) onlineNav.artist("_", key.removePrefix("artist:"))
                        else openCollection(key)
                    },
                    onSleep = { tool = Tool.SLEEP },
                    onEqualizer = { tool = Tool.EQ },
                    onSound = { tool = Tool.SOUND },
                    onMoods = { tool = Tool.MOODS },
                    onSaveQueue = { nav.push("newplaylist?fromQueue=true") },
                )
            }

            if (panel) AnimatedVisibility(
                route in TABS,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(Motion.spatial()) { it } + fadeIn(Motion.fadeIn()),
                exit = slideOutVertically(Motion.spatial()) { it } + fadeOut(Motion.fadeOut()),
            ) {
                PanelTabs(
                    at = dockAt, tabs = settings.look.dockTabs, onTab = { if (it == route) { slimDock.value = false; vm.reselectTab(it) } else openTab(it) }, onNow = dockPlay,
                    modifier = Modifier
                        // Gone early in the opening and while scrolling: not there to tap or to read out.
                        .layout { m, limits -> m.measure(limits).let { layout(it.width, it.height) { if (player.progress.value < 0.25f && slim.value < 0.5f) it.place(0, 0) } } }
                        .graphicsLayer {
                            alpha = ((1f - player.progress.value * 4f) * (1f - 2f * slim.value)).coerceIn(0f, 1f)
                            translationY = size.height * 0.5f * slim.value
                        }
                        .windowInsetsPadding(WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
                        .padding(bottom = dockGap),
                    play = !hasSong,
                )
            }

            // A paired PC finds this phone while the app is on screen.
            androidx.lifecycle.compose.LifecycleStartEffect(Unit) { vm.remote.listen(true); vm.onlineUi.cameBack(); onStopOrDispose { vm.remote.listen(false) } }
            if (!playerUp && route != "devices" && route != "laptop") com.skarif.kairos.ui.screens.OnPcBar(
                vm,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 24.dp)
                    .padding(bottom = when { hasSong && route in TABS -> 150.dp + taller * 2; hasSong -> 96.dp + taller; route in TABS -> 76.dp + taller; else -> 24.dp }),
            ) { nav.push("laptop") }

            com.skarif.kairos.ui.player.VideoFullHost(vm, player)

            // "Removed from queue — Undo" and other short messages, above the mini player and dock.
            NoticeBar(
                vm,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = when { playerUp -> 74.dp; hasSong && route in TABS -> 150.dp + taller * 2; hasSong -> 96.dp + taller; route in TABS -> 76.dp + taller; else -> 24.dp }),
            )

            // The drawer animates itself in and out (and handles Back), so it is simply there or not.
            if (menuOpen) {
                MenuDrawer(vm, current = route, onClose = { menuOpen = false }) { r ->
                    when (r) {
                        "now" -> if (song != null) player.expand() else nav.push("nothing")
                        "queue" -> if (song != null) player.expand(PlayerPage.QUEUE) else nav.push("nothing")
                        "eq" -> tool = Tool.EQ
                        "moods" -> tool = Tool.MOODS
                        "background" -> tool = Tool.BACKGROUND
                        "zen" -> vm.zen.open()
                        "sleep" -> tool = Tool.SLEEP
                        "together" -> nav.push("together?invite=")
                        in TABS -> openTab(r)
                        "newplaylist" -> nav.push("newplaylist?fromQueue=false")
                        else -> nav.push(r)
                    }
                }
            }

            collectionMenu?.let { k ->
                CollectionActionsSheet(vm, k, ::openCollection, onDismiss = { collectionMenu = null })
            }
            com.skarif.kairos.ui.screens.PlaylistPickerSheet(vm)

            when (tool) {
                Tool.SOUND -> com.skarif.kairos.ui.screens.SoundSheet(vm, onEqualizer = { tool = Tool.EQ }, onSleep = { tool = Tool.SLEEP }, onBack = { tool = null })
                Tool.SLEEP -> SleepTimerSheet(vm, onBack = { tool = null })
                Tool.EQ -> ControlPanel(vm, PanelTab.EQ, onBack = { tool = null })
                Tool.MOODS -> com.skarif.kairos.ui.screens.MoodsSheet(vm, onBack = { tool = null })
                Tool.BACKGROUND -> ControlPanel(vm, PanelTab.LOOK, onBack = { tool = null })
                Tool.SORT -> SortSheet(vm, onBack = { tool = null })
                null -> Unit
            }

            // Edge glow: the album's colour arriving with each new song, and a lighter one at the
            // "Kairos moment" (the chorus first hitting). Over everything, draw-only.
            SongGlow(vm, settings.look.edgeLighting && !player.videoFull)

            // Over everything, wherever it was opened from.
            androidx.compose.animation.AnimatedVisibility(zen.on, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(400)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(300))) {
                com.skarif.kairos.ui.screens.ZenScreen(vm)
            }
        }
        }
    }
}

/** The app's background, in step with the song. On its own, so that a new cover or a pause checks only this. */
@Composable
private fun SongBackdrop(vm: MainViewModel, settings: com.skarif.kairos.data.Settings, state: BackdropState) {
    val art by vm.artwork.collectAsStateWithLifecycle()
    val artSong by vm.artworkSong.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val file = remember { File(context.filesDir, BACKGROUND_IMAGE_FILE) }
    val look = settings.look
    KeepBackdrop(
        state, art, settings.blurBackground, playing, settings.backgroundGlow, look.background, file, look.bgImageVersion,
        reactive = look.reactiveGlow, veil = look.bgVeil, blur = look.bgBlur, color = look.bgColor, effect = look.blurEffect, wallBlur = look.wallBlur,
        wallAlbum = look.wallAlbum, wallpaper = look.wallpaper ?: com.skarif.kairos.ui.scenes.wallpaperOf(artSong),
    )
}

/** Edge glow, on its own for the same reason. */
@Composable
private fun SongGlow(vm: MainViewModel, edgeLighting: Boolean) {
    val on by androidx.compose.runtime.rememberUpdatedState(edgeLighting)
    val song by vm.currentSong.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val glow = rememberEdgeGlow(scope)
    val glowSong = song?.id
    var seenFirst by remember { mutableStateOf(false) }
    LaunchedEffect(glowSong) {
        if (glowSong == null) return@LaunchedEffect
        if (seenFirst) { if (on) glow.flash(1f) } else seenFirst = true // not on app start
    }
    val chorus by vm.chorusMs.collectAsStateWithLifecycle()
    val momentHaptics = LocalHapticFeedback.current
    val momentLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(glowSong, chorus) {
        val at = chorus ?: return@LaunchedEffect
        // Once per song: when playback crosses the chorus (not when you seek far past it).
        vm.position.first { p -> vm.isPlaying.value && p in at..(at + 1_500) }
        // Only when you can see it: no glow queued up or buzz in a pocket.
        if (momentLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            if (on) glow.moment()
            momentHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    EdgeGlowOverlay(glow, P.colors.accent)
}

/** A NavHost destination that also tells shared-card transitions which animation it is in. */
private fun NavGraphBuilder.screen(route: String, content: @Composable (NavBackStackEntry) -> Unit) =
    composable(route) { entry ->
        // While pages change places the moving background holds still, as it does while a list scrolls.
        val backdrop = LocalBackdrop.current
        val moving by remember(transition) { derivedStateOf { transition.currentState != transition.targetState } }
        LaunchedEffect(moving) { if (moving) backdrop.holdStill() }
        // And each page is one picture then: drawn anew for every step, all the cards of both pages made it lag, the light theme's most.
        Box(
            Modifier.fillMaxSize().graphicsLayer { compositingStrategy = if (moving) androidx.compose.ui.graphics.CompositingStrategy.Offscreen else androidx.compose.ui.graphics.CompositingStrategy.Auto },
            propagateMinConstraints = true,
        ) { ProvideNavScope(this@composable) { content(entry) } }
    }

/**
 * Opening and going back are guarded separately. They shared one 320 ms lock, so a Back tapped
 * while the new page was still sliding in (it takes about 400 ms) was silently dropped: the
 * "Back does nothing" taps. Now:
 * - opening the same page again within [PUSH_REPEAT_MS] is ignored (a double tap pushed it twice);
 * - a second Back within [BACK_REPEAT_MS] is ignored (a double tap popped two pages), and Back on
 *   the first page does nothing (popping it left an empty screen). Back right after opening works.
 */
private const val PUSH_REPEAT_MS = 400L
private const val BACK_REPEAT_MS = 250L
private var lastPushRoute: String? = null
private var lastPushAt = 0L
private var lastBackAt = 0L
private fun NavHostController.push(route: String) {
    val now = SystemClock.uptimeMillis()
    if (route == lastPushRoute && now - lastPushAt < PUSH_REPEAT_MS) return
    lastPushRoute = route; lastPushAt = now
    navigate(route)
}
private fun NavHostController.back() {
    val now = SystemClock.uptimeMillis()
    if (now - lastBackAt < BACK_REPEAT_MS) return
    if (previousBackStackEntry == null) return
    lastBackAt = now
    lastPushRoute = null // going back and straight in again to the same page is deliberate
    popBackStack()
}

/** Every template's dock is this tall, so the mini player above it always sits in the same place. */
private val DOCK_ITEM = 54.dp
private val DOCK_PAD = 5.dp
private val DOCK_HEIGHT = DOCK_ITEM + DOCK_PAD * 2

/** Kairos' bottom panel: between the mini player and the page buttons, and above the mini player. */
private val PANEL_GAP = 2.dp
private val PANEL_TOP = 6.dp

/** Under the dock: clear of the buttons on a phone that has them, else just above the gesture line instead of above its whole strip. */
@Composable
private fun dockGap(): androidx.compose.ui.unit.Dp {
    val density = LocalDensity.current
    return with(density) { maxOf(WindowInsets.tappableElement.getBottom(density).toDp() + 8.dp, WindowInsets.navigationBars.getBottom(density).toDp() - 6.dp) }
}

/**
 * Stage's dock: a wide charcoal bar, each tab an icon over its name in condensed capitals (white when
 * on, grey when not), and the white play button in the middle.
 */
@Composable
private fun StageDock(at: () -> Float, tabs: List<AppTab>, onTab: (String) -> Unit, onNow: () -> Unit, modifier: Modifier, frostOn: () -> Boolean) {
    val c = P.colors
    val shape = RoundedCornerShape(22.dp)
    val marks = remember { com.skarif.kairos.ui.components.Marks() }
    val keys = tabs.map { it.route }
    val open by remember(at, keys) { derivedStateOf { at().let { if (it.isNaN()) null else keys.getOrNull(Math.round(it)) } } }
    Row(
        // Frosted, like every other template's dock: the page blurs under it.
        modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .frosted(shape, if (c.dark) Color(0xFF1C1C1E) else Color(0xFFF7F6F3), blur = 22.dp, lift = -0.10f, active = frostOn)
            .padding(horizontal = 6.dp, vertical = DOCK_PAD)
            .drawBehind { marks.at(keys, at())?.let { drawRoundRect(c.fixed.text.copy(alpha = 0.09f), it.topLeft, it.size, androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())) } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun tab(r: String, icon: ImageVector, label: String) {
            val on = open == r
            // The open page: full white on a clear glass pill; the others step well back, so it reads at a glance.
            val tint by androidx.compose.animation.animateColorAsState(if (on) c.text else c.text.copy(alpha = 0.62f), label = "stageTab")
            Column(
                Modifier.weight(1f).then(marks.of(r)).heightIn(min = DOCK_ITEM).clip(RoundedCornerShape(16.dp))
                    .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { onTab(r) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
                Text(label.uppercase(), style = T.kicker.copy(fontSize = 12.sp, lineHeight = 13.sp), color = tint, maxLines = 1)
            }
        }
        tab("home", Ic.Home, "Home")
        if (AppTab.LIBRARY in tabs) tab("library", Ic.Library, "Library")
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CircleButton(Ic.Play, "Now playing", onNow, size = DOCK_ITEM, container = c.ink, content = c.inkFg, iconSize = 20.dp)
        }
        if (AppTab.STATS in tabs) tab("stats", Ic.Stats, "Stats")
        if (AppTab.SEARCH in tabs) tab("search", Ic.Search, "Search")
    }
}

/**
 * Lime's dock: one wide charcoal glass pill with five plain icons, the open page's on a lime disc.
 */
@Composable
private fun LimeDock(at: () -> Float, tabs: List<AppTab>, onTab: (String) -> Unit, onNow: () -> Unit, modifier: Modifier, frostOn: () -> Boolean) {
    val c = P.colors
    val shape = RoundedCornerShape(50)
    val marks = remember { com.skarif.kairos.ui.components.Marks() }
    val keys = tabs.map { it.route }
    val open by remember(at, keys) { derivedStateOf { at().let { if (it.isNaN()) null else keys.getOrNull(Math.round(it)) } } }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .frosted(shape, Color(0xFF3B3944), blur = 22.dp, lift = 0.04f, active = frostOn)
            .padding(DOCK_PAD)
            .drawBehind { marks.at(keys, at())?.let { drawCircle(c.fixed.accent, it.minDimension / 2f, it.center) } },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        @Composable
        fun tab(r: String, icon: ImageVector, label: String) {
            val on = open == r
            val tint by androidx.compose.animation.animateColorAsState(if (on) c.onAccent else c.text, label = "limeTab")
            CircleButton(icon, label, { onTab(r) }, marks.of(r).semantics { selected = on }, size = DOCK_ITEM, container = Color.Transparent, content = tint, iconSize = 24.dp)
        }
        tab("home", Ic.Home, "Home")
        if (AppTab.LIBRARY in tabs) tab("library", Ic.Library, "Library")
        CircleButton(Ic.Play, "Now playing", onNow, size = DOCK_ITEM, container = Color.Transparent, content = c.text, iconSize = 22.dp)
        if (AppTab.STATS in tabs) tab("stats", Ic.Stats, "Statistics")
        if (AppTab.SEARCH in tabs) tab("search", Ic.Search, "Search")
    }
}

/**
 * The page buttons on Kairos' bottom panel (see BottomPanel): a soft icon over its name, the open page's filled.
 * No shape behind them. [play]: a play button in the middle, while there is no mini player to show one.
 */
@Composable
private fun PanelTabs(at: () -> Float, tabs: List<AppTab>, onTab: (String) -> Unit, onNow: () -> Unit, modifier: Modifier, play: Boolean) {
    if (onNightPage()) { OnTop { PanelTabs(at, tabs, onTab, onNow, modifier, play) }; return }
    val c = P.colors
    val marks = remember { com.skarif.kairos.ui.components.Marks() }
    val keys = tabs.map { it.route }
    val open by remember(at, keys) { derivedStateOf { at().let { if (it.isNaN()) null else keys.getOrNull(Math.round(it)) } } }
    val dark = c.dark
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = DOCK_PAD).drawBehind {
            val box = marks.at(keys, at()) ?: return@drawBehind
            val round = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx())
            val line = 1.dp.toPx()
            withTransform({ translate(box.left, box.top) }) {
                drawRoundRect(Color.White.copy(alpha = if (dark) 0.16f else 0.42f), size = box.size, cornerRadius = round)
                drawRoundRect(com.skarif.kairos.ui.components.edgeLight(dark, Offset(box.width, box.height)), Offset(line / 2, line / 2), Size(box.width - line, box.height - line), round, style = androidx.compose.ui.graphics.drawscope.Stroke(line))
            }
        },
        verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun tab(r: String, icon: ImageVector, filled: ImageVector, label: String) {
            val on = open == r
            val tint by androidx.compose.animation.animateColorAsState(if (on) c.text else c.text.copy(alpha = 0.74f), label = "panelTab")
            Column(
                Modifier.weight(1f).then(marks.of(r)).heightIn(min = PANEL_ROW - DOCK_PAD * 2 - 8.dp).clip(RoundedCornerShape(24.dp))
                    .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { onTab(r) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            ) {
                Icon(if (on) filled else icon, null, tint = tint, modifier = Modifier.size(26.dp))
                Text(
                    label, color = tint, maxLines = 1,
                    style = T.small.copy(fontSize = 12.sp, lineHeight = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(if (on) 700 else 500)),
                )
            }
        }
        tab("home", Ic.HomeSoft, Ic.HomeSoftOn, "Home")
        if (AppTab.LIBRARY in tabs) tab("library", Ic.LibrarySoft, Ic.LibrarySoftOn, "Library")
        if (play) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CircleButton(Ic.Play, "Now playing", onNow, size = DOCK_ITEM, container = c.accent, content = c.onAccent, iconSize = 22.dp)
        }
        if (AppTab.STATS in tabs) tab("stats", Ic.StatsSoft, Ic.StatsSoftOn, "Stats")
        if (AppTab.SEARCH in tabs) tab("search", Ic.SearchSoft, Ic.SearchSoftOn, "Search")
    }
}

/** Design reference: the frosted circle dock with the coloured centre button. */
@Composable
private fun Dock(
    at: () -> Float, tabs: List<AppTab>, onTab: (String) -> Unit, onNow: () -> Unit, modifier: Modifier = Modifier,
    frostOn: () -> Boolean = { true },
    /** Midnight: the playing song's cover as a glowing orb in the middle, instead of the play button. */
    orb: (@Composable () -> Unit)? = null,
) {
    if (onNightPage()) { OnTop { Dock(at, tabs, onTab, onNow, modifier, frostOn, orb) }; return }
    val c = P.colors
    val template = P.style.template
    if (template == com.skarif.kairos.data.AppTemplate.STAGE) { StageDock(at, tabs, onTab, onNow, modifier, frostOn); return }
    if (template == com.skarif.kairos.data.AppTemplate.LIME) { LimeDock(at, tabs, onTab, onNow, modifier, frostOn); return }
    // Each template's own dock: Kairos' grey frosted pill, Midnight's dark
    // glass.
    val dockBase = when (template) {
        com.skarif.kairos.data.AppTemplate.LIME -> Color(0xFF3B3944) // drawn by LimeDock
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Color(0xFF16131C)
        com.skarif.kairos.data.AppTemplate.MONO -> c.card
        com.skarif.kairos.data.AppTemplate.STAGE -> Color(0xFF1C1C1E)
        com.skarif.kairos.data.AppTemplate.KAIROS -> if (c.dark) Color(0xFF3C3C3A) else if (P.nightPage) Color.White else Color(0xFFC4C7BE)
    }
    val mono = template == com.skarif.kairos.data.AppTemplate.MONO
    val dockShape = RoundedCornerShape(40.dp)
    val disc = if (mono) c.ink.copy(alpha = 0.12f) else c.ink
    val marks = remember { com.skarif.kairos.ui.components.Marks() }
    val keys = tabs.map { it.route }
    val open by remember(at, keys) { derivedStateOf { at().let { if (it.isNaN()) null else keys.getOrNull(Math.round(it)) } } }
    Row(
        modifier
            // Mono: a flat paper pill on a very soft shadow, no glass.
            .then(if (mono) Modifier.shadow(8.dp, dockShape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.12f)).clip(dockShape).background(dockBase) else Modifier
            .frosted(dockShape, dockBase, blur = 22.dp, lift = -0.10f, active = frostOn, white = com.skarif.kairos.ui.components.PANEL_WHITE, share = com.skarif.kairos.ui.components.PANEL_HUE))
            .padding(DOCK_PAD)
            // Only the open page has a disc, a little smaller than the touch area; the others are bare icons.
            .drawBehind {
                val box = marks.at(keys, at()) ?: return@drawBehind
                // Midnight: a point of the album colour under the open page's icon.
                if (template == com.skarif.kairos.data.AppTemplate.MIDNIGHT) drawCircle(c.fixed.accent, 2.5.dp.toPx(), Offset(box.center.x, box.bottom - 5.dp.toPx()))
                // Mono: a grey disc, not a second black one beside the play button.
                else drawCircle(disc, 23.dp.toPx(), box.center)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun tab(r: String, icon: ImageVector, label: String) {
            val on = open == r
            CircleButton(
                icon, label, { onTab(r) },
                marks.of(r).semantics { selected = on },
                size = DOCK_ITEM, container = Color.Transparent, iconSize = 22.dp,
                content = androidx.compose.animation.animateColorAsState(when (template) {
                    com.skarif.kairos.data.AppTemplate.MIDNIGHT -> if (on) Color.White else Color.White.copy(alpha = 0.55f)
                    com.skarif.kairos.data.AppTemplate.MONO -> if (on) c.text else c.muted
                    else -> if (on) c.inkFg else if (!c.dark) Color(0xFF151515) else c.text
                }, label = "dockIcon").value,
            )
        }
        // Home is always shown; the others can be turned off in Settings > Appearance > Navigation.
        tab("home", Ic.Home, "Home")
        if (AppTab.LIBRARY in tabs) tab("library", Ic.Library, "Library")
        if (orb != null) Box(
            Modifier.padding(horizontal = 1.dp).size(52.dp).semantics { contentDescription = "Now playing" }.drawBehind {
                // A glow that fades out, not a flat disc behind the cover.
                val r = size.minDimension * 0.78f
                drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(0.55f to c.fixed.accent.copy(alpha = 0.55f), 1f to Color.Transparent, center = center, radius = r), r)
            }
                .clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Now playing", onClick = onNow),
        ) { orb() }
        else CircleButton(
            Ic.Play, "Now playing", onNow, size = DOCK_ITEM,
            // Stage: a white button; Kairos and Midnight: the album colour.
            container = when (template) { com.skarif.kairos.data.AppTemplate.STAGE -> Color.White; else -> c.accent },
            content = when (template) { com.skarif.kairos.data.AppTemplate.STAGE -> Color(0xFF111111); else -> c.onAccent },
            iconSize = 22.dp,
        )
        if (AppTab.STATS in tabs) tab("stats", Ic.Stats, "Statistics")
        if (AppTab.SEARCH in tabs) tab("search", Ic.Search, "Search")
    }
}

/** Says once that days are counted, before the first one is; then counts one a day while the app is open. Never in Offline mode. */
@Composable
private fun CountNotice(vm: MainViewModel, settings: com.skarif.kairos.data.Settings) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val up by vm.onlineUi.networkUp.collectAsStateWithLifecycle()
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    // Each time you come back to it, as a player can stay open for days.
    LaunchedEffect(settings.dailyCount, settings.offlineMode, up) {
        if (settings.dailyCount == 1 && !settings.offlineMode && up) life.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { com.skarif.kairos.online.DailyCount.count(app) }
    }
    if (settings.dailyCount != 0 || settings.offlineMode) return
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(4_000); late = true } // not in the face of someone who came to press play
    if (!late) return
    val c = com.skarif.kairos.ui.theme.P.colors
    fun say(n: Int) = vm.updateSettings { it.copy(dailyCount = n) }
    com.skarif.kairos.ui.components.KairosDialog(
        onDismissRequest = { say(1) }, containerColor = c.sheet,
        title = { androidx.compose.material3.Text("Counting who listens", style = com.skarif.kairos.ui.theme.T.h2, color = c.text) },
        text = { androidx.compose.material3.Text("Once a day Kairos opens a tiny page on its own site, so its maker can see how many people use it. No name, no ID, nothing about your music. You can turn it off now, or later in Settings > Online.", style = com.skarif.kairos.ui.theme.T.body, color = c.muted) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { say(1) }) { androidx.compose.material3.Text("OK", color = c.text) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { say(2) }) { androidx.compose.material3.Text("Turn off", color = c.muted) } },
    )
}
