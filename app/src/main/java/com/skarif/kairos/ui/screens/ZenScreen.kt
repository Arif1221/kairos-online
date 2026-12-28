package com.skarif.kairos.ui.screens

import kotlin.math.hypot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.LinearEasing
import com.skarif.kairos.ui.scenes.OwnGifs
import com.skarif.kairos.ui.scenes.GifTile
import com.skarif.kairos.data.SceneId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.foundation.gestures.detectTapGestures
import android.os.Build
import com.skarif.kairos.ui.components.LocalAppLayer
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.frosted
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import android.app.Activity
import android.content.ContextWrapper
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.KeepScreenOn
import com.skarif.kairos.playback.MOODS
import com.skarif.kairos.playback.ZEN_KINDS
import com.skarif.kairos.playback.heard
import com.skarif.kairos.playback.with
import com.skarif.kairos.playback.zenName
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.scenes.PictureTile
import com.skarif.kairos.ui.scenes.Scene
import com.skarif.kairos.ui.scenes.moodScene
import com.skarif.kairos.ui.scenes.ownColour
import com.skarif.kairos.ui.theme.LocalPlayerColors
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** How long buttons that hide by themselves stay. */
internal const val REST_MS = 3_500L
/** And Zen's panel, which has more to look through. */
private const val PANEL_MS = 6_000L
internal val ZEN_MOODS = ZEN_KINDS.flatMap { it.second }

/** The status and navigation bars, there or not; they come back when this leaves. */
@Composable
internal fun PhoneBars(shown: Boolean) {
    val view = LocalView.current
    val window = remember(view) {
        var ctx = view.context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        (ctx as? Activity)?.window
    }
    LaunchedEffect(shown, window) {
        val bars = window?.let { WindowCompat.getInsetsController(it, view) } ?: return@LaunchedEffect
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (shown) bars.show(WindowInsetsCompat.Type.systemBars()) else bars.hide(WindowInsetsCompat.Type.systemBars())
    }
    DisposableEffect(window) { onDispose { window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars()) } } }
}

/** A swipe across the page: 1 is on to the next, -1 back. */
internal fun Modifier.swipes(onSwipe: (Int) -> Unit) = pointerInput(Unit) {
    var far = 0f
    detectHorizontalDragGestures(onDragStart = { far = 0f }, onDragEnd = { if (kotlin.math.abs(far) > 48.dp.toPx()) onSwipe(if (far < 0) 1 else -1) }) { _, by -> far += by }
}

/** White on a night scene, whatever the theme. */
@Composable
internal fun nightColors() = P.colors.fixed.copy(
    dark = true, text = Color.White, muted = Color.White.copy(alpha = 0.78f), chip = Color.White.copy(alpha = 0.18f), card = Color.White.copy(alpha = 0.12f),
    ink = Color.White, inkFg = Color.Black, paint = remember { mutableStateOf(com.skarif.kairos.ui.theme.Paint(Color.White, Color.Black)) },
)

/** Zen: the whole app gives way to a scene, a clock and its sounds. Its buttons leave after a moment; a touch brings them back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZenScreen(vm: MainViewModel) {
    val zen by vm.zen.state.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val making by vm.soundMaking.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(true) }
    /** The panel's tab: 0 places, 1 sounds, 2 breathing, 3 timer. */
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var touched by remember { mutableIntStateOf(0) }
    /** Which [Breath] to follow, -1 for none. */
    var breath by rememberSaveable { mutableIntStateOf(-1) }
    // The timer has run out: it stays dark until a touch. And a clock left alone for a minute rests.
    var asleep by remember { mutableStateOf(false) }
    var timed by remember { mutableStateOf(false) }
    LaunchedEffect(zen) { if (timed && !zen.going && zen.minutes == 0) asleep = true; timed = zen.going && zen.minutes > 0 }
    var resting by remember { mutableStateOf(false) }
    LaunchedEffect(touched) { asleep = false; resting = false; delay(60_000); resting = true }
    val patient = LocalAccessibilityManager.current
    LaunchedEffect(touched, shown, tab) {
        if (!shown || tab == 1) return@LaunchedEffect
        delay(patient?.calculateRecommendedTimeoutMillis(PANEL_MS, containsControls = true) ?: PANEL_MS)
        shown = false
    }
    BackHandler(zen.on) { if (shown && tab != 0) tab = 0 else if (!s.look.zenSeen) vm.updateSettings { it.copy(look = it.look.copy(zenSeen = true)) } else vm.zen.close() }

    // Only the picture and the clock: the phone's own bars go with the buttons.
    PhoneBars(shown)
    val view = LocalView.current
    val awake = zen.going && s.keepScreenOn == KeepScreenOn.ALWAYS
    DisposableEffect(awake) { view.keepScreenOn = awake; onDispose { view.keepScreenOn = false } }

    // The clock without am or pm, and the minutes left.
    val context = LocalContext.current
    val format = remember(context) {
        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), if (DateFormat.is24HourFormat(context)) "Hm" else "hm")
        SimpleDateFormat(pattern.filterNot { it in "abB" }.trim(), Locale.getDefault())
    }
    var clock by remember { mutableStateOf(format.format(Date())) }
    var left by remember { mutableIntStateOf(0) }
    LaunchedEffect(zen, format) {
        while (true) {
            clock = format.format(Date())
            left = zen.minutesLeft(SystemClock.elapsedRealtime())
            delay(1000)
        }
    }

    // With the sound's last minute the light goes too.
    val sinking = asleep || zen.going && left == 1 && !shown
    val dusk = animateFloatAsState(if (sinking) 0.82f else 0f, tween(if (sinking) 50_000 else 700), label = "dusk")
    // The resting clock is dimmer and moves a little every minute, or a night of it would mark the screen.
    val rest = animateFloatAsState(if (resting && !shown) 0.6f else 1f, tween(3000), label = "rest")
    val wander = animateFloatAsState(if (resting && !shown) clock.hashCode().mod(7) - 3f else 0f, tween(3000), label = "wander")

    val c = nightColors()
    val greeting = !s.look.zenSeen
    fun greeted() { shown = true; touched++; vm.updateSettings { it.copy(look = it.look.copy(zenSeen = true)) } }
    fun mood(name: String) {
        vm.updateSettings { it.copy(zenMood = name, zenMix = MOODS.getValue(name), look = it.look.copy(zenGif = false)) }
        vm.zen.play()
    }
    val turn by rememberUpdatedState { by: Int -> if (tab == 0 || !shown) mood(ZEN_MOODS[(ZEN_MOODS.indexOf(s.zenMood) + by).mod(ZEN_MOODS.size)]) }
    val gif = s.look.zenGif && OwnGifs.has(SceneId.OWN_ZEN)
    val name = zenName(s.zenMood, s.zenMix)
    // With the buttons away only the clock is left; a new place says its name for a moment.
    var named by remember { mutableStateOf(false) }
    LaunchedEffect(s.zenMood) { named = true; delay(REST_MS); named = false }
    // The panel is frosted glass over the scene, on phones that can (Android 12 on).
    val behind = rememberGraphicsLayer().takeIf { Build.VERSION.SDK_INT >= 31 }
    // The way in: it goes dark, a lotus of light breathes in, and the place opens out of it. Then the clock, then the buttons.
    val still = rememberReducedMotion()
    val enter = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(ENTER_MS, easing = LinearEasing)) }
    fun part(from: Float, to: Float) = ((enter.value - from) / (to - from)).coerceIn(0f, 1f)
    val arrived by remember { derivedStateOf { enter.value > 0.8f } }
    CompositionLocalProvider(LocalPlayerColors provides c, com.skarif.kairos.ui.theme.LocalTopLayer provides null) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black)
                .semantics { paneTitle = "Zen"; isTraversalGroup = true; traversalIndex = -1f }
                // Any touch, also on a button or a slider, keeps the buttons for another moment.
                .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); touched++ } } }
                .swipes { turn(it) }
                .clickable(interactionSource = null, indication = null, enabled = !greeting, onClickLabel = if (shown) "Hide the buttons" else "Show the buttons") {
                    shown = !shown
                },
        ) {
            val tall = maxHeight
            Crossfade(if (gif) SceneId.OWN_ZEN else moodScene(s.zenMood), Modifier.fillMaxSize().then(
                if (behind == null) Modifier else Modifier.drawWithContent { behind.record { this@drawWithContent.drawContent() }; drawLayer(behind) },
            ).graphicsLayer {
                val open = FastOutSlowInEasing.transform(part(0.3f, 0.88f))
                val near = 1.35f - 0.35f * LinearOutSlowInEasing.transform(part(0.3f, 1f))
                scaleX = near; scaleY = near
                alpha = part(0.28f, 0.45f)
                clip = open < 1f
                if (clip) shape = Iris(open / near)
            }, tween(1600), label = "zenScene") { id ->
                Scene(id, playing = false, speed = 1f, Modifier.fillMaxSize(), idle = zen.going, colour = ownColour(id))
            }
            val bars = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)
            // Dusk behind the clock, so it reads on a moon or a waterfall, and behind the buttons while they are there.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = if (gif) 0.4f else 0.24f), 0.3f to Color.Black.copy(alpha = if (gif) 0.34f else 0.18f), 0.5f to Color.Transparent)))
            AnimatedVisibility((shown || greeting) && arrived, enter = fadeIn(tween(700)), exit = fadeOut(tween(900))) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = if (greeting) 0.72f else 0.4f))))
            }
            // On its side the phone has room for one of them.
            AnimatedVisibility(tall >= 480.dp || !shown, Modifier.align(Alignment.TopCenter), enter = fadeIn(tween(500)), exit = fadeOut(tween(200))) {
                Column(
                    Modifier.windowInsetsPadding(bars).padding(top = if (tall < 480.dp) 8.dp else tall * 0.09f)
                        .graphicsLayer {
                            val inn = LinearOutSlowInEasing.transform(part(0.6f, 0.95f))
                            alpha = rest.value * inn; scaleX = 0.92f + 0.08f * inn; scaleY = scaleX
                            translationX = wander.value * 5.dp.toPx(); translationY = wander.value * 2.dp.toPx() + (1f - inn) * 18.dp.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(clock, style = T.big.copy(fontSize = 96.sp, lineHeight = 100.sp, fontWeight = FontWeight.Normal, letterSpacing = (-2).sp, fontFeatureSettings = "tnum"), color = c.text, maxLines = 1)
                    val under = when { shown || greeting -> ""; named -> name; zen.going && left > 0 -> "$left min left"; else -> "" }
                    AnimatedContent(under, transitionSpec = { fadeIn(tween(700, 200)) togetherWith fadeOut(tween(600)) }, contentAlignment = Alignment.Center, label = "under") { Text(it, style = T.title, color = c.text, maxLines = 1) }
                }
            }
            AnimatedVisibility(breath >= 0 && zen.going && !shown && !greeting && !sinking, Modifier.align(BiasAlignment(0f, 0.3f)), enter = fadeIn(tween(900, 300)), exit = fadeOut(tween(400))) {
                // Kept while it fades away, when none is chosen any more.
                val kind = remember { Breath.entries[breath.coerceAtLeast(0)] }
                BreathRing(kind, minOf(230.dp, tall * 0.34f))
            }
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = dusk.value) })
            if (!arrived) ZenDoor(enter)
            AnimatedVisibility(greeting && arrived, Modifier.fillMaxSize(), enter = fadeIn(tween(900, 500)), exit = fadeOut(tween(400))) { ZenWelcome(Modifier.windowInsetsPadding(bars), ::greeted) }
            AnimatedVisibility(
                shown && !greeting && arrived, Modifier.fillMaxSize(),
                enter = fadeIn(tween(300)) + slideInVertically(tween(420, easing = LinearOutSlowInEasing)) { it / 24 },
                exit = fadeOut(tween(700)) + slideOutVertically(tween(900, easing = FastOutSlowInEasing)) { it / 24 },
            ) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(bars)) {
                    CircleButton(Ic.Close, "Leave Zen", { vm.zen.close() }, Modifier.align(Alignment.TopStart).padding(12.dp), size = 48.dp, container = c.chip, content = Color.White)
                    CompositionLocalProvider(LocalAppLayer provides behind) {
                        Column(
                            Modifier.align(Alignment.BottomCenter).padding(12.dp).widthIn(max = 560.dp).fillMaxWidth()
                                .frosted(Shapes.card, Color(0xFF15151A), blur = 30.dp, lift = -0.18f)
                                .pointerInput(Unit) { detectTapGestures { } } // a miss between two buttons doesn't put the panel away
                                .padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    AnimatedContent(name, transitionSpec = { fadeIn(tween(400, 100)) togetherWith fadeOut(tween(200)) }, label = "mood") { Text(it, style = T.h2, color = c.text, maxLines = 1) }
                                    Text(
                                        when { making -> "Getting the sound ready"; !zen.going -> "Paused"; left > 0 -> "Fades out in $left min"; s.zenMix.isEmpty() -> "Silent"; else -> heard(s.zenMix) },
                                        style = T.small, color = c.muted, maxLines = 1,
                                    )
                                }
                                CircleButton(if (zen.going) Ic.Pause else Ic.Play, if (zen.going) "Pause" else "Play", { vm.zen.toggle() }, size = 56.dp, container = Color.White, content = Color.Black)
                            }
                            AnimatedContent(tab, transitionSpec = { fadeIn(tween(260, 80)) togetherWith fadeOut(tween(120)) }, label = "zenTab") { at ->
                                when (at) {
                                    0 -> ZenPlaces(gif, s.zenMood, if (tall < 480.dp) 0.95f else 0.76f, { vm.updateSettings { it.copy(look = it.look.copy(zenGif = true)) } }, ::mood)
                                    1 -> Column(Modifier.heightIn(max = tall * 0.38f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                                        val drag = rememberDrag { v -> vm.updateSettings { it.copy(zenVolume = v) } }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Icon(Ic.VolumeLow, null, tint = Color.White)
                                            Box(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Volume" }) {
                                                KairosSlider(
                                                    drag.at ?: s.zenVolume, { drag.at = it }, onValueChangeFinished = drag::end,
                                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = c.chip),
                                                )
                                            }
                                        }
                                        Mixer(s.zenMix, music = true) { id, v -> vm.updateSettings { it.copy(zenMix = it.zenMix.with(id, v)) } }
                                    }
                                    2 -> Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(Breath.entries.getOrNull(breath)?.hint ?: "Follow a ring of light. Stop if you feel dizzy", style = T.small, color = c.muted)
                                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Pill("Off", { breath = -1 }, selected = breath < 0)
                                            // The panel makes room for the ring.
                                            Breath.entries.forEach { b -> Pill(b.label, { breath = b.ordinal; vm.zen.play(); shown = false }, selected = breath == b.ordinal) }
                                        }
                                    }
                                    else -> Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Fade the sound out after", style = T.small, color = c.muted)
                                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(0, 15, 30, 60).forEach { m -> Pill(if (m == 0) "Never" else "$m min", { vm.zen.setTimer(m) }, selected = zen.minutes == m) }
                                        }
                                    }
                                }
                            }
                            Segmented(listOf("Places", "Sounds", "Breathe", "Timer"), tab, { tab = it }, Modifier.padding(horizontal = 18.dp))
                        }
                    }
                }
            }
        }
    }
}

private const val ENTER_MS = 3_000

/** A round opening in the middle: [open] 0 is shut, 1 shows the corners too. */
private class Iris(private val open: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = hypot(size.width, size.height) / 2f * open
        return Outline.Rounded(RoundRect(size.width / 2f - r, size.height / 2f - r, size.width / 2f + r, size.height / 2f + r, CornerRadius(r)))
    }
}

/** The light the place opens out of: the lotus and its rings, and the edge of the opening. */
@Composable
private fun ZenDoor(enter: Animatable<Float, *>) {
    fun part(from: Float, to: Float) = ((enter.value - from) / (to - from)).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxSize().drawBehind {
            val seen = part(0f, 0.18f) * (1f - part(0.62f, 0.8f))
            if (seen <= 0f) return@drawBehind
            val breath = FastOutSlowInEasing.transform(part(0.02f, 0.32f))
            val out = FastOutSlowInEasing.transform(part(0.3f, 0.88f)) * hypot(size.width, size.height) / 2f
            val r = (34f + 26f * breath).dp.toPx() + out
            val glow = r * 1.5f
            drawCircle(Brush.radialGradient(0.45f to Color.Transparent, 0.66f to Color.White.copy(alpha = 0.22f * seen), 1f to Color.Transparent, center = center, radius = glow), glow)
            for (k in 0..2) drawCircle(Color.White.copy(alpha = (0.5f - 0.15f * k) * seen), r * (1f + 0.22f * k * breath), style = Stroke((1.6f - 0.4f * k).dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Ic.Zen, null, Modifier.size(40.dp).graphicsLayer {
            val inn = LinearOutSlowInEasing.transform(part(0f, 0.2f)); val gone = part(0.3f, 0.46f)
            alpha = inn * (1f - gone); scaleX = 0.7f + 0.3f * inn + 0.5f * gone; scaleY = scaleX
        }, tint = Color.White)
    }
}

/** The places as pictures in a row that opens with the chosen one in view; first the GIF of one's own. */
@Composable
private fun ZenPlaces(gif: Boolean, chosen: String, shape: Float, onGif: () -> Unit, onMood: (String) -> Unit) {
    val at = if (gif) 0 else ZEN_MOODS.indexOf(chosen).coerceAtLeast(0) // the tile before it, as the first one is the GIF's
    val strip = rememberLazyListState(at)
    LaunchedEffect(at) { strip.animateScrollToItem(at) }
    LazyRow(Modifier.fillMaxWidth().selectableGroup(), strip, contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item { GifTile(SceneId.OWN_ZEN, gif, Modifier.width(92.dp), shape = shape, onPick = onGif) }
        items(ZEN_MOODS) { name -> PictureTile(name, moodScene(name), !gif && name == chosen, Modifier.width(92.dp), own = true, shape = shape) { onMood(name) } }
    }
}

/** The first time in Zen: what it is, in a few words, and a circle to breathe with. */
@Composable
private fun ZenWelcome(modifier: Modifier, onDone: () -> Unit) {
    val still = rememberReducedMotion()
    val breath = remember { Animatable(0f) }
    LaunchedEffect(still) { while (!still) { breath.animateTo(1f, tween(4000, easing = FastOutSlowInEasing)); breath.animateTo(0f, tween(5000, easing = FastOutSlowInEasing)) } }
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp)) {
        Column(
            Modifier.align(Alignment.BottomCenter).widthIn(max = 420.dp).heightIn(max = maxHeight * 0.68f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(112.dp).drawBehind {
                    val r = size.minDimension / 2
                    for (k in 0..2) drawCircle(Color.White.copy(alpha = 0.16f - 0.04f * k), r * (0.5f + breath.value * (0.18f + 0.16f * k)))
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Zen, null, Modifier.size(36.dp), tint = Color.White) }
            Text("Do nothing, beautifully", style = T.h1, color = Color.White, textAlign = TextAlign.Center)
            Text(
                "Your music rests. Here is a place to look at and something soft to hear. Swipe for the next place, mix the sounds your way, breathe with a ring of light, or let it all fade while you fall asleep.",
                style = T.body, color = Color.White.copy(alpha = 0.86f), textAlign = TextAlign.Center,
            )
            Pill("Breathe in", onDone, accent = true, big = true)
        }
    }
}
