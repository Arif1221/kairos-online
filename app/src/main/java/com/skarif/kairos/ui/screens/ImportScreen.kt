package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.topGlow
import com.skarif.kairos.ui.theme.OnTop
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.online.ListImport
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.online.PlaylistLinks
import com.skarif.kairos.online.SpotifyImport
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.OnlineFeatures.ImportState
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.ActionSheet
import com.skarif.kairos.ui.components.CompactTitleBar
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PillMeter
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.SheetAction
import com.skarif.kairos.ui.components.cardClick
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.components.formatTime
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Makes a playlist from a link, a file or a pasted list of songs. [startLink] is imported at once (a link shared to Kairos). */
@Composable
fun PlaylistImportScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPlaylist: (Long) -> Unit, startLink: String? = null) {
    val c = P.colors
    val o = vm.onlineUi
    val state by o.import.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var link by rememberSaveable { mutableStateOf(startLink.orEmpty()) }
    var pasted by rememberSaveable { mutableStateOf("") }
    var fixing by remember { mutableStateOf<SpotifyImport.Track?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val busy = state is ImportState.Reading || state is ImportState.Reading2 || state is ImportState.Matching
    // Once: coming back to this page must not import it again.
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startLink) { if (startLink != null && !started) { started = true; o.importPlaylist(startLink) } }

    fun paste() {
        val text = clipboard.getText()?.text?.trim().orEmpty()
        when {
            text.isEmpty() -> vm.notify("Nothing copied yet")
            // Whatever was copied goes where it belongs.
            PlaylistLinks.parse(text) == null && ListImport.looksLikeList(text) -> { tab = 1; pasted = text }
            else -> { tab = 0; link = text }
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
                    val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readNBytesCompat(3_000_000) }
                    (name?.substringBeforeLast('.')?.ifBlank { null } ?: "Imported playlist") to bytes.decodeToString()
                }.getOrNull()
            }
            if (read == null) vm.notify("Couldn't read that file") else o.importList(read.first, read.second)
        }
    }

    ScreenBackground {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "head") {
                PageHeader(mixedHeadline("Import a " to false, "playlist" to true), onBack, name = "Import") {
                    Segmented(listOf("From a link", "File or list"), tab, { tab = it }, Modifier.fillMaxWidth())
                    if (tab == 0) {
                        val found = remember(link) { PlaylistLinks.parse(link) }
                        val start = { if (link.isBlank()) vm.notify("Paste a link first") else o.importPlaylist(link) }
                        SearchField(link, { link = it }, "Paste a playlist or album link…", height = 52.dp, onSubmit = { if (!busy) start() }, icon = Ic.PlaylistAdd)
                        Text(
                            when {
                                link.isBlank() -> "Spotify, YouTube Music, Apple Music or Deezer. The playlist must be public; no login needed."
                                found != null -> found.label
                                else -> "Not a playlist or album link yet"
                            },
                            Modifier.padding(horizontal = 6.dp), style = T.small, color = if (found != null) c.accent else c.muted,
                        )
                        ActionRow {
                            Pill("Paste", ::paste, icon = Ic.PlaylistAdd)
                            // Filled only when there is a link to import (or a running import to stop).
                            Pill(if (busy) "Stop" else "Import", { if (busy) o.resetImport() else start() }, accent = !busy && found != null, selected = busy, icon = if (busy) Ic.Close else Ic.DownArrow)
                        }
                    } else {
                        val songs = remember(pasted) { if (pasted.isBlank()) emptyList() else ListImport.parse(pasted) }
                        Text(
                            "A .csv from an export site (Exportify, TuneMyMusic, Soundiiz), an .m3u, or a list with one \"Artist - Title\" on each line.",
                            Modifier.padding(horizontal = 6.dp), style = T.small, color = c.muted,
                        )
                        if (songs.isNotEmpty()) OnTop { Column(Modifier.fillMaxWidth().cardSurface(Radius.item, c.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${countLabel(songs.size, "song")} copied", style = T.title, color = c.text)
                            songs.take(3).forEach { Text(listOf(it.title, it.artist).filter(String::isNotBlank).joinToString(" · "), style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            if (songs.size > 3) Text("and ${songs.size - 3} more", style = T.small, color = c.muted)
                        } }
                        ActionRow {
                            if (busy) Pill("Stop", { o.resetImport() }, selected = true, icon = Ic.Close)
                            else {
                                if (songs.isNotEmpty()) Pill("Import list", { o.importList("Imported playlist", pasted) }, accent = true, icon = Ic.DownArrow)
                                else Pill("Paste a list", ::paste, icon = Ic.PlaylistAdd)
                                Pill("Choose file", { pickFile.launch(arrayOf("text/*", "audio/x-mpegurl", "audio/mpegurl", "application/vnd.ms-excel", "application/octet-stream", "*/*")) }, accent = songs.isEmpty(), icon = Ic.Folder)
                            }
                        }
                    }
                }
            }
            if (state != ImportState.Idle) item(key = "state") {
                OnTop { Column(
                    Modifier.padding(horizontal = 18.dp).fillMaxWidth().cardSurface(Radius.card, c.card).padding(16.dp).animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ImportProgress(state, onOpenPlaylist, onAgain = { link = ""; pasted = ""; o.resetImport() }, onRetry = {
                        if (tab == 0 && link.isNotBlank()) o.importPlaylist(link) else if (pasted.isNotBlank()) o.importList("Imported playlist", pasted) else o.resetImport()
                    })
                } }
            }
            (state as? ImportState.Done)?.missing?.takeIf { it.isNotEmpty() }?.let { missing ->
                item(key = "missing-h") {
                    SectionTitle("Not found", Modifier.padding(top = 8.dp), count = missing.size)
                    Text("Tap one to pick the right song for it.", Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted)
                }
                items(missing.size, key = { "m$it-${missing[it].title}" }) { i ->
                    val t = missing[i]
                    OnTop { Row(
                        Modifier.animateItem().fillMaxWidth().padding(horizontal = 18.dp)
                            .cardClick("Find ${t.title}", shape = Shapes.art) { fixing = t }
                            .background(com.skarif.kairos.ui.components.frostedWhite(c.card)).topGlow().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist.ifBlank { "Unknown artist" }, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Ic.Search, null, tint = c.muted, modifier = Modifier.size(18.dp))
                    } }
                }
            }
        }
        CompactTitleBar("Import", list)
    }
    fixing?.let { t -> PickMatchSheet(vm, t) { fixing = null } }
}

@Composable
private fun ImportProgress(state: ImportState, onOpenPlaylist: (Long) -> Unit, onAgain: () -> Unit, onRetry: () -> Unit) {
    val c = P.colors
    when (state) {
        ImportState.Idle -> {}
        ImportState.Reading -> Text("Reading the playlist…", style = T.body, color = c.text)
        is ImportState.Reading2 -> Text(
            if (state.total > 0) "Reading the playlist: ${state.read} of ${state.total}…" else "Reading the playlist: ${state.read} songs so far…",
            style = T.body, color = c.text,
        )
        is ImportState.Matching -> {
            val total = state.total.coerceAtLeast(1)
            Text(state.name, style = T.h2, color = c.text)
            PillMeter(state.done * 20 / total, 20, c.accent, height = 10.dp)
            Text("Finding songs: ${state.done} of ${state.total} · ${state.found} found", style = T.body, color = c.muted)
            Text("You can leave this page; it carries on while Kairos is open.", style = T.small, color = c.muted)
        }
        is ImportState.Done -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Ic.Check, null, Modifier.size(22.dp), tint = c.accent)
                Text(state.name, style = T.h2, color = c.text)
            }
            Text(
                when (state.added) {
                    null -> "Made a playlist with ${state.found} of ${state.total} songs."
                    0 -> "You imported this before, and nothing is new since."
                    else -> "You imported this before: ${countLabel(state.added, "new song")} added to it."
                } + if (state.maybeCut) " ${state.provider.ifBlank { "The service" }} didn't share all of it" + (state.whyCut?.let { " ($it)." } ?: ".") else "",
                style = T.body, color = c.muted,
            )
            ActionRow {
                Pill("Open playlist", { onOpenPlaylist(state.playlistId) }, accent = true, icon = Ic.Play)
                Pill("Import another", onAgain)
            }
        }
        is ImportState.Failed -> {
            Text(state.message, style = T.body, color = c.text)
            Pill("Try again", onRetry, icon = Ic.Refresh)
        }
    }
}

/** The search results for a song the import couldn't place; the one picked goes into the playlist. */
@Composable
private fun PickMatchSheet(vm: MainViewModel, t: SpotifyImport.Track, onDismiss: () -> Unit) {
    val nav = LocalOnlineNav.current
    val query = "${t.title} ${SpotifyImport.firstArtist(t.artist)}".trim()
    val hits by produceState<List<SongEntity>?>(null, t) { value = vm.onlineUi.searchSongs(query).take(6) }
    ActionSheet(
        title = t.title, subtitle = t.artist.ifBlank { null },
        groups = listOf(
            when {
                hits == null -> listOf(SheetAction("Looking…", keepOpen = true))
                hits!!.isEmpty() -> listOf(SheetAction("Nothing found", keepOpen = true))
                else -> hits!!.map { s -> SheetAction(s.title, Ic.Plus, subtitle = "${s.artist} · ${formatTime(s.durationMs)}") { vm.onlineUi.fixMissing(t, s); vm.notify("Added ${s.title}") } }
            },
            listOf(SheetAction("Search yourself", Ic.Search) { nav.search(query, OnlineKind.SONGS) }),
        ),
        onDismiss = onDismiss,
    )
}

/** At most [max] bytes: a wrongly picked film must not fill the memory. (InputStream.readNBytes needs Android 13.) */
private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(16_384)
    while (out.size() < max) { val n = read(buf, 0, minOf(buf.size, max - out.size())); if (n < 0) break; out.write(buf, 0, n) }
    return out.toByteArray()
}
