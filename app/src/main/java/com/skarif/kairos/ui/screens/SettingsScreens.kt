package com.skarif.kairos.ui.screens

import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.LyricsPreference
import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.HomeCardStyle
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.AppFont
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.ControlStyle
import com.skarif.kairos.data.KnobStyle
import com.skarif.kairos.data.Look
import com.skarif.kairos.data.LookPreset
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.data.PlayerLayout
import com.skarif.kairos.data.VisualizerStyle
import com.skarif.kairos.data.SeekStyle
import com.skarif.kairos.data.ReplayGainMode
import com.skarif.kairos.data.ThemeMode
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.ScanState
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.RadioCard
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SeekPreview
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline

private val SWATCHES = listOf(
    0xFFBD3657.toInt() to "Raspberry", 0xFF288278.toInt() to "Teal", 0xFF5B85B4.toInt() to "Blue",
    0xFFEF75AD.toInt() to "Pink", 0xFFF8C630.toInt() to "Yellow",
    0xFF7C5CE0.toInt() to "Violet", 0xFFF07C2E.toInt() to "Orange", 0xFF3FA46A.toInt() to "Green", 0xFF2CB5C8.toInt() to "Cyan",
)

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    com.skarif.kairos.ui.components.ScreenHeader(title, onBack)
}

/** One tappable category on the Settings hub: an icon in an accent circle, a title, a one-line summary of the current choices. */
@Composable
private fun HubRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, summary: String, onClick: () -> Unit) {
    val c = P.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(com.skarif.kairos.ui.theme.Radius.art)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.tint), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.label, color = c.text, maxLines = 1)
            Text(summary, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(20.dp))
    }
}

/** A rounded card holding a few hub rows. */
@Composable
private fun HubGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier, content = { content() })
}

/** The seekbar style picker: a pinned live preview of the current choice over a scrolling list; tapping a row applies it at once. */
@Composable
private fun SeekStyleSheet(s: com.skarif.kairos.data.Settings, onPick: (SeekStyle) -> Unit, onDismiss: () -> Unit) {
    val c = P.colors
    com.skarif.kairos.ui.components.KairosSheet(onDismiss) { close ->
        val list = androidx.compose.foundation.lazy.rememberLazyListState(
            initialFirstVisibleItemIndex = (SeekStyle.entries.indexOf(s.seekStyle) - 1).coerceAtLeast(0),
        )
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Seekbar style", style = T.h2, color = c.text)
                    Text("${s.seekStyle.label}${if (s.seekStyle.tag.isNotEmpty()) " \u00B7 ${s.seekStyle.tag}" else ""}", style = T.small, color = c.muted)
                }
                Pill("Done", close, accent = true)
            }
            if (s.seekStyle != SeekStyle.BARS) {
                SeekPreview(s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = 64.dp, knob = s.look.knob, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
            }
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            ) {
                items(SeekStyle.entries.size) { i ->
                    val st = SeekStyle.entries[i]
                    val sel = st == s.seekStyle
                    val shape = RoundedCornerShape(com.skarif.kairos.ui.theme.Radius.item)
                    Column(
                        Modifier.fillMaxWidth().clip(shape)
                            .background(if (sel) c.tint else c.chip)
                            .border(if (sel) 2.dp else 1.dp, if (sel) c.accent else c.hairline, shape)
                            .selectable(selected = sel, role = Role.RadioButton, onClick = { onPick(st) })
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SeekPreview(st, s.seekMotion, Modifier.fillMaxWidth(), height = 44.dp, animate = false, knob = s.look.knob, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(st.label, style = T.label.copy(fontSize = 15.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(st.blurb, style = T.small.copy(fontSize = 12.sp), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (st.tag.isNotEmpty()) {
                                Text(
                                    st.tag, style = T.small.copy(fontSize = 11.sp), color = c.muted, maxLines = 1,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(c.card).padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onFolders: () -> Unit, onEqualizer: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val art by vm.artwork.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.addLrcFolder(uri)
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.backupTo(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.restoreFrom(uri)
    }
    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.setBackgroundImage(uri)
    }
    // The custom colour picker: hue, saturation and brightness, seeded from the colour now in use.
    val picking = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var pickingSeek by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (pickingSeek) SeekStyleSheet(s, { st -> vm.updateSettings { it.copy(seekStyle = st) } }, { pickingSeek = false })
    val seedHsv = androidx.compose.runtime.remember { FloatArray(3).also { android.graphics.Color.colorToHSV(s.fixedColor, it) } }
    val hue = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(seedHsv[0]) }
    val sat = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(seedHsv[1]) }
    val bri = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(seedHsv[2].coerceAtLeast(0.2f)) }
    fun applyCustomColour() {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue.floatValue, sat.floatValue, bri.floatValue))
        vm.updateSettings { it.copy(colorFromArt = false, fixedColor = argb) }
    }
    val songs by vm.songs.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val scan by vm.scan.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var confirmClear by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (confirmClear) ConfirmDialog(
        "Clear listening history?",
        "Stats, Most played, On repeat and your mixes start over. Favourites and playlists stay. Back up first if you might want it back.",
        confirm = "Clear", dismiss = "Keep",
        onConfirm = { vm.clearHistory(); confirmClear = false }, onDismiss = { confirmClear = false },
    )

    val pending by vm.pendingRestore.collectAsStateWithLifecycle()
    pending?.let { pr ->
        val p = pr.preview
        val made = if (p.createdAt > 0) java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(p.createdAt)) else "an unknown date"
        ConfirmDialog(
            "Restore this backup?",
            "Made $made${if (p.appVersion.isNotBlank()) " with Kairos ${p.appVersion}" else ""}.\n" +
                "${p.favourites} favourites, ${p.playlists} playlists (${p.covers} with covers), ${p.plays} plays, ${p.songs} songs, and settings.\n\n" +
                "Restoring only adds: nothing you have now is deleted. Playlists you already have are not added twice.",
            confirm = "Restore", dismiss = "Cancel",
            onConfirm = { vm.confirmRestore() }, onDismiss = { vm.cancelRestore() },
        )
    }
    val autoFolder by vm.autoBackupFolder.collectAsStateWithLifecycle()
    val autoLast by vm.autoBackupLast.collectAsStateWithLifecycle()
    val pickAutoFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.setAutoBackupFolder(uri)
    }

    PageColumn {
            if (page == null) {
                Header("Settings", onBack)
                Text(mixedHeadline("Make it " to false, "yours" to true), style = T.h1, color = c.text)
                if (vm.onlineAvailable) HubGroup {
                    ToggleRow(
                        "Offline mode", s.offlineMode, { v -> vm.setOfflineMode(v) },
                        if (s.offlineMode) "On: only the music on this phone and your downloads. No streaming, no online search, no lyrics or update lookups."
                        else "Off: streaming and online search are available alongside the music on this phone.",
                    )
                }
                val kind = if (s.colorFromArt) "album colours" else "fixed colour"
                HubGroup {
                    HubRow(Ic.Palette, "Appearance", "${s.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} theme, $kind") { page = "appearance" }
                    HubRow(Ic.Wave, "Seekbar and player", "${s.seekStyle.label}, ${s.look.knob.label.lowercase()} knob, ${s.look.controls.label.lowercase()} buttons") { page = "player" }
                }
                HubGroup {
                    HubRow(Ic.Lyrics, "Lyrics", if (s.readEmbeddedLyrics) "Embedded and .lrc files" else "Lyrics sources") { page = "lyrics" }
                    HubRow(Ic.Speed, "Audio and playback", "Quality, shuffle and suggestions") { page = "audio" }
                    HubRow(Ic.Sliders, "Equalizer", "Bands and presets", onClick = onEqualizer)
                }
                HubGroup {
                    HubRow(Ic.Library, "Library", "${songs.size} songs, ${playlists.size} playlists") { page = "library" }
                    HubRow(Ic.Folder, "Backup and data", "Backup, restore, history, performance log") { page = "backup" }
                }
                HubGroup {
                    HubRow(Ic.Info, "About", "Kairos, credits and privacy") { page = "about" }
                }
            } else {
                val title = when (page) {
                    "appearance" -> "Appearance"; "player" -> "Seekbar and player"; "lyrics" -> "Lyrics"
                    "audio" -> "Audio and playback"; "library" -> "Library"; "backup" -> "Backup and data"; else -> "About"
                }
                Header(title, { page = null })
                androidx.activity.compose.BackHandler { page = null }
            }

            if (page == "appearance") {
            Card(Modifier) {
                Text("Theme", style = T.h2, color = c.text)
                Segmented(listOf("Light", "Dark", "System"), s.themeMode.ordinal, { i ->
                    vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) }
                })
                Text("Colour", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("From album art", { vm.updateSettings { it.copy(colorFromArt = true) } }, selected = s.colorFromArt, icon = Ic.Palette)
                    SWATCHES.forEach { (argb, name) ->
                        val on = !s.colorFromArt && s.fixedColor == argb
                        Box(
                            Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .border(3.dp, if (on) c.text else Color.Transparent, CircleShape)
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .selectable(selected = on, role = Role.RadioButton) {
                                    vm.updateSettings { it.copy(colorFromArt = false, fixedColor = argb) }
                                }
                                .semantics { contentDescription = "Use $name everywhere" },
                        )
                    }
                    Pill(
                        "Custom", { picking.value = !picking.value },
                        selected = !s.colorFromArt && SWATCHES.none { it.first == s.fixedColor }, icon = Ic.Palette,
                    )
                }
                if (picking.value) {
                    val pickColors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                    )
                    Text("Hue", style = T.small, color = c.muted)
                    androidx.compose.material3.Slider(
                        value = hue.floatValue, onValueChange = { hue.floatValue = it; applyCustomColour() },
                        valueRange = 0f..360f, colors = pickColors,
                    )
                    Text("Saturation", style = T.small, color = c.muted)
                    androidx.compose.material3.Slider(
                        value = sat.floatValue, onValueChange = { sat.floatValue = it; applyCustomColour() },
                        valueRange = 0f..1f, colors = pickColors,
                    )
                    Text("Brightness", style = T.small, color = c.muted)
                    androidx.compose.material3.Slider(
                        value = bri.floatValue, onValueChange = { bri.floatValue = it; applyCustomColour() },
                        valueRange = 0.2f..1f, colors = pickColors,
                    )
                    Text("The app tunes this colour a little so it stays readable in the light and dark theme.", style = T.small, color = c.muted)
                }
                ToggleRow("Pure black in dark mode", s.pureBlack, { v -> vm.updateSettings { it.copy(pureBlack = v) } }, "Saves battery on AMOLED screens")
            }

            Card(Modifier) {
                Text("Background", style = T.h2, color = c.text)
                ToggleRow("Album background", s.blurBackground, { v -> vm.updateSettings { it.copy(blurBackground = v) } }, "Behind every page")
                if (s.blurBackground) {
                    Text("Style", style = T.small, color = c.muted)
                    val hasPicture = androidx.compose.runtime.remember(s.look.bgImageVersion) {
                        java.io.File(ctx.filesDir, com.skarif.kairos.data.BACKGROUND_IMAGE_FILE).exists()
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackgroundMode.entries.forEach { m ->
                            Pill(
                                m.label,
                                {
                                    // Image with no picture yet goes straight to the picker.
                                    if (m == BackgroundMode.IMAGE && !hasPicture) pickBackground.launch("image/*")
                                    else vm.updateSettings { it.copy(look = it.look.copy(background = m)) }
                                },
                                selected = s.look.background == m,
                            )
                        }
                    }
                    Text(
                        when (s.look.background) {
                            BackgroundMode.BLUR -> "The cover, softened and drifting slowly while music plays."
                            BackgroundMode.GRADIENT -> "Just the cover's colours as a still gradient. The lightest on battery."
                            BackgroundMode.ARTWORK -> "The cover itself, lightly softened and still."
                            BackgroundMode.IMAGE -> "Your own picture, still. A copy is kept inside the app and isn't part of backups."
                        },
                        style = T.small, color = c.muted,
                    )
                    if (s.look.background == BackgroundMode.IMAGE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill("Change picture", { pickBackground.launch("image/*") }, icon = Ic.Plus)
                            Pill("Remove picture", vm::removeBackgroundImage, icon = Ic.Close)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Background glow", style = T.title, color = c.text)
                        Text("${(s.backgroundGlow * 100).toInt()}%", style = T.num, color = c.accent)
                    }
                    androidx.compose.material3.Slider(
                        value = s.backgroundGlow,
                        onValueChange = { v -> vm.updateSettings { it.copy(backgroundGlow = v) } },
                        valueRange = 0f..1f,
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                        ),
                    )
                    Text("More glow lets the cover's colour show through; less keeps text on a darker, calmer background.", style = T.small, color = c.muted)
                }
            }

            }

            if (page == "player") {
            Card(Modifier) {
                Text("Player look", style = T.h2, color = c.text)
                Text("Presets set the seekbar, knob and buttons together. Your theme, colours and switches stay as they are.", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LookPreset.entries.forEach { pr ->
                        Pill(pr.label, { vm.updateSettings { pr.applyTo(it) } }, selected = pr.matches(s))
                    }
                }
                Pill("Reset player look", { vm.updateSettings { it.copy(look = Look()) } }, icon = Ic.Close)
            }

            Card(Modifier) {
                Text("Seekbar", style = T.h2, color = c.text)
                Text("How the song's progress looks in the player. Eighteen animated scenes, coloured by the album (see Seekbar colours below).", style = T.small, color = c.muted)
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.seekStyle.label, style = T.label, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (s.seekStyle.tag.isNotEmpty()) {
                        Text(
                            s.seekStyle.tag, style = T.small.copy(fontSize = 11.sp), color = c.muted, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(c.chip).padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
                SeekPreview(s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = 72.dp, knob = s.look.knob, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("1:12", style = T.num, color = c.text)
                    Text("\u22122:41", style = T.num, color = c.muted)
                }
                Pill("Browse all ${SeekStyle.entries.size} styles", { pickingSeek = true }, accent = true, big = true, modifier = Modifier.fillMaxWidth())
                Text("Animation", style = T.small, color = c.muted)
                // Five options no longer fit one segmented row on a phone.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeekMotion.entries.forEach { m ->
                        Pill(m.label, { vm.updateSettings { it.copy(seekMotion = m) } }, selected = s.seekMotion == m)
                    }
                }
                Text(
                    when (s.seekMotion) {
                        SeekMotion.STILL -> "Scenes are drawn but don't move. Easiest on the battery."
                        SeekMotion.REACTIVE -> "Normal speed, and the player's scene pulses with the real music. It reads the audio only while the full player is moving, and keeps a steady pulse if the audio can't be read."
                        else -> "The scenes move while a song plays, and the Home card moves while you look at it."
                    },
                    style = T.small, color = c.muted,
                )
                Text("Seekbar colours", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.skarif.kairos.data.SeekSync.entries.forEach { sy ->
                        Pill(sy.label, { vm.updateSettings { it.copy(look = it.look.copy(seekSync = sy)) } }, selected = s.look.seekSync == sy)
                    }
                }
                Text("Album colour recolours the whole scene to match the cover, and changes with each song.", style = T.small, color = c.muted)
                Text("Seekbar knob", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KnobStyle.entries.forEach { k ->
                        Pill(k.label, { vm.updateSettings { it.copy(look = it.look.copy(knob = k)) } }, selected = s.look.knob == k)
                    }
                }
                // Still: the bar above already moves, and two running scenes cost battery for no reason.
                SeekPreview(
                    s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = s.look.seekHeightDp.dp, animate = false,
                    knob = s.look.knob, edgeDp = s.look.edgeDp, sync = s.look.seekSync,
                )
                val sliderColors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Height in the player", style = T.title, color = c.text)
                    Text("${s.look.seekHeightDp} dp", style = T.num, color = c.accent)
                }
                androidx.compose.material3.Slider(
                    value = s.look.seekHeightDp.toFloat(),
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(seekHeightDp = v.toInt())) } },
                    valueRange = Look.MIN_SEEK_HEIGHT.toFloat()..Look.MAX_SEEK_HEIGHT.toFloat(),
                    colors = sliderColors,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Edge line", style = T.title, color = c.text)
                    Text("${"%.1f".format(s.look.edgeDp)} dp", style = T.num, color = c.accent)
                }
                androidx.compose.material3.Slider(
                    value = s.look.edgeDp,
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(edgeDp = (Math.round(v * 10f) / 10f))) } },
                    valueRange = Look.MIN_EDGE_DP..Look.MAX_EDGE_DP,
                    colors = sliderColors,
                )
                Text("The line along the played part and its glow.", style = T.small, color = c.muted)
            }

            Card(Modifier) {
                Text("Buttons and layout", style = T.h2, color = c.text)
                Text("Playback buttons", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlStyle.entries.forEach { cs ->
                        Pill(cs.label, { vm.updateSettings { it.copy(look = it.look.copy(controls = cs)) } }, selected = s.look.controls == cs)
                    }
                }
                Text("Now Playing layout", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerLayout.entries.forEach { l ->
                        Pill(l.label, { vm.updateSettings { it.copy(look = it.look.copy(layout = l)) } }, selected = s.look.layout == l)
                    }
                }
                Text(
                    if (s.look.layout == PlayerLayout.CARD) "The cover is an inset rounded card and the album is under the title. Vinyl mode, video and swiping to change song work the same."
                    else "The cover fills the top of the player with the album over it.",
                    style = T.small, color = c.muted,
                )
                Text("Visualizer", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VisualizerStyle.entries.forEach { v ->
                        Pill(v.label, { vm.updateSettings { it.copy(look = it.look.copy(visualizer = v)) } }, selected = s.look.visualizer == v)
                    }
                }
                Text(
                    "Moves with the real music above the seek bar in the full player. It reads the audio as it plays, only while it is on screen. " +
                        "Songs played as compressed pass-through or offload can't be read, and the bars stay flat.",
                    style = T.small, color = c.muted,
                )
            }

            Card(Modifier) {
                Text("Text and effects", style = T.h2, color = c.text)
                Text("Font", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFont.entries.forEach { f ->
                        Pill(f.label, { vm.updateSettings { it.copy(look = it.look.copy(font = f)) } }, selected = s.look.font == f)
                    }
                }
                Text("Letters outside Latin (Hindi, Bengali, Japanese...) always use your phone's own font.", style = T.small, color = c.muted)
                ToggleRow(
                    "Edge lighting", s.look.edgeLighting, { v -> vm.updateSettings { it.copy(look = it.look.copy(edgeLighting = v)) } },
                    "A soft glow of the album's colour around the screen when a song starts and at the chorus",
                )
                ToggleRow(
                    "Frosted glass", s.look.frostedGlass, { v -> vm.updateSettings { it.copy(look = it.look.copy(frostedGlass = v)) } },
                    if (Build.VERSION.SDK_INT >= 31) "Blurred glass behind the dock and mini player" else "Needs Android 12 or newer",
                )
            }

            Card(Modifier) {
                Text("Home card", style = T.h2, color = c.text)
                Segmented(HomeCardStyle.entries.map { it.label }, s.homeCardStyle.ordinal, { i ->
                    vm.updateSettings { it.copy(homeCardStyle = HomeCardStyle.entries[i]) }
                })
                Text(
                    if (s.homeCardStyle == HomeCardStyle.TIME_OF_DAY) "Petals at sunrise, waves in the afternoon, a ringed planet at dusk, stars at night."
                    else "The big card on Home uses the seekbar's style.",
                    style = T.small, color = c.muted,
                )
            }

            }

            if (page == "lyrics") {
            Card(Modifier) {
                Text("Lyrics", style = T.h2, color = c.text)
                ToggleRow(
                    "Read embedded lyrics", s.readEmbeddedLyrics, { v -> vm.updateSettings { it.copy(readEmbeddedLyrics = v) } },
                    "Synced and plain lyrics inside MP3, FLAC and M4A files",
                )
                ToggleRow(
                    "Use .lrc files", s.readLrcFiles, { v -> vm.updateSettings { it.copy(readLrcFiles = v) } },
                    "Same name as the song, in the same folder",
                )
                Text("When a song has both, use", style = T.small, color = c.muted)
                Segmented(listOf("Embedded", ".lrc file"), s.lyricsPreference.ordinal, { i ->
                    vm.updateSettings { it.copy(lyricsPreference = LyricsPreference.entries[i]) }
                })
                Text(
                    "Android only lets this app see audio files. Allow the folders that hold your .lrc files:",
                    style = T.small, color = c.muted,
                )
                s.lrcFolderUris.forEach { uri ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(readableTree(uri), Modifier.weight(1f), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        CircleButton(Ic.Close, "Remove ${readableTree(uri)}", { vm.removeLrcFolder(uri) }, size = 44.dp, container = c.tint)
                    }
                }
                Pill("Allow a folder", { pickFolder.launch(null) }, icon = Ic.Plus, selected = true)

                ToggleRow(
                    "Fetch lyrics online", s.fetchLyricsOnline, { v -> vm.updateSettings { it.copy(fetchLyricsOnline = v) } },
                    "When a song has none, look it up on lrclib.net. Sends only the title, artist, album and length; lyrics are saved so each song is fetched once",
                )
                if (s.fetchLyricsOnline) {
                    Text("Fetch", style = T.small, color = c.muted)
                    Segmented(listOf("Time-synced", "Plain text"), s.onlineLyricsType.ordinal, { i ->
                        vm.updateSettings { it.copy(onlineLyricsType = com.skarif.kairos.data.OnlineLyricsType.entries[i]) }
                    })
                    Text(
                        if (s.onlineLyricsType == com.skarif.kairos.data.OnlineLyricsType.SYNCED)
                            "Synced lyrics when they exist, plain text otherwise. Also replaces plain lyrics from your files with synced ones."
                        else "Just the words, no timing. Your own lyrics always come first.",
                        style = T.small, color = c.muted,
                    )
                    Pill("Clear downloaded lyrics", vm::clearOnlineLyrics, icon = Ic.Close)
                }
            }

            }

            if (page == "audio") {
            Card(Modifier) {
                Text("Audio quality", style = T.h2, color = c.text)
                now.output?.let { Text("Output now: $it", style = T.title, color = c.text) }
                RadioCard(
                    "Hi-res", "32-bit float output, so 24-bit files keep their detail. EQ works.",
                    s.outputMode == OutputMode.HI_RES, { vm.updateSettings { it.copy(outputMode = OutputMode.HI_RES) } },
                )
                RadioCard(
                    "Bit-perfect (USB DAC)",
                    if (Build.VERSION.SDK_INT >= 34) "Sends the file to a USB DAC untouched. Volume, EQ and ReplayGain are turned off."
                    else "Needs Android 14 or newer.",
                    s.outputMode == OutputMode.BIT_PERFECT,
                    { vm.updateSettings { it.copy(outputMode = OutputMode.BIT_PERFECT) } },
                    enabled = Build.VERSION.SDK_INT >= 34,
                )
                RadioCard(
                    "Standard", "16-bit through Android's mixer. Works with every speaker and headphone.",
                    s.outputMode == OutputMode.STANDARD, { vm.updateSettings { it.copy(outputMode = OutputMode.STANDARD) } },
                )
                if (now.outputNeedsRestart) {
                    Text("Close and reopen the app to switch output mode.", style = T.small, color = c.text)
                }
                Text("Volume levelling (ReplayGain)", style = T.small, color = c.muted)
                Segmented(listOf("Off", "Track", "Album"), s.replayGain.ordinal, { i ->
                    vm.updateSettings { it.copy(replayGain = ReplayGainMode.entries[i]) }
                })
            }

            Card(Modifier) {
                Text("Playback", style = T.h2, color = c.text)
                ToggleRow(
                    "Resume where you left off", s.resumeQueue, { v -> vm.updateSettings { it.copy(resumeQueue = v) } },
                    "Opening the app brings back your last queue, song and position",
                )
                ToggleRow(
                    "Keep screen on with lyrics", s.keepScreenOnLyrics, { v -> vm.updateSettings { it.copy(keepScreenOnLyrics = v) } },
                    "So you can read along without the screen turning off",
                )
                ToggleRow(
                    "Autoplay", s.autoplay, { v -> vm.updateSettings { it.copy(autoplay = v) } },
                    "When the queue ends, keep playing similar songs from your library",
                )
                ToggleRow(
                    "Smart Shuffle", s.smartShuffle, { v -> vm.updateSettings { it.copy(smartShuffle = v) } },
                    "Shuffling a playlist or album adds a similar song after every three",
                )
            }

            Card(Modifier) {
                Text("Hidden songs and your taste", style = T.h2, color = c.text)
                val hiddenCount = s.hiddenSongs.size + s.snoozedSongs.size
                Text(
                    if (hiddenCount == 0) "No hidden or snoozed songs. Hold a song to hide or snooze it."
                    else "$hiddenCount hidden or snoozed songs are kept out of mixes, shuffle-all and autoplay.",
                    style = T.small, color = c.muted,
                )
                if (hiddenCount > 0) Pill("Show them all again", vm::clearHiddenAndSnoozed, icon = Ic.Refresh)
                Text(
                    if (s.tasteExcluded.isEmpty()) "Every song you play shapes your mixes. Hold a song to leave it out."
                    else "${s.tasteExcluded.size} songs don't shape your mixes (Stats still count them).",
                    style = T.small, color = c.muted,
                )
                if (s.tasteExcluded.isNotEmpty()) Pill("Use them all again", vm::clearTasteExclusions, icon = Ic.Refresh)
            }

            vm.onlineName?.let { source ->
                StreamingCard(vm, source)
                DownloadsCard(vm)
            }

            }

            if (page == "library") {
            Card(Modifier) {
                Text("Library", style = T.h2, color = c.text)
                Text(
                    "${songs.size} songs, ${playlists.size} playlists, ${favs.size} favourites",
                    style = T.title, color = c.text,
                )
                ToggleRow(
                    "Ignore \"The\" and \"A\" when sorting", s.ignoreArticles, { v -> vm.updateSettings { it.copy(ignoreArticles = v) } },
                    "The Weeknd sorts under W",
                )
                ToggleRow(
                    "Skip short files", s.skipShortFiles, { v -> vm.updateSettings { it.copy(skipShortFiles = v) } },
                    "Leave out ringtones and voice notes under 30 seconds (scan again to apply)",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(if (scan == com.skarif.kairos.ui.ScanState.Scanning) "Scanning…" else "Scan again", vm::scanNow, icon = Ic.Refresh)
                    Pill("Music folders", onFolders, icon = Ic.Folder)
                }
            }

            }

            if (page == "backup") {
            Card(Modifier) {
                Text("Backup and restore", style = T.h2, color = c.text)
                Text(
                    "Saves ${favs.size} favourites, ${playlists.size} playlists (with their covers), listening history, lyrics timing, hidden songs, and all settings to one portable JSON file. Restoring only adds: nothing you have now is deleted.",
                    style = T.small, color = c.muted,
                )
                val lastBackupMs = androidx.compose.runtime.remember {
                    ctx.getSharedPreferences("backup", android.content.Context.MODE_PRIVATE).getLong("last_backup_at", 0L)
                }
                if (lastBackupMs > 0L) {
                    val formatted = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(lastBackupMs))
                    Text("Last backup: $formatted", style = T.kicker.copy(fontSize = 11.sp), color = c.accent)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Back up now", { backupLauncher.launch("kairos-backup-${java.time.LocalDate.now()}.json") }, icon = Ic.DownArrow, selected = true)
                    Pill("Restore…", { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, icon = Ic.Up)
                }
                val staleDays = if (lastBackupMs > 0L) (System.currentTimeMillis() - lastBackupMs) / 86_400_000L else Long.MAX_VALUE
                if (staleDays > 30 && (favs.isNotEmpty() || playlists.isNotEmpty())) {
                    Text(
                        if (lastBackupMs == 0L) "You haven't backed up yet. Your playlists and favourites live only on this phone." else "Your last backup is $staleDays days old.",
                        style = T.small, color = c.accent,
                    )
                }
                Text("Automatic backup", style = T.small, color = c.muted)
                Text(
                    "Saves a dated backup to a folder you choose about once a week and keeps the newest five. Pick a folder that syncs (Drive, Syncthing) and it survives losing this phone.",
                    style = T.small, color = c.muted,
                )
                if (autoFolder == null) {
                    Pill("Choose folder…", { pickAutoFolder.launch(null) }, icon = Ic.Folder)
                } else {
                    Text(readableTree(autoFolder!!), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (autoLast > 0L) {
                        Text(
                            "Last automatic backup: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(autoLast)),
                            style = T.kicker.copy(fontSize = 11.sp), color = c.accent,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Back up now", { vm.backupToFolderNow() }, icon = Ic.DownArrow, selected = true)
                        Pill("Change", { pickAutoFolder.launch(null) }, icon = Ic.Folder)
                        Pill("Turn off", { vm.disableAutoBackup() }, icon = Ic.Close)
                    }
                }
                Text("Clear listening history", style = T.small, color = c.muted)
                Pill("Clear history…", { confirmClear = true }, icon = Ic.Trash)
            }

            Card(Modifier) {
                // On-device frame timing: what to send when something lags.
                Text("Performance log", style = T.h2, color = c.text)
                var summary by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.skarif.kairos.perf.PerfLog.summary()) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    while (true) { summary = com.skarif.kairos.perf.PerfLog.summary(); kotlinx.coroutines.delay(1000) }
                }
                Text(summary, style = T.title, color = c.text)
                Text(
                    "Every frame that took too long since the app started, with what was happening at that moment. " +
                        "If something lags, do it a few times, then share this. It stays on your phone until you share it.",
                    style = T.small, color = c.muted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Share log", {
                        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
                        val text = com.skarif.kairos.perf.PerfLog.report(version, "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}")
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                        runCatching { ctx.startActivity(android.content.Intent.createChooser(send, "Share performance log")) }
                    }, icon = Ic.Up, selected = true)
                    Pill("Reset", { com.skarif.kairos.perf.PerfLog.clear(); summary = com.skarif.kairos.perf.PerfLog.summary() }, icon = Ic.Refresh)
                }
            }

            }

            if (page == "about") {
            if (vm.onlineName != null) OnlineAboutCard(vm) else Card(Modifier) {
                Text("About", style = T.h2, color = c.text)
                val version = androidx.compose.runtime.remember {
                    runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
                }
                Text("Kairos $version", style = T.title, color = c.text)
                Text("An offline music player. No account, no ads, no tracking: everything stays on this phone, unless you turn on fetching lyrics online.", style = T.small, color = c.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Source code", {
                        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://github.com/Arif1221/kairos"))) }
                    }, icon = Ic.Chevron)
                    Pill("Privacy", {
                        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://github.com/Arif1221/kairos/blob/main/PRIVACY.md"))) }
                    }, icon = Ic.Chevron)
                }
            }

            com.skarif.kairos.ui.components.DeveloperCard()
            com.skarif.kairos.ui.components.CreditsCard(online = vm.onlineName != null)

            }
    }
}

private fun readableTree(uri: String): String = runCatching {
    "/" + DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':')
}.getOrDefault(uri)

@Composable
fun FoldersScreen(vm: MainViewModel, onBack: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val art by vm.artwork.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val scan by vm.scan.collectAsStateWithLifecycle()
    LaunchedEffect(s.skipShortFiles) { vm.loadFolders() }
    val total = folders.filter { it.key !in s.excludedFolders }.sumOf { it.count }

    PageColumn {
            Header("Music folders", onBack)
            Text(mixedHeadline("Choose " to false, "where" to true, " to look for " to false, "music" to true), style = T.h1, color = c.text)
            Card {
                if (folders.isEmpty()) Text("No audio files found on this phone yet.", style = T.body, color = c.muted)
                folders.forEach { f ->
                    ToggleRow(f.label, f.key !in s.excludedFolders, { include ->
                        vm.updateSettings { st ->
                            st.copy(excludedFolders = if (include) st.excludedFolders - f.key else st.excludedFolders + f.key)
                        }
                    }, "${f.count} files")
                }
            }
            Card {
                ToggleRow(
                    "Skip short files", s.skipShortFiles, { v -> vm.updateSettings { it.copy(skipShortFiles = v) } },
                    "Ignore audio under 30 seconds, like ringtones and voice notes",
                )
            }
            Pill(
                if (scan == ScanState.Scanning) "Scanning…" else "Scan $total files",
                vm::scanNow, accent = true, big = true, modifier = Modifier.fillMaxWidth(),
            )
            (scan as? ScanState.Done)?.let { Text("Library updated: ${it.songs} songs.", style = T.body, color = c.text) }
    }
}

/** Online build: stream quality, the offline cache, and a check of what works on this network. */
@Composable
private fun StreamingCard(vm: MainViewModel, source: String) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val checks by vm.onlineUi.checks.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.onlineUi.refreshCacheSize() }
    Card(Modifier) {
        Text("Streaming", style = T.h2, color = c.text)
        Text("$source songs play as audio; videos are shown on the player's Video switch.", style = T.small, color = c.muted)
        Segmented(com.skarif.kairos.data.StreamQuality.entries.map { it.label }, s.streamQuality.ordinal, { i ->
            vm.updateSettings { it.copy(streamQuality = com.skarif.kairos.data.StreamQuality.entries[i]) }
        })
        Text(
            "About ${s.streamQuality.kbps} kbps, roughly ${"%.1f".format(s.streamQuality.kbps * 60 / 8 / 1000.0)} MB a minute. Applies from the next song.",
            style = T.small, color = c.muted,
        )
        Text("Video quality", style = T.title, color = c.text)
        Segmented(com.skarif.kairos.data.VideoQuality.entries.map { it.label }, s.videoQuality.ordinal, { i ->
            vm.updateSettings { it.copy(videoQuality = com.skarif.kairos.data.VideoQuality.entries[i]) }
        })
        Text(
            if (s.videoQuality == com.skarif.kairos.data.VideoQuality.AUTO) "Auto: about 720p, the smallest picture on data saver. Applies from the next video."
            else "Up to ${s.videoQuality.label} when the video has it; data saver on mobile data still caps at 360p. Higher means much more data. Applies from the next video.",
            style = T.small, color = c.muted,
        )
        ToggleRow("Lyrics as subtitles on videos", s.videoSubtitles, { v -> vm.updateSettings { it.copy(videoSubtitles = v) } }, "Synced lyrics, when the song has them")
        ToggleRow("Lyrics in the mini player", s.miniLyrics, { v -> vm.updateSettings { it.copy(miniLyrics = v) } }, "The current line replaces the artist name")
        ToggleRow(
            "Data saver on mobile data", s.dataSaverOnMobile, { v -> vm.updateSettings { it.copy(dataSaverOnMobile = v) } },
            "Uses ${com.skarif.kairos.data.StreamQuality.LOW.label} quality when you're not on Wi-Fi",
        )
        Text("Online check", style = T.title, color = c.text)
        Text("Tries search, radio and playback once, to see what works on your network.", style = T.small, color = c.muted)
        when (val st = checks) {
            com.skarif.kairos.ui.Loadable.Loading -> Text("Checking...", style = T.small, color = c.muted)
            is com.skarif.kairos.ui.Loadable.Failed -> Text(st.message, style = T.small, color = c.muted)
            is com.skarif.kairos.ui.Loadable.Ready -> st.value.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (r.ok) "✓" else "✕", style = T.title, color = if (r.ok) c.text else c.accent)
                    Column {
                        Text(r.name, style = T.body, color = c.text)
                        Text(r.detail, style = T.small, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            null -> {}
        }
        Pill(if (checks == null) "Run check" else "Run again", { vm.onlineUi.runChecks() }, icon = Ic.Refresh)
    }
}

/** Online build: what Download does, the downloads, and how much room streaming may use. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadsCard(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val cacheBytes by vm.onlineUi.cacheBytes.collectAsStateWithLifecycle()
    val dlBytes by vm.onlineUi.downloadBytes.collectAsStateWithLifecycle()
    val dlCount = vm.onlineUi.downloadedIds.collectAsStateWithLifecycle().value.size
    val onPhone = vm.onlineUi.savedToPhoneIds.collectAsStateWithLifecycle().value.size
    var confirmRemove by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.onlineUi.refreshCacheSize() }
    Card(Modifier) {
        Text("Downloads & storage", style = T.h2, color = c.text)

        Text("Download option for future songs", style = T.title, color = c.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Audio only", { vm.updateSettings { it.copy(downloadMode = DownloadMode.AUDIO_ONLY) } }, selected = s.downloadMode == DownloadMode.AUDIO_ONLY, icon = Ic.Music)
            Pill("Audio + video", { vm.updateSettings { it.copy(downloadMode = DownloadMode.AUDIO_VIDEO) } }, selected = s.downloadMode == DownloadMode.AUDIO_VIDEO, icon = Ic.Play)
            Pill("Save to phone", { vm.updateSettings { it.copy(downloadMode = DownloadMode.SAVE_TO_PHONE) } }, selected = s.downloadMode == DownloadMode.SAVE_TO_PHONE, icon = Ic.Folder)
        }
        ToggleRow(
            "Remember for next songs", s.rememberDownloadChoice,
            { enabled -> vm.updateSettings { current -> current.copy(rememberDownloadChoice = enabled) } },
            subtitle = if (s.rememberDownloadChoice) "New Download taps use ${when (s.downloadMode) { DownloadMode.AUDIO_ONLY -> "audio only"; DownloadMode.AUDIO_VIDEO -> "audio + video"; DownloadMode.SAVE_TO_PHONE -> "Save to phone" }} automatically. Change it here any time."
                else "Off: Kairos asks what to save every time you tap Download.",
        )
        Text(
            when (s.downloadMode) {
                DownloadMode.AUDIO_ONLY -> "Audio is kept inside Kairos for offline playback."
                DownloadMode.AUDIO_VIDEO -> "Audio and the matched music video are kept inside Kairos for offline playback. Video downloads use additional storage."
                DownloadMode.SAVE_TO_PHONE -> "Saves an M4A file with title, artist and cover in Music/${com.skarif.kairos.data.PhoneSaver.FOLDER}. Other apps can play it."
            },
            style = T.small, color = c.muted,
        )

        Text("Downloaded inside Kairos", style = T.title, color = c.text)
        Text(
            if (dlCount == 0) "Nothing downloaded yet."
            else "$dlCount songs, ${dlBytes / 1_048_576} MB. Kept until you remove them.",
            style = T.small, color = c.muted,
        )
        if (dlCount > 0) Pill("Remove all downloads", { confirmRemove = true }, icon = Ic.Trash)
        if (onPhone > 0) Text("Saved to the phone: $onPhone songs in Music/${com.skarif.kairos.data.PhoneSaver.FOLDER}.", style = T.small, color = c.muted)

        val cacheLimitLabel = if (s.streamCacheMb < 1024) "${s.streamCacheMb} MB" else String.format("%.1f GB", s.streamCacheMb / 1024f).replace(".0 GB", " GB")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Streaming cache limit", style = T.title, color = c.text)
            Text(cacheLimitLabel, style = T.num, color = c.accent)
        }
        androidx.compose.material3.Slider(
            value = s.streamCacheMb.toFloat().coerceIn(256f, 10240f),
            onValueChange = { v ->
                val snapped = (kotlin.math.round(v / 256f).toInt() * 256).coerceIn(256, 10240)
                vm.updateSettings { it.copy(streamCacheMb = snapped) }
            },
            valueRange = 256f..10240f,
            steps = (10240 - 256) / 256 - 1,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.muted.copy(alpha = 0.25f),
            ),
        )
        Text(
            "256 MB to 10 GB. Songs you stream are kept so they replay without data; the oldest go first. Using ${cacheBytes / 1_048_576} MB now.",
            style = T.small, color = c.muted,
        )
        Pill("Clear recently streamed", { vm.onlineUi.clearCache() }, icon = Ic.Trash)
    }
    if (confirmRemove) ConfirmDialog(
        "Remove all downloads?",
        "$dlCount songs will need a connection again. Favourites and playlists keep them. Files saved to the phone stay.",
        confirm = "Remove", dismiss = "Keep",
        onConfirm = { vm.onlineUi.removeAllDownloads(); confirmRemove = false }, onDismiss = { confirmRemove = false },
    )
}

/** Online build: version, update check (it ships only on GitHub, so nothing else tells users), source and privacy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnlineAboutCard(vm: MainViewModel) {
    val c = P.colors
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val update by vm.onlineUi.update.collectAsStateWithLifecycle()
    val repo = "https://github.com/${com.skarif.kairos.ui.REPO}"
    Card(Modifier) {
        Text("About Kairos Online", style = T.h2, color = c.text)
        Text(
            "Version ${vm.onlineUi.appVersion}. Free and open source (GPL-3.0). No account, no ads, no tracking. Not affiliated with YouTube or Google.",
            style = T.small, color = c.muted,
        )
        when (val u = update) {
            is com.skarif.kairos.ui.UpdateState.Available -> {
                Text("Version ${u.version} is available.", style = T.body, color = c.text)
                Pill("Update to ${u.version}", { vm.onlineUi.showUpdate() }, selected = true, icon = Ic.DownArrow)
            }
            com.skarif.kairos.ui.UpdateState.Checking -> Text("Checking for updates...", style = T.small, color = c.muted)
            com.skarif.kairos.ui.UpdateState.UpToDate -> Text("You have the latest version.", style = T.small, color = c.muted)
            com.skarif.kairos.ui.UpdateState.Failed -> Text("Couldn't check for updates.", style = T.small, color = c.muted)
            com.skarif.kairos.ui.UpdateState.Idle -> {}
        }
        if (update !is com.skarif.kairos.ui.UpdateState.Available) {
            Pill("Check for updates", { vm.onlineUi.checkForUpdate() }, icon = Ic.Refresh)
        }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        Pill("Show tips again", {
            com.skarif.kairos.ui.components.Hints.resetAll(ctx)
            vm.notify("Tips will show on each screen again")
        }, icon = Ic.Info)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Source code", { uri.openUri(repo) }, icon = Ic.Chevron)
            Pill("Privacy", { uri.openUri("$repo/blob/main/PRIVACY.md") }, icon = Ic.Chevron)
            Pill("Report a bug", { uri.openUri("$repo/issues") }, icon = Ic.Chevron)
        }
    }
}

