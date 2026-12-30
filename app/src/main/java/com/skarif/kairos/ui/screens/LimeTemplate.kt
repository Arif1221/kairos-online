package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.offset
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.ui.Collection
import com.skarif.kairos.ui.LyricsState
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.Shelf
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.PlainIcon
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.detectSidewaysFirst
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.components.depth
import com.skarif.kairos.ui.components.limeAurora
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.motion.Swipe
import com.skarif.kairos.ui.player.CoverLayout
import com.skarif.kairos.ui.player.PlayerController
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/*
 * The Lime template's own parts, after its reference (three screens: Home, Now Playing, My Music).
 * Its colours are in templatePalette, its settings in AppTemplate, its dock in MainActivity.
 */

/** "By **artist** • detail": the small words are grey, the name is the page's white. */
@Composable
internal fun byLine(name: String, detail: String): AnnotatedString {
    val c = P.colors
    return buildAnnotatedString {
        if (name.isNotBlank()) {
            append("By ")
            withStyle(SpanStyle(color = c.text.copy(alpha = 0.92f))) { append(name) }
        }
        if (name.isNotBlank() && detail.isNotBlank()) append("  •  ")
        append(detail)
    }
}

/** The round play mark at the end of a row (the whole row is the button). Lime while that row is playing. */
@Composable
internal fun PlayDisc(playing: Boolean) {
    val c = P.colors
    Box(Modifier.size(38.dp).clip(CircleShape).background(if (playing) c.accent else c.chip), contentAlignment = Alignment.Center) {
        Icon(if (playing) Ic.Wave else Ic.Play, if (playing) "Playing" else null, tint = if (playing) c.onAccent else c.text, modifier = Modifier.size(15.dp))
    }
}

/** The pastel cards of Home, in turn; the dark ink on them is the same. */
private val CardColours = listOf(Color(0xFFCB9DFA), Color(0xFFC8DC50), Color(0xFFF6B79B), Color(0xFF9CC9F5))
private val CardInk = Color(0xFF17121F)

/** The top of Home: the round cover (opens the menu), search and favourites, a greeting, chips, cards, playlists. */
@Composable
internal fun LimeHomeTop(
    vm: MainViewModel, part: String, cards: List<Collection>, top: Shelf?,
    onMenu: () -> Unit, onOpenCollection: (String) -> Unit,
    onPlayMix: (Collection) -> Unit, onItem: (OnlineItem) -> Unit, onSeeAll: () -> Unit,
    chips: @Composable () -> Unit,
) {
    val c = P.colors
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().limeAurora().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(c.chip).semantics { contentDescription = "Menu" }
                    .clickable(role = Role.Button, onClickLabel = "Open menu", onClick = onMenu),
                contentAlignment = Alignment.Center,
            ) { cur?.let { SongArt(vm, it, 56.dp, corner = 28.dp) } ?: Icon(Ic.Menu, null, tint = c.text, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.weight(1f))
            Row(Modifier.offset(x = 13.dp)) {
                PlainIcon(Ic.Zen, "Zen", { vm.zen.open() })
                PlainIcon(Ic.Heart, "Favourites", { onOpenCollection("favourites") })
            }
        }
        Text(
            "Good $part", Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp).semantics { heading() },
            style = T.h1.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Medium), color = c.text,
        )
        chips()
        if (cards.isNotEmpty()) {
            LimeHeading("Curated & trending", null)
            LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(cards, key = { _, m -> m.key }) { i, m ->
                    MixCard(vm, m, CardColours[i % CardColours.size], Modifier.fillParentMaxWidth(0.94f), { onOpenCollection(m.key) }) { onPlayMix(m) }
                }
            }
        }
        val rows = top?.items.orEmpty().take(5)
        if (rows.isNotEmpty()) {
            LimeHeading("Top daily playlists", onSeeAll)
            rows.forEach { LimeItemRow(vm, it) { onItem(it) } }
        }
    }
}

@Composable
private fun LimeHeading(title: String, onSeeAll: (() -> Unit)?) {
    val c = P.colors
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = T.h2, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onSeeAll != null) Text(
            "See all", Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onSeeAll).padding(horizontal = 6.dp, vertical = 15.dp),
            style = T.small, color = c.muted,
        )
    }
}

/** A mix as a flat pastel card: its name and line, a dark play button and three small actions, its cover on the right. */
@Composable
private fun MixCard(vm: MainViewModel, m: Collection, colour: Color, modifier: Modifier, onOpen: () -> Unit, onPlay: () -> Unit) {
    val menu = LocalCollectionMenu.current
    val press = remember { MutableInteractionSource() }
    val disc = lerp(colour, Color(0xFF1B0330), 0.86f)
    Box(
        modifier.height(188.dp).pressScale(press, 0.97f).clip(RoundedCornerShape(26.dp)).background(colour)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = "Open ${m.title}", onClick = onOpen),
    ) {
        m.songs.firstOrNull()?.let { s ->
            // The cover melts into the card's colour toward the words.
            SongArt(
                vm, s, 188.dp,
                Modifier.align(Alignment.CenterEnd)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.62f to Color.Black), blendMode = BlendMode.DstIn)
                    },
                corner = 0.dp, large = true,
            )
        }
        Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 20.dp, bottom = 16.dp)) {
            Text(m.title, Modifier.width(210.dp), style = T.title.copy(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold), color = CardInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                m.subtitle.ifBlank { countLabel(m.songs.size, "song") }, Modifier.width(180.dp).padding(top = 4.dp),
                style = T.small.copy(lineHeight = 18.sp, fontWeight = FontWeight.Medium), color = CardInk.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleButton(Ic.Play, "Play ${m.title}", onPlay, size = 52.dp, container = disc, content = Color.White, iconSize = 18.dp)
                Spacer(Modifier.width(4.dp))
                CardIcon(Ic.Shuffle, "Shuffle ${m.title}") { vm.shuffle(m.songs, from = m.title) }
                CardIcon(Ic.AddQueue, "Play ${m.title} next") { vm.playNext(m.songs) }
                CardIcon(Ic.More, "More options for ${m.title}") { menu(m.key) }
            }
        }
    }
}

@Composable
private fun CardIcon(icon: ImageVector, label: String, onClick: () -> Unit) =
    CircleButton(icon, label, onClick, size = 48.dp, container = Color.Transparent, content = CardInk, iconSize = 21.dp)

/** An online song, album or playlist as a row: a big rounded cover, its name, "By owner • 24 songs", a play disc. */
@Composable
private fun LimeItemRow(vm: MainViewModel, item: OnlineItem, onClick: () -> Unit) {
    val c = P.colors
    val press = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().pressScale(press, 0.97f)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = "Open ${item.title()}", onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ItemArt(vm, item, 68.dp, corner = 17.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(item.title(), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val line = when (item) {
                is OnlineItem.Track -> byLine(item.song.artist, "Song")
                is OnlineItem.Artist -> byLine("", item.subtitle())
                is OnlineItem.Collection -> byLine(item.owner.orEmpty(), if (item.count > 0) countLabel(item.count, "song") else if (item.isAlbum) "Album" else "Playlist")
            }
            Text(line, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        PlayDisc(playing = false)
    }
}

/** My Music's chips. "All" is this page; the rest open their own. Online ones show once there is something in them. */
@Composable
internal fun LimeLibraryChips(
    vm: MainViewModel, onOpenCollection: (String) -> Unit, onPlaylists: () -> Unit, onDownloads: () -> Unit,
    onAlbums: () -> Unit, onArtists: () -> Unit, onRadio: () -> Unit, onPodcasts: () -> Unit,
) {
    val stations by vm.myStations.collectAsStateWithLifecycle()
    val episodes by vm.continueEpisodes.collectAsStateWithLifecycle()
    val likedAlbums by vm.onlineUi.likedCollections.collectAsStateWithLifecycle()
    val likedArtists by vm.onlineUi.likedArtists.collectAsStateWithLifecycle()
    val online = vm.onlineName != null
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("All", {}, selected = true)
        Pill("Playlists", onPlaylists)
        Pill("Liked Songs", { onOpenCollection("favourites") })
        if (online) Pill("Downloads", onDownloads)
        Pill("Albums", onAlbums)
        Pill("Artists", onArtists)
        Pill("Recent", { onOpenCollection("lastplayed") })
        if (online && likedAlbums.isNotEmpty()) Pill("Liked albums", { onOpenCollection("online:albums") })
        if (online && likedArtists.isNotEmpty()) Pill("Liked artists", { onOpenCollection("online:artists") })
        if (online && stations.isNotEmpty()) Pill("Stations", onRadio)
        if (online && episodes.isNotEmpty()) Pill("Podcasts", onPodcasts)
    }
}

/** My Music's lists: favourites, your playlists, downloads and the mixes, each with its own play button. */
@Composable
internal fun LimeLibraryLists(vm: MainViewModel, onOpenCollection: (String) -> Unit, onDownloads: () -> Unit, onOpenNowPlaying: () -> Unit) {
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val downloads by vm.onlineUi.downloads.collectAsStateWithLifecycle()
    val lists = remember(playlists, mixes, downloads) {
        val (fav, rest) = mixes.partition { it.key == "favourites" }
        (fav.map { it to "You" } +
            playlists.map { Collection("playlist:${it.id}", it.name, "", it.songs, it.id) to "You" } +
            listOf(Collection("downloads", "Downloads", "", downloads) to "You") +
            rest.map { it to "Kairos" }).filter { it.first.songs.isNotEmpty() }.take(10)
    }
    Column(Modifier.padding(top = 8.dp)) {
        lists.forEach { (m, by) ->
            LimeListRow(vm, m, by, { if (m.key == "downloads") onDownloads() else onOpenCollection(m.key) }) { vm.play(m.songs, 0, m.title); onOpenNowPlaying() }
        }
    }
}

@Composable
private fun LimeListRow(vm: MainViewModel, m: Collection, by: String, onOpen: () -> Unit, onPlay: () -> Unit) {
    val c = P.colors
    val press = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().pressScale(press, 0.97f)
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClickLabel = "Open ${m.title}", onClick = onOpen)
            .padding(start = 18.dp, end = 13.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SongArt(vm, m.songs.first(), 68.dp, corner = 17.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(m.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(byLine(by, countLabel(m.songs.size, "song")), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // The disc is 38 dp as on every Lime row, inside a 48 dp touch area.
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Play ${m.title}", onClick = onPlay).semantics { contentDescription = "Play ${m.title}" }, contentAlignment = Alignment.Center) {
            PlayDisc(playing = false)
        }
    }
}

/** My Music's small floating pill: next song (while one plays) and shuffle all. */
@Composable
internal fun LimeQuickPill(onNext: (() -> Unit)?, onShuffle: () -> Unit, modifier: Modifier) {
    val c = P.colors
    Row(
        // Not `frosted`: that blurs the app's layer, and this pill is inside it, so it would draw itself without end.
        modifier.depth(CircleShape).clip(CircleShape).background(Color(0xF03B3944)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onNext != null) {
            CircleButton(Ic.Next, "Next song", onNext, container = Color.Transparent, content = c.text)
            Box(Modifier.size(1.dp, 18.dp).background(c.text.copy(alpha = 0.2f)))
        }
        CircleButton(Ic.Shuffle, "Shuffle all", onShuffle, container = Color.Transparent, content = c.text)
    }
}

/**
 * The Spotlight player: "Now Playing" between two round buttons, the big round cover on its own light,
 * the title centred, three lines of the lyrics, a thin line to seek and the round transport. The cover
 * and its light are drawn by the player sheet, which places them by CoverLayout.spot*, as this page does.
 * The last row holds what the reference has no place for: repeat, Audio | Video and the menu.
 */
@Composable
internal fun SpotFirstPage(
    vm: MainViewModel, ctrl: PlayerController, s: SongEntity, pageDp: Float, liked: Boolean,
    onSkip: (dir: Int, velocityX: Float) -> Unit, hasPrev: Boolean, hasNext: Boolean,
    onLyrics: () -> Unit, onQueue: () -> Unit, onMenu: () -> Unit, onArtist: () -> Unit, toggle: @Composable () -> Unit,
    /** Null where there is no online music to share. */
    together: (@Composable (container: Color) -> Unit)?,
) {
    val c = P.colors
    val density = LocalDensity.current
    val statusDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val now by vm.now.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val coverDp = CoverLayout.spotCoverDp(LocalConfiguration.current.screenWidthDp.toFloat(), pageDp)
    val tight = pageDp < 720f // a short screen: one lyric line instead of three
    val glass = Color.White.copy(alpha = 0.18f)
    Column(Modifier.fillMaxWidth().height(pageDp.dp).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(statusDp + CoverLayout.SPOT_TOP_DP.dp))
        Row(Modifier.fillMaxWidth().height(CoverLayout.SPOT_BAR_DP.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ic.Back, "Close player", { ctrl.collapse() }, size = 48.dp, container = glass, content = Color.White)
            if (together != null) Spacer(Modifier.size(56.dp)) // as wide as the second button on the right
            Text("Now Playing", Modifier.weight(1f).semantics { heading() }, style = T.title.copy(fontSize = 18.sp, textAlign = TextAlign.Center), color = Color.White, maxLines = 1)
            if (together != null) {
                together(glass)
                Spacer(Modifier.width(8.dp))
            }
            CircleButton(
                if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Remove from favourites" else "Add to favourites", { vm.toggleFavorite(s.id) },
                size = 48.dp, container = glass, content = if (liked) c.accent else Color.White,
            )
        }
        Spacer(Modifier.height(CoverLayout.SPOT_GAP_DP.dp))
        // The cover's own gesture: a sideways swipe changes song.
        Box(
            Modifier.size(coverDp.dp).clip(CircleShape).pointerInput(s.id, hasPrev, hasNext) {
                detectSidewaysFirst(
                    onDrag = { dx ->
                        val nx = ctrl.skipX.value + dx
                        val edge = (nx > 0 && !hasPrev) || (nx < 0 && !hasNext)
                        ctrl.skipX.snapNow(if (edge) ctrl.skipX.value + dx * 0.3f else nx)
                    },
                    onEnd = { vx -> onSkip(Swipe.decide(ctrl.skipX.value, vx, density.density), vx) },
                    onCancel = { onSkip(0, 0f) },
                )
            },
        )
        Spacer(Modifier.weight(1f))
        Text(s.title, Modifier.liveMarquee(), style = T.h2.copy(fontSize = 25.sp, lineHeight = 31.sp, textAlign = TextAlign.Center), color = c.text, maxLines = 1)
        Text(
            s.artist, Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Open artist", onClick = onArtist).padding(horizontal = 12.dp, vertical = 5.dp),
            style = T.body, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(0.6f))
        SpotLyrics(vm, if (tight) 1 else 3, onLyrics)
        Spacer(Modifier.weight(0.8f))
        SpotSeek(vm, (now.durationMs.takeIf { it > 0 } ?: s.durationMs).coerceAtLeast(1L))
        Spacer(Modifier.weight(0.6f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            val shuffling = now.shuffle || settings.smartShuffle
            BareIcon(Ic.Shuffle, if (settings.smartShuffle) "Smart shuffle on. Tap for normal shuffle" else if (now.shuffle) "Shuffle on. Tap to turn off" else "Shuffle off. Tap for Smart shuffle", shuffling, vm::cycleShuffle)
            CircleButton(Ic.Prev, "Previous song", vm::previous, size = 52.dp, content = c.text)
            CircleButton(if (now.isPlaying) Ic.Pause else Ic.Play, if (now.isPlaying) "Pause" else "Play", vm::toggle, size = 66.dp, container = c.accent, content = c.onAccent, iconSize = 26.dp)
            CircleButton(Ic.Next, "Next song", vm::next, size = 52.dp, content = c.text)
            BareIcon(Ic.Queue, "Queue", false, onQueue)
        }
        Spacer(Modifier.weight(0.5f))
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            BareIcon(
                if (now.repeatMode == Player.REPEAT_MODE_ONE) Ic.RepeatOne else Ic.Repeat,
                when (now.repeatMode) { Player.REPEAT_MODE_ONE -> "Repeat one song"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat off" },
                now.repeatMode != Player.REPEAT_MODE_OFF, vm::cycleRepeat,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { toggle() }
            BareIcon(Ic.More, "More options", false, onMenu)
        }
        Spacer(Modifier.height(8.dp + navDp))
    }
}

@Composable
private fun BareIcon(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) =
    CircleButton(icon, label, onClick, size = 48.dp, container = Color.Transparent, content = if (on) P.colors.accent else P.colors.text, iconSize = 22.dp)

/** The line being sung in white with its neighbours faded round it; tap to open the lyrics. */
@Composable
private fun SpotLyrics(vm: MainViewModel, rows: Int, onOpen: () -> Unit) {
    val c = P.colors
    val state by vm.lyrics.collectAsStateWithLifecycle()
    val offset by vm.lyricsOffset.collectAsStateWithLifecycle()
    val pos = vm.position.collectAsStateWithLifecycle()
    val lyrics = (state as? LyricsState.Ready)?.lyrics?.takeIf { !it.isEmpty }
    val synced = lyrics?.takeIf { it.synced }
    val at by remember(synced, offset) { derivedStateOf { synced?.indexAt(pos.value - offset) ?: -1 } }
    Box(
        Modifier.fillMaxWidth().height(if (rows == 1) 48.dp else 108.dp).clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = "Open lyrics", onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        if (synced == null) {
            Text(if (lyrics != null) "Show lyrics" else "Lyrics", style = T.body, color = c.muted)
            return@Box
        }
        fun line(i: Int): String = if (i < 0 || i >= synced.lines.size) "" else synced.lines[i].text.trim().ifEmpty { "♪" }
        AnimatedContent(
            at,
            transitionSpec = {
                val up = if (targetState >= initialState) 1 else -1
                (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 3 * up }) togetherWith (fadeOut(tween(180)) + slideOutVertically(tween(320)) { -it / 3 * up })
            },
            label = "spotLyrics",
        ) { i ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val side = T.bodyLarge.copy(textAlign = TextAlign.Center)
                if (rows > 1) Text(line(i - 1), style = side, color = c.text.copy(alpha = 0.22f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (i < 0) "♪" else line(i), style = side.copy(fontWeight = FontWeight.Medium), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (rows > 1) Text(line(i + 1), style = side, color = c.text.copy(alpha = 0.22f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A thin line with a small lime dot; under it the time played and the time left. Tap or drag to seek. */
@Composable
private fun SpotSeek(vm: MainViewModel, duration: Long) {
    val c = P.colors
    val pos = rememberLivePosition(vm, quarterPixelMs(duration))
    var drag by remember { mutableStateOf<Float?>(null) }
    val seconds by remember(duration) { derivedStateOf { (drag?.let { (it * duration).toLong() } ?: pos.value).coerceIn(0L, duration) / 1000 } }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(28.dp)
                .semantics {
                    contentDescription = "Seek bar"
                    setProgress { f -> vm.seekTo((f.coerceIn(0f, 1f) * duration).toLong()); true }
                }
                .pointerInput(duration) { detectTapGestures { o -> vm.seekTo(((o.x / size.width).coerceIn(0f, 1f) * duration).toLong()) } }
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { drag?.let { vm.seekTo((it * duration).toLong()) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { ch, dx -> ch.consume(); drag = ((drag ?: 0f) + dx / size.width).coerceIn(0f, 1f) }
                }
                .graphicsLayer { } // its own layer: a step redraws this line, not the page around it
                .drawBehind {
                    val f = drag ?: (pos.value.toFloat() / duration).coerceIn(0f, 1f)
                    val y = size.height / 2f
                    val w = 3.dp.toPx()
                    drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), w, StrokeCap.Round)
                    drawLine(c.fixed.accent, Offset(0f, y), Offset(size.width * f, y), w, StrokeCap.Round)
                    drawCircle(c.fixed.accent, (if (drag != null) 10.dp else 7.dp).toPx(), Offset(size.width * f, y))
                },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(seconds * 1000), style = T.num, color = c.muted)
            Text("-" + formatTime((duration / 1000 - seconds).coerceAtLeast(0) * 1000), style = T.num, color = c.muted)
        }
    }
}
