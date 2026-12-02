package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.PlaylistUi
import com.skarif.kairos.ui.components.KairosSheet
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.navigationBarsPadding

import com.skarif.kairos.ui.components.liquidGlass
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.shadow
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.bleed
import com.skarif.kairos.ui.components.BackTabHeader
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.components.downloadRing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.skarif.kairos.ui.motion.staggerIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.online.OnlineArtist
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.OnlineCollection
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.GroupLabel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PillGroup
import com.skarif.kairos.ui.components.PlayShuffleRow
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.CoverAction
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.stretchTitle
import kotlinx.coroutines.launch
import com.skarif.kairos.ui.components.sharedCard
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import com.skarif.kairos.data.splitGenres
import com.skarif.kairos.data.genreKey
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.data.AlbumGroup
import com.skarif.kairos.ui.components.CollectionHero
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.SourceToggle
import com.skarif.kairos.ui.components.HeroKicker
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.ui.components.HintCard
import com.skarif.kairos.ui.components.OnTabReselected
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.TabHeader
import com.skarif.kairos.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Spotify's "Add to playlist": every playlist with a tick when it already holds the song(s), a
 * search box, and New playlist at the top. Ticks change only on screen; Done adds to the newly ticked
 * ones (never twice) and takes the songs out of the unticked ones, with one Undo for all of it.
 */
@Composable
fun PlaylistPickerSheet(vm: MainViewModel) {
    val songIds = vm.playlistPick.collectAsStateWithLifecycle().value ?: return
    val c = P.colors
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val songMap by vm.songMap.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val wanted = remember(songIds) { songIds.distinct() }
    // 2 = has every song, 1 = some, 0 = none.
    val start = remember(songIds) {
        playlists.associate { p -> val have = p.songs.mapTo(HashSet()) { it.id }; p.id to when (wanted.count { it in have }) { wanted.size -> 2; 0 -> 0; else -> 1 } }
    }
    val ticked = remember(songIds) { mutableStateMapOf<Long, Boolean>() }
    fun isOn(id: Long) = ticked[id] ?: (start[id] == 2)
    var query by rememberSaveable { mutableStateOf("") }
    var naming by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val pinned = settings.pinnedPlaylists
    val shown = remember(playlists, query, pinned) {
        playlists.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .sortedWith(compareByDescending<PlaylistUi> { it.id.toString() in pinned }.thenByDescending { it.id })
    }
    val first = songMap[wanted.first()]
    KairosSheet(onDismiss = { vm.closePlaylistPick() }) { close ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (first != null) SongArt(vm, first, 44.dp, corner = 10.dp)
                Column(Modifier.weight(1f)) {
                    Text("Add to playlist", style = T.h2, color = c.text)
                    Text(
                        if (wanted.size == 1) first?.title ?: "1 song" else countLabel(wanted.size, "song"),
                        style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (naming) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(48.dp).clip(Shapes.item).background(c.card).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                        if (newName.isEmpty()) Text("Playlist name", style = T.body, color = c.muted)
                        val focus = remember { FocusRequester() }
                        BasicTextField(
                            newName, { newName = it }, Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "New playlist name" },
                            singleLine = true, textStyle = T.body.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        )
                        LaunchedEffect(Unit) { focus.requestFocus() }
                    }
                    Pill("Create", {
                        vm.createPlaylistWith(newName.ifBlank { "New playlist" }, wanted)
                        vm.closePlaylistPick(); close()
                    }, accent = true)
                }
            } else {
                Pill("New playlist", { naming = true }, icon = Ic.Plus, accent = true, modifier = Modifier.fillMaxWidth())
            }
            if (playlists.size > 6) PickerSearch(query, { query = it })
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(shown, key = { it.id }) { p ->
                val on = isOn(p.id)
                val partial = ticked[p.id] == null && start[p.id] == 1
                Row(
                    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { ticked[p.id] = it }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PlaylistArt(vm, "playlist:${p.id}", p.songs, Modifier.size(52.dp), corner = 12.dp)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (p.id.toString() in pinned) Icon(Ic.Pin, "Pinned", tint = c.accent, modifier = Modifier.size(14.dp))
                            Text(p.name, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            countLabel(p.songs.size, "song") + if (partial) " · has some of these" else "",
                            style = T.small, color = c.muted,
                        )
                    }
                    TickCircle(on, partial)
                }
            }
            if (shown.isEmpty()) item { Text(if (playlists.isEmpty()) "No playlists yet: make one above." else "No playlist called \"$query\"", Modifier.padding(18.dp), style = T.body, color = c.muted) }
        }
        val addTo = shown.map { it.id }.plus(ticked.keys).distinct().filter { ticked[it] == true && start[it] != 2 }.toSet()
        val removeFrom = ticked.filter { (id, v) -> !v && (start[id] ?: 0) > 0 }.keys
        Row(Modifier.fillMaxWidth().padding(18.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Cancel", { vm.closePlaylistPick(); close() }, Modifier.weight(1f))
            Pill(
                if (addTo.isEmpty() && removeFrom.isEmpty()) "Done" else "Save",
                {
                    vm.applyPlaylistPicks(wanted, addTo, removeFrom)
                    vm.closePlaylistPick(); close()
                },
                Modifier.weight(1f), accent = true,
            )
        }
    }
}

@Composable
private fun TickCircle(on: Boolean, partial: Boolean) {
    val c = P.colors
    val bg by animateColorAsState(if (on) c.accent else Color.Transparent, tween(180), label = "tick")
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(bg)
            .then(if (on) Modifier else Modifier.border(1.5.dp, c.muted, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            on -> Icon(Ic.Check, null, tint = c.onAccent, modifier = Modifier.size(15.dp))
            partial -> Box(Modifier.size(10.dp, 2.dp).background(c.muted))
        }
    }
}

@Composable
internal fun PickerSearch(value: String, onChange: (String) -> Unit, placeholder: String = "Find a playlist") {
    val c = P.colors
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(Shapes.item).background(c.card).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Ic.Search, null, tint = c.muted, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, style = T.body, color = c.muted)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
                singleLine = true, textStyle = T.body.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
        }
        if (value.isNotEmpty()) Icon(Ic.Close, "Clear", tint = c.muted, modifier = Modifier.size(18.dp).clip(CircleShape).clickable { onChange("") })
    }
}

/**
 * The bar shown while songs are selected (long-press menu > Select, or tap in selection mode): what
 * to do with all of them at once, Spotify-style. [onRemove] only on your own playlists.
 */
@Composable
fun SelectionBar(
    vm: MainViewModel, songs: List<SongEntity>, total: Int,
    onSelectAll: () -> Unit, onClear: () -> Unit, onRemove: (() -> Unit)?, modifier: Modifier = Modifier,
) {
    val c = P.colors
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val allLiked = songs.isNotEmpty() && songs.all { it.id in favs }
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp).cardSurface(Radius.card, c.sheet).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ic.Close, "End selection", onClear, size = 40.dp)
            Text("${songs.size} selected", Modifier.weight(1f).padding(start = 12.dp), style = T.title, color = c.text)
            if (songs.size < total) Pill("Select all", onSelectAll) else Pill("Clear", onClear)
        }
        val enabled = songs.isNotEmpty()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            BarAction(Ic.Play, "Play", enabled) { vm.play(songs, 0, "Selected songs"); onClear() }
            BarAction(Ic.Queue, "Play next", enabled) { vm.playNext(songs); onClear() }
            BarAction(Ic.PlaylistAdd, "Add to…", enabled) { vm.pickPlaylist(songs.map { it.id }) }
            BarAction(if (allLiked) Ic.HeartFilled else Ic.Heart, if (allLiked) "Unlike" else "Like", enabled) {
                songs.map { it.id }.distinct().forEach { id -> if ((id in favs) == allLiked) vm.toggleFavorite(id) }
                vm.notify(if (allLiked) "Removed ${countLabel(songs.size, "song")} from Favourites" else "Added ${countLabel(songs.size, "song")} to Favourites")
                onClear()
            }
            if (onRemove != null) BarAction(Ic.Trash, "Remove", enabled) { onRemove(); onClear() }
            else if (vm.onlineName != null && songs.any { it.isOnline }) BarAction(Ic.DownArrow, "Download", enabled) {
                vm.onlineUi.download(songs.filter { it.isOnline }); onClear()
            }
        }
    }
}

@Composable
private fun BarAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = P.colors
    Column(
        Modifier.clip(Shapes.item).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }.padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(22.dp))
        Text(label, style = T.small, color = c.text)
    }
}
