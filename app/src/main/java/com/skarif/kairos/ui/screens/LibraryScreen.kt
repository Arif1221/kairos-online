package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.components.DoodleTitle
import androidx.compose.runtime.mutableStateListOf
import androidx.activity.compose.BackHandler
import androidx.compose.material3.HorizontalDivider
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.data.SongSort
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.TabHeader
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.ScanState
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.listPanel
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.theme.mixedHeadline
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
    onRadio: () -> Unit = {},
    onPodcasts: () -> Unit = {},
    onOpenArtists: () -> Unit = {},
    onOpenAlbums: () -> Unit = {},
) {
    val c = P.colors
    val menu = LocalCollectionMenu.current
    val songs by vm.sortedSongs.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Album and genre tiles per row (Settings > Library). Songs and artists stay one per row.
    val cols = settings.look.libraryColumns
    val scan by vm.scan.collectAsStateWithLifecycle()
    // No fade-in for the rows: it replayed every time the app was reopened (Android often closes it in the
    // background, so each reopen is a fresh start) and looked like the whole page reloading.
    val motion = SeekMotion.STILL
    // The "no songs" card waits for the database to answer, so it never flashes up before the list.
    val settled by vm.libraryEmpty.collectAsStateWithLifecycle()
    // Collected once here, not once per row.
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val sortKeys by vm.sortKeys.collectAsStateWithLifecycle()
    // No tab row any more: the Library lists songs; albums and artists have their own pages.
    val tab = LibTab.SONGS
    val stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    val lime = P.style.template == com.skarif.kairos.data.AppTemplate.LIME
    var limeMenu by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val fmt = remember { NumberFormat.getIntegerInstance() }

    var filter by rememberSaveable { mutableStateOf("") }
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
    // A colour dot keeps only songs with that cover colour, on top of the search and the sort order.
    var colour by rememberSaveable { mutableStateOf<CoverColour?>(null) }
    val colourHits by produceState<Set<Long>?>(null, colour, allSongs) { value = colour?.let { vm.songsWithCover(it, allSongs) } }
    val inColour = colourHits.takeIf { colour != null }
    val shownSongs = remember(allSongs, h, inColour) {
        if (h == null && inColour == null) allSongs
        else allSongs.filter { (h == null || it.id in h.songs) && (inColour == null || it.id in inColour) }
    }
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

    val strip = letters.size > 3 && shownSongs.size > 40
    // The panel under the songs lines up with the cards above it (its own 8 dp and these make 18).
    val panelEdge = if (com.skarif.kairos.ui.components.frostFill() != null) 10.dp else 0.dp

    // Selecting several songs (Select songs in a song's menu), by id.
    val picked = remember { mutableStateListOf<Long>() }
    var selecting by remember { mutableStateOf(false) }
    LaunchedEffect(tab) { if (tab != LibTab.SONGS) { picked.clear(); selecting = false } }
    BackHandler(selecting) { picked.clear(); selecting = false }
    actionsFor?.let { s ->
        SongActionsDialog(vm, s, onOpenAlbum, onSelect = { picked.clear(); picked.add(s.id); selecting = true }) { actionsFor = null }
    }
    if (limeMenu) ActionSheet(
        title = "My Music", subtitle = countLabel(allSongs.size, "song"),
        quick = listOf(
            SheetAction("Search", Ic.Search) { searchOpen = true },
            SheetAction("Sort", Ic.Sort, onClick = onSort),
        ),
        groups = listOf(listOf(
            SheetAction("New playlist", Ic.Plus) { creating = true },
            SheetAction("Music folders", Ic.Folder, onClick = onFolders),
        )),
        onDismiss = { limeMenu = false },
    )
    if (creating) {
        var name by remember { mutableStateOf("") }
        KairosDialog(
            onDismissRequest = { creating = false },
            containerColor = c.sheet,
            title = { Text("New playlist", style = T.h2, color = c.text) },
            text = {
                OutlinedTextField(
                    name, { name = it }, singleLine = true, textStyle = T.body.copy(color = c.text),
                    modifier = Modifier.fillMaxWidth(), shape = Shapes.item, colors = fieldColors(),
                    placeholder = { Text("Playlist name", style = T.body, color = c.muted) },
                )
            },
            confirmButton = { Pill("Create", { if (name.isNotBlank()) { vm.createPlaylist(name.trim(), emptyList()); creating = false } }, accent = true) },
            dismissButton = { Pill("Cancel", { creating = false }) },
        )
    }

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
            if (stage) item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                // Stage: LIBRARY in huge condensed capitals with glass Search and Sort beside it, like its reference.
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Buttons at the top of the row, so they sit where every other Stage page has them.
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LIBRARY", Modifier.weight(1f).semantics { heading() }, style = T.big.copy(fontSize = 92.sp, lineHeight = 84.sp), color = c.text, maxLines = 1)
                        CircleButton(Ic.Search, if (searchOpen) "Close search" else "Search your library", { searchOpen = !searchOpen; if (!searchOpen) filter = "" })
                        CircleButton(Ic.Sort, "Sort", onSort)
                    }
                    if (searchOpen || filter.isNotBlank()) SearchField(filter, { filter = it }, "Search your library", Modifier.fillMaxWidth(), height = 48.dp)
                }
            } else if (lime) item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Column {
                    TabHeader(
                        "My Music",
                        left = { chipCol -> CircleButton(Ic.Menu, "Menu", onMenu, container = chipCol, content = c.text) },
                        right = { chipCol -> CircleButton(Ic.More, "Search, sort and more", { limeMenu = true }, container = chipCol, content = c.text) },
                        pull = { 0f },
                    ) {
                        if (searchOpen || filter.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SearchField(filter, { filter = it }, "Search your music", Modifier.weight(1f), height = 48.dp)
                            CircleButton(Ic.Close, "Close search", { searchOpen = false; filter = "" }, size = 48.dp)
                        }
                    }
                    LimeLibraryChips(vm, onOpenCollection, onPlaylists, onDownloads, onOpenAlbums, onOpenArtists, onRadio, onPodcasts)
                }
            } else item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                TabHeader(
                    "Your library",
                    // Menu on the left, like every other tab (Settings is in the menu).
                    left = { chipCol -> CircleButton(Ic.Menu, "Menu", onMenu, container = chipCol, content = c.text) },
                    right = { chipCol ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircleButton(Ic.Folder, "Music folders", onFolders, container = chipCol, content = c.text)
                            CircleButton(Ic.Plus, "New playlist", { creating = true }, container = chipCol, content = c.text)
                        }
                    },
                    pull = { 0f },
                    center = {},
                ) { chipCol ->
                    val playlistCount = vm.playlists.collectAsStateWithLifecycle().value.size
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        DoodleTitle(mixedHeadline("Your " to false, "library" to true), Modifier.semantics { heading() })
                        Text(countLabel(allSongs.size, "song") + if (playlistCount > 0) " · ${countLabel(playlistCount, "playlist")}" else "", style = T.body, color = c.muted)
                    }
                    // The search bar stays visible now, with the sort control beside it.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchField(filter, { filter = it }, "Search your library", Modifier.weight(1f), container = chipCol, height = 48.dp)
                        CircleButton(Ic.Sort, "Sort", onSort, container = chipCol, content = c.text)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "actions") {
                // A grid item lays its children out in a Box: without this Column the tiles and the
                // Shuffle row were drawn on top of each other.
                Column {
                // The reference layout: grouped tile sections, then Recently played. Inside this
                // item so the A-Z scroller's item count (HEADER_ITEMS) stays the same.
                if (!lime) LibrarySections(vm, onOpenCollection, onPlaylists, onDownloads, onRadio, onPodcasts, motion)
                if (lime) {
                    if (filter.isBlank()) LimeLibraryLists(vm, onOpenCollection, onDownloads, onOpenNowPlaying)
                    if (hasLocal) Text("Songs", Modifier.padding(start = 18.dp, top = 22.dp, bottom = 6.dp).semantics { heading() }, style = T.h2, color = c.text)
                } else if (stage) {
                    // Stage: the kinds as chips (Songs is this page), then the count and a white Shuffle pill.
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Songs", {}, selected = true, small = true)
                        Pill("Albums", onOpenAlbums, small = true)
                        Pill("Artists", onOpenArtists, small = true)
                        Pill("Playlists", onPlaylists, small = true)
                    }
                    if (hasLocal) Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${fmt.format(count)} ${noun.uppercase()}", Modifier.weight(1f), style = T.h2.copy(fontSize = 34.sp, lineHeight = 34.sp), color = c.text)
                        Pill("Shuffle", { vm.shuffleAll(shownSongs); onOpenNowPlaying() }, accent = true, small = true, icon = Ic.Shuffle)
                    }
                } else if (hasLocal) ActionRow(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)) {
                    Pill("Shuffle", { vm.shuffleAll(shownSongs); onOpenNowPlaying() }, accent = true, icon = Ic.Shuffle)
                    // Each dot shows only the songs whose cover is mostly that colour; tapping it again shows all.
                    CoverColour.entries.forEach { col ->
                        val on = col == colour
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .then(if (on) Modifier.border(2.dp, c.text, CircleShape) else Modifier)
                                .semantics { contentDescription = "${col.label} covers"; selected = on }
                                .cardClick(if (on) "Show all songs" else "Show only ${col.label.lowercase()} covers") { colour = if (on) null else col },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(if (on) 26.dp else 28.dp).clip(CircleShape).background(Color(col.swatch)).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape))
                        }
                    }
                }
                colour?.let { col ->
                    if (hasLocal) Text(
                        if (inColour == null) "Looking for ${col.label.lowercase()} covers…"
                        else "${col.label} covers: ${countLabel(shownSongs.size, "song")}. Tap the colour again to show all.",
                        Modifier.padding(horizontal = 18.dp, vertical = 4.dp), style = T.small, color = c.muted,
                    )
                }
                }
            }
            when (tab) {
                LibTab.SONGS -> {
                    if (shownSongs.isEmpty() && filter.isNotBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyState(Ic.Search, "Nothing matches \"$filter\"", "Try fewer words. Accents and capitals don't matter.")
                        }
                    } else if (shownSongs.isEmpty() && hasLocal) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyState(Ic.Disc, "No ${colour?.label.orEmpty().lowercase()} covers", "Try another colour, or tap it again to show all songs.")
                        }
                    } else if (shownSongs.isEmpty() && settled) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            OnTop { Column(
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
                            } }
                        }
                    }
                    runs.forEach { run ->
                        if (run.letter != null) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "h${run.start}", contentType = "letter") {
                                Text(
                                    "${run.letter}", Modifier.animateItem().padding(start = 18.dp, top = 14.dp, bottom = 4.dp),
                                    style = T.title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = if (com.skarif.kairos.ui.components.frostFill() != null || onNightPage()) c.text else c.accent,
                                )
                            }
                        }
                        itemsIndexed(run.songs, key = { _, s -> s.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }, contentType = { _, _ -> "song" }) { i, s ->
                            // Rows glide into place when the filter or sort changes, instead of jumping.
                            OnTop { Box(Modifier.animateItem().staggerIn(run.start + i, offsetY = 10.dp, motion = motion).padding(start = panelEdge, end = if (strip) 22.dp else panelEdge).listPanel(i == 0, i == run.songs.lastIndex)) {
                                val toggle = { if (s.id in picked) picked.remove(s.id) else picked.add(s.id); if (picked.isEmpty()) selecting = false }
                                SongRow(
                                    s, playing = s.id == nowSongId, vm, favourite = s.id in favs,
                                    onLongClick = { if (selecting) toggle() else actionsFor = s },
                                    selected = if (selecting) s.id in picked else null,
                                ) {
                                    if (selecting) toggle() else {
                                        vm.play(shownSongs, run.start + i, "Your library")
                                        onOpenNowPlaying()
                                    }
                                }
                            } }
                        }
                    }
                }
                LibTab.ALBUMS -> {
                    itemsIndexed(albums, key = { _, g -> "al" + g.id }, contentType = { _, _ -> "album" }) { i, g ->
                        Box(Modifier.animateItem().staggerIn(i / cols, offsetY = 16.dp, startScale = 0.94f, motion = motion).gridGutter(i, cols)) {
                            CoverTile(vm, g.songs.first(), key = "album:${g.id}", kicker = g.artist, title = g.title) { onOpenCollection("album:${g.id}") }
                        }
                    }
                }
                LibTab.ARTISTS -> {
                    itemsIndexed(artists, key = { _, it -> "ar" + it.name.lowercase() }, span = { _, _ -> GridItemSpan(maxLineSpan) }, contentType = { _, _ -> "artist" }) { ai, a ->
                        val name = a.name
                        val list = a.songs
                        Row(
                            Modifier.animateItem().staggerIn(ai, offsetY = 10.dp, motion = motion).fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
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
                        Box(Modifier.animateItem().staggerIn(i / cols, offsetY = 16.dp, startScale = 0.94f, motion = motion).gridGutter(i, cols)) {
                            CoverTile(vm, g.songs.first(), key = "genre:${g.name}", kicker = countLabel(g.songs.size, "song"), title = g.name) {
                                onOpenCollection("genre:${g.name}")
                            }
                        }
                    }
                }
            }
        }

        // Compact bar once the sections and tabs have scrolled away: count, sort, and back to top.
        // The same frosted bar as the other pages, with buttons in it.
        CompactTitleBar("Library", { collapsed }, onTop = { scope.launch { grid.animateScrollToItem(0) } }, content = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Library", style = T.title, color = c.text)
                    Text("${fmt.format(count)} $noun", style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted)
                }
                // What you reach for while scrolling a long list, without going back to the top first.
                CircleButton(Ic.Search, "Search ${tab.label.lowercase()}", { scope.launch { grid.animateScrollToItem(0) } }, size = 40.dp, container = c.chip, content = c.text)
                if (hasLocal) CircleButton(Ic.Shuffle, "Shuffle ${tab.label.lowercase()}", { vm.shuffleAll(shownSongs); onOpenNowPlaying() }, size = 40.dp, container = c.chip, content = c.text)
                if (tab == LibTab.SONGS) CircleButton(Ic.Sort, "Sort songs", onSort, size = 40.dp, container = c.chip, content = c.text)
                CircleButton(Ic.Up, "Back to top", { scope.launch { grid.animateScrollToItem(0) } }, size = 40.dp, container = c.ink, content = c.inkFg)
            }
        })

        // The A-Z strip appears once the tile sections and the Songs / Albums tabs have scrolled away, so it
        // never sits on top of them (it used to cover the header count and the tab bar).
        val listInView by remember { derivedStateOf { grid.firstVisibleItemIndex >= HEADER_ITEMS } }
        if (tab == LibTab.SONGS && strip) {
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
        // Lime: the small floating pill of its reference, over the list: next song, and shuffle everything.
        // With no music on the phone it shuffles what your lists hold.
        val mixes by vm.mixes.collectAsStateWithLifecycle()
        val pool = remember(lime, shownSongs, mixes) { if (!lime) emptyList() else shownSongs.ifEmpty { mixes.flatMap { it.songs }.distinctBy { it.id } } }
        if (lime && !selecting && pool.isNotEmpty()) LimeQuickPill(
            onNext = if (nowSongId != null) vm::next else null,
            onShuffle = { vm.shuffleAll(pool); onOpenNowPlaying() },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (if (nowSongId != null) 180.dp else 98.dp) + navBarBottom()),
        )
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
private data class LibraryTileData(val icon: ImageVector, val label: String, val count: String, val art: SongEntity? = null, val go: () -> Unit)

/**
 * The shortcuts at the top of Library: two across, wide enough that names never cut off. Only what
 * the tabs below don't already cover: the online side (Downloads, liked albums and artists) as
 * tiles. Music folders is the folder button in the header. Empty online tiles are left out.
 */
@Composable
private fun LibrarySections(
    vm: MainViewModel,
    onOpenCollection: (String) -> Unit,
    onPlaylists: () -> Unit,
    onDownloads: () -> Unit,
    onRadio: () -> Unit,
    onPodcasts: () -> Unit,
    motion: SeekMotion,
) {
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val downloads by vm.onlineUi.downloadedIds.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val recentSongs = mixes.firstOrNull { it.key == "lastplayed" }?.songs.orEmpty()
    val recent = recentSongs.size
    val downloadSongs by vm.onlineUi.downloads.collectAsStateWithLifecycle()
    val likedArtists by vm.onlineUi.likedArtists.collectAsStateWithLifecycle()
    val likedAlbums by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
    val stations by vm.myStations.collectAsStateWithLifecycle()
    val episodes by vm.continueEpisodes.collectAsStateWithLifecycle()
    val online = vm.onlineName != null && !settings.offlineMode
    // A cover from each list fades in at the tile's right edge, like the reference.
    val favArt = remember(favs) { vm.collection("favourites")?.songs?.firstOrNull() }
    fun shown(card: LibraryCard) = LibraryCards.isShown(settings.hiddenLibraryCards, card)
    val tiles = listOfNotNull(
        if (shown(LibraryCard.FAVOURITES)) LibraryTileData(Ic.HeartFilled, "Favourites", countLabel(favs.size, "song"), favArt) { onOpenCollection("favourites") } else null,
        if (shown(LibraryCard.PLAYLISTS)) LibraryTileData(Ic.Queue, "Playlists", countLabel(playlists.size, "playlist"), playlists.firstNotNullOfOrNull { it.songs.firstOrNull() }, onPlaylists) else null,
        if (vm.onlineName != null && downloads.isNotEmpty() && shown(LibraryCard.DOWNLOADS)) LibraryTileData(Ic.DownArrow, "Downloads", countLabel(downloads.size, "song"), downloadSongs.firstOrNull(), onDownloads) else null,
        // Stations and episodes have their own tiles, apart from the songs in Favourites and Recently played.
        if (vm.onlineName != null && stations.isNotEmpty()) LibraryTileData(Ic.Radio, "Your stations", countLabel(stations.size, "station"), stations.first(), onRadio) else null,
        if (vm.onlineName != null && episodes.isNotEmpty()) LibraryTileData(Ic.Mic, "Podcasts", "${countLabel(episodes.size, "episode")} to finish", episodes.first(), onPodcasts) else null,
        if (online && likedAlbums.isNotEmpty()) LibraryTileData(Ic.Disc, "Liked albums", countLabel(likedAlbums.size, "album or playlist", "albums and playlists")) { onOpenCollection("online:albums") } else null,
        if (online && likedArtists.isNotEmpty()) LibraryTileData(Ic.Person, "Liked artists", countLabel(likedArtists.size, "artist")) { onOpenCollection("online:artists") } else null,
        if (recent > 0 && shown(LibraryCard.RECENT)) LibraryTileData(Ic.Clock, "Recently played", countLabel(recent, "song"), recentSongs.firstOrNull()) { onOpenCollection("lastplayed") } else null,
    )
    if (tiles.isEmpty()) return
    val c = P.colors
    // Midnight: a plain list on black (thin icon, name, count on the right, hairlines between).
    val monoList = P.style.template == com.skarif.kairos.data.AppTemplate.MONO
    if (P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT || monoList) {
        Column(
            if (monoList) Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp).clip(Shapes.small).background(c.card).padding(vertical = 4.dp)
            else Modifier.padding(top = 10.dp),
        ) {
            tiles.forEachIndexed { i, t ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp, end = 18.dp), thickness = 0.5.dp, color = c.line)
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
        // Stage: a plain dark tile with a thin edge, the icon on top, the name in condensed capitals and the count.
        if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) {
            Column(
                modifier.staggerIn(i, offsetY = 14.dp, startScale = 0.94f, motion = motion).height(96.dp).clip(Shapes.small)
                    .background(c.card).border(1.dp, c.text.copy(alpha = 0.06f), Shapes.small)
                    .cardClick("Open ${t.label}", onClick = t.go).padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(t.icon, null, tint = c.text, modifier = Modifier.size(22.dp))
                Column {
                    Text(t.label.uppercase(), style = T.kicker.copy(fontSize = 21.sp, lineHeight = 21.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.count, style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted, maxLines = 1)
                }
            }
            return
        }
        OnTop { Box(
            modifier.staggerIn(i, offsetY = 14.dp, startScale = 0.94f, motion = motion)
                .cardClick("Open ${t.label}", onClick = t.go)
                .cardSurface(Radius.medium).height(88.dp),
        ) {
            // The list's cover on the right, fading into the card under the words.
            if (t.art != null) {
                // Faded by its own alpha, so it melts into the card's glass whatever colour that is.
                SongArt(
                    vm, t.art, 120.dp,
                    Modifier.align(Alignment.CenterEnd)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = 0.85f }
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.horizontalGradient(0.1f to Color.Transparent, 0.5f to Color.Black.copy(alpha = 0.18f), 0.75f to Color.Black.copy(alpha = 0.6f), 1f to Color.Black), blendMode = BlendMode.DstIn)
                        },
                    corner = 0.dp,
                )
            }
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (templated) IconBadge(t.icon) else Icon(t.icon, null, tint = c.accent, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(4.dp))
                Text(t.label, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.count, style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted, maxLines = 1)
            }
        } }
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
                // An odd last tile fills its row, so there is no hole beside it.
            }
        }
    }
}
