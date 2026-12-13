package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.DoodleTitle
import com.skarif.kairos.ui.components.depth
import com.skarif.kairos.ui.components.skeletonPulse
import com.skarif.kairos.data.db.isOnline
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.PlayActionsRow
import androidx.compose.runtime.saveable.rememberSaveable
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.components.downloadRing
import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.ui.EXPLORE_MOODS
import com.skarif.kairos.ui.ExploreState
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.PageHeader
import androidx.compose.ui.text.AnnotatedString
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.Shelf
import com.skarif.kairos.ui.ShelfStyle
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.BarButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PillGroup
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.CoverAction
import com.skarif.kairos.ui.components.PillMeter
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.coverEdge
import com.skarif.kairos.ui.components.TabHeader
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.motion.staggerIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.tween as animTween
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skarif.kairos.data.dayPart
import com.skarif.kairos.online.PlaylistLink
import com.skarif.kairos.online.PlaylistLinks
import com.skarif.kairos.online.SelfUpdate
import com.skarif.kairos.ui.Collection
import com.skarif.kairos.ui.OnlineFeatures
import com.skarif.kairos.ui.OnlineResults
import com.skarif.kairos.ui.UpdateState
import com.skarif.kairos.ui.components.HintCard
import com.skarif.kairos.ui.components.Hints
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.ShareBar
import com.skarif.kairos.ui.components.SmoothProgressBar
import com.skarif.kairos.ui.theme.Radius
import java.time.LocalTime

// ---- Building blocks ------------------------------------------------------------------------

/** Art from a URL (online albums, playlists, artists), cached with the rest of the art. */
@Composable
fun RemoteArt(vm: MainViewModel, url: String?, size: Dp, modifier: Modifier = Modifier, corner: Dp = 16.dp, circle: Boolean = false) {
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceAtMost(720)
    val bmp by produceState<Bitmap?>(url?.let { vm.cachedRemoteArt(it, px) }, url, px) {
        if (value == null && url != null) value = vm.remoteArt(url, px)
    }
    val shape = if (circle) CircleShape else RoundedCornerShape(corner)
    // Fades in over the placeholder, like [SongArt]; a cached picture is there on the first frame.
    Crossfade(
        bmp, modifier.size(size).then(if (circle || corner > 0.dp) Modifier.depth(shape, (size / 8).coerceAtMost(14.dp)) else Modifier).clip(shape).then(if (circle || corner > 0.dp) Modifier.coverEdge(shape) else Modifier),
        animationSpec = tween(220), label = "remoteArt",
    ) { img ->
        if (img != null) {
            Image(remember(img) { img.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(P.colors.tint), contentAlignment = Alignment.Center) {
                Icon(if (circle) Ic.Person else Ic.Music, null, tint = P.colors.muted, modifier = Modifier.size(size / 2.6f))
            }
        }
    }
}

@Composable
internal fun ItemArt(vm: MainViewModel, item: OnlineItem, size: Dp, corner: Dp = 16.dp) = when (item) {
    is OnlineItem.Track -> SongArt(vm, item.song, size, corner = corner, large = size > 100.dp)
    is OnlineItem.Artist -> RemoteArt(vm, item.art, size, circle = true)
    is OnlineItem.Collection -> RemoteArt(vm, item.art, size, corner = corner)
}

internal fun OnlineItem.title() = when (this) {
    is OnlineItem.Track -> song.title
    is OnlineItem.Artist -> name
    is OnlineItem.Collection -> title
}

internal fun OnlineItem.subtitle() = when (this) {
    is OnlineItem.Track -> song.artist
    is OnlineItem.Artist -> detail ?: "Artist"
    is OnlineItem.Collection -> listOfNotNull(if (isAlbum) "Album" else "Playlist", owner, count.takeIf { it > 0 }?.let { countLabel(it, "song") })
        .joinToString(" · ")
}

/**
 * What a tap does: a song plays with its radio after it (like YouTube Music), an artist,
 * album or playlist opens its page.
 */
private fun open(vm: MainViewModel, item: OnlineItem, onOpenNowPlaying: () -> Unit, nav: OnlineNav) {
    when (item) {
        is OnlineItem.Track -> { vm.startRadio(item.song); onOpenNowPlaying() }
        is OnlineItem.Artist -> nav.artist(item.id, item.name)
        is OnlineItem.Collection -> nav.collection(item.id)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnlineCard(vm: MainViewModel, item: OnlineItem, onLongClick: (() -> Unit)?, size: Dp = 150.dp, subtitle: String = item.subtitle(), onClick: () -> Unit) {
    val c = P.colors
    val round = item is OnlineItem.Artist
    val interaction = remember { MutableInteractionSource() }
    val template = P.style.template
    val click = Modifier.combinedClickable(
        interactionSource = interaction, indication = ripple(),
        role = Role.Button, onClickLabel = "Open ${item.title()}", onClick = onClick,
        onLongClickLabel = if (onLongClick != null) "More options" else null, onLongClick = onLongClick,
    )
    when (template) {
        // Meadow: a tall photo card with the name on the picture.
        com.skarif.kairos.data.AppTemplate.MEADOW -> if (!round) {
            Box(Modifier.width(size).height(size * 1.25f).pressScale(interaction, 0.96f).clip(Shapes.card).background(c.chip).then(click)) {
                ItemArt(vm, item, size * 1.25f, corner = 0.dp)
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Transparent, 1f to Color(0x99000000))))
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(item.title(), style = T.rowTitle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle(), style = T.small, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            return
        }
        // Stage: a tall cover card, the name in condensed capitals and the artist on the picture's foot.
        com.skarif.kairos.data.AppTemplate.STAGE -> if (!round) {
            Box(Modifier.width(size).height(size * 1.18f).pressScale(interaction, 0.96f).clip(Shapes.small).background(c.card).then(click)) {
                ItemArt(vm, item, size * 1.18f, corner = 0.dp)
                // Only the bottom third darkens, enough for white type on a pale cover.
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color(0x8C000000))))
                Column(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                    Text(item.title(), style = T.cardTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle(), style = T.small, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            return
        }
        // Midnight: every card a disc with a faint glass ring, the name centred and thin.
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> {
            Column(Modifier.width(size).pressScale(interaction, 0.96f).clip(Shapes.medium).then(click), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(size).clip(CircleShape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape).padding(8.dp)) {
                    ItemArt(vm, item, size - 16.dp, corner = size / 2)
                }
                Text(item.title(), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(item.subtitle(), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            return
        }
        else -> Unit
    }
    Column(
        // Not clipped, so the cover's shadow shows all round; the press is felt by the card shrinking, not a ripple.
        Modifier.width(size).pressScale(interaction, 0.96f)
            .combinedClickable(
                interactionSource = interaction, indication = null,
                role = Role.Button, onClickLabel = "Open ${item.title()}", onClick = onClick,
                onLongClickLabel = if (onLongClick != null) "More options" else null, onLongClick = onLongClick,
            ),
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Just the art: Download lives in the hold menu, like everywhere else (a button on every
        // card made the shelves busy).
        ItemArt(vm, item, size, corner = if (round) size / 2 else if (template == com.skarif.kairos.data.AppTemplate.MONO) 4.dp else 20.dp)
        Text(
            // One line, so every card in a row is the same height.
            item.title(), Modifier.padding(horizontal = 4.dp), style = T.rowTitle, color = c.text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (round) TextAlign.Center else TextAlign.Start,
        )
        if (!round && subtitle.isNotEmpty()) Text(subtitle, Modifier.padding(horizontal = 4.dp).offset(y = (-4).dp), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A list row for artists, albums and playlists (songs use [SongRow]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OnlinePageRow(vm: MainViewModel, item: OnlineItem, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = P.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).pressScale(interaction, 0.97f)
            .clip(Shapes.item)
            .combinedClickable(
                interactionSource = interaction, indication = ripple(), role = Role.Button,
                onLongClickLabel = if (onLongClick != null) "Remove" else null, onLongClick = onLongClick, onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ItemArt(vm, item, 56.dp, corner = 14.dp)
        Column(Modifier.weight(1f)) {
            Text(item.title(), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle(), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Ic.Next, null, tint = c.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun Status(text: String, action: Pair<String, () -> Unit>? = null) {
    EmptyState(Ic.Refresh, "That didn't load", text, action = action?.first, onAction = action?.second ?: {})
}

/** Grey placeholder cards while a shelf loads; no spinner, no per-frame animation. */
@Composable
private fun SkeletonShelf() {
    val c = P.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = 18.dp).size(160.dp, 22.dp).clip(Shapes.tiny).background(c.tint))
        Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { Box(Modifier.size(150.dp).clip(Shapes.medium).background(c.tint)) }
        }
    }
}

/**
 * A shelf's title. When the shelf has a page of its own the title opens it, with a small arrow beside
 * it: a "See all" button on every row was most of what you saw on Home.
 */
@Composable
internal fun ShelfHeader(title: String, onSeeAll: (() -> Unit)? = null, extra: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).then(if (onSeeAll != null) Modifier.cardClick("See all", onClick = onSeeAll) else Modifier).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, Modifier.weight(1f, fill = false).semantics { heading() }, style = T.h2, color = P.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (onSeeAll != null) Icon(Ic.Chevron, null, Modifier.size(20.dp), tint = P.colors.muted)
        }
        extra?.invoke()
    }
}

/** Your own lists (Favourites, On repeat, the mixes) as small tiles, two rows high, swiped sideways. */
@Composable
internal fun ListTiles(vm: MainViewModel, lists: List<Collection>, onOpen: (String) -> Unit) {
    val columns = remember(lists) { lists.chunked(2) }
    ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(columns, key = { _, l -> "mx" + l.first().key }) { i, pair ->
            Column(Modifier.staggerIn(i, offsetY = 0.dp, offsetX = 28.dp).width(212.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { m -> QuickPick(vm, m, P.colors.cardSoft, Modifier.fillMaxWidth()) { onOpen(m.key) } }
            }
        }
    }
}

/**
 * Quick picks: songs in columns of four rows, swiped sideways, like YouTube Music.
 * Tapping one plays the picks from there.
 */
@Composable
private fun PicksShelf(vm: MainViewModel, shelf: Shelf, nowId: Long?, onSong: (SongEntity) -> Unit, onSeeAll: () -> Unit, onPlay: (List<SongEntity>, Int) -> Unit) {
    val songs = remember(shelf) { shelf.items.filterIsInstance<OnlineItem.Track>().map { it.song } }
    val columns = remember(songs) { songs.chunked(4) }
    val c = P.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShelfHeader(shelf.title, onSeeAll) { CircleButton(Ic.Play, "Play ${shelf.title}", { onPlay(songs, 0) }, size = 40.dp, container = c.text, content = c.bg) }
        // A page of four songs per column, snapping one column at a time with the next one
        // peeking in, so it reads as "more this way" instead of a row cut in half.
        val colW = (LocalConfiguration.current.screenWidthDp - 64).coerceIn(260, 420).dp
        val state = rememberLazyListState()
        ShelfRow(
            state = state,
            // The rows have 6 dp of their own, so the covers line up with the title.
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
        ) {
            itemsIndexed(columns, key = { i, _ -> "pc$i" }) { col, group ->
                Column(
                    Modifier.staggerIn(col, offsetY = 0.dp, offsetX = 28.dp).width(colW),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    group.forEachIndexed { row, s ->
                        val interaction = remember { MutableInteractionSource() }
                        val here = s.id == nowId
                        Row(
                            Modifier.fillMaxWidth().pressScale(interaction, 0.97f)
                                .clip(RoundedCornerShape(14.dp * com.skarif.kairos.ui.theme.Radius.scale))
                                .background(animateColorAsState(if (here) c.accent else c.accent.copy(alpha = 0f), animTween(260), label = "pickBg").value)
                                .combinedClickableCompat(interaction, "Play ${s.title}", { onSong(s) }) { onPlay(songs, col * 4 + row) }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SongArt(vm, s, 52.dp, corner = 12.dp)
                            Column(Modifier.weight(1f)) {
                                val fg = if (here) c.onAccent else c.text
                                Text(s.title, style = T.rowTitle, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.artist, style = T.small, color = if (here) fg.copy(alpha = 0.8f) else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(interaction: MutableInteractionSource, label: String, onLongClick: () -> Unit, onClick: () -> Unit) =
    combinedClickable(
        interactionSource = interaction, indication = null, role = Role.Button,
        onClickLabel = label, onClick = onClick, onLongClickLabel = "More options", onLongClick = onLongClick,
    )

@Composable
internal fun CardShelf(
    vm: MainViewModel, title: String, items: List<OnlineItem>,
    onSong: (SongEntity) -> Unit, onSeeAll: (() -> Unit)? = null, onOpen: (OnlineItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShelfHeader(title, onSeeAll)
        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(items, key = { _, it -> it.key }) { i, item ->
                Box(Modifier.staggerIn(i, offsetY = 0.dp, offsetX = 28.dp)) {
                    // One size per kind, the same on every shelf: songs a little smaller than albums and
                    // playlists, artists as round portraits.
                    val size = when (item) {
                        is OnlineItem.Track -> 140.dp
                        is OnlineItem.Artist -> 120.dp
                        else -> 156.dp
                    }
                    // Under "More from Ayra Starr" the artist's name on every card says nothing.
                    val sub = item.subtitle().takeUnless { title == "More from $it" }.orEmpty()
                    OnlineCard(vm, item, onLongClick = (item as? OnlineItem.Track)?.let { t -> { onSong(t.song) } }, size = size, subtitle = sub) { onOpen(item) }
                }
            }
        }
    }
}


// ---- Explore --------------------------------------------------------------------------------

@Composable
fun ExploreScreen(
    vm: MainViewModel,
    onMenu: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onDownloads: () -> Unit,
    onOpenCollection: (String) -> Unit,
    onSearch: () -> Unit,
    onShelf: (String) -> Unit = {},
) {
    val o = vm.onlineUi
    val c = P.colors
    val nav = LocalOnlineNav.current
    val ctx = LocalContext.current
    // Read once per visit to this page: the list below is not composable, so it cannot remember this itself.
    val hintClosed = remember { Hints.seen(ctx, "home") }
    val state by o.explore.collectAsStateWithLifecycle()
    val up by o.networkUp.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val offline by o.availableOffline.collectAsStateWithLifecycle()
    val downloads by o.downloads.collectAsStateWithLifecycle()
    val update by o.update.collectAsStateWithLifecycle()
    val moodIndex by o.moodIndex.collectAsStateWithLifecycle()
    val mood by o.mood.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Re-read when the app comes back, so the greeting can't go stale overnight (same as offline Home).
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hour = LocalTime.now().hour }
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val pastTitle by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }

    LaunchedEffect(Unit) { o.loadExplore() }
    // Auto refresh (see refreshExploreIfStale): on coming back to the app, and every 5 minutes while Home is open.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { o.refreshExploreIfStale() }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(5 * 60_000L)
            o.refreshExploreIfStale()
        }
    }
    LaunchedEffect(Unit) { vm.tabReselected.collect { if (it == "home") list.animateScrollToItem(0) } }

    fun play(songs: List<SongEntity>, i: Int, from: String) { vm.play(songs, i, from); onOpenNowPlaying() }
    val openItem: (OnlineItem) -> Unit = { open(vm, it, onOpenNowPlaying, nav) }
    val kairos = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS

    // The big card at the top of Home: a mix for this time of day, else what you played, else the Quick picks.
    val heroPart = remember(hour) { dayPart(hour) }
    val heroMix = remember(mixes, state) {
        listOf("daylist", "forgotten", "never", "onrepeat", "most", "favourites", "lastplayed", "recent", "quick")
            .firstNotNullOfOrNull { k -> mixes.firstOrNull { it.key == k }?.takeIf { it.songs.isNotEmpty() } }
            ?: (state as? ExploreState.Ready)?.shelves?.firstOrNull { it.style == ShelfStyle.PICKS }
                ?.items?.filterIsInstance<OnlineItem.Track>()?.map { it.song }?.takeIf { it.isNotEmpty() }
                ?.let { Collection("picks", "Quick picks", "", it) }
    }
    // Stage: its own top, like its reference (greeting row, TRENDING, ARTISTS, the big mix card).
    val stage = P.style.template == com.skarif.kairos.data.AppTemplate.STAGE
    val ready = state as? ExploreState.Ready
    val trendShelf = if (stage) ready?.shelves?.let { sh ->
        sh.firstOrNull { it.key == "charts" && it.items.isNotEmpty() } ?: sh.firstOrNull { it.style == ShelfStyle.CARDS && it.items.isNotEmpty() }
    } else null
    val artistShelf = if (stage) ready?.shelves?.firstOrNull { it.style == ShelfStyle.ARTISTS && it.items.isNotEmpty() } else null
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(bottom = 230.dp),
            // Kairos gives each section more air, so the shaped sections don't crowd each other.
            verticalArrangement = Arrangement.spacedBy(if (kairos) 34.dp else 24.dp),
        ) {
            if (stage) item(key = "header") {
                val part = remember(hour) { when (hour) { in 5..11 -> "morning"; in 12..16 -> "afternoon"; in 17..21 -> "evening"; else -> "night" } }
                StageHomeTop(
                    vm, part, trendShelf, artistShelf, if (moodIndex < 0) heroMix else null, onMenu, onSearch, onOpenNowPlaying,
                    onItem = { shelf, item ->
                        if (item is OnlineItem.Track) {
                            val tracks = shelf.items.filterIsInstance<OnlineItem.Track>().map { it.song }
                            play(tracks, tracks.indexOf(item.song).coerceAtLeast(0), shelf.title)
                        } else openItem(item)
                    },
                    onSeeAll = { onShelf(it) },
                    onMix = { m -> if (m.key == "picks") onShelf("picks") else onOpenCollection(m.key) },
                    onPlayMix = { m -> play(m.songs, 0, m.title) },
                ) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillGroup(
                            listOf(-1) + EXPLORE_MOODS.indices, moodIndex.coerceAtLeast(-1),
                            { if (it < 0) "For you" else EXPLORE_MOODS[it].first },
                            { i -> if (i < 0) { if (moodIndex >= 0) o.selectMood(moodIndex) } else o.selectMood(i) },
                        )
                    }
                }
            } else item(key = "header") {
                TabHeader(
                    "Home",
                    left = { chip -> CircleButton(Ic.Menu, "Menu", onMenu, container = chip, content = c.text) },
                    right = { chip ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // While Home updates (by hand or on its own) the refresh button turns, instead of
                            // a "Updating..." line that pushed the whole page down and back.
                            val busy = (state as? ExploreState.Ready)?.refreshing == true || state is ExploreState.Loading
                            val spin = remember { Animatable(0f) }
                            LaunchedEffect(busy) {
                                if (busy) while (true) { spin.animateTo(spin.value + 360f, tween(900, easing = LinearEasing)) }
                                else spin.animateTo(kotlin.math.ceil(spin.value / 360f) * 360f, tween(300))
                            }
                            Box(Modifier.graphicsLayer { rotationZ = spin.value }) {
                                CircleButton(Ic.Refresh, if (busy) "Updating Home" else "Refresh Home", { if (!busy) o.loadExplore(force = true) }, container = chip, content = c.text)
                            }
                            CircleButton(Ic.Search, "Search", onSearch, container = chip, content = c.text)
                        }
                    },
                    pull = { 0f },
                ) {
                        val part = remember(hour) { when (hour) { in 5..11 -> "morning"; in 12..16 -> "afternoon"; in 17..21 -> "evening"; else -> "night" } }
                    DoodleTitle(mixedHeadline("Good " to false, part to true))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillGroup(
                            listOf(-1) + EXPLORE_MOODS.indices, moodIndex.coerceAtLeast(-1),
                            { if (it < 0) "For you" else EXPLORE_MOODS[it].first },
                            { i -> if (i < 0) { if (moodIndex >= 0) o.selectMood(moodIndex) } else o.selectMood(i) },
                            icon = { if (it < 0) Ic.Discover else null },
                        )
                    }
                }
            }
            if (!stage && moodIndex < 0 && heroMix != null) item(key = "hero") {
                RightNowCard(
                    vm, heroMix, heroPart, Modifier.staggerIn(0, offsetY = 20.dp, startScale = 0.96f, motion = settings.seekMotion).padding(horizontal = 18.dp),
                    onOpen = { if (heroMix.key == "picks") onShelf("picks") else onOpenCollection(heroMix.key) },
                    onPlay = { play(heroMix.songs, 0, heroMix.title) },
                )
            }
                // The tip sits after the first shelves, so a new user sees music before anything else. Once it has
                // been closed it is not in the list at all (it used to leave an empty gap).
                fun hint() {
                    if (hintClosed) return
                    item(key = "hint") {
                        HintCard(
                            "home", "This is Home",
                            listOf(
                                "Quick picks, Jump back in and Made for you come from what you play, streamed or on this phone.",
                                "The chips under the greeting switch Home to one mood — hold any song for more.",
                            ),
                        )
                    }
                }
            (update as? UpdateState.Available)?.let { u ->
                item(key = "update") {
                    Banner("Kairos Music ${u.version} is out", "Fixes and new features. Installs over this version.") {
                        Pill("Update", { o.showUpdate() }, accent = true)
                    }
                }
            }
            if (!up) item(key = "offline") {
                Banner(
                    "You're offline",
                    if (offline.isEmpty()) "Download songs (hold one, then Download) to play them without a connection."
                    else "${offline.size} ${if (offline.size == 1) "song plays" else "songs play"} without a connection.",
                )
            }
            // Streamed songs still in the cache also play offline.
            val downloadedIds = downloads.mapTo(HashSet()) { it.id }
            val cachedOnly = offline.filter { s -> s.id !in downloadedIds }
            if (!up && cachedOnly.isNotEmpty()) item(key = "saved") {
                CardShelf(vm, "Also saved on this phone", cachedOnly.map(OnlineItem::Track), { actionsFor = it }) { item ->
                    (item as? OnlineItem.Track)?.let { t -> play(cachedOnly, cachedOnly.indexOf(t.song), "Saved on this phone") }
                }
            }
            // What's yours, streamed or on this phone: works offline, so it never waits for the network.
            fun yours() {
                val lastPlayed = mixes.firstOrNull { it.key == "lastplayed" }?.songs.orEmpty().take(20)
                if (lastPlayed.isNotEmpty()) item(key = "recent") {
                    if (kairos) BigShelf(vm, "Jump back in", lastPlayed, { actionsFor = it }, { onOpenCollection("lastplayed") }) { i -> play(lastPlayed, i, "Recently played") }
                    else CardShelf(vm, "Jump back in", lastPlayed.map(OnlineItem::Track), { actionsFor = it }, { onOpenCollection("lastplayed") }) { item ->
                        (item as? OnlineItem.Track)?.let { t -> play(lastPlayed, lastPlayed.indexOf(t.song), "Recently played") }
                    }
                }
                if (downloads.isNotEmpty()) item(key = "downloads") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShelfHeader("Your downloads", onDownloads)
                        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(downloads.take(20), key = { _, s -> "dl${s.id}" }) { i, s ->
                                    Box(Modifier.staggerIn(i, offsetY = 0.dp, offsetX = 28.dp, motion = settings.seekMotion)) {
                                        OnlineCard(vm, OnlineItem.Track(s), onLongClick = { actionsFor = s }, size = 140.dp) { play(downloads, i, "Downloads") }
                                }
                            }
                        }
                    }
                }
                // Not the ones already on Home: Jump back in, and the big card at the top.
                val own = mixes.filter { it.songs.isNotEmpty() && it.key != "lastplayed" && it.key != heroMix?.key }.take(10)
                if (own.isNotEmpty()) item(key = "mixes") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShelfHeader("Made for you")
                        ListTiles(vm, own, onOpenCollection)
                    }
                }
            }
            if (moodIndex >= 0) {
                when (val m = mood) {
                    is Loadable.Ready -> {
                        if (m.value.playlists.isNotEmpty()) item(key = "mood-lists") {
                            CardShelf(vm, "${m.value.label} playlists", m.value.playlists, { }, onOpen = openItem)
                        }
                        if (m.value.songs.isNotEmpty()) {
                            item(key = "mood-songs-h") {
                                ShelfHeader("${m.value.label} songs") {
                                    CircleButton(Ic.Shuffle, "Shuffle ${m.value.label} songs", { vm.shuffle(m.value.songs, from = m.value.label); onOpenNowPlaying() }, size = 40.dp, container = c.text, content = c.bg)
                                }
                            }
                            itemsIndexed(m.value.songs, key = { _, s -> "ms${s.id}" }) { i, s ->
                                Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp, motion = settings.seekMotion)) {
                                SongRow(s, s.id == nowSongId, vm, onLongClick = { actionsFor = s }) { play(m.value.songs, i, m.value.label) }
                                }
                            }
                        }
                    }
                    is Loadable.Failed -> item(key = "mood-fail") { Status(m.message, "Try again" to { o.retryMood() }) }
                    else -> items(2, key = { "mood-sk$it" }) { SkeletonShelf() }
                }
            } else {
                when (val st = state) {
                    ExploreState.Loading -> { yours(); hint(); items(3, key = { "sk$it" }) { SkeletonShelf() } }
                    is ExploreState.Failed -> {
                        yours()
                        hint()
                        if (up || offline.isEmpty()) item(key = "fail") { Status(st.message, "Try again" to { o.loadExplore(force = true) }) }
                    }
                    is ExploreState.Ready -> {
                        st.shelves.forEachIndexed { i, shelf ->
                            // Stage shows these two in its top already.
                            if (shelf === trendShelf || shelf === artistShelf) { if (i == 0) { yours(); hint() }; return@forEachIndexed }
                            item(key = "shelf:${shelf.key}") {
                                Box(Modifier.staggerIn(i + 1, offsetY = 22.dp, motion = settings.seekMotion)) {
                                val tracks = shelf.items.filterIsInstance<OnlineItem.Track>().map { it.song }
                                val openShelfItem: (OnlineItem) -> Unit = { item ->
                                    if (item is OnlineItem.Track) play(tracks, tracks.indexOf(item.song).coerceAtLeast(0), shelf.title) else openItem(item)
                                }
                                when {
                                    // Kairos: each section shaped by what it holds (docs/mockups/home-sections.html).
                                    kairos && shelf.key.startsWith("more:") ->
                                        ArtistPanel(vm, shelf, { actionsFor = it }, { onShelf(shelf.key) }, openShelfItem) { if (tracks.isNotEmpty()) play(tracks, 0, shelf.title) }
                                    kairos && shelf.key == "artists" -> ArtistCircles(vm, shelf, { onShelf(shelf.key) }, openShelfItem)
                                    kairos && shelf.key == "new" -> PosterShelf(vm, shelf, { actionsFor = it }, { onShelf(shelf.key) }, openShelfItem)
                                    kairos && shelf.key == "charts" -> ChartPanel(vm, shelf, { actionsFor = it }, { onShelf(shelf.key) }, openShelfItem)
                                    kairos && shelf.key == "lists" -> DeckShelf(vm, shelf, { onShelf(shelf.key) }, openShelfItem)
                                    shelf.style == ShelfStyle.PICKS -> PicksShelf(vm, shelf, nowSongId, { actionsFor = it }, { onShelf(shelf.key) }) { songs, at -> play(songs, at, shelf.title) }
                                    // A song in a shelf plays the shelf from that song, like "See all" and Quick picks do.
                                    else -> CardShelf(vm, shelf.title, shelf.items, { actionsFor = it }, { onShelf(shelf.key) }) { item ->
                                        if (item is OnlineItem.Track) {
                                            val tracks = shelf.items.filterIsInstance<OnlineItem.Track>().map { it.song }
                                            play(tracks, tracks.indexOf(item.song).coerceAtLeast(0), shelf.title)
                                        } else openItem(item)
                                    }
                                }
                                }
                            }
                            // Your own music sits right after Quick picks.
                            if (i == 0) { yours(); hint() }
                        }
                    }
                }
            }
        }
        CompactTitleBar(
            "Home", pastTitle,
            left = { BarButton(Ic.Menu, "Menu", onMenu) },
            right = { BarButton(Ic.Search, "Search", onSearch) },
        ) { scope.launch { list.animateScrollToItem(0) } }
    }
    actionsFor?.let { s -> SongActionsDialog(vm, s, onOpenAlbum = {}) { actionsFor = null } }
}

@Composable
private fun Banner(title: String, text: String, action: (@Composable () -> Unit)? = null) {
    val c = P.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp)
            .cardSurface(Radius.item)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = T.title, color = c.text)
            Text(text, style = T.small, color = c.muted)
        }
        action?.invoke()
    }
}

// ---- Search ---------------------------------------------------------------------------------

/**
 * The online part of Search: kinds, suggestions and paged results. Drawn inside Search's grid,
 * each item spanning both columns.
 */
fun LazyGridScope.onlineSearchItems(
    vm: MainViewModel,
    results: OnlineResults,
    suggestions: List<String>,
    query: String,
    nowId: Long?,
    favs: Set<Long>,
    onSuggestion: (String) -> Unit,
    onSong: (SongEntity) -> Unit,
    onOpen: (OnlineItem) -> Unit,
) {
    val full: (LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
    val fresh = suggestions.filterNot { it.equals(query.trim(), true) }
    if (fresh.isNotEmpty()) item(span = full, key = "o-sugg") {
        ShelfRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(fresh, key = { "sg$it" }) { s -> Pill(s, { onSuggestion(s) }, icon = Ic.Search) }
        }
    }
    when {
        results.error != null -> item(span = full, key = "o-err") { Status(results.error, "Try again" to { vm.onlineUi.retrySearch() }) }
        results.items.isEmpty() && results.loading -> items(4, span = { full() }, key = { "o-sk$it" }) { SkeletonRow() }
        results.items.isEmpty() && results.query.isNotBlank() -> item(span = full, key = "o-none") {
            EmptyState(Ic.Search, "No results for \"${results.query}\"", "Check the spelling, or try an artist, album or another kind of result.")
        }
        else -> {
            val tracks = results.items.filterIsInstance<OnlineItem.Track>().map { it.song }
            results.items.forEachIndexed { i, item ->
                item(span = full, key = "o-${item.key}", contentType = if (item is OnlineItem.Track) "song" else "page") {
                    if (i >= results.items.size - 6) LaunchedEffect(results.items.size) { vm.onlineUi.loadMore() }
                    when (item) {
                        is OnlineItem.Track -> SongRow(item.song, item.song.id == nowId, vm, favourite = item.song.id in favs, sayOnline = false, onLongClick = { onSong(item.song) }) {
                            onOpen(item)
                        }
                        else -> OnlinePageRow(vm, item) { onOpen(item) }
                    }
                }
            }
            if (results.loading) item(span = full, key = "o-more") { SkeletonRow() }
            if (tracks.size > 1 && results.kind == OnlineKind.SONGS) item(span = full, key = "o-hint") {
                Text("Tap a song to play it with its radio.", Modifier.padding(horizontal = 18.dp), style = T.small, color = P.colors.muted)
            }
        }
    }
}

@Composable
internal fun SkeletonRow() {
    val c = P.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).skeletonPulse(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(52.dp).clip(Shapes.art).background(c.tint))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(180.dp, 14.dp).clip(RoundedCornerShape(6.dp)).background(c.tint))
            Box(Modifier.size(110.dp, 12.dp).clip(RoundedCornerShape(6.dp)).background(c.tint))
        }
    }
}

// ---- Album, playlist and artist pages -------------------------------------------------------

// ---- Album and playlist pages from the streaming side are CollectionScreen ("remote:<id>"). ----


/** What the download actions need for one list of online songs. */
internal data class DownloadState(
    val have: Int, val total: Int, val going: Int, val onPhone: Int,
    /** Songs finished plus the part-way fraction of the ones still going, over the total: the progress ring's sweep. */
    val progress: Float,
    val onDownload: () -> Unit, val onCancel: () -> Unit, val onSaveToPhone: () -> Unit,
)

/** Download state for a list of online songs, shared by the icon actions and the artist's round button. */
@Composable
internal fun downloadState(vm: MainViewModel, songs: List<SongEntity>): DownloadState {
    val done by vm.onlineUi.downloadedIds.collectAsStateWithLifecycle()
    val videoDone by vm.onlineUi.downloadedVideoIds.collectAsStateWithLifecycle()
    val busy by vm.onlineUi.downloading.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val mode = if (settings.rememberDownloadChoice) settings.downloadMode else DownloadMode.AUDIO_ONLY
    val phone by vm.onlineUi.savedToPhoneIds.collectAsStateWithLifecycle()
    val videoPhone by vm.onlineUi.videoToPhoneIds.collectAsStateWithLifecycle()
    val have = when (mode) {
        DownloadMode.SAVE_TO_PHONE -> songs.count { it.id in phone }
        DownloadMode.SAVE_VIDEO_TO_PHONE -> songs.count { it.id in videoPhone }
        DownloadMode.AUDIO_ONLY -> songs.count { it.id in done }
        DownloadMode.AUDIO_VIDEO -> songs.count { it.id in done && it.id in videoDone }
    }
    // Finished songs count whole; a song still going counts its part-way fraction.
    val progress = if (songs.isEmpty()) 0f else ((have + songs.sumOf { (busy[it.id] ?: 0f).toDouble() }) / songs.size).toFloat().coerceIn(0f, 1f)
    return DownloadState(
        have = have, total = songs.size, going = songs.count { it.id in busy },
        progress = progress,
        onPhone = songs.count { it.id in phone },
        onDownload = { if (have < songs.size) vm.onlineUi.download(songs) },
        onCancel = { songs.filter { it.id in busy }.forEach(vm.onlineUi::cancelDownload) },
        // Save to phone writes M4A files into the phone's Music/Kairos folder; Download
        // keeps the songs inside Kairos for offline listening. The names say where they go.
        onSaveToPhone = { vm.onlineUi.saveToPhone(songs) },
    )
}

/** Download and Save to Music as small icon actions (one row, same place the two pills were). */
@Composable
internal fun DownloadActions(vm: MainViewModel, songs: List<SongEntity>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { DownloadCoverActions(vm, songs) }
}

/** The Download and Save to Music icon actions, for a row that has others too (Like, Copy). */
@Composable
internal fun RowScope.DownloadCoverActions(vm: MainViewModel, songs: List<SongEntity>) {
    val dl = downloadState(vm, songs)
    val settings by vm.settings.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf(false) }
    // One Download action: while it runs, tap stops it; otherwise the choice sheet (Audio, Audio +
    // video, Save to phone, remove), or straight to the remembered choice. Save to Music was a second
    // button beside it that did one of those same three things.
    CoverAction(
        if (dl.have == dl.total) Ic.Check else if (dl.going > 0) Ic.Close else Ic.DownArrow,
        if (dl.have == dl.total) "Downloaded" else if (dl.going > 0) "Downloading" else "Download",
        {
            when {
                dl.going > 0 -> dl.onCancel()
                dl.have < dl.total && settings.rememberDownloadChoice -> dl.onDownload()
                else -> sheet = true
            }
        },
        modifier = Modifier.weight(1f), selected = dl.have == dl.total,
        progress = if (dl.going > 0) dl.progress else null,
    )
    if (sheet) DownloadSheet(vm, songs) { sheet = false }
}

/** Every downloaded song: plays with no connection. */
@Composable
fun DownloadsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenNowPlaying: () -> Unit) {
    val c = P.colors
    val downloads by vm.onlineUi.downloads.collectAsStateWithLifecycle()
    val busy by vm.onlineUi.downloading.collectAsStateWithLifecycle()
    val going by vm.onlineUi.downloadingSongs.collectAsStateWithLifecycle()
    val bytes by vm.onlineUi.downloadBytes.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    val withVideo by vm.onlineUi.downloadedVideoIds.collectAsStateWithLifecycle()
    val videosOnPhone by vm.onlineUi.videoToPhoneIds.collectAsStateWithLifecycle()
    // Songs saved to the phone (M4A files in Music/Kairos), as the library sees them.
    val library by vm.songs.collectAsStateWithLifecycle()
    val onPhone = remember(library) {
        val dir = "${android.os.Environment.DIRECTORY_MUSIC}/${com.skarif.kairos.data.PhoneSaver.FOLDER}"
        library.filter { !it.isOnline && it.folder.trimEnd('/').equals(dir, ignoreCase = true) }.sortedByDescending { it.dateAddedSec }
    }
    // Overall progress of the current batch. Finished songs leave the busy map, so the biggest
    // the queue has been is remembered, and the bar counts finished songs as full.
    var peak by remember { mutableStateOf(0) }
    LaunchedEffect(busy.size) { peak = if (busy.isEmpty()) 0 else maxOf(peak, busy.size) }
    val batch = maxOf(peak, busy.size)
    val finished = batch - busy.size
    val overall = if (batch == 0) 0f else ((finished + busy.values.sum()) / batch).coerceIn(0f, 1f)
    // One kind at a time, picked at the top: inside Kairos, M4A files on the phone, or with video.
    var kind by rememberSaveable { mutableStateOf(0) }
    val kinds = listOf("In Kairos", "On phone", "Videos")
    val shown = when (kind) {
        0 -> downloads
        1 -> onPhone
        else -> remember(downloads, withVideo) { downloads.filter { it.id in withVideo } }
    }
    val list = rememberLazyListState()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline("Your " to false, "downloads" to true), onBack, name = "Downloads") {
                    HintCard(
                        "downloads", "Download or Save to phone?",
                        listOf(
                            "Audio only keeps the song inside Kairos for offline music. Audio + video also saves the matched music video for offline video playback.",
                            "Save to phone makes an M4A audio file in Music/Kairos that any app can play. It appears in your phone library.",
                            "On a song: ↓ download · ring = downloading (tap to cancel) · ✓ = saved for the selected option.",
                            "Choose an option from the ↓ button. Turn on Remember my choice there (or in Settings > Online) to skip the choice next time. Tap ✓ to save a song another way or remove it.",
                        ),
                        inset = 0.dp,
                    )
                    Text(
                        "${downloads.size} in Kairos (${bytes / 1_048_576} MB) · ${onPhone.size} on phone · ${downloads.count { it.id in withVideo } + videosOnPhone.size} videos",
                        style = T.body, color = c.muted,
                    )
                    Segmented(kinds, kind, { kind = it }, Modifier.fillMaxWidth())
                    if (going.isNotEmpty()) Column(
                        Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Downloading ${minOf(finished + 1, batch)} of $batch · ${(overall * 100).toInt()}%",
                            style = T.title, color = c.text,
                        )
                        ShareBar(overall, c.accent)
                    }
                    if (shown.isNotEmpty()) PlayActionsRow(
                        { vm.play(shown, 0, kinds[kind]); onOpenNowPlaying() },
                        { vm.shuffle(shown, from = kinds[kind]); onOpenNowPlaying() },
                    )
                }
            }
            if (going.isNotEmpty()) {
                item(key = "going-h") {
                    SectionTitle(
                        "Downloading", action = if (going.size > 1) "Cancel all" else null,
                        onAction = { going.forEach(vm.onlineUi::cancelDownload) }, count = going.size,
                    )
                }
                items(going, key = { "g${it.id}" }) { s ->
                    Box(Modifier.animateItem()) { DownloadingRow(vm, s, busy[s.id] ?: 0f) }
                }
            }
            item(key = "kind-h") {
                Column(Modifier.padding(top = 8.dp)) {
                    SectionTitle(
                        kinds[kind], count = shown.size,
                        action = if (kind == 0 && downloads.isNotEmpty()) "Remove all" else null, onAction = { confirmRemove = true },
                    )
                    Text(
                        when (kind) {
                            0 -> "Offline inside the app, with cover and lyrics. They stay until you remove them."
                            1 -> "M4A files in Music/${com.skarif.kairos.data.PhoneSaver.FOLDER}, with cover and lyrics, that any app can play"
                            else -> "Songs kept in Kairos with their music video, for Video mode offline" +
                                if (videosOnPhone.isNotEmpty()) ". ${videosOnPhone.size} more saved as MP4 in Movies/${com.skarif.kairos.data.PhoneSaver.FOLDER}: open those in your gallery." else "."
                        },
                        Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted,
                    )
                }
            }
            if (shown.isEmpty()) item(key = "kind-empty") {
                EmptyState(
                    if (kind == 2) Ic.Video else Ic.DownArrow, "Nothing here yet",
                    when (kind) {
                        0 -> "Hold an online song and tap Download, or use Download on an album or playlist."
                        1 -> "Choose Save to phone from a song's Download button."
                        else -> "Choose Audio + video from a song's Download button."
                    },
                )
            }
            itemsIndexed(shown, key = { _, s -> "k$kind-${s.id}" }) { i, s ->
                Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) {
                    SongRow(s, s.id == nowSongId, vm, favourite = s.id in favs, sayOnline = false, onLongClick = { actionsFor = s }) {
                        vm.play(shown, i, kinds[kind]); onOpenNowPlaying()
                    }
                }
            }
        }
        CompactTitleBar("Downloads", list)
    }
    actionsFor?.let { s -> SongActionsDialog(vm, s, onOpenAlbum = {}) { actionsFor = null } }
    if (confirmRemove) ConfirmDialog(
        "Remove all downloads?",
        "${downloads.size} songs will need a connection again. Favourites and playlists keep them. Files saved to the phone stay.",
        confirm = "Remove", dismiss = "Keep",
        onConfirm = { vm.onlineUi.removeAllDownloads(); confirmRemove = false }, onDismiss = { confirmRemove = false },
    )
}

/** A song that is waiting or downloading: cover, title, a progress bar with its percentage, and a cancel button. */
@Composable
private fun DownloadingRow(vm: MainViewModel, song: SongEntity, progress: Float) {
    val c = P.colors
    val pct = (progress * 100).toInt()
    val status = if (progress <= 0f) "Waiting" else "$pct%"
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${song.title}, ${if (progress <= 0f) "waiting to download" else "$pct percent downloaded"}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SongArt(vm, song, 46.dp, corner = 14.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(song.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(song.artist, Modifier.weight(1f, fill = false), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(status, style = T.smallStrong, color = if (progress <= 0f) c.muted else c.accent)
            }
            ShareBar(progress, c.accent, height = 4.dp)
        }
        CircleButton(Ic.Close, "Cancel download of ${song.title}", { vm.onlineUi.cancelDownload(song) }, size = 40.dp, container = c.tint, content = c.text)
    }
}

/**
 * The visible download button for an online song: an arrow, then a ring filling while it
 * downloads (tap to cancel), then a tick. Reads progress through derivedStateOf, so a list of
 * these redraws only the row whose number changed.
 */
@Composable
fun DownloadButton(
    vm: MainViewModel, song: SongEntity, size: Dp = 40.dp,
    container: Color = Color.Transparent,
    content: Color = P.colors.muted,
    iconSize: Dp = size * 0.45f,
) {
    val o = vm.onlineUi
    val marks = o.downloadMarks.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val progress by remember(song.id) { derivedStateOf { marks.value.busy[song.id] } }
    val done by remember(song.id, settings.downloadMode, settings.rememberDownloadChoice) { derivedStateOf {
        when (if (settings.rememberDownloadChoice) settings.downloadMode else DownloadMode.AUDIO_ONLY) {
            DownloadMode.SAVE_TO_PHONE -> song.id in marks.value.phone
            DownloadMode.SAVE_VIDEO_TO_PHONE -> song.id in marks.value.videoPhone
            DownloadMode.AUDIO_ONLY -> song.id in marks.value.done || song.id in marks.value.phone
            DownloadMode.AUDIO_VIDEO -> song.id in marks.value.done && song.id in marks.value.video
        }
    } }
    var showChoice by remember(song.id) { mutableStateOf(false) }
    val accent = P.colors.accent
    val ring by animateFloatAsState(progress ?: 0f, animTween(350, easing = LinearEasing), label = "dlRing")

    Box(contentAlignment = Alignment.Center) {
        CircleButton(
            when { progress != null -> Ic.Close; done -> Ic.Check; else -> Ic.DownArrow },
            when { progress != null -> "Cancel download"; done -> "Download options"; else -> "Download" },
            {
                when {
                    progress != null -> o.cancelDownload(song)
                    // Already saved: the sheet, to save it another way or remove it.
                    done -> showChoice = true
                    settings.rememberDownloadChoice -> o.download(listOf(song), settings.downloadMode)
                    else -> showChoice = true
                }
            },
            modifier = Modifier.downloadRing(if (progress != null) ring else null, accent),
            size = size, container = container, content = if (done && progress == null) accent else content, iconSize = iconSize,
        )
    }

    if (showChoice) DownloadSheet(vm, listOf(song)) { showChoice = false }
}

/**
 * What to save, for one song or a whole list: the app's usual sheet (it was a dialog of three
 * pills). Each way says where the music ends up; one that's already done for every song is ticked.
 * "Remember my choice" makes the Download button use it straight away next time. When something
 * is saved already it can be removed here, and a download that's running can be stopped.
 */
@Composable
internal fun DownloadSheet(vm: MainViewModel, songs: List<SongEntity>, onDismiss: () -> Unit) {
    val o = vm.onlineUi
    val c = P.colors
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by o.downloadedIds.collectAsStateWithLifecycle()
    val video by o.downloadedVideoIds.collectAsStateWithLifecycle()
    val phone by o.savedToPhoneIds.collectAsStateWithLifecycle()
    val videoPhone by o.videoToPhoneIds.collectAsStateWithLifecycle()
    val busy by o.downloading.collectAsStateWithLifecycle()
    var remember by remember { mutableStateOf(settings.rememberDownloadChoice) }
    val all = songs.isNotEmpty()
    val audioDone = all && songs.all { it.id in done }
    val videoDone = all && songs.all { it.id in done && it.id in video }
    val phoneDone = all && songs.all { it.id in phone }
    val videoPhoneDone = all && songs.all { it.id in videoPhone }
    val going = songs.filter { it.id in busy }
    val anySaved = songs.any { it.id in done }
    fun pick(mode: DownloadMode) {
        vm.updateSettings { it.copy(downloadMode = mode, rememberDownloadChoice = remember) }
        o.download(songs, mode)
    }
    val one = songs.singleOrNull()
    ActionSheet(
        title = if (one != null) one.title else "Download ${songs.size} songs",
        subtitle = if (one != null) one.artist else "Choose how to keep them",
        art = {
            if (one != null) SongArt(vm, one, 52.dp, corner = 12.dp)
            else Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(c.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(Ic.DownArrow, null, tint = c.accent, modifier = Modifier.size(24.dp))
            }
        },
        groups = listOfNotNull(
            listOf(
                SheetAction(
                    "Audio", Ic.Music, selected = audioDone,
                    subtitle = if (audioDone) "Saved: plays with no connection" else "Inside Kairos, plays with no connection",
                ) { if (!audioDone) pick(DownloadMode.AUDIO_ONLY) },
                SheetAction(
                    "Audio + video", Ic.Video, selected = videoDone,
                    subtitle = if (videoDone) "Saved, with the music video" else "Also the music video, for Video mode offline",
                ) { if (!videoDone) pick(DownloadMode.AUDIO_VIDEO) },
                SheetAction(
                    "Save to phone", Ic.Folder, selected = phoneDone,
                    subtitle = if (phoneDone) "In Music/Kairos as M4A" else "An M4A file in Music/Kairos that any app can play",
                ) { if (!phoneDone) pick(DownloadMode.SAVE_TO_PHONE) },
                SheetAction(
                    "Save video to phone", Ic.Video, selected = videoPhoneDone,
                    subtitle = if (videoPhoneDone) "In Movies/Kairos as MP4" else "The music video as an MP4 in Movies/Kairos",
                ) { if (!videoPhoneDone) pick(DownloadMode.SAVE_VIDEO_TO_PHONE) },
            ),
            listOf(
                SheetAction(
                    "Remember my choice", if (remember) Ic.Check else null, selected = remember, keepOpen = true,
                    subtitle = "The Download button uses it at once next time. Change it in Settings > Online",
                ) { remember = !remember },
            ),
            listOfNotNull(
                if (going.isNotEmpty()) SheetAction(if (going.size == 1) "Stop downloading" else "Stop ${going.size} downloads", Ic.Close) { going.forEach(o::cancelDownload) } else null,
                if (anySaved) SheetAction(if (one != null) "Remove download" else "Remove downloads", Ic.Trash, destructive = true) {
                    songs.filter { it.id in done }.forEach(o::removeDownload)
                } else null,
            ).takeIf { it.isNotEmpty() },
        ),
        onDismiss = onDismiss,
    )
}

/**
 * "A new version is out": what's new, and Update, which downloads and installs it in place.
 * Shown once per version; "Later" leaves only the banner on Home and the line in Settings.
 */
@Composable
fun UpdateDialog(vm: MainViewModel) {
    val o = vm.onlineUi
    val c = P.colors
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val update by o.update.collectAsStateWithLifecycle()
    val skipped by o.skippedUpdate.collectAsStateWithLifecycle()
    val status by SelfUpdate.status.collectAsStateWithLifecycle()
    // A "remind me" time that has passed brings the popup back.
    LaunchedEffect(Unit) { o.liftSnoozeIfDue() }
    val u = update as? UpdateState.Available ?: return
    val busy = status is SelfUpdate.Status.Downloading || status is SelfUpdate.Status.Installing
    // Hidden while it downloads: it carries on, and installs when it's done.
    val reopened by o.updateReopened.collectAsStateWithLifecycle()
    var hidden by remember(u.version, reopened) { mutableStateOf(false) }
    var later by remember(u.version) { mutableStateOf(false) }
    if (!busy && skipped == u.version) return
    if (busy && hidden) return
    // Coming back from "Install unknown apps" settings with the permission granted: carry on.
    var waitingForPermission by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(waitingForPermission) {
        if (!waitingForPermission) return@LaunchedEffect
        lifecycle.currentStateFlow.collect { st ->
            if (st == Lifecycle.State.RESUMED && SelfUpdate.canInstall(ctx)) {
                waitingForPermission = false
                o.installUpdate()
            }
        }
    }
    KairosDialog(
        onDismissRequest = { if (busy) hidden = true else o.skipUpdate(u.version) },
        containerColor = c.sheet,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.tint), contentAlignment = Alignment.Center) {
                    Icon(Ic.DownArrow, null, tint = c.accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("UPDATE AVAILABLE", style = T.kicker, color = c.muted)
                    Text("Kairos Music ${u.version}", style = T.h2, color = c.text)
                    if (o.appVersion.isNotBlank()) Text("You have ${o.appVersion}", style = T.small, color = c.muted)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // The notes scroll inside their own box (capped at 320 dp), so a long list can't push the
                // progress bar and status below it out of the popup.
                Column(
                    Modifier.weight(1f, fill = false).heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (u.notes.isNotEmpty()) {
                        var all by remember { mutableStateOf(false) }
                        Text("What's new", style = T.title, color = c.text)
                        (if (all) u.notes else u.notes.take(UPDATE_NOTES_SHOWN)).forEach { note -> UpdateNote(note, full = all) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(if (all) "Show less" else if (u.notes.size > UPDATE_NOTES_SHOWN) "Show all ${u.notes.size}" else "Show more", { all = !all }, small = true)
                            Pill("On GitHub", { uri.openUri(u.url) }, small = true, icon = Ic.Chevron)
                        }
                    } else Text("Fixes and improvements.", style = T.body, color = c.muted)
                }
                when (val st = status) {
                    is SelfUpdate.Status.Downloading -> {
                        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Downloading", Modifier.weight(1f), style = T.smallStrong, color = c.text)
                                Text("${(st.progress * 100).toInt()}%", style = T.num, color = c.text)
                            }
                            SmoothProgressBar(st.progress)
                            if (st.total > 0) Text(
                                String.format("%.1f of %.1f MB", st.done / 1_048_576.0, st.total / 1_048_576.0),
                                style = T.small, color = c.muted,
                            )
                        }
                    }
                    SelfUpdate.Status.Installing -> Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Installing", style = T.smallStrong, color = c.text)
                        SmoothProgressBar(null)
                        Text("Kairos closes for a moment and the notification opens it again.", style = T.small, color = c.muted)
                    }
                    is SelfUpdate.Status.Failed -> Text(st.message, style = T.small, color = c.accent)
                    else -> if (later) {
                        // Later: when to ask again.
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Remind me", style = T.smallStrong, color = c.text)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill("Tomorrow", { o.snoozeUpdate(24L * 3600_000) }, small = true, icon = Ic.Clock)
                                Pill("In a week", { o.snoozeUpdate(7L * 24 * 3600_000) }, small = true)
                            }
                            Pill("Skip ${u.version}", { o.skipUpdate(u.version) }, small = true, icon = Ic.Close)
                            Text("Skipped, it stays on the Home banner and in Settings > About; a newer version asks again.", style = T.small, color = c.muted)
                        }
                    } else Text(
                        if (SelfUpdate.canInstall(ctx)) "Installs right here, over this version. Your music, playlists and settings stay."
                        else "The first time, Android asks you to let Kairos install updates. After that, updates install in one tap.",
                        style = T.small, color = c.muted,
                    )
                }
            }
        },
        confirmButton = {
            if (status is SelfUpdate.Status.Downloading) Pill("Hide", { hidden = true })
            else if (!busy) Pill(if (status is SelfUpdate.Status.Failed) "Try again" else "Update now", {
                when {
                    u.apkUrl == null -> uri.openUri(u.url)
                    !SelfUpdate.canInstall(ctx) -> {
                        waitingForPermission = true
                        runCatching { ctx.startActivity(SelfUpdate.permissionIntent(ctx)) }
                    }
                    else -> o.installUpdate()
                }
            }, accent = true, icon = Ic.DownArrow)
        },
        dismissButton = {
            when {
                status is SelfUpdate.Status.Downloading -> Pill("Cancel", { o.cancelUpdate() })
                !busy -> Pill(if (later) "Back" else "Later", { later = !later })
            }
        },
    )
}

private const val UPDATE_NOTES_SHOWN = 5

/**
 * One line of release notes. Notes are written "Area: what changed", so the area is set in bold
 * and the rest follows; folded to three lines until "Show all".
 */
@Composable
private fun UpdateNote(note: String, full: Boolean) {
    val c = P.colors
    val cut = note.indexOf(": ").takeIf { it in 1..40 }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(c.accent))
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                if (cut != null) {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = c.text, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
                    append(note.substring(0, cut)); pop()
                    append(" "); append(note.substring(cut + 2))
                } else append(note)
            },
            Modifier.weight(1f), style = T.body, color = c.muted,
            maxLines = if (full) Int.MAX_VALUE else 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** "See all" for a Home shelf: everything in it as a list. */
@Composable
fun ShelfScreen(vm: MainViewModel, key: String, onBack: () -> Unit, onOpenNowPlaying: () -> Unit) {
    val c = P.colors
    val nav = LocalOnlineNav.current
    val state by vm.onlineUi.explore.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    var actionsFor by remember { mutableStateOf<SongEntity?>(null) }
    val shelf = (state as? ExploreState.Ready)?.shelves?.firstOrNull { it.key == key }
    val songs = shelf?.items?.filterIsInstance<OnlineItem.Track>()?.map { it.song }.orEmpty()
    val list = rememberLazyListState()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "head") {
                PageHeader(AnnotatedString(shelf?.title ?: "Not available"), onBack, name = "Home", kicker = shelf?.subtitle) {
                    if (songs.size > 1) PlayActionsRow(
                        { vm.play(songs, 0, shelf?.title); onOpenNowPlaying() },
                        { vm.shuffle(songs, from = shelf?.title); onOpenNowPlaying() },
                    ) {
                        var sheet by remember { mutableStateOf(false) }
                        CircleButton(Ic.DownArrow, "Download all", { sheet = true }, container = if (c.dark) c.chip else c.card, content = c.text)
                        if (sheet) DownloadSheet(vm, songs) { sheet = false }
                    }
                    if (shelf == null) Text("Go back to Home and let it load first.", style = T.body, color = c.muted)
                }
            }
            shelf?.let { sh ->
                items(sh.items, key = { it.key }) { item ->
                    when (item) {
                        is OnlineItem.Track -> SongRow(item.song, item.song.id == nowSongId, vm, favourite = item.song.id in favs, onLongClick = { actionsFor = item.song }) {
                            vm.play(songs, songs.indexOf(item.song), sh.title); onOpenNowPlaying()
                        }
                        else -> OnlinePageRow(vm, item) { open(vm, item, onOpenNowPlaying, nav) }
                    }
                }
            }
        }
        CompactTitleBar(shelf?.title.orEmpty(), list)
    }
    actionsFor?.let { s -> SongActionsDialog(vm, s, onOpenAlbum = {}) { actionsFor = null } }
}

/** Paste a public Spotify, YouTube Music or Deezer playlist or album link; Kairos rebuilds it as one of your playlists. */
@Composable
fun PlaylistImportScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPlaylist: (Long) -> Unit) {
    val c = P.colors
    val o = vm.onlineUi
    val state by o.import.collectAsStateWithLifecycle()
    var link by remember { mutableStateOf("") }
    val nav = LocalOnlineNav.current
    val clipboard = LocalClipboardManager.current
    val list = rememberLazyListState()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline("Import a " to false, "playlist" to true), onBack, name = "Import") {
                    // Three short steps instead of one long paragraph.
                    Column(
                        Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "Open a public playlist or album in Spotify, YouTube Music or Deezer.",
                            "Tap Share, then Copy link. No login needed.",
                            "Paste it below and tap Import.",
                        ).forEachIndexed { i, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.size(22.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                                    Text("${i + 1}", style = T.smallBold, color = c.onAccent)
                                }
                                Text(step, Modifier.weight(1f), style = T.body, color = c.text)
                            }
                        }
                    }
                    val busy = state is OnlineFeatures.ImportState.Reading || state is OnlineFeatures.ImportState.Reading2 || state is OnlineFeatures.ImportState.Matching
                    val start = { if (link.isBlank()) vm.notify("Paste a link first") else o.importPlaylist(link) }
                    SearchField(link, { link = it }, "Paste a playlist or album link…", height = 52.dp, onSubmit = { if (!busy) start() }, icon = Ic.PlaylistAdd)
                    // Say what the pasted link is before importing it.
                    val found = remember(link) { PlaylistLinks.parse(link) }
                    if (link.isNotBlank()) Text(
                        when (found) {
                            is PlaylistLink.Spotify -> "Spotify ${found.kind}"
                            is PlaylistLink.Deezer -> "Deezer ${found.kind}"
                            is PlaylistLink.DeezerShort -> "Deezer link"
                            is PlaylistLink.YouTube -> "YouTube Music playlist"
                            PlaylistLink.AppleMusic -> "Apple Music links aren't supported yet"
                            null -> "Not a playlist or album link yet"
                        },
                        Modifier.padding(horizontal = 6.dp), style = T.small,
                        color = if (found != null && found != PlaylistLink.AppleMusic) c.accent else c.muted,
                    )
                    ActionRow {
                        Pill("Paste", { clipboard.getText()?.text?.let { link = it.trim() } }, icon = Ic.PlaylistAdd)
                        // Filled only when there is a link to import (or a running import to stop).
                        Pill(if (busy) "Stop" else "Import", { if (busy) o.resetImport() else start() }, accent = !busy && link.isNotBlank(), selected = busy, icon = if (busy) Ic.Close else Ic.DownArrow)
                    }
                }
            }
            item(key = "state") {
                // Progress and results get a card; the idle note is plain text.
                val card = if (state == OnlineFeatures.ImportState.Idle) Modifier else Modifier.cardSurface(Radius.card, c.card).padding(16.dp)
                Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().then(card).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (val st = state) {
                        OnlineFeatures.ImportState.Idle -> Text(
                            "Works with open.spotify.com, music.youtube.com (or youtube.com) and deezer.com links, public or unlisted. Songs from YouTube Music are used as they are; for the others, each is looked for on this phone first, then on ${vm.onlineName ?: "YouTube Music"}.",
                            style = T.small, color = c.muted,
                        )
                        OnlineFeatures.ImportState.Reading -> Text("Reading the playlist…", style = T.body, color = c.text)
                        is OnlineFeatures.ImportState.Reading2 ->
                            Text(
                                if (st.total > 0) "Reading the playlist: ${st.read} of ${st.total}…" else "Reading the playlist: ${st.read} songs so far…",
                                style = T.body, color = c.text,
                            )
                        is OnlineFeatures.ImportState.Matching -> {
                            Text(st.name, style = T.h2, color = c.text)
                            val pct = st.done * 100 / st.total.coerceAtLeast(1)
                            Text("Finding songs: ${st.done} of ${st.total} · ${st.found} found · $pct%", style = T.body, color = c.muted)
                            PillMeter((st.done * 20 / st.total.coerceAtLeast(1)), 20, c.accent, height = 10.dp)
                        }
                        is OnlineFeatures.ImportState.Done -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Ic.Check, null, Modifier.size(22.dp), tint = c.accent)
                                Text(st.name, style = T.h2, color = c.text)
                            }
                            Text(
                                "Made a playlist with ${st.found} of ${st.total} songs." +
                                    if (st.maybeCut) " ${st.provider.ifBlank { "The service" }} only shared the first 100 this time." +
                                        (st.whyCut?.let { "\n($it)" } ?: "") else "",
                                style = T.body, color = c.muted,
                            )
                            ActionRow {
                                Pill("Open playlist", { onOpenPlaylist(st.playlistId) }, accent = true, icon = Ic.Play)
                                Pill("Import another", { link = ""; o.resetImport() })
                            }
                        }
                        is OnlineFeatures.ImportState.Failed -> {
                            Text(st.message, style = T.body, color = c.accent)
                            Pill("Try again", { if (link.isBlank()) vm.notify("Paste a link first") else o.importPlaylist(link) }, icon = Ic.Refresh)
                        }
                    }
                }
            }
            (state as? OnlineFeatures.ImportState.Done)?.missing?.takeIf { it.isNotEmpty() }?.let { missing ->
                item(key = "missing-h") {
                    SectionTitle("Not found", Modifier.padding(top = 8.dp), count = missing.size)
                    Text("Tap one to search for it, then add it with Add to playlist.", Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted)
                }
                items(missing.size, key = { "m$it" }) { i ->
                    val t = missing[i]
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                            .cardClick("Search ${t.title}", shape = Shapes.art) { nav.search("${t.title} ${com.skarif.kairos.online.SpotifyImport.firstArtist(t.artist)}", OnlineKind.SONGS) }
                            .background(c.card).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Ic.Search, null, tint = c.muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        CompactTitleBar("Import", list)
    }
}

/**
 * Stage's top of Home, after its reference: your cover and the greeting with glass Search and Menu,
 * TRENDING in huge condensed capitals over cover cards, round ARTISTS, then the big mix card with
 * three covers fanned out. Hairlines run edge to edge between the parts.
 */
@Composable
private fun StageHomeTop(
    vm: MainViewModel, part: String, trend: Shelf?, artists: Shelf?, mix: Collection?,
    onMenu: () -> Unit, onSearch: () -> Unit, onOpenNowPlaying: () -> Unit,
    onItem: (Shelf, OnlineItem) -> Unit, onSeeAll: (String) -> Unit, onMix: (Collection) -> Unit, onPlayMix: (Collection) -> Unit,
    chips: @Composable () -> Unit,
) {
    val c = P.colors
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    val songs by vm.songs.collectAsStateWithLifecycle()
    @Composable fun rule() = Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(1.dp).background(c.line))
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        // Stage header spec, the same on every page: 52 dp buttons, 12 dp under the status bar, 18 dp from the sides, 8 dp apart.
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(c.card)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Now playing", onClick = onOpenNowPlaying),
            ) { cur?.let { SongArt(vm, it, 44.dp, corner = 22.dp) } }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("GOOD ${part.uppercase()}!", style = T.kicker.copy(fontSize = 19.sp, lineHeight = 20.sp), color = c.text)
                Text(if (songs.isNotEmpty()) "Your music, ${countLabel(songs.size, "song")}" else "Your music", style = T.small, color = c.muted)
            }
            CircleButton(Ic.Search, "Search", onSearch)
            Spacer(Modifier.width(8.dp))
            CircleButton(Ic.Menu, "Menu", onMenu)
        }
        if (trend != null) {
            Text("TRENDING", Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 12.dp).semantics { heading() }, style = T.big.copy(fontSize = 92.sp, lineHeight = 80.sp), color = c.text)
            LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(trend.items.take(12), key = { it.title() + it.subtitle() }) { item ->
                    OnlineCard(vm, item, null, size = 132.dp) { onItem(trend, item) }
                }
            }
        }
        if (artists != null) {
            rule()
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("ARTISTS", Modifier.weight(1f).semantics { heading() }, style = T.h2.copy(fontSize = 38.sp, lineHeight = 38.sp), color = c.text)
                // The back arrow turned round: an arrow pointing right, as in the reference.
                CircleButton(Ic.Back, "See all artists", { onSeeAll(artists.key) }, Modifier.graphicsLayer { rotationZ = 180f }, size = 48.dp, container = Color.Transparent)
            }
            LazyRow(Modifier.padding(top = 6.dp), contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(artists.items.take(15), key = { it.title() }) { item ->
                    Column(
                        Modifier.width(64.dp).clip(Shapes.small).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Open ${item.title()}") { onItem(artists, item) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ItemArt(vm, item, 64.dp, corner = 32.dp)
                        Text(item.title().uppercase(), style = T.kicker.copy(fontSize = 14.sp, lineHeight = 15.sp, textAlign = TextAlign.Center), color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (mix != null) {
            rule()
            val covers = mix.songs.take(3)
            Box(
                Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(200.dp).clip(Shapes.medium)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(if (c.dark) listOf(Color(0xFF3A3D42), Color(0xFF26282C)) else listOf(Color(0xFFE6E5E1), Color(0xFFD6D5D0))))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Open ${mix.title}") { onMix(mix) },
            ) {
                Text(
                    mix.title.uppercase(), Modifier.align(Alignment.TopCenter).padding(top = 14.dp, start = 16.dp, end = 16.dp),
                    style = T.h2.copy(fontSize = 40.sp, lineHeight = 40.sp, textAlign = TextAlign.Center), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                // Three covers fanned out, the middle one in front, their feet cut by the card's edge.
                covers.getOrNull(1)?.let { SongArt(vm, it, 104.dp, corner = 12.dp, modifier = Modifier.align(Alignment.BottomStart).offset(x = 26.dp, y = 22.dp).graphicsLayer { rotationZ = -8f }) }
                covers.getOrNull(2)?.let { SongArt(vm, it, 104.dp, corner = 12.dp, modifier = Modifier.align(Alignment.BottomEnd).offset(x = (-26).dp, y = 22.dp).graphicsLayer { rotationZ = 8f }) }
                covers.getOrNull(0)?.let { SongArt(vm, it, 140.dp, corner = 14.dp, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 40.dp)) }
                CircleButton(Ic.Play, "Play ${mix.title}", { onPlayMix(mix) }, Modifier.align(Alignment.TopEnd).padding(top = 64.dp, end = 12.dp), size = 48.dp, container = c.ink, content = c.inkFg)
            }
        }
        Spacer(Modifier.height(16.dp))
        chips()
    }
}
