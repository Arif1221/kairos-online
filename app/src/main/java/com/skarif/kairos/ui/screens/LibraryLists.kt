package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.OnTop
import androidx.compose.foundation.layout.Arrangement
import com.skarif.kairos.ui.components.listPanel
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.SheetAction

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
    var menuFor by remember { mutableStateOf<OnlineItem?>(null) }
    menuFor?.let { LikedItemSheet(vm, it, onOpenNowPlaying) { menuFor = null } }
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
        ) {
            item(key = "head") {
                PageHeader(
                    mixedHeadline((if (online) "Liked " else "All ") to false, "artists" to true), onBack,
                    subtitle = if (online) countLabel(liked.size, "artist") + if (liked.isNotEmpty()) ". Hold one for more." else "" else countLabel(artists.size, "artist"),
                    name = "Artists",
                    center = if (view.available) ({ SourceToggle(online, view.set) }) else null,
                )
            }
            if (online) {
                if (liked.isEmpty()) item(key = "empty-online") {
                    EmptyState(Ic.Person, "No liked artists", "Open an artist and tap Like to keep them here.")
                }
                itemsIndexed(liked, key = { _, it -> "ol" + it.key }) { i, item ->
                    OnTop { Box(Modifier.listPanel(i == 0, i == liked.lastIndex)) {
                        OnlinePageRow(vm, item, onLongClick = { menuFor = item }) {
                            nav.artist(if (item.id.startsWith("_:")) "_" else item.id, item.name)
                        }
                    } }
                }
            } else {
                if (artists.isEmpty()) item(key = "empty") {
                    EmptyState(Ic.Person, "No artists yet", "Artists show up here once there's music on this phone.")
                }
                itemsIndexed(artists, key = { _, it -> "ar" + it.name.lowercase() }, contentType = { _, _ -> "artist" }) { ai, a ->
                    val name = a.name
                    val list = a.songs
                    OnTop { Row(
                        Modifier.animateItem().staggerIn(ai, offsetY = 10.dp).listPanel(ai == 0, ai == artists.lastIndex).fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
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
                    } }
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
    var menuFor by remember { mutableStateOf<OnlineItem?>(null) }
    menuFor?.let { LikedItemSheet(vm, it, onOpenNowPlaying = {}) { menuFor = null } }
    ScreenBackground {
        LazyVerticalGrid(
            GridCells.Fixed(cols),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                PageHeader(
                    mixedHeadline((if (online) "Liked " else "All ") to false, "albums" to true), onBack,
                    subtitle = if (online) countLabel(liked.size, "album or playlist", "albums and playlists") + if (liked.isNotEmpty()) ". Hold one for more." else ""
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
                            title = item.title, onLongClick = { menuFor = item },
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

/**
 * Hold on a liked album, playlist or artist: the same kind of menu every list has. Play and the
 * rest load its songs first; Remove takes it out of your liked ones.
 */
@Composable
internal fun LikedItemSheet(vm: MainViewModel, item: OnlineItem, onOpenNowPlaying: () -> Unit, onDismiss: () -> Unit) {
    val nav = LocalOnlineNav.current
    val scope = rememberCoroutineScope()
    var download by remember { mutableStateOf<List<SongEntity>?>(null) }
    download?.let { DownloadSheet(vm, it) { download = null; onDismiss() }; return }
    val (title, sub, art, isArtist) = when (item) {
        is OnlineItem.Collection -> listOf(item.title, listOfNotNull(if (item.isAlbum) "Album" else "Playlist", item.owner).joinToString(" · "), item.art, false)
        is OnlineItem.Artist -> listOf(item.name, "Artist", item.art, true)
        else -> return
    }
    // Loads the songs, then does [act] with them (nothing if it can't load).
    fun withSongs(act: (List<SongEntity>) -> Unit) {
        scope.launch {
            val r = when (item) {
                is OnlineItem.Collection -> (vm.onlineUi.collection(item.id) as? Loadable.Ready)?.value?.songs
                is OnlineItem.Artist -> (vm.onlineUi.artist(item.id, item.name) as? Loadable.Ready)?.value?.songs
                else -> null
            }
            if (!r.isNullOrEmpty()) act(r)
        }
    }
    val kind = if (isArtist as Boolean) "artists" else if ((item as? OnlineItem.Collection)?.isAlbum == true) "albums" else "playlists"
    ActionSheet(
        title = title as String, subtitle = sub as String,
        art = { RemoteArt(vm, art as String?, 52.dp, corner = if (isArtist) 26.dp else 12.dp) },
        groups = listOf(
            listOf(
                SheetAction("Open", Ic.Chevron) {
                    when (item) {
                        is OnlineItem.Collection -> nav.collection(item.id)
                        is OnlineItem.Artist -> nav.artist(if (item.id.startsWith("_:")) "_" else item.id, item.name)
                        else -> Unit
                    }
                },
                SheetAction("Play", Ic.Play) { withSongs { vm.play(it, 0, title); onOpenNowPlaying() } },
                SheetAction("Shuffle", Ic.Shuffle) { withSongs { vm.shuffle(it, from = title); onOpenNowPlaying() } },
            ),
            listOf(
                SheetAction("Play next", Ic.Queue) { withSongs { vm.playNext(it) } },
                SheetAction("Add to queue", Ic.AddQueue) { withSongs { vm.addToQueue(it) } },
                SheetAction("Download…", Ic.DownArrow, keepOpen = true) { withSongs { download = it } },
            ),
            listOf(
                SheetAction("Remove from your $kind", Ic.HeartFilled, destructive = true) { when (item) { is OnlineItem.Collection -> vm.onlineUi.toggleLike(item); is OnlineItem.Artist -> vm.onlineUi.toggleLike(item); else -> Unit } },
            ),
        ),
        onDismiss = onDismiss,
    )
}
