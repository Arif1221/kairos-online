package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.depth
import com.skarif.kairos.ui.components.glassLight
import com.skarif.kairos.ui.components.frosted
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.shape.CircleShape
import com.skarif.kairos.ui.components.SourceToggle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Immutable
import androidx.compose.animation.togetherWith
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.components.cardClick
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.material3.Icon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.skarif.kairos.data.ThemeMode
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.ui.motion.Motion

/**
 * The side menu. It slides in from the left edge on the sheet spring while the page behind dims,
 * follows your finger when you swipe it back (and springs back if you let go early), and plays
 * itself out before [onClose] runs, whether closed by Back, the scrim, the X or a destination.
 *
 * Top to bottom: who you are (app, Online/Offline), what's playing, where to go (Browse, Your
 * music, Listening), then Settings and the theme at the foot, always in reach.
 * [current] is the route of the page behind the menu; its row is highlighted.
 */
@Composable
fun MenuDrawer(vm: MainViewModel, current: String? = null, onClose: () -> Unit, onNavigate: (String) -> Unit) {
    val c = P.colors
    val cur by vm.currentSong.collectAsStateWithLifecycle()
    // Only these few fields are read; derived, so the drawer rebuilds only when one of them changes.
    val nowState = vm.now.collectAsStateWithLifecycle()
    val sleepState = vm.sleep.collectAsStateWithLifecycle()
    val queueShown by remember { derivedStateOf { nowState.value.shownSize } }
    val isPlaying by remember { derivedStateOf { nowState.value.isPlaying } }
    val videoActive by remember { derivedStateOf { nowState.value.videoActive } }
    val sleepOn by remember { derivedStateOf { sleepState.value.active } }
    val togetherOn = vm.together.collectAsStateWithLifecycle().value != com.skarif.kairos.online.ListenTogether.Mode.Off
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenW = LocalConfiguration.current.screenWidthDp
    // About 70% of the screen, at most 296 dp: wider left the rows with a lot of empty space.
    val drawerW = (screenW * 0.7f).toInt().coerceIn(248, 296).dp
    val widthPx = with(density) { drawerW.toPx() }
    // 0 closed, 1 open. The finger's pull is [dragPx] (≤ 0), applied on top in the same frame.
    val open = remember { Animatable(0f) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open.animateTo(1f, Motion.sheet()) }
    fun close(then: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        // Navigate at once (the page underneath starts moving), close on top of it.
        then?.invoke()
        scope.launch {
            val from = (open.value + dragPx / widthPx).coerceIn(0f, 1f)
            dragPx = 0f
            open.snapTo(from)
            open.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            onClose()
        }
    }
    BackHandler { close() }
    val shownFraction = { (open.value + dragPx / widthPx).coerceIn(0f, 1f) }

    @Immutable
    data class DrawerItem(val label: String, val route: String, val icon: ImageVector, val badge: String? = null, val live: Boolean = false)

    val browse = listOf(
        DrawerItem("Home", "home", Ic.Home),
        DrawerItem("Search", "search", Ic.Search),
        DrawerItem("Library", "library", Ic.Library),
    )
    val music = listOfNotNull(
        DrawerItem("Playlists", "playlists", Ic.Playlist, playlists.size.takeIf { it > 0 }?.toString()),
        vm.onlineName?.let { DrawerItem("Downloads", "downloads", Ic.DownArrow) },
        vm.onlineName?.let { DrawerItem("Import from Spotify", "online/spotify", Ic.Playlist) },
        vm.onlineName?.let { DrawerItem("Radio", "radio", Ic.Radio) },
        vm.onlineName?.let { DrawerItem("Podcasts", "podcasts", Ic.Mic) },
    )
    val listening = listOfNotNull(
        DrawerItem("Queue", "queue", Ic.Queue, queueShown.takeIf { it > 0 }?.toString()),
        DrawerItem("Equalizer", "eq", Ic.Sliders, if (settings.eqEnabled) "On" else null, live = settings.eqEnabled),
        DrawerItem("Sleep timer", "sleep", Ic.Clock, if (sleepOn) "On" else null, live = sleepOn),
        vm.onlineName?.let { DrawerItem("Listen together", "together", Ic.Together, if (togetherOn) "On" else null, live = togetherOn) },
        DrawerItem("Statistics", "stats", Ic.Stats),
    )

    // Each block arrives a beat after the one above, tied to the drawer's own progress.
    fun Modifier.arrive(index: Int): Modifier = graphicsLayer {
        // The last block (5) must reach 1 when the drawer is open: 0.2 + 5 * 0.08 + 0.4.
        val p = ((open.value - 0.2f - index * 0.08f) / 0.4f).coerceIn(0f, 1f)
        alpha = p
        // Fades each draw by itself instead of through an offscreen buffer per block on every frame of the slide.
        compositingStrategy = CompositingStrategy.ModulateAlpha
        translationX = (1f - p) * -18.dp.toPx()
    }

    val template = P.style.template
    val meadow = template == com.skarif.kairos.data.AppTemplate.MEADOW
    val midnight = template == com.skarif.kairos.data.AppTemplate.MIDNIGHT
    val mono = template == com.skarif.kairos.data.AppTemplate.MONO

    @Composable
    fun DrawerRow(item: DrawerItem) {
        val here = item.route == current
        // Where you are: Kairos tints the row; Meadow lifts it as a glass pill; Midnight only lights the words.
        val rowBg by animateColorAsState(
            when { !here -> Color.Transparent; meadow -> Color.White.copy(alpha = 0.5f); midnight -> Color.Transparent; mono -> c.chip; else -> c.accent.copy(alpha = 0.14f) },
            tween(200), label = "drawerRow",
        )
        val press = remember { MutableInteractionSource() }
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pressScale(press, 0.97f)
                .clip(if (meadow) CircleShape else Shapes.small)
                .background(rowBg)
                .then(if (meadow && here) Modifier.border(1.dp, c.line, CircleShape) else Modifier)
                .selectable(here, interactionSource = press, indication = ripple(), role = Role.Button) {
                    close { onNavigate(item.route) }
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Midnight: a small dot in the album colour marks where you are.
            if (midnight) Box(Modifier.size(5.dp).clip(CircleShape).background(if (here) c.accent else Color.Transparent))
            Icon(item.icon, null, tint = if (here) c.accent else if (midnight) c.text.copy(alpha = 0.7f) else if (mono) c.muted else c.text, modifier = Modifier.size(21.dp))
            Text(
                item.label, Modifier.weight(1f),
                style = T.label.copy(fontWeight = if (template != com.skarif.kairos.data.AppTemplate.KAIROS) (if (here) FontWeight.SemiBold else FontWeight.Normal) else if (here) FontWeight.ExtraBold else FontWeight.SemiBold),
                // On its tinted row the accent word was hard to read; the icon keeps the colour.
                color = if (here && (meadow || midnight || mono)) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            item.badge?.let { b ->
                Text(
                    b,
                    Modifier.clip(CircleShape).background(if (item.live) c.accent else c.chip).padding(horizontal = 8.dp, vertical = 2.dp),
                    style = T.num.copy(fontSize = 11.sp), color = if (item.live) c.onAccent else c.muted,
                )
            }
        }
    }

    @Composable
    fun Group(items: List<DrawerItem>, index: Int) {
        // No headings: the rows speak for themselves; a hairline between groups is enough.
        Column(Modifier.arrive(index), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            items.forEach { DrawerRow(it) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // The dim follows the drawer, including while it's being dragged.
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(Color(0x80000000), alpha = shownFraction()) }
                .clickable(interactionSource = null, indication = null, onClickLabel = "Close menu") { close() },
        )
        // Meadow: a floating pane of liquid glass with a margin round it. Midnight: a black panel with a
        // thin edge. Kairos: the page-coloured panel with rounded outer corners.
        // Mono: a white sheet with small corners.
        val panelShape = if (meadow) RoundedCornerShape(36.dp) else if (mono) RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp) else RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)
        Column(
            Modifier
                .then(if (meadow) Modifier.statusBarsPadding().navigationBarsPadding().padding(10.dp) else Modifier)
                .fillMaxHeight()
                .width(drawerW)
                .graphicsLayer {
                    translationX = -(widthPx + if (meadow) 20.dp.toPx() else 40.dp.toPx()) * (1f - shownFraction()) // the extra keeps its shadow off-screen too
                    // A fixed depth: the shadow slides in with the panel. Scaling it with the slide made the
                    // phone rebuild the tall panel's shadow on every frame.
                    shadowElevation = (if (midnight) 0.dp else 18.dp).toPx()
                    shape = panelShape
                    clip = true
                }
                .semantics { paneTitle = "Menu" }
                // Swipe it back to the left: it follows the finger, and closes past a third or on a flick.
                .pointerInput(Unit) {
                    val vt = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { vt.resetTracking() },
                        onDragEnd = {
                            val v = vt.calculateVelocity().x
                            if (dragPx < -widthPx / 3f || v < -1200f) close()
                            else scope.launch { animate(dragPx, 0f, initialVelocity = v, animationSpec = Motion.spatial()) { x, _ -> dragPx = x } }
                        },
                        onDragCancel = { scope.launch { animate(dragPx, 0f, animationSpec = Motion.spatial()) { x, _ -> dragPx = x } } },
                    ) { ch, d ->
                        if (closing) return@detectHorizontalDragGestures
                        vt.addPosition(ch.uptimeMillis, ch.position)
                        // Past fully open it only gives a little, like a rubber band.
                        dragPx = (dragPx + d).let { if (it > 0f) it * 0.25f else it }.coerceIn(-widthPx, 24.dp.toPx())
                    }
                }
                .then(
                    when {
                        meadow -> Modifier.frosted(panelShape, Color(0xFFF3F5EF), blur = 12.dp, lift = -0.3f, lens = 1.08f, active = { open.value > 0.999f && dragPx == 0f }).glassLight(panelShape, c.dark)
                        midnight -> Modifier.background(Color(0xFF07060A)).drawBehind { drawLine(Color.White.copy(alpha = 0.12f), Offset(size.width - 0.5f, 0f), Offset(size.width - 0.5f, size.height), 1f) }
                        mono -> Modifier.background(c.card)
                        // The blur is redrawn every frame the panel moves, which made the slide stutter: it slides on a
                        // firm tint and turns to glass once it has settled (and again while you drag it).
                        else -> Modifier.frosted(panelShape, c.bg, blur = 56.dp, lift = 0.08f, edge = false, active = { open.value > 0.999f && dragPx == 0f })
                    },
                )
                .then(if (meadow) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()),
        ) {
            // ---- Who and what
            Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    com.skarif.kairos.ui.components.KairosLogo(40.dp)
                    Text(
                        mixedHeadline("Kairos " to false, "Music" to true),
                        Modifier.weight(1f).semantics { heading() }, style = T.h2, color = c.text, maxLines = 1,
                    )
                    CircleButton(Ic.Close, "Close menu", { close() }, size = 40.dp, container = c.chip, content = c.text, iconSize = 18.dp)
                }
                // Online/Offline: the same switch as on the artist and album pages.
                Row(Modifier.arrive(0), verticalAlignment = Alignment.CenterVertically) {
                    Text("Music", Modifier.weight(1f), style = T.label, color = c.text)
                    SourceToggle(!settings.offlineMode, { on -> vm.setOfflineMode(!on) })
                }
                cur?.let { song ->
                    val src = if (song.volume == ONLINE_VOLUME) "Online" else "On this phone"
                    val media = if (videoActive) "Video" else "Audio"
                    when {
                        // Meadow: the cover as a photo card, the song on it in white, a white play pill.
                        meadow -> Box(
                            Modifier.arrive(1).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(28.dp))
                                .cardClick("Open now playing") { close { onNavigate("now") } },
                        ) {
                            val cover = rememberCover(vm, song)
                            cover?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.4f to Color.Transparent, 1f to Color(0xA6000000))))
                            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, style = T.rowTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$media · $src", style = T.small, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                CircleButton(if (isPlaying) Ic.Pause else Ic.Play, if (isPlaying) "Pause" else "Play", vm::toggle, size = 42.dp, container = Color.White, content = Color(0xFF161915), iconSize = 18.dp)
                            }
                        }
                        // Midnight: the cover as a round disc, thin words, an outlined play button.
                        midnight -> Row(
                            Modifier.arrive(1).fillMaxWidth().cardClick("Open now playing") { close { onNavigate("now") } }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(Modifier.size(56.dp).clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape).padding(4.dp)) { SongArt(vm, song, 48.dp, corner = 24.dp) }
                            Column(Modifier.weight(1f)) {
                                Text(song.title, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$media · $src", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape).clickable(role = Role.Button, onClickLabel = if (isPlaying) "Pause" else "Play") { vm.toggle() },
                                contentAlignment = Alignment.Center,
                            ) { Icon(if (isPlaying) Ic.Pause else Ic.Play, null, tint = c.text, modifier = Modifier.size(18.dp)) }
                        }
                        else -> Row(
                        Modifier
                            .arrive(1)
                            .fillMaxWidth()
                            .depth(Shapes.item)
                            .clip(Shapes.item)
                            .background(if (mono) c.bg else c.card)
                            .cardClick("Open now playing") { close { onNavigate("now") } }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SongArt(vm, song, 46.dp, corner = 12.dp)
                        Column(Modifier.weight(1f)) {
                            Text(song.title, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$media · $src", style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        CircleButton(if (isPlaying) Ic.Pause else Ic.Play, if (isPlaying) "Pause" else "Play", vm::toggle, size = 40.dp, container = c.accent, content = c.onAccent, iconSize = 18.dp)
                    }
                }
                    }
                }
            // ---- Where to go
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Group(browse + music, 2)
                Box(Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(c.hairlineWidth).background(c.hairlineSoft))
                Group(listening, 3)
            }
            // ---- Always in reach: Settings and the theme
            Box(Modifier.fillMaxWidth().height(c.hairlineWidth).background(c.hairlineSoft))
            Row(
                Modifier.arrive(5).padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { DrawerRow(DrawerItem("Settings", "settings", Ic.Settings)) }
                val dark = when (settings.themeMode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; else -> c.dark }
                val next = when (settings.themeMode) { ThemeMode.LIGHT -> ThemeMode.DARK; ThemeMode.DARK -> ThemeMode.SYSTEM; else -> ThemeMode.LIGHT }
                // One button cycles Light → Dark → Auto; the label says what you're on.
                Row(
                    Modifier.clip(CircleShape).background(c.chip)
                        .clickable(role = Role.Button, onClickLabel = "Switch theme") { vm.updateSettings { it.copy(themeMode = next) } }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AnimatedContent(dark, transitionSpec = { (fadeIn(tween(180)) + scaleIn(initialScale = 0.6f)) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.6f)) }, label = "themeIcon") { d ->
                        Icon(if (d) Ic.Moon else Ic.Sun, null, tint = c.text, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        when (settings.themeMode) { ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"; else -> "Auto" },
                        style = T.smallStrong, color = c.text,
                    )
                }
            }
        }
    }
}
