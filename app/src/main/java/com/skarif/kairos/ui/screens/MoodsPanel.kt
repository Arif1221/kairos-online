package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.playback.AmbientSound
import com.skarif.kairos.playback.MOODS
import com.skarif.kairos.playback.Mix
import com.skarif.kairos.playback.SongTone
import com.skarif.kairos.playback.moodName
import com.skarif.kairos.playback.with
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.ChoiceRow
import com.skarif.kairos.ui.components.Gate
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.settingAnchor
import com.skarif.kairos.ui.scenes.PictureTile
import com.skarif.kairos.ui.scenes.moodScene
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** Sounds under the music: a mood in one tap, how the song sounds, and a slider for every sound. In the control panel and in Settings. */
@Composable
internal fun MoodsPanel(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    val making by vm.soundMaking.collectAsStateWithLifecycle()
    val mood = moodName(s.songTone, s.moodMix)
    Gate(s.outputMode != OutputMode.BIT_PERFECT, "Bit-perfect output sends the file untouched, so nothing can play with it. Switch to Hi-res in Settings > Audio to use moods.") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card {
                Text(
                    when {
                        making -> "Making the sound. Only the first time, a few seconds."
                        !playing && s.moodMix.isNotEmpty() -> "The sounds rest while the music is paused. Press play to hear them."
                        else -> "Sounds to play with your music. They are made on this phone, so nothing is downloaded."
                    },
                    Modifier.settingAnchor("Moods"), style = T.small, color = c.muted,
                )
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MOODS.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (name, m) ->
                                PictureTile(name, if (name == "Off") null else moodScene(name), name == mood, Modifier.weight(1f), own = true) {
                                    vm.updateSettings { it.copy(songTone = m.tone, moodMix = m.mix) }
                                }
                            }
                        }
                    }
                }
            }
            Card {
                ChoiceRow("Song tone", SongTone.entries, s.songTone, { it.label }, note = s.songTone.description + ".") { t -> vm.updateSettings { it.copy(songTone = t) } }
            }
            Card {
                SectionHeading("Mix your own")
                Mixer(s.moodMix) { id, v -> vm.updateSettings { it.copy(moodMix = it.moodMix.with(id, v)) } }
            }
        }
    }
}

/** A slider for every sound, the ones that were on when it opened first. A tap on the name turns it on and off. */
@Composable
internal fun Mixer(mix: Mix, put: (AmbientSound, Int) -> Unit) {
    val c = P.colors
    val order = remember { AmbientSound.entries.sortedByDescending { it in mix } }
    Column {
        order.forEach { id ->
            val level = mix[id] ?: 0
            val drag = rememberDrag { put(id, Math.round(it)) }
            val shown = Math.round(drag.at ?: level.toFloat())
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.width(112.dp).heightIn(min = 48.dp).toggleable(level > 0, role = Role.Switch) { put(id, if (it) 50 else 0) },
                    contentAlignment = Alignment.CenterStart,
                ) { Text(id.label, style = T.label, color = if (shown > 0) c.text else c.muted) }
                Box(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${id.label}, how loud" }) {
                    KairosSlider(
                        value = drag.at ?: level.toFloat(), onValueChange = { drag.at = it }, valueRange = 0f..100f, steps = 19,
                        onValueChangeFinished = drag::end,
                        colors = SliderDefaults.colors(
                            thumbColor = if (shown > 0) c.accent else c.muted, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                            activeTickColor = androidx.compose.ui.graphics.Color.Transparent, inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent,
                        ),
                    )
                }
                Text(if (shown > 0) "$shown%" else "Off", Modifier.width(40.dp), style = T.num, color = if (shown > 0) c.accent else c.muted, textAlign = TextAlign.End)
            }
        }
    }
}
