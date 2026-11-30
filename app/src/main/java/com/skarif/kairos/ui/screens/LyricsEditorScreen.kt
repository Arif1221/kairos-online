package com.skarif.kairos.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skarif.kairos.lyrics.LrcWriter
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * Fix the lyrics by hand: change words, move lines in time, add a line where one is missing,
 * drop one that is wrong. What you save becomes this song's lyrics (it wins over the file,
 * the .lrc and anything downloaded) until you revert it.
 *
 * Two honest rules: changing a line's words drops its word-by-word timing (there is nothing
 * true left to keep — the fill falls back to sweeping evenly), and moving a line keeps it.
 * Times are nudged, never typed, so a line can never end up with a time that does not parse.
 */
@Composable
fun LyricsEditorScreen(vm: MainViewModel, lyrics: Lyrics, onDone: () -> Unit) {
    val c = P.colors
    val position = rememberLivePosition(vm)
    // The line as it was, kept beside the edit: unchanged words keep their word times.
    data class Row(val timeMs: Long, val text: String, val original: LyricLine?)
    val rows = remember(lyrics) {
        mutableStateListOf<Row>().apply { lyrics.lines.forEach { add(Row(it.timeMs, it.text, it)) } }
    }
    var confirmRevert by remember { mutableStateOf(false) }

    fun shiftAll(deltaMs: Long) {
        for (i in rows.indices) rows[i] = rows[i].copy(timeMs = (rows[i].timeMs + deltaMs).coerceAtLeast(0))
    }

    fun save() {
        val built = if (lyrics.synced) {
            val lines = rows.sortedBy { it.timeMs.coerceAtLeast(0) }.map { r ->
                val orig = r.original
                val t = r.timeMs.coerceAtLeast(0)
                if (orig != null && r.text == orig.text) orig.moved(t, t - orig.timeMs)
                else LyricLine(t, r.text, orig?.voice ?: 0, null, null, -1)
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
            Text(
                if (lyrics.synced) "Tap a line's words to fix them. Nudge its time, or set it to where the song is now. " +
                    "Changing words drops that line's word-by-word timing; moving it keeps it."
                else "Tap a line's words to fix them. These lyrics have no timing, so there is nothing to move.",
                Modifier.padding(horizontal = 18.dp), style = T.small, color = c.muted,
            )
            if (lyrics.synced) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Move all:", style = T.small.copy(fontWeight = FontWeight.Bold), color = c.text)
                    Pill("−1 s", { shiftAll(-1000) })
                    Pill("−0.1 s", { shiftAll(-100) })
                    Pill("+0.1 s", { shiftAll(100) })
                    Pill("+1 s", { shiftAll(1000) })
                }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(rows, key = { i, _ -> i }) { i, row ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(12.dp)).background(c.card)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (lyrics.synced) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(LrcWriter.formatTime(row.timeMs.coerceAtLeast(0)), style = T.small.copy(fontWeight = FontWeight.Bold), color = c.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.clickable { rows[i] = row.copy(timeMs = (row.timeMs - 100).coerceAtLeast(0)) }.padding(4.dp)) {
                                        Text("−0.1", style = T.small, color = c.accent)
                                    }
                                    Box(Modifier.clickable { rows[i] = row.copy(timeMs = row.timeMs + 100) }.padding(4.dp)) {
                                        Text("+0.1", style = T.small, color = c.accent)
                                    }
                                }
                                Box(Modifier.clickable { rows[i] = row.copy(timeMs = position.value) }.padding(4.dp)) {
                                    Text("Now", style = T.small.copy(fontWeight = FontWeight.Bold), color = c.accent)
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        BasicTextField(
                            row.text, { rows[i] = row.copy(text = it) },
                            Modifier.weight(1f),
                            textStyle = T.body.copy(fontSize = 16.sp, color = c.text),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                        )
                        Box(Modifier.clickable { rows.removeAt(i) }.padding(6.dp)) {
                            Text("✕", style = T.body.copy(fontSize = 16.sp), color = c.muted)
                        }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Add a line", {
                            val t = if (lyrics.synced) position.value else -1
                            rows.add(Row(t, "", null))
                        }, icon = Ic.Plus)
                        if (lyrics.source == Lyrics.SOURCE_EDITED) {
                            if (!confirmRevert) {
                                Pill("Revert to the original lyrics", { confirmRevert = true }, icon = Ic.Close)
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill("Keep my edit", { confirmRevert = false })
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
    }
}
