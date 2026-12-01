package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import androidx.compose.foundation.lazy.items
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.SourceToggle
import androidx.compose.runtime.LaunchedEffect
import com.skarif.kairos.ui.motion.rememberRubberBand
import com.skarif.kairos.ui.motion.rememberIosFling

/**
 * Every artist: the ones on this phone (Offline), and the ones you liked online (Online), behind
 * the app-wide switch. One page for both, so there is no separate "liked artists" page that looks different.
 * [startOnline] opens it on the liked side (Library's Liked artists tile).
 */
@Composable
fun ArtistsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenCollection: (String) -> Unit, onOpenNowPlaying: () -> Unit, startOnline: Boolean = false) {
    val menu = LocalCollectionMenu.current
    val nav = LocalOnlineNav.current
    val c = P.colors
    val artists by vm.artists.collectAsStateWithLifecycle()
    val liked by vm.onlineUi.likedArtists.collectAsStateWithLifecycle()
    // The app-wide Offline / Online switch; the Library's liked tiles open the page on Online.
    val view = rememberSourceView(vm)
    LaunchedEffect(Unit) { if (startOnline && view.available && !view.online) view.set(true) }
    val online = view.online
    val band = rememberRubberBand()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(),
            flingBehavior = rememberIosFling(),
            overscrollEffect = band,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
        ) {
            item(key = "head") {
                PageHeader(
                    mixedHeadline((if (online) "Liked " else "All ") to false, "artists" to true), onBack, band = band,
                    subtitle = if (online) countLabel(liked.size, "artist") + if (liked.isNotEmpty()) ". Hold one to remove it." else "" else countLabel(artists.size, "artist"),
                    name = "Artists",
                    center = if (view.available) ({ SourceToggle(online, view.set) }) else null,
                )
            }
            if (online) {
                if (liked.isEmpty()) item(key = "empty-online") {
                    EmptyState(Ic.Person, "No liked artists", "Open an artist and tap Like to keep them here.")
                }
                items(liked, key = { "ol" + it.key }) { item ->
                    OnlinePageRow(vm, item, onLongClick = { vm.onlineUi.toggleLike(item) }) {
                        nav.artist(if (item.id.startsWith("_:")) "_" else item.id, item.name)
                    }
                }
            } else {
                if (artists.isEmpty()) item(key = "empty") {
                    EmptyState(Ic.Person, "No artists yet", "Artists show up here once there's music on this phone.")
                }
                itemsIndexed(artists, key = { _, it -> "ar" + it.name.lowercase() }, contentType = { _, _ -> "artist" }) { ai, a ->
                    val name = a.name
                    val list = a.songs
                    Row(
                        Modifier.animateItem().staggerIn(ai, offsetY = 10.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                            .cardClick("Open $name", onLongClick = { menu("artist:$name") }) { onOpenCollection("artist:$name") }
                            .clip(Shapes.item).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SongArt(vm, list.first(), 52.dp, corner = 26.dp)
                        Column(Modifier.weight(1f)) {
                            Text(name, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${countLabel(list.size, "song")}, ${countLabel(a.albums, "album")}", style = T.small, color = c.muted)
                        }
                        CircleButton(Ic.Play, "Play $name", { vm.play(list, 0, name); onOpenNowPlaying() }, size = 44.dp, container = c.card)
                    }
                }
            }
        }
    }
}

/**
 * Every album: the cover grid of the ones on this phone, and (online build) the albums and
 * playlists you liked online, behind one switch. [startOnline] opens it on the liked side.
 */
@Composable
fun AlbumsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenCollection: (String) -> Unit, startOnline: Boolean = false) {
    val nav = LocalOnlineNav.current
    val albums by vm.albums.collectAsStateWithLifecycle()
    val liked by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // The app-wide Offline / Online switch; the Library's liked tiles open the page on Online.
    val view = rememberSourceView(vm)
    LaunchedEffect(Unit) { if (startOnline && view.available && !view.online) view.set(true) }
    val online = view.online
    val cols = settings.look.libraryColumns
    val band = rememberRubberBand()
    ScreenBackground {
        LazyVerticalGrid(
            GridCells.Fixed(cols),
            Modifier.fillMaxSize(),
            flingBehavior = rememberIosFling(),
            overscrollEffect = band,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                PageHeader(
                    mixedHeadline((if (online) "Liked " else "All ") to false, "albums" to true), onBack, band = band,
                    subtitle = if (online) countLabel(liked.size, "album or playlist", "albums and playlists") + if (liked.isNotEmpty()) ". Hold one to remove it." else ""
                    else countLabel(albums.size, "album"),
                    name = "Albums",
                    center = if (view.available) ({ SourceToggle(online, view.set) }) else null,
                )
            }
            if (online) {
                if (liked.isEmpty()) item(key = "empty-online", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(Ic.Disc, "No liked albums", "Open an album or playlist and tap Like to keep it here.")
                }
                gridItemsIndexed(liked, key = { _, it -> "ol" + it.key }, contentType = { _, _ -> "album" }) { i, item ->
                    Box(Modifier.animateItem().staggerIn(i / cols, offsetY = 16.dp, startScale = 0.94f).gridGutter(i, cols)) {
                        RemoteCoverTile(
                            vm, item.art, key = REMOTE_PREFIX + item.id,
                            kicker = listOfNotNull(if (item.isAlbum) "Album" else "Playlist", item.owner).joinToString(" · "),
                            title = item.title, onLongClick = { vm.onlineUi.toggleLike(item) },
                        ) { nav.collection(item.id) }
                    }
                }
            } else {
                if (albums.isEmpty()) item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(Ic.Disc, "No albums yet", "Albums show up here once there's music on this phone.")
                }
                gridItemsIndexed(albums, key = { _, g -> "al" + g.id }, contentType = { _, _ -> "album" }) { i, g ->
                    Box(Modifier.animateItem().staggerIn(i / cols, offsetY = 16.dp, startScale = 0.94f).gridGutter(i, cols)) {
                        CoverTile(vm, g.songs.first(), key = "album:${g.id}", kicker = g.artist, title = g.title) { onOpenCollection("album:${g.id}") }
                    }
                }
            }
        }
    }
}
