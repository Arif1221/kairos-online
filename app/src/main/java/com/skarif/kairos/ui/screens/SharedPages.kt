package com.skarif.kairos.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.skarif.kairos.ui.components.ShelfRow
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineArtist
import com.skarif.kairos.online.OnlineCollection
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.components.GroupLabel
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** Art from a URL that fills its box (hero images), cached with the rest of the art. */
@Composable
fun RemoteFill(vm: MainViewModel, url: String?, modifier: Modifier = Modifier) {
    val px = 1080
    val bmp by produceState<Bitmap?>(url?.let { vm.cachedRemoteArt(it, px) }, url) {
        if (value == null && url != null) value = vm.remoteArt(url, px)
    }
    val img = bmp
    val fade = remember(url) { Animatable(if (img != null) 1f else 0f) }
    LaunchedEffect(img) { if (img != null) fade.animateTo(1f, tween(260)) }
    Box(modifier.background(P.colors.tint)) {
        if (img != null) Image(img.asImageBitmap(), null, Modifier.matchParentSize().graphicsLayer { alpha = fade.value }, contentScale = ContentScale.Crop)
    }
}

/**
 * The online half of a shared artist page: the artist's songs and releases from the
 * streaming source, under their own label so the two sources never mix. [onlineId] is the
 * channel id the page was opened with ("_" when found by name).
 */
fun LazyListScope.onlineArtistGroup(
    vm: MainViewModel,
    state: Loadable<OnlineArtist>?,
    onlineId: String,
    showAll: Boolean,
    onShowAll: () -> Unit,
    onRetry: () -> Unit,
    nowSongId: Long?,
    favs: Set<Long>,
    onSongMenu: (SongEntity) -> Unit,
    onOpenNowPlaying: () -> Unit,
    /** False when the Offline / Online switch is the label (the Online view). */
    showHeader: Boolean = true,
    /** While selecting: whether a song is ticked (null when not selecting), and a tap's toggle. */
    selected: ((SongEntity) -> Boolean)? = null,
    onToggle: (SongEntity) -> Unit = {},
) {
    val name = vm.onlineName ?: return
    when (val s = state) {
        null -> Unit
        is Loadable.Loading -> items(6, key = { "online-loading$it" }) { SkeletonRow() }
        is Loadable.Failed -> item(key = "online-failed") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Couldn't load from $name", Modifier.weight(1f), style = T.body, color = P.colors.text)
                Pill("Retry", onRetry)
            }
        }
        is Loadable.Ready -> {
            val a = s.value
            // In the Online view (no header) say so, instead of an empty page under the switch.
            if (a.songs.isEmpty() && a.collections.isEmpty()) {
                if (!showHeader) item(key = "online-none") { EmptyState(Ic.Discover, "Not on $name", "Nothing by this artist was found online.") }
                return
            }
            if (showHeader) item(key = "online-h") {
                GroupLabel("On $name · ${countLabel(a.songs.size, "song")}", Ic.Discover, Modifier.padding(top = 10.dp))
            }
            if (a.songs.isNotEmpty()) {
                // Downloads live in the round-button row under the cover now, not here.
                val shown = if (showAll) a.songs else a.songs.take(8)
                item(key = "online-popular-h") {
                    // Stage: a POPULAR heading over a numbered list, like its reference.
                    if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) SectionTitle("Popular", Modifier.padding(top = 18.dp, bottom = 8.dp))
                }
                itemsIndexed(shown, key = { _, song -> "oa${song.id}" }, contentType = { _, _ -> "song" }) { i, song ->
                    Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) {
                        SongRow(
                            song, song.id == nowSongId, vm, favourite = song.id in favs, sayOnline = false,
                            number = if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) i + 1 else null,
                            onLongClick = { if (selected != null) onToggle(song) else onSongMenu(song) },
                            selected = selected?.invoke(song),
                        ) {
                            if (selected != null) onToggle(song) else { vm.play(a.songs, i, a.name); onOpenNowPlaying() }
                        }
                    }
                }
                if (!showAll && a.songs.size > 8) item(key = "online-more") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Pill("Show all ${a.songs.size}", onShowAll)
                    }
                }
            }
            if (a.collections.isNotEmpty()) {
                item(key = "online-rel-h") {
                    SectionTitle("Albums & playlists", Modifier.padding(top = 18.dp, bottom = 8.dp))
                }
                item(key = "online-rel") {
                    val nav = LocalOnlineNav.current
                    ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(a.collections, key = { it.id }, contentType = { "onlineCollection" }) { oc ->
                            Column(
                                Modifier.width(128.dp).cardClick("Open ${oc.title}") { nav.collection(oc.id) },
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RemoteArt(vm, oc.art, 128.dp, corner = 16.dp)
                                Text(oc.title, style = T.title, color = P.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(if (oc.isAlbum) "Album" else "Playlist", oc.owner).joinToString(" · "),
                                    style = T.small, color = P.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The online half of an album page (the matching album from the streaming source, under its own
 * label), or the whole list of an album or playlist opened from the streaming side. Nothing renders
 * when there is no match.
 */
fun LazyListScope.onlineAlbumGroup(
    vm: MainViewModel,
    state: Loadable<OnlineCollection?>?,
    onRetry: () -> Unit,
    nowSongId: Long?,
    favs: Set<Long>,
    onSongMenu: (SongEntity) -> Unit,
    onOpenNowPlaying: () -> Unit,
    /** False when the Offline / Online switch is the label (the Online view). */
    showHeader: Boolean = true,
    /** Track numbers: on for albums, off for playlists. */
    numbered: Boolean = true,
    /** False when the page already has the Download actions under its cover. */
    showDownloads: Boolean = true,
    selected: ((SongEntity) -> Boolean)? = null,
    onToggle: (SongEntity) -> Unit = {},
) {
    val name = vm.onlineName ?: return
    when (val s = state) {
        null -> Unit
        is Loadable.Loading -> items(6, key = { "online-album-loading$it" }) { SkeletonRow() }
        is Loadable.Failed -> item(key = "online-album-failed") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Couldn't load from $name", Modifier.weight(1f), style = T.body, color = P.colors.text)
                Pill("Retry", onRetry)
            }
        }
        is Loadable.Ready -> {
            val col = s.value?.takeIf { it.songs.isNotEmpty() }
            if (col == null) {
                // In the Online view (no header) say so, instead of an empty page under the switch.
                if (!showHeader) item(key = "online-album-none") { EmptyState(Ic.Discover, "Not on $name", "This album wasn't found online.") }
                return
            }
            if (showHeader) item(key = "online-album-h") {
                GroupLabel("On $name · Album", Ic.Discover, Modifier.padding(top = 10.dp))
            }
            if (showDownloads) item(key = "online-album-dl") { DownloadActions(vm, col.songs, Modifier.padding(horizontal = 18.dp)) }
            itemsIndexed(col.songs, key = { _, song -> "oal${song.id}" }, contentType = { _, _ -> "song" }) { i, song ->
                Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) {
                    SongRow(
                        song, song.id == nowSongId, vm, number = if (numbered) i + 1 else null, favourite = song.id in favs, sayOnline = false,
                        onLongClick = { if (selected != null) onToggle(song) else onSongMenu(song) },
                        selected = selected?.invoke(song),
                    ) {
                        if (selected != null) onToggle(song) else { vm.play(col.songs, i, col.title); onOpenNowPlaying() }
                    }
                }
            }
        }
    }
}
