package com.skarif.kairos.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.online.Podcasts
import com.skarif.kairos.online.isRadio
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.components.glassBar
import com.skarif.kairos.ui.player.PlayerController
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The player's first page for a radio station (a tuner dial) or a podcast episode (a cassette).
 * The sheet's cover is hidden on this page (see PlayerSheet): the station logo or the cassette stands in for it.
 */
@Composable
internal fun StreamFirstPage(
    vm: MainViewModel, ctrl: PlayerController, s: SongEntity, pageDp: Float, liked: Boolean,
    onQueue: () -> Unit, onEqualizer: () -> Unit, onSleep: () -> Unit, onMenu: () -> Unit,
) {
    val density = LocalDensity.current
    val statusDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    Column(Modifier.fillMaxWidth().height(pageDp.dp).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(statusDp))
        if (s.isRadio) RadioPage(vm, ctrl, s, liked, onQueue, onEqualizer, onSleep, onMenu)
        else PodcastPage(vm, ctrl, s, onQueue, onMenu)
        Spacer(Modifier.height(16.dp + navDp))
    }
}

// ---------------------------------------------------------------- radio

@Composable
private fun ColumnScope.RadioPage(
    vm: MainViewModel, ctrl: PlayerController, s: SongEntity, liked: Boolean,
    onQueue: () -> Unit, onEqualizer: () -> Unit, onSleep: () -> Unit, onMenu: () -> Unit,
) {
    val c = P.colors
    val now by vm.now.collectAsStateWithLifecycle()
    val heardAll by vm.heard.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val heard = heardAll[s.id].orEmpty()
    val ctx = LocalContext.current
    val onlineNav = LocalOnlineNav.current
    var heardOpen by remember { mutableStateOf(false) }
    val find = { q: String -> onlineNav.search(q, OnlineKind.SONGS) }

    TopBar(ctrl, onMenu) { LivePill(vm, now.isPlaying) }
    Spacer(Modifier.height(4.dp))
    StationLogo(vm, s, now.isPlaying, Modifier.align(Alignment.CenterHorizontally))
    Spacer(Modifier.height(10.dp))
    Text(s.title, Modifier.fillMaxWidth(), style = T.h2.copy(fontSize = 26.sp, lineHeight = 30.sp), color = c.text, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(
        listOfNotNull(s.artist, s.genre.split(',').firstOrNull()?.trim()?.replaceFirstChar { it.uppercase() }?.ifBlank { null }, s.bitrate.takeIf { it > 0 }?.let { "$it kbps" })
            .joinToString(" · "),
        Modifier.fillMaxWidth().padding(top = 2.dp), style = T.small, color = c.muted, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(14.dp))
    OnAirCard(now.streamTitle, heard.drop(1), find)
    if (now.queue.size > 1) {
        Spacer(Modifier.height(12.dp))
        TunerDial(vm, now.queue.map { it.title to it.index }, now.queuePosition)
    }
    Spacer(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        GlassButton(if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Remove from favourites" else "Add to favourites", tint = if (liked) c.accent else c.text) { vm.toggleFavorite(s.id) }
        GlassButton(Ic.Prev, "Previous station") { now.queue.getOrNull(now.queuePosition - 1)?.let { vm.playQueueItem(it.index) } }
        BigButton(if (now.isPlaying) "Stop" else "Play", onClick = vm::toggleLive) { tint ->
            if (now.isPlaying) Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(tint))
            else Icon(Ic.Play, null, tint = tint, modifier = Modifier.size(32.dp))
        }
        GlassButton(Ic.Next, "Next station") { vm.next() }
        GlassButton(Ic.Share, "Share station") { shareSong(ctx, s) }
    }
    Spacer(Modifier.height(16.dp))
    Dock {
        DockButton(Ic.Queue, "Stations", onClick = onQueue)
        DockButton(Ic.Moon, "Sleep", active = sleep.active, onClick = onSleep)
        DockButton(Ic.Sliders, "EQ", onClick = onEqualizer)
        DockButton(Ic.Clock, "Heard", onClick = { heardOpen = true })
    }
    if (heardOpen) ActionSheet(
        title = "Heard on ${s.title}", subtitle = if (heard.isEmpty()) null else "Tap a song to find it",
        groups = listOf(
            heard.map { t -> SheetAction(t, Ic.Search) { find(t) } }
                .ifEmpty { listOf(SheetAction("This station hasn't named a song yet", Ic.Info) {}) },
        ),
        onDismiss = { heardOpen = false },
    )
}

/** The red dot, LIVE, and how long you have been listening. Its own composable: the time ticks every second. */
@Composable
private fun LivePill(vm: MainViewModel, playing: Boolean) {
    val c = P.colors
    val position by vm.position.collectAsStateWithLifecycle()
    Row(
        Modifier.glassBar(CircleShape).padding(horizontal = 14.dp, vertical = 7.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Live, listening for ${formatTime(position)}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (playing) LIVE_RED else c.muted))
        Text("LIVE", style = T.smallBold.copy(letterSpacing = 2.sp), color = c.text)
        Text(formatTime(position), style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted)
    }
}

/** The station's logo on a white disc, with sound waves going out from both sides while it plays. */
@Composable
private fun StationLogo(vm: MainViewModel, s: SongEntity, playing: Boolean, modifier: Modifier) {
    val c = P.colors
    val pulse = rememberInfiniteTransition(label = "waves")
    val t by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "wave")
    Box(modifier.size(260.dp, 176.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val disc = 78.dp.toPx()
            for (i in 0..2) {
                // Each arc drifts outward and fades; standing still while paused.
                val k = if (playing) (i + t) / 3f else i / 3f
                val r = disc + 14.dp.toPx() + k * 34.dp.toPx()
                val a = (1f - k) * 0.55f
                val tl = Offset(center.x - r, center.y - r)
                drawArc(c.text.copy(alpha = a), 145f, 70f, false, tl, Size(r * 2, r * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                drawArc(c.text.copy(alpha = a), -35f, 70f, false, tl, Size(r * 2, r * 2), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Box(
            Modifier.size(156.dp).clip(CircleShape).background(Color.White).border(4.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (s.artUrl != null) RemoteArt(vm, s.artUrl, 118.dp, corner = 0.dp)
            else Icon(Ic.Radio, null, tint = c.accent, modifier = Modifier.size(64.dp))
        }
    }
}

/** What the station says is playing, a way to the full song, and what it played before. */
@Composable
private fun OnAirCard(title: String?, earlier: List<String>, find: (String) -> Unit) {
    val c = P.colors
    // Stations send "Artist - Title" (sometimes the other way round); shown as title over artist.
    val parts = title?.split(" - ", limit = 2)?.map { it.trim() }
    val song = parts?.getOrNull(1) ?: title
    val artist = parts?.getOrNull(0)?.takeIf { parts.size == 2 }
    Column(Modifier.fillMaxWidth().glassBar(RoundedCornerShape(22.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NOW ON AIR", Modifier.weight(1f), style = T.smallBold.copy(fontSize = 11.sp, letterSpacing = 1.5.sp), color = c.accent)
            Canvas(Modifier.size(44.dp, 12.dp)) {
                val p = Path()
                for (x in 0..size.width.toInt()) {
                    val y = size.height / 2 + sin(x / size.width * 4 * PI).toFloat() * size.height * 0.4f
                    if (x == 0) p.moveTo(0f, y) else p.lineTo(x.toFloat(), y)
                }
                drawPath(p, c.accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(song ?: "Live radio", style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(artist ?: if (title == null) "This station doesn't say what's playing" else "", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (title != null) Row(
                Modifier.padding(start = 8.dp).glassBar(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { find(title) }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Ic.Play, null, tint = c.text, modifier = Modifier.size(14.dp))
                Text("Full song", style = T.smallStrong, color = c.text)
            }
        }
        if (earlier.isNotEmpty()) Row(
            Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Earlier", style = T.small, color = c.muted)
            earlier.take(8).forEach { t ->
                Text(
                    t.substringAfter(" - "), Modifier.clip(RoundedCornerShape(12.dp)).background(c.text.copy(alpha = 0.08f))
                        .clickable(role = Role.Button, onClickLabel = "Find $t") { find(t) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = T.small, color = c.text, maxLines = 1,
                )
            }
        }
    }
}

/**
 * An FM dial over the stations in the queue: drag it sideways and let go to tune to the station
 * under the red needle.
 */
@Composable
private fun TunerDial(vm: MainViewModel, stations: List<Pair<String, Int>>, pos: Int) {
    val c = P.colors
    val density = LocalDensity.current
    val spacing = with(density) { 96.dp.toPx() }
    var drag by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    LaunchedEffect(pos) { drag = 0f; settle.snapTo(0f) }
    val shift = drag + settle.value
    val under = (pos + (-shift / spacing).roundToInt()).coerceIn(0, stations.lastIndex)
    Column(
        Modifier.fillMaxWidth().glassBar(RoundedCornerShape(22.dp))
            .semantics { contentDescription = "Tuner dial, ${stations[pos].first}. Drag sideways to change station" }
            .pointerInput(pos, stations.size) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val to = (pos + (-drag / spacing).roundToInt()).coerceIn(0, stations.lastIndex)
                        if (to != pos) vm.playQueueItem(stations[to].second) else drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { ch, dx -> ch.consume(); drag = (drag + dx).coerceIn(-(stations.lastIndex - pos) * spacing, pos * spacing) }
            }
            .padding(vertical = 10.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(48.dp)) {
            val w = constraints.maxWidth.toFloat()
            val labelW = with(density) { 88.dp.toPx() }
            for (i in (pos - 3).coerceAtLeast(0)..(pos + 3).coerceAtMost(stations.lastIndex)) {
                val x = w / 2 + (i - pos) * spacing + shift
                Text(
                    stations[i].first, Modifier.width(88.dp).offset { IntOffset((x - labelW / 2).roundToInt(), 0) },
                    style = if (i == under) T.smallBold.copy(fontSize = 13.sp) else T.small,
                    color = if (i == under) c.text else c.muted, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Canvas(Modifier.fillMaxSize()) {
                val step = spacing / 4
                val first = floor((-w / 2 - shift) / step).toInt() - 1
                var k = first
                while (true) {
                    val x = w / 2 + shift + k * step
                    if (x > w + step) break
                    val major = Math.floorMod(k, 4) == 0
                    val top = if (major) size.height - 16.dp.toPx() else size.height - 10.dp.toPx()
                    drawLine(c.text.copy(alpha = if (major) 0.55f else 0.3f), Offset(x, top), Offset(x, size.height), 1.dp.toPx())
                    k++
                }
                drawRoundRect(LIVE_RED, Offset(w / 2 - 1.5.dp.toPx(), size.height - 24.dp.toPx()), Size(3.dp.toPx(), 24.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
        }
        Text(
            "Slide to tune · ${stations.size} stations", Modifier.fillMaxWidth().padding(top = 4.dp),
            style = T.small.copy(fontSize = 11.sp), color = c.muted, textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------- podcast

@Composable
private fun ColumnScope.PodcastPage(vm: MainViewModel, ctrl: PlayerController, s: SongEntity, onQueue: () -> Unit, onMenu: () -> Unit) {
    val c = P.colors
    val now by vm.now.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val played by vm.podcast.played.collectAsStateWithLifecycle()
    val allMarks by vm.podcast.marks.collectAsStateWithLifecycle()
    LaunchedEffect(s.id) { vm.podcast.loadMarks(s.id) }
    val marks = allMarks[s.id].orEmpty()
    val duration = now.durationMs.takeIf { it > 0 } ?: s.durationMs
    val position = rememberLivePosition(vm)
    var notesOpen by remember { mutableStateOf(false) }
    var marksOpen by remember { mutableStateOf(false) }

    TopBar(ctrl, onMenu) { Text(s.album, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    Cassette(s, now.isPlaying, { position.value }, duration, Modifier.align(Alignment.CenterHorizontally).widthIn(max = 330.dp).fillMaxWidth())
    Spacer(Modifier.height(14.dp))
    Text(s.title, style = T.h2, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        val date = remember(s.dateAddedSec) { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(s.dateAddedSec * 1000)) }
        Text("$date · ", style = T.small, color = c.muted)
        HeardShare(vm, duration, s.id in played)
    }
    Spacer(Modifier.height(8.dp))
    LiveWaveformSeek(vm, duration, s.id, barsHeight = 52.dp)
    if (marks.isNotEmpty()) Row(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { marksOpen = true }.padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(Ic.Bookmark, null, tint = c.accent, modifier = Modifier.size(14.dp))
        Text(if (marks.size == 1) "1 bookmark" else "${marks.size} bookmarks", style = T.smallStrong, color = c.accent)
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        SkipTwenty(forward = false, seconds = 15) { vm.seekTo((vm.position.value - 15_000).coerceAtLeast(0)) }
        BigButton(if (now.isPlaying) "Pause" else "Play", onClick = vm::toggle) { tint ->
            Icon(if (now.isPlaying) Ic.Pause else Ic.Play, null, tint = tint, modifier = Modifier.size(32.dp))
        }
        SkipTwenty(forward = true, seconds = 30) { vm.seekTo((vm.position.value + 30_000).coerceAtMost((duration - 1_000).coerceAtLeast(0))) }
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val speeds = listOf(1f, 1.25f, 1.5f, 2f)
        val i = speeds.indexOfFirst { kotlin.math.abs(it - now.speed) < 0.01f }.coerceAtLeast(0)
        Segmented(speeds.map { if (it == 1f) "1×" else "${it}×".replace(".0×", "×") }, i, { vm.setSpeed(speeds[it]) }, Modifier.weight(1f))
        val epEnd = sleep.active && sleep.bySongs && sleep.songsLeft == 1
        Row(
            Modifier.clip(RoundedCornerShape(16.dp)).then(if (epEnd) Modifier.background(c.accent) else Modifier.glassBar(RoundedCornerShape(16.dp)))
                .clickable(role = Role.Button, onClickLabel = if (epEnd) "Cancel sleep timer" else "Stop at the end of this episode") {
                    if (epEnd) vm.cancelSleep() else vm.startSleepSongs(1, fade = true)
                }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val tint = if (epEnd) c.onAccent else c.text
            Icon(Ic.Moon, null, tint = tint, modifier = Modifier.size(16.dp))
            Text("Ep end", style = T.smallStrong, color = tint)
        }
    }
    Spacer(Modifier.weight(1f))
    now.queue.getOrNull(now.queuePosition + 1)?.let { next ->
        Row(
            Modifier.fillMaxWidth().glassBar(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClickLabel = "Play next episode") { vm.next() }
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SongArt(vm, vm.anySong(next.songId), 44.dp, corner = 10.dp)
            Column(Modifier.weight(1f)) {
                Text("UP NEXT", style = T.smallBold.copy(fontSize = 11.sp, letterSpacing = 1.5.sp), color = c.accent)
                Text(next.title, style = T.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Ic.Play, null, tint = c.text, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(12.dp))
    }
    Dock {
        DockButton(Ic.Queue, "Episodes", onClick = onQueue)
        DockButton(Ic.Book, "Notes", onClick = { notesOpen = true })
        DockButton(Ic.Bookmark, "Mark", onClick = {
            val at = vm.position.value
            vm.podcast.addMark(s.id, at)
            vm.notify("Bookmarked ${formatTime(at)}")
        })
        DockButton(Ic.Check, "Played", active = s.id in played, onClick = {
            val done = s.id !in played
            vm.podcast.setPlayed(s.id, done)
            if (done && now.queuePosition < now.queue.lastIndex) vm.next()
        })
    }
    if (marksOpen) ActionSheet(
        title = "Bookmarks", subtitle = s.title,
        groups = listOf(marks.map { m -> SheetAction("Play from ${formatTime(m)}", Ic.Bookmark) { vm.seekTo(m) } }),
        onDismiss = { marksOpen = false },
    )
    if (notesOpen) Dialog(onDismissRequest = { notesOpen = false }) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 520.dp).clip(RoundedCornerShape(24.dp)).background(c.bg).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(s.title, style = T.title, color = c.text)
            Text(
                Podcasts.notes[s.id] ?: "This episode has no notes.",
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), style = T.body, color = c.text,
            )
            Text(
                "Close", Modifier.align(Alignment.End).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { notesOpen = false }
                    .padding(horizontal = 14.dp, vertical = 8.dp), style = T.smallStrong, color = c.accent,
            )
        }
    }
}

/** "38% heard", or "Played"; reads the position on its own so the page doesn't recompose with it. */
@Composable
private fun HeardShare(vm: MainViewModel, duration: Long, played: Boolean) {
    val c = P.colors
    val pos by vm.position.collectAsStateWithLifecycle()
    val pct = if (duration > 0) (pos * 100 / duration).toInt().coerceIn(0, 100) else 0
    Text(if (played) "Played" else "$pct% heard", style = T.smallStrong, color = c.accent)
}

/**
 * The episode as a cassette: its label names the show and episode, and the tape winds from the left
 * reel to the right one as it plays, so the reels show how far in you are. The reels turn while playing.
 */
@Composable
private fun Cassette(s: SongEntity, playing: Boolean, position: () -> Long, duration: Long, modifier: Modifier) {
    val c = P.colors
    val spin = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) spin.animateTo(spin.value + 360f, tween(5000, easing = LinearEasing))
    }
    val label = Color(0xFFF2E6C9)
    val ink = Color(0xFF3A2A10)
    Box(modifier.aspectRatio(300f / 186f).semantics { contentDescription = "Cassette of ${s.album}" }) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 300f
            drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = CornerRadius(16 * u))
            drawRoundRect(Color.White.copy(alpha = 0.42f), cornerRadius = CornerRadius(16 * u), style = Stroke(1.5f * u))
            listOf(14f, 286f).forEach { drawCircle(Color.White.copy(alpha = 0.4f), 3 * u, Offset(it * u, 14 * u)) }
            // The label, with the cover's colour as its stripe.
            drawRoundRect(label, Offset(18 * u, 16 * u), Size(264 * u, 114 * u), CornerRadius(9 * u))
            drawRoundRect(c.accent, Offset(18 * u, 16 * u), Size(264 * u, 26 * u), CornerRadius(9 * u))
            drawRect(c.accent, Offset(18 * u, 32 * u), Size(264 * u, 10 * u))
            // The tape window and its reels.
            drawRoundRect(Color(0xFF241D14), Offset(56 * u, 70 * u), Size(188 * u, 54 * u), CornerRadius(27 * u))
            val f = if (duration > 0) (position().toFloat() / duration).coerceIn(0f, 1f) else 0f
            val hub = 9 * u
            val left = Offset(96 * u, 97 * u)
            val right = Offset(204 * u, 97 * u)
            val rl = hub + 15 * u * (1f - f)
            val rr = hub + 15 * u * f
            val tape = Color(0xFF6B4F2E)
            drawLine(tape, Offset(left.x, left.y + rl), Offset(right.x, right.y + rr), 1.5f * u)
            drawCircle(tape, rl + 1 * u, left)
            drawCircle(tape, rr + 1 * u, right)
            reel(left, hub, spin.value, label)
            reel(right, hub, spin.value, label)
            // The bottom ridge of the shell.
            val ridge = Path().apply {
                moveTo(62 * u, 184 * u); lineTo(78 * u, 144 * u); lineTo(222 * u, 144 * u); lineTo(238 * u, 184 * u)
            }
            drawPath(ridge, Color.White.copy(alpha = 0.10f))
            drawPath(ridge, Color.White.copy(alpha = 0.35f), style = Stroke(1 * u))
            listOf(104f, 196f).forEach { drawCircle(Color.White.copy(alpha = 0.4f), 5 * u, Offset(it * u, 166 * u)) }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val u = maxWidth / 300f
            Text(
                s.album.uppercase(), Modifier.offset(u * 30, u * 21).width(u * 220),
                style = T.smallBold.copy(fontSize = 11.sp, letterSpacing = 1.4.sp), color = c.onAccent, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text("A", Modifier.offset(u * 262, u * 21), style = T.smallBold.copy(fontSize = 11.sp), color = c.onAccent)
            Text(
                s.title, Modifier.offset(u * 30, u * 47).width(u * 190),
                style = T.smallBold.copy(fontSize = 13.sp), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (s.durationMs > 0) Text(
                "${s.durationMs / 60_000} min", Modifier.offset(u * 226, u * 48).width(u * 44),
                style = T.small.copy(fontSize = 11.sp), color = ink.copy(alpha = 0.7f), textAlign = TextAlign.End, maxLines = 1,
            )
        }
    }
}

private fun DrawScope.reel(at: Offset, hub: Float, angle: Float, face: Color) {
    drawCircle(face, hub, at)
    rotate(angle, at) {
        for (i in 0 until 3) {
            rotate(i * 120f, at) { drawLine(Color(0xFF241D14), at, Offset(at.x, at.y - hub * 0.8f), hub * 0.24f, StrokeCap.Round) }
        }
    }
}

// ---------------------------------------------------------------- shared bits

private val LIVE_RED = Color(0xFFE5484D)

@Composable
private fun TopBar(ctrl: PlayerController, onMenu: () -> Unit, center: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        PlainIcon(Ic.Down, "Close player", Modifier.align(Alignment.CenterStart)) { ctrl.collapse() }
        Box(Modifier.align(Alignment.Center).padding(horizontal = 56.dp)) { center() }
        PlainIcon(Ic.More, "More options", Modifier.align(Alignment.CenterEnd), onClick = onMenu)
    }
}

@Composable
private fun PlainIcon(icon: ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = P.colors.text, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun GlassButton(icon: ImageVector, description: String, tint: Color = P.colors.text, onClick: () -> Unit) {
    Box(
        Modifier.size(50.dp).glassBar(CircleShape).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun BigButton(description: String, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    val c = P.colors
    Box(
        Modifier.size(76.dp).clip(CircleShape).background(c.text).clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { content(c.bg) }
}

@Composable
private fun Dock(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(66.dp).glassBar(RoundedCornerShape(26.dp)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly, content = content,
    )
}

@Composable
private fun RowScope.DockButton(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    val c = P.colors
    val tint = if (active) c.accent else c.text
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, style = T.small.copy(fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal), color = tint, maxLines = 1)
    }
}
