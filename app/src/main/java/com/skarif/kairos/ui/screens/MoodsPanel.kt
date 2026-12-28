package com.skarif.kairos.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.playback.AIRS
import com.skarif.kairos.playback.ASIDE
import com.skarif.kairos.playback.AmbientSound
import com.skarif.kairos.playback.Mix
import com.skarif.kairos.playback.SongTone
import com.skarif.kairos.playback.moodName
import com.skarif.kairos.playback.with
import com.skarif.kairos.playback.withMood
import com.skarif.kairos.playback.withMoodFeel
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.ChoiceRow
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.FoldCard
import com.skarif.kairos.ui.components.Gate
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.KairosSheet
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.components.icon
import com.skarif.kairos.ui.components.settingAnchor
import com.skarif.kairos.ui.components.wellFill
import com.skarif.kairos.ui.scenes.MoodPicker
import com.skarif.kairos.ui.scenes.PictureTile
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.theme.T

/** The moods in a sheet of their own, from the player and the side menu. */
@Composable
fun MoodsSheet(vm: MainViewModel, onBack: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    KairosSheet(onBack) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Moods", style = T.h1.copy(fontSize = 32.sp), color = c.text)
                    Text(moodName(s.moodMix) ?: "Your own mix", style = T.small, color = if (s.moodMix.isEmpty()) c.muted else c.accent)
                }
                CircleButton(Ic.Close, "Close", close)
            }
            MoodsPanel(vm)
        }
    }
}

/** Sounds under the music: a mood in one tap, how the song sounds, and a mix of your own. In [MoodsSheet] and in Settings. */
@Composable
internal fun MoodsPanel(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    val making by vm.soundMaking.collectAsStateWithLifecycle()
    val mood = moodName(s.moodMix)
    Gate(s.outputMode != OutputMode.BIT_PERFECT, "Bit-perfect output sends the file untouched, so nothing can play with it. Switch to Hi-res in Settings > Audio to use moods.") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card {
                Text(
                    when {
                        making -> "Getting the sound ready. Only the first time."
                        !playing && s.moodMix.isNotEmpty() -> "The sounds rest while the music is paused. Press play to hear them."
                        else -> "Real recordings to play with your music. They are in the app, so nothing is downloaded."
                    },
                    Modifier.settingAnchor("Moods"), style = T.small, color = c.muted,
                )
                LookSlider("Blend", blendName(s.moodBlend), s.moodBlend.toFloat(), 10f..100f, steps = 17, format = { blendName(Math.round(it)) }) { v -> vm.updateSettings { it.copy(moodBlend = Math.round(v)) } }
                ToggleRow(
                    "Scenes change the song", s.moodFeel, { on -> vm.updateSettings { it.withMoodFeel(on) } },
                    subtitle = AIRS[mood]?.let { "$mood: ${it.label}" } ?: "It sounds as if it played there",
                )
                MoodPicker(mood, { m -> PictureTile("Off", null, mood == "Off", m, shape = 0.72f) { vm.updateSettings { it.withMood("Off") } } }) { name -> vm.updateSettings { it.withMood(name) } }
            }
            Card {
                ChoiceRow("Song tone", SongTone.entries, s.songTone, { it.label }, note = s.songTone.description + ".") { t -> vm.updateSettings { it.copy(songTone = t) } }
            }
            FoldCard("Mix your own", if (s.moodMix.isEmpty()) "Silent" else s.moodMix.keys.joinToString(", ") { it.label }) {
                Mixer(s.moodMix) { id, v -> vm.updateSettings { it.moodMix.with(id, v).let { mix -> if (mix.isEmpty()) it.withMood("Off") else it.copy(moodMix = mix) } } }
            }
        }
    }
}

private fun blendName(v: Int) = if (v == 50) "Even" else if (v < 50) "Song first" else "Sounds first"

/** Every sound as a tile that is its own volume: a tap turns it on and off, sliding across it sets how loud. [music]: also the tunes, which are only for Zen. */
@Composable
internal fun Mixer(mix: Mix, music: Boolean = false, put: (AmbientSound, Int) -> Unit) {
    val c = P.colors
    // Zen shows only a few rows, so what is on comes first. Sorted once, or tiles would jump away from the finger.
    val sounds = remember { if (music) AmbientSound.entries.sortedBy { it !in mix } else AmbientSound.entries.filter { !it.tune } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tap to add, slide across for volume", Modifier.weight(1f), style = T.small, color = c.muted)
            if (mix.isNotEmpty()) Pill("Clear", { mix.keys.forEach { put(it, 0) } }, small = true)
        }
        sounds.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { id -> SoundTile(id, mix[id] ?: 0, Modifier.weight(1f)) { put(id, it) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SoundTile(id: AmbientSound, level: Int, modifier: Modifier, put: (Int) -> Unit) {
    val c = P.colors
    val drag = rememberDrag { put(Math.round(it / 5) * 5) }
    val now by rememberUpdatedState(level)
    val shown = Math.round((drag.at ?: level.toFloat()) / 5) * 5
    val on = shown > 0
    val fill by animateFloatAsState(shown / 100f, tween(if (drag.at != null) 60 else 220), label = "loud")
    val ink by animateColorAsState(if (on) c.text else c.muted, label = "ink")
    Box(
        modifier.height(76.dp).clip(Shapes.small).background(wellFill(if (c.dark) c.chip else c.card))
            .drawBehind { drawRect(c.fixed.accent.copy(alpha = if (c.fixed.dark) 0.38f else 0.30f), size = size.copy(width = size.width * fill)) }
            .border(1.dp, if (on) c.accent.copy(alpha = 0.8f) else c.muted.copy(alpha = 0.18f), Shapes.small)
            .pointerInput(id) {
                detectHorizontalDragGestures(onDragStart = { drag.at = now.toFloat() }, onDragEnd = drag::end, onDragCancel = drag::end) { change, dx ->
                    change.consume()
                    drag.at = ((drag.at ?: now.toFloat()) + dx / size.width * 100).coerceIn(0f, 100f)
                }
            }
            .toggleable(on, role = Role.Switch) { put(if (it) 50 else 0) }
            .semantics {
                contentDescription = id.label
                stateDescription = if (on) "$shown%" else "Off"
                progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), 0f..100f, 19)
                setProgress { put(Math.round(it / 5) * 5); true }
            },
    ) {
        if (on) Text("$shown", Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 8.dp).clearAndSetSemantics { }, style = T.num.copy(fontSize = 11.sp), color = c.text)
        Column(Modifier.align(Alignment.Center).padding(horizontal = 4.dp).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(id.icon, null, Modifier.size(24.dp), tint = ink)
            Text(id.label, style = T.small.copy(fontSize = 12.sp), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
