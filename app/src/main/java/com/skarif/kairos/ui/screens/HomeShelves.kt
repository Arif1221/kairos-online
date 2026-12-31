package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.pane
import com.skarif.kairos.ui.theme.OnTop
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.Shelf
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.components.shine
import com.skarif.kairos.ui.components.frostFill
import com.skarif.kairos.ui.components.clearPane
import com.skarif.kairos.ui.components.clearEdge
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/*
 * The Kairos template's Home sections below the top (docs/mockups/home-sections.html): each one
 * shaped by what it holds instead of every shelf being the same row of squares.
 */

/** Clear glass: the cards' own over the moving pictures, with light on its edge. Elsewhere a light fill and no edge line (a line round every panel made Home busy). */
@Composable
internal fun Modifier.clearGlass(radius: Dp): Modifier {
    val fill = frostFill() ?: return clip(RoundedCornerShape(radius)).pane(Color.White.copy(alpha = if (P.colors.dark) 0.09f else 0.45f))
    val pane = clip(RoundedCornerShape(radius))
    if (!clearPane()) return pane.pane(fill)
    return (if (P.colors.dark) pane.background(shine(fill)) else pane.pane(fill)).clearEdge(RoundedCornerShape(radius), P.colors.dark)
}

/** A heading with a small line icon before it and "See all" spelled out. */
@Composable
internal fun IconShelfHeader(icon: ImageVector?, title: String, onSeeAll: (() -> Unit)?) {
    val c = P.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(17.dp), tint = c.muted)
            Spacer(Modifier.width(8.dp))
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = T.h2, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onSeeAll != null) Row(
            Modifier.heightIn(min = 48.dp).cardClick("See all $title", onClick = onSeeAll).padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("See all", style = T.small, color = c.muted)
            Icon(Ic.Chevron, null, Modifier.size(16.dp), tint = c.muted)
        }
    }
}

/** Jump back in: big cards, the song on a clear glass foot; tapping the card plays it. */
@Composable
internal fun BigShelf(vm: MainViewModel, title: String, songs: List<SongEntity>, onSong: (SongEntity) -> Unit, onSeeAll: (() -> Unit)?, onPlay: (Int) -> Unit) {
    Column {
        IconShelfHeader(Ic.Music, title, onSeeAll)
        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(songs, key = { _, s -> "big${s.id}" }) { i, s ->
                Box(
                    Modifier.size(220.dp, 250.dp).clip(RoundedCornerShape(26.dp))
                        .cardClick("Play ${s.title}", onLongClick = { onSong(s) }) { onPlay(i) },
                ) {
                    // A square cover a little bigger than the card, cropped to the card's shape.
                    Box(Modifier.align(Alignment.Center).requiredSize(250.dp)) { ItemArt(vm, OnlineItem.Track(s), 250.dp, corner = 0.dp) }
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp)).background(Color(0x99141020))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = T.rowTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.artist, style = T.small, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** A plain cover with its name under it, for inside the panels below. */
@Composable
private fun SmallCover(vm: MainViewModel, item: OnlineItem, size: Dp, corner: Dp, sub: String?, onLong: (() -> Unit)?, onClick: () -> Unit) {
    val c = P.colors
    Column(Modifier.width(size).cardClick((if (item is OnlineItem.Track) "Play " else "Open ") + item.title(), onLongClick = onLong, onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ItemArt(vm, item, size, corner = corner)
        Text(item.title(), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!sub.isNullOrEmpty()) Text(sub, Modifier.offset(y = (-4).dp), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** More from an artist: one glass panel led by the artist; a tap on a song plays them from there. */
@Composable
internal fun ArtistPanel(vm: MainViewModel, shelf: Shelf, onSong: (SongEntity) -> Unit, onSeeAll: () -> Unit, onOpen: (OnlineItem) -> Unit) {
    val c = P.colors
    val artist = shelf.key.removePrefix("more:")
    val face = shelf.items.firstOrNull()
    OnTop { Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp).fillMaxWidth().clearGlass(26.dp).padding(vertical = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().cardClick("See all from $artist", onClick = onSeeAll).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (face != null) Box(Modifier.size(52.dp).clip(CircleShape)) { ItemArt(vm, face, 52.dp, corner = 26.dp) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("More from", style = T.small, color = c.muted)
                Text(artist, Modifier.semantics { heading() }, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        ShelfRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(shelf.items, key = { _, it -> "ap" + it.key }) { _, item ->
                SmallCover(vm, item, 96.dp, 14.dp, null, (item as? OnlineItem.Track)?.let { t -> { onSong(t.song) } }) { onOpen(item) }
            }
        }
    } }
}

/** Your artists: bigger circles with a light ring; the one you're playing is marked. */
@Composable
internal fun ArtistCircles(vm: MainViewModel, shelf: Shelf, onSeeAll: () -> Unit, onOpen: (OnlineItem) -> Unit) {
    val c = P.colors
    val now by vm.currentSong.collectAsStateWithLifecycle()
    val playing = now?.artist?.lowercase()
    Column {
        IconShelfHeader(Ic.Person, shelf.title, onSeeAll)
        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(shelf.items, key = { _, it -> "ar" + it.key }) { _, item ->
                val name = item.title()
                val here = playing != null && (playing == name.lowercase() || playing.split(",", "&", " feat").any { it.trim() == name.lowercase() })
                Column(Modifier.width(104.dp).cardClick("Open $name") { onOpen(item) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(104.dp).border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape).padding(4.dp),
                    ) { ItemArt(vm, item, 96.dp) }
                    Spacer(Modifier.height(6.dp))
                    Text(name, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    if (here) Text(
                        "Playing",
                        Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 8.dp, vertical = 1.dp),
                        style = T.smallBold.copy(fontSize = 11.sp), color = Color(0xFF111111),
                    )
                }
            }
        }
    }
}

/** New releases: tall posters, the newest two tagged "New". */
@Composable
internal fun PosterShelf(vm: MainViewModel, shelf: Shelf, onSong: (SongEntity) -> Unit, onSeeAll: () -> Unit, onOpen: (OnlineItem) -> Unit) {
    val c = P.colors
    Column {
        IconShelfHeader(Ic.Discover, shelf.title, onSeeAll)
        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(shelf.items, key = { _, it -> "po" + it.key }) { i, item ->
                Column(
                    Modifier.width(140.dp).cardClick("Open ${item.title()}", onLongClick = (item as? OnlineItem.Track)?.let { t -> { onSong(t.song) } }) { onOpen(item) },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(140.dp, 186.dp).clip(RoundedCornerShape(20.dp))) {
                        Box(Modifier.align(Alignment.Center).requiredSize(186.dp)) { ItemArt(vm, item, 186.dp, corner = 0.dp) }
                        if (i < 2) Text(
                            "New",
                            Modifier.padding(8.dp).clip(RoundedCornerShape(50)).background(Color(0x73141020)).padding(horizontal = 8.dp, vertical = 2.dp),
                            style = T.smallBold.copy(fontSize = 11.sp), color = Color.White,
                        )
                    }
                    Text(item.title(), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle().substringAfter("Album · ").substringAfter("Playlist · "), Modifier.offset(y = (-4).dp), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Charts: a numbered chart in a glass panel, the top three (See all has the rest). */
@Composable
internal fun ChartPanel(vm: MainViewModel, shelf: Shelf, onSong: (SongEntity) -> Unit, onSeeAll: () -> Unit, onOpen: (OnlineItem) -> Unit) {
    val c = P.colors
    Column {
        IconShelfHeader(Ic.Stats, shelf.title, onSeeAll)
        OnTop { Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clearGlass(26.dp).padding(horizontal = 12.dp, vertical = 4.dp)) {
            shelf.items.take(3).forEachIndexed { i, item ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
                Row(
                    Modifier.fillMaxWidth().cardClick("Open ${item.title()}", onLongClick = (item as? OnlineItem.Track)?.let { t -> { onSong(t.song) } }) { onOpen(item) }
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}", Modifier.width(30.dp), style = T.h2.copy(fontSize = 24.sp), color = c.text.copy(alpha = 0.9f), textAlign = TextAlign.Center)
                    Spacer(Modifier.width(12.dp))
                    ItemArt(vm, item, 46.dp, corner = 12.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(item.title(), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.subtitle().substringAfter("Album · ").substringAfter("Playlist · "), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } }
    }
}

/** Playlists for you: covers stacked like a small deck. */
@Composable
internal fun DeckShelf(vm: MainViewModel, shelf: Shelf, onSeeAll: () -> Unit, onOpen: (OnlineItem) -> Unit) {
    val c = P.colors
    Column {
        IconShelfHeader(Ic.Playlist, shelf.title, onSeeAll)
        ShelfRow(contentPadding = PaddingValues(start = 18.dp, end = 34.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            itemsIndexed(shelf.items, key = { _, it -> "dk" + it.key }) { _, item ->
                Column(Modifier.width(132.dp).cardClick("Open ${item.title()}") { onOpen(item) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(132.dp)) {
                        // One soft card behind, peeking up and to the right.
                        Box(Modifier.size(132.dp).graphicsLayer { translationX = 10.dp.toPx(); translationY = -10.dp.toPx(); scaleX = 0.94f; scaleY = 0.94f }
                            .clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.16f)))
                        ItemArt(vm, item, 132.dp, corner = 20.dp)
                    }
                    Text(item.title(), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
