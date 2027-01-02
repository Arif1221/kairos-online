package com.skarif.kairos.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.ListenTogether
import com.skarif.kairos.online.Persona
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline

private fun friends(n: Int) = if (n == 1) "1 friend" else "$n friends"

/** Listen together: your record with the friends around it, a room to start, share or leave. [invite]: a friend's, opened from outside. */
@Composable
fun TogetherScreen(vm: MainViewModel, invite: String, onBack: () -> Unit, onProfile: () -> Unit = {}) {
    val c = P.colors
    val context = LocalContext.current
    val mode by vm.together.collectAsStateWithLifecycle()
    val listeners by vm.togetherListeners.collectAsStateWithLifecycle()
    val control by vm.togetherGuestsControl.collectAsStateWithLifecycle()
    val song by vm.currentSong.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Who is here, by name, when the host's Kairos says so. You are always one of them.
    val people by vm.togetherPeople.collectAsStateWithLifecycle()
    val me = vm.togetherMe
    val named = people.size > 1 && people.any { it.id == me }
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var ask by rememberSaveable { mutableStateOf(invite.isNotEmpty()) }
    fun join(code: String) { wrong = !vm.joinTogether(code); if (!wrong) text = "" }
    fun share(code: String) = context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, code), "Share invite"))
    val scan = rememberScan("Point at your friend's code") { join(it); if (wrong) vm.notify("That isn't an invite from Kairos") }

    if (ask) KairosDialog(
        onDismissRequest = { ask = false }, containerColor = c.sheet,
        title = { Text("Join your friend?", style = T.h2, color = c.text) },
        text = { Text("What plays here gives way to what they play.", style = T.body, color = c.muted) },
        confirmButton = { TextButton(onClick = { ask = false; join(invite) }) { Text("Join", color = c.text) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Not now", color = c.muted) } },
    )

    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "head") { PageHeader(mixedHeadline("Listen " to false, "together" to true), onBack, name = "Together") }
            item(key = "stage") {
                val m = mode
                val live = m is ListenTogether.Mode.Hosting || (m as? ListenTogether.Mode.Following)?.status == ListenTogether.Status.LIVE
                val (title, says) = if (named && live) Persona.together(people, me) to (song?.let { "All on the same second of ${it.title}" } ?: "All on the same second") else when (m) {
                    ListenTogether.Mode.Off -> "One song, everywhere" to "Friends hear what you play, at the same moment"
                    is ListenTogether.Mode.Hosting -> if (listeners > 0) "${friends(listeners)} listening" to "They hear the same second of it" else "Your room is open" to "Waiting for the first friend"
                    is ListenTogether.Mode.Following -> (m.title ?: "Listening together") to when (m.status) {
                        ListenTogether.Status.CONNECTING -> "Finding the room"
                        ListenTogether.Status.RECONNECTING -> "The line dropped. Coming back"
                        ListenTogether.Status.AWAY -> "The host seems to be away"
                        ListenTogether.Status.HOST_LOCAL -> "The host plays a song from their phone"
                        ListenTogether.Status.CANT_PLAY -> "This one doesn't play here"
                        ListenTogether.Status.LIVE -> "You hear the same second of it"
                    }
                }
                Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().cardSurface().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (named) {
                        val others = people.filter { it.id != me }
                        Box(contentAlignment = Alignment.BottomCenter) {
                            Row(Modifier.padding(top = 8.dp, bottom = 26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                NamedSeat(others.getOrNull(0))
                                Record(vm, song, turning = playing, Modifier.zIndex(1f))
                                NamedSeat(others.getOrNull(1), more = if (others.size > 2) others.size - 1 else 0)
                            }
                            people.firstOrNull { it.id == me }?.let { Face(it, 56.dp, Modifier.zIndex(2f), ring = true) }
                        }
                    } else Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Seat(m is ListenTogether.Mode.Following, null, Modifier.offset(x = 6.dp))
                        Record(vm, song, turning = playing, Modifier.zIndex(1f))
                        Seat(m is ListenTogether.Mode.Following || listeners > 0, listeners.takeIf { it > 1 }, Modifier.offset(x = (-6).dp))
                    }
                    Text(title, Modifier.padding(top = 14.dp), style = T.h2, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(says, Modifier.padding(top = 4.dp), style = T.body, color = c.muted, textAlign = TextAlign.Center)
                }
            }
            if (named) item(key = "people") {
                SectionTitle("In the room")
                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp).fillMaxWidth().cardSurface().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    people.forEach { p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Face(p, 44.dp)
                            Column(Modifier.weight(1f)) {
                                Text(if (p.id == me) "You" else p.name.ifEmpty { "A friend" }, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val on = when (p.on) { "android" -> "On Android"; "windows" -> "On Windows"; else -> "On an older Kairos" }
                                Text(if (p.host) "Host" else on, style = T.small, color = c.muted)
                            }
                        }
                    }
                }
            }
            item(key = "me") {
                Row(
                    Modifier.padding(horizontal = 18.dp).fillMaxWidth().cardSurface().clickable(onClickLabel = "Your profile", onClick = onProfile).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Face(settings.myName, settings.picture, settings.myColour, 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(settings.myName.ifEmpty { "Add your name" }, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (settings.myName.isEmpty()) "Friends see “A friend” until you do" else "How friends see you", style = T.small, color = c.muted)
                    }
                    Icon(Ic.Chevron, null, Modifier.size(20.dp), tint = c.muted)
                }
            }
            item(key = "do") {
                Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (val m = mode) {
                        ListenTogether.Mode.Off -> {
                            Pill("Start a room", { vm.hostTogether() }, Modifier.fillMaxWidth(), accent = true, big = true)
                            Column(Modifier.fillMaxWidth().cardSurface().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Join a friend", style = T.title, color = c.text)
                                OutlinedTextField(
                                    text, { text = it; wrong = false }, Modifier.fillMaxWidth(), textStyle = T.body, shape = RoundedCornerShape(18.dp), placeholder = { Text("Paste their link", style = T.body, color = c.muted) }, singleLine = true, isError = wrong,
                                    supportingText = if (wrong) ({ Text("That isn't an invite. Copy the whole message.") }) else null, keyboardActions = KeyboardActions(onDone = { join(text) }), colors = fieldColors(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Pill("Scan their code", scan)
                                    if (text.isNotBlank()) Pill("Join", { join(text) }, accent = true)
                                }
                            }
                            Text("Works with Kairos on Windows too. No account: messages are encrypted, and go through ntfy.sh, a free public relay, only while you listen together.", style = T.small, color = c.muted)
                        }
                        is ListenTogether.Mode.Hosting -> {
                            QrCode("kairos-together:" + m.invite.text().substringAfter("kairos-together:"), Modifier.size(236.dp))
                            Text("A friend beside you can scan this. Send the link to the others.", style = T.body, color = c.muted, textAlign = TextAlign.Center)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Pill("Send the link", { share(m.invite.text()) }, accent = true, big = true)
                                Pill("Stop", { vm.stopTogether() }, big = true)
                            }
                            Column(Modifier.fillMaxWidth().cardSurface().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Who can play, pause and skip", style = T.title, color = c.text)
                                Segmented(listOf("Everyone", "Only me"), if (control) 0 else 1, { vm.setTogetherGuestsControl(it == 0) }, Modifier.fillMaxWidth())
                            }
                        }
                        is ListenTogether.Mode.Following -> {
                            Text(if (control) "Play, pause, seek and skip count for everyone." else "The host controls the music.", style = T.body, color = c.muted, textAlign = TextAlign.Center)
                            Pill("Leave", { vm.stopTogether() }, big = true)
                        }
                    }
                }
            }
        }
    }
}

/** A friend beside the record, with their name; how many [more] there are; or a free place. */
@Composable
private fun NamedSeat(who: Persona?, more: Int = 0) {
    val c = P.colors
    Column(Modifier.width(82.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (more > 0) Seat(true, more, Modifier) else if (who != null) Face(who, 60.dp, ring = true) else Seat(false, null, Modifier)
        if (more == 0 && who != null) Text(who.name.ifEmpty { "A friend" }, style = T.smallStrong, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A place beside the record: dashed while it is free. */
@Composable
private fun Seat(taken: Boolean, count: Int?, modifier: Modifier) {
    val c = P.colors
    Box(modifier.size(56.dp).then(if (taken) Modifier.clip(CircleShape).background(c.ink) else Modifier.dashed(c.text.copy(alpha = 0.4f), 28.dp)), contentAlignment = Alignment.Center) {
        if (taken && count != null) Text("$count", style = T.title, color = c.inkFg)
        else Icon(if (taken) Ic.Person else Ic.Plus, null, Modifier.size(20.dp), tint = if (taken) c.inkFg else c.muted)
    }
}

/** The song as a record, turning while it plays. */
@Composable
private fun Record(vm: MainViewModel, song: SongEntity?, turning: Boolean, modifier: Modifier) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(turning) { while (turning) turn.animateTo(turn.value + 360f, tween(6000, easing = LinearEasing)) }
    Box(
        modifier.size(140.dp).graphicsLayer { rotationZ = turn.value }.clip(CircleShape).drawBehind {
            drawCircle(Color(0xFF141417))
            var r = size.minDimension * 0.26f
            while (r < size.minDimension * 0.49f) { drawCircle(Color.White.copy(alpha = 0.05f), r, style = Stroke(1f)); r += 2.5.dp.toPx() }
            val shine = Color.White.copy(alpha = 0.16f)
            drawCircle(Brush.sweepGradient(0f to Color.Transparent, 0.08f to shine, 0.2f to Color.Transparent, 0.5f to Color.Transparent, 0.58f to shine, 0.7f to Color.Transparent))
        },
        contentAlignment = Alignment.Center,
    ) {
        SongArt(vm, song, 64.dp, corner = 32.dp)
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE9E6E0)))
    }
}
