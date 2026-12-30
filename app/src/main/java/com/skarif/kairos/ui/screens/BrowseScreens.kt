package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.pane
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.theme.onTop
import com.skarif.kairos.ui.components.Tip
import com.skarif.kairos.ui.components.DoodleTitle
import androidx.compose.animation.core.animateDpAsState
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.components.depth
import com.skarif.kairos.ui.components.CollectionHeroSkeleton
import com.skarif.kairos.data.PlaylistsOrder
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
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
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.GroupLabel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.listPanel
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PillGroup
import com.skarif.kairos.ui.components.PlayActionsRow
import com.skarif.kairos.ui.components.ListDivider
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.BarButton
import com.skarif.kairos.ui.components.CoverTop
import com.skarif.kairos.ui.components.HERO_PAST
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
import com.skarif.kairos.data.splitGenres
import com.skarif.kairos.data.genreKey
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.data.AlbumGroup
import com.skarif.kairos.ui.components.CollectionHero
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
import androidx.compose.ui.platform.LocalDensity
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

@Composable
fun SearchField(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    container: Color = P.colors.card, height: Dp = 60.dp,
    /** Runs when the keyboard's search key is pressed (after the keyboard is put away). */
    onSubmit: () -> Unit = {},
    icon: ImageVector = Ic.Search,
    /** Lets the page start typing here from elsewhere (the small title bar's Search button). */
    focusRequester: FocusRequester? = null,
) {
    if (onNightPage()) { val white = container.onTop(); OnTop { SearchField(value, onChange, placeholder, modifier, white, height, onSubmit, icon, focusRequester) }; return }
    val c = P.colors
    val focus = focusRequester ?: remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // Mono: small corners, like its buttons.
    val square = P.style.template == com.skarif.kairos.data.AppTemplate.MONO
    val shape = if (square) RoundedCornerShape(8.dp) else RoundedCornerShape(height / 2)
    val midnight = P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT
    Row(
        modifier.fillMaxWidth().height(height).depth(shape, 8.dp).clip(shape).then(if (container == c.card) Modifier.pane(com.skarif.kairos.ui.components.frostedWhite(container)) else Modifier.background(if (container == c.chip) com.skarif.kairos.ui.components.frostedWhite(container) else container))
            .border(c.hairlineWidth, c.hairlineSoft, shape)
            // Tapping anywhere on the pill (not just the text) starts typing.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focus.requestFocus() }
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = T.bodyLarge, color = c.muted)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().withFocusRequester(focus).semantics { contentDescription = placeholder },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); onSubmit() }), textStyle = T.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.accent),
            )
        }
        if (value.isNotEmpty()) CircleButton(Ic.Close, "Clear", { onChange("") }, size = height - 16.dp, container = c.tint)
        else Box(Modifier.size(height - 16.dp).clip(if (square) RoundedCornerShape(5.dp) else CircleShape).background(if (midnight) c.ink else c.accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (midnight) c.inkFg else c.onAccent, modifier = Modifier.size(20.dp))
        }
    }
}

private fun Modifier.withFocusRequester(r: FocusRequester): Modifier =
    this.then(Modifier.focusRequester(r))

/** Search's first pill, before Albums (0) and the rest: recent searches and moods. */
private const val BROWSE = -1

/**
 * Search. Typing shows matching artists, albums, genres and songs together; with nothing typed,
 * browse albums, artists or genres as cover tiles.
 */
@Composable
fun SearchScreen(vm: MainViewModel, onMenu: () -> Unit, onOpenCollection: (String) -> Unit, onOpenNowPlaying: () -> Unit) {
    val menu = LocalCollectionMenu.current
    val c = P.colors
    val q by vm.query.collectAsStateWithLifecycle()
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val hits by vm.searchHits.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    val albumGroups by vm.albums.collectAsStateWithLifecycle()
    val albums = remember(albumGroups) { albumGroups.sortedByDescending { it.songs.size } }
    val artistList by vm.artists.collectAsStateWithLifecycle()
    val artists = remember(artistList) { artistList.sortedByDescending { it.songs.size } }
    val genres by vm.genres.collectAsStateWithLifecycle()
    val playlistList by vm.playlists.collectAsStateWithLifecycle()
    val recentSearched by vm.onlineUi.recentSearched.collectAsStateWithLifecycle()
    // Online flavor: search YouTube Music or your library.
    val onlineName = vm.onlineName
    // Offline mode has no Browse pill.
    var tab by rememberSaveable(onlineName != null) { mutableStateOf(if (onlineName != null) BROWSE else 0) }
    val searchOnline by vm.onlineUi.searchOnline.collectAsStateWithLifecycle()
    val onlineResults by vm.onlineUi.results.collectAsStateWithLifecycle()
    val suggestions by vm.onlineUi.suggestions.collectAsStateWithLifecycle()
    val onlineKind by vm.onlineUi.kind.collectAsStateWithLifecycle()
    val onlineNav = LocalOnlineNav.current
    // Online build: the app-wide Offline / Online switch picks the side, like the artist and album
    // pages: Online searches the streaming service only, Offline this phone only. Never mixed.
    val view = rememberSourceView(vm)
    LaunchedEffect(view.online, onlineName) { if (onlineName != null) vm.onlineUi.setSearchOnline(view.online) }
    val showOnline = view.online && q.isNotEmpty()
    // Offline side: All, Songs, Artists, Albums or Genres.
    var localType by rememberSaveable { mutableStateOf(LocalType.ALL) }

    actionsFor?.let { s -> SongActionsDialog(vm, s, { onOpenCollection("album:$it") }) { actionsFor = null } }

    val searchGrid = rememberLazyGridState()
    val fieldFocus = remember { FocusRequester() }
    val barScope = rememberCoroutineScope()
    val scope = rememberCoroutineScope()
    OnTabReselected(vm, "search") { searchGrid.animateScrollToItem(0) }
    // Scrolling the results puts the keyboard away, so the list isn't half hidden while you browse.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(searchGrid.isScrollInProgress) { if (searchGrid.isScrollInProgress) focusManager.clearFocus() }

    // Everything matching on this phone: artists, albums, genres, then every song. Shared by the
    // phone-only scope and the top of the combined "All" scope.
    val localResults: LazyGridScope.(Boolean, Int) -> Unit = { showEmpty, maxSongs ->
                val nothing = results.isEmpty() && hits.artists.isEmpty() && hits.albums.isEmpty() && hits.genres.isEmpty()
                if (nothing && showEmpty) {
                    item(span = { GridItemSpan(2) }) {
                        EmptyState(Ic.Search, "No results for \"$q\"", "Check the spelling, or try an artist, album or genre instead.")
                    }
                }
                val t = localType
                if (hits.artists.isNotEmpty() && (t == LocalType.ALL || t == LocalType.ARTISTS)) {
                    item(span = { GridItemSpan(2) }, key = "h-artists") { SearchSection("Artists", hits.artists.size) }
                    item(span = { GridItemSpan(2) }, key = "artists") {
                        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            itemsIndexed(hits.artists, key = { _, it -> "sa" + it.name.lowercase() }, contentType = { _, _ -> "artist" }) { ai, a ->
                                Column(
                                    Modifier.staggerIn(ai, offsetY = 0.dp, offsetX = 24.dp).width(92.dp).cardClick("Open ${a.name}", onLongClick = { menu("artist:${a.name}") }) { onOpenCollection("artist:${a.name}") },
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SongArt(vm, a.songs.first(), 84.dp, corner = 42.dp)
                                    Text(a.name, style = T.title.copy(fontSize = 14.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(countLabel(a.songs.size, "song"), style = T.small.copy(fontSize = 11.sp), color = c.muted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                if (hits.albums.isNotEmpty() && (t == LocalType.ALL || t == LocalType.ALBUMS)) {
                    item(span = { GridItemSpan(2) }, key = "h-albums") { SearchSection("Albums", hits.albums.size) }
                    item(span = { GridItemSpan(2) }, key = "albums") {
                        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(hits.albums, key = { _, it -> "sal" + it.id }, contentType = { _, _ -> "album" }) { gi, g ->
                                Box(Modifier.staggerIn(gi, offsetY = 0.dp, offsetX = 24.dp).size(width = 160.dp, height = 214.dp)) {
                                    CoverTile(vm, g.songs.first(), key = "album:${g.id}", kicker = g.artist, title = g.title) { onOpenCollection("album:${g.id}") }
                                }
                            }
                        }
                    }
                }
                if (hits.genres.isNotEmpty() && (t == LocalType.ALL || t == LocalType.GENRES)) {
                    item(span = { GridItemSpan(2) }, key = "h-genres") { SearchSection("Genres", hits.genres.size) }
                    item(span = { GridItemSpan(2) }, key = "genres") {
                        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(hits.genres, key = { "sg" + it.name.lowercase() }, contentType = { "genre" }) { g ->
                                Pill("${g.name} · ${g.songs.size}", { onOpenCollection("genre:${g.name}") })
                            }
                        }
                    }
                }
                if (results.isNotEmpty() && (t == LocalType.ALL || t == LocalType.SONGS)) {
                    val shown = if (results.size > maxSongs) results.take(maxSongs) else results
                    item(span = { GridItemSpan(2) }, key = "h-songs") { SearchSection("Songs", results.size) }
                    gridItemsIndexed(shown, key = { _, s -> s.id }, span = { _, _ -> GridItemSpan(2) }, contentType = { _, _ -> "song" }) { i, s ->
                        OnTop { Box(Modifier.animateItem().listPanel(i == 0, i == shown.lastIndex, gap = 10.dp)) {
                        SongRow(s, s.id == nowSongId, vm, favourite = s.id in favs, onLongClick = { actionsFor = s }) {
                            // A search result stands alone: it starts its radio (the song, then similar ones),
                            // the same as an online result, instead of queueing the other matches.
                            vm.startRadio(s)
                            onOpenNowPlaying()
                        }
                        } }
                    }
                    if (shown.size < results.size) item(span = { GridItemSpan(2) }, key = "songs-more") {
                        Row(Modifier.padding(horizontal = 18.dp)) {
                            Pill("Show all ${results.size} songs", { localType = LocalType.SONGS }, icon = Ic.Music)
                        }
                    }
                }
    }

    ScreenBackground {
        LazyVerticalGrid(
            GridCells.Fixed(2),
            Modifier.fillMaxSize(),
            state = searchGrid,
            contentPadding = PaddingValues(bottom = 230.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                // Same header as Home, Library and Statistics.
                TabHeader(
                    "Search",
                    left = { chip -> CircleButton(Ic.Menu, "Menu", onMenu, container = chip, content = c.text) },
                    right = { chip ->
                        // Stage lines its buttons up on the right, so a blank keeper there read as a gap: Shuffle all fills it.
                        if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) {
                            val all by vm.sortedSongs.collectAsStateWithLifecycle()
                            if (all.isNotEmpty()) CircleButton(Ic.Shuffle, "Shuffle all songs", { vm.shuffleAll(all); onOpenNowPlaying() }, container = chip, content = c.text)
                        } else Box(Modifier.size(52.dp))
                    },
                    pull = { 0f },
                    // Once you type, the Offline / Online switch takes the title's place (like the artist pages).
                    center = if (view.available && q.isNotEmpty()) ({ SourceToggle(view.online, view.set) }) else null,
                ) { chip ->
                    // The big headline gives way to the results as soon as you type.
                    AnimatedVisibility(visible = q.isEmpty()) {
                        DoodleTitle(mixedHeadline("Explore " to false, "your music" to true), Modifier)
                    }
                    SearchField(
                        q, vm::setQuery,
                        if (onlineName != null) "Songs, artists, albums, playlists" else "Songs, artists, albums, genres",
                        container = chip, height = 52.dp, focusRequester = fieldFocus,
                    )
                    // One row of type pills for the side that is showing; it scrolls sideways, out to the screen edge.
                    AnimatedVisibility(visible = q.isNotEmpty(), modifier = Modifier.bleed(18.dp)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showOnline) PillGroup(OnlineKind.entries, onlineKind, { it.label }, { vm.onlineUi.setKind(it) })
                            else PillGroup(LocalType.entries, localType, { it.label }, { localType = it })
                        }
                    }
                    if (q.isEmpty() && onlineName != null) {
                        HintCard(
                            "search", "One search for everything",
                            listOf(
                                Tip(Ic.Search, "Online or on this phone", "Pick with the switch at the top"),
                                Tip(Ic.Radio, "Tap a song", "It plays, with similar songs after it"),
                                Tip(Ic.More, "Hold a song", "Queue it, save it or add it to a playlist"),
                            ),
                            inset = 0.dp,
                        )
                    }
                    if (q.isEmpty()) {
                        Row(Modifier.bleed(18.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillGroup(
                                // Moods and recent searches have a pill of their own, so your albums aren't at the bottom of them.
                                (if (onlineName != null) listOf(BROWSE) else emptyList()) + listOf(0, 1, 2, 3), tab,
                                { if (it == BROWSE) "Browse" else listOf("Albums", "Artists", "Genres", "Playlists")[it] }, { tab = it },
                                icon = { if (it == BROWSE) Ic.Discover else listOf(Ic.Disc, Ic.Person, Ic.Wave, Ic.Queue)[it] },
                            )
                        }
                    }
                }
            }
            if (showOnline) {
                // Online: the streaming service only (the switch says which side this is, so no group label).
                onlineSearchItems(
                    vm, onlineResults, suggestions, q, nowSongId, favs,
                    onSuggestion = { vm.setQuery(it) },
                    onSong = { actionsFor = it },
                    onOpen = { item ->
                        vm.onlineUi.rememberSearched(item)
                        when (item) {
                            is OnlineItem.Track -> { vm.startRadio(item.song); onOpenNowPlaying() }
                            is OnlineItem.Artist -> onlineNav.artist(item.id, item.name)
                            is OnlineItem.Collection -> onlineNav.collection(item.id)
                        }
                    },
                )
            } else if (q.isNotEmpty()) {
                // Offline: this phone only. All shows a few songs under the
                // artists, albums and genres; the Songs pill shows every one.
                localResults(this, true, if (localType == LocalType.ALL) 8 else Int.MAX_VALUE)
            } else {
                // (cover song, collection key, kicker, title)
                // Recently searched, then moods, then the chosen pill's tiles (the reference layout).
                if (tab == BROWSE && recentSearched.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }, key = "recent-h") {
                        SectionTitle("Recently searched", Modifier.padding(top = 6.dp), action = "Clear", onAction = { vm.onlineUi.clearSearched() })
                    }
                    item(span = { GridItemSpan(2) }, key = "recent") {
                        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(recentSearched, key = { _, it -> "rs" + it.key }, contentType = { _, _ -> "recent" }) { ri, item ->
                                Column(
                                    Modifier.staggerIn(ri, offsetY = 0.dp, offsetX = 24.dp).width(118.dp).cardClick("Open ${item.title()}") {
                                        vm.onlineUi.rememberSearched(item)
                                        when (item) {
                                            is OnlineItem.Track -> { vm.startRadio(item.song); onOpenNowPlaying() }
                                            is OnlineItem.Artist -> onlineNav.artist(item.id, item.name)
                                            is OnlineItem.Collection -> onlineNav.collection(item.id)
                                        }
                                    },
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ItemArt(vm, item, 118.dp, corner = 18.dp)
                                    Text(item.title(), style = T.title.copy(fontSize = 15.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.subtitle(), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                if (tab == BROWSE) {
                    item(span = { GridItemSpan(2) }, key = "mood-h") { SectionTitle("Browse by mood", Modifier.padding(top = 6.dp)) }
                    gridItemsIndexed(SEARCH_MOODS, key = { _, m -> "mood" + m.label }, contentType = { _, _ -> "mood" }) { mi, m ->
                        Box(Modifier.staggerIn(mi / 2, offsetY = 16.dp, startScale = 0.94f).gridGutter(mi)) {
                            MoodCard(m) {
                                scope.launch {
                                    val list = runCatching { vm.onlineUi.searchSongs("${m.words} songs") }.getOrDefault(emptyList())
                                    if (list.isNotEmpty()) { vm.play(list, 0, m.label); onOpenNowPlaying() }
                                }
                            }
                        }
                    }
                }
                val list = when (tab) {
                    BROWSE -> emptyList()
                    0 -> albums.map { Quad(it.songs.first(), "album:${it.id}", it.artist, it.title) }
                    1 -> artists.map { Quad(it.songs.first(), "artist:${it.name}", countLabel(it.songs.size, "song"), it.name) }
                    2 -> genres.map { Quad(it.songs.first(), "genre:${it.name}", countLabel(it.songs.size, "song"), it.name) }
                    else -> playlistList.mapNotNull { p -> p.songs.firstOrNull()?.let { Quad(it, "playlist:${p.id}", countLabel(p.songs.size, "song"), p.name) } }
                }
                if (list.isNotEmpty()) item(span = { GridItemSpan(2) }, key = "tiles-h") {
                    SectionTitle("Your " + listOf("albums", "artists", "genres", "playlists")[tab], Modifier.padding(top = 6.dp), count = list.size)
                }
                if (list.isEmpty() && tab == 2) {
                    item(span = { GridItemSpan(2) }) {
                        EmptyState(Ic.Wave, "No genres yet", "Your songs don't carry genre tags. Albums and artists still work.")
                    }
                }
                gridItemsIndexed(list, key = { _, t -> t.key }, contentType = { _, _ -> "tile" }) { i, t ->
                    // Same edge spacing as the Library's album grid.
                    Box(Modifier.animateItem().staggerIn(i / 2, offsetY = 16.dp, startScale = 0.94f).gridGutter(i)) {
                        CoverTile(vm, t.song, key = t.key, kicker = t.kicker, title = t.title) { onOpenCollection(t.key) }
                    }
                }
            }
        }
        val gonePx = with(androidx.compose.ui.platform.LocalDensity.current) { 100.dp.toPx() }
        val pastTop by remember { derivedStateOf { searchGrid.firstVisibleItemIndex > 0 || searchGrid.firstVisibleItemScrollOffset > gonePx } }
        CompactTitleBar(
            "Search", { pastTop },
            left = { BarButton(Ic.Menu, "Menu", onMenu) },
            // Back up to the search box, ready to type.
            right = { BarButton(Ic.Search, "Search", { barScope.launch { searchGrid.animateScrollToItem(0); runCatching { fieldFocus.requestFocus() } } }) },
        ) { barScope.launch { searchGrid.animateScrollToItem(0) } }
    }
}

@Composable
private fun SearchSection(title: String, count: Int? = null) {
    SectionTitle(title, Modifier.padding(top = 8.dp), count = count)
}

/** Cover card that grows into the album/artist page when tapped. */
@Composable
fun CoverTile(vm: MainViewModel, song: SongEntity, key: String, kicker: String, title: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    // Long-press: the shared menu for this album, genre or mix (see LocalCollectionMenu).
    val menu = LocalCollectionMenu.current
    CoverTileFrame(key, kicker, title, onLongClick = onLongClick ?: { menu(key) }, onClick = onClick) {
        val img = rememberCover(vm, song)
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** [CoverTile] for an album or playlist from the streaming side (art from a URL). */
@Composable
fun RemoteCoverTile(vm: MainViewModel, art: String?, key: String, kicker: String, title: String, onLongClick: (() -> Unit)?, onClick: () -> Unit) {
    CoverTileFrame(key, kicker, title, onLongClick, onClick) { RemoteFill(vm, art, Modifier.fillMaxSize()) }
}

/** A big cover with the kicker and title over its lower part: album grids, artist albums, liked albums. */
@Composable
private fun CoverTileFrame(key: String, kicker: String, title: String, onLongClick: (() -> Unit)?, onClick: () -> Unit, art: @Composable BoxScope.() -> Unit) {
    val c = P.colors
    when (P.style.template) {
        // Lime: a rounded cover, the name and "By artist" under it.
        com.skarif.kairos.data.AppTemplate.LIME -> {
            Column(
                Modifier.fillMaxWidth().cardClick("Open $title", onLongClick = onLongClick, onClick = onClick).padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).sharedCard("col-$key", Shapes.item).clip(Shapes.item).background(c.card), content = art)
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text(title, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(kicker, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            return
        }
        // Midnight: the cover as a round disc with a faint glass ring, the name small and thin under it.
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> {
            Column(
                Modifier.fillMaxWidth().cardClick("Open $title", onLongClick = onLongClick, onClick = onClick).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth(0.86f).aspectRatio(1f).clip(CircleShape).background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape).padding(10.dp).clip(CircleShape).background(c.card),
                    content = art,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(kicker, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
            return
        }
        // Mono: a square cover with no overlay, the name in bold and the kicker in grey under it.
        com.skarif.kairos.data.AppTemplate.MONO -> {
            Column(
                Modifier.fillMaxWidth().cardClick("Open $title", onLongClick = onLongClick, onClick = onClick).padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).sharedCard("col-$key", Shapes.tiny).clip(Shapes.tiny).background(c.chip), content = art)
                Column(Modifier.padding(horizontal = 2.dp)) {
                    Text(title, style = T.rowTitle.copy(fontWeight = FontWeight.Bold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(kicker, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            return
        }
        else -> Unit
    }
    val shape = Shapes.card
    Box(
        Modifier.fillMaxWidth().height(214.dp)
            .sharedCard("col-$key", shape)
            .cardClick("Open $title", onLongClick = onLongClick, shape = shape, onClick = onClick)
            .background(c.tint),
    ) {
        art()
        Box(Modifier.fillMaxWidth().height(140.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xC4000000)))))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(kicker.uppercase(), style = T.kicker, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(title, style = T.cardTitle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PlaylistsScreen(vm: MainViewModel, onBack: () -> Unit, onNew: () -> Unit, onOpenCollection: (String) -> Unit, onImport: () -> Unit = {}) {
    val menu = LocalCollectionMenu.current
    val c = P.colors
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val art by vm.artwork.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Yours (Favourites and your playlists), Saved (liked online), Smart (mixes made for you).
    var tab by rememberSaveable { mutableStateOf(0) }
    val smart = tab == 2
    var findPlaylist by rememberSaveable { mutableStateOf("") }
    val lastPlayed by vm.lastPlayedAt.collectAsStateWithLifecycle()
    val importM3u = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) vm.importPlaylist(uri) }
    data class Tile(val key: String, val name: String, val sub: String, val songs: List<SongEntity>)
    // Smart lists that have nothing in them yet (Forgotten gems before you have any, On repeat...) are left out, as on Home.
    val smartMixes = remember(mixes) { mixes.filter { it.songs.isNotEmpty() } }
    val tiles = if (smart) smartMixes.map { Tile(it.key, it.title, countLabel(it.songs.size, "song"), it.songs) }
    else {
        // Favourites always comes first among your own playlists.
        val favs = mixes.firstOrNull { it.key == "favourites" }
        // Pinned first, then the chosen order; Find narrows by name.
        val pinned = settings.pinnedPlaylists
        val q = findPlaylist.trim()
        val ordered = when (settings.playlistsOrder) {
            PlaylistsOrder.RECENT -> playlists.sortedByDescending { it.id }
            PlaylistsOrder.OLDEST -> playlists.sortedBy { it.id }
            PlaylistsOrder.AZ -> playlists.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            PlaylistsOrder.SIZE -> playlists.sortedByDescending { it.songs.size }
            PlaylistsOrder.PLAYED -> playlists.sortedByDescending { p -> p.songs.maxOfOrNull { lastPlayed[it.id] ?: 0L } ?: 0L }
        }.sortedByDescending { it.id.toString() in pinned }.filter { q.isEmpty() || it.name.contains(q, true) }
        listOfNotNull(favs?.takeIf { q.isEmpty() }?.let { Tile("favourites", "Favourites", when (it.songs.size) { 0 -> "No songs yet"; 1 -> "1 song you love"; else -> "${it.songs.size} songs you love" }, it.songs) }) +
            ordered.map { Tile("playlist:${it.id}", it.name, countLabel(it.songs.size, "song"), it.songs) }
    }

    // Online build: every streamed song across your playlists, for one "Download all" button.
    val onlineInPlaylists = remember(playlists) { playlists.flatMap { it.songs }.filter { it.isOnline }.distinctBy { it.id } }
    val downloadedIds by vm.onlineUi.downloadedIds.collectAsStateWithLifecycle()
    val missing = onlineInPlaylists.count { it.id !in downloadedIds }
    // Your own lists: Favourites (when it exists) plus every playlist. The pill used to guess "+ 1".
    val ownCount = playlists.size + if (mixes.any { it.key == "favourites" }) 1 else 0

    // Online build: playlists and albums saved from the online source sit on this page too, under their own label.
    val savedOnline by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
    val onlineNav = LocalOnlineNav.current
    val hasSaved = vm.onlineName != null && savedOnline.isNotEmpty()
    LaunchedEffect(hasSaved) { if (!hasSaved && tab == 1) tab = 0 }
    var moreMenu by remember { mutableStateOf(false) }
    var savedMenu by remember { mutableStateOf<OnlineItem?>(null) }
    savedMenu?.let { LikedItemSheet(vm, it, onOpenNowPlaying = {}) { savedMenu = null } }
    if (moreMenu) ActionSheet(
        title = "Playlists",
        groups = listOf(listOfNotNull(
            SheetAction("Import file", Ic.Down, subtitle = "An .m3u of songs on this phone") {
                importM3u.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "application/x-mpegurl", "text/plain", "*/*"))
            },
            if (vm.onlineName != null) SheetAction("From another app", Ic.DownArrow, subtitle = "Spotify, YouTube Music, Apple Music, Deezer, or a list of songs") { onImport() } else null,
            if (vm.onlineName != null && onlineInPlaylists.isNotEmpty()) SheetAction(
                if (missing == 0) "All downloaded" else "Download all · $missing", if (missing == 0) Ic.Check else Ic.DownArrow,
                subtitle = "Every streamed song in your playlists",
            ) { if (missing > 0) vm.onlineUi.download(onlineInPlaylists) } else null,
        )),
        onDismiss = { moreMenu = false },
    )

    val grid = rememberLazyGridState()
    ScreenBackground {
        LazyVerticalGrid(
            GridCells.Fixed(2),
            Modifier.fillMaxSize(),
            state = grid,
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // The same header as Library: Back, then + and ⋯; a big title and what is in it.
            item(span = { GridItemSpan(2) }, key = "head") {
                TabHeader(
                    "Playlists",
                    left = { chip -> CircleButton(Ic.Back, "Back", onBack, container = chip, content = c.text) },
                    right = { chip ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircleButton(Ic.Plus, "New playlist", onNew, container = chip, content = c.text)
                            CircleButton(Ic.More, "More", { moreMenu = true }, container = chip, content = c.text)
                        }
                    },
                    modifier = Modifier.bleed(18.dp),
                    center = {},
                ) { chip ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        DoodleTitle(mixedHeadline("Your " to false, "playlists" to true), Modifier.semantics { heading() })
                        Text(
                            listOfNotNull(countLabel(ownCount, "playlist"), if (hasSaved) "${savedOnline.size} saved" else null, "${smartMixes.size} smart").joinToString(" · "),
                            style = T.body, color = c.muted,
                        )
                    }
                    if (tab == 0 && playlists.size > 1) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchField(findPlaylist, { findPlaylist = it }, "Find a playlist", Modifier.weight(1f), container = chip, height = 48.dp)
                        CircleButton(Ic.Sort, "Order: ${settings.playlistsOrder.label}", {
                            val all = PlaylistsOrder.entries
                            vm.updateSettings { it.copy(playlistsOrder = all[(it.playlistsOrder.ordinal + 1) % all.size]) }
                        }, container = chip, content = c.text)
                    }
                }
            }
            // Underline tabs, as on album and playlist pages.
            item(span = { GridItemSpan(2) }, key = "tabs") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp)
                        .drawBehind { drawLine(c.fixed.line, Offset(0f, size.height), Offset(size.width, size.height), c.fixed.hairlineWidth.toPx()) },
                ) {
                    GenreTab("Yours", tab == 0) { tab = 0 }
                    if (hasSaved) GenreTab("Saved", tab == 1) { tab = 1 }
                    GenreTab("Smart", tab == 2) { tab = 2 }
                }
            }
            if (tab == 0 && settings.playlistsOrder != PlaylistsOrder.RECENT && playlists.size > 1) item(span = { GridItemSpan(2) }, key = "order") {
                Text("Ordered by ${settings.playlistsOrder.label.lowercase()}", style = T.small, color = c.muted)
            }
            if (smart) item(span = { GridItemSpan(2) }, key = "smart-note") {
                Text("Made from what you play. They change every day: open one and use Save as playlist to keep it.", style = T.small, color = c.muted)
            }
            if (tab != 1 && tiles.isEmpty()) item(span = { GridItemSpan(2) }, key = "empty") {
                if (smart) EmptyState(Ic.Wave, "Nothing here yet", "Play a few songs and mixes made for you will show up.", inset = 0.dp)
                else EmptyState(Ic.PlaylistAdd, "No playlists yet", "Tap + to make one, or import one from ⋯.", inset = 0.dp, action = "New playlist", onAction = onNew)
            }
            if (tab != 1) gridItemsIndexed(tiles, key = { _, it -> it.key }, contentType = { _, _ -> "playlist" }) { ti, t ->
                PlaylistTile(
                    t.name, t.sub, Modifier.animateItem().staggerIn(ti / 2, offsetY = 16.dp, startScale = 0.94f).sharedCard("col-${t.key}", Shapes.card),
                    pinned = t.key.removePrefix("playlist:") in settings.pinnedPlaylists,
                    onLongClick = { menu(t.key) }, onClick = { onOpenCollection(t.key) },
                ) { PlaylistArt(vm, t.key, t.songs, Modifier.fillMaxWidth().aspectRatio(1f)) }
            }
            if (tab == 1) gridItemsIndexed(savedOnline, key = { _, it -> "ol-${it.id}" }, contentType = { _, _ -> "playlist" }) { ti, oc ->
                PlaylistTile(
                    oc.title, listOfNotNull(if (oc.isAlbum) "Album" else "Playlist", oc.owner).joinToString(" · "),
                    Modifier.animateItem().staggerIn(ti / 2, offsetY = 16.dp, startScale = 0.94f),
                    onLongClick = { savedMenu = oc }, onClick = { onlineNav.collection(oc.id) },
                ) { Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp * Radius.scale)).background(c.tint)) { RemoteFill(vm, oc.art, Modifier.fillMaxSize()) } }
            }
        }
        CompactTitleBar("Playlists", grid)
    }
}

/** One playlist in the Playlists grid, yours or saved: cover, name, one line under it. */
@Composable
private fun PlaylistTile(
    name: String, sub: String, modifier: Modifier, pinned: Boolean = false,
    onLongClick: () -> Unit, onClick: () -> Unit, art: @Composable () -> Unit,
) {
    val c = P.colors
    // Midnight and Mono: no card, the art and the name straight on the page (centred in Midnight), like their album tiles.
    val bare = P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT || P.style.template == com.skarif.kairos.data.AppTemplate.MONO
    OnTop { Column(
        modifier.cardClick("Open $name", onLongClick = onLongClick, shape = if (bare) null else Shapes.card, onClick = onClick)
            .then(if (bare) Modifier.padding(bottom = 6.dp) else Modifier.cardSurface(Radius.card, c.card).padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 14.dp)),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        art()
        Column(Modifier.padding(horizontal = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (pinned) Icon(Ic.Pin, "Pinned", tint = c.accent, modifier = Modifier.size(14.dp))
                Text(name, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(sub, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } }
}

/** A playlist's own cover if you picked one, otherwise a grid of its album covers. */
@Composable
fun PlaylistArt(vm: MainViewModel, key: String, songs: List<SongEntity>, modifier: Modifier, corner: Dp = 22.dp) {
    @Suppress("NAME_SHADOWING")
    val corner = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) minOf(corner, 3.dp) else corner
    val covers by vm.playlistCovers.collectAsStateWithLifecycle()
    val file = key.removePrefix("playlist:").toLongOrNull()?.takeIf { key.startsWith("playlist:") }?.let { covers[it] }
    val img by produceState<ImageBitmap?>(null, file) {
        value = file?.let { f ->
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }
        }
    }
    val i = img
    if (file != null) {
        // While the picture loads, a plain tile: showing the album mosaic first made the cover flash.
        if (i != null) Image(i, null, modifier.clip(RoundedCornerShape(corner)), contentScale = ContentScale.Crop)
        else Box(modifier.clip(RoundedCornerShape(corner)).background(P.colors.tint))
    } else if (songs.isEmpty()) {
        // Nothing in it yet: an icon, not a blank square.
        Box(modifier.clip(RoundedCornerShape(corner)).background(P.colors.tint), contentAlignment = Alignment.Center) {
            Icon(if (key == "favourites") Ic.Heart else Ic.Music, null, tint = P.colors.accent, modifier = Modifier.size(40.dp))
        }
    } else Mosaic(vm, songs, modifier, corner)
}

@Composable
fun Mosaic(vm: MainViewModel, songs: List<SongEntity>, modifier: Modifier, corner: Dp = 22.dp) {
    @Suppress("NAME_SHADOWING")
    val corner = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) minOf(corner, 3.dp) else corner
    val c = P.colors
    val four = songs.distinctBy { if (it.albumId == 0L) it.artUrl ?: it.id else it.albumId }.take(4)
    // Tiles show a thin seam between covers; a full-width header runs them together.
    val seam = if (corner > 0.dp) 3.dp else 0.dp
    // One or two albums: a single cover or a pair, not a grid with empty squares.
    if (four.size == 1) {
        Box(modifier.clip(RoundedCornerShape(corner)).background(c.tint)) {
            rememberCover(vm, four[0])?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        return
    }
    if (four.size == 2) {
        Row(modifier.clip(RoundedCornerShape(corner)).background(c.tint), horizontalArrangement = Arrangement.spacedBy(seam)) {
            four.forEach { s ->
                Box(Modifier.weight(1f).fillMaxSize()) { rememberCover(vm, s)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
            }
        }
        return
    }
    // [corner] is honoured: the full-bleed playlist header asks for 0 and used to get rounded corners anyway.
    Column(modifier.clip(RoundedCornerShape(corner)).background(c.tint), verticalArrangement = Arrangement.spacedBy(seam)) {
        for (row in 0..1) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(seam)) {
                for (col in 0..1) {
                    val s = four.getOrNull(row * 2 + col)
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        if (s != null) {
                            val img = rememberCover(vm, s)
                            if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewPlaylistScreen(vm: MainViewModel, onDone: () -> Unit, initialSongs: List<Long> = emptyList()) {
    val c = P.colors
    val songs by vm.songs.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var find by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<Long>().apply { addAll(initialSongs) } }
    val shown = remember(songs, find) {
        val t = find.trim().lowercase()
        if (t.isEmpty()) songs else songs.filter { it.title.contains(t, ignoreCase = true) || it.artist.contains(t, ignoreCase = true) }
    }
    val songMap by vm.songMap.collectAsStateWithLifecycle()
    // Online build: songs from YouTube Music too, searched as you type (after a short pause).
    var online by remember { mutableStateOf<List<SongEntity>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    val onlineSeen = remember { mutableStateMapOf<Long, SongEntity>() }
    if (vm.onlineName != null) LaunchedEffect(find) {
        online = emptyList()
        if (find.isBlank()) return@LaunchedEffect
        delay(450)
        onlineLoading = true
        online = vm.onlineUi.searchSongs(find).filter { o -> songs.none { it.id == o.id } }
        online.forEach { onlineSeen[it.id] = it }
        onlineLoading = false
    }
    val pickedSongs = picked.mapNotNull { songMap[it] ?: onlineSeen[it] }

    ScreenBackground {
        Column(Modifier.fillMaxSize().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 12.dp + LocalBottomClearance.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BackTabHeader("New playlist", onDone, Modifier.bleed(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Mosaic(vm, pickedSongs, Modifier.size(104.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Name", style = T.small, color = c.muted)
                    SearchFieldPlain(name, { name = it }, "Late drives")
                }
            }
            SearchField(find, { find = it }, "Find songs to add")
            LazyColumn(Modifier.weight(1f).clip(Shapes.card).background(c.card.copy(alpha = 0.7f))) {
                if (shown.isEmpty() && (vm.onlineName == null || find.isBlank())) item(key = "none") {
                    Text(
                        if (find.isBlank()) "No songs on this phone yet." else "No songs on this phone match \"${find.trim()}\".",
                        Modifier.padding(14.dp), style = T.body, color = c.muted,
                    )
                }
                items(shown, key = { it.id }, contentType = { "pick" }) { s -> Box(Modifier.animateItem()) { PickRow(vm, s, s.id in picked) { if (s.id in picked) picked.remove(s.id) else picked.add(s.id) } } }
                if (vm.onlineName != null && find.isNotBlank()) {
                    item(key = "online-h") {
                        Text(
                            if (onlineLoading) "Searching ${vm.onlineName}…" else if (online.isEmpty()) "Nothing on ${vm.onlineName}" else "From ${vm.onlineName}",
                            Modifier.padding(start = 14.dp, top = 14.dp, bottom = 4.dp), style = T.title, color = c.muted,
                        )
                    }
                    items(online, key = { "o" + it.id }, contentType = { "pick" }) { s -> Box(Modifier.animateItem()) { PickRow(vm, s, s.id in picked) { if (s.id in picked) picked.remove(s.id) else picked.add(s.id) } } }
                }
            }
            Pill(
                if (picked.isEmpty()) "Pick some songs" else "Create with ${countLabel(picked.size, "song")}",
                { if (picked.isNotEmpty()) { vm.createPlaylist(name, picked.toList()); onDone() } },
                accent = picked.isNotEmpty(), big = true, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One song in the new-playlist picker, with a tick box. */
@Composable
private fun PickRow(vm: MainViewModel, s: SongEntity, on: Boolean, onToggle: () -> Unit) {
    val c = P.colors
                    Row(
                        Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { onToggle() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SongArt(vm, s, 46.dp, corner = 14.dp)
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.artist, style = T.small, color = c.muted, maxLines = 1)
                        }
                        Checkbox(on, null, colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = c.onAccent, uncheckedColor = c.muted))
                    }
}

@Composable
internal fun SearchFieldPlain(value: String, onChange: (String) -> Unit, placeholder: String) {
    if (onNightPage()) { OnTop { SearchFieldPlain(value, onChange, placeholder) }; return }
    val c = P.colors
    Box(Modifier.fillMaxWidth().height(52.dp).clip(Shapes.item).pane(com.skarif.kairos.ui.components.frostedWhite(c.card)).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, style = T.bodyLarge, color = c.muted)
        BasicTextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = "Playlist name" }, singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            textStyle = T.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.accent))
    }
}

/** Pages opened from the streaming side ("remote:<id>") share [CollectionScreen] with the library ones. */
internal const val REMOTE_PREFIX = "remote:"

/**
 * Album, playlist, artist, genre and mix page — for the library and the streaming side alike.
 * Every page is the same shape: a local side (songs on this phone), an online side (the
 * streaming source), and an Offline / Online switch when both exist. Keys:
 * - `album:`, `playlist:`, `artist:`, `genre:`, mix keys: library pages; the online side is found by name.
 * - `remote:<id>`: an album or playlist from the streaming source; the local side is the same album on this phone, if any.
 */
@Composable
fun CollectionScreen(
    vm: MainViewModel, key: String, onBack: () -> Unit, onOpenNowPlaying: () -> Unit, onOpenAlbum: (Long) -> Unit,
    onOpenCollection: (String) -> Unit = { k -> k.removePrefix("album:").toLongOrNull()?.let(onOpenAlbum) },
    /** An online artist's page address when this page was opened from the online side; "_" or null finds them by name. */
    onlineId: String? = null,
) {
    val c = P.colors
    // Re-read when the library, playlists or mixes change.
    val songs by vm.songs.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val albumList by vm.albums.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var attempt by remember { mutableIntStateOf(0) }

    // A page from the streaming side: load it, then find the same album on this phone.
    val isRemote = key.startsWith(REMOTE_PREFIX)
    val remoteId = key.removePrefix(REMOTE_PREFIX)
    val remote by produceState<Loadable<OnlineCollection>?>(null, key, attempt) {
        if (isRemote) { value = Loadable.Loading; value = vm.onlineUi.collection(remoteId) }
    }
    val remoteData = (remote as? Loadable.Ready<*>)?.value as? OnlineCollection
    val twin = remember(remoteData, albumList) { remoteData?.let { localTwin(it, albumList) } }
    val localKey = if (isRemote) twin?.let { "album:${it.id}" } else key

    val col = remember(localKey, songs, playlists, mixes) { localKey?.let(vm::collection) }
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    var menu by remember { mutableStateOf(false) }
    var remoteMenu by remember { mutableStateOf(false) }
    // Genre filter for favourites, playlists and mixes ("Liked songs by genre").
    var genreFilter by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val first = col?.songs?.firstOrNull()
    val cover = rememberCover(vm, first)
    val isAlbum = if (isRemote) remoteData?.isAlbum == true else key.startsWith("album:")
    val isArtist = key.startsWith("artist:")
    val isGenre = key.startsWith("genre:")
    var actionIndex by remember { mutableStateOf(-1) }
    val genreChoices = remember(col) {
        if (isAlbum || isGenre) emptyList()
        else col?.songs.orEmpty().flatMap { splitGenres(it.genre) }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(12).map { it.key }
    }
    // Find in this list (playlists and Favourites), as on Spotify.
    var find by rememberSaveable(key) { mutableStateOf("") }
    // Each shown song with its place in the whole list, so removing works while filtered.
    val shownIndexed = remember(col, genreFilter, find) {
        val g = genreFilter?.let(::genreKey)
        val q = find.trim()
        col?.songs.orEmpty().withIndex().filter { (_, s) ->
            (g == null || splitGenres(s.genre).any { genreKey(it) == g }) &&
                (q.isEmpty() || s.title.contains(q, true) || s.artist.contains(q, true) || s.album.contains(q, true))
        }
    }
    val shown = remember(shownIndexed) { shownIndexed.map { it.value } }
    // Selecting several songs: indices into [shown].
    var selecting by remember(key) { mutableStateOf(false) }
    val picked = remember(key) { mutableStateListOf<Int>() }
    LaunchedEffect(shownIndexed) { picked.retainAll { it in shownIndexed.indices }; if (picked.isEmpty()) selecting = false }
    BackHandler(selecting) { selecting = false; picked.clear() }
    // Selecting in the online list: by song id (the online songs aren't in [shown]).
    var selectingOnline by remember(key) { mutableStateOf(false) }
    val pickedOnline = remember(key) { mutableStateListOf<Long>() }
    BackHandler(selectingOnline) { selectingOnline = false; pickedOnline.clear() }
    val toggleOnline: (SongEntity) -> Unit = { s -> if (s.id in pickedOnline) pickedOnline.remove(s.id) else pickedOnline.add(s.id); if (pickedOnline.isEmpty()) selectingOnline = false }
    // Online build: an artist or album page also shows the online side, loaded alongside the library one.
    val onlineOn = vm.onlineName != null && !settings.offlineMode
    var showAllOnline by remember { mutableStateOf(false) }
    val onlineArtist by produceState<Loadable<OnlineArtist>?>(null, key, onlineOn, attempt) {
        if (isArtist && onlineOn) {
            value = Loadable.Loading
            value = vm.onlineUi.artist(onlineId ?: "_", key.removePrefix("artist:"))
        }
    }
    val foundAlbum by produceState<Loadable<OnlineCollection?>?>(null, key, onlineOn, attempt, first?.albumId) {
        val f = first
        if (!isRemote && isAlbum && onlineOn && f != null) {
            value = Loadable.Loading
            value = vm.onlineUi.findAlbum(col?.title ?: f.album, vm.albumGroup(f.albumId)?.artist ?: f.artist)
        }
    }
    // The online album or playlist on this page: the page itself when it came from the streaming side.
    val onlineAlbum: Loadable<OnlineCollection?>? = if (isRemote) remote else foundAlbum
    val onlineArtistData = (onlineArtist as? Loadable.Ready<*>)?.value as? OnlineArtist
    val onlineAlbumData = (onlineAlbum as? Loadable.Ready<*>)?.value as? OnlineCollection
    // An artist with nothing on the phone is played from the online songs instead.
    val artistOnlyOnline = isArtist && col?.songs.isNullOrEmpty()
    val playable = if (genreFilter == null && shown.isEmpty() && artistOnlyOnline) onlineArtistData?.songs.orEmpty() else shown
    // Streaming-side pages always show their online songs, even in offline mode (they were opened on purpose).
    val onlineSide = isRemote || onlineOn
    val groups = onlineSide && (isArtist || isAlbum || isRemote)
    // Offline / Online switch: one list at a time instead of two stacked groups. One app-wide
    // position (moving it here moves it on every page); gone in offline mode.
    val view = rememberSourceView(vm)
    val onlineSongs = if (isArtist) onlineArtistData?.songs.orEmpty() else onlineAlbumData?.songs.orEmpty()
    // Only when there are songs on this phone and an online side to switch to. It does not wait for
    // the online side to load: the Online view says "loading" or "not found" itself, so the switch
    // never jumps in and out of the header.
    val showToggle = view.available && groups && (isArtist || isAlbum) && shown.isNotEmpty()
    // No switch: a streaming page shows its online list, except in offline mode when the album is
    // also on this phone (that copy plays; the streamed one can't).
    val showOnline = if (showToggle) view.online else isRemote && (view.available || twin == null)
    // Play and Shuffle play the list on screen, not the one hidden behind the switch.
    val visibleSongs = if (showOnline) onlineSongs else playable
    val counts by vm.playCounts.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    // Your most played songs by this artist (or in this genre); only songs you have played.
    val popular = remember(col, counts) {
        if (!isArtist && !isGenre) emptyList()
        else col?.songs.orEmpty().filter { (counts[it.id] ?: 0) > 0 }.sortedByDescending { counts[it.id] ?: 0 }.take(5)
    }
    val pageAlbums = remember(col, albumList) {
        if (!isArtist && !isGenre) emptyList()
        else col?.songs.orEmpty().mapTo(HashSet()) { it.albumId }.let { ids -> albumList.filter { g -> g.albumIds.any { it in ids } } }
            .sortedWith(compareByDescending<AlbumGroup> { it.year }.thenBy { it.title.lowercase() })
    }
    val pageArtists = remember(col) {
        if (!isGenre) emptyList()
        else col?.songs.orEmpty().flatMap { splitArtists(it.artist) }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(12).map { it.key }
    }
    // The tabs of an artist or genre page: only the ones with something in them.
    var pagePartPick by rememberSaveable(key) { mutableStateOf("Songs") }
    val phoneSide = !showOnline
    val webSide = onlineSide && (!showToggle || showOnline) && isArtist
    val pageParts = if (!isArtist && !isGenre) emptyList() else listOfNotNull(
        "Songs",
        "Albums".takeIf { phoneSide && pageAlbums.isNotEmpty() || webSide && onlineArtistData?.collections.orEmpty().isNotEmpty() },
        "Artists".takeIf { phoneSide && isGenre && pageArtists.size > 1 },
    )
    val pagePart = pagePartPick.takeIf { it in pageParts } ?: "Songs"
    // Online build: Download / Save to Music for the streamed songs on this page (a mixed
    // playlist only counts its streamed songs). Follows the genre filter, like Play does.
    val onlineShown = remember(shown) { if (vm.onlineName != null) shown.filter { it.isOnline } else emptyList() }

    val pid = col?.playlistId
    val colTitle = remoteData?.let(::remoteTitle) ?: col?.title ?: ""
    actionsFor?.let { s ->
        val pos = if (pid != null) shownIndexed.getOrNull(actionIndex)?.index ?: -1 else -1
        val at = actionIndex
        SongActionsDialog(
            vm, s, onOpenAlbum, inPlaylist = if (pos >= 0) pid!! to pos else null,
            onSelect = if (at in shown.indices) ({ picked.clear(); picked.add(at); selecting = true })
                else if (at == -1) ({ pickedOnline.clear(); pickedOnline.add(s.id); selectingOnline = true }) else null,
        ) { actionsFor = null }
    }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && pid != null) vm.setPlaylistCover(pid, uri)
    }
    val exportM3u = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        if (uri != null && pid != null) vm.exportPlaylist(pid, uri)
    }
    if (menu && localKey != null) {
        CollectionActionsSheet(
            vm, localKey, onOpenCollection, onDismiss = { menu = false }, showOpen = false,
            extra = buildList {
                // Smart Shuffle lives here, not as an unlabeled circle in the Play row.
                add(SheetAction("Smart shuffle", Ic.Wave, selected = settings.smartShuffle) {
                    vm.updateSettings { it.copy(smartShuffle = !it.smartShuffle) }
                })
                // The artist's round row has a Download circle; Save to Music lives here instead.
                if (isArtist && onlineArtistData?.songs?.isNotEmpty() == true) add(
                    SheetAction("Save to Music", Ic.Folder) { onlineArtistData.let { vm.onlineUi.saveToPhone(it.songs) } },
                )
                if (pid != null) {
                    add(SheetAction("Change cover", Ic.Palette) { pickCover.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                    add(SheetAction("Use album covers", Ic.Disc) { vm.removePlaylistCover(pid) })
                    add(SheetAction("Export as .m3u", Ic.Share) { exportM3u.launch("$colTitle.m3u8") })
                }
            },
            onDeleted = onBack,
        )
    }

    // The ⋯ of a streaming album or playlist, or of an artist found only online: everything, by name.
    val menuArtist = onlineArtistData?.takeIf { remoteData == null }
    if (remoteMenu && (remoteData != null || menuArtist != null)) {
        val likedCols by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
        val likedArtists by vm.onlineUi.likedArtists.collectAsStateWithLifecycle()
        val doneIds by vm.onlineUi.downloadedIds.collectAsStateWithLifecycle()
        val r = remoteData
        val songsHere = r?.songs ?: menuArtist?.songs.orEmpty()
        val saved = songsHere.filter { it.id in doneIds }
        val artistId = if ((onlineId ?: "_") == "_") "_:${menuArtist?.name}" else onlineId!!
        val isLiked = if (r != null) likedCols.any { it.id == remoteId }
            else likedArtists.any { it.id == artistId || it.name.equals(menuArtist?.name, true) }
        val kind = if (r == null) "artists" else if (r.isAlbum) "albums" else "playlists"
        var downloadSheet by remember { mutableStateOf(false) }
        if (downloadSheet) DownloadSheet(vm, songsHere) { downloadSheet = false; remoteMenu = false }
        else ActionSheet(
            title = r?.let(::remoteTitle) ?: menuArtist?.name.orEmpty(),
            subtitle = listOfNotNull(r?.owner, countLabel(songsHere.size, "song")).joinToString(" · "),
            art = { RemoteArt(vm, r?.art ?: menuArtist?.art, 52.dp, corner = if (r == null) 26.dp else 12.dp) },
            groups = listOf(
                listOfNotNull(
                    SheetAction(if (isLiked) "Remove from your $kind" else "Add to your $kind", if (isLiked) Ic.HeartFilled else Ic.Heart) {
                        if (r != null) vm.onlineUi.toggleLike(OnlineItem.Collection(remoteId, r.title, r.owner, r.art, r.isAlbum, r.songs.size))
                        else menuArtist?.let { a -> vm.onlineUi.toggleLike(OnlineItem.Artist(artistId, a.name, a.art, countLabel(a.songs.size, "song"))) }
                    },
                    SheetAction("Copy as your own playlist", Ic.PlaylistAdd, subtitle = "Edit, reorder and add to it") {
                        vm.createPlaylist(r?.let(::remoteTitle) ?: menuArtist?.name.orEmpty(), songsHere.map { it.id })
                    },
                    SheetAction("Select songs", Ic.Check, subtitle = "Pick several to play, queue, add or download") {
                        pickedOnline.clear(); selectingOnline = true
                        songsHere.firstOrNull()?.let { pickedOnline.add(it.id) }
                    },
                ),
                listOf(
                    SheetAction("Play next", Ic.Queue) { vm.playNext(songsHere) },
                    SheetAction("Add to queue", Ic.Queue) { vm.addToQueue(songsHere) },
                    SheetAction("Start radio", Ic.Radio) { songsHere.firstOrNull()?.let { vm.startRadio(it); onOpenNowPlaying() } },
                ),
                listOfNotNull(
                    SheetAction("Download…", Ic.DownArrow, keepOpen = true, subtitle = "Audio, audio + video, or save to phone") { downloadSheet = true },
                    if (saved.isNotEmpty()) SheetAction("Remove ${countLabel(saved.size, "download")}", Ic.Trash, destructive = true) {
                        saved.forEach(vm.onlineUi::removeDownload)
                    } else null,
                ),
            ),
            onDismiss = { remoteMenu = false },
        )
    }

    val listState = rememberLazyListState()
    val heroPast = with(LocalDensity.current) { HERO_PAST.roundToPx() }
    val pastHero by remember(heroPast) { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > heroPast } }
    val loadFailed = isRemote && remoteData == null && remote is Loadable.Failed
    // Not a key: reading it here would rebuild the page as the title bar appears.
    LaunchedEffect(heroPast, loadFailed) { snapshotFlow { pastHero }.collect { CoverTop.gone = it || loadFailed } }
    val topScope = rememberCoroutineScope()
    // The same backdrop as every other page (album-art background, glow, glass), not a flat colour.
    ScreenBackground { Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(), state = listState,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
        ) {
            // A streaming page still loading or failed: the hero's place holds a placeholder or the error.
            if (isRemote && remoteData == null) {
                item(key = "remote-wait") {
                    when (val r = remote) {
                        is Loadable.Failed -> Column {
                            Row(Modifier.statusBarsPadding().padding(18.dp)) { CircleButton(Ic.Back, "Back", onBack) }
                            Status(r.message, "Try again" to { attempt++ })
                        }
                        else -> Column { CollectionHeroSkeleton(onBack) }
                    }
                }
                if (remote !is Loadable.Failed) items(6, key = { "sk$it" }) { SkeletonRow() }
                return@LazyColumn
            }
            item(key = "head") {
                CollectionHero(
                    title = if (remoteData != null) remoteTitle(remoteData) else col?.title ?: "Not found",
                    subtitle = when {
                        remoteData != null -> remoteData.owner.orEmpty()
                        artistOnlyOnline && onlineArtistData != null -> "On ${vm.onlineName}" // the count is on the line below
                        else -> col?.subtitle?.takeUnless { it == countLabel(col.songs.size, "song") }.orEmpty()
                    },
                    onBack = onBack, listState = listState,
                    modifier = Modifier.sharedCard("col-$key", RoundedCornerShape(bottomStart = 46.dp, bottomEnd = 46.dp)),
                    onMore = null,
                    moreLabel = if (pid != null) "Playlist options" else "More options",
                    topCenter = { if (showToggle) SourceToggle(view.online, view.set, onArt = true) },
                    kicker = {
                        when {
                            remoteData != null -> HeroKicker(if (remoteData.isAlbum) "ALBUM" else "PLAYLIST")
                            isAlbum && first != null -> {
                                val albumArtist = vm.albumGroup(first.albumId)?.artist ?: first.artist
                                Text(
                                    albumArtist,
                                    Modifier.clickable(role = Role.Button, onClickLabel = "Open artist") {
                                        onOpenCollection("artist:${splitArtists(albumArtist).first()}")
                                    },
                                    style = T.body.copy(fontWeight = FontWeight.SemiBold),
                                    // Only Kairos sets it on the cover; the others on the page.
                                    color = if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS) Color.White else c.text,
                                )
                            }
                        }
                    },
                ) {
                    val artistPhoto = onlineArtistData?.art
                    when {
                        remoteData != null && !remoteData.isAlbum && remoteData.songs.size >= 4 -> Mosaic(vm, remoteData.songs, Modifier.fillMaxSize(), corner = 0.dp)
                        remoteData != null -> RemoteFill(vm, remoteData.art, Modifier.fillMaxSize())
                        isArtist && artistPhoto != null -> RemoteFill(vm, artistPhoto, Modifier.fillMaxSize())
                        isAlbum && cover != null -> Image(cover, "${col?.title} cover", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        // Empty (Favourites on day one): the tile's icon, not a bare hole.
                        cover != null || pid != null || col?.songs?.isEmpty() == true -> PlaylistArt(vm, key, col?.songs.orEmpty(), Modifier.fillMaxSize(), corner = 0.dp)
                    }
                }
            }
            // Every page the same: what it is, then a wide Play and round buttons, the rest in ⋯.
            val pageSongs = remoteData?.songs ?: if (showOnline || isArtist && col?.songs.isNullOrEmpty()) onlineSongs else col?.songs.orEmpty()
            // Nothing to play: no Play row (an empty playlist of yours keeps it, for its ⋯ menu).
            if (pageSongs.isNotEmpty() || pid != null) item(key = "actions-round") {
                val likedCols by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
                val likedArtists by vm.onlineUi.likedArtists.collectAsStateWithLifecycle()
                val all = pageSongs
                val totalMin = all.sumOf { it.durationMs } / 60_000
                val facts = listOfNotNull(
                        // What kind of page, where the title doesn't already say it (not on Favourites or mixes).
                        when {
                            remoteData != null -> null // the cover says it
                            isAlbum -> "Album"; isArtist -> "Artist"; isGenre -> "Genre"
                            pid != null -> "Playlist"
                            else -> null
                        },
                        countLabel(all.size, "song"),
                        (if (totalMin >= 60) "${totalMin / 60}h ${totalMin % 60}m" else "${totalMin}m").takeIf { totalMin > 0 },
                    )
                if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) {
                    // Stage: the facts spread in a row with a rule under them, like its reference.
                    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        facts.forEach { Text(it.uppercase(), style = T.kicker.copy(fontSize = 20.sp), color = c.muted, maxLines = 1) }
                    }
                    androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = c.line)
                } else Text(facts.joinToString(" • "), Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp), style = T.body, color = c.muted)
                val artistId = if ((onlineId ?: "_") == "_") "_:${onlineArtistData?.name}" else onlineId!!
                val artist = onlineArtistData?.takeIf { isArtist && it.songs.isNotEmpty() }
                CollectionActions(
                    vm, visibleSongs, colTitle, settings.smartShuffle, onOpenNowPlaying,
                    downloadable = remoteData?.songs ?: artist?.songs ?: onlineShown,
                    liked = when {
                        remoteData != null -> likedCols.any { it.id == remoteId }
                        artist != null -> likedArtists.any { it.id == artistId || it.name.equals(artist.name, true) }
                        else -> null
                    },
                    onLike = when {
                        remoteData != null -> ({ vm.onlineUi.toggleLike(OnlineItem.Collection(remoteId, remoteData.title, remoteData.owner, remoteData.art, remoteData.isAlbum, remoteData.songs.size)) })
                        artist != null -> ({ vm.onlineUi.toggleLike(OnlineItem.Artist(artistId, artist.name, artist.art, countLabel(artist.songs.size, "song"))) })
                        else -> null
                    },
                    onMore = when {
                        localKey != null && (col?.songs?.isNotEmpty() == true || pid != null) -> ({ menu = true })
                        remoteData != null || onlineArtistData != null -> ({ remoteMenu = true })
                        else -> null
                    },
                )
            }
            // Genre chips are for mixed lists (playlists, mixes). On an artist page they are
            // just the artist's tags, not a filter anyone asked for.
            if (!isArtist && genreChoices.size >= 2) {
                item(key = "genres") {
                    ShelfRow(
                        Modifier.fillMaxWidth().drawBehind { drawLine(c.fixed.line, Offset(0f, size.height), Offset(size.width, size.height), c.fixed.hairlineWidth.toPx()) },
                        contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item { GenreTab("All", genreFilter == null) { genreFilter = null } }
                        items(genreChoices, key = { "gf$it" }, contentType = { "tab" }) { g -> GenreTab(g, genreFilter == g) { genreFilter = if (genreFilter == g) null else g } }
                    }
                }
                val g = genreFilter
                if (g != null) item(key = "genre-save") {
                    Pill(
                        "Save ${countLabel(shown.size, "song")} as a playlist", { vm.createPlaylist("$colTitle: $g", shown.map { it.id }) },
                        icon = Ic.PlaylistAdd, modifier = Modifier.padding(start = 18.dp, top = 10.dp),
                    )
                }
            }
            // Find in playlist: for your own long lists.
            val findable = (pid != null || key == "favourites") && col?.songs.orEmpty().size >= 12 && !showOnline ||
                remoteData != null && !remoteData.isAlbum && remoteData.songs.size >= 12
            if (findable) item(key = "find") {
                Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) { PickerSearch(find, { find = it }, "Find in ${if (key == "favourites") "Favourites" else "playlist"}") }
            }
            // An artist or genre: songs, albums and artists each under a tab, so the albums aren't below every song.
            if (pageParts.size > 1) item(key = "parts") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp)
                        .drawBehind { drawLine(c.fixed.line, Offset(0f, size.height), Offset(size.width, size.height), c.fixed.hairlineWidth.toPx()) }.padding(horizontal = 6.dp),
                ) { pageParts.forEach { p -> GenreTab(p, p == pagePart) { pagePartPick = p } } }
            }
            // The controls end here: a line, then the songs (the genre tabs draw their own).
            if (pageParts.size < 2 && pageSongs.isNotEmpty() && (isArtist || genreChoices.size < 2)) item(key = "list-divider") {
                // Stage already drew its rule under the facts.
                if (P.style.template != com.skarif.kairos.data.AppTemplate.STAGE) ListDivider(Modifier.padding(top = 6.dp, bottom = 6.dp))
            }
            val list = shown
            if (!showOnline && pagePart == "Songs") {
                if (!showToggle && groups && list.isNotEmpty()) item(key = "grp-phone") { GroupLabel("On this phone · ${countLabel(list.size, "song")}", Ic.Music) }
                // Artist and genre pages: popular songs and artists first, then everything.
                if (isArtist || isGenre) {
                    if (popular.isNotEmpty()) {
                        item(key = "pop-h") { PageSection("Popular") }
                        itemsIndexed(popular, key = { i, s -> "pop$i-${s.id}" }, contentType = { _, _ -> "song" }) { i, s ->
                            OnTop { Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp).listPanel(i == 0, i == popular.lastIndex)) {
                                SongRow(s, s.id == nowSongId, vm, favourite = s.id in favs, number = if (P.style.template == com.skarif.kairos.data.AppTemplate.STAGE) i + 1 else null, onLongClick = { actionsFor = s }) { vm.play(popular, i, colTitle); onOpenNowPlaying() }
                            } }
                        }
                    }
                    if (list.isNotEmpty()) item(key = "all-h") { PageSection("All songs") }
                }
                if (list.isEmpty() && col != null && !(groups && isArtist)) item(key = "empty") {
                    EmptyState(
                        if (pid != null) Ic.PlaylistAdd else Ic.Music,
                        if (genreFilter != null) "No songs in $genreFilter" else if (pid != null) "This playlist is empty" else "No songs here",
                        when {
                            pid != null -> "Hold any song in your library and choose Add to playlist."
                            key == "favourites" -> "Tap the heart on any song and it shows up here."
                            else -> "Songs will appear here once they're in your library."
                        },
                    )
                }
                itemsIndexed(list, key = { i, s -> "$i-${s.id}" }, contentType = { _, _ -> "song" }) { i, s ->
                    // The first screenful of songs rises in one after another when the page opens; later changes glide.
                    OnTop { Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp).listPanel(i == 0, i == list.lastIndex)) {
                        val toggle = { if (i in picked) picked.remove(i) else picked.add(i); if (picked.isEmpty()) selecting = false }
                        SongRow(
                            s, s.id == nowSongId, vm, favourite = s.id in favs,
                            number = if (isAlbum) ((s.track % 1000).takeIf { it > 0 } ?: (i + 1)) else null,
                            onLongClick = { if (selecting) toggle() else { actionIndex = i; actionsFor = s } },
                            selected = if (selecting) i in picked else null,
                        ) {
                            if (selecting) toggle() else {
                                vm.play(list, i, colTitle)
                                onOpenNowPlaying()
                            }
                        }
                    } }
                }
                // A streaming page's album on this phone: a way to its library page.
                if (isRemote && twin != null) item(key = "local-open") {
                    Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                        Pill("Open album in library", { onOpenCollection("album:${twin.id}") }, icon = Ic.Disc)
                    }
                }
            }
            if (!showOnline && pagePart == "Artists") item(key = "ga") {
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { pageArtists.forEach { name -> Pill(name, { onOpenCollection("artist:$name") }) } }
            }
            if (!showOnline && pagePart == "Albums") items(pageAlbums.chunked(2), key = { "pa" + it.first().id }, contentType = { "albums" }) { two ->
                Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    two.forEach { g ->
                        Box(Modifier.weight(1f).height(214.dp)) {
                            CoverTile(vm, g.songs.first(), key = "album:${g.id}", kicker = if (g.year > 0) "${g.year}" else countLabel(g.songs.size, "song"), title = g.title) {
                                onOpenCollection("album:${g.id}")
                            }
                        }
                    }
                    if (two.size == 1) Box(Modifier.weight(1f))
                }
            }
            // The online side. Behind the switch it only renders in the Online view, where the
            // switch is the label; a streaming page's own list needs no label (the hero says it).
            if (onlineSide && (!showToggle || showOnline)) {
                if (isArtist) onlineArtistGroup(
                    vm, onlineArtist, onlineId ?: "_", showAllOnline, { showAllOnline = true }, { attempt++ },
                    // Only online: the cover already says so, and one list needs no label.
                    nowSongId = nowSongId, favs = favs, showHeader = !showToggle && !artistOnlyOnline, part = pagePart,
                    onSongMenu = { actionIndex = -1; actionsFor = it }, onOpenNowPlaying = onOpenNowPlaying,
                    selected = if (selectingOnline) ({ it.id in pickedOnline }) else null, onToggle = toggleOnline,
                ) else if (isAlbum || isRemote) onlineAlbumGroup(
                    vm,
                    find.trim().takeIf { it.isNotEmpty() && isRemote }?.let { q ->
                        onlineAlbumData?.let { a -> Loadable.Ready(OnlineCollection(a.title, a.owner, a.art, a.isAlbum, a.songs.filter { it.title.contains(q, true) || it.artist.contains(q, true) })) }
                    } ?: onlineAlbum,
                    { attempt++ },
                    nowSongId = nowSongId, favs = favs, showHeader = !showToggle && !isRemote,
                    numbered = isAlbum, showDownloads = !isRemote,
                    onSongMenu = { actionIndex = -1; actionsFor = it }, onOpenNowPlaying = onOpenNowPlaying,
                    selected = if (selectingOnline) ({ it.id in pickedOnline }) else null, onToggle = toggleOnline,
                )
            }
        }
        CompactTitleBar(
            if (remoteData != null) remoteTitle(remoteData) else col?.title.orEmpty(), { pastHero },
            left = { BarButton(Ic.Back, "Back", onBack) },
        ) { topScope.launch { listState.animateScrollToItem(0) } }
        AnimatedVisibility(
            selecting, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            SelectionBar(
                vm, picked.sorted().mapNotNull { shown.getOrNull(it) }, shown.size,
                onSelectAll = { picked.clear(); picked.addAll(shown.indices) },
                onClear = { picked.clear(); selecting = false },
                onRemove = pid?.let { id -> { vm.removeFromPlaylistAt(id, picked.mapNotNull { shownIndexed.getOrNull(it)?.index }.toSet()) } },
                modifier = Modifier.padding(bottom = 12.dp + navBarBottom() + LocalBottomClearance.current),
            )
        }
        AnimatedVisibility(
            selectingOnline, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            SelectionBar(
                vm, onlineSongs.filter { it.id in pickedOnline }, onlineSongs.size,
                onSelectAll = { pickedOnline.clear(); pickedOnline.addAll(onlineSongs.map { it.id }) },
                onClear = { pickedOnline.clear(); selectingOnline = false },
                onRemove = null,
                modifier = Modifier.padding(bottom = 12.dp + navBarBottom() + LocalBottomClearance.current),
            )
        }
    } }
}

/** The streaming service prefixes titles with "Album – " / "Playlist – "; the kicker already says it. */
private fun remoteTitle(col: OnlineCollection): String {
    val kind = if (col.isAlbum) "Album" else "Playlist"
    return col.title.removePrefix("$kind – ").removePrefix("$kind - ")
}

/** The same album on this phone as a streaming album, if the library has it. */
private fun localTwin(col: OnlineCollection, albums: List<AlbumGroup>): AlbumGroup? {
    if (!col.isAlbum) return null
    val title = remoteTitle(col)
    val sameTitle = albums.filter { it.title.equals(title, ignoreCase = true) }
    val owner = col.owner
    return sameTitle.firstOrNull { owner == null || it.artist.equals(owner, ignoreCase = true) || owner.contains(it.artist, ignoreCase = true) }
        ?: sameTitle.firstOrNull()
}

/** Spotify's artist page: round buttons under the cover, Radio visible next to Play. */
/** Every collection page's actions (album, playlist, artist): a wide Play, then Shuffle, Download, Like and ⋯ for the rest. */
@Composable
private fun CollectionActions(
    vm: MainViewModel, visibleSongs: List<SongEntity>, title: String, smartShuffle: Boolean, onOpenNowPlaying: () -> Unit,
    downloadable: List<SongEntity>, liked: Boolean?, onLike: (() -> Unit)?, onMore: (() -> Unit)? = null,
) {
    val c = P.colors
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dl = downloadState(vm, downloadable)
    val ring by animateFloatAsState(if (dl.going > 0) dl.progress else 0f, tween(350, easing = LinearEasing), label = "dlRing")
    var sheet by remember { mutableStateOf(false) }
    val idle = if (c.dark) c.chip else c.card
    PlayActionsRow(
        { if (visibleSongs.isNotEmpty()) { vm.play(visibleSongs, 0, title); onOpenNowPlaying() } },
        { vm.shuffle(visibleSongs, from = title); onOpenNowPlaying() },
        Modifier.padding(18.dp), shuffleLabel = if (smartShuffle) "Smart shuffle" else "Shuffle",
    ) {
        if (downloadable.isNotEmpty()) CircleButton(
            if (dl.have == dl.total) Ic.Check else if (dl.going > 0) Ic.Close else Ic.DownArrow,
            if (dl.have == dl.total) "Downloaded" else if (dl.going > 0) "Downloading" else "Download",
            {
                when {
                    dl.going > 0 -> dl.onCancel()
                    dl.have < dl.total && settings.rememberDownloadChoice -> dl.onDownload()
                    else -> sheet = true
                }
            },
            modifier = Modifier.downloadRing(if (dl.going > 0) ring else null, c.accent),
            container = if (dl.have == dl.total) c.accent else idle,
            content = if (dl.have == dl.total) c.onAccent else c.text,
        )
        if (onLike != null && liked != null) CircleButton(
            if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Liked" else "Like", onLike,
            container = if (liked) c.accent else idle, content = if (liked) c.onAccent else c.text,
        )
        if (onMore != null) CircleButton(Ic.More, "More options", onMore, container = idle, content = c.text)
    }
    if (sheet) DownloadSheet(vm, downloadable) { sheet = false }
}

/** One genre filter tab: the name, and an accent underline when chosen. */
@Composable
private fun GenreTab(label: String, on: Boolean, onClick: () -> Unit) {
    val c = P.colors
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).selectable(on, role = Role.Tab, onClick = onClick).padding(horizontal = 12.dp).padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = T.label.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = if (on) c.text else c.muted, maxLines = 1)
        val line by animateDpAsState(if (on) 36.dp else 0.dp, Motion.snappy(), label = "tabLine")
        Box(Modifier.padding(top = 10.dp).width(line).height(3.dp).clip(CircleShape).background(c.accent))
    }
}

@Composable
private fun PageSection(title: String) {
    SectionTitle(title, Modifier.padding(top = 18.dp, bottom = 8.dp))
}

/** Search's mood cards: a label, the words searched for, and the card's colours (top to bottom). */
private class SearchMood(val label: String, val words: String, val colors: List<Color>)

private val SEARCH_MOODS = listOf(
    SearchMood("Chill", "chill", listOf(Color(0xFF5B4A8B), Color(0xFFE08AA6), Color(0xFFF5B68A))),
    SearchMood("Workout", "workout", listOf(Color(0xFF3A0A0E), Color(0xFF9E1B24), Color(0xFFD8333C))),
    SearchMood("Sleep", "sleep", listOf(Color(0xFF0E1630), Color(0xFF1F2E55), Color(0xFF3B4C7A))),
    SearchMood("Focus", "focus", listOf(Color(0xFF2B3A55), Color(0xFFE0866A), Color(0xFFF2B56B))),
)

/** One mood: its colours, the name bottom left, a round play button bottom right. Tapping plays it. */
@Composable
private fun MoodCard(m: SearchMood, onPlay: () -> Unit) {
    // Mono: the mood's colours as greys.
    val colors = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) m.colors.map { (it.red + it.green + it.blue).div(3f).let { g -> Color(g, g, g) } } else m.colors
    Box(
        Modifier.fillMaxWidth().height(92.dp)
            .cardClick("Play ${m.label}", shape = RoundedCornerShape(18.dp * Radius.scale), onClick = onPlay)
            .background(Brush.linearGradient(colors)),
    ) {
        Text(
            m.label, Modifier.align(Alignment.BottomStart).padding(14.dp),
            style = T.h2.copy(fontSize = 22.sp), color = Color.White,
        )
        Box(
            Modifier.align(Alignment.BottomEnd).padding(12.dp).size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Ic.Play, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
    }
}

/** The Offline side of Search: what kind of match to show. */
private enum class LocalType(val label: String) { ALL("All"), SONGS("Songs"), ARTISTS("Artists"), ALBUMS("Albums"), GENRES("Genres") }

private data class Quad(val song: SongEntity, val key: String, val kicker: String, val title: String)
