package com.skarif.kairos.ui.screens

import androidx.compose.foundation.background
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.skarif.kairos.lyrics.LrcWriter
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.lyrics.TapSync

/**
 * Fix the lyrics by hand, three ways:
 *  - Edit: change words, nudge a line's time, add or drop lines.
 *  - Sync lines: play the song and tap as each line starts. Turns plain lyrics into timed ones.
 *  - Sync words: tap as each word of a line is sung, for the karaoke fill; the last tap ends the line.
 * What you save becomes this song's lyrics (it wins over the file, the .lrc and anything
 * downloaded) until you revert it.
 *
 * Honest rules: changing a line's words drops its word timing (nothing true is left to keep);
 * moving a line keeps it. Times are tapped or nudged, never typed, so none can fail to parse.
 */
private enum class EditMode(val label: String) { EDIT("Edit"), LINES("Sync lines"), WORDS("Sync words") }

/** A line being edited. [wordsFor] is the text [words] were tapped for: stale once the text changes. */
private data class EditRow(
    val timeMs: Long,
    val text: String,
    val original: LyricLine?,
    val words: TapSync.Timing? = null,
    val wordsFor: String? = null,
)

@Composable
fun LyricsEditorScreen(vm: MainViewModel, lyrics: Lyrics, onDone: () -> Unit) {
    val c = P.colors
    val position = rememberLivePosition(vm)
    val rows = remember(lyrics) {
        mutableStateListOf<EditRow>().apply { lyrics.lines.forEach { add(EditRow(it.timeMs, it.text, it)) } }
    }
    // Plain lyrics become timed once every line has been tapped in "Sync lines".
    var synced by remember(lyrics) { mutableStateOf(lyrics.synced) }
    var mode by remember { mutableStateOf(EditMode.EDIT) }
    var confirmRevert by remember { mutableStateOf(false) }

    fun shiftAll(deltaMs: Long) {
        for (i in rows.indices) rows[i] = rows[i].copy(timeMs = (rows[i].timeMs + deltaMs).coerceAtLeast(0))
    }

    fun save() {
        val built = if (synced) {
            val lines = rows.filter { it.timeMs >= 0 }.sortedBy { it.timeMs }.map { r ->
                val orig = r.original
                val t = r.timeMs
                val w = r.words
                when {
                    w != null && r.wordsFor == r.text ->
                        LyricLine(t, r.text, orig?.voice ?: 0, w.starts, w.chars, w.endMs)
                    orig != null && r.text == orig.text && orig.timeMs >= 0 -> orig.moved(t, t - orig.timeMs)
                    else -> LyricLine(t, r.text, orig?.voice ?: 0, null, null, -1)
                }
            }
            Lyrics(true, lines, Lyrics.SOURCE_EDITED)
        } else {
            Lyrics(false, rows.map { LyricLine(-1, it.text) }, Lyrics.SOURCE_EDITED)
        }
        vm.saveEditedLyrics(LrcWriter.toLrc(built))
        onDone()
    }

    Box(Modifier.fillMaxSize().background(c.sheet).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircleButton(Ic.Down, "Back without saving", onDone, size = 44.dp, container = c.card, content = c.text)
                Text("Edit lyrics", Modifier.weight(1f), style = T.title, color = c.text)
                Pill("Save", ::save, accent = true)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EditMode.entries.forEach { m ->
                    // Word timing needs line times to hang from.
                    if (m != EditMode.WORDS || synced) Pill(m.label, { mode = m }, selected = mode == m, small = true)
                }
            }
            Spacer(Modifier.height(10.dp))
            when (mode) {
                EditMode.EDIT -> EditList(vm, rows, synced, position.value, lyrics, ::shiftAll, confirmRevert, { confirmRevert = it }, onDone)
                EditMode.LINES -> SyncLines(vm, rows, position.value) { synced = true }
                EditMode.WORDS -> SyncWords(vm, rows, position.value)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.EditList(
    vm: MainViewModel,
    rows: MutableList<EditRow>,
    synced: Boolean,
    now: Long,
    lyrics: Lyrics,
    shiftAll: (Long) -> Unit,
    confirmRevert: Boolean,
    setConfirmRevert: (Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val c = P.colors
    Text(
        if (synced) "Tap a line's words to fix them. Nudge its time, or set it to where the song is now. " +
            "Changing words drops that line's word timing; moving it keeps it."
        else "These lyrics have no timing. Fix the words here, then use Sync lines to time them as the song plays.",
        Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted,
    )
    if (synced) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Move all:", style = T.smallBold, color = c.text)
            Pill("−1 s", { shiftAll(-1000) }, small = true)
            Pill("−0.1 s", { shiftAll(-100) }, small = true)
            Pill("+0.1 s", { shiftAll(100) }, small = true)
            Pill("+1 s", { shiftAll(1000) }, small = true)
        }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(rows, key = { i, _ -> i }) { i, row ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(Shapes.small).background(c.card)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (synced) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (row.timeMs < 0) "--:--" else LrcWriter.formatTime(row.timeMs),
                            Modifier.clickable { if (row.timeMs >= 0) vm.seekTo(row.timeMs) },
                            style = T.smallBold, color = c.text,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.clickable { rows[i] = row.copy(timeMs = (row.timeMs - 100).coerceAtLeast(0)) }.padding(4.dp)) {
                                Text("−0.1", style = T.small, color = c.accent)
                            }
                            Box(Modifier.clickable { rows[i] = row.copy(timeMs = row.timeMs.coerceAtLeast(0) + 100) }.padding(4.dp)) {
                                Text("+0.1", style = T.small, color = c.accent)
                            }
                        }
                        Box(Modifier.clickable { rows[i] = row.copy(timeMs = now) }.padding(4.dp)) {
                            Text("Now", style = T.smallBold, color = c.accent)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column(Modifier.weight(1f)) {
                    BasicTextField(
                        row.text, { rows[i] = row.copy(text = it) },
                        Modifier.fillMaxWidth(),
                        textStyle = T.bodyLarge.copy(color = c.text),
                        cursorBrush = SolidColor(c.accent),
                    )
                    val wordTimed = (row.words != null && row.wordsFor == row.text) ||
                        (row.words == null && row.original?.hasWords() == true && row.original.text == row.text)
                    if (wordTimed) Text("Timed word by word", style = T.small, color = c.muted)
                }
                Box(Modifier.clickable { rows.removeAt(i) }.padding(6.dp)) {
                    Text("✕", style = T.bodyLarge, color = c.muted)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Add a line", { rows.add(EditRow(if (synced) now else -1, "", null)) }, icon = Ic.Plus)
                if (lyrics.source == Lyrics.SOURCE_EDITED) {
                    if (!confirmRevert) {
                        Pill("Revert to the original lyrics", { setConfirmRevert(true) }, icon = Ic.Close)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill("Keep my edit", { setConfirmRevert(false) })
                            Pill("Revert", { vm.clearEditedLyrics(); onDone() }, accent = true, icon = Ic.Close)
                        }
                        Text("This drops your edit and goes back to the song's own lyrics (or none).", style = T.small, color = c.muted)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** Play controls shared by both tap modes: back 3 s, play/pause. */
@Composable
private fun TapTransport(vm: MainViewModel, now: Long) {
    val c = P.colors
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircleButton(Ic.Prev, "Back 3 seconds", { vm.seekTo((now - 3000).coerceAtLeast(0)) }, size = 44.dp, container = c.card)
        CircleButton(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", { vm.toggle() }, size = 44.dp, container = c.card)
        Text(LrcWriter.formatTime(now.coerceAtLeast(0)), style = T.smallBold, color = c.text)
    }
}

/** The big round target the user taps in time with the song. */
@Composable
private fun TapPad(label: String, enabled: Boolean, onTap: () -> Unit) {
    val c = P.colors
    Box(
        Modifier.padding(horizontal = 18.dp, vertical = 12.dp).fillMaxWidth().height(120.dp).clip(Shapes.small)
            .background(if (enabled) c.accent else c.card).clickable(enabled = enabled, onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = T.title, color = if (enabled) c.onAccent else c.muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SyncLines(
    vm: MainViewModel, rows: MutableList<EditRow>, now: Long, onTimed: () -> Unit,
) {
    val c = P.colors
    var at by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    LaunchedEffect(at) { if (rows.isNotEmpty()) list.animateScrollToItem((at - 2).coerceAtLeast(0)) }
    Text(
        "Play the song and tap as each highlighted line starts. Tapped the wrong moment? Go back a line, rewind and tap again.",
        Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted,
    )
    Spacer(Modifier.height(10.dp))
    TapTransport(vm, now)
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(rows, key = { i, _ -> i }) { i, row ->
            val current = i == at
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(Shapes.small)
                    .background(if (current) c.card else c.sheet).clickable { at = i }.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(if (row.timeMs < 0) "--:--" else LrcWriter.formatTime(row.timeMs), style = T.smallBold, color = if (current) c.accent else c.muted)
                Text(row.text.ifBlank { "♪" }, Modifier.weight(1f), style = if (current) T.title else T.bodyLarge, color = if (i < at || current) c.text else c.muted)
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Back a line", { at = (at - 1).coerceAtLeast(0) }, small = true)
        Pill("Skip line", { at = (at + 1).coerceAtMost(rows.size) }, small = true)
    }
    val done = at >= rows.size
    TapPad(if (done) "All lines timed" else "Tap: line starts", !done) {
        if (at < rows.size) {
            // A line can't start before the one above it.
            val floor = if (at > 0) rows[at - 1].timeMs.coerceAtLeast(0) else 0L
            rows[at] = rows[at].copy(timeMs = now.coerceAtLeast(floor))
            at++
            if (rows.all { it.timeMs >= 0 }) onTimed()
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SyncWords(vm: MainViewModel, rows: MutableList<EditRow>, now: Long) {
    val c = P.colors
    // Start at the line playing now.
    var line by remember { mutableIntStateOf(rows.indexOfLast { it.timeMs in 0..now }.coerceAtLeast(0)) }
    val taps = remember(line) { mutableStateListOf<Long>() }
    val row = rows.getOrNull(line)
    val chars = remember(row?.text) { TapSync.wordStarts(row?.text.orEmpty()) }
    Text(
        "Rewind to just before the line, play, and tap as each word is sung. One more tap marks where the line ends.",
        Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted,
    )
    Spacer(Modifier.height(10.dp))
    TapTransport(vm, now)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Previous", { line = (line - 1).coerceAtLeast(0) }, small = true)
        Text("Line ${line + 1} of ${rows.size}", Modifier.weight(1f), style = T.smallBold, color = c.text, textAlign = TextAlign.Center)
        Pill("Next", { line = (line + 1).coerceAtMost(rows.lastIndex.coerceAtLeast(0)) }, small = true)
    }
    Box(Modifier.weight(1f).fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
        if (row != null) {
            val text = row.text
            Text(
                buildAnnotatedString {
                    for (w in chars.indices) {
                        val end = if (w + 1 < chars.size) chars[w + 1] else text.length
                        withStyle(SpanStyle(color = when {
                            w < taps.size -> c.accent
                            w == taps.size -> c.text
                            else -> c.muted
                        })) { append(text.substring(chars[w], end)) }
                    }
                    if (chars.isEmpty()) append("♪")
                },
                style = T.hero, textAlign = TextAlign.Center,
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Start over", {
            taps.clear()
            if (row != null && row.timeMs >= 0) vm.seekTo((row.timeMs - 1500).coerceAtLeast(0))
        }, small = true)
        if (row?.words != null && row.wordsFor == row.text) {
            Pill("Clear word timing", { rows[line] = row.copy(words = null, wordsFor = null) }, small = true)
        }
    }
    val allWords = chars.isNotEmpty() && taps.size >= chars.size
    TapPad(
        when {
            row == null || chars.isEmpty() -> "No words on this line"
            allWords -> "Tap: line ends"
            else -> "Tap: \"${row.text.substring(chars[taps.size]).trim().substringBefore(' ')}\""
        },
        row != null && chars.isNotEmpty(),
    ) {
        if (row == null) return@TapPad
        if (!allWords) {
            taps.add(now)
            return@TapPad
        }
        val timing = TapSync.wordTiming(row.text, taps, now) ?: return@TapPad
        // The line starts with its first word.
        rows[line] = row.copy(timeMs = timing.starts[0], words = timing, wordsFor = row.text)
        if (line < rows.lastIndex) line++ else taps.clear()
    }
}
