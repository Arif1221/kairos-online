package com.skarif.kairos.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.skarif.kairos.online.RemoteView
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Android 17 asks before an app may talk to other devices on the Wi-Fi. */
private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

/** Opens the camera for one of Kairos's codes and hands over what it says. */
@Composable
internal fun rememberScan(prompt: String, onCode: (String) -> Unit): () -> Unit {
    val scan = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let(onCode) }
    return { scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt(prompt).setBeepEnabled(false).setOrientationLocked(false)) }
}

/** My devices: this phone and your PC, drawn. A tap on one moves the music there; under them, the remote for the PC. */
@Composable
fun DevicesScreen(vm: MainViewModel, onBack: () -> Unit, onPlayer: () -> Unit = {}) {
    val c = P.colors
    val remote = vm.remote
    val context = LocalContext.current
    val clip = LocalClipboardManager.current
    val pcs by remote.pcs.collectAsStateWithLifecycle()
    val view by remote.view.collectAsStateWithLifecycle()
    val onPc by remote.onPc.collectAsStateWithLifecycle()
    val pairing by remote.pairing.collectAsStateWithLifecycle()
    val offer by remote.offer.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val song by vm.currentSong.collectAsStateWithLifecycle()

    fun pair(code: String) { if (!remote.pair(code)) vm.notify("That isn't a code from Kairos on a PC") }
    val scan = rememberScan("Point at the code on your PC", ::pair)
    var then by remember { mutableStateOf<() -> Unit>({}) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { remote.listen(true); then() } else vm.notify("Kairos can't reach your PC without access to devices on your network")
    }
    fun allowed(go: () -> Unit) {
        if (Build.VERSION.SDK_INT < 37 || ContextCompat.checkSelfPermission(context, LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) go()
        else { then = go; ask.launch(LOCAL_NETWORK) }
    }

    offer?.let { pc ->
        KairosDialog(
            onDismissRequest = { remote.dropOffer() },
            containerColor = c.sheet,
            title = { Text("Pair with ${pc.name}?", style = T.h2, color = c.text) },
            text = { Text("It will see what plays here, and the music can move between the two. Only say yes if the code is on your own PC.", style = T.body, color = c.muted) },
            confirmButton = { TextButton(onClick = { remote.dropOffer(); allowed { remote.pair(pc) } }) { Text("Pair", color = c.text) } },
            dismissButton = { TextButton(onClick = { remote.dropOffer() }) { Text("Not now", color = c.muted) } },
        )
    }

    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "head") { PageHeader(mixedHeadline("My " to false, "devices" to true), onBack, name = "Devices") }
            item(key = "stage") {
                val v = view
                val pc = v?.pc ?: pairing ?: pcs.firstOrNull()
                Row(
                    Modifier.padding(horizontal = 18.dp).fillMaxWidth().cardSurface().padding(horizontal = 12.dp, vertical = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Device(
                        pc?.name ?: "Your PC", when { v == null && pairing != null -> "Waiting for it"; v == null && pc != null -> "Looking for it"; v == null -> "Add it"; v.away -> "Reconnecting"; v.playing -> v.song?.title ?: "Playing"; onPc -> "Songs play here"; else -> "Play here" },
                        big = true, on = v != null && onPc, there = v != null, playing = v?.playing == true, Modifier.weight(1.35f),
                        art = v?.song?.let { s -> { SongArt(vm, s, 132.dp, corner = 0.dp) } },
                    ) { if (v != null) remote.use(true) else if (pairing == null) allowed(scan) }
                    Device(
                        "This phone", if (now.playWhenReady) song?.title ?: "Playing" else if (v != null && onPc) "Play here" else "Songs play here",
                        big = false, on = v == null || !onPc, there = true, playing = now.isPlaying, Modifier.weight(1f),
                        art = song?.let { s -> { SongArt(vm, s, 112.dp, corner = 0.dp) } },
                    ) { if (v != null) remote.use(false) }
                }
            }
            view?.let { v -> item(key = "now") { Now(vm, v, onPlayer) } }
            if (view == null) item(key = "how") {
                Text(
                    when {
                        pairing != null -> "Keep the code open on ${pairing?.name}, and both on the same Wi-Fi."
                        pcs.isNotEmpty() -> "Open Kairos on ${pcs.joinToString(" or ") { it.name }}, on the same Wi-Fi as this phone. It connects by itself."
                        else -> "Make this phone the remote for Kairos on your PC: its queue, its volume, any song you pick. Or carry the music with you.\n\nOn the PC, open Together, then My devices, then Pair your phone."
                    },
                    Modifier.padding(horizontal = 24.dp), style = T.body, color = c.muted,
                )
            }
            if (pcs.isNotEmpty() && remote.library != null) item(key = "step") { InStep(vm, pcs, view) }
            item(key = "pcs") {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pcs.forEach { pc ->
                        Row(Modifier.fillMaxWidth().cardSurface().padding(start = 18.dp, top = 8.dp, bottom = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(pc.name, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (view?.pc?.pair?.room == pc.pair.room) "Connected" else "Not connected", style = T.small, color = c.muted)
                            }
                            TextButton(onClick = { remote.forget(pc) }) { Text("Remove", style = T.label, color = c.muted) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (pairing != null) Pill("Cancel", { remote.stopPairing() })
                        else {
                            Pill(if (pcs.isEmpty()) "Scan the code" else "Pair another PC", { allowed(scan) }, accent = pcs.isEmpty(), big = pcs.isEmpty())
                            Pill("Paste the link", { allowed { pair(clip.getText()?.text ?: "") } }, big = pcs.isEmpty())
                        }
                    }
                }
            }
        }
    }
}

/** A device as a small drawing, with the cover on its screen. */
@Composable
private fun Device(name: String, says: String, big: Boolean, on: Boolean, there: Boolean, playing: Boolean, modifier: Modifier, art: (@Composable () -> Unit)?, onClick: () -> Unit) {
    val c = P.colors
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "device")
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).clickable(role = Role.RadioButton, onClickLabel = "Play on $name", onClick = onClick).semantics { selected = on }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.height(116.dp).graphicsLayer { val s = 0.93f + 0.07f * lit; scaleX = s; scaleY = s; alpha = 0.6f + 0.4f * lit },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            DevicePic(big, there, playing, art)
        }
        Text(name, Modifier.padding(top = 14.dp), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(says, Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** A screen on its stand, or a phone: the drawing alone, for a column that centres it. */
@Composable
internal fun DevicePic(big: Boolean, there: Boolean, playing: Boolean, art: (@Composable () -> Unit)?) {
    val c = P.colors
    val body = Color(0xFF3B3B44)
    val shape = RoundedCornerShape(if (big) 12.dp else 16.dp)
    val size = if (big) Modifier.size(140.dp, 88.dp) else Modifier.size(60.dp, 112.dp)
    if (!there) Box(size.dashed(c.text.copy(alpha = 0.4f), 12.dp), contentAlignment = Alignment.Center) { Icon(Ic.Plus, null, tint = c.text, modifier = Modifier.size(22.dp)) }
    else Box(size.clip(shape).background(Color(0xFF2A2A30)).border(4.dp, body, shape).border(1.dp, Color.White.copy(alpha = 0.16f), shape).padding(4.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(if (big) 8.dp else 12.dp)), contentAlignment = Alignment.Center) {
            if (art != null) Box(Modifier.requiredSize(if (big) 132.dp else 112.dp), contentAlignment = Alignment.Center) { art() }
            else Icon(Ic.Music, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
        }
        if (playing) Bars()
    }
    if (big) {
        Box(Modifier.size(18.dp, 14.dp).background(body.copy(alpha = if (there) 1f else 0f)))
        Box(Modifier.size(58.dp, 5.dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(body.copy(alpha = if (there) 1f else 0f)))
    }
}

/** Three small bars, moving: this one plays. */
@Composable
private fun Bars() {
    val t by rememberInfiniteTransition(label = "bars").animateFloat(
        0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "bars",
    )
    Canvas(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(8.dp).size(15.dp, 14.dp)) {
        repeat(3) { i ->
            val h = size.height * (0.6f + 0.4f * kotlin.math.sin(t + i * 2f))
            drawRoundRect(Color.White, Offset(i * 6.dp.toPx(), size.height - h), Size(3.dp.toPx(), h), CornerRadius(1.5.dp.toPx()))
        }
    }
}

internal fun Modifier.dashed(color: Color, corner: Dp) = drawBehind {
    val w = 1.5.dp.toPx()
    drawRoundRect(
        color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(corner.toPx()),
        Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
    )
}

/** What the PC plays, in short: opens its player. */
@Composable
private fun Now(vm: MainViewModel, v: RemoteView, onOpen: () -> Unit) {
    val c = P.colors
    val s = v.song
    Row(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth().cardSurface().clickable(onClickLabel = "Open the player of ${v.pc.name}", onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (s != null) SongArt(vm, s, 56.dp, corner = 14.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s?.title ?: "Nothing plays on ${v.pc.name}", style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (v.away) "Reconnecting" else if (s == null) "Pick a song anywhere in the app" else "Player and queue of ${v.pc.name}", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (s != null) CircleButton(if (v.playing) Ic.Pause else Ic.Play, if (v.playing) "Pause" else "Play", { vm.remote.setPlaying(!v.playing) }, size = 48.dp, container = c.accent, content = c.onAccent, solid = true)
    }
}

/** Playlists and likes, kept the same on both or not; and the playlists that were deleted on either. */
@Composable
private fun InStep(vm: MainViewModel, pcs: List<com.skarif.kairos.online.RemotePc>, view: RemoteView?) {
    val c = P.colors
    val remote = vm.remote
    val steps by remote.steps.collectAsStateWithLifecycle()
    val doing by remote.stepNow.collectAsStateWithLifecycle()
    val gone by remote.library!!.deleted.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        pcs.forEach { pc ->
            val at = steps[pc.pair.room] ?: 0
            val here = view?.takeIf { it.pc.pair.room == pc.pair.room && !it.away }
            val old = here != null && here.can.isNotEmpty() && "step" !in here.can || here != null && here.at > 0 && here.can.isEmpty()
            Column(Modifier.fillMaxWidth().cardSurface().padding(horizontal = 18.dp, vertical = 6.dp)) {
                ToggleRow(
                    "Same playlists and favourites as ${pc.name}", at > 0, { on -> if (!old || !on) remote.keepInStep(pc, on) },
                    when {
                        old -> "Update Kairos on ${pc.name} for this"
                        at == 0L -> "The first time nothing is removed, only added. After that, a change on one shows on the other."
                        doing[pc.pair.room] is com.skarif.kairos.online.StepNews.Failed -> "Comparing didn't work, and nothing was removed." + if (at > 1) " Last time it did: ${android.text.format.DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS)}" else ""
                        doing[pc.pair.room] is com.skarif.kairos.online.StepNews.Busy -> "Comparing them now"
                        at == 1L -> if (here != null) "Comparing them now" else "As soon as ${pc.name} is here"
                        System.currentTimeMillis() - at < 60_000 -> "The same on both, just now"
                        else -> "The same on both, ${android.text.format.DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS)}"
                    },
                )
                if (at > 0 && here != null && !old && doing[pc.pair.room] is com.skarif.kairos.online.StepNews.Failed) Pill("Try again", { remote.keepInStep(pc, true) }, Modifier.padding(bottom = 10.dp))
            }
        }
        if (steps.values.any { it > 0 } && gone.isNotEmpty()) Column(Modifier.fillMaxWidth().cardSurface().padding(start = 18.dp, top = 14.dp, bottom = 8.dp, end = 10.dp)) {
            Text("Deleted playlists", style = T.title, color = c.text)
            gone.take(5).forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.name, Modifier.weight(1f), style = T.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { scope.launch { remote.library?.restore(l.id); vm.notify("${l.name} is back") } }) { Text("Restore", style = T.label, color = c.text) }
                }
            }
        }
    }
}

/** A thin bar to drag. It stays under the finger, and for a moment after, while the PC's answer is on its way. */
@Composable
internal fun SlimBar(value: Float, label: String, color: Color, whileMoving: Boolean, modifier: Modifier = Modifier, onSet: (Float) -> Unit) {
    val c = P.colors
    var mine by remember { mutableStateOf<Float?>(null) }
    var held by remember { mutableStateOf(false) }
    var sent by remember { mutableFloatStateOf(-1f) }
    val set by rememberUpdatedState(onSet)
    LaunchedEffect(held, mine) { if (!held && mine != null) { delay(700); mine = null } }
    val shown = (mine ?: value).coerceIn(0f, 1f)
    val track = c.text.copy(alpha = 0.16f)
    val thick by animateFloatAsState(if (held) 10f else 5f, tween(160), label = "bar")
    Canvas(
        modifier.fillMaxWidth().height(44.dp)
            .pointerInput(Unit) { detectTapGestures { mine = (it.x / size.width).coerceIn(0f, 1f); set(mine!!) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragStart = { held = true }, onDragEnd = { mine?.let { set(it) }; held = false }, onDragCancel = { held = false }) { ch, _ ->
                    ch.consume()
                    val to = (ch.position.x / size.width).coerceIn(0f, 1f)
                    mine = to
                    if (whileMoving && kotlin.math.abs(to - sent) >= 0.02f) { sent = to; set(to) }
                }
            }
            .semantics { contentDescription = label; progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f); setProgress { set(it); true } },
    ) {
        val h = thick.dp.toPx(); val y = (size.height - h) / 2; val r = CornerRadius(h / 2); val x = size.width * shown
        drawRoundRect(track, Offset(0f, y), Size(size.width, h), r)
        if (x > 0f) drawRoundRect(color, Offset(0f, y), Size(x.coerceAtLeast(h), h), r)
        val k = 7.dp.toPx()
        drawCircle(color, k, Offset(x.coerceIn(k, size.width - k), size.height / 2))
    }
}

/** A code to scan, drawn as on the PC: round dots, soft corner eyes, Kairos in the middle (level Q has room for it). */
@Composable
internal fun QrCode(text: String, modifier: Modifier = Modifier) {
    val m = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.Q, EncodeHintType.MARGIN to 0)) }
    Box(modifier.clip(RoundedCornerShape(28.dp)).background(Color.White).padding(18.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().semantics { contentDescription = "Code to scan with a phone" }) {
            val n = m.width; val u = size.width / n; val ink = Color(0xFF111114)
            fun inEye(x: Int, y: Int) = (x < 7 || x >= n - 7) && y < 7 || x < 7 && y >= n - 7
            for (y in 0 until n) for (x in 0 until n) if (m[x, y] && !inEye(x, y)) drawCircle(ink, u * 0.52f, Offset((x + 0.5f) * u, (y + 0.5f) * u))
            for ((x, y) in listOf(0 to 0, n - 7 to 0, 0 to n - 7)) {
                drawRoundRect(ink, Offset((x + 0.5f) * u, (y + 0.5f) * u), Size(6 * u, 6 * u), CornerRadius(1.8f * u), Stroke(u))
                drawRoundRect(ink, Offset((x + 2) * u, (y + 2) * u), Size(3 * u, 3 * u), CornerRadius(u))
            }
        }
        Box(Modifier.size(50.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Image(painterResource(com.skarif.kairos.R.drawable.ic_launcher_record), null, Modifier.requiredSize(70.dp)) }
    }
}

/** Says, on every page, that songs play on the PC. Tap for the remote. */
@Composable
fun OnPcBar(vm: MainViewModel, modifier: Modifier, onOpen: () -> Unit) {
    val c = P.colors
    val view by vm.remote.view.collectAsStateWithLifecycle()
    val onPc by vm.remote.onPc.collectAsStateWithLifecycle()
    val v = view?.takeIf { onPc } ?: return
    Row(
        modifier.clip(CircleShape).background(c.ink).clickable(onClickLabel = "Open the remote", onClick = onOpen).padding(start = 18.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Ic.Devices, null, Modifier.size(18.dp), tint = c.inkFg)
        Text(if (v.away) "Reconnecting to ${v.pc.name}" else "${v.pc.name} · ${v.song?.title ?: "Pick a song"}", Modifier.weight(1f, fill = false), style = T.label, color = c.inkFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        CircleButton(if (v.playing) Ic.Pause else Ic.Play, if (v.playing) "Pause on ${v.pc.name}" else "Play on ${v.pc.name}", { vm.remote.setPlaying(!v.playing) }, size = 44.dp, container = c.inkFg.copy(alpha = 0.12f), content = c.inkFg, solid = true)
    }
}
