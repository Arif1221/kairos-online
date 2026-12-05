package com.skarif.kairos.ui.screens

import androidx.compose.runtime.mutableStateListOf
import androidx.activity.compose.BackHandler
import androidx.compose.material3.HorizontalDivider
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.skarif.kairos.ui.motion.staggerIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.SongSort
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.TabHeader
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.ScanState
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.launch
import java.text.NumberFormat
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.skarif.kairos.data.CoverColour
import com.skarif.kairos.data.LibraryCard
import com.skarif.kairos.data.LibraryCards
import com.skarif.kairos.data.libraryLetter
import com.skarif.kairos.ui.components.OnTabReselected
import com.skarif.kairos.ui.theme.Radius


private class LetterRun(val letter: Char?, val start: Int, val songs: List<SongEntity>)

private enum class LibTab(val label: String) { SONGS("Songs"), ALBUMS("Albums"), ARTISTS("Artists"), GENRES("Genres") }

/** Items above the first song/album/artist in the grid. */
private const val HEADER_ITEMS = 2

private fun letterOf(s: SongEntity, sort: SongSort, ignoreArticles: Boolean = false, keys: Map<String, String> = emptyMap()): Char {
    val raw = when (sort) {
        SongSort.ARTIST -> s.artist
        SongSort.ALBUM -> s.album
        else -> s.title
    }
    // Reuse the key the ViewModel already worked out off the main thread ("0…" = #, "1x…" = X).
    val k = keys[raw] ?: return libraryLetter(raw, ignoreArticles)
    return if (k.startsWith("0") || k.length < 2) '#' else k[1].uppercaseChar().takeIf { it in 'A'..'Z' } ?: '#'
}

/**
 * Design reference: the finance "history" screen, a dark panel with a big number over a list.
 * Tabs for songs / albums / artists, an A-Z scroller for long lists, and a compact bar that
 * slides in once the big header has scrolled away.
 */
@Composable
fun LibraryScreen(
    vm: MainViewModel,
    onOpenNowPlaying: () -> Unit,
    onSettings: () -> Unit,
    onMenu: () -> Unit = onSettings,
    onFolders: () -> Unit,
    onSort: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenCollection: (String) -> Unit,
    onPlaylists: () -> Unit = {},
    onDownloads: () -> Unit = {},
    onOpenArtists: () -> Unit = {},
    onOpenAlbums: () -> Unit = {},
) {
    val c = P.colors
    val menu = LocalCollectionMenu.current
    val songs by vm.sortedSongs.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val art by vm.artwork.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Album and genre tiles per row (Settings > Library). Songs and artists stay one per row.
    val cols = settings.look.libraryColumns
    val scan by vm.scan.collectAsStateWithLifecycle()
    // Collected once here, not once per row.
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val sortKeys by vm.sortKeys.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(LibTab.SONGS) }
    val sourceView = rememberSourceView(vm)
    val likedArtists by vm.onlineUi.likedArtists.collectAsStateWithLifecycle()
    val likedAlbums by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val fmt = remember { NumberFormat.getIntegerInstance() }

    var filter by rememberSaveable { mutableStateOf("") }
    // The colour picker stays out of sight until asked for.
    var showColours by rememberSaveable { mutableStateOf(false) }
    val allAlbums by vm.albums.collectAsStateWithLifecycle()
    val allArtists by vm.artists.collectAsStateWithLifecycle()
    val allGenres by vm.genres.collectAsStateWithLifecycle()
    val allSongs = songs
    // The filter box filters whichever tab is open; every word must match, accents ignored.
    // Matching runs in the ViewModel off the main thread, on a pre-built index, after a short pause.
    val hits by vm.libraryHits.collectAsStateWithLifecycle()
    LaunchedEffect(filter) { vm.setLibraryFilter(filter) }
    val h = hits?.takeIf { filter.isNotBlank() }
    LaunchedEffect(h) { if (h != null && grid.firstVisibleItemIndex > 1) grid.scrollToItem(1) }
    val shownSongs = remember(allSongs, h) { h?.let { x -> allSongs.filter { it.id in x.songs } } ?: allSongs }
    val albums = remember(allAlbums, h) { h?.let { x -> allAlbums.filter { it.id in x.albums } } ?: allAlbums }
    val artists = remember(allArtists, h) { h?.let { x -> allArtists.filter { it.name in x.artists } } ?: allArtists }
    val genres = remember(allGenres, h) { h?.let { x -> allGenres.filter { it.name in x.genres } } ?: allGenres }
    val count = when (tab) { LibTab.SONGS -> shownSongs.size; LibTab.ALBUMS -> albums.size; LibTab.ARTISTS -> artists.size; LibTab.GENRES -> genres.size }
    // Singular at one, so the header never says "1 songs".
    val noun = when (tab) {
        LibTab.SONGS -> if (count == 1) "song" else "songs"
        LibTab.ALBUMS -> if (count == 1) "album" else "albums"
        LibTab.ARTISTS -> if (count == 1) "artist" else "artists"
        LibTab.GENRES -> if (count == 1) "genre" else "genres"
    }
    val hasLocal = allSongs.isNotEmpty()
    LaunchedEffect(hasLocal) { if (!hasLocal) tab = LibTab.SONGS }
    // The compact bar only appears once the header and the tile sections (tabs included) have scrolled
    // away, so it never sits on top of them and the tabs are never on screen twice.
    val collapsed by remember { derivedStateOf { grid.firstVisibleItemIndex >= HEADER_ITEMS } }
    val letterSorted = settings.songSort in setOf(SongSort.TITLE, SongSort.ARTIST, SongSort.ALBUM)
    // Songs sorted by title/artist/album are shown in runs under a letter header ("A", "B", ...).
    val runs = remember(shownSongs, settings.songSort, settings.ignoreArticles, filter, sortKeys) {
        if (!letterSorted || filter.isNotBlank()) listOf(LetterRun(null, 0, shownSongs))
        else {
            val out = ArrayList<LetterRun>()
            var start = 0
            while (start < shownSongs.size) {
                val l = letterOf(shownSongs[start], settings.songSort, settings.ignoreArticles, sortKeys)
                var end = start + 1
                while (end < shownSongs.size && letterOf(shownSongs[end], settings.songSort, settings.ignoreArticles, sortKeys) == l) end++
                out += LetterRun(l, start, shownSongs.subList(start, end))
                start = end
            }
            out
        }
    }
    // A-Z order with # first, each pointing at the grid row of its first header.
    val letters = remember(runs) {
        var row = HEADER_ITEMS
        runs.map { r -> val at = row; row += r.songs.size + (if (r.letter != null) 1 else 0); r.letter to at }
            .mapNotNull { (l, at) -> l?.let { it to at } }.distinctBy { it.first }
            .sortedBy { if (it.first == '#') ' ' else it.first }
    }

    // Selecting several songs (Select songs in a song's menu), by id.
    val picked = remember { mutableStateListOf<Long>() }
    var selecting by remember { mutableStateOf(false) }
    LaunchedEffect(tab) { if (tab != LibTab.SONGS) { picked.clear(); selecting = false } }
    BackHandler(selecting) { picked.clear(); selecting = false }
    actionsFor?.let { s ->
        SongActionsDialog(vm, s, onOpenAlbum, onSelect = { picked.clear(); picked.add(s.id); selecting = true }) { actionsFor = null }
    }
    if (creating) {
        var name by remember { mutableStateOf("") }
        KairosDialog(
            onDismissRequest = { creating = false },
            containerColor = c.sheet,
            title = { Text("New playlist", style = T.h2, color = c.text) },
            text = {
                OutlinedTextField(
                    name, { name = it }, singleLine = true, textStyle = T.body.copy(color = c.text),
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Playlist name", style = T.body, color = c.muted) },
                )
            },
            confirmButton = { Pill("Create", { if (name.isNotBlank()) { vm.createPlaylist(name.trim(), emptyList()); creating = false } }, accent = true) },
            dismissButton = { Pill("Cancel", { creating = false }) },
        )
    }
    val chip = c.chip
    val fg = c.text
    val soft = c.muted

    // How far down the list must land so its first row is not hidden under the compact bar (status bar + 104 dp).
    val barDensity = LocalDensity.current
    // Status-bar height from the View, not WindowInsets.statusBars: that Compose property
    // does not resolve in this file (it does in PlayerSheet/NowPlayingScreen), while the
    // View insets give the same top inset. 0 before the view is attached.
    val statusTopPx = LocalView.current.rootWindowInsets?.systemWindowInsetTop ?: 0
    val barClearPx = with(barDensity) { 104.dp.roundToPx() } + statusTopPx
    OnTabReselected(vm, "library") { grid.animateScrollToItem(0) }

    ScreenBackground {
        LazyVerticalGrid(
            GridCells.Fixed(cols),
            Modifier.fillMaxSize(),
            state = grid,
            contentPadding = PaddingValues(bottom = 230.dp),
            // Build rows a screen ahead while idle (pausable composition spreads it over frames).
            cacheWindow = LazyLayoutCacheWindow(ahead = 480.dp, behind = 160.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(if (tab == LibTab.ALBUMS || tab == LibTab.GENRES) 10.dp else 0.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                TabHeader(
                    "Your library",
                    // Menu on the left, like every other tab (Settings is in the menu).
                    left = { chipCol -> CircleButton(Ic.Menu, "Menu", onMenu, container = chipCol, content = fg) },
                    right = { chipCol -> CircleButton(Ic.Plus, "New playlist", { creating = true }, container = chipCol, content = fg) },
                    pull = { 0f },
                ) { chipCol ->
                    // The search bar stays visible now, with the sort control beside it.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchField(filter, { filter = it }, "Search your library", Modifier.weight(1f), container = chipCol, height = 48.dp)
                        CircleButton(Ic.Sort, "Sort", onSort, container = chipCol, content = fg)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "actions") {
                // A grid item lays its children out in a Box: without this Column the tiles and the
                // Shuffle row were drawn on top of each other.
                Column {
                // The reference layout: grouped tile sections, then Recently Played. Inside this
                // item so the A-Z scroller's item count (HEADER_ITEMS) stays the same.
                LibrarySections(vm, onOpenCollection, onPlaylists, onDownloads, onFolders)
                if (hasLocal) Box(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
                var tabsWidthPx by remember { mutableStateOf(0) }
                val tabsDensity = LocalDensity.current
                Box(
                    Modifier.fillMaxWidth().clip(Shapes.item)
                        .background(chip)
                        .border(c.hairlineWidth, c.hairlineSoft, Shapes.item)
                        .padding(4.dp)
                        .onSizeChanged { tabsWidthPx = it.width },
                ) {
                    // One pill that slides to the chosen tab, instead of each tab flipping its own background.
                    val gap = 4.dp
                    val slot = if (tabsWidthPx > 0) with(tabsDensity) { tabsWidthPx.toDp() - gap * (LibTab.entries.size - 1) } / LibTab.entries.size else 0.dp
                    val thumbX by animateDpAsState((slot + gap) * tab.ordinal, Motion.snappy(), label = "tabThumb")
                    if (slot > 0.dp) Box(
                        Modifier.offset { IntOffset(thumbX.roundToPx(), 0) }
                            .width(slot).height(42.dp).clip(Shapes.pill).background(c.ink),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        LibTab.entries.forEach { t ->
                            val on = t == tab
                            val labelColor by animateColorAsState(if (on) c.inkFg else fg, tween(200), label = "tabLabel")
                            Box(
                                Modifier.weight(1f).height(42.dp).clip(Shapes.pill)
                                    .selectable(on, role = Role.Tab) {
                                        tab = t
                                        scope.launch { grid.scrollToItem(0) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(t.label, style = T.label.copy(fontSize = 13.sp), maxLines = 1, color = labelColor)
                            }
                        }
                    }
                }

                }
                if (hasLocal) ActionRow(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)) {
                    Pill("Shuffle", { vm.shuffleAll(shownSongs); onOpenNowPlaying() }, accent = true, icon = Ic.Shuffle)
                    if (tab == LibTab.SONGS) {
                        Pill(settings.songSort.label, onSort, icon = Ic.Sort)
                        Pill("By colour", { showColours = !showColours }, selected = showColours, icon = Ic.Palette)
                    }
                    // Liked online artists and albums: the Online side of the Artists / Albums pages.
                    if (sourceView.available && tab == LibTab.ARTISTS) Pill("Liked online · ${likedArtists.size}", { onOpenCollection("online:artists") }, icon = Ic.Heart)
                    if (sourceView.available && tab == LibTab.ALBUMS) Pill("Liked online · ${likedAlbums.size}", { onOpenCollection("online:albums") }, icon = Ic.Heart)
                }
                // Mood by colour: shuffle songs whose cover is mostly this colour. A slim strip, no card around it.
                AnimatedVisibility(showColours && tab == LibTab.SONGS, enter = expandVertically(Motion.spatial()) + fadeIn(tween(200)), exit = shrinkVertically(Motion.spatial()) + fadeOut(tween(120))) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 6.dp)) {
                        CoverColour.entries.forEachIndexed { ci, col ->
                            Box(
                                Modifier.weight(1f).height(44.dp).staggerIn(ci, offsetY = 0.dp, startScale = 0.4f)
                                    .cardClick("Shuffle ${col.label.lowercase()} covers") { vm.playByColour(col) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(col.swatch)).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape))
                            }
                        }
                    }
                }
                }
            }
            when (tab) {
                LibTab.SONGS -> {
                    if (shownSongs.isEmpty() && filter.isNotBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyState(Ic.Search, "Nothing matches \"$filter\"", "Try fewer words. Accents and capitals don't matter.")
                        }
                    } else if (shownSongs.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                                    .cardSurface(Radius.item).padding(18.dp).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val ctx = LocalContext.current
                                var askedNo by rememberSaveable { mutableStateOf(0) }
                                var allowed by remember { mutableStateOf(hasAudioPermission(ctx)) }
                                val canRead = allowed || hasAudioPermission(ctx)
                                // Ask again from here. After two refusals Android stops showing its dialog: then open Settings.
                                val reask = rememberLauncherForActivityResult(
                                    ActivityResultContracts.RequestPermission(),
                                ) { ok -> if (ok) { allowed = true; vm.scanNow() } else askedNo++ }
                                Text(
                                    when {
                                        scan == ScanState.Scanning -> "Looking for songs…"
                                        !canRead -> if (vm.onlineName != null) "Local music is off \u2014 your streamed music still works."
                                            else "Local music is off. Turn on access to play the songs on this phone."
                                        else -> "No songs found. Check which folders are included, or copy music to this phone and scan again."
                                    },
                                    style = T.body, color = c.muted,
                                )
                                if (!canRead && askedNo < 2) Pill("Turn on local access", { reask.launch(audioPermission) }, accent = true, icon = Ic.Music)
                                else if (!canRead) Pill("Open settings", {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                                .setData(Uri.fromParts("package", ctx.packageName, null)),
                                        )
                                    }
                                }, accent = true, icon = Ic.Settings)
                                else if (scan != ScanState.Scanning) Pill("Choose folders", onFolders, accent = true, icon = Ic.Folder)
                            }
                        }
                    }
                    runs.forEach { run ->
                        if (run.letter != null) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "h${run.start}", contentType = "letter") {
                                Text(
                                    "${run.letter}", Modifier.animateItem().padding(start = 22.dp, top = 14.dp, bottom = 4.dp),
                                    style = T.title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = c.accent,
                                )
                            }
                        }
                        itemsIndexed(run.songs, key = { _, s -> s.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }, contentType = { _, _ -> "song" }) { i, s ->
                            // Rows glide into place when the filter or sort changes, instead of jumping.
                            Box(Modifier.animateItem().staggerIn(run.start + i, offsetY = 10.dp).padding(end = if (letters.isNotEmpty()) 22.dp else 0.dp)) {
                                val toggle = { if (s.id in picked) picked.remove(s.id) else picked.add(s.id); if (picked.isEmpty()) selecting = false }
                                SongRow(
                                    s, playing = s.id == now.songId, vm, favourite = s.id in favs,
                                    onLongClick = { if (selecting) toggle() else actionsFor = s },
                                    selected = if (selecting) s.id in picked else null,
                                ) {
                                    if (selecting) toggle() else {
                                        vm.play(shownSongs, run.start + i, "Your library")
                                        onOpenNowPlaying()
                                    }
                                }
                            }
                        }
                    }
                }
                LibTab.ALBUMS -> {
                    itemsIndexed(albums, key = { _, g -> "al" + g.id }, contentType = { _, _ -> "album" }) { i, g ->
                        Box(Modifier.animateItem().staggerIn(i / cols, offsetY = 16.dp, startScale = 0.94f).gridGutter(i, cols)) {
                            CoverTile(vm, g.songs.first(), key = "album:${g.id}", kicker = g.artist, title = g.title) { onOpenCollection("album:${g.id}") }
                        }
                    }
                }
                LibTab.ARTISTS -> {
                    itemsIndexed(artists, key = { _, it -> "ar" + it.name.lowercase() }, span = { _, _ -> GridItemSpan(maxLineSpan) }, contentType = { _, _ -> "artist" }) { ai, a ->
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
                LibTab.GENRES -> {
                    if (genres.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "No genre tags found in your music. Genres come from the files' tags.",
                                Modifier.padding(18.dp), style = T.body, color = c.muted,
                            )
                        }
                    }
                    itemsIndexed(genres, key = { _, g -> "ge" + g.name.lowercase() }, contentType = { _, _ -> "genre" }) { i, g ->
                        Box(Modifier.animateItem().staggerIn(i / cols, offsetY = 16.dp, startScale = 0.94f).gridGutter(i, cols)) {
                            CoverTile(vm, g.songs.first(), key = "genre:${g.name}", kicker = countLabel(g.songs.size, "song"), title = g.name) {
                                onOpenCollection("genre:${g.name}")
                            }
                        }
                    }
                }
            }
        }

        // Compact bar once the sections and tabs have scrolled away: count, sort, and back to top.
        // Solid background: text used to show through the frosted panel.
        AnimatedVisibility(
            collapsed,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically(tween(260)) { -it } + fadeIn(),
            exit = slideOutVertically(tween(200)) { -it } + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth().background(c.bg).statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Library", style = T.title, color = fg)
                        Text("${fmt.format(count)} $noun", style = T.small.copy(fontFeatureSettings = "tnum"), color = soft)
                    }
                    // What you reach for while scrolling a long list, without going back to the top first.
                    CircleButton(Ic.Search, "Search ${tab.label.lowercase()}", { scope.launch { grid.animateScrollToItem(0) } }, size = 40.dp, container = chip, content = fg)
                    if (hasLocal) CircleButton(Ic.Shuffle, "Shuffle ${tab.label.lowercase()}", { vm.shuffleAll(shownSongs); onOpenNowPlaying() }, size = 40.dp, container = chip, content = fg)
                    if (tab == LibTab.SONGS) CircleButton(Ic.Sort, "Sort songs", onSort, size = 40.dp, container = chip, content = fg)
                    CircleButton(Ic.Up, "Back to top", { scope.launch { grid.animateScrollToItem(0) } }, size = 40.dp, container = c.ink, content = c.inkFg)
                }
                // The tabs too: switch between Songs, Albums, Artists and Genres from wherever you are in the list.
                if (hasLocal) Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LibTab.entries.forEach { t ->
                        val on = t == tab
                        Box(
                            Modifier.weight(1f).height(34.dp).clip(CircleShape)
                                .background(if (on) c.ink else chip)
                                .selectable(on, role = Role.Tab) {
                                    tab = t
                                    // Land on the first row of the new list, not back up at the header.
                                    scope.launch { grid.scrollToItem(HEADER_ITEMS, -barClearPx) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(t.label, style = T.label.copy(fontSize = 12.sp), maxLines = 1, color = if (on) c.inkFg else fg)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.8.dp).background(c.line.copy(alpha = 0.25f)))
            }
        }

        // The A-Z strip appears once the tile sections and the Songs / Albums tabs have scrolled away, so it
        // never sits on top of them (it used to cover the header count and the tab bar).
        val listInView by remember { derivedStateOf { grid.firstVisibleItemIndex >= HEADER_ITEMS } }
        if (tab == LibTab.SONGS && letters.size > 3 && shownSongs.size > 40) {
            AnimatedVisibility(
                listInView,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = fadeIn(tween(160)), exit = fadeOut(tween(120)),
            ) {
                FastScroller(
                    letters = letters.map { it.first },
                    onPick = { idx -> scope.launch { grid.scrollToItem(letters[idx].second) } },
                    modifier = Modifier.padding(end = 2.dp, top = 120.dp, bottom = 200.dp),
                )
            }
        }
        AnimatedVisibility(
            selecting, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            val byId = remember(shownSongs) { shownSongs.associateBy { it.id } }
            SelectionBar(
                vm, picked.mapNotNull { byId[it] }, shownSongs.size,
                onSelectAll = { picked.clear(); picked.addAll(shownSongs.map { it.id }) },
                onClear = { picked.clear(); selecting = false }, onRemove = null,
                // A tab page: clear of the dock and the mini player.
                modifier = Modifier.padding(bottom = 168.dp + navBarBottom()),
            )
        }
    }
}

/** A-Z strip: tap or drag to jump; a bubble shows the letter under the finger. */
@Composable
private fun FastScroller(letters: List<Char>, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = P.colors
    val haptics = LocalHapticFeedback.current
    var active by remember { mutableStateOf(-1) }
    var heightPx by remember { mutableStateOf(1) }
    fun pick(y: Float) {
        val i = ((y / heightPx) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        if (i != active) {
            active = i
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPick(i)
        }
    }
    Box(modifier) {
        Column(
            Modifier
                .width(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (active >= 0) c.card.copy(alpha = 0.9f) else Color.Transparent)
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { pick(it.y) },
                        onDragEnd = { active = -1 },
                        onDragCancel = { active = -1 },
                    ) { change, _ -> change.consume(); pick(change.position.y) }
                }
                .pointerInput(letters) { detectTapGestures(onPress = { pick(it.y); tryAwaitRelease(); active = -1 }) }
                .semantics { contentDescription = "Jump to letter" }
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEachIndexed { i, l ->
                val on = i == active
                val letterColor by animateColorAsState(if (on) c.accent else c.muted, tween(120), label = "letterColor")
                val letterScale by animateFloatAsState(if (on) 1.45f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "letterScale")
                Text(
                    "$l", Modifier.graphicsLayer { scaleX = letterScale; scaleY = letterScale },
                    style = T.small.copy(fontSize = 11.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, lineHeight = 14.sp),
                    color = letterColor,
                )
            }
        }
        AnimatedVisibility(
            active >= 0,
            modifier = Modifier.align(Alignment.CenterStart).offset { IntOffset(-90.dp.roundToPx(), 0) },
            enter = scaleIn(tween(120)) + fadeIn(), exit = scaleOut(tween(120)) + fadeOut(),
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Text("${letters.getOrElse(active.coerceAtLeast(0)) { ' ' }}", style = T.big.copy(fontSize = 30.sp), color = c.onAccent)
            }
        }
    }
}

/** One shortcut tile at the top of Library: an icon, the name, and a count under it. */
private data class LibraryTileData(val icon: ImageVector, val label: String, val count: String, val go: () -> Unit)

/**
 * The shortcuts at the top of Library: two across, wide enough that names never cut off. Only what
 * the tabs below don't already cover (Artists, Albums and Genres are tabs; liked online artists
 * and albums are the Online side of those pages), Music folders (choose and add folders), and an
 * empty Downloads or Recently played is left out instead of showing "0".
 */
@Composable
private fun LibrarySections(
    vm: MainViewModel,
    onOpenCollection: (String) -> Unit,
    onPlaylists: () -> Unit,
    onDownloads: () -> Unit,
    onFolders: () -> Unit,
) {
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (folders.isEmpty()) vm.loadFolders() }
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val downloads by vm.onlineUi.downloadedIds.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val recent = mixes.firstOrNull { it.key == "lastplayed" }?.songs?.size ?: 0
    fun shown(card: LibraryCard) = LibraryCards.isShown(settings.hiddenLibraryCards, card)
    val tiles = listOfNotNull(
        if (shown(LibraryCard.FAVOURITES)) LibraryTileData(Ic.HeartFilled, "Liked Songs", countLabel(favs.size, "song")) { onOpenCollection("favourites") } else null,
        if (shown(LibraryCard.PLAYLISTS)) LibraryTileData(Ic.Queue, "Playlists", countLabel(playlists.size, "playlist"), onPlaylists) else null,
        if (vm.onlineName != null && downloads.isNotEmpty() && shown(LibraryCard.DOWNLOADS)) LibraryTileData(Ic.DownArrow, "Downloads", countLabel(downloads.size, "song"), onDownloads) else null,
        if (recent > 0 && shown(LibraryCard.RECENT)) LibraryTileData(Ic.Clock, "Recently played", countLabel(recent, "song")) { onOpenCollection("lastplayed") } else null,
        if (shown(LibraryCard.FOLDERS)) LibraryTileData(
            Ic.Folder, "Music folders",
            countLabel(folders.count { it.key !in settings.excludedFolders }, "folder"), onFolders,
        ) else null,
    )
    if (tiles.isEmpty()) return
    val c = P.colors
    // Midnight: a plain list on black (thin icon, name, count on the right, hairlines between).
    if (P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT) {
        Column(Modifier.padding(top = 10.dp)) {
            tiles.forEachIndexed { i, t ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), thickness = 0.5.dp, color = c.line)
                Row(
                    Modifier.fillMaxWidth().cardClick("Open ${t.label}", onClick = t.go).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    IconBadge(t.icon)
                    Text(t.label, Modifier.weight(1f), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.count, style = T.num, color = c.muted, maxLines = 1)
                }
            }
        }
        return
    }
    val templated = P.style.template != com.skarif.kairos.data.AppTemplate.KAIROS
    @Composable
    fun Tile(i: Int, t: LibraryTileData, modifier: Modifier) {
        Row(
            modifier.staggerIn(i, offsetY = 14.dp, startScale = 0.94f)
                .cardClick("Open ${t.label}", onClick = t.go)
                .cardSurface(Radius.medium).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (templated) IconBadge(t.icon)
            else Box(Modifier.size(44.dp).clip(Shapes.small).background(c.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(t.icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(t.label, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.count, style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted, maxLines = 1)
            }
        }
    }
    if (tiles.size > 4) {
        // Two rows always; past four tiles the rest wait to the right, and a peek of the next says so.
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            val width = (maxWidth - 36.dp - 10.dp) / 2 - 12.dp
            val pages = tiles.withIndex().toList().chunked(4)
            Column(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf(pages.flatMap { it.take(2) }, pages.flatMap { it.drop(2) }).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (i, t) -> Tile(i, t, Modifier.width(width)) }
                    }
                }
            }
        }
        return
    }
    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { colIndex, t -> Tile(rowIndex * 2 + colIndex, t, Modifier.weight(1f)) }
                // An odd last tile keeps half the width instead of stretching across.
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
