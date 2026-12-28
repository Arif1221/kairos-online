package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.components.PillGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import com.skarif.kairos.ui.components.DoodleTitle
import com.skarif.kairos.ui.components.ShelfRow
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.components.cardSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.ui.Collection
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.TabHeader
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.PillMeter
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.BarButton
import kotlinx.coroutines.launch
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.skarif.kairos.data.DayPart
import com.skarif.kairos.data.HomeCardStyle
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.ui.components.OnTabReselected
import com.skarif.kairos.ui.components.SceneBackdrop
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.rememberSceneClock
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.player.LocalPlayer
import com.skarif.kairos.ui.theme.Radius
import java.time.LocalTime
import kotlin.math.sin

/** "1 song", "2 songs": counts read right at one, and thousands get separators. */

/** Mixes that already have their own shelf on Home, so "Made for you" skips them. */
private val SHELVED_ELSEWHERE = setOf("favourites", "lastplayed", "recent", "most")

/**
 * Home uses the same building blocks as Library and Search: the frosted header panel with round
 * chip buttons, neutral cards, and cover tiles. It used to tint every card with album-art colours
 * and show empty "0 songs" tiles, which made it look like a different app from the other tabs.
 */
@Composable
fun HomeScreen(
    vm: MainViewModel,
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onPlaylists: () -> Unit,
    onLibrary: () -> Unit,
) {
    val c = P.colors
    // Long-press on a "Recently played" card.
    var songMenu by remember { mutableStateOf<SongEntity?>(null) }
    songMenu?.let { s -> SongActionsDialog(vm, s, { onOpenCollection("album:$it") }, onOpenArtist = { a -> onOpenCollection("artist:$a") }) { songMenu = null } }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val mixesReady by vm.mixesReady.collectAsStateWithLifecycle()
    val cont by vm.continueAlbum.collectAsStateWithLifecycle()
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    val songs by vm.songs.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()

    val byKey = remember(mixes) { mixes.associateBy { it.key } }
    // Re-read when the app comes back, so the greeting can't go stale overnight.
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hour = LocalTime.now().hour }
    val part = when (hour) { in 5..11 -> "morning"; in 12..16 -> "afternoon"; in 17..21 -> "evening"; else -> "night" }
    // Same chip colour as the Library header.
    val card = c.cardSoft

    val scroll = rememberScrollState()
    // Kairos: Home in three parts behind chips, not every shelf in one long page. The other designs have their own top.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val whole = P.style.template != com.skarif.kairos.data.AppTemplate.KAIROS
    val density = LocalDensity.current
    // Tapping Home again in the dock springs back to the top.
    OnTabReselected(vm, "home") { scroll.animateScrollTo(0, Motion.sheet()) }
    val pastTitle by remember { derivedStateOf { scroll.value > with(density) { 150.dp.toPx() } } }
    val scope = rememberCoroutineScope()

    ScreenBackground {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(bottom = LocalBottomClearance.current + 100.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            val template = P.style.template
            if (template != com.skarif.kairos.data.AppTemplate.KAIROS) {
                TemplateHomeTop(
                    template, vm, part, mixes.filter { it.key !in SHELVED_ELSEWHERE || it.key == "favourites" },
                    byKey["lastplayed"]?.songs.orEmpty().take(15),
                    onMenu, onSearch, onOpenCollection, onOpenNowPlaying, onSongMenu = { songMenu = it },
                )
                if (songs.isEmpty() && mixesReady) {
                    EmptyState(
                        Ic.Music, "No music yet", "Add a music folder and your songs, mixes and recent plays will show up here.",
                        action = "Open library", onAction = onLibrary,
                    )
                }
            } else {
            // The same header as Library, Search and Statistics.
            TabHeader(
                "Home",
                left = { chip ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircleButton(Ic.Menu, "Menu", onMenu, container = c.chip, content = c.text)
                        CircleButton(Ic.Zen, "Zen", { vm.zen.open() }, container = c.chip, content = c.text)
                    }
                },
                right = { chip -> CircleButton(Ic.Search, "Search", onSearch, container = c.chip, content = c.text) },
                pull = { 0f },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DoodleTitle(mixedHeadline("Good " to false, part to true))
                    Text(
                        "${countLabel(songs.size, "song")}, ${countLabel(playlists.size, "playlist")}",
                        style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted,
                    )
                }
                ActionRow {
                    // No songs, no shuffle: opening the player with nothing playing is a dead end.
                    if (songs.isNotEmpty()) Pill("Shuffle all", { vm.shuffleAll(songs); onOpenNowPlaying() }, accent = true, icon = Ic.Shuffle, modifier = Modifier.padding(vertical = 2.dp))
                    Pill("Playlists", onPlaylists, icon = Ic.Queue, modifier = Modifier.padding(vertical = 2.dp))
                }
            }

            // Brand-new install or no music found yet: say what to do instead of showing an empty page.
            if (songs.isEmpty() && mixesReady) {
                EmptyState(
                    Ic.Music, "No music yet", "Add a music folder and your songs, mixes and recent plays will show up here.",
                    action = "Open library", onAction = onLibrary,
                )
            }

            if (songs.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                PillGroup(listOf(0, 1, 2), tab, { listOf("For you", "Recent", "Mixes")[it] }, { tab = it }, icon = { listOf(Ic.Discover, Ic.Music, Ic.Queue)[it] })
            }

            // Right now: the mix for this time of day, on a card that changes colour with the hour.
            // Falls back to forgotten gems, then something never played, so it's never empty.
            val dayPart = remember(hour) { com.skarif.kairos.data.dayPart(hour) }
            val picked = listOf("daylist", "forgotten", "never", "onrepeat", "most", "favourites", "recent", "quick").firstNotNullOfOrNull { k -> byKey[k]?.takeIf { it.songs.size >= 1 } }
            // Last resort so the card is there on any library with songs: the library itself.
            val rightNow = picked ?: songs.takeIf { it.isNotEmpty() }?.let { Collection("library", "Your library", countLabel(it.size, "song"), it.take(40)) }
            if (tab == 0 && rightNow != null) {
                RightNowCard(
                    vm, rightNow, dayPart, Modifier.staggerIn(0, offsetY = 20.dp, startScale = 0.96f, motion = settings.seekMotion).padding(horizontal = 18.dp),
                    onOpen = { if (rightNow.key == "library") { vm.shuffleAll(songs); onOpenNowPlaying() } else onOpenCollection(rightNow.key) },
                    onPlay = { vm.play(rightNow.songs, 0, rightNow.title); onOpenNowPlaying() },
                )
            }
            // Rediscover: one song you loved and drifted away from, one tap to hear it again.
            val gem = byKey["forgotten"]?.songs?.firstOrNull()?.takeIf { rightNow?.key != "forgotten" }
            val hairline = c.hairline
            if (tab == 0 && gem != null) {
                OnTop { Row(
                    Modifier.staggerIn(1, offsetY = 16.dp, motion = settings.seekMotion).padding(horizontal = 18.dp).fillMaxWidth()
                        .cardClick("Play ${gem.title}", onLongClick = { songMenu = gem }) { vm.play(listOf(gem), 0, "Rediscover"); onOpenNowPlaying() }
                        .cardSurface(Radius.item)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SongArt(vm, gem, 44.dp, corner = 14.dp)
                    Column(Modifier.weight(1f)) {
                        Text("REDISCOVER", style = T.kicker, color = c.accent)
                        Text("${gem.title} · ${gem.artist}", style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.size(36.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Ic.Play, null, Modifier.size(18.dp), tint = c.onAccent)
                    }
                } }
            }

            // Quick picks: only the ones that have songs, so a new install isn't a wall of "0 songs".
            // Recent and last-played already have dedicated sections below; don't repeat them here.
            val picks = listOf("favourites", "most", "onrepeat", "never")
                .mapNotNull { byKey[it] }.filter { it.songs.isNotEmpty() }.take(4)
            if (tab == 0 && picks.isNotEmpty()) {
                Column(Modifier.staggerIn(2, offsetY = 16.dp, motion = settings.seekMotion).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    picks.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { m -> QuickPick(vm, m, card, Modifier.weight(1f)) { onOpenCollection(m.key) } }
                            if (row.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Where you left off.
            val album = cont
            val song = cur
            if (tab == 0 && album != null && song != null) {
                val idx = album.songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                OnTop { Column(
                    Modifier.staggerIn(3, offsetY = 16.dp, motion = settings.seekMotion).padding(horizontal = 18.dp).fillMaxWidth().cardClick("Open player", onClick = onOpenNowPlaying)
                        .cardSurface(Radius.card)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        SongArt(vm, song, 80.dp, corner = 22.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Continue listening", style = T.smallStrong, color = c.muted)
                            Text(song.title, style = T.title.copy(fontSize = 18.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                            ResumeButton(vm, onOpenNowPlaying)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${album.title}, song ${idx + 1} of ${album.songs.size}", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val segs = album.songs.size.coerceIn(1, 12)
                        PillMeter(((idx + 1f) / album.songs.size.coerceAtLeast(1) * segs).let { Math.round(it) }.coerceIn(1, segs), segs, c.accent, height = 14.dp)
                    }
                } }
            }

            }
            // Jump back in: what you played lately.
            val recent = byKey["lastplayed"]?.songs.orEmpty().take(15)
            if ((whole || tab == 0) && recent.isNotEmpty()) {
                Section("Jump back in", "See all", 3) { onOpenCollection("lastplayed") }
                ShelfRow(
                    modifier = Modifier,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(recent.size, key = { recent[it].id }, contentType = { "song" }) { i ->
                        val s2 = recent[i]
                        Column(
                            Modifier.staggerIn(i, offsetY = 0.dp, offsetX = 24.dp, motion = settings.seekMotion).width(150.dp).cardClick("Play ${s2.title}", onLongClick = { songMenu = s2 }) { vm.play(recent, i, "Recently played"); onOpenNowPlaying() },
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.clip(Shapes.card).border(c.hairlineWidth, c.hairline, Shapes.card)) {
                                SongArt(vm, s2, 150.dp, corner = Radius.card)
                            }
                            Column(Modifier.padding(horizontal = 4.dp)) {
                                Text(s2.title, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s2.artist, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Your mixes, made from what you play.
            val more = mixes.filter { it.songs.isNotEmpty() && it.key !in SHELVED_ELSEWHERE }
            // Kairos, Mixes: every mix as a big cover, two to a row.
            val allMixes = mixes.filter { it.songs.isNotEmpty() && it.key != "lastplayed" }
            if (!whole && tab == 2 && allMixes.isNotEmpty()) Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                allMixes.chunked(2).forEachIndexed { i, two ->
                    Row(Modifier.staggerIn(i, offsetY = 16.dp, motion = settings.seekMotion), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        two.forEach { m ->
                            Box(Modifier.weight(1f).height(200.dp)) {
                                CoverTile(vm, m.songs.first(), key = m.key, kicker = countLabel(m.songs.size, "song"), title = m.title) { onOpenCollection(m.key) }
                            }
                        }
                        if (two.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
            if (!whole && (tab == 1 || tab == 2 && allMixes.isNotEmpty())) Unit
            else if (more.isNotEmpty()) {
                Section("Made for you", "All", 5) { onPlaylists() }
                ListTiles(vm, more, onOpenCollection)
            } else if (mixesReady) {
                Text("Play a few songs and mixes made for you will appear here.", Modifier.padding(horizontal = 18.dp), style = T.body, color = c.muted)
            }

            // Fresh in your library: newest albums, as the same cover tiles Library and Search use.
            // A downloaded song has no album here: it shows as itself, and plays.
            val fresh = remember(byKey["recent"]) { byKey["recent"]?.songs.orEmpty().distinctBy { if (it.isOnline) it.id else it.albumId }.take(12) }
            if ((whole || tab == 1) && fresh.isNotEmpty()) {
                Section("Fresh in your library", "Library", 7) { onLibrary() }
                ShelfRow(
                    modifier = Modifier,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(fresh.size, key = { "fa" + fresh[it].id }, contentType = { "album" }) { i ->
                        val s2 = fresh[i]
                        Box(Modifier.staggerIn(i, offsetY = 0.dp, offsetX = 24.dp, motion = settings.seekMotion).width(170.dp)) {
                            if (s2.isOnline) CoverTile(vm, s2, key = "song:${s2.id}", kicker = s2.artist, title = s2.title, onLongClick = { songMenu = s2 }) {
                                vm.play(fresh.filter { it.isOnline }, fresh.filter { it.isOnline }.indexOf(s2), "Fresh in your library"); onOpenNowPlaying()
                            } else CoverTile(vm, s2, key = "album:${s2.albumId}", kicker = s2.artist, title = s2.album) { onOpenCollection("album:${s2.albumId}") }
                        }
                    }
                }
            }
            // Kairos, Recent: under the new arrivals, the songs played last as a list.
            if (!whole && tab == 1 && recent.isNotEmpty()) {
                Section("Played last", "See all", 3) { onOpenCollection("lastplayed") }
                Column {
                    recent.forEachIndexed { i, s2 ->
                        Box(Modifier.staggerIn(i, offsetY = 10.dp, motion = settings.seekMotion)) {
                            SongRow(s2, s2.id == cur?.id, vm, onLongClick = { songMenu = s2 }) { vm.play(recent, i, "Recently played"); onOpenNowPlaying() }
                        }
                    }
                }
            }
        }
        CompactTitleBar(
            "Good $part", { pastTitle },
            left = { BarButton(Ic.Menu, "Menu", onMenu) },
            right = { BarButton(Ic.Search, "Search", onSearch) },
        ) { scope.launch { scroll.animateScrollTo(0, Motion.sheet()) } }
    }
}

@Composable
private fun Section(title: String, action: String? = null, order: Int = 0, onAction: () -> Unit = {}) =
    // The same quiet header as the streaming Home; the other designs have their own.
    if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS) ShelfHeader(title, onAction.takeIf { action != null })
    else SectionTitle(title, action = action, onAction = onAction)

/** Compact two-up tile: cover, name, count. */
@Composable
internal fun QuickPick(vm: MainViewModel, m: Collection, card: Color, modifier: Modifier, onOpen: () -> Unit) {
    val c = P.colors
    val hairline = c.hairline
    val menu = LocalCollectionMenu.current
    OnTop { Row(
        modifier.height(72.dp).cardClick("Open ${m.title}", onLongClick = { menu(m.key) }, onClick = onOpen)
            .cardSurface(Radius.item)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SongArt(vm, m.songs.firstOrNull(), 56.dp, corner = 18.dp)
        Column(Modifier.weight(1f)) {
            Text(m.title, style = T.title.copy(fontSize = 15.sp, lineHeight = 18.sp), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(countLabel(m.songs.size, "song"), style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted, maxLines = 1)
        }
    } }
}

/**
 * "Right now": the mix for this part of the day, on the same animated scenes as the seek bar.
 * By default the scene follows the clock (petals at sunrise, waves in the afternoon, a planet at
 * dusk, stars at night) and takes the album's colour; Settings > Seekbar can make it match the
 * seek bar's style instead. It moves only while on screen and not scrolling, and holds still
 * when Animation is set to Still. The three covers float on the same clock.
 */
@Composable
internal fun RightNowCard(
    vm: MainViewModel, m: Collection, part: DayPart, modifier: Modifier,
    onOpen: () -> Unit, onPlay: () -> Unit,
) {
    val c = P.colors
    val menu = LocalCollectionMenu.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val sky = when (part) {
        DayPart.MORNING -> Color(0xFFF6A55B)
        DayPart.AFTERNOON -> Color(0xFF3FA7E0)
        DayPart.EVENING -> Color(0xFF7A45D8)
        DayPart.NIGHT -> Color(0xFF14204A)
    }
    val timeStyle = when (part) {
        DayPart.MORNING -> SeekStyle.SAKURA
        DayPart.AFTERNOON -> SeekStyle.WAVE
        DayPart.EVENING -> SeekStyle.AURORA
        DayPart.NIGHT -> SeekStyle.STARRY
    }
    val style = when {
        settings.homeCardStyle == HomeCardStyle.TIME_OF_DAY -> timeStyle
        settings.seekStyle == SeekStyle.BARS || settings.seekStyle.simple -> SeekStyle.WAVE
        else -> settings.seekStyle
    }
    val lift = when (part) {
        DayPart.MORNING -> 0.8f
        DayPart.AFTERNOON -> 1f
        DayPart.EVENING -> 0.3f
        DayPart.NIGHT -> 0f
    }
    // The time of day sets the hue's mood, the album pulls it towards its own colour.
    // Mono has no colour, so neither does its card: a grey scene, darker at night.
    val accent = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) lerp(Color(0xFF3A3A3A), Color(0xFF9A9A9A), lift) else lerp(sky, androidx.compose.animation.animateColorAsState(c.accent, androidx.compose.animation.core.tween(500), label = "cardAccent").value, 0.5f)
    val motion = settings.seekMotion
    // Nothing to animate while the full player covers Home.
    val ctrl = LocalPlayer.current
    val covered by remember { derivedStateOf { ctrl.progress.value > 0.001f } }
    // Moves only while music plays, at ~30 fps: it ran at the full 120 Hz whenever Home was open, so Home never
    // went idle (every frame also re-blurred the glass bars over it), which heated the phone and slowed everything.
    val clock = rememberSceneClock(!covered && isPlaying, motion.speed * 0.6f, pauseOnScroll = true, halfRate = true)
    val label = if (m.key == "daylist") "RIGHT NOW · ${part.label.uppercase()}" else "FOR YOU"
    Box(
        modifier.fillMaxWidth().height(188.dp)
            .cardClick("Open ${m.title}", onLongClick = { menu(m.key) }, onClick = onOpen)
            .clip(Shapes.card),
    ) {
        SceneBackdrop(
            style, accent, lift, clock, motion, seed = m.key.hashCode().toLong(), playing = isPlaying,
            modifier = Modifier.matchParentSize(),
        )
        // A soft shade on the text side, so the white words stay readable on the brightest scenes too.
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = 0.30f),
                    0.65f to Color.Transparent,
                ),
            ),
        )
        // Fan of covers, tilted like cards in a hand, floating gently.
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(width = 130.dp, height = 120.dp)) {
            m.songs.take(3).forEachIndexed { i, s ->
                SongArt(
                    vm, s, 84.dp, corner = 18.dp,
                    modifier = Modifier.align(Alignment.Center).graphicsLayer {
                        val bob = sin(clock.value * 1.1f + i * 1.7f) * 3.dp.toPx()
                        rotationZ = (i - 1) * 9f + sin(clock.value * 0.8f + i) * 1.5f
                        translationX = (i - 1) * 20.dp.toPx()
                        translationY = (if (i == 1) -6.dp.toPx() else 0f) + bob
                        shadowElevation = 8.dp.toPx()
                        shape = RoundedCornerShape(18.dp)
                    }.zIndex(if (i == 1) 1f else 0f),
                )
            }
        }
        Column(Modifier.align(Alignment.TopStart).padding(top = 18.dp, start = 18.dp, end = 158.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = T.small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp), color = Color.White.copy(alpha = 0.88f))
            Text(m.title, style = T.h2.copy(fontSize = 24.sp, lineHeight = 28.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(countLabel(m.songs.size, "song"), style = T.small, color = Color.White.copy(alpha = 0.82f))
        }
        CircleButton(
            Ic.Play, "Play ${m.title}", onPlay, modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 18.dp),
            container = Color(0xFFFDFDFD), content = Color.Black, // not pure white: Mono draws card-coloured buttons without their circle
        )
    }
}

/** Resume from the "Continue listening" card: start playback if paused, then open the player. Reads the playback state itself, so Home does not recompose with it. */
@Composable
private fun ResumeButton(vm: MainViewModel, onOpenNowPlaying: () -> Unit) {
    val c = P.colors
    CircleButton(
        Ic.Play, "Resume", { if (!vm.isPlaying.value) vm.toggle(); onOpenNowPlaying() },
        size = 52.dp, container = c.accent, content = c.onAccent,
    )
}
