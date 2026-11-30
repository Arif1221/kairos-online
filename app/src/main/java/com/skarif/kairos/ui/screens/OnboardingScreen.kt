package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.cardSurface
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

private const val STEPS = 4

private val ONBOARD_SWATCHES = listOf(
    0xFFBD3657.toInt() to "Raspberry", 0xFF288278.toInt() to "Teal", 0xFF5B85B4.toInt() to "Blue",
    0xFFEF75AD.toInt() to "Pink", 0xFFF8C630.toInt() to "Yellow", 0xFF7C5CE0.toInt() to "Violet",
    0xFFF07C2E.toInt() to "Orange", 0xFF3FA46A.toInt() to "Green", 0xFF2CB5C8.toInt() to "Cyan",
)

/**
 * First run: four short steps you can go back through, then finding your songs.
 * 1. Welcome, over a slowly turning record.
 * 2. What Kairos does: one headline card and six tiles that rise in, no scrolling needed on most phones.
 * 3. Make it yours: theme, pure black, album colours, font and player layout (all applied live), and the
 *    online lyrics opt-in (off).
 * 4. Your music: what the permission is for as a short checklist, then the permission. If it is refused,
 *    a card explains and the button opens Android's settings for the app.
 * Then the scan, counting up, and into the library.
 */
@Composable
fun OnboardingScreen(vm: MainViewModel, onDone: () -> Unit) {
    val c = P.colors
    val context = LocalContext.current
    val scan by vm.scan.collectAsStateWithLifecycle()
    var denied by remember { mutableStateOf(false) }
    var step by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    // Audio access is asked on its own (notifications are not asked here at all).
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted || hasAudioPermission(context)) {
            denied = false
            vm.scanNow()
        } else {
            denied = true
        }
    }
    val scanning = scan != ScanState.Idle
    // Leaving without asking: the system prompt is not fired, so the one ask is not spent.
    val finish = { vm.updateSettings { it.copy(onboarded = true) }; onDone() }
    BackHandler(enabled = step > 0 && !scanning) { step-- }

    ScreenBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            // Progress dots and Skip (to the music step: the choices can wait, the permission can't).
            run {
                val shownStep = if (scanning) STEPS - 1 else step
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).androidxSemantics("Step ${shownStep + 1} of $STEPS"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(STEPS) { i ->
                            val w by animateDpAsState(if (i == shownStep) 26.dp else 8.dp, Motion.spatial(), label = "dot")
                            val col by animateColorAsState(if (i <= shownStep) c.accent else c.line, tween(250), label = "dotC")
                            Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(col))
                        }
                    }
                    if (!scanning && step < STEPS - 1) Text(
                        // Skip is real: it leaves setup without asking for anything.
                        "Skip", style = T.title, color = c.muted,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Skip setup") { finish() }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    ) else Text("Step ${shownStep + 1} of $STEPS", style = T.small, color = c.muted)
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
                    1 -> TourStep(vm.onlineName)
                    2 -> ChoicesStep(vm)
                    3 -> MusicStep(denied, vm.onlineName)
                    else -> ScanStep(scan)
                }
            }

            // The one main button, always in the same place.
            when {
                scanning && scan is ScanState.Done -> Pill("Open my library", { finish() }, selected = true, big = true, modifier = Modifier.fillMaxWidth())
                scanning -> Spacer(Modifier.height(56.dp))
                step == 0 -> Pill("Get started", { step++ }, selected = true, big = true, modifier = Modifier.fillMaxWidth())
                // Steps 2 and 3: a visible way back as well as the back gesture.
                step < STEPS - 1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill("Back", { step-- }, big = true)
                    Pill("Continue", { step++ }, selected = true, big = true, modifier = Modifier.weight(1f))
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(if (denied) "Try again" else "Allow access to music", {
                        request.launch(audioPermission)
                    }, selected = true, big = true, icon = Ic.Music, modifier = Modifier.fillMaxWidth())
                    // Refused (or "don't ask again"): the system dialog may not come back, so go to the app's settings.
                    if (denied) Pill("Open Android settings", {
                        runCatching {
                            context.startActivity(
                                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }, big = true, icon = Ic.Settings, modifier = Modifier.fillMaxWidth())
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

@Composable
private fun WelcomeStep(online: String?) {
    val c = P.colors
    val enter = rememberEntrance()
    // Scrolls when the room runs out (short screen, big font); otherwise the content is centred.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        val record = (room * 0.36f).coerceIn(120.dp, 250.dp)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        SpinningRecord(Modifier.align(Alignment.CenterHorizontally).size(record).rise(enter, 0))
        Text(
            mixedHeadline("Welcome to\n" to false, "Kairos" to true), Modifier.rise(enter, 1),
            style = T.h1.copy(fontSize = 46.sp, lineHeight = 50.sp), color = c.text,
        )
        Text(
            if (online != null) "Your music and all of $online, played beautifully. No account, no ads, no tracking."
            else "Your music, on your phone, played beautifully. No account, no ads, no tracking.",
            Modifier.rise(enter, 2), style = T.body.copy(fontSize = 17.sp, lineHeight = 24.sp), color = c.muted,
        )
        com.skarif.kairos.ui.components.MadeBy(Modifier.rise(enter, 3))
    }
    }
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
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val t = withFrameNanos { it }
            angle = (angle + (t - last) / 1e9f * 60f) % 360f // a slow, calm turn
            last = t
        }
    }
    Box(
        modifier.drawBehind {
            val r = size.minDimension / 2
            val ctr = center
            drawCircle(Color.Black.copy(alpha = 0.18f), r, ctr + Offset(0f, 14f))
            drawCircle(Color(0xFF0C0C0E), r, ctr)
            var g = r * 0.42f
            var k = 0
            while (g < r - 3f) {
                drawCircle(Color.White.copy(alpha = if (k % 7 == 0) 0.09f else 0.04f), g, ctr, style = Stroke(1f))
                g += 5f; k++
            }
            drawCircle(
                Brush.sweepGradient(
                    0f to Color.Transparent, 0.08f to Color.White.copy(alpha = 0.16f), 0.16f to Color.Transparent,
                    0.5f to Color.Transparent, 0.58f to Color.White.copy(alpha = 0.12f), 0.66f to Color.Transparent, 1f to Color.Transparent,
                    center = ctr,
                ),
                r, ctr,
            )
            // The label turns, so give it something to see turning: a lighter arc.
            rotate(angle, ctr) {
                drawCircle(c.accent, r * 0.36f, ctr)
                drawArc(
                    c.onAccent.copy(alpha = 0.35f), -30f, 70f, false,
                    topLeft = ctr - Offset(r * 0.26f, r * 0.26f), size = androidx.compose.ui.geometry.Size(r * 0.52f, r * 0.52f),
                    style = Stroke(6f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
            drawCircle(Color(0xFFE9E9E4), r * 0.04f, ctr)
            drawCircle(Color(0xFF0C0C0E), r * 0.02f, ctr)
        },
    )
}

@Composable
private fun TourStep(online: String?) {
    val c = P.colors
    val enter = rememberEntrance()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(18.dp))
        Text(mixedHeadline("What " to false, "Kairos" to true, " does" to false), Modifier.rise(enter, 0), style = T.h1, color = c.text)
        Spacer(Modifier.height(2.dp))
        // The headline card: streaming for the online build, otherwise the library itself.
        TourHero(
            if (online != null) Ic.Discover else Ic.Music,
            if (online != null) "Stream anything" else "Your whole library",
            if (online != null) "Search $online, play the video when a song has one, download songs for offline, or bring a Spotify playlist over."
            else "MP3, FLAC, M4A, OGG, Opus and WAV by song, album, artist and genre, with playlists and the folders you choose.",
            Modifier.rise(enter, 1),
        )
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TourTile(Ic.Lyrics, "Synced lyrics", "Words light up as they're sung. Read from your files or fetched, and shared as cards.", enter, 2)
            TourTile(
                Ic.Radio, "Made for you",
                if (online != null) "Daily mixes, song radio and Smart Shuffle, plus endless radio for what you stream."
                else "Daily mixes, song radio and Smart Shuffle from what you play. Nothing leaves your phone.",
                enter, 3,
            )
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TourTile(Ic.Palette, "Your look", "18 animated seek bars, six fonts, vinyl mode and colours from the album art.", enter, 4)
            TourTile(Ic.Sliders, "Hi-fi sound", "Hi-res and bit-perfect USB output, a 10-band equalizer and volume levelling.", enter, 5)
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TourTile(Ic.Stats, "Your listening", "Time listened, top songs and artists, and a year-in-review story.", enter, 6)
            TourTile(Ic.Queue, "In control", "Drag to reorder the queue, shake to reshuffle, and a sleep timer that fades out.", enter, 7)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun TourHero(icon: ImageVector, title: String, body: String, modifier: Modifier) {
    val c = P.colors
    Row(
        modifier.fillMaxWidth().cardSurface(Radius.card, c.card).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(Radius.art)).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(24.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = T.title, color = c.text)
            Text(body, style = T.small, color = c.muted)
        }
    }
}

/** A small feature tile; two sit side by side and match in height. */
@Composable
private fun RowScope.TourTile(icon: ImageVector, title: String, body: String, enter: Animatable<Float, *>, k: Int) {
    val c = P.colors
    Column(
        Modifier.weight(1f).fillMaxHeight().rise(enter, k).cardSurface(Radius.item, c.card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(Radius.art)).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(20.dp))
        }
        Text(title, style = T.title, color = c.text)
        Text(body, style = T.small, color = c.muted)
    }
}

@Composable
private fun ChoicesStep(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val enter = rememberEntrance()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(18.dp))
        Text(mixedHeadline("Make it " to false, "yours" to true), Modifier.rise(enter, 0), style = T.h1, color = c.text)
        Text("Everything here changes right away, and can be changed later in Settings.", Modifier.rise(enter, 1), style = T.body, color = c.muted)
        ChoiceCard(Modifier.rise(enter, 2)) {
            Text("Theme", style = T.title, color = c.text)
            Segmented(listOf("Light", "Dark", "System"), s.themeMode.ordinal, { i -> vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) } })
            ToggleRow("Pure black in dark mode", s.pureBlack, { v -> vm.updateSettings { it.copy(pureBlack = v) } }, "Saves battery on AMOLED screens")
            ToggleRow("Colours from the album art", s.colorFromArt, { v -> vm.updateSettings { it.copy(colorFromArt = v) } }, "The whole app takes on each song's colours")
        }
        if (!s.colorFromArt) ChoiceCard(Modifier) {
            Text("Accent colour", style = T.title, color = c.text)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ONBOARD_SWATCHES.forEach { (argb, name) ->
                    val on = s.fixedColor == argb
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .border(3.dp, if (on) c.text else Color.Transparent, CircleShape).padding(5.dp)
                            .clip(CircleShape).background(Color(argb))
                            .selectable(selected = on, role = Role.RadioButton) { vm.updateSettings { it.copy(fixedColor = argb) } }
                            .semantics { contentDescription = "Use $name everywhere" },
                    )
                }
            }
        }
        ChoiceCard(Modifier.rise(enter, 3)) {
            Text("Player look", style = T.title, color = c.text)
            Text("A ready-made seek bar, knob and buttons together. Fine-tune each one later in Settings.", style = T.small, color = c.muted)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.skarif.kairos.data.LookPreset.entries.forEach { pr ->
                    Pill(pr.label, { vm.updateSettings { pr.applyTo(it) } }, selected = pr.matches(s))
                }
            }
        }
        ChoiceCard(Modifier.rise(enter, 4)) {
            Text("Font", style = T.title, color = c.text)
            // Each name is set in its own typeface, so picking one is picking what you see.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFont.entries.filter { it != AppFont.CUSTOM }.forEach { f ->
                    FontChip(f, s.look.font == f) { vm.updateSettings { it.copy(look = it.look.copy(font = f)) } }
                }
            }
            Text("Player layout", style = T.title, color = c.text)
            Segmented(
                PlayerLayout.entries.map { it.label }, s.look.layout.ordinal,
                { i -> vm.updateSettings { it.copy(look = it.look.copy(layout = PlayerLayout.entries[i])) } },
            )
            Text(
                if (s.look.layout == PlayerLayout.CARD) "The cover floats as a rounded square, with the album under the title."
                else "The cover fills the top of the player, with the album over it.",
                style = T.small, color = c.muted,
            )
        }
        ChoiceCard(Modifier.rise(enter, 5)) {
            ToggleRow(
                "Fetch lyrics online", s.fetchLyricsOnline, { v -> vm.updateSettings { it.copy(fetchLyricsOnline = v) } },
                "When a song has none, look them up on lrclib.net. Only the title, artist, album and length are sent." +
                    if (vm.onlineName == null) " Off means Kairos never goes online." else " Streamed songs always get lyrics from there.",
            )
        }
        Spacer(Modifier.height(4.dp))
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
            .then(if (selected) Modifier else Modifier.border(1.dp, c.hairlineSoft, CircleShape))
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(10.dp))
        // Your songs, gathering: three discs fanned out.
        Box(Modifier.fillMaxWidth().height(170.dp).rise(enter, 0), contentAlignment = Alignment.Center) {
            listOf(-1, 1, 0).forEach { k ->
                Box(
                    Modifier.size(120.dp).graphicsLayer {
                        translationX = k * 58.dp.toPx(); rotationZ = k * 10f
                        shadowElevation = 10.dp.toPx(); shape = RoundedCornerShape(Radius.card)
                    }.clip(RoundedCornerShape(Radius.card)).background(
                        Brush.linearGradient(listOf(c.accent, androidx.compose.ui.graphics.lerp(c.accent, if (k == 0) Color.White else Color.Black, 0.35f))),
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
        Box(Modifier.size(26.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(Ic.Check, null, tint = c.onAccent, modifier = Modifier.size(15.dp))
        }
        Text(text, style = T.body, color = c.text)
    }
}

@Composable
private fun ScanStep(scan: ScanState) {
    val c = P.colors
    val found = (scan as? ScanState.Done)?.songs ?: 0
    // Count up to the number found, quickly, so it lands while you watch.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(found) { if (found > 0) shown.animateTo(found.toFloat(), tween(1200, easing = FastOutSlowInEasing)) }
    // While reading, a slow breathing ring around the number.
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(scan is ScanState.Done) {
        if (scan is ScanState.Done) { pulse.animateTo(0f, tween(300)); return@LaunchedEffect }
        while (true) { pulse.animateTo(1f, tween(900, easing = LinearEasing)); pulse.snapTo(0f) }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val room = maxHeight
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.fillMaxWidth().height((room * 0.4f).coerceIn(150.dp, 240.dp)).drawBehind {
                val r = size.minDimension / 2.4f
                val p = pulse.value
                if (p > 0f) drawCircle(c.accent.copy(alpha = 0.35f * (1f - p)), r * (0.8f + 0.5f * p), center, style = Stroke(6f))
                drawCircle(c.accent, r * 0.8f, center)
            },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (found > 0) "%,d".format(shown.value.toInt()) else "…",
                style = T.big.copy(fontSize = 54.sp, lineHeight = 56.sp), color = c.onAccent,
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
