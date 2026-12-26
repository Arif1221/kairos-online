package com.skarif.kairos.ui.screens

import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.online.isStream
import com.skarif.kairos.ui.components.depth
import androidx.compose.ui.draw.drawBehind
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.ActionSheet

import android.content.Intent
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import com.skarif.kairos.online.ListenTogether
import com.skarif.kairos.online.TogetherInvite
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.contentUri
import com.skarif.kairos.data.db.formatLabel
import com.skarif.kairos.data.normalize
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.ui.LyricsState
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import android.content.ClipData
import android.content.Context
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.lerp
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.VideoQuality
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.ui.components.KairosDialog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/*
 * Everything on the player beyond the controls, matching what Spotify's Now Playing has:
 * the ⋮ menu (radio, share, speed, credits, hide...), elapsed/remaining time, and the cards
 * under the controls: up next, lyrics preview, about the artist and song credits.
 */

/**
 * Shares the song: the audio file itself, with a "Listening to ..." caption. Apps that take files
 * (WhatsApp, Telegram, Drive, Nearby Share) get the music; apps that only take text get the caption.
 */
fun shareSong(context: Context, song: SongEntity) {
    val caption = "Listening to ${song.title} by ${song.artist}" + if (song.album.isNotBlank()) " (${song.album})" else ""
    if (song.volume == ONLINE_VOLUME) {
        // Online songs have no file to send: share a link instead.
        val link = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$caption\n" + if (song.isStream) song.fileName else "https://music.youtube.com/watch?v=${song.fileName}")
            putExtra(Intent.EXTRA_SUBJECT, song.title)
        }
        context.startActivity(Intent.createChooser(link, "Share ${song.title}"))
        return
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = song.mimeType.ifEmpty { "audio/*" }
        putExtra(Intent.EXTRA_STREAM, song.contentUri())
        putExtra(Intent.EXTRA_TEXT, caption)
        putExtra(Intent.EXTRA_SUBJECT, song.title)
        // Lets the chooser preview the file and pass read access to the app you pick.
        clipData = ClipData.newUri(context.contentResolver, song.title, song.contentUri())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share ${song.title}"))
}

/** The player's ⋮ menu: the usual song actions plus the player-only ones. */
@Composable
fun PlayerMenu(
    vm: MainViewModel, song: SongEntity, onOpenAlbum: (Long) -> Unit, onOpenArtist: (String) -> Unit,
    onSleep: () -> Unit, onEqualizer: () -> Unit, onMoods: () -> Unit, onDismiss: () -> Unit,
) {
    var speed by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    val onlineNav = LocalOnlineNav.current
    var picker by remember { mutableStateOf(false) }
    // Always reachable for online songs, from the full player or the mini player's long-press menu:
    // pick the video right here, look again, or search the Videos tab.
    val findVideo = if (vm.onlineName != null && song.volume == ONLINE_VOLUME) {
        listOf(SheetAction("Music video", Ic.Video, submenu = listOf(
            SheetAction("Pick a video", Ic.Search, keepOpen = true) { picker = true },
            SheetAction("Check again", Ic.Refresh) { vm.retryVideoCheck(song) },
            SheetAction("Search in Videos", Ic.Video) { onlineNav.search("${song.title} ${song.artist}".trim(), OnlineKind.VIDEOS) },
        )))
    } else emptyList()
    // Audio and video quality for online songs, here as well as in Settings > Streaming.
    // Quality right in the menu: tap one and it's set (applies from the next song or video).
    val st by vm.settings.collectAsStateWithLifecycle()
    val qualityAction = if (vm.onlineName != null && song.volume == ONLINE_VOLUME) {
        val audioNow = if (st.autoStreamQuality) "Auto" else st.streamQuality.label
        val audio = listOf(
            SheetAction("Auto", if (st.autoStreamQuality) Ic.Check else null, selected = st.autoStreamQuality, keepOpen = true, subtitle = "Follows how fast your connection is") {
                vm.updateSettings { it.copy(autoStreamQuality = true) }
            },
        ) + StreamQuality.entries.reversed().map { q ->
            val on = !st.autoStreamQuality && st.streamQuality == q
            SheetAction(q.label, if (on) Ic.Check else null, selected = on, keepOpen = true, subtitle = "About ${q.kbps} kbps") {
                vm.updateSettings { it.copy(autoStreamQuality = false, streamQuality = q) }
            }
        }
        val video = VideoQuality.entries.map { q ->
            val on = st.videoQuality == q
            SheetAction(q.label, if (on) Ic.Check else null, selected = on, keepOpen = true) { vm.updateSettings { it.copy(videoQuality = q) } }
        }
        listOf(
            SheetAction("Audio quality · $audioNow", Ic.Wave, submenu = audio),
            SheetAction("Video quality · ${st.videoQuality.label}", Ic.Video, submenu = video),
        )
    } else emptyList()
    var togetherSheet by remember { mutableStateOf(false) }
    val togetherAction = if (vm.onlineName == null) emptyList()
    else listOf(SheetAction("Listen together", Ic.Together, keepOpen = true) { togetherSheet = true })
    when {
        togetherSheet -> ListenTogetherSheet(vm) { togetherSheet = false; onDismiss() }
        picker -> VideoPickerDialog(vm, song) { picker = false; onDismiss() }
        speed -> SpeedDialog(vm) { speed = false; onDismiss() }
        info -> SongInfoDialog(vm, song) { info = false; onDismiss() }
        else -> SongActionsDialog(
            vm, song, onOpenAlbum, onOpenArtist = onOpenArtist,
            extra = listOf(
                SheetAction("Start song radio", Ic.Radio) { vm.startRadio(song) },
            ) + togetherAction + findVideo + qualityAction + listOf(
                // These two swap this menu for their own dialog, so the sheet must not close itself.
                SheetAction("Playback speed", Ic.Speed, keepOpen = true) { speed = true },
                SheetAction("Sleep timer", Ic.Clock) { onSleep() },
                SheetAction("Equalizer", Ic.Sliders) { onEqualizer() },
                SheetAction("Moods", Ic.Moon, subtitle = "Rain, fire and other sounds with your music") { onMoods() },
                SheetAction("Zen", Ic.Zen, subtitle = "Only a scene and its sounds; the music waits") { vm.zen.open() },
                SheetAction("Song info and credits", Ic.Info, keepOpen = true) { info = true },
                SheetAction("Clear playing", Ic.Close, subtitle = "Stops and empties the queue") { vm.clearPlaying() },
            ),
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun SpeedDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val c = P.colors
    KairosDialog(
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        title = { Text("Playback speed", style = T.h2, color = c.text) },
        text = { SpeedChoice(vm) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = c.text) } },
    )
}

@Composable
internal fun SpeedChoice(vm: MainViewModel) {
    val now by vm.now.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(listOf(0.5f, 0.75f, 0.9f, 1f), listOf(1.1f, 1.25f, 1.5f, 2f)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { v ->
                    Pill(speedLabel(v), { vm.setSpeed(v) }, selected = abs(now.speed - v) < 0.01f, modifier = Modifier.weight(1f))
                }
            }
        }
        Text("Pitch changes with speed, like a record. 1× is normal.", style = T.small, color = P.colors.muted)
    }
}


/**
 * Listen together, from the player's top bar, its ⋮ menu or the side menu: start hosting, join with a pasted invite,
 * or stop/leave the session that's on.
 */
@Composable
fun ListenTogetherSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var joining by remember { mutableStateOf(false) }
    val together by vm.together.collectAsStateWithLifecycle()
    fun shareInvite(text: String) = context.startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share invite"),
    )
    val listeners by vm.togetherListeners.collectAsStateWithLifecycle()
    val friendsControl by vm.togetherGuestsControl.collectAsStateWithLifecycle()
    if (joining) return JoinTogetherDialog(vm, onDismiss)
    val count = when (listeners) { 0 -> null; 1 -> "1 friend listening"; else -> "$listeners friends listening" }
    val (subtitle, actions) = when (val m = together) {
        ListenTogether.Mode.Off -> "Listen with friends anywhere, in step" to listOf(
            SheetAction("Start", Ic.Play, subtitle = "Share an invite; you all hear the same thing") { shareInvite(vm.hostTogether()) },
            SheetAction("Join", Ic.Together, keepOpen = true, subtitle = "Paste a friend's invite") { joining = true },
        )
        is ListenTogether.Mode.Hosting -> "You're hosting · ${count ?: "waiting for friends to join"}" to listOf(
            SheetAction(
                "Friends can control", if (friendsControl) Ic.Check else null, selected = friendsControl, keepOpen = true,
                subtitle = if (friendsControl) "They can play, pause, seek and skip" else "Only you control the music",
            ) { vm.setTogetherGuestsControl(!friendsControl) },
            SheetAction("Share invite again", Ic.Share) { shareInvite(m.invite.text()) },
            SheetAction("Stop", Ic.Close, destructive = true) { vm.stopTogether() },
        )
        is ListenTogether.Mode.Following -> {
            val status = when (m.status) {
                ListenTogether.Status.CONNECTING -> "Connecting…"
                ListenTogether.Status.RECONNECTING -> "Reconnecting…"
                ListenTogether.Status.AWAY -> "Host seems to be away"
                ListenTogether.Status.HOST_LOCAL -> "Host is playing a song from their phone"
                ListenTogether.Status.CANT_PLAY -> "Can't play this one here"
                ListenTogether.Status.LIVE -> m.title?.let { "Following · $it" } ?: "Following"
            }
            listOfNotNull(status, count, if (friendsControl) null else "the host controls the music").joinToString(" · ") to
                listOf(SheetAction("Leave", Ic.Close, destructive = true) { vm.stopTogether() })
        }
    }
    ActionSheet(title = "Listen together", subtitle = subtitle, groups = listOf(actions), onDismiss = onDismiss)
}

/** Join a Listen together session: paste the invite a friend shared (filled in when it's on the clipboard). */
@Composable
fun JoinTogetherDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val c = P.colors
    val clip = LocalClipboardManager.current
    var text by remember { mutableStateOf(clip.getText()?.text?.takeIf { TogetherInvite.parse(it) != null } ?: "") }
    var wrong by remember { mutableStateOf(false) }
    KairosDialog(
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        title = { Text("Join Listen together", style = T.h2, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    text, { text = it; wrong = false }, textStyle = T.body.copy(color = c.text),
                    placeholder = { Text("Paste the invite", style = T.body, color = c.muted) },
                    modifier = Modifier.fillMaxWidth(), shape = Shapes.item, maxLines = 4, colors = fieldColors(),
                )
                Text(
                    if (wrong) "That isn't a Listen together invite" else "You'll hear what your friend plays. Anyone can play, pause, seek and skip.",
                    style = T.small, color = if (wrong) androidx.compose.material3.MaterialTheme.colorScheme.error else c.muted,
                )
            }
        },
        confirmButton = { Pill("Join", { if (vm.joinTogether(text)) onDismiss() else wrong = true }, accent = true) },
        dismissButton = { Pill("Cancel", onDismiss) },
    )
}

fun speedLabel(v: Float): String = (if (v == v.toInt().toFloat()) "${v.toInt()}" else "$v".trimEnd('0')) + "×"

/** Spotify's "Show credits", from the file's tags and what Android knows about it. */
@Composable
fun SongInfoDialog(vm: MainViewModel, song: SongEntity, onDismiss: () -> Unit) {
    val c = P.colors
    KairosDialog(
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        title = { Text(song.title, style = T.h2, color = c.text, maxLines = 2) },
        text = { SongInfoRows(vm, song) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.text) } },
    )
}

@Composable
private fun SongInfoRows(vm: MainViewModel, song: SongEntity) {
    val c = P.colors
    val now by vm.now.collectAsStateWithLifecycle()
    val counts by vm.playCounts.collectAsStateWithLifecycle()
    val album = vm.albumGroup(song.albumId)
    val rows = listOfNotNull(
        "Artist" to song.artist,
        album?.artist?.takeIf { it != song.artist }?.let { "Album artist" to it },
        "Album" to song.album,
        song.track.takeIf { it > 0 }?.let { t -> "Track" to (if (t >= 1000) "Disc ${t / 1000}, track ${t % 1000}" else "$t") },
        song.year.takeIf { it > 0 }?.let { "Year" to "$it" },
        song.genre.takeIf { it.isNotBlank() }?.let { "Genre" to it },
        "Length" to formatTime(song.durationMs),
        "Format" to song.formatLabel() + if (song.bitrate > 0) ", ${song.bitrate / 1000} kbps" else "",
        now.output?.takeIf { now.songId == song.id }?.let { "Output now" to it },
        song.sizeBytes.takeIf { it > 0 }?.let { "Size" to String.format("%.1f MB", it / 1_000_000.0) },
        "Plays" to "${counts[song.id] ?: 0}",
        "Added" to Instant.ofEpochSecond(song.dateAddedSec).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())),
        // A streamed song has no file: its "name" is only an id.
        (song.folder + song.fileName).takeUnless { song.isOnline }?.let { "File" to it },
    )
    // A small memory: when this song first came into your life (from your listening history).
    val first by produceState<Long?>(null, song.id) { value = vm.firstPlayedAt(song.id) }
    Column {
        first?.let { Text(firstPlayedLine(it), style = T.body.copy(fontWeight = FontWeight.SemiBold), color = c.text, modifier = Modifier.padding(bottom = 8.dp)) }
        rows.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(thickness = 0.5.dp, color = c.line)
            Row(Modifier.padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Text(k, Modifier.width(96.dp), style = T.small, color = c.muted)
                Text(v, Modifier.weight(1f), style = T.smallStrong, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** "You first played this on a Tuesday evening, 14 November 2026." */
private fun firstPlayedLine(atMs: Long): String {
    val t = Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault())
    val part = when (t.hour) { in 5..11 -> "morning"; in 12..16 -> "afternoon"; in 17..21 -> "evening"; else -> "night" }
    val day = t.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    val date = t.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
    return "You first played this on a $day $part, $date."
}

@Composable
private fun InfoCard(
    title: String, icon: ImageVector, action: String? = null, onClick: (() -> Unit)? = null,
    tinted: Boolean = false, content: @Composable () -> Unit,
) {
    val c = P.colors
    val shape = Shapes.card
    val interaction = remember { MutableInteractionSource() }
    val template = P.style.template
    // Kairos: the live lyrics card is filled with the album's colour, like the row of the song that plays.
    val filled = tinted && template == com.skarif.kairos.data.AppTemplate.KAIROS
    val fg = if (filled) c.onAccent else c.text
    Column(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.pressScale(interaction, 0.98f) else Modifier)
            // Each template's own card: Midnight a flat section under a thin line, the others their card surface
            // (Lime charcoal, Mono flat paper); Kairos keeps its tinted card with a hairline.
            .then(
                when (template) {
                    com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Modifier.clip(shape).drawBehind { drawLine(c.line, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 0.5.dp.toPx()) }
                    com.skarif.kairos.data.AppTemplate.KAIROS -> Modifier.depth(shape).clip(shape).background(if (filled) c.accent else c.card).border(c.hairlineWidth, c.hairlineSoft, shape)
                    else -> Modifier.cardSurface(Radius.card, c.card)
                },
            )
            .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (template == com.skarif.kairos.data.AppTemplate.KAIROS) Box(Modifier.size(32.dp).clip(CircleShape).background(if (filled) fg.copy(alpha = 0.16f) else c.tint), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (filled) fg else c.accent, modifier = Modifier.size(17.dp))
            } else IconBadge(icon)
            Text(title, Modifier.weight(1f), style = T.title.copy(fontSize = 18.sp), color = fg)
            if (action != null) {
                Row(
                    Modifier.clip(RoundedCornerShape(if (template == com.skarif.kairos.data.AppTemplate.MONO) 8.dp else 50.dp)).background(if (filled) fg.copy(alpha = 0.16f) else c.chip).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(action, style = T.smallStrong, color = fg)
                    Icon(Ic.Chevron, null, tint = if (filled) fg else c.muted, modifier = Modifier.size(15.dp))
                }
            }
        }
        content()
    }
}

/** The cards under the player controls. */
@Composable
fun NowPlayingCards(
    vm: MainViewModel, song: SongEntity, onQueue: () -> Unit, onLyrics: () -> Unit,
    onOpenCollection: (String) -> Unit,
) {
    val c = P.colors
    val now by vm.now.collectAsStateWithLifecycle()
    val songMap by vm.songMap.collectAsStateWithLifecycle()
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val offset by vm.lyricsOffset.collectAsStateWithLifecycle()
    val artists by vm.artistByKey.collectAsStateWithLifecycle()
    val counts by vm.playCounts.collectAsStateWithLifecycle()
    val autoplay = vm.settings.collectAsStateWithLifecycle().value.autoplay

    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Lyrics preview: the current line and the two after it, live.
        val l = (lyrics as? LyricsState.Ready)?.lyrics
        if (l != null && !l.isEmpty()) {
            // Read through derivedStateOf: this block recomposes when the current line changes,
            // not on every position tick (the whole Column used to recompose about every 100 ms).
            val pos = vm.position.collectAsStateWithLifecycle()
            val at by remember(l, offset) { derivedStateOf { if (l.synced) l.shownAt(pos.value - offset).coerceAtLeast(0) else 0 } }
            val on = if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS) c.onAccent else c.text // on the filled card
            InfoCard("Lyrics", Ic.Lyrics, "Show all", onLyrics, tinted = true) {
                // The block rolls up as the song moves to the next line (and down if you seek back),
                // and the lines fade with distance from the one being sung.
                AnimatedContent(
                    targetState = at,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val dir = if (forward) 1 else -1
                        (slideInVertically(tween(420, easing = FastOutSlowInEasing)) { dir * (it / 3) } + fadeIn(tween(320, delayMillis = 60)))
                            .togetherWith(slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { -dir * (it / 3) } + fadeOut(tween(200)))
                            .using(SizeTransform(clip = true)) // clipped: the outgoing lines slid up over the card's heading
                    },
                    label = "lyricsPreview",
                ) { idx ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        l.lines.drop(idx).take(if (l.synced) 3 else 4).forEachIndexed { i, line ->
                            Text(
                                line.text.ifBlank { "♪" }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = T.title.copy(
                                    fontSize = if (i == 0 && l.synced) 23.sp else 17.sp,
                                    lineHeight = if (i == 0 && l.synced) 28.sp else 22.sp,
                                    fontWeight = if (i == 0 && l.synced) FontWeight.ExtraBold else FontWeight.SemiBold,
                                ),
                                color = when {
                                    !l.synced || i == 0 -> on
                                    i == 1 -> on.copy(alpha = 0.7f)
                                    else -> on.copy(alpha = 0.45f)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Up next: the next three songs in the queue.
        val next = now.queue.drop(now.queuePosition + 1).take(3).mapNotNull { songMap[it.songId] }
        InfoCard("Up next", Ic.Queue, "Open queue", onQueue) {
            if (next.isEmpty()) {
                Text(
                    if (autoplay) "End of the queue. Autoplay will add similar songs." else "End of the queue.",
                    style = T.small, color = c.muted,
                )
            }
            next.forEachIndexed { n, s ->
                if (n > 0) HorizontalDivider(Modifier.padding(start = 56.dp, top = 0.dp), thickness = 0.5.dp, color = c.line)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SongArt(vm, s, 44.dp, corner = 12.dp)
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(formatTime(s.durationMs), style = T.num, color = c.muted)
                }
            }
        }

        // About the artist, with your own numbers, and more of their songs.
        val main = splitArtists(song.artist).first()
        val artist = remember(artists, main) { artists[normalize(main)] }
        if (artist != null) {
            val plays = artist.songs.sumOf { counts[it.id] ?: 0 }
            val albums = artist.songs.distinctBy { vm.albumGroup(it.albumId)?.id ?: it.albumId }.size
            InfoCard("About the artist", Ic.Person, "Open", { onOpenCollection("artist:${artist.name}") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SongArt(vm, artist.songs.maxByOrNull { counts[it.id] ?: 0 } ?: song, 64.dp, corner = 32.dp)
                    Column(Modifier.weight(1f)) {
                        Text(artist.name, style = T.h2, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${countLabel(artist.songs.size, "song")}, ${countLabel(albums, "album")} on this phone. You've played them ${countLabel(plays, "time")}.",
                            style = T.small, color = c.muted,
                        )
                    }
                }
                val more = artist.songs.filter { it.id != song.id }.sortedByDescending { counts[it.id] ?: 0 }.take(12)
                if (more.isNotEmpty()) {
                    Text("More by ${artist.name}", style = T.smallStrong, color = c.muted)
                    ShelfRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(0.dp)) {
                        items(more, key = { "mb" + it.id }, contentType = { "song" }) { s ->
                            Column(
                                Modifier.width(110.dp).clip(Shapes.art)
                                    .cardClick("Play ${s.title}") { vm.play(more, more.indexOf(s), artist.name) },
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SongArt(vm, s, 110.dp, corner = 18.dp)
                                Text(s.title, style = T.smallStrong, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Credits.
        InfoCard("Song info", Ic.Info) { SongInfoRows(vm, song) }
        Box(Modifier.padding(bottom = 24.dp))
    }
}
