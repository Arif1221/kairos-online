package com.skarif.kairos.ui.screens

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.MadeBy
import com.skarif.kairos.ui.components.KairosLogo
import com.skarif.kairos.ui.components.PlayerControls
import com.skarif.kairos.ui.components.SeekPreview

import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.ui.components.liquidGlass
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

private const val STEPS = 4
private val STEP_NAMES = listOf("Welcome", "Your style", "Make it yours", "Your music")

private val ONBOARD_SWATCHES = listOf(
    0xFFBD3657.toInt() to "Raspberry", 0xFF288278.toInt() to "Teal", 0xFF5B85B4.toInt() to "Blue",
    0xFFEF75AD.toInt() to "Pink", 0xFFF8C630.toInt() to "Yellow", 0xFF7C5CE0.toInt() to "Violet",
    0xFFF07C2E.toInt() to "Orange", 0xFF3FA46A.toInt() to "Green", 0xFF2CB5C8.toInt() to "Cyan",
)

/**
 * First run: four short steps you can go back through, then finding your songs.
 * 1. Welcome: the template's own hero (Kairos a turning record, Meadow a floating glass disc, Midnight
 *    an orbit), the headline and three things Kairos does.
 * 2. Your style: Kairos, Meadow or Midnight, shown big and applied live, so the rest of setup is
 *    already in the chosen look.
 * 3. Make it yours: colours, font, player layout and the online lyrics opt-in, only what fits the
 *    chosen template.
 * 4. Your music: what the permission is for, then the permission (or Android's settings if refused).
 * Then the scan, counting up, and into the library.
 */
@Composable
fun OnboardingScreen(vm: MainViewModel, onDone: () -> Unit) {
    val c = P.colors
    val context = LocalContext.current
    val scan by vm.scan.collectAsStateWithLifecycle()
    var denied by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    // Audio access is asked on its own (notifications are not asked here at all).
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted || hasAudioPermission(context)) {
            denied = false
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
    val scanning = scan != ScanState.Idle
    // Leaving without asking: the system prompt is not fired, so the one ask is not spent.
    val finish = { vm.updateSettings { it.copy(onboarded = true) }; onDone() }
    BackHandler(enabled = step > 0 && !scanning) { step-- }

    ScreenBackground {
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
                    ) else Text(STEP_NAMES.getOrElse(shownStep) { "" }, style = T.smallStrong, color = c.muted)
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
                    0 -> WelcomeStep(vm.onlineName)
                    1 -> StyleStep(vm)
                    2 -> ChoicesStep(vm)
                    3 -> MusicStep(denied, vm.onlineName)
                    else -> ScanStep(scan)
                }
            }

            // The one main button, always in the same place.
            when {
                scanning && scan is ScanState.Done -> Pill("Open my library", { finish() }, accent = true, big = true, modifier = Modifier.fillMaxWidth())
                scanning -> Spacer(Modifier.height(56.dp))
                step == 0 -> Pill("Get started", { step++ }, accent = true, big = true, modifier = Modifier.fillMaxWidth())
                // Steps 2 and 3: a visible way back as well as the back gesture.
                step < STEPS - 1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleButton(Ic.Back, "Back", { step-- }, size = 56.dp)
                    Pill("Continue", { step++ }, accent = true, big = true, modifier = Modifier.weight(1f))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (dialogExhausted) {
                        // The system dialog won't come back: the only way in is the app's settings.
                        Pill("Open Android settings", openAppSettings, accent = true, big = true, icon = Ic.Settings, modifier = Modifier.fillMaxWidth())
                    } else {
                        Pill(if (denied) "Try again" else "Allow access to music", {
                            request.launch(audioPermission)
                        }, accent = true, big = true, icon = Ic.Music, modifier = Modifier.fillMaxWidth())
                        // Refused (or "don't ask again"): the system dialog may not come back, so go to the app's settings.
                        if (denied) Pill("Open Android settings", openAppSettings, big = true, icon = Ic.Settings, modifier = Modifier.fillMaxWidth())
                    }
                    // Never a dead end: a way home that does not ask for anything. Library can ask again later.
                    val online = vm.onlineName
                    Pill(
                        when {
                            online != null -> "Just stream from $online"
                            denied -> "Continue without local music"
                            else -> "Not now"
                        },
                        { finish() }, big = true, icon = if (online != null) Ic.Discover else null, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun Modifier.androidxSemantics(label: String): Modifier =
    this.then(Modifier.semantics { contentDescription = label })

/** True when the phone's "remove animations" setting is on: the endless loops below then stay still. */
@Composable
private fun rememberReducedMotion(): Boolean {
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

/** The progress marker in the template's own style: Kairos dots, Meadow dots on glass, Midnight thin lines. */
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
            val meadow = P.style.template == AppTemplate.MEADOW
            Row(
                (if (meadow) Modifier.liquidGlass(CircleShape).padding(horizontal = 12.dp, vertical = 9.dp) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(STEPS) { i ->
                    val w by animateDpAsState(if (i == shown) 26.dp else 8.dp, Motion.spatial(), label = "dot")
                    val on = if (meadow) c.text else c.accent
                    val col by animateColorAsState(if (i <= shown) on else c.line, tween(250), label = "dotC")
                    Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(col))
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(online: String?) {
    val c = P.colors
    val enter = rememberEntrance()
    val template = P.style.template
    // Scrolls when the room runs out (short screen, big font); otherwise the content is centred.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        val hero = (room * 0.34f).coerceIn(120.dp, 240.dp)
        val centred = template == AppTemplate.MIDNIGHT
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            val heroMod = Modifier.align(Alignment.CenterHorizontally).size(hero).rise(enter, 0)
            when (template) {
                AppTemplate.MEADOW -> GlassHero(heroMod)
                AppTemplate.MIDNIGHT -> OrbitHero(heroMod)
                // Mono: a flat square paper tile with the mark, like its reference's cover.
                AppTemplate.MONO -> Box(heroMod.clip(Shapes.tiny).background(c.chip), contentAlignment = Alignment.Center) {
                    com.skarif.kairos.ui.components.KairosLogo(hero * 0.5f)
                }
                else -> SpinningRecord(heroMod)
            }
            Text(
                mixedHeadline("Welcome to\nKairos " to false, "Music" to true), Modifier.rise(enter, 1),
                style = T.h1.copy(fontSize = 44.sp, lineHeight = 48.sp, textAlign = if (centred) TextAlign.Center else TextAlign.Start),
                color = c.text,
            )
            Text(
                if (online != null) "Your music and all of $online, played beautifully. No account, no ads, no tracking."
                else "Your music, on your phone, played beautifully. No account, no ads, no tracking.",
                Modifier.rise(enter, 2),
                style = T.body.copy(fontSize = 16.sp, lineHeight = 23.sp, textAlign = if (centred) TextAlign.Center else TextAlign.Start),
                color = c.muted,
            )
            // What it does, in three lines rather than a page of tiles.
            Column(Modifier.fillMaxWidth().rise(enter, 3).cardSurface(Radius.card, c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Highlight(
                    if (online != null) Ic.Discover else Ic.Music,
                    if (online != null) "Stream, watch and download from $online, or bring a Spotify playlist over"
                    else "MP3, FLAC, Opus and more, by album, artist, genre and folder",
                )
                Highlight(Ic.Lyrics, "Synced lyrics that light up word by word, shared as cards")
                Highlight(Ic.Radio, "Daily mixes, song radio and Smart Shuffle from what you play")
            }
            MadeBy(Modifier.rise(enter, 4))
        }
    }
}

@Composable
private fun Highlight(icon: ImageVector, text: String) {
    val c = P.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconChip(icon, 32.dp)
        Text(text, style = T.small, color = c.text)
    }
}

/** A small icon in the template's chip: Kairos filled accent, Meadow glass, Midnight an outline. */
@Composable
private fun IconChip(icon: ImageVector, size: androidx.compose.ui.unit.Dp) {
    val c = P.colors
    when (P.style.template) {
        AppTemplate.MEADOW -> Box(Modifier.size(size).liquidGlass(CircleShape, Color.White.copy(alpha = 0.30f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.text, modifier = Modifier.size(size * 0.5f))
        }
        AppTemplate.MIDNIGHT -> Box(Modifier.size(size).clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.text, modifier = Modifier.size(size * 0.5f))
        }
        else -> Box(Modifier.size(size).clip(Shapes.art).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** Meadow's hero: the logo in a round pane of liquid glass, floating gently over a pool of colour. */
@Composable
private fun GlassHero(modifier: Modifier) {
    val c = P.colors
    val t = rememberClock()
    BoxWithConstraints(
        modifier.drawBehind {
            val r = size.minDimension / 2
            val drift = Offset(cos(t * 0.6f) * r * 0.18f, sin(t * 0.8f) * r * 0.14f)
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.55f), Color.Transparent), center + drift, r * 1.1f), r * 1.1f, center + drift)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent), center - drift, r * 0.8f), r * 0.8f, center - drift)
        },
        contentAlignment = Alignment.Center,
    ) {
        val side = minOf(maxWidth, maxHeight) * 0.78f
        Box(
            Modifier.size(side).graphicsLayer { translationY = sin(t * 1.1f) * 6.dp.toPx() }
                .liquidGlass(CircleShape, Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) { KairosLogo(side * 0.62f) }
    }
}

/** Midnight's hero: the logo as a round cover inside a thin ring, a point of light circling it. */
@Composable
private fun OrbitHero(modifier: Modifier) {
    val c = P.colors
    val t = rememberClock()
    BoxWithConstraints(
        modifier.drawBehind {
            val r = size.minDimension / 2 * 0.94f
            drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.35f), Color.Transparent), center, r * 1.3f), r * 1.3f, center)
            drawCircle(Color.White.copy(alpha = 0.16f), r, center, style = Stroke(1.5.dp.toPx()))
            val sweep = 120f
            val start = (t * 40f) % 360f
            drawArc(
                Brush.sweepGradient(listOf(Color.Transparent, Color.White), center), start, sweep, false,
                topLeft = center - Offset(r, r), size = Size(r * 2, r * 2), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
            )
            val a = Math.toRadians((start + sweep).toDouble())
            drawCircle(Color.White, 5.dp.toPx(), center + Offset((cos(a) * r).toFloat(), (sin(a) * r).toFloat()))
        },
        contentAlignment = Alignment.Center,
    ) {
        KairosLogo(minOf(maxWidth, maxHeight) * 0.66f)
    }
}

/** Seconds since this appeared, ticking every frame (still when animations are off). */
@Composable
private fun rememberClock(): Float {
    var t by remember { mutableStateOf(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) t = (withFrameNanos { it } - start) / 1e9f
    }
    return t
}

/**
 * The welcome's record: a black disc with grooves, a label in the theme's accent, and two light
 * reflections that stay still while it turns (that's what makes it look like it spins).
 * One draw per frame, only while this step is on screen.
 */
@Composable
private fun SpinningRecord(modifier: Modifier) {
    val c = P.colors
    var angle by remember { mutableStateOf(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val t = withFrameNanos { it }
            angle = (angle + (t - last) / 1e9f * 60f) % 360f // a slow, calm turn
            last = t
        }
    }
    BoxWithConstraints(
        modifier.drawBehind {
            val r = size.minDimension / 2
            val ctr = center
            val dp = 1.dp.toPx() // sizes in dp, so the grooves look the same on every screen density
            // A soft halo in the accent colour: the record sits in light, not on a flat page.
            drawCircle(
                Brush.radialGradient(
                    0.55f to c.accent.copy(alpha = 0.30f), 1f to Color.Transparent,
                    center = ctr, radius = r * 1.45f,
                ),
                r * 1.45f, ctr,
            )
            drawCircle(Color.Black.copy(alpha = 0.18f), r, ctr + Offset(0f, 5.dp.toPx()))
            drawCircle(Color(0xFF0C0C0E), r, ctr)
            var g = r * 0.42f
            var k = 0
            while (g < r - dp) {
                drawCircle(Color.White.copy(alpha = if (k % 7 == 0) 0.09f else 0.04f), g, ctr, style = Stroke(dp * 0.5f))
                g += 2.dp.toPx(); k++
            }
            drawCircle(
                Brush.sweepGradient(
                    0f to Color.Transparent, 0.08f to Color.White.copy(alpha = 0.16f), 0.16f to Color.Transparent,
                    0.5f to Color.Transparent, 0.58f to Color.White.copy(alpha = 0.12f), 0.66f to Color.Transparent, 1f to Color.Transparent,
                    center = ctr,
                ),
                r, ctr,
            )
            // The grooves are round, so give the eye something to see turning: a light arc round the label.
            rotate(angle, ctr) {
                drawArc(
                    c.accent.copy(alpha = 0.55f), -30f, 80f, false,
                    topLeft = ctr - Offset(r * 0.40f, r * 0.40f), size = Size(r * 0.80f, r * 0.80f),
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        // The label is the app's own icon, and stays upright while the record turns under it.
        KairosLogo(minOf(maxWidth, maxHeight) * 0.66f)
    }
}

/** Pick the whole look: a big live preview of the chosen template, and the three to choose from. */
@Composable
private fun StyleStep(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val enter = rememberEntrance()
    val sel = s.look.template
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(mixedHeadline("Pick your " to false, "style" to true), Modifier.rise(enter, 0), style = T.h1, color = c.text)
        Text("Each one changes the whole app: colours, buttons, type and the player. Switch any time in Settings.", Modifier.rise(enter, 1), style = T.body, color = c.muted)
        // The chosen one, big, in its own colours.
        Box(Modifier.fillMaxWidth().rise(enter, 2), contentAlignment = Alignment.Center) {
            Crossfade(sel, animationSpec = tween(300), label = "stylePreview") { t ->
                Canvas(Modifier.width(176.dp).height(293.dp).clip(RoundedCornerShapeOf(28.dp))) {
                    val k = size.width / 132.dp.toPx()
                    scale(k, k, pivot = Offset.Zero) { drawPreview(t, c.accent, size.width / k, size.height / k) }
                }
            }
        }
        Column(Modifier.rise(enter, 3), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTemplate.entries.forEach { t ->
                StyleOption(t, t == sel) { if (t != sel) vm.updateSettings { t.applyTo(it) } }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun RoundedCornerShapeOf(r: androidx.compose.ui.unit.Dp) = androidx.compose.foundation.shape.RoundedCornerShape(r)

@Composable
private fun StyleOption(t: AppTemplate, on: Boolean, onClick: () -> Unit) {
    val c = P.colors
    val ring by animateColorAsState(if (on) c.text else Color.Transparent, tween(220), label = "styleRing")
    Row(
        Modifier.fillMaxWidth().cardSurface(Radius.item, c.card)
            .border(2.dp, ring, Shapes.item)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(t.label, style = T.title, color = c.text)
            Text(
                when (t) {
                    AppTemplate.KAIROS -> "Warm and bold, coloured by each album. Light or dark."
                    AppTemplate.MEADOW -> "Bright and airy: the cover fills the page, liquid glass buttons."
                    AppTemplate.MIDNIGHT -> "Black and calm: a round cover in a ring, thin type, a glow."
                    AppTemplate.MONO -> "Black, white and grey: a square cover, a thin line, flat and quiet."
                },
                style = T.small, color = c.muted,
            )
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .then(if (on) Modifier.background(c.text) else Modifier.border(1.5.dp, c.muted, CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Ic.Check, null, tint = c.bg, modifier = Modifier.size(14.dp)) }
    }
}

@Composable
private fun ChoicesStep(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val enter = rememberEntrance()
    val kairos = s.look.template == AppTemplate.KAIROS
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(mixedHeadline("Make it " to false, "yours" to true), Modifier.rise(enter, 0), style = T.h1, color = c.text)
        Text("Everything here changes right away, and can be changed later in Settings.", Modifier.rise(enter, 1), style = T.body, color = c.muted)
        // Colours: theme first, then where the accent comes from, all in one card.
        ChoiceCard(Modifier.rise(enter, 2)) {
            CardTitle(Ic.Palette, "Colours")
            // Meadow is made for light and Midnight for black: only Kairos offers the mode here.
            if (kairos) Segmented(listOf("Light", "Dark", "System"), s.themeMode.ordinal, { i -> vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) } })
            ToggleRow("Colours from the album art", s.colorFromArt, { v -> vm.updateSettings { it.copy(colorFromArt = v) } }, "The whole app takes on each song's colours")
            AnimatedVisibility(
                visible = !s.colorFromArt,
                enter = fadeIn(tween(220)) + expandVertically(Motion.spatial()),
                exit = fadeOut(tween(150)) + shrinkVertically(Motion.spatial()),
            ) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ONBOARD_SWATCHES.forEach { (argb, name) ->
                        val on = s.fixedColor == argb
                        val swatch = Color(argb)
                        // The circle stays 44 dp; the 48 dp box around it is the tap target.
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .selectable(selected = on, role = Role.RadioButton) { vm.updateSettings { it.copy(fixedColor = argb) } }
                                .semantics { contentDescription = "Use $name everywhere" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .border(3.dp, if (on) c.text else Color.Transparent, CircleShape).padding(5.dp)
                                    .clip(CircleShape).background(swatch),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (on) Icon(Ic.Check, null, tint = if (swatch.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            if (kairos) ToggleRow("Pure black in dark mode", s.pureBlack, { v -> vm.updateSettings { it.copy(pureBlack = v) } }, "Saves battery on AMOLED screens")
        }
        // The player: a live preview, then the two choices that shape it.
        ChoiceCard(Modifier.rise(enter, 3)) {
            CardTitle(Ic.Wave, "Player")
            Column(
                Modifier.fillMaxWidth().clip(Shapes.item).background(c.bg.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeekPreview(
                    s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = 64.dp,
                    knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync,
                )
                PlayerControls(s.look.controls, true, {}, {}, {}, scale = 0.72f)
            }
            // Seek bar presets belong to Kairos; the other templates bring their own.
            if (kairos) {
                Text("Look", style = T.smallStrong, color = c.muted)
                Segmented(
                    LookPreset.entries.map { it.label }, LookPreset.entries.indexOfFirst { it.matches(s) },
                    { i -> vm.updateSettings { LookPreset.entries[i].applyTo(it) } },
                )
            }
            Text("Layout", style = T.smallStrong, color = c.muted)
            Segmented(
                PlayerLayout.entries.map { it.label }, s.look.layout.ordinal,
                { i -> vm.updateSettings { it.copy(look = it.look.copy(layout = PlayerLayout.entries[i])) } },
            )
            Text(
                when (s.look.layout) {
                    PlayerLayout.CARD -> "The cover floats as a rounded square, with the album under the title."
                    PlayerLayout.CLASSIC -> "The cover fills the top of the player, with the album over it."
                    PlayerLayout.ORBIT -> "A round cover in a glass ring that shows the progress; drag the ring to seek."
                    PlayerLayout.PHOTO -> "The cover fills the screen, with everything over it on glass."
                },
                style = T.small, color = c.muted,
            )
        }
        ChoiceCard(Modifier.rise(enter, 4)) {
            CardTitle(Ic.Edit, "Font")
            // Each name is set in its own typeface, so picking one is picking what you see.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFont.entries.filter { it != AppFont.CUSTOM }.forEach { f ->
                    FontChip(f, s.look.font == f) { vm.updateSettings { it.copy(look = it.look.copy(font = f)) } }
                }
            }
        }
        ChoiceCard(Modifier.rise(enter, 5)) {
            CardTitle(Ic.Lyrics, "Lyrics")
            ToggleRow(
                "Fetch lyrics online", s.fetchLyricsOnline, { v -> vm.updateSettings { it.copy(fetchLyricsOnline = v) } },
                "When a song has none, look them up, word-by-word sources first (change them in Settings). Only the title, artist, album and length are sent." +
                    if (vm.onlineName == null) " Off means Kairos never goes online." else " Streamed songs always get lyrics from there.",
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** A choice card's title: a small accent icon and the name. */
@Composable
private fun CardTitle(icon: ImageVector, title: String) {
    val c = P.colors
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (P.style.template == AppTemplate.KAIROS) Box(Modifier.size(30.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(16.dp))
        } else IconChip(icon, 30.dp)
        Text(title, style = T.title, color = c.text)
    }
}

@Composable
private fun FontChip(font: AppFont, selected: Boolean, onClick: () -> Unit) {
    val c = P.colors
    Text(
        font.label, style = T.label.copy(fontFamily = fontFamilyFor(font)), maxLines = 1,
        color = if (selected) c.inkFg else c.text,
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) c.ink else c.chip)
            .then(if (selected) Modifier else Modifier.border(c.hairlineWidth, c.hairlineSoft, CircleShape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    )
}

@Composable
private fun ChoiceCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = P.colors
    Column(
        modifier.fillMaxWidth().cardSurface(Radius.card, c.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
    )
}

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
        Text(mixedHeadline("All " to false, "your music" to true, ", right on " to false, "this phone" to true), Modifier.rise(enter, 1), style = T.h1, color = c.text)
        // What the permission is for, one short line each.
        Column(
            Modifier.fillMaxWidth().rise(enter, 2).cardSurface(Radius.card, c.card).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CheckLine(if (online != null) "Plays the songs already on this phone" else "Reads the audio files on this phone to build your library")
            CheckLine("Never uploads them anywhere")
            CheckLine("No account, and it works offline")
        }
        if (online != null) Text(
            "Only want to stream? Choose \"Just stream\" below. You can turn on local music later in Library.",
            Modifier.rise(enter, 3), style = T.small, color = c.muted,
        )
        if (denied) Row(
            Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Ic.Info, null, tint = c.accent, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Access was not allowed", style = T.title, color = c.text)
                Text("Allow Kairos to access music in Android Settings > Permissions, then come back.", style = T.small, color = c.muted)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun CheckLine(text: String) {
    val c = P.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (P.style.template == AppTemplate.KAIROS) Box(Modifier.size(26.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(Ic.Check, null, tint = c.onAccent, modifier = Modifier.size(15.dp))
        } else IconChip(Ic.Check, 26.dp)
        Text(text, style = T.body, color = c.text)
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
                val ink = if (template == AppTemplate.KAIROS) c.accent else c.text
                if (p > 0f) drawCircle(ink.copy(alpha = 0.35f * (1f - p)), r * (0.8f + 0.5f * p), center, style = Stroke(2.dp.toPx()))
                when (template) {
                    AppTemplate.MIDNIGHT -> {
                        drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.35f), Color.Transparent), center, r), r, center)
                        drawCircle(Color.White.copy(alpha = 0.5f), r * 0.8f, center, style = Stroke(1.5.dp.toPx()))
                    }
                    AppTemplate.MEADOW -> drawCircle(Color.White.copy(alpha = 0.55f), r * 0.8f, center)
                    else -> drawCircle(c.accent, r * 0.8f, center)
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
