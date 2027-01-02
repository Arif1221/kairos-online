package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import kotlin.math.pow
import androidx.compose.ui.graphics.compositeOver
import com.skarif.kairos.ui.components.soundDoodle
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.isRadio
import com.skarif.kairos.ui.player.LocalPlayer
import com.skarif.kairos.ui.components.frosted
import com.skarif.kairos.ui.components.CompactTitleBar
import androidx.compose.foundation.ScrollState
import com.skarif.kairos.ui.components.depth
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.togetherWith
import com.skarif.kairos.ui.Notice
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import com.skarif.kairos.ui.components.LocalHeaderPull
import androidx.compose.foundation.basicMarquee
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.skarif.kairos.ui.motion.staggerIn
import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.coverEdge
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.setProgress
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.toShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ripple
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.style.TextAlign
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.ui.PlaylistSort
import com.skarif.kairos.ui.PlaylistUi
import com.skarif.kairos.ui.components.SceneSeek
import com.skarif.kairos.ui.components.WaveformSeek
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.motion.Swipe
import com.skarif.kairos.ui.theme.LocalCoverShape
import com.skarif.kairos.ui.theme.Radius
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay

/** Album art for a song, loaded off the main thread and cached. */
@Composable
fun SongArt(vm: MainViewModel, song: SongEntity?, size: Dp, modifier: Modifier = Modifier, corner: Dp = 16.dp, large: Boolean = false) {
    val c = P.colors
    // Mono: covers are near-square everywhere (round ones, like artists, stay round).
    @Suppress("NAME_SHADOWING")
    val corner = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO && corner < size / 2) minOf(corner, 3.dp) else corner
    // A cached picture shows on the first frame, so lists and sheets don't flash the placeholder.
    // Large art at the size it is shown: a 150 dp card needs ~410 px, and a 720 px cover there was
    // 3x the decode and GPU upload, and filled the cover cache so scrolling back loaded them again.
    val px = if (!large) 160 else if (with(LocalDensity.current) { size.roundToPx() } <= 480) 480 else 720
    val first = song?.let { vm.cachedArt(it, px) }
    val bmp by produceState<Bitmap?>(first, song?.id, px) {
        value = song?.let { vm.art(it, px) }
    }
    // The picture fades in over the placeholder (and between covers) instead of popping in.
    // A cached picture is there on the first frame, so it never animates.
    val shape = LocalCoverShape.current.toShape(corner)
    Crossfade(
        bmp, modifier.size(size).then(if (corner > 0.dp) Modifier.depth(shape, (size / 8).coerceAtMost(14.dp)) else Modifier).clip(shape).then(if (corner > 0.dp) Modifier.coverEdge(shape) else Modifier),
        animationSpec = tween(220), label = "songArt",
    ) { img ->
        if (img != null) {
            Image(remember(img) { img.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(c.tint), contentAlignment = Alignment.Center) {
                Icon(Ic.Music, null, tint = c.muted, modifier = Modifier.size(size / 2.6f))
            }
        }
    }
}

/** Material's text field with the song's accent, which its own colour scheme doesn't have. */
@Composable
internal fun fieldColors() = P.colors.accent.let { androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = it, cursorColor = it, focusedLabelColor = it) }

/** Like [rememberCover], but a cached cover shows on the very first frame, with no flash of the old one. */
@Composable
fun rememberCoverNow(vm: MainViewModel, song: SongEntity?): ImageBitmap? {
    val loaded by produceState<Pair<Long, Bitmap?>?>(null, song?.id) { value = song?.let { it.id to vm.cover(it) } }
    val bmp = song?.let { vm.cachedCover(it) ?: loaded?.takeIf { l -> l.first == it.id }?.second }
    return remember(bmp) { bmp?.asImageBitmap() }
}

/** Large cover image used by heroes. */
@Composable
fun rememberCover(vm: MainViewModel, song: SongEntity?): ImageBitmap? {
    // Straight from the memory cache when it's there, so cards coming back on screen don't pop in.
    return rememberCoverNow(vm, song)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: SongEntity,
    playing: Boolean,
    vm: MainViewModel,
    number: Int? = null,
    onLongClick: (() -> Unit)? = null,
    swipe: Boolean = true,
    /** Pass from the list's screen so a long list doesn't collect favourites once per row. */
    favourite: Boolean? = null,
    /** Non-null while the list is selecting: shows a tick circle, and taps toggle. */
    selected: Boolean? = null,
    /** False where the whole list is online already, so each row needn't repeat it. */
    sayOnline: Boolean = true,
    /** Something this list is about, after the artist (a download's size). */
    note: String? = null,
    onClick: () -> Unit,
) {
    if (selected != null) {
        SongRowContent(song, playing, vm, number, onLongClick, onClick, selected, sayOnline, note)
    } else if (swipe) {
        val fav = favourite ?: (song.id in vm.favorites.collectAsStateWithLifecycle().value)
        SwipeActions(
            "Play next", Ic.Queue, { vm.playNext(listOf(song)) },
            if (fav) "Unfavourite" else "Favourite", if (fav) Ic.Heart else Ic.HeartFilled, { vm.toggleFavorite(song.id) },
        ) { SongRowContent(song, playing, vm, number, onLongClick, onClick, sayOnline = sayOnline, note = note) }
    } else {
        SongRowContent(song, playing, vm, number, onLongClick, onClick, sayOnline = sayOnline, note = note)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRowContent(song: SongEntity, playing: Boolean, vm: MainViewModel, number: Int?, onLongClick: (() -> Unit)?, onClick: () -> Unit, selected: Boolean? = null, sayOnline: Boolean = true, note: String? = null) {
    val c = P.colors
    // The highlight and its text colours ease in and out as the song starts and stops.
    // The playing song: Kairos fills it with the album colour; Lime only lights its title and its play disc;
    // Midnight only lights its title in the album colour, on black.
    val template = P.style.template
    // Mono: the reference's "Up next" rows: a small square cover, a bold title, a grey artist, the length; the playing one is a light grey band.
    val mono = template == com.skarif.kairos.data.AppTemplate.MONO
    // Stage: no band; the playing row keeps its colours and shows three small white bars for its length.
    val stage = template == com.skarif.kairos.data.AppTemplate.STAGE
    // Lime: a big rounded cover, "By artist", and a round play disc instead of the length, like its reference's My Music.
    val lime = template == com.skarif.kairos.data.AppTemplate.LIME
    val playFg = when (template) { com.skarif.kairos.data.AppTemplate.MIDNIGHT, com.skarif.kairos.data.AppTemplate.LIME -> c.accent; com.skarif.kairos.data.AppTemplate.MONO, com.skarif.kairos.data.AppTemplate.STAGE -> c.text; else -> c.onAccent }
    val playBg = when (template) { com.skarif.kairos.data.AppTemplate.MIDNIGHT, com.skarif.kairos.data.AppTemplate.STAGE, com.skarif.kairos.data.AppTemplate.LIME -> Color.Transparent; com.skarif.kairos.data.AppTemplate.MONO -> c.chip; else -> c.accent }
    val fg by animateColorAsState(if (playing) playFg else c.text, tween(260), label = "rowFg")
    val sub by animateColorAsState(if (playing) playFg.copy(alpha = 0.8f) else c.muted, tween(260), label = "rowSub")
    val rowBg by animateColorAsState(if (playing) playBg else playBg.copy(alpha = 0f), tween(260), label = "rowBg")
    // Same press as buttons and cards (down instantly, bounce back), a little smaller for a full-width row.
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .pressScale(interaction, 0.97f)
            .clip(Shapes.item)
            .background(rowBg)
            .combinedClickable(
                interactionSource = interaction, indication = ripple(),
                role = if (selected != null) Role.Checkbox else Role.Button, onClickLabel = if (selected != null) "Select" else "Play", onClick = onClick,
                onLongClickLabel = "More options", onLongClick = onLongClick,
            )
            // 12 + 6: covers line up with the 18 dp page margin.
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (selected != null) {
            val tick by animateColorAsState(if (selected) c.accent else Color.Transparent, tween(160), label = "sel")
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(tick)
                    .then(if (selected) Modifier else Modifier.border(1.5.dp, c.muted, CircleShape)),
                contentAlignment = Alignment.Center,
            ) { if (selected) Icon(Ic.Check, "Selected", tint = c.onAccent, modifier = Modifier.size(15.dp)) }
        }
        if (number != null && stage) {
            // Stage: the rank in condensed type, then the cover, like its reference's Popular list.
            Text("$number", Modifier.width(20.dp), style = T.kicker.copy(fontSize = 22.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center), color = c.muted, maxLines = 1)
            SongArt(vm, song, 52.dp)
        } else if (number != null) {
            Text("$number", Modifier.width(26.dp).padding(start = 6.dp), style = T.small.copy(fontSize = 14.sp, fontFeatureSettings = "tnum"), color = fg, maxLines = 1)
        } else {
            if (lime) SongArt(vm, song, 64.dp, corner = 16.dp) else if (mono) SongArt(vm, song, 44.dp, corner = 2.dp) else SongArt(vm, song, 52.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(song.title, style = if (mono) T.rowTitle.copy(fontWeight = FontWeight.Bold) else T.title, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val tag = when {
                vm.onlineName == null -> null
                song.volume != ONLINE_VOLUME -> "Offline"
                song.isRadio -> "Live"
                song.isStream -> "Podcast"
                else -> (if (sayOnline) "Online · " else "") + if (song.album == "YouTube") "Video" else "Audio"
            }
            if (lime) Text(byLine(song.artist, listOfNotNull(tag, note).joinToString(" · ")), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else Text(
                listOfNotNull(song.artist, tag, note).joinToString(" · "),
                style = T.small, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (stage && playing) Row(Modifier.height(16.dp).semantics { contentDescription = "Playing" }, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            listOf(9.dp, 16.dp, 6.dp).forEach { h -> Box(Modifier.width(3.dp).height(h).clip(androidx.compose.foundation.shape.RoundedCornerShape(1.dp)).background(c.text)) }
        } else if (!song.isRadio && !lime) Text(formatTime(song.durationMs), style = T.num, color = if (playing) fg else c.muted)
        if (song.volume == ONLINE_VOLUME && vm.onlineName != null && !song.isStream) {
            DownloadButton(vm, song, 36.dp, content = if (playing) fg else c.muted)
        }
        if (lime && selected == null) PlayDisc(playing)
    }
}

/**
 * Long-press menu for a song, as an [ActionSheet]: quick actions on top, then what this place
 * allows (playlist or queue), then going places, the player's extras and the taste controls.
 * With [queueIndex] it acts on that queue entry instead (play it now, move it, remove it).
 */
@Composable
fun SongActionsDialog(
    vm: MainViewModel, song: SongEntity, onOpenAlbum: (Long) -> Unit, queueIndex: Int? = null,
    /** Set when opened from a playlist: (playlist id, position of this song in it). */
    inPlaylist: Pair<Long, Int>? = null,
    onOpenArtist: ((String) -> Unit)? = null,
    /** Extra rows, shown as their own group. */
    extra: List<SheetAction> = emptyList(),
    /** Rows needed less often, at the end. */
    more: List<SheetAction> = emptyList(),
    /** Lists that support it: start selecting songs, with this one picked. */
    onSelect: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val onlineNav = LocalOnlineNav.current
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val hidden by vm.hiddenIds.collectAsStateWithLifecycle()
    val snoozed by vm.snoozedIds.collectAsStateWithLifecycle()
    val excluded by vm.tasteExcluded.collectAsStateWithLifecycle()
    // Only the shuffle flag matters here; reading all of `now` rebuilt the menu on every play/pause or queue change.
    val nowState = vm.now.collectAsStateWithLifecycle()
    val shuffleOn by remember { derivedStateOf { nowState.value.shuffle } }
    val fav = song.id in favs

    val favAction = SheetAction(
        if (fav) "Favourited" else "Favourite", if (fav) Ic.HeartFilled else Ic.Heart, selected = fav,
    ) { vm.toggleFavorite(song.id) }
    val shareAction = SheetAction("Share", Ic.Share) { shareSong(ctx, song) }
    // Online songs: download to keep on the phone.
    val online = song.volume == ONLINE_VOLUME && vm.onlineName != null && !song.isStream
    // Download progress ticks many times a second; an offline song's menu doesn't need to hear it.
    val downloaded = if (online) vm.onlineUi.downloadedIds.collectAsStateWithLifecycle().value else emptySet<Long>()
    val downloading = if (online) vm.onlineUi.downloading.collectAsStateWithLifecycle().value else emptyMap<Long, Float>()
    val onPhone = song.id in (if (online) vm.onlineUi.savedToPhoneIds.collectAsStateWithLifecycle().value else emptySet<Long>())
    val downloadAction = when {
        !online -> null
        onPhone && song.id !in downloaded && song.id !in downloading ->
            SheetAction("On phone", Ic.Check, selected = true) { vm.notify("Saved in Music/${com.skarif.kairos.data.PhoneSaver.FOLDER}") }
        song.id in downloaded -> SheetAction("Downloaded", Ic.Check, selected = true) {
            vm.onlineUi.removeDownload(song)
            vm.notify("Removed the download of ${song.title}")
        }
        song.id in downloading -> SheetAction("${(downloading.getValue(song.id) * 100).toInt()}%  Cancel", Ic.Close) { vm.onlineUi.cancelDownload(song) }
        else -> SheetAction("Download", Ic.DownArrow) { vm.onlineUi.download(listOf(song)) }
    }

    val quick = if (queueIndex != null) listOfNotNull(
        SheetAction("Play now", Ic.Play) { vm.playQueueItem(queueIndex) },
        // Reordering follows the unshuffled order, so it is only offered with shuffle off.
        if (!shuffleOn) SheetAction("Play next", Ic.Queue) { vm.moveToNext(queueIndex) } else null,
        favAction, shareAction,
    ) else listOfNotNull(
        SheetAction("Play next", Ic.Queue) { vm.playNext(listOf(song)) },
        SheetAction("Add to queue", Ic.AddQueue) { vm.addToQueue(listOf(song)) },
        favAction, downloadAction ?: shareAction,
    )

    val here = buildList {
        if (onSelect != null) add(SheetAction("Select songs", Ic.SelectMany, onClick = onSelect))
        if (inPlaylist != null) {
            val (pid, pos) = inPlaylist
            val size = playlists.firstOrNull { it.id == pid }?.songs?.size ?: 0
            if (pos > 0) add(SheetAction("Move up", Ic.Up) { vm.moveInPlaylist(pid, pos, pos - 1) })
            if (pos < size - 1) add(SheetAction("Move down", Ic.DownArrow) { vm.moveInPlaylist(pid, pos, pos + 1) })
            add(SheetAction("Remove from this playlist", Ic.Trash, destructive = true) { vm.removeFromPlaylist(pid, pos) })
        }
        if (queueIndex != null) {
            if (!shuffleOn) add(SheetAction("Move to end of queue", Ic.Queue) { vm.moveToEnd(queueIndex) })
            add(SheetAction("Remove from queue", Ic.Trash, destructive = true) { vm.removeQueueItem(queueIndex) })
        }
    }

    val openPlayer = LocalOpenPlayer.current
    val go = buildList {
        if (!song.isStream) add(SheetAction("Start song radio", Ic.Radio) { vm.startRadio(song); openPlayer() })
        add(addToPlaylistAction(vm, playlists, listOf(song.id)))
        // Online songs: Download takes Share's quick slot (in the queue menu it goes here instead).
        if (downloadAction != null) add(if (queueIndex == null) shareAction else downloadAction)
        if (online && !onPhone && song.id !in downloading) {
            add(SheetAction("Save to phone (M4A)", Ic.Folder) { vm.onlineUi.saveToPhone(listOf(song)) })
        }
        if (song.volume == ONLINE_VOLUME) {
            // Online songs have no album or artist page in the library: open the artist's online page.
            artistsAction(splitArtists(song.artist).take(3)) { a -> onlineNav.artist("_", a) }?.let(::add)
        } else {
            add(SheetAction("Go to album", Ic.Disc) { onOpenAlbum(song.albumId) })
            if (onOpenArtist != null) artistsAction(splitArtists(song.artist), onOpenArtist)?.let(::add)
        }
    }

    // Like Spotify's hide and snooze: keeps the song out of mixes, shuffle-all and autoplay.
    val taste = buildList {
        if (song.id in hidden) add(SheetAction("Show in mixes again", Ic.EyeOff, selected = true) { vm.setHidden(song.id, false) })
        else add(SheetAction("Hide from mixes and autoplay", Ic.EyeOff) { vm.setHidden(song.id, true) })
        if (song.id in snoozed) add(SheetAction("Stop snoozing", Ic.Clock, selected = true) { vm.unsnooze(song.id) })
        else if (song.id !in hidden) add(SheetAction("Snooze for 30 days", Ic.Clock) { vm.snooze(song.id) })
        if (song.id in excluded) add(SheetAction("Use for recommendations again", Ic.Wave, selected = true) { vm.setTasteExcluded(song.id, false) })
        else add(SheetAction("Don't use for recommendations", Ic.Wave) { vm.setTasteExcluded(song.id, true) })
    }

    ActionSheet(
        title = song.title,
        subtitle = listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "),
        art = { SongArt(vm, song, 52.dp, corner = 12.dp) },
        quick = quick,
        // Three rows few people touch, behind one; it is lit while one of them is on.
        groups = listOf(here, extra, go, listOf(SheetAction("Mixes and recommendations", Ic.EyeOff, selected = taste.any { it.selected }, submenu = taste)) + more),
        onDismiss = onDismiss,
    )
}

/** The way to the song's artist, or with several to a page of them. */
private fun artistsAction(names: List<String>, open: (String) -> Unit): SheetAction? {
    val rows = names.map { a -> SheetAction("Go to $a", Ic.Person) { open(a) } }
    return if (rows.size > 1) SheetAction("Go to artist", Ic.Person, submenu = rows) else rows.firstOrNull()
}

/** "Add to playlist": opens the playlist picker (ticks, search, New playlist), as on Spotify. */
@Suppress("UNUSED_PARAMETER")
fun addToPlaylistAction(
    vm: MainViewModel,
    playlists: List<PlaylistUi>,
    songIds: List<Long>,
    exceptId: Long? = null,
) = SheetAction("Add to playlist", Ic.PlaylistAdd) { vm.pickPlaylist(songIds) }

/**
 * Room to leave at the bottom of a pushed page (not a tab) so its last item can scroll clear of
 * the mini player and its fade. 0 when no song is loaded. Provided by MainActivity.
 */
val LocalBottomClearance = compositionLocalOf { 0.dp }

/** The navigation bar's height, for lists that draw edge to edge instead of padding the screen. */
@Composable
fun navBarBottom(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Whether the full player is on screen (false while it is built but hidden). */
val LocalPlayerVisible = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(true) }

/**
 * Scrolls a long title, but only while the player is on screen. A marquee asks for a frame every
 * vsync; running it on the hidden, pre-built player kept the whole app drawing nonstop.
 */
@Composable
fun Modifier.liveMarquee(): Modifier =
    if (LocalPlayerVisible.current.value) basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000, repeatDelayMillis = 2500) else this

/**
 * Playback position that moves every frame while playing. The player reports it every 200 ms;
 * in between it is extrapolated from the frame clock, so anything driven by it glides.
 *
 * [step] (ms) is the smallest move worth showing. A progress line crosses a few pixels a second: redrawing the
 * player 60 or 120 times a second for it cost half a CPU core and showed nothing. Give such a line
 * [quarterPixelMs]; leave 0 (every frame) for what really moves, like word by word lyrics.
 */
@Composable
fun rememberLivePosition(vm: MainViewModel, step: Long = 0L): State<Long> {
    // Nothing here is read during composition except "playing" and "visible": the position (five
    // reports a second) is only read inside effects and by whoever draws with the returned State.
    // Reading it here used to recompose the caller (the whole lyrics list) on every report.
    val reported = vm.position.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    // The player is built ahead of time while hidden; don't run a per-frame clock for it then.
    val visible = LocalPlayerVisible.current.value
    // In battery saver a line moves by whole pixels, a quarter as often.
    @Suppress("NAME_SHADOWING") val step = if (com.skarif.kairos.ui.components.rememberBatterySaver()) step * 4 else step
    val initial = remember { androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation { reported.value } }
    return produceState(initial, playing, visible, step) {
        if (!playing || !visible) {
            snapshotFlow { reported.value }.collect { value = it }
            return@produceState
        }
        // A steady clock that runs at real speed and is nudged gently towards the player's
        // reports, so it never stalls or jumps between them. Big gaps (a seek) snap.
        var shown = reported.value.toDouble().takeIf { abs(it - value) > 500 } ?: value.toDouble()
        var last: Long = withFrameNanos { it }
        // The report and the moment it was seen, both taken here in the frame: the time stamp used
        // to come from a separate collector that ran a little after the value changed, so for a
        // frame the newest report looked up to 200 ms old and the knob was pushed ahead, then back.
        var seen = reported.value
        var seenAt = last
        while (true) {
            // Asleep between steps instead of waking on every refresh, until just before a beat. At most two, so a seek still lands at once.
            if (step > 24) {
                val beat = com.skarif.kairos.ui.components.BEAT_NANOS
                delay((((last / beat + if (step < 60) 1 else 2) * beat - System.nanoTime()) / 1_000_000 - 4).coerceAtLeast(0))
            }
            var late = -1L
            withFrameNanos { t: Long ->
                if (if (step > 24) t - last < com.skarif.kairos.ui.components.SCENE_STEP_NANOS else !com.skarif.kairos.ui.components.Turn.due(t)) return@withFrameNanos // 60 a second is plenty, on a 120 Hz screen too
                // Slow bars move on the beat the wallpaper uses, so they add no frames of their own.
                if (step > 24 && t / com.skarif.kairos.ui.components.BEAT_NANOS == last / com.skarif.kairos.ui.components.BEAT_NANOS) return@withFrameNanos
                val frames = if (step > 24) (t - last) / 16_666_667.0 else 1.0
                shown += (t - last) / 1_000_000.0
                last = t
                val r = reported.value
                if (r != seen) { seen = r; seenAt = t }
                val truth = seen + (t - seenAt) / 1_000_000.0
                val err = truth - shown
                shown = if (abs(err) > 500) truth else shown + err * (1 - 0.94.pow(frames))
                if (abs(shown - value) >= step) late = shown.toLong()
            }
            // Just after the frame, where the other clocks write: written inside it, each step cost a frame of its own, and at 60 steps a second the page was drawn 120 times.
            if (late >= 0) value = late
        }
    }
}

/** How long the song takes to move a line [length] screens wide by a quarter of a pixel: less can't be seen. */
@Composable
fun quarterPixelMs(durationMs: Long, length: Float = 1f): Long {
    val px = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.coerceAtLeast(1) * length
    return (durationMs / (4f * px)).toLong().coerceIn(0L, 100L)
}

/** Seek bar that reads the playback position itself, so only it redraws 5 times a second. Which look it has is Settings > Seekbar. */
@Composable
fun LiveWaveformSeek(vm: MainViewModel, durationMs: Long, seed: Long, modifier: Modifier = Modifier, barsHeight: Dp = 66.dp, bars: Int = 26, seekCap: Dp = Dp.Unspecified) {
    val pos = rememberLivePosition(vm, quarterPixelMs(durationMs))
    val now by vm.now.collectAsStateWithLifecycle()
    // The bars move only while playing *and* on screen; otherwise their frame clock stops.
    val visible = LocalPlayerVisible.current.value
    val settings by vm.settings.collectAsStateWithLifecycle()
    if (settings.seekStyle == SeekStyle.BARS) {
        WaveformSeek(pos, durationMs, seed, vm::seekTo, modifier, barsHeight, bars, playing = now.isPlaying && visible && !com.skarif.kairos.ui.components.rememberBatterySaver())
    } else {
        // The lyrics page asks for a thin bar (28 dp of bars); the scene bar goes compact there.
        SceneSeek(
            pos, durationMs, seed, vm::seekTo, settings.seekStyle, settings.seekMotion, modifier,
            playing = now.isPlaying && visible, compact = barsHeight < 40.dp && seekCap == Dp.Unspecified, // the player's own bar is slim but keeps its times under it
            halfRate = now.videoActive,
            // A short screen may ask for a slimmer bar than Settings > Seekbar so the page still fits.
            height = settings.look.seekHeightDp.dp.let { if (seekCap == Dp.Unspecified) it else minOf(it, seekCap) },
            knob = settings.look.knob,
            knobScale = settings.look.knobScale,
            edgeDp = settings.look.edgeDp,
            sync = settings.look.seekSync,
        )
    }
}

/** In place of the seek bar while a radio station plays: a live stream has no length to seek in. */
@Composable
fun LiveBadge(color: Color = P.colors.accent) {
    Row(
        Modifier.fillMaxWidth().height(40.dp).semantics(mergeDescendants = true) { contentDescription = "Live radio" },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text("LIVE", style = T.smallStrong.copy(letterSpacing = 2.sp), color = color)
    }
}

/** Mono: a thin line with a small dot, laid on the cover's bottom edge. Tap or drag to seek. */
@Composable
fun MonoSeek(vm: MainViewModel, durationMs: Long, modifier: Modifier = Modifier) {
    val pos = rememberLivePosition(vm, quarterPixelMs(durationMs))
    val c = P.colors
    val dur = durationMs.coerceAtLeast(1L)
    var drag by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    Box(
        modifier.fillMaxWidth().height(24.dp)
            .semantics {
                contentDescription = "Seek bar"
                setProgress { f -> vm.seekTo((f.coerceIn(0f, 1f) * dur).toLong()); true }
            }
            .pointerInput(dur) {
                detectTapGestures { o -> vm.seekTo(((o.x / size.width).coerceIn(0f, 1f) * dur).toLong()) }
            }
            .pointerInput(dur) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let { vm.seekTo((it * dur).toLong()) }; drag = null },
                    onDragCancel = { drag = null },
                ) { ch, dx -> ch.consume(); drag = ((drag ?: 0f) + dx / size.width).coerceIn(0f, 1f) }
            }
            .graphicsLayer { } // its own layer: a step redraws this line, not the page around it
            .drawBehind {
                val f = drag ?: (pos.value.toFloat() / dur).coerceIn(0f, 1f)
                val y = size.height / 2f
                drawLine(c.fixed.text.copy(alpha = 0.16f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                drawLine(c.fixed.text, Offset(0f, y), Offset(size.width * f, y), 3.dp.toPx())
                drawCircle(c.fixed.text, 5.dp.toPx(), Offset(size.width * f, y))
            },
    )
}

@Composable
fun LiveTime(vm: MainViewModel, durationMs: Long, color: Color) {
    val pos by vm.position.collectAsStateWithLifecycle()
    Text("${formatTime(pos)} / ${formatTime(durationMs)}", style = T.smallBold, color = color)
}

/**
 * Swipe a row right or left to run an action; the row springs back afterwards. Uses the shared
 * swipe rule ([com.skarif.kairos.ui.motion.Swipe]): 72 dp or a quick flick, the same as closing
 * the player or swiping the cover. (Material's SwipeToDismissBox acted on the lightest flick.)
 * Also exposed as accessibility actions, since a swipe can't be done with TalkBack.
 */
@Composable
fun SwipeActions(
    rightLabel: String?,
    rightIcon: ImageVector?,
    onRight: (() -> Unit)?,
    leftLabel: String?,
    leftIcon: ImageVector?,
    onLeft: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val c = P.colors
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val distancePx = Swipe.DISTANCE_DP * density.density
    // A tick under the finger the moment the swipe passes the point where it will act.
    val armed = abs(offset.value) >= distancePx
    LaunchedEffect(armed) { if (armed) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val dragState = rememberDraggableState { d ->
        val next = offset.value + d
        // Only towards sides that have an action; resist past the commit point.
        val allowed = when {
            next > 0 && onRight == null -> 0f
            next < 0 && onLeft == null -> 0f
            abs(next) > distancePx * 1.6f -> offset.value + d * 0.25f
            else -> next
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(allowed) }
    }
    Box(
        Modifier.semantics {
            customActions = listOfNotNull(
                if (onRight != null && rightLabel != null) CustomAccessibilityAction(rightLabel) { onRight(); true } else null,
                if (onLeft != null && leftLabel != null) CustomAccessibilityAction(leftLabel) { onLeft(); true } else null,
            )
        },
    ) {
        // The strip the row has uncovered, coloured, with the action's icon.
        val o = offset.value
        if (o != 0f) {
            val right = o > 0
            val strip = with(density) { abs(o).toDp() }
            Box(Modifier.matchParentSize().padding(horizontal = 12.dp, vertical = 2.dp)) {
                val icon = if (right) rightIcon else leftIcon
                Box(
                    Modifier.align(if (right) Alignment.CenterStart else Alignment.CenterEnd)
                        .width(strip).fillMaxHeight().clip(Shapes.item)
                        .background(if (right) c.accent else c.ink),
                    contentAlignment = Alignment.Center,
                ) {
                    val iconScale by animateFloatAsState(
                        if (armed) 1.25f else (0.6f + abs(o) / distancePx * 0.4f).coerceAtMost(1f),
                        spring(dampingRatio = 0.5f, stiffness = 500f), label = "swipeIcon",
                    )
                    // Icon first; the action's name appears once there is room, so you know what a swipe will do.
                    val fg = if (right) c.onAccent else c.inkFg
                    val label = if (right) rightLabel else leftLabel
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (icon != null && strip > 36.dp) {
                            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale })
                        }
                        if (label != null && strip > 120.dp) Text(label, style = T.label.copy(fontSize = 13.sp), color = fg, maxLines = 1)
                    }
                }
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = offset.value }
                // Not Modifier.draggable: that starts the row's swipe as soon as the finger has moved 8 dp
                // sideways, whatever it did vertically, and the row sees the touch before the list. So a
                // quick vertical flick (which always drifts a little sideways) swiped the row instead of
                // scrolling the list. Here the row only takes a clearly sideways swipe; anything steeper
                // is left to the list.
                .pointerInput(onRight != null || onLeft != null) {
                    if (onRight == null && onLeft == null) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                        var total = Offset.Zero
                        var dragging = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            // The list took a vertical drag first: not ours. A consumed touch alone doesn't
                            // count: a list that is still gliding from a flick consumes the touch that stops
                            // it, and bailing on that meant no row could be swiped until the list came to rest.
                            if (!dragging && ch.isConsumed && abs(total.y + ch.positionChangeIgnoreConsumed().y) >= abs(total.x + ch.positionChangeIgnoreConsumed().x)) return@awaitEachGesture
                            // Raw movement: a touch the gliding list consumed still moved.
                            val d = ch.positionChangeIgnoreConsumed()
                            tracker.addPosition(ch.uptimeMillis, ch.position)
                            if (!dragging) {
                                total += d
                                if (total.getDistance() < slop) continue
                                if (abs(total.x) < abs(total.y) * SWIPE_ANGLE) return@awaitEachGesture
                                dragging = true
                            } else {
                                dragState.dispatchRawDelta(d.x)
                            }
                            ch.consume()
                        }
                        if (dragging) {
                            val v = tracker.calculateVelocity().x
                            scope.launch {
                                when (Swipe.decide(offset.value, v, density.density)) {
                                    1 -> onRight?.invoke()
                                    -1 -> onLeft?.invoke()
                                }
                                offset.animateTo(0f, Motion.spatial(), initialVelocity = v)
                            }
                        }
                    }
                },
        ) { content() }
    }
}

/**
 * The message bar ("toast"): what just happened, with Undo when it can be undone.
 * - Rises in on a spring; a new message replaces the old one in place (the old one sinks
 *   away, the new one rises), so two quick messages never flash the bar off and on.
 * - The same message again while it shows counts up ("×3") instead of flashing.
 * - Stays 4 s (6 s with Undo). Holding it pauses the clock; a thin line shows the time left to undo.
 * - Tap to dismiss, or fling it sideways.
 */
@Composable
fun NoticeBar(vm: MainViewModel, modifier: Modifier = Modifier) {
    val notice by vm.notice.collectAsStateWithLifecycle()
    val n = notice
    var held by remember { mutableStateOf(false) }
    val life = remember { Animatable(1f) }
    var lastId by remember { mutableStateOf(0L) }
    LaunchedEffect(n?.id, held) {
        val m = n ?: return@LaunchedEffect
        if (m.id != lastId) { lastId = m.id; life.snapTo(1f) }
        if (held) return@LaunchedEffect
        val total = m.durationMs ?: if (m.undo != null) 6_000L else 4_000L
        life.animateTo(0f, tween((life.value * total).toInt().coerceAtLeast(1), easing = androidx.compose.animation.core.LinearEasing))
        vm.dismissNotice(m.id)
    }
    AnimatedVisibility(
        n != null, modifier,
        enter = slideInVertically(Motion.spatial()) { it } + fadeIn(tween(180)) +
            androidx.compose.animation.scaleIn(Motion.spatial(), initialScale = 0.9f),
        exit = slideOutVertically(tween(220)) { it / 2 } + fadeOut(tween(180)) +
            androidx.compose.animation.scaleOut(tween(220), targetScale = 0.94f),
    ) {
        // Keep showing the last message while it animates out.
        val shown = remember { mutableStateOf(n) }
        if (n != null) shown.value = n
        val current = shown.value ?: return@AnimatedVisibility
        androidx.compose.animation.AnimatedContent(
            current,
            contentKey = { it.group },
            transitionSpec = {
                ((slideInVertically(Motion.spatial()) { it / 2 } + fadeIn(tween(200, delayMillis = 60))) togetherWith
                    (slideOutVertically(tween(180)) { -it / 3 } + fadeOut(tween(140))))
                    .using(androidx.compose.animation.SizeTransform(clip = false))
            },
            label = "notice",
        ) { m -> NoticeContent(vm, m, life, onHold = { held = it }) }
    }
}

@Composable
private fun NoticeContent(vm: MainViewModel, m: Notice, life: Animatable<Float, *>, onHold: (Boolean) -> Unit) {
    if (onNightPage()) { OnTop { NoticeContent(vm, m, life, onHold) }; return }
    val c = P.colors
    // The template's own message bar (Lime and Midnight a dark pill, Lavender a white card).
    val toastLook = P.style.surfaces
    // Solid in every template: it comes up over lists and headings, and through glass their words mixed with its own.
    // Kairos' own bar in the dark is a lifted grey, like its glass sheets: black on a night scene was a hole.
    val toastBg = (toastLook?.toast ?: if (c.dark) Color(0xFF26262E) else c.sheet).compositeOver(c.sheet).copy(alpha = 1f)
    val toastFg = toastLook?.toastFg ?: c.text
    val toastShape = if (toastLook?.pillToast == true) CircleShape else Shapes.item
    val scope = rememberCoroutineScope()
    val dragX = remember(m.group) { Animatable(0f) }
    val density = LocalDensity.current
    val far = with(density) { 420.dp.toPx() }
    val fling = with(density) { 96.dp.toPx() }
    Box(
        Modifier.padding(horizontal = 14.dp).fillMaxWidth()
            .graphicsLayer {
                translationX = dragX.value
                alpha = 1f - (kotlin.math.abs(dragX.value) / far).coerceIn(0f, 0.9f)
            }
            .depth(toastShape, 16.dp)
            .clip(toastShape).background(toastBg).border(1.dp, toastFg.copy(alpha = 0.1f), toastShape)
            .pointerInput(m.group) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onHold(true)
                    val vt = VelocityTracker()
                    var moved = false
                    var dx = 0f
                    var released: androidx.compose.ui.input.pointer.PointerInputChange? = null
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        vt.addPosition(ch.uptimeMillis, ch.position)
                        if (!ch.pressed) { released = ch; break }
                        val d = ch.positionChange().x
                        dx += d
                        if (!moved && kotlin.math.abs(dx) > viewConfiguration.touchSlop) moved = true
                        if (moved) { ch.consume(); scope.launch { dragX.snapTo(dragX.value + d) } }
                    }
                    onHold(false)
                    if (!moved) {
                        // A tap on the bar (not on Undo) dismisses it.
                        if (released != null && !released.isConsumed) vm.dismissNotice(m.id)
                    } else {
                        val v = vt.calculateVelocity().x
                        scope.launch {
                            if (kotlin.math.abs(dragX.value) > fling || kotlin.math.abs(v) > 1200f) {
                                val dir = if ((dragX.value + v * 0.1f) >= 0f) 1f else -1f
                                dragX.animateTo(dir * far, tween(180))
                                vm.dismissNotice(m.id)
                            } else dragX.animateTo(0f, Motion.spatial())
                        }
                    }
                }
            }
            .androidx_semantics_live(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (m.isError) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    Icon(Ic.Info, null, tint = c.accent, modifier = Modifier.size(16.dp))
                }
            }
            Text(m.text, Modifier.weight(1f).padding(vertical = 10.dp), style = T.body, color = toastFg, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (m.count > 1) {
                // Counts up in place: the number rolls instead of the whole bar flashing.
                androidx.compose.animation.AnimatedContent(
                    m.count,
                    transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
                    label = "noticeCount",
                ) { k ->
                    Text("×$k", Modifier.clip(CircleShape).background(toastFg.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
                        style = T.smallStrong, color = toastFg)
                }
            }
            val undo = m.undo
            if (undo != null) {
                Text(
                    "Undo",
                    Modifier.clip(CircleShape).background(toastFg.copy(alpha = 0.1f)).clickable(role = Role.Button) { undo(); vm.dismissNotice(m.id) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    style = T.label, color = toastFg,
                )
            } else Spacer(Modifier.width(10.dp))
        }
        // The time left to undo, as a hairline along the bottom edge.
        if (m.undo != null) Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp)
                .drawBehind { drawRect(c.fixed.accent.copy(alpha = 0.8f), size = androidx.compose.ui.geometry.Size(size.width * life.value, size.height)) },
        )
    }
}

/** Screen readers announce the message when it appears. */
private fun Modifier.androidx_semantics_live(): Modifier =
    semantics { liveRegion = LiveRegionMode.Polite }

/**
 * Opens the menu for a collection key ("album:12", "artist:Name", "genre:Pop", "playlist:3", a mix).
 * Provided once at the app root, so every tile in the app gets a long-press menu without each
 * screen wiring its own.
 */
/** Opens online pages (online flavor); set by MainActivity. */
class OnlineNav(
    val search: (query: String, kind: OnlineKind) -> Unit = { _, _ -> },
    val collection: (id: String) -> Unit = {},
    val artist: (id: String, name: String) -> Unit = { _, _ -> },
)

val LocalOnlineNav = staticCompositionLocalOf { OnlineNav() }

val LocalCollectionMenu = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * The menu for an album, artist, genre, playlist or mix: play, shuffle, queue, add to a playlist,
 * go to the artist; for playlists also rename and delete (with their own dialogs).
 * [extra] adds rows (the playlist page adds cover and export). [showOpen] adds "Open" for tiles.
 */
@Composable
fun CollectionActionsSheet(
    vm: MainViewModel,
    key: String,
    onOpenCollection: (String) -> Unit,
    onDismiss: () -> Unit,
    showOpen: Boolean = true,
    extra: List<SheetAction> = emptyList(),
    onDeleted: () -> Unit = {},
) {
    val c = P.colors
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val col = remember(key, playlists) { vm.collection(key) }
    if (col == null || col.songs.isEmpty() && col.playlistId == null) { LaunchedEffect(Unit) { onDismiss() }; return }
    val songs = col.songs
    val pid = col.playlistId
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val openPlayer = LocalOpenPlayer.current

    when {
        renaming && pid != null -> {
            var name by remember { mutableStateOf(col.title) }
            KairosDialog(
                onDismissRequest = onDismiss,
                containerColor = c.sheet,
                title = { Text("Rename playlist", style = T.h2, color = c.text) },
                text = {
                    OutlinedTextField(
                        name, { name = it }, singleLine = true, textStyle = T.body.copy(color = c.text),
                        modifier = Modifier.fillMaxWidth(), shape = Shapes.item, colors = fieldColors(),
                    )
                },
                confirmButton = { Pill("Save", { if (name.isNotBlank()) vm.renamePlaylist(pid, name.trim()); onDismiss() }, accent = true) },
                dismissButton = { Pill("Cancel", onDismiss) },
            )
        }
        deleting && pid != null -> ConfirmDialog(
            "Delete ${col.title}?", "The songs stay on your phone. Only the playlist is removed.",
            confirm = "Delete", dismiss = "Keep",
            onConfirm = { vm.deletePlaylist(pid); onDismiss(); onDeleted() }, onDismiss = onDismiss,
        )
        else -> {
            val isArtist = key.startsWith("artist:")
            val quick = listOf(
                // Like every other Play and Shuffle: start, then show the player.
                SheetAction("Play", Ic.Play) { vm.play(songs, 0, col.title); openPlayer() },
                SheetAction("Shuffle", Ic.Shuffle) { vm.shuffle(songs, from = col.title); openPlayer() },
                SheetAction("Play next", Ic.Queue) {
                    vm.playNext(songs)
                },
                SheetAction("Add to queue", Ic.AddQueue) { vm.addToQueue(songs) },
                SheetAction("Start radio", Ic.Radio) { songs.firstOrNull()?.let { vm.startRadio(it); openPlayer() } },
            )
            val go = buildList {
                if (showOpen) add(SheetAction("Open", Ic.Chevron) { onOpenCollection(key) })
                add(addToPlaylistAction(vm, playlists, songs.map { it.id }, exceptId = pid))
                if (key.startsWith("album:")) {
                    val first = songs.first()
                    val albumArtist = vm.albumGroup(first.albumId)?.artist ?: first.artist
                    splitArtists(albumArtist).forEach { a ->
                        add(SheetAction("Go to $a", Ic.Person) { onOpenCollection("artist:$a") })
                    }
                }
            }
            // A smart mix changes every day: this keeps today's as a playlist of your own.
            val isMix = pid == null && listOf("album:", "artist:", "genre:", "online:", "favourites", "playlist:").none { key.startsWith(it) } && songs.isNotEmpty()
            val manage = if (isMix) listOf(
                SheetAction("Save as playlist", Ic.PlaylistAdd) { vm.createPlaylist(col.title, songs.map { it.id }) },
            ) else if (pid == null) emptyList() else listOf(
                SheetAction(if (pid.toString() in vm.settings.value.pinnedPlaylists) "Unpin" else "Pin to top", Ic.Pin) { vm.togglePinPlaylist(pid) },
                SheetAction("Rename", Ic.Edit, keepOpen = true) { renaming = true },
                SheetAction("Sort by", Ic.Sort, submenu = PlaylistSort.entries.map { o -> SheetAction(o.label) { vm.sortPlaylist(pid, o) } }),
                SheetAction("Duplicate playlist", Ic.PlaylistAdd) { vm.duplicatePlaylist(pid) },
            ) + listOfNotNull(
                // A PC that is here and doesn't get every playlist anyway.
                vm.remote.view.value?.takeIf { "list" in it.can && !it.away && (vm.remote.steps.value[it.pc.pair.room] ?: 0) == 0L && songs.isNotEmpty() }
                    ?.let { v -> SheetAction("Send to ${v.pc.name}", Ic.Devices) { vm.remote.sendList(col.title, songs) } },
            ) + (if (songs.map { it.id }.distinct().size < songs.size) listOf(
                SheetAction("Remove duplicate songs", Ic.Trash) { vm.removePlaylistDuplicates(pid) },
            ) else emptyList()) + listOf(
                SheetAction("Delete playlist", Ic.Trash, destructive = true, keepOpen = true) { deleting = true },
            )
            ActionSheet(
                title = col.title,
                subtitle = col.subtitle,
                art = { songs.firstOrNull()?.let { SongArt(vm, it, 52.dp, corner = if (isArtist) 26.dp else 12.dp) } },
                quick = if (songs.isEmpty()) emptyList() else quick,
                groups = listOf(go, extra, manage),
                onDismiss = onDismiss,
            )
        }
    }
}

/**
 * The skeleton of a pushed, scrolling page (Settings, Music folders): the album-art background,
 * iOS scrolling, status and navigation bar insets, page padding, and room for the mini player.
 */
@Composable
fun PageColumn(title: String, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    // Its own rubber band, handed to the header panel (LocalHeaderPull) so the panel stretches with
    // the pull. With the app-wide one the content moved down and left the panel behind: a gap opened
    // between the header and the page when pulled down.
    ScreenBackground {
        // The first child is a header panel (BackTabHeader with Modifier.bleed): it pads for the
        // status bar itself and reaches past the side padding, like the main tabs' headers.
        androidx.compose.runtime.CompositionLocalProvider(LocalHeaderPull provides { 0f }) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 40.dp + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
        }
        CompactTitleBar(title, scroll)
    }
}

/**
 * A friendly empty state: a tinted icon, a title, one line of help and an optional action.
 * Used where a list, search or tab has nothing to show, instead of a bare line of grey text.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    /** Side margin; pass 0.dp inside a container that already has the page margin. */
    inset: Dp = 18.dp,
) {
    if (onNightPage()) { OnTop { EmptyState(icon, title, message, modifier, action, onAction, inset) }; return }
    val c = P.colors
    val pop = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) { delay(140); pop.animateTo(1f, Motion.bouncy()) }
    Column(
        modifier.staggerIn(0, offsetY = 18.dp).fillMaxWidth().padding(horizontal = inset, vertical = 8.dp)
            .cardSurface(Radius.card)
            .padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.padding(vertical = 8.dp).size(56.dp).soundDoodle().graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(CircleShape).background(c.tint),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(26.dp), tint = c.accent) }
        Text(title, style = T.cardTitle, color = c.text, textAlign = TextAlign.Center)
        Text(message, style = T.small, color = c.muted, textAlign = TextAlign.Center)
        if (action != null) {
            // 48 dp to tap; the pill itself stays 44 dp.
            Box(Modifier.padding(top = 4.dp)) { Pill(action, onAction, accent = true, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
}

/**
 * Gutters for a grid item: the outer edge of the first and last column gets the page margin. Columns in
 * between give 9 dp to each side, so every tile ends up the same width and the gaps between tiles are even.
 * With two columns (the default) this is exactly the old two-column gutter.
 */
fun Modifier.gridGutter(index: Int, columns: Int = 2): Modifier {
    val col = index % columns.coerceAtLeast(1)
    val last = columns - 1
    return padding(
        start = when { col == 0 -> 18.dp; col == last -> 0.dp; else -> 9.dp },
        end = when { col == last -> 18.dp; col == 0 -> 0.dp; else -> 9.dp },
    )
}

/** A yes/no dialog: a title, an explanation, a confirm pill and a cancel pill. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = "Cancel",
) {
    val c = P.colors
    KairosDialog(
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        title = { Text(title, style = T.h2, color = c.text) },
        text = { Text(text, style = T.body, color = c.muted) },
        confirmButton = { Pill(confirm, onConfirm, accent = true) },
        dismissButton = { Pill(dismiss, onDismiss) },
    )
}

/**
 * The app-wide Offline / Online view, shared by every page that has the switch (artist, album,
 * playlist, Artists, Albums), so moving it on one page moves it on all. [available] is false in
 * Offline mode: no switch then, only the songs on this phone.
 */
class SourceView(val available: Boolean, val online: Boolean, val set: (Boolean) -> Unit)

@Composable
fun rememberSourceView(vm: MainViewModel): SourceView {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val available = vm.onlineName != null && !settings.offlineMode
    return SourceView(available, available && settings.collectionSource != 0) { on ->
        vm.updateSettings { it.copy(collectionSource = if (on) 1 else 0) }
    }
}

/** Opens the full player. Provided once by the app, so a menu deep in a page can show the player after Play, like every other Play button. */
val LocalOpenPlayer = staticCompositionLocalOf<() -> Unit> { {} }
/** Opens the Listen together page, from the player too. */
val LocalOpenTogether = staticCompositionLocalOf<() -> Unit> { {} }

/** A row swipe needs this much more sideways than vertical movement; anything steeper is the list's scroll. */
private const val SWIPE_ANGLE = 1.5f

