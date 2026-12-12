package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.Podcast
import com.skarif.kairos.online.RadioLanguage
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.motion.staggerIn
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline

/** Shows in Hindi, Bengali and English (Apple's directory, plus YouTube's podcast playlists), and search across all of them. */
@Composable
fun PodcastsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenNowPlaying: () -> Unit = {}, onOpen: (Podcast) -> Unit) {
    val langs = RadioLanguage.entries
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    // Searched when the keyboard's search key is pressed; clearing the box goes back to the tab.
    var searched by rememberSaveable { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    val lang = langs[tab]
    val term = searched.takeIf { query.isNotBlank() }.orEmpty()
    val loaded by produceState<Loadable<List<Podcast>>>(Loadable.Loading, lang, term, attempt) {
        value = Loadable.Loading
        value = if (term.isNotBlank()) vm.onlineUi.podcastSearch(term) else vm.onlineUi.podcastsTop(lang)
    }
    // YouTube's podcast playlists for the same tab or search; the row hides when it finds none.
    val youtube by produceState<List<OnlineItem>>(emptyList(), lang, term) {
        value = emptyList()
        value = (vm.onlineUi.youtubePodcasts(term.ifBlank { if (lang == RadioLanguage.ENGLISH) "top" else lang.label }) as? Loadable.Ready)?.value.orEmpty()
    }
    val nav = LocalOnlineNav.current
    val resume by vm.continueEpisodes.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline("Pod" to false, "casts" to true), onBack, name = "Podcasts", subtitle = "Stories, talks and shows") {
                    Segmented(langs.map { it.label }, tab, { tab = it; query = ""; searched = "" }, Modifier.fillMaxWidth())
                    SearchField(query, { query = it }, "Search podcasts", height = 52.dp, onSubmit = { searched = query })
                }
            }
            // Episodes you stopped partway: each picks up where you left it.
            if (resume.isNotEmpty() && term.isBlank()) {
                item(key = "resume-h") { SectionTitle("Continue listening", count = resume.size) }
                items(resume, key = { "r${it.id}" }) { s ->
                    SongRow(s, false, vm, sayOnline = false) { vm.play(listOf(s), 0, from = s.album); onOpenNowPlaying() }
                }
            }
            if (youtube.isNotEmpty()) item(key = "yt") {
                CardShelf(vm, "On YouTube", youtube, onSong = {}) { (it as? OnlineItem.Collection)?.let { c -> nav.collection(c.id) } }
            }
            item(key = "list-h") { SectionTitle(if (term.isNotBlank()) "Results for \"$term\"" else "${lang.label} podcasts") }
            when (val l = loaded) {
                is Loadable.Failed -> item(key = "fail") { Status(l.message, "Try again" to { attempt++ }) }
                is Loadable.Loading -> items(6) { SkeletonRow() }
                is Loadable.Ready -> if (l.value.isEmpty()) item(key = "empty") {
                    EmptyState(Ic.Search, "No podcasts found", "Try another search.")
                } else itemsIndexed(l.value, key = { _, p -> p.feed }) { i, p ->
                    Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) { PodcastRow(vm, p) { onOpen(p) } }
                }
            }
        }
        CompactTitleBar("Podcasts", list)
    }
}

@Composable
private fun PodcastRow(vm: MainViewModel, p: Podcast, onClick: () -> Unit) {
    val c = P.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).cardClick("Open ${p.title}", onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RemoteArt(vm, p.art, 56.dp, corner = 14.dp)
        Column(Modifier.weight(1f)) {
            Text(p.title, style = T.title, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (p.author.isNotBlank()) Text(p.author, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One show: its episodes, newest first. Playing one queues the older ones after it. */
@Composable
fun PodcastScreen(vm: MainViewModel, p: Podcast, onBack: () -> Unit, onOpenNowPlaying: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<Loadable<List<SongEntity>>>(Loadable.Loading, p.feed, attempt) {
        value = Loadable.Loading
        value = vm.onlineUi.podcastEpisodes(p)
    }
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val nowSongId by vm.nowSongId.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline(p.title to false), onBack, name = "Podcast", subtitle = p.author.ifBlank { null }) {
                    RemoteArt(vm, p.art, 140.dp, corner = 20.dp)
                }
            }
            when (val l = loaded) {
                is Loadable.Failed -> item(key = "fail") { Status(l.message, "Try again" to { attempt++ }) }
                is Loadable.Loading -> items(6) { SkeletonRow() }
                is Loadable.Ready -> {
                    item(key = "eps-h") { SectionTitle("Episodes", count = l.value.size) }
                    itemsIndexed(l.value, key = { _, s -> s.id }) { i, s ->
                        Box(Modifier.animateItem().staggerIn(i, offsetY = 10.dp)) {
                            SongRow(s, s.id == nowSongId, vm, favourite = s.id in favs, sayOnline = false) {
                                vm.play(l.value, i, from = p.title); onOpenNowPlaying()
                            }
                        }
                    }
                }
            }
        }
        CompactTitleBar(p.title, list)
    }
}
