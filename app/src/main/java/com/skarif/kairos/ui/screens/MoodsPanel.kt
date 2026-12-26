package com.skarif.kairos.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.playback.AmbientSound
import com.skarif.kairos.playback.AIRS
import com.skarif.kairos.playback.ASIDE
import com.skarif.kairos.playback.Mix
import com.skarif.kairos.playback.SOUND_KINDS
import com.skarif.kairos.playback.SongTone
import com.skarif.kairos.playback.moodName
import com.skarif.kairos.playback.with
import com.skarif.kairos.playback.withMood
import com.skarif.kairos.playback.withMoodFeel
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.ChoiceRow
import com.skarif.kairos.ui.components.Gate
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.components.settingAnchor
import com.skarif.kairos.ui.scenes.PictureTile
import com.skarif.kairos.ui.scenes.moodScene
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** Sounds under the music: a mood in one tap, how the song sounds, and a mix of your own. In the control panel and in Settings. */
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
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ASIDE.keys.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { name ->
                                PictureTile(name, if (name == "Off") null else moodScene(name), name == mood, Modifier.weight(1f), own = true) {
                                    vm.updateSettings { it.withMood(name) }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Card {
                ChoiceRow("Song tone", SongTone.entries, s.songTone, { it.label }, note = s.songTone.description + ".") { t -> vm.updateSettings { it.copy(songTone = t) } }
            }
            Card {
                SectionHeading("Mix your own")
                Mixer(s.moodMix) { id, v -> vm.updateSettings { it.moodMix.with(id, v).let { mix -> if (mix.isEmpty()) it.withMood("Off") else it.copy(moodMix = mix) } } }
            }
        }
    }
}

private fun blendName(v: Int) = if (v == 50) "Even" else if (v < 50) "Song first" else "Sounds first"

/** A slider for each sound that is on; the others wait below by kind, and a tap turns them on and off. [music]: also the tunes, which are only for Zen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Mixer(mix: Mix, music: Boolean = false, put: (AmbientSound, Int) -> Unit) {
    val c = P.colors
    Column(Modifier.animateContentSize()) {
        if (mix.isEmpty()) Text("Silent. Pick a sound to begin.", Modifier.padding(vertical = 14.dp), style = T.small, color = c.muted)
        AmbientSound.entries.filter { it in mix }.forEach { id ->
            key(id) {
                val level = mix[id] ?: 0
                val drag = rememberDrag { put(id, Math.round(it)) }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(id.label, Modifier.width(112.dp), style = T.label, color = c.text)
                    Box(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${id.label}, how loud" }) {
                        KairosSlider(
                            value = drag.at ?: level.toFloat(), onValueChange = { drag.at = it }, valueRange = 0f..100f, steps = 19,
                            onValueChangeFinished = drag::end,
                            colors = SliderDefaults.colors(
                                thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                                activeTickColor = androidx.compose.ui.graphics.Color.Transparent, inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent,
                            ),
                        )
                    }
                    Text("${Math.round(drag.at ?: level.toFloat())}%", Modifier.width(40.dp), style = T.num, color = c.accent, textAlign = TextAlign.End)
                }
            }
        }
        SOUND_KINDS.filter { music || !it.second.first().tune }.forEach { (kind, sounds) ->
            Text(kind, Modifier.padding(top = 10.dp, bottom = 6.dp), style = T.small, color = c.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sounds.forEach { id -> Pill(id.label, { put(id, if (id in mix) 0 else 50) }, selected = id in mix) }
            }
        }
    }
}
