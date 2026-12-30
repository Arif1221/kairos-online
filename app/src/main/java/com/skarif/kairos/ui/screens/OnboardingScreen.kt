package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.LocalPlayerColors
import com.skarif.kairos.ui.scenes.ownColour
import com.skarif.kairos.ui.scenes.Scene
import com.skarif.kairos.ui.components.DarkTop
import com.skarif.kairos.data.SceneId
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.selection.selectableGroup
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import android.content.Intent
import android.net.Uri
import com.skarif.kairos.data.AppFont
import com.skarif.kairos.data.PlayerLayout
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.theme.fontFamilyFor
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.ThemeMode
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.ScanState
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skarif.kairos.data.LookPreset
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.MadeBy
import com.skarif.kairos.ui.components.KairosLogo

import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.ui.components.drawPreview
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.Crossfade
import kotlin.math.cos
import kotlin.math.sin

val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

private const val STEPS = 3

/**
 * First run, in as few words as it takes. Everything finer is left to Settings.
 * 1. A few claims, each over a scene of the app's own, turning by themselves; the way in is always there.
 * 2. Pick a look: applied live, so the rest is already in it.
 * 3. The songs on this phone: the permission, or just stream.
 * Then the scan, counting up, and into the library.
 */
@Composable
fun OnboardingScreen(vm: MainViewModel, onDone: () -> Unit) {
    val c = P.colors
    val context = LocalContext.current
    val scan by vm.scan.collectAsStateWithLifecycle()
    var denied by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    // Only a scan asked for here: the app also scans by itself when it opens, and that one skipped the look and the songs.
    var asked by rememberSaveable { mutableStateOf(false) }
    // Audio access is asked on its own (notifications are not asked here at all).
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted || hasAudioPermission(context)) {
            denied = false
            asked = true
            vm.scanNow()
        } else {
            denied = true
        }
    }
    // Granting in Settings then coming back: re-check on resume, so no second tap is needed.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME && step == STEPS - 1 && denied && hasAudioPermission(context)) {
                denied = false
                asked = true
                vm.scanNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // The app's settings, for when the system dialog won't come back.
    // Typed () -> Unit: runCatching returns a Result, which Pill's onClick would reject as a bare value.
    val openAppSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    // After two refusals Android stops showing the system dialog, so "Try again" would do nothing.
    val activity = context as? Activity
    val dialogExhausted = denied && activity?.shouldShowRequestPermissionRationale(audioPermission) == false
    val scanning = asked && scan != ScanState.Idle
    // Leaving without asking: the system prompt is not fired, so the one ask is not spent.
    val finish = { vm.updateSettings { it.copy(onboarded = true, look = it.look.copy(news = com.skarif.kairos.data.NEWS)) }; onDone() }
    BackHandler(enabled = step > 0 && !scanning) { step-- }

    // The clock and battery are over a night picture first, and over the page after that.
    DisposableEffect(step) { DarkTop.on = step == 0; onDispose { DarkTop.on = false } }

    Crossfade(step == 0, animationSpec = tween(500), label = "claims") { claims -> if (claims) Claims(vm.onlineName) { step++ } else ScreenBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            // Progress dots and Skip (to the music step: the choices can wait, the permission can't).
            // Skip stays up while a scan runs, so the scan can finish in the background.
            run {
                val shownStep = if (scanning) STEPS - 1 else step
                val showSkip = step < STEPS - 1 || (scanning && scan !is ScanState.Done)
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    StepProgress(shownStep, Modifier.weight(1f).then(if (showSkip) Modifier.androidxSemantics("Step ${shownStep + 1} of $STEPS") else Modifier))
                    if (showSkip) Text(
                        // Skip is real: it leaves setup without asking for anything.
                        "Skip", style = T.label, color = c.muted,
                        modifier = Modifier.clip(Shapes.small)
                            .clickable(role = Role.Button, onClickLabel = "Skip setup") { finish() }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    )
                }
            }

            AnimatedContent(
                if (scanning) STEPS else step,
                Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(Motion.sheet()) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(Motion.sheet()) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(150)))
                },
                label = "onboarding",
            ) { page ->
                when (page) {
                    0, 1 -> StyleStep(vm)
                    2 -> MusicStep(denied, vm.onlineName)
                    else -> ScanStep(scan)
                }
            }

            // The one main button, always in the same place.
            when {
                scanning && scan is ScanState.Done -> Pill("Open my library", { finish() }, accent = true, big = true, modifier = Modifier.fillMaxWidth())
                scanning -> Spacer(Modifier.height(56.dp))
                // Step 2: a visible way back as well as the back gesture.
                step < STEPS - 1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleButton(Ic.Back, "Back", { step-- }, size = 56.dp)
                    Pill("This one", { step++ }, accent = true, big = true, modifier = Modifier.weight(1f))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (dialogExhausted) {
                        // The system dialog won't come back: the only way in is the app's settings.
                        Pill("Open Android settings", openAppSettings, accent = true, big = true, icon = Ic.Settings, modifier = Modifier.fillMaxWidth())
                    } else {
                        Pill(if (denied) "Try again" else "Add my songs", {
                            request.launch(audioPermission)
                        }, accent = true, big = true, icon = Ic.Music, modifier = Modifier.fillMaxWidth())
                        // Refused (or "don't ask again"): the system dialog may not come back, so go to the app's settings.
                        if (denied) Pill("Open Android settings", openAppSettings, big = true, icon = Ic.Settings, modifier = Modifier.fillMaxWidth())
                    }
                    // Never a dead end: a way home that does not ask for anything. Library can ask again later.
                    val online = vm.onlineName
                    Pill(
                        when {
                            online != null -> "Just stream"
                            denied -> "Continue without local music"
                            else -> "Not now"
                        },
                        { finish() }, big = true, icon = if (online != null) Ic.Discover else null, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    } }
}

private fun Modifier.androidxSemantics(label: String): Modifier =
    this.then(Modifier.semantics { contentDescription = label })

/** True when the phone's "remove animations" setting is on: the endless loops below then stay still. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Each part of a step rises in after the one before: [k] is its place in the order. */
@Composable
private fun rememberEntrance(): Animatable<Float, *> {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
    return enter
}

private fun Modifier.rise(enter: Animatable<Float, *>, k: Int): Modifier = graphicsLayer {
    // The delay is capped so even the last item of a long step ends fully visible (it used to stop at ~70 %).
    val t = ((enter.value - minOf(k * 0.12f, 0.45f)) / 0.55f).coerceIn(0f, 1f)
    alpha = t
    translationY = (1f - t) * 24.dp.toPx()
}

/** The progress marker in the template's own style: Kairos dots, Midnight thin lines. */
@Composable
private fun StepProgress(shown: Int, modifier: Modifier) {
    val c = P.colors
    when (P.style.template) {
        AppTemplate.MIDNIGHT -> Row(modifier.padding(end = 24.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(STEPS) { i ->
                val col by animateColorAsState(if (i <= shown) Color.White else Color.White.copy(alpha = 0.18f), tween(250), label = "lineC")
                Box(Modifier.weight(1f).height(2.dp).clip(CircleShape).background(col))
            }
        }
        else -> Box(modifier, contentAlignment = Alignment.CenterStart) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(STEPS) { i ->
                    val w by animateDpAsState(if (i == shown) 26.dp else 8.dp, Motion.spatial(), label = "dot")
                    val col by animateColorAsState(if (i <= shown) c.accent else c.line, tween(250), label = "dotC")
                    Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(col))
                }
            }
        }
    }
}

private class Claim(val scene: SceneId, val plain: String, val strong: String, val text: String)

private fun claims(online: String?) = listOfNotNull(
    Claim(SceneId.AURORA, "Every song.\n", "Zero ads.", (if (online != null) "All of $online, and the songs on your phone." else "Every song on your phone.") + " No account. No tracking. No catch."),
    if (online != null) Claim(SceneId.GRAMOPHONE, "Your next favourite\n", "finds you.", "A row of records picked from what you play. Each says which song of yours it goes with.") else null,
    Claim(SceneId.LANTERNS, "Lyrics that\n", "sing along.", "Word by word, across the whole screen, over pictures that move with the music."),
    Claim(SceneId.SILK, "Every cover\n", "repaints it all.", "The whole app dresses in each album's colours, on moving silk, smoke or northern lights."),
    Claim(SceneId.GROVE, "Even silence\n", "sounds better.", "Zen: 22 places to rest in, with real rain, birds, waves or a soft piano."),
)

/** What Kairos is proud of, one claim at a time, told like a story: it turns by itself, and at a tap or a swipe. */
@Composable
private fun Claims(online: String?, onNext: () -> Unit) {
    val all = remember(online) { claims(online) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val told = remember { Animatable(0f) }
    val context = LocalContext.current
    // Not by itself for someone who has it read out, or wants no motion.
    val still = rememberReducedMotion() || remember { context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)?.isTouchExplorationEnabled == true }
    LaunchedEffect(at, still) {
        if (still) { told.snapTo(1f); return@LaunchedEffect }
        told.snapTo(0f)
        told.animateTo(1f, tween(5200, easing = LinearEasing))
        if (at < all.lastIndex) at++
    }
    fun go(by: Int) { at = (at + by).coerceIn(all.indices) }
    CompositionLocalProvider(LocalPlayerColors provides nightColors(), com.skarif.kairos.ui.theme.LocalTopLayer provides null) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).swipes(::go)) {
            val short = maxHeight < 600.dp
            Crossfade(all[at].scene, Modifier.fillMaxSize(), tween(900), label = "claimScene") { id ->
                Scene(id, playing = false, speed = 1f, Modifier.fillMaxSize(), idle = !still, colour = ownColour(id))
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.2f to Color.Transparent, 0.4f to Color.Transparent, 0.75f to Color.Black.copy(alpha = 0.7f), 1f to Color.Black.copy(alpha = 0.85f))))
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Back") { go(-1) }.androidxSemantics("Previous"))
                Box(Modifier.weight(2f).fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "On") { go(1) }.androidxSemantics("Next"))
            }
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    all.indices.forEach { i ->
                        Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)).drawBehind {
                            drawRect(Color.White, size = Size(size.width * (if (i < at) 1f else if (i == at) told.value else 0f), size.height))
                        })
                    }
                }
                Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KairosLogo(32.dp)
                    Text("Kairos Music", style = T.title, color = Color.White)
                }
                Spacer(Modifier.weight(1f))
                AnimatedContent(at, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) }, contentAlignment = Alignment.BottomStart, label = "claim") { i ->
                    val enter = rememberEntrance()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val size = if (short) 36.sp else 50.sp
                        Text(
                            mixedHeadline(all[i].plain to false, all[i].strong to true), Modifier.rise(enter, 0),
                            style = T.h1.copy(fontSize = size, lineHeight = size * 1.06f), color = Color.White,
                        )
                        Text(all[i].text, Modifier.rise(enter, 2), style = T.body.copy(fontSize = 16.sp, lineHeight = 23.sp), color = Color.White.copy(alpha = 0.86f))
                    }
                }
                Pill("Let me in", onNext, Modifier.fillMaxWidth().padding(top = 24.dp), accent = true, big = true)
                MadeBy(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
            }
        }
    }
}

/** Pick the whole look: a big live preview, a line about it, and the names to choose from. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun StyleStep(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val enter = rememberEntrance()
    val sel = s.look.template
    val all = AppTemplate.entries
    fun pick(t: AppTemplate) { if (t != sel) vm.updateSettings { t.applyTo(it) } }
    val turn by androidx.compose.runtime.rememberUpdatedState { by: Int -> pick(all[(sel.ordinal + by).mod(all.size)]) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = room),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(mixedHeadline("Now make it " to false, "yours" to true), Modifier.rise(enter, 0), style = T.h1, color = c.text, textAlign = TextAlign.Center)
            // The chosen one, big, in its own colours; a swipe shows the next.
            val tall = (room * 0.5f).coerceIn(200.dp, 380.dp)
            Box(Modifier.fillMaxWidth().rise(enter, 1).swipes { turn(it) }, contentAlignment = Alignment.Center) {
                Crossfade(sel, animationSpec = tween(300), label = "stylePreview") { t ->
                    Canvas(Modifier.width(tall * 0.6f).height(tall).clip(RoundedCornerShapeOf(28.dp))) {
                        val k = size.width / 132.dp.toPx()
                        scale(k, k, pivot = Offset.Zero) { drawPreview(t, c.fixed.accent, size.width / k, size.height / k) }
                    }
                }
            }
            Text(
                when (sel) {
                    AppTemplate.KAIROS -> "Warm, bold, coloured by every album."
                    AppTemplate.LIME -> "Near-black, with one loud lime."
                    AppTemplate.MIDNIGHT -> "Black, calm, a cover in a ring of light."
                    AppTemplate.MONO -> "Ink on paper. Nothing extra."
                    AppTemplate.STAGE -> "Huge type, pictures edge to edge."
                },
                Modifier.rise(enter, 2), style = T.body, color = c.muted, textAlign = TextAlign.Center,
            )
            androidx.compose.foundation.layout.FlowRow(
                Modifier.rise(enter, 3).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { all.forEach { t -> Pill(t.label, { pick(t) }, selected = t == sel) } }
            // Midnight and Lime are always dark. The room stays, or the page jumps from look to look.
            Box(Modifier.rise(enter, 4).widthIn(max = 320.dp).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                if (sel.dark == null) Segmented(listOf("Light", "Dark", "Auto"), s.themeMode.ordinal, { i -> vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) } })
            }
        }
    }
}

private fun RoundedCornerShapeOf(r: androidx.compose.ui.unit.Dp) = androidx.compose.foundation.shape.RoundedCornerShape(r)

@Composable
private fun MusicStep(denied: Boolean, online: String?) {
    val c = P.colors
    val enter = rememberEntrance()
    val scroll = rememberScrollState()
    // The denied card is the last child: scroll it into view when it appears, so the
    // explanation isn't missed on a short screen.
    LaunchedEffect(denied) {
        if (denied) {
            withFrameNanos { } // let the card lay out, so maxValue covers it
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(10.dp))
        // Your songs, gathering: three discs fanned out.
        // Midnight's covers are round, as in its player.
        val discShape = if (P.style.template == AppTemplate.MIDNIGHT) CircleShape else Shapes.card
        Box(Modifier.fillMaxWidth().height(170.dp).rise(enter, 0), contentAlignment = Alignment.Center) {
            listOf(-1, 1, 0).forEach { k ->
                Box(
                    Modifier.size(120.dp).graphicsLayer {
                        translationX = k * 58.dp.toPx(); rotationZ = k * 10f
                        shadowElevation = 10.dp.toPx(); shape = discShape
                    }.clip(discShape).background(
                        Brush.linearGradient(listOf(c.accent, lerp(c.accent, if (k == 0) Color.White else Color.Black, 0.35f))),
                    ),
                    contentAlignment = Alignment.Center,
                ) { if (k == 0) Icon(Ic.Music, null, tint = c.onAccent, modifier = Modifier.size(40.dp)) }
            }
        }
        Text(mixedHeadline("Got songs on " to false, "this phone?" to true), Modifier.rise(enter, 1), style = T.h1, color = c.text)
        Text(
            "Kairos plays them too, offline, and never uploads a thing." + if (online != null) " Or skip this and stream." else "",
            Modifier.rise(enter, 2), style = T.body, color = c.muted,
        )
        if (denied) OnTop { Row(
            Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Ic.Info, null, tint = c.accent, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Access was not allowed", style = T.title, color = c.text)
                Text("Allow Kairos to access music in Android Settings > Permissions, then come back.", style = T.small, color = c.muted)
            }
        } }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ScanStep(scan: ScanState) {
    val c = P.colors
    val found = (scan as? ScanState.Done)?.songs ?: 0
    val template = P.style.template
    // Count up to the number found, quickly, so it lands while you watch.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(found) { if (found > 0) shown.animateTo(found.toFloat(), tween(1200, easing = FastOutSlowInEasing)) else shown.snapTo(0f) }
    // While reading, a slow breathing ring around the number.
    val pulse = remember { Animatable(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(scan is ScanState.Done, still) {
        if (scan is ScanState.Done || still) { pulse.animateTo(0f, tween(300)); return@LaunchedEffect }
        while (true) { pulse.animateTo(1f, tween(900, easing = LinearEasing)); pulse.snapTo(0f) }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val room = maxHeight
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.fillMaxWidth().height((room * 0.4f).coerceIn(150.dp, 240.dp)).drawBehind {
                val r = size.minDimension / 2.4f
                val p = pulse.value
                val ink = if (template == AppTemplate.KAIROS) c.fixed.accent else c.fixed.text
                if (p > 0f) drawCircle(ink.copy(alpha = 0.35f * (1f - p)), r * (0.8f + 0.5f * p), center, style = Stroke(2.dp.toPx()))
                when (template) {
                    AppTemplate.MIDNIGHT -> {
                        drawCircle(Brush.radialGradient(listOf(c.fixed.accent.copy(alpha = 0.35f), Color.Transparent), center, r), r, center)
                        drawCircle(Color.White.copy(alpha = 0.5f), r * 0.8f, center, style = Stroke(1.5.dp.toPx()))
                    }
                    else -> drawCircle(c.fixed.accent, r * 0.8f, center)
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (scan is ScanState.Done) "%,d".format(shown.value.toInt()) else "…",
                style = T.big.copy(fontSize = 54.sp, lineHeight = 56.sp), color = if (template == AppTemplate.KAIROS) c.onAccent else c.text,
            )
        }
        Text(
            if (scan is ScanState.Done) mixedHeadline("Your " to false, "library" to true, " is ready" to false)
            else mixedHeadline("Finding " to false, "your" to true, " songs" to false),
            style = T.h1, color = c.text,
        )
        Text(
            if (scan is ScanState.Done && found == 0) "No songs found yet. Add your music folders any time in Library."
            else if (scan is ScanState.Done) "${if (found == 1) "1 song" else "$found songs"} found. Lyrics are read when you open a song."
            else "Reading your music folders. This takes a few seconds.",
            style = T.body, color = c.muted,
        )
    }
    }
}
