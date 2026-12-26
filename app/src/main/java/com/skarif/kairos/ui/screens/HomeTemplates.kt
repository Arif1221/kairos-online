package com.skarif.kairos.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.Collection
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/*
 * The top of Home for each template, after its reference. Below it every template keeps the same
 * shelves (Jump back in, Made for you, Fresh in your library), styled by the template's tokens.
 *  - Midnight: plain icons, a thin title, and the recent songs as dark rows with their length.
 *  - Lavender: soft tiles, a title with a muted line, and airy song rows with a heart.
 */
@Composable
internal fun TemplateHomeTop(
    template: AppTemplate,
    vm: MainViewModel,
    part: String,
    mixes: List<Collection>,
    recent: List<SongEntity>,
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onSongMenu: (SongEntity) -> Unit,
) {
    when (template) {
        AppTemplate.MIDNIGHT -> MidnightTop(vm, part, recent, onMenu, onSearch, onOpenNowPlaying, onSongMenu)
        AppTemplate.MONO -> MonoTop(vm, part, recent, onMenu, onSearch, onOpenNowPlaying, onSongMenu)
        AppTemplate.LIME -> LimeHomeTop(
            vm, part, mixes, null, onMenu, onSearch, onOpenCollection,
            onPlayMix = { m -> vm.play(m.songs, 0, m.title); onOpenNowPlaying() }, onItem = {}, onSeeAll = {}, chips = {},
        )
        AppTemplate.KAIROS, AppTemplate.STAGE -> Unit // Stage's top is the shared one, set in its type
    }
}

@Composable
private fun MidnightTop(
    vm: MainViewModel, part: String, recent: List<SongEntity>,
    onMenu: () -> Unit, onSearch: () -> Unit, onOpenNowPlaying: () -> Unit, onSongMenu: (SongEntity) -> Unit,
) {
    val c = P.colors
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PlainButton(Ic.Menu, "Menu", onMenu)
            PlainButton(Ic.Zen, "Zen", { vm.zen.open() })
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(c.text.copy(alpha = 0.3f)))
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(48.dp)) // the handle stays in the middle
            PlainButton(Ic.Search, "Search", onSearch)
        }
        Text(
            "Good $part", Modifier.padding(start = 22.dp, top = 10.dp, bottom = 16.dp),
            style = T.h1.copy(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light), color = c.text,
        )
        // Recent songs as the reference's rows: rounded cover, title and artist, the length on the right.
        recent.take(6).forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 90.dp), thickness = 0.5.dp, color = c.line)
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Play ${s.title}") { vm.play(recent, i, "Recently played"); onOpenNowPlaying() }
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SongArt(vm, s, 58.dp, corner = 14.dp)
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = T.rowTitle.copy(fontWeight = FontWeight.Medium), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (s.durationMs > 0) Text(formatTime(s.durationMs), style = T.num, color = c.text)
            }
        }
    }
}

/**
 * Mono: Home opens on its reference player. The playing (or last played) song's cover edge to edge,
 * the seek line on its edge, the title on the grey page with the black play disc, then a white
 * "Up next" sheet of the recent songs: square cover, bold title, grey artist, length.
 */
@Composable
private fun MonoTop(
    vm: MainViewModel, part: String, recent: List<SongEntity>,
    onMenu: () -> Unit, onSearch: () -> Unit, onOpenNowPlaying: () -> Unit, onSongMenu: (SongEntity) -> Unit,
) {
    val c = P.colors
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val song = cur ?: recent.firstOrNull()
    Column(Modifier.fillMaxWidth()) {
        if (song == null) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PlainButton(Ic.Menu, "Menu", onMenu)
                PlainButton(Ic.Zen, "Zen", { vm.zen.open() })
                Spacer(Modifier.weight(1f))
                PlainButton(Ic.Search, "Search", onSearch)
            }
            Text("Good $part", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), style = T.h2.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold), color = c.text)
            return
        }
        Box(Modifier.fillMaxWidth()) {
            val img = rememberCover(vm, song)
            Box(
                Modifier.fillMaxWidth().aspectRatio(1.2f).background(c.chip)
                    .clickable(role = Role.Button, onClickLabel = "Open player", onClick = onOpenNowPlaying),
            ) { img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PlainButton(Ic.Menu, "Menu", onMenu, disc = true)
                Spacer(Modifier.width(8.dp))
                PlainButton(Ic.Zen, "Zen", { vm.zen.open() }, disc = true)
                Spacer(Modifier.weight(1f))
                PlainButton(Ic.Search, "Search", onSearch, disc = true)
            }
            if (cur != null) MonoSeek(vm, now.durationMs.takeIf { it > 0 } ?: song.durationMs, Modifier.align(Alignment.BottomCenter).offset(y = 12.dp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(song.title, style = T.h2.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, style = T.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val liked = song.id in favs
            PlainButton(if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Remove from favourites" else "Add to favourites", { vm.toggleFavorite(song.id) }, tint = if (liked) c.text else c.muted)
        }
        com.skarif.kairos.ui.components.PlayerControls(
            com.skarif.kairos.data.ControlStyle.MINIMAL, cur != null && now.isPlaying,
            { if (cur != null) vm.previous() }, { if (cur != null) vm.toggle() else vm.play(recent, 0, "Recently played") }, { if (cur != null) vm.next() },
            Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            leading = { PlainButton(Ic.Repeat, "Repeat", vm::cycleRepeat, tint = if (now.repeatMode != 0) c.text else c.muted) },
            trailing = { PlainButton(Ic.Shuffle, "Shuffle", vm::cycleShuffle, tint = if (now.shuffle) c.text else c.muted) },
        )
        val rows = recent.filter { it.id != song.id }.take(5)
        if (rows.isNotEmpty()) Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(c.card).padding(top = 10.dp, bottom = 6.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(CircleShape).background(c.line))
            Text("Recently played", Modifier.padding(start = 22.dp, top = 14.dp, bottom = 4.dp), style = T.smallBold, color = c.muted)
            rows.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().combinedClickableRow("Play ${s.title}", { onSongMenu(s) }) { vm.play(recent, recent.indexOf(s), "Recently played"); onOpenNowPlaying() }
                        .padding(horizontal = 22.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SongArt(vm, s, 44.dp, corner = 2.dp)
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = T.rowTitle.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (s.durationMs > 0) Text(formatTime(s.durationMs), style = T.num, color = c.text)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableRow(label: String, onLong: () -> Unit, onClick: () -> Unit): Modifier =
    this.combinedClickable(role = Role.Button, onClickLabel = label, onLongClickLabel = "More options", onLongClick = onLong, onClick = onClick)

@Composable
private fun PlainButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit,
    /** A faint paper disc behind the icon, for buttons on a cover. */
    disc: Boolean = false, tint: Color = P.colors.text,
) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).then(if (disc) Modifier.background(P.colors.bg.copy(alpha = 0.55f)) else Modifier).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(if (disc) 22.dp else 24.dp)) }
}
