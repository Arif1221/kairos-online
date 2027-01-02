package com.skarif.kairos.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.RemoteView
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.KairosSheet
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.SceneSeek
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** Where the PC is in its song, moving by itself between two messages. */
@Composable
private fun rememberPcPosition(v: RemoteView): androidx.compose.runtime.State<Long> {
    val at = remember { mutableLongStateOf(v.positionAt(SystemClock.elapsedRealtime())) }
    LaunchedEffect(v) { do { at.longValue = v.positionAt(SystemClock.elapsedRealtime()); delay(200) } while (v.playing) }
    return at
}

/** What your PC plays, as a player of its own on this phone. This phone's own Now Playing is another page. */
@Composable
fun LaptopScreen(vm: MainViewModel, onBack: () -> Unit, onSearch: () -> Unit, onDevices: () -> Unit, onSavePhoneQueue: () -> Unit) {
    val c = P.colors
    val remote = vm.remote
    val view by remote.view.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var queue by remember { mutableStateOf(false) }
    val v = view
    // The line is gone for good: My devices says what to do.
    LaunchedEffect(v == null) { if (v == null) onDevices() }
    if (v == null) { ScreenBackground { Box(Modifier.fillMaxSize()) }; return }
    val s = v.song
    val name = v.pc.name

    if (menu) ActionSheet(
        title = s?.title ?: name, subtitle = "On $name",
        art = s?.let { { SongArt(vm, it, 52.dp, corner = 12.dp) } },
        groups = listOf(listOfNotNull(
            SheetAction("Queue", Ic.Queue) { queue = true },
            SheetAction("Move the music to this phone", Ic.Phone) { remote.use(false) },
            SheetAction("Save the queue as a playlist", Ic.PlaylistAdd) { remote.saveQueue() },
            SheetAction("My devices", Ic.Devices, onClick = onDevices),
        )),
        onDismiss = { menu = false },
    )
    if (queue) QueueSheet(vm, v, onSearch, onSavePhoneQueue) { queue = false }

    ScreenBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp + navBarBottom() + LocalBottomClearance.current),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CircleButton(Ic.Down, "Close", onBack, size = 48.dp)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (v.away) "Reconnecting to" else "Playing on", style = T.small, color = c.muted)
                    Text(name, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                CircleButton(Ic.More, "More", { menu = true }, size = 48.dp)
            }
            Laptop(vm, s, Modifier.padding(top = 26.dp).fillMaxWidth().graphicsLayer { alpha = if (v.away) 0.6f else 1f })
            Row(Modifier.fillMaxWidth().padding(top = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s?.title ?: "Nothing plays", style = T.h2, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(s?.artist ?: "Pick a song anywhere in the app", Modifier.padding(top = 2.dp), style = T.body, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (s != null && s.fileName.isNotEmpty() && v.edits) CircleButton(
                    if (v.liked) Ic.HeartFilled else Ic.Heart, if (v.liked) "Unlike" else "Like", { remote.setLiked(!v.liked) }, size = 48.dp, container = Color.Transparent, content = if (v.liked) c.accent else c.text, iconSize = 26.dp,
                )
            }
            if (v.durMs > 0) SceneSeek(
                rememberPcPosition(v), v.durMs, s?.id ?: 0L, { remote.seekTo(it) }, settings.seekStyle.let { if (it == SeekStyle.BARS) SeekStyle.LINE else it }, settings.seekMotion,
                Modifier.padding(top = 14.dp), height = settings.look.seekHeightDp.dp.coerceAtMost(64.dp), playing = v.playing,
                knob = settings.look.knob, knobScale = settings.look.knobScale, edgeDp = settings.look.edgeDp,
            )
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (v.edits) CircleButton(Ic.Shuffle, if (v.shuffle) "Shuffle is on" else "Shuffle", { remote.setShuffle(!v.shuffle) }, size = 48.dp, container = Color.Transparent, content = if (v.shuffle) c.accent else c.text, iconSize = 22.dp) else Spacer(Modifier.size(48.dp))
                CircleButton(Ic.Prev, "Previous", { remote.previous() }, size = 56.dp, container = Color.Transparent, iconSize = 28.dp)
                CircleButton(if (v.playing) Ic.Pause else Ic.Play, if (v.playing) "Pause" else "Play", { remote.setPlaying(!v.playing) }, size = 78.dp, container = c.ink, content = c.inkFg, iconSize = 32.dp, solid = true)
                CircleButton(Ic.Next, "Next", { remote.next() }, size = 56.dp, container = Color.Transparent, iconSize = 28.dp)
                if (v.edits) CircleButton(
                    if (v.repeat == "one") Ic.RepeatOne else Ic.Repeat, "Repeat: ${v.repeat}", { remote.setRepeat(when (v.repeat) { "off" -> "all"; "all" -> "one"; else -> "off" }) },
                    size = 48.dp, container = Color.Transparent, content = if (v.repeat != "off") c.accent else c.text, iconSize = 22.dp,
                ) else Spacer(Modifier.size(48.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Ic.VolumeLow, null, Modifier.size(20.dp), tint = c.muted)
                SlimBar(v.volume, "Volume of $name", c.text, whileMoving = true, Modifier.weight(1f)) { remote.setVolume(it) }
                Icon(Ic.VolumeHigh, null, Modifier.size(20.dp), tint = c.muted)
            }
            Pill("Move the music to this phone", { remote.use(false) }, Modifier.fillMaxWidth().padding(top = 8.dp), big = true, icon = Ic.Phone, edge = true)
            val next = v.next
            Column(
                Modifier.padding(top = 18.dp).fillMaxWidth().cardSurface().clickable(onClickLabel = "Open the queue") { queue = true }.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Up next on $name", Modifier.weight(1f), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (next.size == 1) "1 song" else "${next.size} songs", style = T.small, color = c.muted)
                }
                next.firstOrNull()?.let { n ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        SongArt(vm, n, 48.dp, corner = 12.dp)
                        Column(Modifier.weight(1f)) {
                            Text(n.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(n.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Ic.Chevron, null, Modifier.size(20.dp), tint = c.muted)
                    }
                }
            }
        }
    }
}

/** A laptop with the song's cover on its screen. */
@Composable
private fun Laptop(vm: MainViewModel, song: SongEntity?, modifier: Modifier) {
    val metal = Brush.verticalGradient(listOf(Color(0xFF4A4A54), Color(0xFF26262C)))
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth(0.84f).aspectRatio(1.56f).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)).background(Color(0xFF3B3B44)).padding(5.dp)
                .clip(RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp, bottomStart = 3.dp, bottomEnd = 3.dp)).background(Brush.linearGradient(listOf(Color(0xFF1D2733), Color(0xFF0B0E14)))),
            contentAlignment = Alignment.Center,
        ) {
            if (song != null) Box(Modifier.fillMaxHeight(0.82f).aspectRatio(1f).shadow(18.dp, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.layout.BoxWithConstraints { SongArt(vm, song, maxWidth, corner = 14.dp, large = true) }
            } else Icon(Ic.Music, null, Modifier.size(34.dp), tint = Color.White.copy(alpha = 0.7f))
        }
        Box(Modifier.fillMaxWidth(0.98f).height(13.dp).clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)).background(metal), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxWidth(0.17f).height(5.dp).clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp)).background(Color(0xFF17171B)))
        }
    }
}

/** A row of either queue: its number there, and the song as far as this phone knows it. */
private data class Row2(val at: Int, val song: SongEntity?, val title: String, val artist: String, val ms: Long)

/** Both queues, the PC's and this phone's: drag to move, swipe to take out. */
@Composable
private fun QueueSheet(vm: MainViewModel, v: RemoteView, onSearch: () -> Unit, onSavePhoneQueue: () -> Unit, onDismiss: () -> Unit) =
    KairosSheet(onDismiss) { close -> BothQueues(vm, v, onSearch, onSavePhoneQueue, close) }

@Composable
internal fun BothQueues(vm: MainViewModel, v: RemoteView, onSearch: () -> Unit, onSavePhoneQueue: () -> Unit, close: () -> Unit) {
    val remote = vm.remote
    val now by vm.now.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    val c = P.colors
    val pc = tab == 0
    val playing = if (pc) v.song else now.songId?.let(vm::anySong)
    val rows = if (pc) v.next.mapIndexed { i, s -> Row2(maxOf(v.index + 1, v.from) + i, s, s.title, s.artist, s.durationMs) }
    else now.queue.drop(now.queuePosition + 1).take(300).mapIndexed { i, e -> vm.anySong(e.songId).let { s -> Row2(now.queuePosition + 1 + i, s, s?.title ?: e.title, s?.artist ?: e.artist, s?.durationMs ?: 0) } }
    val edits = if (pc) v.edits else !now.shuffle
    Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f).navigationBarsPadding().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Queue", Modifier.weight(1f), style = T.h1, color = c.text)
            CircleButton(Ic.Close, "Close", close, size = 48.dp)
        }
        Segmented(listOf(v.pc.name.take(18), "This phone"), tab, { tab = it }, Modifier.fillMaxWidth())
        if (playing != null) Row(
            Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.text.copy(alpha = 0.12f)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SongArt(vm, playing, 52.dp, corner = 12.dp)
            Names(playing.title, playing.artist, Modifier.weight(1f))
            if (pc && v.durMs > 0) { val at by rememberPcPosition(v); Text("${formatTime((v.durMs - at).coerceAtLeast(0))} left", style = T.num, color = c.muted) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Up next", Modifier.weight(1f), style = T.title, color = c.text)
            if (rows.isNotEmpty() && (edits || !pc)) Text("Clear", Modifier.clip(RoundedCornerShape(14.dp)).clickable { if (pc) remote.clearNext() else vm.clearUpcoming() }.padding(horizontal = 14.dp, vertical = 14.dp), style = T.label, color = c.muted)
        }
        if (rows.isEmpty()) Text("Nothing comes after this song.", Modifier.padding(vertical = 18.dp), style = T.body, color = c.muted)
        androidx.compose.runtime.key(tab) {
            QueueRows(
                vm, rows, drag = edits, Modifier.weight(1f),
                onPlay = { if (pc) remote.playQueueItem(it.at) else now.queue.getOrNull(it.at)?.let { e -> vm.playQueueItem(e.index) } },
                onDrop = if (pc && !v.edits) null else ({ if (pc) remote.removeFromQueue(it.at) else now.queue.getOrNull(it.at)?.let { e -> vm.removeQueueItem(e.index) } }),
                onMove = { from, to -> if (pc) remote.moveInQueue(from, to) else { val a = now.queue.getOrNull(from); val b = now.queue.getOrNull(to); if (a != null && b != null) vm.moveQueueItem(a.index, b.index) } },
            )
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Add songs", { close(); if (pc) remote.pickHere(); onSearch(); vm.notify("Swipe a song to the right to play it next") }, icon = Ic.Plus)
            Pill("Save as playlist", { if (pc) remote.saveQueue() else { close(); onSavePhoneQueue() } }, icon = Ic.Library)
        }
        Text(
            if (pc && "queue" !in v.can) "Update Kairos on ${v.pc.name} to change its queue from here." else if (pc) "Changes show on ${v.pc.name} at once. Files that are on one device only stay there." else "${v.pc.name} can change this queue too.",
            Modifier.padding(vertical = 12.dp), style = T.small, color = c.muted,
        )
    }
}

@Composable
private fun Names(title: String, artist: String, modifier: Modifier) {
    val c = P.colors
    Column(modifier) {
        Text(title.ifBlank { "Unknown song" }, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The songs to come. A held row follows the finger and the others make room; near an edge the list scrolls along. */
@Composable
private fun QueueRows(vm: MainViewModel, rows: List<Row2>, drag: Boolean, modifier: Modifier, onPlay: (Row2) -> Unit, onDrop: ((Row2) -> Unit)?, onMove: (Int, Int) -> Unit) {
    val c = P.colors
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val live by rememberUpdatedState(rows)
    var held by remember { mutableIntStateOf(-1) }
    var dy by remember { mutableFloatStateOf(0f) }
    var rowPx by remember { mutableFloatStateOf(1f) }
    val target by remember { derivedStateOf { if (held < 0) -1 else (held + (dy / rowPx).roundToInt()).coerceIn(0, (live.size - 1).coerceAtLeast(0)) } }
    LaunchedEffect(held >= 0) {
        while (held >= 0) {
            val info = list.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == held }
            if (item != null) {
                val top = item.offset + dy; val edge = rowPx
                val by = when { top < info.viewportStartOffset + edge / 2 -> -edge / 8; top + item.size > info.viewportEndOffset - edge / 2 -> edge / 8; else -> 0f }
                if (by != 0f) dy += list.scrollBy(by)
            }
            withFrameNanos { }
        }
    }
    fun letGo() {
        val from = held; val to = target
        if (from < 0) return
        if (to == from) { held = -1; dy = 0f; return }
        dy = (to - from) * rowPx
        scope.launch {
            val was = live
            live.getOrNull(from)?.let { a -> live.getOrNull(to)?.let { b -> onMove(a.at, b.at) } }
            // The row stays where it was dropped until the new order is here, so nothing jumps back and forth.
            withTimeoutOrNull(600) { snapshotFlow { live }.first { it != was } }
            held = -1; dy = 0f
        }
    }
    LazyColumn(modifier.fillMaxWidth(), state = list) {
        itemsIndexed(rows) { i, r ->
            val shift by animateFloatAsState(when { held < 0 || i == held -> 0f; i in (held + 1)..target -> -rowPx; i in target until held -> rowPx; else -> 0f }, if (held < 0) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.85f, stiffness = 600f), label = "row")
            Box(
                Modifier.onSizeChanged { rowPx = it.height.toFloat() }.zIndex(if (i == held) 1f else 0f).graphicsLayer { translationY = if (i == held) dy else if (held < 0) 0f else shift },
            ) {
                SwipeActions(null, null, null, "Remove", Ic.Trash, onDrop?.let { f -> { f(r) } }) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .then(if (i == held) Modifier.background(c.sheet.copy(alpha = 1f)).background(c.accent.copy(alpha = 0.45f)).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(18.dp)) else Modifier)
                            .clickable(onClickLabel = "Play") { onPlay(r) }.padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SongArt(vm, r.song, 48.dp, corner = 12.dp)
                        Names(r.title, r.artist, Modifier.weight(1f))
                        if (r.ms > 0) Text(formatTime(r.ms), style = T.num, color = c.muted)
                        if (drag) Box(
                            Modifier.size(44.dp, 48.dp).pointerInput(i) {
                                detectVerticalDragGestures(
                                    onDragStart = { if (held < 0) { held = i; dy = 0f } },
                                    onDragEnd = { if (held == i) letGo() }, onDragCancel = { if (held == i) { held = -1; dy = 0f } },
                                ) { ch, d -> ch.consume(); if (held == i) dy += d }
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Ic.Menu, "Drag to move ${r.title}", Modifier.size(22.dp), tint = c.muted) } else Spacer(Modifier.size(6.dp))
                    }
                }
            }
        }
    }
}
