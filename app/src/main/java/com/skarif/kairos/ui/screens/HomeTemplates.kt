package com.skarif.kairos.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.Collection
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.PillGroup
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/*
 * The top of Home for each template, after its reference. Below it every template keeps the same
 * shelves (Jump back in, Made for you, Fresh in your library), styled by the template's tokens.
 *  - Meadow: round glass buttons and your cover at the top, a big light headline, chips, and big
 *    photo cards with the title on the picture and a white "Play now" pill.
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
        AppTemplate.MEADOW -> MeadowTop(vm, mixes, recent, onMenu, onSearch, onOpenCollection, onOpenNowPlaying)
        AppTemplate.MIDNIGHT -> MidnightTop(vm, part, recent, onMenu, onSearch, onOpenNowPlaying, onSongMenu)
        AppTemplate.MONO -> MonoTop(vm, part, recent, onMenu, onSearch, onOpenNowPlaying, onSongMenu)
        AppTemplate.KAIROS, AppTemplate.STAGE -> Unit // Stage's top is the shared one, set in its type
    }
}

@Composable
private fun NowAvatar(vm: MainViewModel, size: androidx.compose.ui.unit.Dp, corner: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    val c = P.colors
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner)).border(1.5.dp, c.line, RoundedCornerShape(corner))
            .clickable(role = Role.Button, onClickLabel = "Now playing", onClick = onClick),
    ) { cur?.let { SongArt(vm, it, size, corner = corner) } ?: Box(Modifier.fillMaxSize().background(c.chip)) }
}

@Composable
private fun MeadowTop(
    vm: MainViewModel, mixes: List<Collection>, recent: List<SongEntity>,
    onMenu: () -> Unit, onSearch: () -> Unit, onOpenCollection: (String) -> Unit, onOpenNowPlaying: () -> Unit,
) {
    val c = P.colors
    val favIds by vm.favorites.collectAsStateWithLifecycle()
    val songs by vm.songs.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ic.Menu, "Menu", onMenu, size = 52.dp)
            Spacer(Modifier.weight(1f))
            CircleButton(Ic.Search, "Search", onSearch, size = 52.dp)
            Spacer(Modifier.width(10.dp))
            NowAvatar(vm, 52.dp, 26.dp, onOpenNowPlaying)
        }
        Text(
            "Music that truly\nmoves with you.", Modifier.padding(horizontal = 20.dp),
            style = T.h1.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal), color = c.text,
        )
        val labels = listOf("All", "Recent", "Favourites")
        PillGroup(labels.indices.toList(), filter, { labels[it] }, { filter = it }, Modifier.padding(horizontal = 18.dp), small = true)
        // The big photo cards: mixes, recent songs, or favourites.
        val cards: List<Triple<String, String, () -> Unit>> = remember(filter, mixes, recent, favIds, songs) {
            when (filter) {
                1 -> recent.take(10).mapIndexed { i, s -> Triple(s.title, s.artist) { vm.play(recent, i, "Recently played"); onOpenNowPlaying() } }
                2 -> songs.filter { it.id in favIds }.take(10).let { fav -> fav.mapIndexed { i, s -> Triple(s.title, s.artist) { vm.play(fav, i, "Favourites"); onOpenNowPlaying() } } }
                else -> mixes.filter { it.songs.isNotEmpty() }.take(10).map { m -> Triple(m.title, m.subtitle) { vm.play(m.songs, 0, m.title); onOpenNowPlaying() } }
            }
        }
        val covers: List<SongEntity?> = remember(filter, mixes, recent, favIds, songs) {
            when (filter) {
                1 -> recent.take(10)
                2 -> songs.filter { it.id in favIds }.take(10)
                else -> mixes.filter { it.songs.isNotEmpty() }.take(10).map { it.songs.firstOrNull() }
            }
        }
        if (cards.isNotEmpty()) {
            val state = rememberLazyListState()
            ShelfRow(
                state = state,
                contentPadding = PaddingValues(horizontal = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
            ) {
                items(cards.size) { i ->
                    val (title, subtitle, play) = cards[i]
                    PhotoCard(vm, covers[i], title, subtitle, play)
                }
            }
        }
    }
}

/** A tall photo card: the cover filling it, the title on the picture, and a white "Play now" pill. */
@Composable
private fun PhotoCard(vm: MainViewModel, song: SongEntity?, title: String, subtitle: String, onPlay: () -> Unit) {
    val cover = rememberCover(vm, song)
    Box(Modifier.width(264.dp).height(340.dp).clip(RoundedCornerShape(36.dp)).background(P.colors.chip)) {
        cover?.let {
            Image(
                it, null, Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)))
                },
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.align(Alignment.TopCenter).padding(top = 22.dp, start = 16.dp, end = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = T.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Medium), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(subtitle, style = T.small, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).clip(CircleShape).background(Color.White)
                .clickable(role = Role.Button, onClickLabel = "Play $title", onClick = onPlay).padding(horizontal = 22.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Ic.Play, null, tint = Color(0xFF161915), modifier = Modifier.size(16.dp))
            Text("Play now", style = T.label.copy(fontWeight = FontWeight.Medium), color = Color(0xFF161915))
        }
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
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(c.text.copy(alpha = 0.3f)))
            Spacer(Modifier.weight(1f))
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
