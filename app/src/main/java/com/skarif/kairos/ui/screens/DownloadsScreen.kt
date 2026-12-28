package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.topGlow
import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.theme.OnTop
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.DownloadShelf
import com.skarif.kairos.data.DownloadSort
import com.skarif.kairos.data.PhoneSaver
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.ui.DownloadHold
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.OnlineFeatures
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PlayActionsRow
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.ShareBar
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline

private const val SONGS = 0
private const val QUEUE = 1
private const val IN_KAIROS = 0
private const val ON_PHONE = 1
private const val VIDEOS = 2
private val KINDS = listOf("In Kairos", "On phone", "Videos")

/** Every downloaded song: what is on its way, what didn't work, and what is saved, with ways to find and clear it. */
@Composable
fun DownloadsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenNowPlaying: () -> Unit, o: OnlineFeatures = vm.onlineUi) {
    val c = P.colors
    val downloads by o.downloads.collectAsStateWithLifecycle()
    val busy by o.downloading.collectAsStateWithLifecycle()
    val going by o.downloadingSongs.collectAsStateWithLifecycle()
    val hold by o.downloadHold.collectAsStateWithLifecycle()
    val failed by o.failedDownloads.collectAsStateWithLifecycle()
    val info by o.downloadInfo.collectAsStateWithLifecycle()
    val lastPlayed by o.lastPlayed.collectAsStateWithLifecycle()
    val withVideo by o.downloadedVideoIds.collectAsStateWithLifecycle()
    val videosOnPhone by o.videoToPhoneIds.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    // Songs saved to the phone (M4A files in Music/Kairos), as the library sees them.
    val library by vm.songs.collectAsStateWithLifecycle()
    val onPhone = remember(library) {
        val dir = "${Environment.DIRECTORY_MUSIC}/${PhoneSaver.FOLDER}"
        library.filter { !it.isOnline && it.folder.trimEnd('/').equals(dir, ignoreCase = true) }
    }
    LaunchedEffect(Unit) { o.refreshDownloads() }

    // One kind at a time, picked at the top: inside Kairos, M4A files on the phone, or with video.
    var kind by rememberSaveable { mutableIntStateOf(IN_KAIROS) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(DownloadSort.NEWEST) }
    val videos = remember(downloads, withVideo) { downloads.filter { it.id in withVideo } }
    val all = when (kind) { IN_KAIROS -> downloads; ON_PHONE -> onPhone; else -> videos }
    val shown = remember(all, query, sort, info, lastPlayed) { DownloadShelf.arrange(all, query, sort, info, lastPlayed) }
    val stale = remember(downloads, info, lastPlayed) { DownloadShelf.stale(downloads, info, lastPlayed, System.currentTimeMillis()) }
    fun bytesOf(songs: List<SongEntity>) = songs.sumOf { s ->
        when (kind) {
            IN_KAIROS -> info[s.id]?.bytes ?: 0L
            ON_PHONE -> s.sizeBytes
            else -> info[s.id]?.videoBytes ?: 0L
        }
    }

    val picked = remember { mutableStateListOf<Long>() }
    var selecting by remember { mutableStateOf(false) }
    fun endSelection() { picked.clear(); selecting = false }
    fun select(songs: List<SongEntity>) { picked.clear(); picked.addAll(songs.map { it.id }); selecting = true }
    // A song that left the list can't stay picked.
    LaunchedEffect(shown) { val ids = shown.mapTo(HashSet()) { it.id }; picked.retainAll { it in ids } }
    BackHandler(selecting) { endSelection() }

    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    var removing by remember { mutableStateOf<List<SongEntity>?>(null) }
    // Only "Remove all downloads" also stops what is still on its way; picking every song doesn't.
    var removingAll by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    var freeing by remember { mutableStateOf(false) }

    // Three pages instead of one long one: what you have, what's on its way, and room and settings.
    var tab by rememberSaveable { mutableIntStateOf(if (o.downloadingSongs.value.isNotEmpty() && o.downloadedIds.value.isEmpty()) QUEUE else SONGS) }
    val waiting = going.size + failed.size
    val list = rememberLazyListState()
    LaunchedEffect(tab) { list.scrollToItem(0) }
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = (if (selecting) 180.dp else 40.dp) + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline("Your " to false, "downloads" to true), onBack, name = "Downloads") {
                    Segmented(listOf("Songs", if (waiting > 0) "Queue · $waiting" else "Queue", "Storage"), tab, { tab = it; endSelection() }, Modifier.fillMaxWidth())
                }
            }
            when (tab) {
                SONGS -> {
                    item(key = "kind") {
                        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Whatever tab you're on, a running download is one tap away.
                            if (going.isNotEmpty()) QueueStrip(o, going.size, hold) { tab = QUEUE }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KINDS.forEachIndexed { i, k -> Pill(k, { kind = i; endSelection() }, accent = kind == i, small = true) }
                            }
                            if (all.isNotEmpty()) {
                                SearchField(query, { query = it }, "Search ${countLabel(all.size, "song")}", height = 52.dp)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill(sort.label, { sorting = true }, icon = Ic.Sort)
                                    if (!selecting && shown.isNotEmpty()) Pill("Select", { picked.clear(); selecting = true }, icon = Ic.SelectMany)
                                    Text(
                                        DownloadShelf.size(bytesOf(shown)), Modifier.weight(1f), style = T.num, color = c.muted,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                    )
                                }
                            }
                            if (shown.isNotEmpty() && !selecting) PlayActionsRow(
                                { vm.play(shown, 0, KINDS[kind]); onOpenNowPlaying() },
                                { vm.shuffle(shown, from = KINDS[kind]); onOpenNowPlaying() },
                            )
                            if (kind == VIDEOS && videosOnPhone.isNotEmpty()) Text(
                                "${videosOnPhone.size} more saved as MP4 in Movies/${PhoneSaver.FOLDER}: open those in your gallery.", style = T.small, color = c.muted,
                            )
                        }
                    }
                    if (shown.isEmpty()) item(key = "kind-empty") {
                        if (all.isNotEmpty()) EmptyState(Ic.Search, "No match", "None of these songs match \"${query.trim()}\".", action = "Clear search", onAction = { query = "" })
                        else EmptyState(
                            if (kind == VIDEOS) Ic.Video else Ic.DownArrow, "Nothing here yet",
                            when (kind) {
                                IN_KAIROS -> "Hold an online song and tap Download, or use Download on an album or playlist."
                                ON_PHONE -> "Choose Save to phone from a song's Download button."
                                else -> "Choose Audio + video from a song's Download button."
                            },
                        )
                    }
                    itemsIndexed(shown, key = { _, s -> "k$kind-${s.id}" }) { i, s ->
                        Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) {
                            val toggle = { if (s.id in picked) picked.remove(s.id) else picked.add(s.id); Unit }
                            val bytes = bytesOf(listOf(s))
                            SongRow(
                                s, s.id == nowSongId, vm, favourite = s.id in favs, sayOnline = false,
                                onLongClick = { if (selecting) toggle() else actionsFor = s },
                                selected = if (selecting) s.id in picked else null,
                                note = if (bytes > 0) DownloadShelf.size(bytes) else null,
                            ) {
                                if (selecting) toggle() else { vm.play(shown, i, KINDS[kind]); onOpenNowPlaying() }
                            }
                        }
                    }
                }
                QUEUE -> {
                    if (waiting == 0) item(key = "queue-empty") { EmptyState(Ic.Check, "All done", "Songs you download show up here while they're on their way.") }
                    if (going.isNotEmpty()) {
                        item(key = "going-h") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.padding(horizontal = 18.dp)) { QueueCard(vm, o, busy, hold) }
                                SectionTitle(
                                    "Up next", action = if (going.size > 1) "Cancel all" else null,
                                    onAction = { going.forEach(o::cancelDownload) }, count = going.size,
                                )
                            }
                        }
                        itemsIndexed(going, key = { _, s -> "g${s.id}" }) { i, s ->
                            Box(Modifier.animateItem()) { DownloadingRow(vm, o, s, busy[s.id] ?: 0f, hold, canGoNext = i > 0 && (busy[s.id] ?: 0f) <= 0f) }
                        }
                    }
                    if (failed.isNotEmpty()) {
                        item(key = "failed-h") {
                            SectionTitle(
                                "Didn't download", action = if (failed.size > 1) "Retry all" else null,
                                onAction = { o.retryDownloads(failed.mapTo(HashSet()) { it.song.id }) }, count = failed.size,
                            )
                        }
                        items(failed, key = { "f${it.song.id}" }) { f -> Box(Modifier.animateItem()) { FailedRow(vm, o, f) } }
                    }
                }
                else -> {
                    item(key = "storage") {
                        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            StorageCard(o, downloads.size, onFreeUp = { freeing = true }.takeIf { downloads.isNotEmpty() })
                            OnTop { Column(Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Download settings", style = T.h2, color = c.text)
                                DownloadOptions(vm)
                            } }
                        }
                    }
                }
            }
        }
        CompactTitleBar("Downloads", list)
        AnimatedVisibility(
            selecting, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            val songs = shown.filter { it.id in picked }
            SelectionBar(
                vm, songs, shown.size,
                onSelectAll = { select(shown) }, onClear = ::endSelection,
                // Files on the phone belong to the phone: they are deleted from the song's own menu or a file app.
                onRemove = if (kind == ON_PHONE) null else ({ removing = songs }),
                modifier = Modifier.padding(bottom = 12.dp + navBarBottom() + LocalBottomClearance.current),
            )
        }
    }

    actionsFor?.let { s -> SongActionsDialog(vm, s, onOpenAlbum = {}, onSelect = { select(listOf(s)) }) { actionsFor = null } }
    if (sorting) ActionSheet(
        title = "Sort downloads",
        groups = listOf(DownloadSort.entries.map { by -> SheetAction(by.label, if (by == sort) Ic.Check else null, selected = by == sort) { sort = by } }),
        onDismiss = { sorting = false },
    )
    if (freeing) FreeUpSheet(
        stale = stale, staleBytes = stale.sumOf { info[it.id]?.bytes ?: 0L },
        videos = videos, videoBytes = videos.sumOf { info[it.id]?.videoBytes ?: 0L },
        onReview = { songs, k, by -> tab = SONGS; kind = k; query = ""; sort = by; select(songs) },
        onRemoveAll = { tab = SONGS; kind = IN_KAIROS; removingAll = true; removing = downloads },
        onDismiss = { freeing = false },
    )
    removing?.let { songs ->
        val onlyVideo = kind == VIDEOS
        val what = countLabel(songs.size, if (onlyVideo) "video" else "download")
        ConfirmDialog(
            "Remove $what?",
            "This frees ${DownloadShelf.size(bytesOf(songs))}. " +
                if (onlyVideo) "The songs stay downloaded; only their music videos go."
                else "${if (songs.size == 1) "It" else "They"} will need a connection again. Favourites and playlists keep ${if (songs.size == 1) "it" else "them"}, and files saved to the phone stay." +
                    if (removingAll && going.isNotEmpty()) " Downloads still on their way are cancelled too." else "",
            confirm = "Remove", dismiss = "Keep",
            onConfirm = {
                when {
                    onlyVideo -> o.removeVideos(songs)
                    removingAll -> o.removeAllDownloads()
                    else -> o.removeDownloads(songs)
                }
                removing = null; removingAll = false
            },
            onDismiss = { removing = null; removingAll = false },
        )
    }
}

/** How much room downloads take, split into music and video, and what is left on the phone. */
@Composable
private fun StorageCard(o: OnlineFeatures, songs: Int, onFreeUp: (() -> Unit)?) {
    val c = P.colors
    val total by o.downloadBytes.collectAsStateWithLifecycle()
    val free by o.freeBytes.collectAsStateWithLifecycle()
    val info by o.downloadInfo.collectAsStateWithLifecycle()
    val video = info.values.sumOf { it.videoBytes }
    val audio = (total - video).coerceAtLeast(0)
    val videoColor = c.accent.copy(alpha = 0.4f)
    OnTop { Column(Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(DownloadShelf.size(total), style = T.h2, color = c.text)
                Text("${countLabel(songs, "song")} in Kairos" + if (free > 0) " · ${DownloadShelf.size(free)} free" else "", style = T.small, color = c.muted)
            }
            if (onFreeUp != null) Pill("Free up space", onFreeUp)
        }
        if (total > 0) {
            Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(c.line)) {
                if (audio > 0) Box(Modifier.weight(audio.toFloat()).fillMaxHeight().background(c.accent))
                if (video > 0) Box(Modifier.weight(video.toFloat()).fillMaxHeight().background(videoColor))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(c.accent, "Music ${DownloadShelf.size(audio)}")
                if (video > 0) Legend(videoColor, "Video ${DownloadShelf.size(video)}")
            }
        }
    } }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, style = T.small, color = P.colors.muted)
    }
}

/** One line on the Songs tab while something downloads; a tap opens the queue. */
@Composable
private fun QueueStrip(o: OnlineFeatures, count: Int, hold: DownloadHold, onOpen: () -> Unit) {
    if (onNightPage()) { OnTop { QueueStrip(o, count, hold, onOpen) }; return }
    val c = P.colors
    val busy by o.downloading.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxWidth().cardClick("Open the queue", shape = Shapes.item) { onOpen() }.background(com.skarif.kairos.ui.components.frostedWhite(c.card)).topGlow().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (hold) {
                    DownloadHold.NONE -> "Downloading ${countLabel(count, "song")}"
                    DownloadHold.PAUSED -> "${countLabel(count, "download")} paused"
                    DownloadHold.OFFLINE -> "${countLabel(count, "download")} waiting for a connection"
                    DownloadHold.WIFI -> "${countLabel(count, "download")} waiting for Wi-Fi"
                },
                Modifier.weight(1f), style = T.title, color = c.text,
            )
            Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(16.dp))
        }
        ShareBar(if (busy.isEmpty()) 0f else busy.values.sum() / busy.size, if (hold == DownloadHold.NONE) c.accent else c.muted, height = 4.dp)
    }
}

/** The batch as a whole: how far it is, why it's waiting if it is, and Pause. */
@Composable
private fun QueueCard(vm: MainViewModel, o: OnlineFeatures, busy: Map<Long, Float>, hold: DownloadHold) {
    val c = P.colors
    // Finished songs leave the busy map, so the biggest the queue has been is remembered, and the bar
    // counts finished songs as full.
    var peak by remember { mutableIntStateOf(0) }
    LaunchedEffect(busy.size) { peak = if (busy.isEmpty()) 0 else maxOf(peak, busy.size) }
    val batch = maxOf(peak, busy.size)
    val finished = batch - busy.size
    val overall = if (batch == 0) 0f else ((finished + busy.values.sum()) / batch).coerceIn(0f, 1f)
    OnTop { Column(Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    when (hold) {
                        DownloadHold.NONE -> "Downloading"
                        DownloadHold.PAUSED -> "Paused"
                        DownloadHold.OFFLINE -> "Waiting for a connection"
                        DownloadHold.WIFI -> "Waiting for Wi-Fi"
                    },
                    style = T.title, color = c.text,
                )
                Text("$finished of $batch done · ${(overall * 100).toInt()}%", style = T.small, color = c.muted)
            }
            val paused = hold == DownloadHold.PAUSED
            Pill(if (paused) "Resume" else "Pause", { o.pauseDownloads(!paused) }, accent = paused, icon = if (paused) Ic.Play else Ic.Pause)
        }
        ShareBar(overall, if (hold == DownloadHold.NONE) c.accent else c.muted)
        if (hold == DownloadHold.WIFI) Pill(
            "Use mobile data", { vm.updateSettings { it.copy(downloadWifiOnly = false) }; vm.notify("Wi-Fi only is off. Turn it on again in Settings > Online") }, small = true,
        )
    } }
}

/** A song that is waiting or downloading: cover, title, a progress bar with its percentage, and what can be done with it. */
@Composable
private fun DownloadingRow(vm: MainViewModel, o: OnlineFeatures, song: SongEntity, progress: Float, hold: DownloadHold, canGoNext: Boolean) {
    val c = P.colors
    val pct = (progress * 100).toInt()
    val status = when {
        progress <= 0f -> "Waiting"
        hold == DownloadHold.PAUSED -> "Paused at $pct%"
        else -> "$pct%"
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SongArt(vm, song, 46.dp, corner = 14.dp)
        Column(
            Modifier.weight(1f).padding(start = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = "${song.title}, ${if (progress <= 0f) "waiting to download" else "$pct percent downloaded"}" },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(song.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(song.artist, Modifier.weight(1f, fill = false), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(status, style = T.smallStrong, color = if (progress <= 0f || hold != DownloadHold.NONE) c.muted else c.accent, maxLines = 1)
            }
            ShareBar(progress, if (hold == DownloadHold.NONE) c.accent else c.muted, height = 4.dp)
        }
        if (canGoNext) CircleButton(Ic.Up, "Download ${song.title} next", { o.downloadNext(song) }, size = 40.dp, container = c.tint, content = c.text)
        CircleButton(Ic.Close, "Cancel download of ${song.title}", { o.cancelDownload(song) }, size = 40.dp, container = c.tint, content = c.text)
    }
}

/** A download that didn't work: why, and Try again. */
@Composable
private fun FailedRow(vm: MainViewModel, o: OnlineFeatures, f: OnlineFeatures.FailedDownload) {
    val c = P.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SongArt(vm, f.song, 46.dp, corner = 14.dp)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(f.song.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(f.reason, style = T.small, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        CircleButton(Ic.Refresh, "Try ${f.song.title} again", { o.retryDownloads(setOf(f.song.id)) }, size = 40.dp, container = c.accent, content = c.onAccent)
        CircleButton(Ic.Close, "Dismiss ${f.song.title}", { o.dismissFailed(setOf(f.song.id)) }, size = 40.dp, container = c.tint, content = c.text)
    }
}

/**
 * Ways to get room back. Nothing is deleted from here: each one selects the songs on the page, so they
 * can be looked over first.
 */
@Composable
private fun FreeUpSheet(
    stale: List<SongEntity>, staleBytes: Long, videos: List<SongEntity>, videoBytes: Long,
    onReview: (List<SongEntity>, Int, DownloadSort) -> Unit, onRemoveAll: () -> Unit, onDismiss: () -> Unit,
) = ActionSheet(
    title = "Free up space",
    subtitle = "Pick a group, look it over, then remove",
    groups = listOf(
        listOf(
            if (stale.isEmpty()) SheetAction("Nothing gathering dust", Ic.Clock, subtitle = "Every song is new or was played in the last ${DownloadShelf.STALE_DAYS} days")
            else SheetAction("Not played in ${DownloadShelf.STALE_DAYS} days", Ic.Clock, subtitle = "${countLabel(stale.size, "song")} · ${DownloadShelf.size(staleBytes)}") {
                onReview(stale, IN_KAIROS, DownloadSort.LEAST_PLAYED)
            },
        ) + listOfNotNull(
            if (videos.isEmpty()) null
            else SheetAction("Music videos", Ic.Video, subtitle = "${countLabel(videos.size, "video")} · ${DownloadShelf.size(videoBytes)}. The songs stay") {
                onReview(videos, VIDEOS, DownloadSort.LARGEST)
            },
        ),
        listOf(SheetAction("Remove all downloads", Ic.Trash, destructive = true) { onRemoveAll() }),
    ),
    onDismiss = onDismiss,
)
