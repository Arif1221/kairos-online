package com.skarif.kairos.ui.screens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.heading
import com.skarif.kairos.ui.components.PlainIcon
import com.skarif.kairos.ui.components.pane
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.data.REVERBS
import com.skarif.kairos.online.isStream
import com.skarif.kairos.ui.components.HeroCard
import com.skarif.kairos.ui.components.PillGroup
import androidx.compose.foundation.border
import androidx.compose.animation.togetherWith
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.clickable
import com.skarif.kairos.ui.components.cardClick

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import com.skarif.kairos.data.BUILTIN_EQ_PRESETS
import com.skarif.kairos.data.EQ_BANDS
import com.skarif.kairos.data.EQ_PRESET_GROUPS
import com.skarif.kairos.data.EqPreset
import com.skarif.kairos.data.EQ_GAIN_LIMIT
import com.skarif.kairos.data.EQ_OUTPUTS
import com.skarif.kairos.data.EQ_TONE_LIMIT
import com.skarif.kairos.data.EQ_PREAMP_MAX
import com.skarif.kairos.data.EQ_PREAMP_MIN
import com.skarif.kairos.data.cleanEqPresetName
import com.skarif.kairos.data.eqPresetNameError
import com.skarif.kairos.data.formatDb
import com.skarif.kairos.data.withEqPreset
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.animation.core.animateFloat
import com.skarif.kairos.playback.stableQueueKeys
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.SongSort
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.EqCurve
import androidx.compose.foundation.horizontalScroll
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.KairosSheet
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PillMeter
import com.skarif.kairos.ui.components.RadioCard
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.launch
import androidx.compose.foundation.combinedClickable
import java.text.DateFormat
import java.util.Date
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.playback.QueueEntry
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.motion.Motion
import kotlin.math.round
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QueuePane(vm: MainViewModel, onBack: () -> Unit, onSaveAsPlaylist: () -> Unit, onOpenAlbum: (Long) -> Unit) {
    val c = P.colors
    val nowState = vm.now.collectAsStateWithLifecycle()
    val now by nowState
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    // Collected, not read once: rows redraw with the real title and cover as soon as the library loads.
    val songMap by vm.songMap.collectAsStateWithLifecycle()
    var menuFor by remember { mutableStateOf<Pair<Int, SongEntity>?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val gapPx = with(density) { 6.dp.toPx() }
    val edgePx = with(density) { 88.dp.toPx() }
    val maxScrollPx = with(density) { 18.dp.toPx() }
    val list = rememberLazyListState()
    // Drag to reorder (shuffle off). Plain values, read while drawing: no recomposition per move.
    val drag = remember { QueueDrag() }

    // The rows show the queue as it was when a drag began, until the drop has landed in the player: a
    // queue change in the middle (autoplay, a song ending) can't shift rows under the finger.
    val shownQueue = drag.frozen ?: now.queue
    val shownPos = if (drag.frozen != null) drag.frozenPos else now.queuePosition
    // Keys that follow the song, not the slot: a removal or a move slides the rows instead of rewriting them.
    val keys = remember(shownQueue) { stableQueueKeys(shownQueue.map { it.songId }) }
    val liveQueue by rememberUpdatedState(now.queue)
    val liveKeys by rememberUpdatedState(keys)
    val livePos by rememberUpdatedState(now.queuePosition)

    val left = (now.queue.size - now.queuePosition - 1).coerceAtLeast(0)
    val upNext = (now.shownSize - now.shownPosition - 1).coerceAtLeast(0)

    // Open on the current song, then follow it when the song itself changes. Keyed by the song, not its
    // number: removing a played song above it moves the number but not the song, and must not scroll.
    val currentKey = keys.getOrNull(shownPos)
    val firstScroll = remember { booleanArrayOf(true) }
    LaunchedEffect(currentKey) {
        val target = (shownPos - 1).coerceAtLeast(0)
        if (firstScroll[0]) { firstScroll[0] = false; list.scrollToItem(target) }
        else if (!list.isScrollInProgress && drag.key == null) list.animateScrollToItem(target)
    }
    val currentVisible by remember {
        derivedStateOf { list.layoutInfo.visibleItemsInfo.any { it.index == vm.now.value.queuePosition } }
    }

    // Dragging near the top or bottom edge scrolls the list, so a row can cross a long queue.
    LaunchedEffect(drag.key) {
        if (drag.key == null) return@LaunchedEffect
        while (true) {
            if (!drag.settling) {
                val info = list.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.key == drag.key }
                if (item != null) {
                    val top = item.offset + drag.offset
                    val bottom = top + item.size
                    val dy = when {
                        top < info.viewportStartOffset + edgePx ->
                            -(1f - ((top - info.viewportStartOffset) / edgePx).coerceIn(0f, 1f)) * maxScrollPx
                        bottom > info.viewportEndOffset - edgePx ->
                            (1f - ((info.viewportEndOffset - bottom) / edgePx).coerceIn(0f, 1f)) * maxScrollPx
                        else -> 0f
                    }
                    // The row's place in the list moves by what was scrolled; give that back to the offset
                    // so it stays under the finger.
                    if (dy != 0f) drag.offset += list.scrollBy(dy)
                }
            }
            withFrameNanos { }
        }
    }

    // The finger lifted: glide the row into its slot, hand the move to the player, and only switch back
    // to the live queue once the player has reported the new order (so nothing flickers back and forth).
    fun settle() {
        val dragKey = drag.key ?: return
        val from = drag.fromPos
        val to = drag.target(gapPx, drag.frozen?.size ?: 0)
        val toKey = drag.frozenKeys.getOrNull(to)
        drag.settling = true
        scope.launch {
            val step = drag.rowPx + gapPx
            animate(
                drag.offset, (to - from) * step,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
            ) { v, _ -> drag.offset = v }
            if (to != from) {
                // Looked up again by key: the queue may have changed while the row was held.
                val q = liveQueue
                val k = stableQueueKeys(q.map { it.songId })
                val fromEntry = q.getOrNull(k.indexOf(dragKey))
                val toEntry = if (toKey == null) null else q.getOrNull(k.indexOf(toKey))
                if (fromEntry != null && toEntry != null && fromEntry.index != toEntry.index) {
                    val before = nowState.value.queue
                    vm.moveQueueItem(fromEntry.index, toEntry.index)
                    withTimeoutOrNull(700) {
                        snapshotFlow { nowState.value.queue }.first { it != before }
                    }
                }
            }
            drag.land()
        }
    }

    menuFor?.let { (i, song) -> SongActionsDialog(vm, song, onOpenAlbum, queueIndex = i) { menuFor = null } }
    if (confirmClear) {
        val songsWord = if (left == 1) "song" else "songs"
        KairosDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = c.sheet,
            title = { Text("Clear up next?", style = T.h2, color = c.text) },
            text = { Text("Removes the $left $songsWord coming up. The current song keeps playing.", style = T.body, color = c.muted) },
            confirmButton = { TextButton({ vm.clearUpcoming(); confirmClear = false }) { Text("Clear", color = c.text, style = T.title) } },
            dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel", color = c.muted) } },
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Top bar: back, title, and the less-used actions in a menu.
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleButton(Ic.Back, "Back to now playing", onBack, size = 48.dp)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    SectionHeading("Queue")
                    Text(
                        if (now.shownSize == 0) "Empty" else "${now.shownPosition + 1} of ${now.shownSize}, $upNext up next",
                        style = T.small, color = c.muted,
                    )
                }
                if (now.queue.isNotEmpty()) {
                    // Visible, not only in the menu: the most wanted queue action.
                    CircleButton(Ic.PlaylistAdd, "Save queue as playlist", onSaveAsPlaylist, size = 48.dp)
                    Spacer(Modifier.size(8.dp))
                }
                Box {
                    CircleButton(Ic.More, "Queue options", { overflow = true }, size = 48.dp)
                    // The same sheet as every other menu in the app, not a Material dropdown.
                    if (overflow) ActionSheet(
                        title = "Queue",
                        subtitle = if (now.shownSize == 0) "Empty" else "${now.shownSize} songs",
                        groups = listOf(buildList {
                            if (now.queue.isNotEmpty()) add(SheetAction("Save as playlist", Ic.PlaylistAdd) { onSaveAsPlaylist() })
                            if (now.queuePosition > 0) add(SheetAction("Clear played", Ic.Close) { vm.clearPlayed() })
                            if (left > 0) add(SheetAction("Clear up next", Ic.Trash, destructive = true) { confirmClear = true })
                        }),
                        onDismiss = { overflow = false },
                    )
                }
            }

            // Pinned: the current song stays on screen however far you scroll.
            // Kairos: an album-colour card (Lime: its lime). Midnight: an outline on black.
            val template = P.style.template
            val pinFg = when (template) { com.skarif.kairos.data.AppTemplate.MIDNIGHT -> c.text; else -> c.onAccent }
            val pinInk = when (template) { com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Color.Black; else -> c.accent }
            val pinFill = when (template) { com.skarif.kairos.data.AppTemplate.MIDNIGHT -> c.text; else -> c.onAccent }
            Column(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth()
                    .then(
                        when (template) {
                            com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Modifier.clip(Shapes.card).border(1.dp, Color.White.copy(alpha = 0.22f), Shapes.card)
                            else -> Modifier.clip(Shapes.card).background(c.accent)
                        },
                    )
                    .cardClick("Show in queue") {
                        scope.launch { list.animateScrollToItem((shownPos - 1).coerceAtLeast(0)) }
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // The player layer draws the cover here, moving it in from the big hero.
                    Spacer(Modifier.size(56.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cur?.title ?: "Nothing playing", style = T.title.copy(fontSize = 18.sp), color = pinFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(cur?.artist ?: "", style = T.small, color = pinFg.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    CircleButton(
                        if (now.isPlaying) Ic.Pause else Ic.Play, if (now.isPlaying) "Pause" else "Play", vm::toggle,
                        size = 48.dp, container = pinFill, content = pinInk, solid = true,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveProgressLine(vm, now.durationMs, pinFg, Modifier.weight(1f))
                    val on = pinFg
                    CircleButton(
                        Ic.Shuffle, if (now.shuffle) "Shuffle, on" else "Shuffle, off", vm::toggleShuffle, size = 40.dp, iconSize = 18.dp,
                        container = if (now.shuffle) on else on.copy(alpha = 0.14f), content = if (now.shuffle) pinInk else on,
                    )
                    CircleButton(
                        if (now.repeatMode == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat,
                        when (now.repeatMode) { Player.REPEAT_MODE_ALL -> "Repeat all, on"; Player.REPEAT_MODE_ONE -> "Repeat one, on"; else -> "Repeat, off" },
                        vm::cycleRepeat, size = 40.dp, iconSize = 18.dp,
                        container = if (now.repeatMode != Player.REPEAT_MODE_OFF) on else on.copy(alpha = 0.14f),
                        content = if (now.repeatMode != Player.REPEAT_MODE_OFF) pinInk else on,
                    )
                }
            }

            if (shownQueue.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Nothing in the queue", style = T.title, color = c.text)
                        Text("Play a song or add some from any list.", style = T.small, color = c.muted)
                    }
                }
            } else {
                Text(
                    if (now.shuffle) "Swipe left to remove. Hold a song for more."
                    else "Drag ≡ to reorder. Swipe right to play next, left to remove.",
                    Modifier.padding(horizontal = 18.dp, vertical = 8.dp), style = T.small, color = c.muted,
                )
                // As narrow as the longest number, so the titles get the room.
                val numWidth = when { shownQueue.size >= 1000 -> 36.dp; shownQueue.size >= 100 -> 28.dp; else -> 20.dp }
                Box(Modifier.weight(1f)) {
                    LazyColumn(
                        Modifier.fillMaxSize(), state = list,
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(shownQueue, key = { pos, _ -> keys[pos] }, contentType = { _, _ -> "queue" }) { pos, e ->
                            val rowKey = keys[pos]
                            // Streamed-only songs are kept in the session lookup before they are
                            // persisted to Room. Resolve them there as well, so switching the same
                            // queue item from audio to its video never makes the row look unavailable.
                            val song = songMap[e.songId] ?: vm.anySong(e.songId)
                            val playing = pos == shownPos
                            val played = pos < shownPos
                            // Rows between the start and the target slide out of the way, smoothly. Only a change
                            // of direction recomposes the row; the slide itself is drawn.
                            val shiftDir by remember(pos, rowKey, shownQueue.size) {
                                derivedStateOf {
                                    val from = drag.fromPos
                                    if (drag.key == null || from < 0 || drag.key == rowKey) 0
                                    else {
                                        val to = drag.target(gapPx, shownQueue.size)
                                        when { pos in (from + 1)..to -> -1; pos in to until from -> 1; else -> 0 }
                                    }
                                }
                            }
                            val shift by animateFloatAsState(
                                shiftDir * (drag.rowPx + gapPx),
                                spring(dampingRatio = 0.85f, stiffness = 600f), label = "queueShift",
                            )
                            Box(
                                Modifier
                                    .then(queueRowMotion(drag))
                                    .onSizeChanged { drag.rowPx = it.height.toFloat() }
                                    .zIndex(if (drag.key == rowKey) 1f else 0f)
                                    .graphicsLayer {
                                        if (drag.key == null) return@graphicsLayer
                                        if (drag.key == rowKey) {
                                            translationY = drag.offset
                                            scaleX = 1.03f; scaleY = 1.03f
                                            shadowElevation = 12.dp.toPx(); shape = Shapes.item
                                        } else {
                                            translationY = shift
                                        }
                                    },
                            ) {
                                SwipeActions(
                                    "Play next", Ic.Next, if (playing || now.shuffle) null else ({ vm.moveToNext(e.index) }),
                                    "Remove", Ic.Close, if (playing) null else ({ vm.removeQueueItem(e.index) }),
                                ) {
                                    val press = remember { MutableInteractionSource() }
                                    OnTop { Row(
                                        Modifier.fillMaxWidth()
                                            .pressScale(press, 0.97f)
                                            .clip(Shapes.item)
                                            // Lifted: solid underneath, so the rows it passes over don't show through its text.
                                            .then(if (drag.key == rowKey) Modifier.background(c.sheet.copy(alpha = 1f)) else Modifier)
                                            .then(
                                                if (playing) Modifier.background(if (!c.dark && P.nightPage) androidx.compose.ui.graphics.lerp(Color.White, c.accent, 0.2f) else com.skarif.kairos.ui.components.wellFill(c.tint))
                                                else Modifier.pane((com.skarif.kairos.ui.components.frostFill() ?: c.card.copy(alpha = 0.8f)).let { if (played && (c.dark || !P.nightPage)) it.copy(alpha = it.alpha / 2) else it }),
                                            )
                                            .combinedClickable(
                                                interactionSource = press, indication = ripple(),
                                                role = Role.Button, onClickLabel = "Play", onLongClickLabel = "More options",
                                                onLongClick = { if (song != null) menuFor = e.index to song },
                                            ) { vm.playQueueItem(e.index) }
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(Modifier.width(numWidth), contentAlignment = Alignment.CenterStart) {
                                            if (playing) NowPlayingBars(c.accent, now.isPlaying)
                                            else Text(
                                                "${pos + 1}", style = T.num,
                                                color = c.muted, maxLines = 1,
                                            )
                                        }
                                        // Midnight: bigger covers, as in its reference's list.
                                        val midnight = P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT
                                        SongArt(vm, song, if (midnight) 56.dp else 44.dp, corner = if (midnight) 14.dp else 12.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                song?.title ?: e.title.ifBlank { "Unavailable track" }, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                color = c.text.copy(alpha = if (played) 0.5f else 1f),
                                            )
                                            val artist = song?.artist ?: e.artist
                                            val tag = when {
                                                song == null || vm.onlineName == null -> null
                                                playing && now.videoActive -> "Video · Online"
                                                song.volume != ONLINE_VOLUME -> "Offline"
                                                song.album == "YouTube" -> "Video · Online"
                                                else -> "Audio · Online"
                                            }
                                            Text(
                                                if (tag != null) "$artist · $tag" else artist,
                                                style = T.small, color = if (playing && now.videoActive) c.accent else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(formatTime(song?.durationMs ?: 0), style = T.num, color = c.muted)
                                        if (song != null && song.volume == ONLINE_VOLUME && vm.onlineName != null && !song.isStream) {
                                            DownloadButton(vm, song, 34.dp)
                                        }
                                        if (!now.shuffle) {
                                            // A 40 x 48 dp touch target around a 24 dp icon.
                                            Box(
                                                Modifier.size(width = 40.dp, height = 48.dp).pointerInput(rowKey) {
                                                    var mine = false
                                                    detectVerticalDragGestures(
                                                        onDragStart = {
                                                            // Ignored while a drop is still settling.
                                                            val from = liveKeys.indexOf(rowKey)
                                                            if (drag.key == null && from >= 0) {
                                                                mine = true
                                                                drag.frozen = liveQueue
                                                                drag.frozenKeys = liveKeys
                                                                drag.frozenPos = livePos
                                                                drag.fromPos = from
                                                                drag.offset = 0f
                                                                drag.key = rowKey
                                                            }
                                                        },
                                                        onDragEnd = { if (mine) { mine = false; settle() } },
                                                        onDragCancel = { if (mine) { mine = false; scope.launch { drag.land() } } },
                                                    ) { change, dy -> change.consume(); if (mine && !drag.settling) drag.offset += dy }
                                                },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Ic.Menu, "Drag to reorder", tint = c.muted, modifier = Modifier.size(24.dp))
                                            }
                                        }
                                    } }
                                }
                            }
                        }
                    }
                    // Back to the current song after scrolling away.
                    androidx.compose.animation.AnimatedVisibility(
                        !currentVisible && now.queue.isNotEmpty(),
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
                        enter = fadeIn() + scaleIn(initialScale = 0.8f),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                    ) {
                        Pill("Go to now playing", {
                            scope.launch { list.animateScrollToItem((shownPos - 1).coerceAtLeast(0)) }
                        }, accent = true, icon = Ic.Music)
                    }
                }
            }
        }
    }
}

/** Three bars that dance while the song plays and rest while it is paused: marks the current queue row. */
@Composable
internal fun NowPlayingBars(color: Color, playing: Boolean) {
    if (playing) {
        val t = rememberInfiniteTransition(label = "queueBars")
        fun bar(ms: Int) = infiniteRepeatable<Float>(
            tween(ms, easing = LinearEasing),
            RepeatMode.Reverse,
        )
        val a by t.animateFloat(0.25f, 1f, bar(420), label = "a")
        val b by t.animateFloat(0.3f, 1f, bar(560), label = "b")
        val d by t.animateFloat(0.2f, 1f, bar(490), label = "d")
        Canvas(Modifier.size(16.dp)) { drawBars(color, a, b, d) }
    } else {
        Canvas(Modifier.size(16.dp)) { drawBars(color, 0.45f, 0.8f, 0.6f) }
    }
}

private fun DrawScope.drawBars(color: Color, a: Float, b: Float, d: Float) {
    val w = size.width / 5f
    listOf(a, b, d).forEachIndexed { i, h ->
        val bh = size.height * h
        drawRoundRect(
            color, topLeft = Offset(i * 2 * w, size.height - bh),
            size = Size(w, bh), cornerRadius = CornerRadius(w / 2),
        )
    }
}

/** Thin live progress line for compact players. */
@Composable
private fun LiveProgressLine(vm: MainViewModel, durationMs: Long, color: Color, modifier: Modifier = Modifier) {
    val pos = vm.position.collectAsStateWithLifecycle()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
            val p = if (durationMs > 0) (pos.value.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            drawRoundRect(color.copy(alpha = 0.25f), cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(color, size = size.copy(width = size.width * p), cornerRadius = CornerRadius(size.height / 2))
        }
        LiveTime(vm, durationMs, color)
    }
}

/** The presets on the strip; the rest are behind "All presets". */
private val QUICK_PRESETS = listOf("Flat", "Bass", "Deep bass", "Vocal", "Rock", "Pop", "Electronic", "Hip-hop", "Treble", "Loudness")

private val CROSSFEEDS = listOf("Off", "Light", "Medium", "Strong")

private val BANDS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

/** The pages of the control panel. */
enum class PanelTab(val label: String) { EQ("Equalizer"), EFFECTS("Effects"), SPACE("Space"), LOOK("Background"), LYRICS("Lyrics"), TIMER("Timer") }

/** Everything about how it sounds and looks, over whatever is showing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlPanel(vm: MainViewModel, start: PanelTab, onBack: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    var band by remember { mutableIntStateOf(6) }
    // The curve while a finger is painting it. Settings are written a few times a second, not on every
    // move (each write saves every setting), so the bars follow this and the sound follows the writes.
    var live by remember { mutableStateOf<List<Float>?>(null) }
    var saving by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(start) }
    val gains = live ?: s.eqGains
    val bypass = s.outputMode == OutputMode.BIT_PERFECT
    val active = s.eqEnabled && !bypass
    val customMatch = s.eqPresets.firstOrNull { it.gains == gains }
    val activeName = BUILTIN_EQ_PRESETS.entries.firstOrNull { it.value == gains }?.key ?: customMatch?.name
    val flat = List(EQ_BANDS) { 0f }
    // What takes back each change made in one go, the newest last. Each output has a curve of its own.
    val undo = remember(s.eqOutput, s.eqPerOutput) { androidx.compose.runtime.mutableStateListOf<(com.skarif.kairos.data.Settings) -> com.skarif.kairos.data.Settings>() }
    fun keep(back: (com.skarif.kairos.data.Settings) -> com.skarif.kairos.data.Settings) { undo.add(back); if (undo.size > 30) undo.removeAt(0) }
    fun keepCurve() { val old = gains; val on = s.eqEnabled; keep { it.copy(eqEnabled = on, eqGains = old) } }
    var deleting by remember { mutableStateOf<EqPreset?>(null) }

    /** One edit made in a single step (a preset, a flattened band, a reset): saved at once. */
    fun push(g: List<Float>) { live = g; vm.updateSettings { it.copy(eqEnabled = true, eqGains = g) } }
    fun setPreamp(v: Float) = vm.updateSettings { it.copy(eqEnabled = true, eqPreamp = v.coerceIn(EQ_PREAMP_MIN, EQ_PREAMP_MAX)) }

    LaunchedEffect(Unit) {
        var sent: List<Float>? = null
        while (true) {
            delay(80)
            val g = live
            if (g == null) { sent = null; continue }
            if (g != sent) { sent = g; vm.updateSettings { it.copy(eqEnabled = true, eqGains = g) } }
        }
    }
    // Back to the saved curve once the settings have caught up with what was painted.
    LaunchedEffect(s.eqGains, live) { if (live != null && live == s.eqGains) live = null }

    if (saving) {
        var name by remember { mutableStateOf("") }
        val error = eqPresetNameError(s.eqPresets, name)
        val replaces = error == null && s.eqPresets.any { it.name.equals(cleanEqPresetName(name), ignoreCase = true) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        fun save() {
            if (error != null) return
            val g = gains
            vm.updateSettings { it.copy(eqPresets = withEqPreset(it.eqPresets, name, g)) }
            saving = false
        }
        KairosDialog(
            onDismissRequest = { saving = false },
            containerColor = c.sheet,
            title = { Text("Save this curve", style = T.h2, color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(52.dp).clip(Shapes.item).background(c.card).padding(horizontal = 18.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (name.isEmpty()) Text("Preset name", style = T.bodyLarge, color = c.muted)
                        BasicTextField(
                            name, { name = it.take(40) },
                            Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Preset name" },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { save() }),
                            textStyle = T.bodyLarge.copy(color = c.text),
                            cursorBrush = SolidColor(c.accent),
                        )
                    }
                    val note = when {
                        name.isBlank() -> null
                        error != null -> error
                        replaces -> "Replaces the saved curve with this name."
                        else -> null
                    }
                    if (note != null) Text(note, style = T.small, color = c.muted)
                }
            },
            confirmButton = {
                TextButton(onClick = { save() }, enabled = error == null) {
                    Text("Save", color = if (error == null) c.text else c.muted, style = T.title)
                }
            },
            dismissButton = { TextButton({ saving = false }) { Text("Cancel", color = c.muted) } },
        )
    }

    if (picking) EqPresetPicker(gains, s.eqPresets, activeName, onPick = { keepCurve(); push(it) }, onDismiss = { picking = false })
    deleting?.let { p ->
        KairosDialog(
            onDismissRequest = { deleting = null }, containerColor = c.sheet,
            title = { Text("Delete ${p.name}?", style = T.h2, color = c.text) },
            text = { Text("The curve stays as it is now; only the saved preset goes.", style = T.body, color = c.muted) },
            confirmButton = {
                TextButton({ vm.updateSettings { st -> st.copy(eqPresets = st.eqPresets.filterNot { it.name == p.name }) }; deleting = null }) { Text("Delete", color = c.text, style = T.title) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel", color = c.muted) } },
        )
    }

    KairosSheet(onBack) { close ->
        Column(
            // Each page starts at its top.
            // As tall on every page, so the tabs don't jump away from under the finger.
            Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(remember(tab) { androidx.compose.foundation.ScrollState(0) }).navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Title, the equalizer's on/off switch right beside it, close.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tab.label, style = T.h1.copy(fontSize = 32.sp), color = c.text)
                    if (tab == PanelTab.EQ) Text(
                        when { bypass -> "Bypassed: bit-perfect output is on"; active -> activeName ?: "Custom curve"; else -> "Off" },
                        style = T.small, color = if (active) c.accent else c.muted,
                    )
                }
                if (tab == PanelTab.EQ) androidx.compose.material3.Switch(
                    checked = s.eqEnabled, onCheckedChange = { v -> vm.updateSettings { it.copy(eqEnabled = v) } }, enabled = !bypass,
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent,
                        uncheckedTrackColor = c.chip, uncheckedThumbColor = c.muted, uncheckedBorderColor = c.line,
                    ),
                    modifier = Modifier.semantics { contentDescription = "Equalizer" },
                )
                CircleButton(Ic.Close, "Close", close)
            }
            if (bypass && tab in listOf(PanelTab.EQ, PanelTab.EFFECTS, PanelTab.SPACE)) {
                Text("Switch to Hi-res in Settings > Audio to use the equalizer and the effects.", style = T.small, color = c.muted)
            }
            PillGroup(PanelTab.entries, tab, { it.label }, { tab = it }, Modifier.horizontalScroll(rememberScrollState()))
            when (tab) {
                PanelTab.LYRICS -> { LyricsBackgroundCard(vm); LyricsPageCard(vm) }
                PanelTab.TIMER -> SleepTimerBody(vm, close)
                PanelTab.LOOK -> BackgroundCard(vm)
                PanelTab.EQ -> {
                    // Dimmed while off: still editable (touching it turns the equalizer on), but clearly not sounding.
                    Column(Modifier.alpha(if (active) 1f else 0.5f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Presets first, where they are seen: a strip of cards, the whole list one tap away.
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PresetCard("All presets", null, false, Modifier.width(96.dp)) { picking = true }
                            // They keep their places: a card that moved to the front when tapped put another one under the finger.
                            val quick = QUICK_PRESETS + s.eqPresets.map { it.name }
                            (listOfNotNull(activeName?.takeIf { it !in quick }) + quick).forEach { name ->
                                val g = BUILTIN_EQ_PRESETS[name] ?: s.eqPresets.firstOrNull { it.name == name }?.gains ?: return@forEach
                                PresetCard(name, g, name == activeName, Modifier.width(96.dp)) { if (name != activeName) { keepCurve(); push(g) } }
                            }
                        }
                        Card {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(formatDb(gains[band]), style = T.h2, color = c.accent)
                                    Text(if (BANDS[band].endsWith("k")) "${BANDS[band].dropLast(1)} kHz" else "${BANDS[band]} Hz", style = T.small, color = c.muted)
                                }
                                // Half-dB nudges for the selected band, for what a finger can't place exactly.
                                fun nudge(by: Float) { keepCurve(); push(gains.toMutableList().also { it[band] = (it[band] + by).coerceIn(-EQ_GAIN_LIMIT, EQ_GAIN_LIMIT) }) }
                                CircleButton(Ic.Minus, "Lower ${BANDS[band]} Hz", { nudge(-0.5f) })
                                Spacer(Modifier.width(8.dp))
                                CircleButton(Ic.Plus, "Raise ${BANDS[band]} Hz", { nudge(0.5f) })
                            }
                            EqCurve(
                                gains = gains, labels = BANDS, selected = band,
                                onSelect = { band = it },
                                onPaintStart = ::keepCurve,
                                onPaint = { i, g ->
                                    val base = live ?: s.eqGains
                                    if (base[i] != g) live = base.toMutableList().also { it[i] = g }
                                },
                                onPaintEnd = { live?.let { push(it) } },
                                onFlatten = { i -> keepCurve(); push(gains.toMutableList().also { it[i] = 0f }) },
                            )
                            // Always here, under the curve: a row that came and went above it moved the curve away from the finger.
                            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill("Undo", { undo.removeLastOrNull()?.let { back -> live = null; vm.updateSettings(back) } }, Modifier.alpha(if (undo.isEmpty()) 0.4f else 1f))
                                Pill("Reset", {
                                    val old = gains; val was = s
                                    keep { it.copy(eqEnabled = was.eqEnabled, eqGains = old, eqPreamp = was.eqPreamp, eqBass = was.eqBass, eqTreble = was.eqTreble) }
                                    live = flat
                                    vm.updateSettings { it.copy(eqEnabled = true, eqGains = flat, eqPreamp = 0f, eqBass = 0f, eqTreble = 0f) }
                                })
                                if (activeName == null) Pill("Save", { saving = true }, icon = Ic.Plus, accent = true)
                                if (customMatch != null) Pill("Delete", { deleting = customMatch }, icon = Ic.Trash)
                            }
                            Text("Hold a point, then drag it. Swipe sideways to draw a curve. Double-tap a band to flatten it.", style = T.small, color = c.muted)
                        }
                        Card {
                            fun tone(v: Float) = (Math.round(v * 2f) / 2f).coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT)
                            LookSlider("Bass", formatDb(s.eqBass), s.eqBass, -EQ_TONE_LIMIT..EQ_TONE_LIMIT, format = { formatDb(tone(it)) }) { v -> vm.updateSettings { it.copy(eqEnabled = true, eqBass = tone(v)) } }
                            LookSlider("Treble", formatDb(s.eqTreble), s.eqTreble, -EQ_TONE_LIMIT..EQ_TONE_LIMIT, format = { formatDb(tone(it)) }) { v -> vm.updateSettings { it.copy(eqEnabled = true, eqTreble = tone(v)) } }
                            val headroom = (gains.maxOrNull() ?: 0f).coerceAtLeast(0f)
                            LookSlider("Preamp", formatDb(s.eqPreamp), s.eqPreamp, EQ_PREAMP_MIN..EQ_PREAMP_MAX, format = { formatDb(Math.round(it * 2f) / 2f) }) { v -> setPreamp(Math.round(v * 2f) / 2f) }
                            Text(
                                if (headroom > 0f) "Boosts are already balanced so they don't distort. Preamp adds or takes level on top."
                                else "Raise the preamp for a quiet recording, lower it if the sound distorts.",
                                style = T.small, color = c.muted,
                            )
                        }
                        Card {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Separate EQ per output", style = T.title, color = c.text)
                                    Text(
                                        if (s.eqPerOutput) "Editing ${EQ_OUTPUTS[s.eqOutput] ?: "this output"}. Switches by itself when you plug in or connect."
                                        else "Speaker, headphones, Bluetooth and USB each remember their own settings.",
                                        style = T.small, color = c.muted,
                                    )
                                }
                                androidx.compose.material3.Switch(
                                    checked = s.eqPerOutput, onCheckedChange = { v -> vm.updateSettings { it.copy(eqPerOutput = v) } },
                                    colors = androidx.compose.material3.SwitchDefaults.colors(
                                        checkedTrackColor = c.accent, checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent,
                                        uncheckedTrackColor = c.chip, uncheckedThumbColor = c.muted, uncheckedBorderColor = c.line,
                                    ),
                                    modifier = Modifier.semantics { contentDescription = "Separate EQ per output" },
                                )
                            }
                        }
                    }
                }
                PanelTab.EFFECTS -> {
                    Card {
                        Text("Speed", style = T.title, color = c.text)
                        SpeedChoice(vm)
                    }
                    Card {
                        fun pct(v: Int) = if (v == 0) "Off" else "${v * 10}%"
                        LookSlider("Bass enhancer", pct(s.bassBoost), s.bassBoost.toFloat(), 0f..10f, steps = 9, format = { pct(Math.round(it)) }) { v ->
                            vm.updateSettings { it.copy(bassBoost = Math.round(v)) }
                        }
                        Text("Adds the overtones of deep bass, so it is heard even on earbuds and small speakers.", style = T.small, color = c.muted)
                        LookSlider("Loudness", pct(s.loudness), s.loudness.toFloat(), 0f..10f, steps = 9, format = { pct(Math.round(it)) }) { v ->
                            vm.updateSettings { it.copy(loudness = Math.round(v)) }
                        }
                        Text("Brings quiet parts up and keeps loud ones in check. Good for noisy places and phone speakers.", style = T.small, color = c.muted)
                    }
                }
                PanelTab.SPACE -> {
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Reverb", Modifier.weight(1f), style = T.title, color = c.text)
                            Text(REVERBS[s.reverb], style = T.num, color = if (s.reverb == 0) c.muted else c.accent)
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).alpha(if (!bypass) 1f else 0.5f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            REVERBS.forEachIndexed { i, name -> Pill(name, { vm.updateSettings { it.copy(reverb = i) } }, selected = i == s.reverb) }
                        }
                        if (s.reverb > 0) {
                            LookSlider("Amount", "${s.reverbAmount * 10}%", s.reverbAmount.toFloat(), 1f..10f, steps = 8, format = { "${Math.round(it) * 10}%" }) { v ->
                                vm.updateSettings { it.copy(reverbAmount = Math.round(v).coerceIn(1, 10)) }
                            }
                        }
                        Text(
                            "The echo of a place, from a small room to a concert hall or a valley. Works even with the equalizer off.",
                            style = T.small, color = c.muted,
                        )
                    }
                    Card {
                        fun widthText(w: Int) = when (w) { 0 -> "Mono"; 10 -> "As recorded"; else -> "${w * 10}%" }
                        fun balanceText(b: Int) = when { b < 0 -> "Left ${-b * 10}%"; b > 0 -> "Right ${b * 10}%"; else -> "Centre" }
                        LookSlider("Stereo width", widthText(s.stereoWidth), s.stereoWidth.toFloat(), 0f..20f, steps = 19, format = { widthText(Math.round(it)) }) { v ->
                            vm.updateSettings { it.copy(stereoWidth = Math.round(v)) }
                        }
                        LookSlider("Balance", balanceText(s.balance), s.balance.toFloat(), -10f..10f, steps = 19, format = { balanceText(Math.round(it)) }) { v ->
                            vm.updateSettings { it.copy(balance = Math.round(v)) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Crossfeed", Modifier.weight(1f), style = T.title, color = c.text)
                            Text(CROSSFEEDS[s.crossfeed], style = T.num, color = if (s.crossfeed == 0) c.muted else c.accent)
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CROSSFEEDS.forEachIndexed { i, name -> Pill(name, { vm.updateSettings { it.copy(crossfeed = i) } }, selected = i == s.crossfeed) }
                        }
                        Text("Crossfeed lets each ear hear a little of the other side, like speakers in a room. For headphones. All of these work even with the equalizer off.", style = T.small, color = c.muted)
                    }
                }
            }
        }
    }
}

/** Every preset as a card with its curve, in groups, then the listener's own. */
@Composable
private fun EqPresetPicker(current: List<Float>, saved: List<EqPreset>, activeName: String?, onPick: (List<Float>) -> Unit, onDismiss: () -> Unit) {
    val c = P.colors
    KairosSheet(onDismiss) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Presets", Modifier.weight(1f), style = T.h1.copy(fontSize = 32.sp), color = c.text)
                CircleButton(Ic.Close, "Close", close)
            }
            val groups = EQ_PRESET_GROUPS.map { (g, names) -> g to names.map { it to BUILTIN_EQ_PRESETS.getValue(it) } } +
                listOfNotNull(saved.takeIf { it.isNotEmpty() }?.let { list -> "Your presets" to list.map { it.name to it.gains } })
            groups.forEach { (group, items) ->
                Text(group, style = T.title, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                items.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (name, g) ->
                            PresetCard(name, g, name == activeName && g == current, Modifier.weight(1f)) { onPick(g); close() }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A preset as a card: its curve over its name. With no gains it is the "All presets" card, drawn as a grid. */
@Composable
private fun PresetCard(name: String, gains: List<Float>?, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = P.colors
    Column(
        modifier.clip(Shapes.item)
            .background(if (on) c.accent.copy(alpha = 0.18f) else c.card)
            .then(if (on) Modifier.border(1.5.dp, c.accent, Shapes.item) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (gains == null) name else "$name preset" }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (gains != null) MiniEqCurve(gains, if (on) c.accent else c.text.copy(alpha = 0.75f), c.line, Modifier.fillMaxWidth().height(34.dp))
        else Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            // Nine little squares: "everything".
            val cell = minOf(size.width, size.height) / 3.4f
            val left = (size.width - cell * 3.4f) / 2
            for (r in 0 until 3) for (k in 0 until 3) drawRoundRect(
                c.fixed.accent, androidx.compose.ui.geometry.Offset(left + k * cell * 1.2f, r * cell * 1.2f),
                androidx.compose.ui.geometry.Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(cell / 4),
            )
        }
        Text(name, style = T.smallStrong, color = if (on || gains == null) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A preset's ten gains as a small smooth line over a 0 dB guide. */
@Composable
private fun MiniEqCurve(gains: List<Float>, color: Color, guide: Color, modifier: Modifier) {
    Canvas(modifier) {
        val mid = size.height / 2
        drawLine(guide, androidx.compose.ui.geometry.Offset(0f, mid), androidx.compose.ui.geometry.Offset(size.width, mid), strokeWidth = 1.dp.toPx())
        val pts = gains.mapIndexed { i, g ->
            androidx.compose.ui.geometry.Offset(size.width * i / (gains.size - 1), mid - (g / EQ_GAIN_LIMIT) * (mid - 2.dp.toPx()))
        }
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val a = pts[i - 1]; val b = pts[i]; val cx = (a.x + b.x) / 2
                cubicTo(cx, a.y, cx, b.y, b.x, b.y)
            }
        }
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

/**
 * Everything about how it sounds, one tap from the player: volume, the crossfade, softer vocals, even loudness, silence and key,
 * and the ways into the equalizer, the speed and the sleep timer.
 */
@Composable
fun SoundSheet(vm: MainViewModel, onEqualizer: () -> Unit, onSleep: () -> Unit, onBack: () -> Unit) {
    val c = P.colors
    KairosSheet(onBack) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sound", Modifier.weight(1f).semantics { heading() }, style = T.h1.copy(fontSize = 32.sp), color = c.text)
                PlainIcon(Ic.Close, "Close", close)
            }
            SoundPanel(vm, onEqualizer, onSleep)
        }
    }
}

/** What [SoundSheet] holds. */
@Composable
internal fun SoundPanel(vm: MainViewModel, onEqualizer: () -> Unit, onSleep: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    // Bit-perfect never changes the sound, so nothing here can.
    val pure = s.outputMode == OutputMode.BIT_PERFECT
    com.skarif.kairos.ui.components.VolumeSlider()
    if (pure) Text("Bit-perfect is on and never changes the sound, so crossfade, vocals, loudness, silence and key rest.", style = T.small, color = c.muted)
    CrossfadeCard(vm, s.songFadeSeconds, !pure)
    Card(Modifier) {
        Column {
            SoundSwitch(Ic.Lyrics, "Softer vocals", "Turns the singer down, so you can sing", s.softVocals, !pure) { v -> vm.updateSettings { it.copy(softVocals = v) } }
            SoundLine()
            SoundSwitch(Ic.VolumeHigh, "Even loudness", "Quiet and loud songs sound alike", s.evenLoudness, !pure) { v -> vm.updateSettings { it.copy(evenLoudness = v) } }
            SoundLine()
            SoundSwitch(Ic.Next, "Skip silence", "Cuts the quiet gaps in and after songs", s.skipSilence, !pure) { v -> vm.updateSettings { it.copy(skipSilence = v) } }
            SoundLine()
            SoundRow(Ic.Music, "Key", null, Modifier.graphicsLayer { alpha = if (pure) 0.38f else 1f }) {
                KeyStep(Ic.Minus, "Lower key", !pure && now.key > -com.skarif.kairos.playback.KEY_MOST) { vm.setKey(now.key - 1) }
                Text(
                    keyLabel(now.key), Modifier.widthIn(min = 72.dp).clip(Shapes.small).clickable(enabled = now.key != 0, onClickLabel = "Back to the original key") { vm.setKey(0) }.padding(vertical = 8.dp),
                    style = T.label, color = if (now.key == 0) c.muted else c.accent, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
                )
                KeyStep(Ic.Plus, "Raise key", !pure && now.key < com.skarif.kairos.playback.KEY_MOST) { vm.setKey(now.key + 1) }
            }
        }
    }
    Card(Modifier) {
        Column {
            val plain = @Composable { text: String -> Text(text, style = T.label, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            SoundRow(Ic.Sliders, "Equalizer", null, Modifier.clickable(role = Role.Button, onClick = onEqualizer)) { plain(if (s.eqEnabled) "On" else "Off") }
            SoundLine()
            var speeds by remember { mutableStateOf(false) }
            SoundRow(Ic.Speed, "Speed", null, Modifier.clickable(role = Role.Button) { speeds = !speeds }) { plain(if (now.speed == 1f) "Normal" else speedLabel(now.speed)) }
            AnimatedVisibility(speeds) { Box(Modifier.padding(bottom = 14.dp)) { SpeedChoice(vm) } }
            SoundLine()
            SoundRow(Ic.Clock, "Sleep timer", null, Modifier.clickable(role = Role.Button, onClick = onSleep)) {
                plain(
                    when {
                        !sleep.active -> "Off"
                        sleep.endOfSong -> "After this song"
                        sleep.bySongs -> "After ${sleep.songsLeft} songs"
                        else -> DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(sleep.endsAt))
                    },
                )
            }
        }
    }
}

internal fun keyLabel(steps: Int): String = when { steps == 0 -> "Original"; steps > 0 -> "+$steps"; else -> "\u2212${-steps}" }

@Composable
private fun SoundLine() = Box(Modifier.padding(start = 38.dp).fillMaxWidth().height(1.dp).background(P.colors.line.copy(alpha = P.colors.line.alpha * 0.7f)))

@Composable
private fun SoundRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, about: String?, modifier: Modifier = Modifier, end: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val c = P.colors
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.title, color = c.text, maxLines = 1)
            if (about != null) Text(about, style = T.small, color = c.muted)
        }
        Spacer(Modifier.width(10.dp))
        end()
    }
}

@Composable
private fun SoundSwitch(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, about: String, on: Boolean, enabled: Boolean, set: (Boolean) -> Unit) = SoundRow(
    icon, title, about,
    Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.38f }.toggleable(value = on, enabled = enabled, role = Role.Switch, onValueChange = set),
) { com.skarif.kairos.ui.components.KairosSwitch(on) }

@Composable
private fun KeyStep(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = P.colors
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(c.text.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.text.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(17.dp))
        }
    }
}

/** How long two songs overlap: the picture shows one going down while the next comes up, in their covers' colours. */
@Composable
private fun CrossfadeCard(vm: MainViewModel, seconds: Int, enabled: Boolean) {
    val c = P.colors
    val now by vm.now.collectAsStateWithLifecycle()
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    val byId by vm.songMap.collectAsStateWithLifecycle()
    val next = now.queue.getOrNull(now.queuePosition + 1)?.let { byId[it.songId] }
    val drag = rememberDrag { v -> vm.updateSettings { it.copy(songFadeSeconds = Math.round(v)) } }
    val at = drag.at ?: seconds.toFloat()
    val whole = Math.round(at)
    val hue = com.skarif.kairos.ui.components.pageHue()
    val one by animateColorAsState(hue, tween(400), label = "fadeOut")
    val two by animateColorAsState(rememberCoverHue(vm, next) ?: hue.turned(200f), tween(400), label = "fadeIn")
    val lap by animateFloatAsState(at / 12f, spring(stiffness = 700f), label = "overlap")
    Card(Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.38f }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Crossfade", Modifier.weight(1f), style = T.title.copy(fontSize = 18.sp), color = c.text)
            Text(if (whole == 0) "Off" else "$whole s", style = T.title, color = if (whole == 0) c.muted else c.accent)
        }
        Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = if (c.dark) 0.24f else 0.06f))) {
            val edge = (if (c.dark) Color.White else c.text).copy(alpha = 0.75f)
            Canvas(Modifier.fillMaxSize()) {
                val mid = size.width / 2; val o = size.width * (0.012f + 0.26f * lap)
                val top = 16.dp.toPx(); val h = size.height; val bend = o * 0.13f; val far = o * 0.65f
                fun side(left: Boolean) = androidx.compose.ui.graphics.Path().apply {
                    val k = if (left) 1f else -1f
                    val from = if (left) 0f else size.width
                    moveTo(from, h); lineTo(from, top); lineTo(mid - k * o, top)
                    cubicTo(mid - k * bend, top, mid + k * far, h - top, mid + k * o, h); close()
                }
                for ((p, col) in listOf(side(true) to one, side(false) to two)) {
                    drawPath(p, col.copy(alpha = 0.55f))
                    drawPath(p, edge, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                SongArt(vm, cur, 34.dp, corner = 8.dp)
                Text("This song", Modifier.padding(start = 8.dp).weight(1f), style = T.small, color = c.text, maxLines = 1)
                Text("Next song", Modifier.padding(end = 8.dp), style = T.small, color = c.text, maxLines = 1)
                SongArt(vm, next, 34.dp, corner = 8.dp)
            }
        }
        FadeBar(at / 12f, if (whole == 0) "Off" else "$whole seconds", enabled, { drag.at = it * 12f }, drag::end)
        Text("The next song starts while this one fades. Albums that run on are left alone.", style = T.small, color = c.muted)
    }
}

/** A thin white bar with a round handle, 0 to 1. A tap jumps there, a finger drags it, and the page doesn't scroll meanwhile. */
@Composable
private fun FadeBar(at: Float, said: String, enabled: Boolean, move: (Float) -> Unit, done: () -> Unit) {
    val ink = P.colors.text
    val go by rememberUpdatedState(move); val end by rememberUpdatedState(done)
    Canvas(
        Modifier.fillMaxWidth().height(40.dp)
            .pointerInput(enabled) { if (enabled) detectTapGestures { go((it.x / size.width).coerceIn(0f, 1f)); end() } }
            .pointerInput(enabled) {
                if (enabled) detectHorizontalDragGestures(onDragEnd = { end() }, onDragCancel = { end() }) { change, _ -> change.consume(); go((change.position.x / size.width).coerceIn(0f, 1f)) }
            }
            .semantics {
                contentDescription = "Crossfade"
                stateDescription = said
                progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(at, 0f..1f, 11)
                if (enabled) setProgress { v -> go(v.coerceIn(0f, 1f)); end(); true }
            },
    ) {
        val h = 5.dp.toPx(); val r = 8.5.dp.toPx(); val y = size.height / 2
        val x = r + (size.width - 2 * r) * at
        drawRoundRect(ink.copy(alpha = 0.2f), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(ink, Offset(0f, y - h / 2), Size(x, h), CornerRadius(h / 2))
        drawCircle(ink, r, Offset(x, y))
    }
}

/** The colour a song's cover glows in, or null until it is known. */
@Composable
private fun rememberCoverHue(vm: MainViewModel, song: SongEntity?): Color? = androidx.compose.runtime.produceState<Color?>(null, song?.id) {
    value = song?.let { vm.art(it, 160) }?.let { b ->
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { com.skarif.kairos.ui.components.coverTints(android.graphics.Bitmap.createScaledBitmap(b, 32, 32, true).asImageBitmap()).a }.getOrNull()
        }
    }
}.value

private fun Color.turned(by: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[0] = (hsv[0] + by) % 360
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
fun SleepTimerSheet(vm: MainViewModel, onBack: () -> Unit) {
    KairosSheet(onBack) { close ->
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mixedHeadline("Sleep " to false, "timer" to true), Modifier.weight(1f), style = T.h1.copy(fontSize = 34.sp), color = P.colors.text)
                CircleButton(Ic.Close, "Close", close)
            }
            SleepTimerBody(vm, close)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepTimerBody(vm: MainViewModel, close: () -> Unit) {
    val c = P.colors
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Starts from what was used last time.
    var minutes by remember { mutableIntStateOf(settings.sleepMinutes) }
    var songs by remember { mutableIntStateOf(settings.sleepSongs.coerceAtLeast(1)) }
    var songMode by remember { mutableStateOf(settings.sleepSongs > 0) }
    var fade by remember { mutableStateOf(settings.sleepFade) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleep.active) { while (sleep.active) { nowMs = System.currentTimeMillis(); delay(1000) } }
    val clock = DateFormat.getTimeInstance(DateFormat.SHORT)
    fun songLine(n: Int) = if (n == 1) "Stops when ${cur?.title ?: "this song"} ends" else "Stops after this song and ${n - 1} more"

    if (sleep.active) {
        HeroCard { heroFg ->
            val text = when {
                sleep.endOfSong -> "End of song"
                sleep.bySongs -> "${sleep.songsLeft} songs"
                else -> formatTime((sleep.endsAt - nowMs).coerceAtLeast(0))
            }
            Text(text, style = T.big, color = heroFg)
            Text(
                if (sleep.bySongs) songLine(sleep.songsLeft) else "Music stops at ${clock.format(Date(sleep.endsAt))}",
                style = T.smallStrong, color = heroFg,
            )
        }
        if (!sleep.bySongs) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("+5 min", { vm.extendSleep(5) }, modifier = Modifier.weight(1f))
                Pill("+15 min", { vm.extendSleep(15) }, modifier = Modifier.weight(1f))
            }
        }
        Pill("Cancel timer", { vm.cancelSleep(); close() }, accent = true, big = true, modifier = Modifier.fillMaxWidth())
    } else {
        Segmented(listOf("Minutes", "Songs"), if (songMode) 1 else 0, { songMode = it == 1 })
        // Which way the number rolls: up when you add, down when you take away.
        val dir = remember { intArrayOf(1) }
        HeroCard { heroFg ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleButton(Ic.Minus, if (songMode) "One song less" else "Five minutes less", {
                    dir[0] = -1
                    if (songMode) songs = (songs - 1).coerceAtLeast(1) else minutes = (minutes - 5).coerceAtLeast(5)
                }, size = 44.dp, container = if (P.colors.dark) P.colors.chip else Color.White, content = P.colors.text)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(
                        targetState = if (songMode) (if (songs == 1) "End of song" else "$songs songs") else "$minutes min",
                        transitionSpec = {
                            val up = dir[0] > 0
                            (fadeIn(Motion.fadeIn()) +
                                slideInVertically(Motion.snappy()) { if (up) it / 2 else -it / 2 })
                                .togetherWith(fadeOut(Motion.fadeOut()) +
                                    slideOutVertically(Motion.snappy()) { if (up) -it / 2 else it / 2 })
                        },
                        label = "sleepMinutes",
                    ) { label -> Text(label, style = T.big, color = heroFg) }
                    Text(
                        if (songMode) songLine(songs)
                        else "Music stops at ${clock.format(Date(System.currentTimeMillis() + minutes * 60_000L))}",
                        style = T.smallStrong, color = heroFg,
                    )
                }
                CircleButton(Ic.Plus, if (songMode) "One song more" else "Five minutes more", {
                    dir[0] = 1
                    if (songMode) songs = (songs + 1).coerceAtMost(20) else minutes = (minutes + 5).coerceAtMost(180)
                }, size = 44.dp, container = if (P.colors.dark) P.colors.chip else Color.White, content = P.colors.text)
            }
            PillMeter(if (songMode) songs.coerceAtMost(12) else (minutes / 5).coerceAtMost(12), 12, heroFg)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (songMode) {
                listOf(1, 2, 3, 5, 10).forEach { n -> Pill(if (n == 1) "End of song" else "$n songs", { songs = n }, selected = songs == n) }
            } else {
                listOf(15, 30, 45, 60, 90, 120).forEach { m -> Pill("$m min", { minutes = m }, selected = minutes == m) }
            }
        }
        ToggleRow(
            "Fade out", fade, { fade = it },
            if (songMode) "Gently lower the volume over the last seconds of the last song" else "Gently lower the volume over the last minute",
        )
        Pill("Start timer", {
            if (songMode) vm.startSleepSongs(songs, fade) else vm.startSleep(minutes, fade)
            close()
        }, accent = true, big = true, icon = Ic.Clock, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun SortSheet(vm: MainViewModel, onBack: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val labels = when (s.songSort) {
        SongSort.DATE_ADDED -> listOf("Newest first", "Oldest first")
        SongSort.LENGTH -> listOf("Shortest first", "Longest first")
        SongSort.MOST_PLAYED -> listOf("Most played first", "Least played first")
        else -> listOf("A to Z", "Z to A")
    }
    // Date added and Most played read naturally newest/most first, so "first" option = descending there.
    val naturalDesc = s.songSort == SongSort.DATE_ADDED || s.songSort == SongSort.MOST_PLAYED
    val selectedIndex = if (s.sortDescending == naturalDesc) 0 else 1

    KairosSheet(onBack) { close ->
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mixedHeadline("Sort " to false, "songs" to true), Modifier.weight(1f), style = T.h1.copy(fontSize = 34.sp), color = c.text)
                CircleButton(Ic.Close, "Close", close)
            }
            SongSort.entries.forEach { o ->
                RadioCard(o.label, "", s.songSort == o, {
                    vm.updateSettings { it.copy(songSort = o, sortDescending = o == SongSort.DATE_ADDED || o == SongSort.MOST_PLAYED) }
                })
            }
            Segmented(labels, selectedIndex, { i -> vm.updateSettings { it.copy(sortDescending = if (i == 0) naturalDesc else !naturalDesc) } })
            // Only the songs whose cover is mostly this colour; the chosen dot again shows all.
            val colour by vm.libraryColour.collectAsStateWithLifecycle()
            Text("Cover colour", Modifier.padding(top = 4.dp), style = T.title, color = c.text)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                com.skarif.kairos.data.CoverColour.entries.forEach { col ->
                    val on = col == colour
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .selectable(on, role = Role.RadioButton) { vm.libraryColour.value = if (on) null else col }
                            .semantics { contentDescription = "${col.label} covers" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp).then(if (on) Modifier.border(2.dp, c.text, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (on) 26.dp else 28.dp).clip(CircleShape).background(Color(col.swatch)))
                        }
                    }
                }
            }
            Pill("Done", close, accent = true, big = true, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The queue row being dragged: which one, where it started, how far it has moved. */
@Stable
internal class QueueDrag {
    /** Stable key of the row being dragged (see [stableQueueKeys]); null when nothing is. */
    var key by mutableStateOf<String?>(null)
    var fromPos = -1
    var offset by mutableFloatStateOf(0f)
    var rowPx = 1f
    /** The queue as it was when the drag began: the rows keep this order until the drop has landed. */
    var frozen by mutableStateOf<List<QueueEntry>?>(null)
    var frozenKeys: List<String> = emptyList()
    var frozenPos = 0
    /** The finger is up and the row is gliding into its slot. */
    var settling = false
    /** The position the row would land on if dropped now. */
    fun target(gapPx: Float, size: Int): Int =
        (fromPos + round(offset / (rowPx + gapPx)).toInt()).coerceIn(0, (size - 1).coerceAtLeast(0))
    /**
     * Keeps the rows' own slide animation off for a moment after a drop. If it came back in the same
     * frame as the new order, the list would take every moved row for one arriving from off screen:
     * they would vanish and fly in from the bottom.
     */
    var landing by mutableStateOf(false)
        private set

    /** Ends the drag: the rows show the live queue again, already in place. */
    suspend fun land() {
        landing = true
        key = null; fromPos = -1; offset = 0f; frozen = null; settling = false
        // The first wait returns before that frame is laid out; the second, once the new order has been.
        withFrameNanos { }
        withFrameNanos { }
        landing = false
    }
}

/** How a queue row slides to a new place by itself. Off while a drag is on: rows are already being moved by hand. */
internal fun LazyItemScope.queueRowMotion(drag: QueueDrag): Modifier =
    if (drag.key != null || drag.landing) Modifier else Modifier.animateItem()
