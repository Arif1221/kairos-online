package com.skarif.kairos.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import com.skarif.kairos.ui.components.PickHeading
import com.skarif.kairos.ui.components.scrollToTopFast
import com.skarif.kairos.ui.components.WordTabs
import com.skarif.kairos.ui.components.TabTop
import com.skarif.kairos.ui.components.MiniTop
import com.skarif.kairos.ui.components.MINI_AT
import kotlinx.coroutines.launch
import com.skarif.kairos.ui.theme.onNightPage
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.DoodleTitle
import com.skarif.kairos.ui.components.depth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateColorAsState
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.core.tween
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.components.cardSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import com.skarif.kairos.ui.theme.LocalPlayerColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.StatsRange
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.components.HatchedBars
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.skarif.kairos.data.Recap
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.OnTabReselected
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ShareBar
import com.skarif.kairos.ui.components.TabHeader
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.theme.Radius
import java.text.NumberFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Short duration: "45s", "12m", "3h 05m". */
fun hoursText(ms: Long): String {
    val sec = ms / 1000
    val m = sec / 60
    return when {
        sec < 60 -> "${sec}s"
        m < 60 -> "${m}m"
        else -> "${m / 60}h " + "%02dm".format(m % 60)
    }
}


/** 12408 -> "12,408" (in the phone's own style). */
private fun num(n: Int): String = NumberFormat.getIntegerInstance().format(n)

/** Listening statistics. Follows the theme; the chart card carries the accent. */
@Composable
fun StatsScreen(
    vm: MainViewModel, onMenu: () -> Unit,
    onOpenCollection: (String) -> Unit = {}, onOpenNowPlaying: () -> Unit = {},
) {
    val c = P.colors
    val st by vm.stats.collectAsStateWithLifecycle()
    val range by vm.statsRange.collectAsStateWithLifecycle()
    var story by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(0) }
    val rangeName = when (range) {
        StatsRange.WEEK -> "week"; StatsRange.MONTH -> "month"
        StatsRange.YEAR -> "year"; StatsRange.ALL -> "time with Kairos"
    }
    if (story) WrappedStory(vm, st, rangeName) { story = false }
    val sel by vm.selectedBar.collectAsStateWithLifecycle()
    val recap by vm.recap.collectAsStateWithLifecycle()
    val selected = if (sel in st.bars.indices) sel else st.bars.indices.maxByOrNull { st.bars[it].listenedMs } ?: -1
    val max = (st.bars.maxOfOrNull { it.listenedMs } ?: 0L).coerceAtLeast(1L)

    val scroll = rememberScrollState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val miniAt = with(androidx.compose.ui.platform.LocalDensity.current) { MINI_AT.roundToPx() }
    val shrunk by remember { derivedStateOf { scroll.value > miniAt } }
    val ranges: @Composable () -> Unit = { WordTabs(StatsRange.entries, range, { listOf("Week", "Month", "Year", "All time")[it.ordinal] }, vm::setStatsRange) }
    OnTabReselected(vm, "stats") { scroll.scrollToTopFast() }

    ScreenBackground {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(bottom = com.skarif.kairos.ui.components.pageFoot),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TabTop("Statistics", mixedHeadline(hoursText(st.totalMs) to false, " listened" to true), onMenu, { vm.zen.open() }, "Your listening, in numbers.", headline = true) { ranges() }
            val cardBg = c.cardSoft
            // Midnight: the chart is an outlined pane on black with only a breath of the album colour. Dark Mono and Stage: a
            // dark card, since their accent is white: a white slab glared and hid the white pill on it. The others fill it.
            val tpl = P.style.template
            // Kairos: a card like the others, with only the bars in the album colour: a whole slab of it shouted over the page.
            val calm = tpl == com.skarif.kairos.data.AppTemplate.KAIROS
            val quiet = tpl == com.skarif.kairos.data.AppTemplate.MIDNIGHT || c.dark && (tpl == com.skarif.kairos.data.AppTemplate.MONO || tpl == com.skarif.kairos.data.AppTemplate.STAGE)
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OnTop {
            val p = P.colors.fixed
            val chart = if (quiet || calm) p.copy(paint = remember(p) { derivedStateOf { com.skarif.kairos.ui.theme.Paint(p.accent, p.text) } }) else p
            Column(
                Modifier.staggerIn(0, offsetY = 18.dp).fillMaxWidth()
                    .then(if (calm) Modifier.cardSurface(Radius.card) else Modifier.depth(Shapes.card).clip(Shapes.card))
                    .then(if (calm) Modifier else if (quiet) Modifier.background(c.card).background(c.accent.copy(alpha = if (tpl == com.skarif.kairos.data.AppTemplate.MIDNIGHT) 0.10f else 0f)).border(1.dp, c.line, Shapes.card) else Modifier.background(c.accent)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (st.change.isNotBlank()) Text(st.change, style = T.small.copy(fontFeatureSettings = "tnum"), color = chart.onAccent.copy(alpha = 0.8f))
                CompositionLocalProvider(LocalPlayerColors provides chart) { HatchedBars(
                    values = st.bars.map { it.listenedMs.toFloat() / max },
                    labels = st.bars.map { it.label },
                    names = st.bars.map { it.name },
                    selected = selected,
                    tooltip = st.bars.getOrNull(selected)?.let { hoursText(it.listenedMs) },
                    onSelect = vm::selectBar,
                    bars = if (calm) c.accent else chart.onAccent,
                ) }
            } }
            if (st.plays == 0) {
                EmptyState(
                    Ic.Stats, "Nothing played in this $rangeName",
                    "Listen for a while and your plays, streaks and favourites will build up here.",
                    inset = 0.dp,
                )
            }
            // One part at a time under the chart, not one long page.
            if (st.plays > 0) PickHeading(listOf("Overview", "Top songs", "Top artists"), tab, { tab = it })
            if (tab == 1 && st.top.isNotEmpty()) OnTop { Column(
                Modifier.staggerIn(1, offsetY = 18.dp).fillMaxWidth().cardSurface(Radius.card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val mostListened = st.top.maxOf { it.listenedMs }.coerceAtLeast(1L)
                st.top.forEachIndexed { i, t ->
                    // Tap a top song to play the list from there.
                    Column(
                        Modifier.clip(Shapes.tiny)
                            .cardClick("Play ${t.song.title}") { vm.play(st.top.map { it.song }, i, "Top songs"); onOpenNowPlaying() }
                            // Room inside the clip, so the round corner doesn't cut the bar's end.
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "${i + 1}",
                            Modifier.width(20.dp),
                            style = T.num.copy(fontWeight = FontWeight.Bold),
                            color = if (i == 0) c.accent else c.muted,
                        )
                        SongArt(vm, t.song, 46.dp, corner = 14.dp)
                        Column(Modifier.weight(1f)) {
                            Text(t.song.title, style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(countLabel(t.plays, "play"), style = T.small.copy(fontFeatureSettings = "tnum"), color = c.muted)
                        }
                        Text(hoursText(t.listenedMs), style = T.num, color = c.text)
                    }
                    // Same share bar as Top artists, indented to sit under the title.
                    ShareBar(t.listenedMs.toFloat() / mostListened, if (i == 0) c.accent else c.accent.copy(alpha = 0.55f), Modifier.padding(start = 90.dp), height = 5.dp)
                    }
                }
            } }

            if (tab == 0 && st.plays > 0) {
                val numbers = listOf(
                    "Plays" to num(st.plays), "Songs" to num(st.uniqueSongs),
                    "Daily average" to hoursText(st.avgPerDayMs), "Streak" to countLabel(st.streakDays, "day"),
                    "Completed" to "${st.completedPct}%", "Peak hour" to st.peakHour.ifEmpty { "–" },
                )
                // One panel; Midnight's rings stand on the black page.
                val rings = tpl == com.skarif.kairos.data.AppTemplate.MIDNIGHT
                OnTop { Column(
                    Modifier.staggerIn(2, offsetY = 14.dp).fillMaxWidth().then(if (rings) Modifier else Modifier.cardSurface(Radius.card).padding(20.dp)),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    numbers.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { (label, value) -> StatNumber(label, value, rings, Modifier.weight(1f)) } } }
                } }
                Row(
                    Modifier.clip(Shapes.pill).clickable(role = Role.Button) { story = true }.padding(end = 18.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(c.ink), contentAlignment = Alignment.Center) { Icon(Ic.Play, null, tint = c.inkFg, modifier = Modifier.size(18.dp)) }
                    Text("Your $rangeName as a story", style = T.rowTitle, color = c.text)
                }
            }

            if (tab == 2 && st.topArtists.isNotEmpty()) {
                OnTop { Column(
                    Modifier.staggerIn(1, offsetY = 18.dp).fillMaxWidth().cardSurface(Radius.card)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val most = st.topArtists.first().second.coerceAtLeast(1L)
                    st.topArtists.forEachIndexed { i, (name, ms) ->
                        // Tap an artist to open their page.
                        Column(
                            Modifier.clip(Shapes.tiny).cardClick("Open $name") { onOpenCollection("artist:$name") }.padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${i + 1}", style = T.num.copy(fontWeight = FontWeight.Bold), color = if (i == 0) c.accent else c.muted)
                                Text(name, Modifier.weight(1f), style = T.rowTitle, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(hoursText(ms), style = T.num, color = c.text)
                            }
                            ShareBar(ms.toFloat() / most, if (i == 0) c.accent else c.accent.copy(alpha = 0.55f), height = 5.dp)
                        }
                    }
                } }
            }
            if (tab == 0 || st.plays == 0) recap?.let { Box(Modifier.staggerIn(5, offsetY = 18.dp)) { RecapCard(vm, it) } }
            }
        }
        if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS) MiniTop(
            hoursText(st.totalMs) + " listened.", { shrunk }, onMenu, { vm.zen.open() },
            { scope.launch { scroll.scrollToTopFast() } }, tabs = ranges,
        )
        else CompactTitleBar("Statistics", scroll)
    }
}

/** Wrapped-style "your year in music", from your own listening on this phone. */
@Composable
private fun RecapCard(vm: MainViewModel, r: Recap) {
    if (onNightPage()) { OnTop { RecapCard(vm, r) }; return }
    val c = P.colors
    val month = Month.of(r.topMonth).getDisplayName(TextStyle.FULL, Locale.getDefault())
    val calm = P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS
    val ink = if (calm) c.text else c.inkFg
    OnTop { Column(
        (if (calm) Modifier.fillMaxWidth().cardSurface() else Modifier.fillMaxWidth().depth(Shapes.card).clip(Shapes.card).background(c.ink)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Your ${r.year} in music", style = T.smallBold, color = ink.copy(alpha = 0.7f))
        Text("${num(r.minutes.toInt())} ${if (r.minutes == 1L) "minute" else "minutes"}", style = T.big.copy(fontSize = 36.sp, lineHeight = 38.sp), color = ink)
        Text(
            "${countLabel(r.plays, "play")} of ${countLabel(r.songs, "song")} by ${countLabel(r.artists, "artist")}" +
                (if (r.newArtists > 0) ", ${r.newArtists} of them new to you" else "") + ". You listened most in $month.",
            style = T.body, color = ink.copy(alpha = 0.85f),
        )
        r.topArtists.firstOrNull()?.let { (name, _) -> RecapLine("Top artist", name, ink) }
        r.topGenre?.let { RecapLine("Top genre", it, ink) }
        Text("Top songs", style = T.smallBold, color = ink.copy(alpha = 0.7f))
        r.topSongs.forEachIndexed { i, (song, ms) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}", Modifier.width(18.dp), style = T.title, color = ink.copy(alpha = 0.6f))
                SongArt(vm, song, 44.dp, corner = 14.dp)
                Column(Modifier.weight(1f)) {
                    Text(song.title, style = T.title, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, style = T.small, color = ink.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(hoursText(ms), style = T.small, color = ink)
            }
        }
    } }
}

@Composable
private fun RecapLine(label: String, value: String, ink: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = T.body, color = ink.copy(alpha = 0.7f))
        Text(value, style = T.title.copy(fontSize = 18.sp), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One number of the overview with its name under it; Midnight ([ring]) sets the number thin in a glass ring. */
@Composable
private fun StatNumber(label: String, value: String, ring: Boolean, modifier: Modifier) {
    val c = P.colors
    if (ring) Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(104.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(value, style = T.big.copy(fontSize = 24.sp, lineHeight = 26.sp, fontFeatureSettings = "tnum"), color = c.text, maxLines = 1) }
        Text(label, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = T.big.copy(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = c.text, maxLines = 1)
        Text(label, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
