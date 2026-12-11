package com.skarif.kairos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.RadioLanguage
import com.skarif.kairos.online.RadioStations
import com.skarif.kairos.online.isRadio
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.theme.mixedHeadline

/** Live music radio in Hindi, Bengali and English, from Radio Browser. Hold a station to keep it in Your stations. */
@Composable
fun RadioScreen(vm: MainViewModel, onBack: () -> Unit, onOpenNowPlaying: () -> Unit) {
    val langs = RadioLanguage.entries
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    val lang = langs[tab]
    val loaded by produceState<Loadable<List<SongEntity>>>(Loadable.Loading, lang, attempt) {
        value = Loadable.Loading
        value = vm.onlineUi.radioStations(lang)
    }
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val mine = remember(favs) { favs.mapNotNull(vm::anySong).filter { it.isRadio } }
    val all = (loaded as? Loadable.Ready)?.value.orEmpty()
    // Only chips that would show something.
    val genres = remember(all) { lang.genres.filter { g -> all.count { RadioStations.inGenre(it, g) } >= 2 } }
    val shown = remember(all, genre, query) {
        all.filter { s ->
            (genre == null || RadioStations.inGenre(s, genre!!)) &&
                (query.isBlank() || s.title.contains(query.trim(), ignoreCase = true) || s.genre.contains(query.trim(), ignoreCase = true))
        }
    }
    // The whole list goes in the queue, so the player's dial and Next tune through it.
    fun play(list: List<SongEntity>, s: SongEntity) { vm.play(list, list.indexOf(s).coerceAtLeast(0), from = "${lang.label} radio"); onOpenNowPlaying() }
    fun row(list: List<SongEntity>, s: SongEntity): @Composable () -> Unit = {
        SongRow(s, s.id == nowSongId, vm, favourite = s.id in favs, sayOnline = false, onLongClick = { vm.toggleFavorite(s.id) }) { play(list, s) }
    }

    val list = rememberLazyListState()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline("Live " to false, "radio" to true), onBack, name = "Radio", subtitle = "Music stations, playing now") {
                    Segmented(langs.map { it.label }, tab, { tab = it; genre = null }, Modifier.fillMaxWidth())
                    SearchField(query, { query = it }, "Search ${lang.label} stations", height = 52.dp)
                    if (genres.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Pill("All", { genre = null }, selected = genre == null, small = true)
                        genres.forEach { g -> Pill(g, { genre = if (genre == g) null else g }, selected = genre == g, small = true) }
                    }
                }
            }
            if (mine.isNotEmpty()) {
                item(key = "mine-h") { SectionTitle("Your stations", count = mine.size) }
                items(mine, key = { "m${it.id}" }) { s -> Box(Modifier.animateItem()) { row(mine, s)() } }
            }
            item(key = "all-h") {
                SectionTitle("${lang.label} stations", count = shown.size.takeIf { loaded is Loadable.Ready })
            }
            when (val l = loaded) {
                is Loadable.Failed -> item(key = "fail") { Status(l.message, "Try again" to { attempt++ }) }
                is Loadable.Loading -> items(6, key = { "sk$it" }) { SkeletonRow() }
                is Loadable.Ready -> if (shown.isEmpty()) item(key = "empty") {
                    EmptyState(Ic.Radio, "No stations found", "Try another genre or search.")
                } else itemsIndexed(shown, key = { _, s -> "s${s.id}" }) { i, s ->
                    Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) { row(shown, s)() }
                }
            }
        }
        CompactTitleBar("Radio", list)
    }
}
