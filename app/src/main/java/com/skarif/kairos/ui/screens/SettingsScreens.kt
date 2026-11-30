package com.skarif.kairos.ui.screens

import android.net.Uri
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import com.skarif.kairos.ui.components.pressScale
import com.skarif.kairos.ui.motion.staggerIn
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
import com.skarif.kairos.data.LyricsProviderId
import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.HomeCardStyle
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.AppFont
import com.skarif.kairos.ui.theme.toShape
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
    val interaction = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // The chevron leans in the direction you are about to go while the row is held.
    val nudge by androidx.compose.animation.core.animateDpAsState(
        if (pressed) 5.dp else 0.dp, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 500f), label = "chevronNudge",
    )
    Row(
        Modifier.fillMaxWidth().pressScale(interaction, 0.98f).clip(RoundedCornerShape(com.skarif.kairos.ui.theme.Radius.art))
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.tint), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.label, color = c.text, maxLines = 1)
            Text(summary, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(20.dp).graphicsLayer { translationX = nudge.toPx() })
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
                SeekPreview(s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = 64.dp, knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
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
                        SeekPreview(st, s.seekMotion, Modifier.fillMaxWidth(), height = 44.dp, animate = false, knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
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
    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.setCustomFont(uri)
    }
    // The custom colour picker: hue, saturation and brightness, seeded from the colour now in use.
    val picking = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var settingsQuery by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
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
            // Going into a page slides it in from the right, going back slides it out the same way.
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState != null
                    (fadeIn(com.skarif.kairos.ui.motion.Motion.fadeIn()) + slideInHorizontally(com.skarif.kairos.ui.motion.Motion.sheet()) { if (forward) it / 7 else -it / 7 })
                        .togetherWith(fadeOut(com.skarif.kairos.ui.motion.Motion.fadeOut()) + slideOutHorizontally(com.skarif.kairos.ui.motion.Motion.sheet()) { if (forward) -it / 7 else it / 7 })
                        .using(SizeTransform(clip = false) { _, _ -> snap() })
                },
                label = "settingsPage",
            ) { pg ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (pg == null) {
                Header("Settings", onBack)
                Text(mixedHeadline("Make it " to false, "yours" to true), style = T.h1, color = c.text)
                SearchField(settingsQuery, { settingsQuery = it }, "Search settings", height = 52.dp)
                if (settingsQuery.isNotBlank()) {
                    // The Content page only exists in the online build.
                    val found = com.skarif.kairos.data.SettingsIndex.search(settingsQuery).filter { it.page != "content" || vm.onlineAvailable }
                    if (found.isEmpty()) Text("Nothing matches \"${settingsQuery.trim()}\". Try a shorter word, like \"lyrics\" or \"dark\".", style = T.small, color = c.muted)
                    else HubGroup {
                        found.forEach { en -> HubRow(Ic.Search, en.title, en.pageLabel) { page = en.page; settingsQuery = "" } }
                    }
                }
                if (settingsQuery.isBlank()) {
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
                    if (vm.onlineAvailable) HubRow(Ic.Sliders, "Content", "Hide explicit and video songs, country, Library tiles") { page = "content" }
                    HubRow(Ic.Sliders, "Equalizer", "Bands and presets", onClick = onEqualizer)
                }
                HubGroup {
                    HubRow(Ic.Library, "Library", "${java.text.NumberFormat.getIntegerInstance().format(songs.size)} songs, ${playlists.size} playlists") { page = "library" }
                    HubRow(Ic.Folder, "Backup and data", "Backup, restore, history, performance log") { page = "backup" }
                }
                HubGroup {
                    HubRow(Ic.Info, "About", "Kairos, credits and privacy") { page = "about" }
                }
                }
            } else {
                val title = when (pg) {
                    "appearance" -> "Appearance"; "player" -> "Seekbar and player"; "lyrics" -> "Lyrics"
                    "audio" -> "Audio and playback"; "library" -> "Library"; "content" -> "Content"; "backup" -> "Backup and data"; else -> "About"
                }
                Header(title, { page = null })
                androidx.activity.compose.BackHandler { page = null }
            }

            if (pg == "appearance") {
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
                    KairosSlider(
                        value = hue.floatValue, onValueChange = { hue.floatValue = it; applyCustomColour() },
                        valueRange = 0f..360f, colors = pickColors,
                    )
                    Text("Saturation", style = T.small, color = c.muted)
                    KairosSlider(
                        value = sat.floatValue, onValueChange = { sat.floatValue = it; applyCustomColour() },
                        valueRange = 0f..1f, colors = pickColors,
                    )
                    Text("Brightness", style = T.small, color = c.muted)
                    KairosSlider(
                        value = bri.floatValue, onValueChange = { bri.floatValue = it; applyCustomColour() },
                        valueRange = 0.2f..1f, colors = pickColors,
                    )
                    Text("The app tunes this colour a little so it stays readable in the light and dark theme.", style = T.small, color = c.muted)
                }
                ToggleRow(
                    "System colours", s.look.systemColor, { v -> vm.updateSettings { it.copy(look = it.look.copy(systemColor = v)) } },
                    if (Build.VERSION.SDK_INT >= 31) "Takes the accent from your wallpaper (Material You), over the choice above" else "Needs Android 12 or newer",
                )
                Text("Colour style", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.skarif.kairos.data.ColorStyle.entries.forEach { st ->
                        Pill(st.label, { vm.updateSettings { it.copy(look = it.look.copy(colorStyle = st)) } }, selected = s.look.colorStyle == st)
                    }
                }
                Text(s.look.colorStyle.blurb + ", whichever colour is used.", style = T.small, color = c.muted)
                ToggleRow("Pure black in dark mode", s.pureBlack, { v -> vm.updateSettings { it.copy(pureBlack = v) } }, "Saves battery on AMOLED screens")
            }

            Card(Modifier) {
                Text("Shapes and size", style = T.h2, color = c.text)
                Text("Cover shape", style = T.small, color = c.muted)
                Text("Song covers in lists, queues and sheets. The big player cover keeps its own corners.", style = T.small, color = c.muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    com.skarif.kairos.data.CoverShape.entries.forEach { shp ->
                        val on = s.look.coverShape == shp
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .selectable(selected = on, role = Role.RadioButton) { vm.updateSettings { it.copy(look = it.look.copy(coverShape = shp)) } }
                                .semantics { contentDescription = "${shp.label} covers" }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(58.dp)
                                    .clip(shp.toShape(16.dp))
                                    .background(if (on) c.accent else c.chip)
                                    .border(2.dp, if (on) c.text else Color.Transparent, shp.toShape(16.dp)),
                            )
                            Text(shp.label, style = T.small, color = if (on) c.text else c.muted)
                        }
                    }
                }
                Text("Interface size", style = T.small, color = c.muted)
                val sizes = com.skarif.kairos.data.UiSize.entries
                Segmented(
                    sizes.map { it.label }, com.skarif.kairos.data.UiSize.of(s.look.uiScale).ordinal,
                    { i -> vm.updateSettings { it.copy(look = it.look.copy(uiScale = sizes[i].scale)) } },
                )
                Text("Scales text and spacing together, like Android's Display size. Compact fits more on screen but makes buttons a little smaller.", style = T.small, color = c.muted)
            }

            Card(Modifier) {
                Text("Navigation", style = T.h2, color = c.text)
                Text("Start page", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.skarif.kairos.data.AppTab.entries.forEach { t ->
                        Pill(t.label, { vm.updateSettings { it.copy(look = it.look.copy(startTab = t, hiddenTabs = it.look.hiddenTabs - t)) } }, selected = s.look.startTab == t)
                    }
                }
                Text("Kairos opens on this page. Choosing one you had hidden brings its dock button back.", style = T.small, color = c.muted)
                Text("Dock buttons", style = T.small, color = c.muted)
                listOf(com.skarif.kairos.data.AppTab.LIBRARY, com.skarif.kairos.data.AppTab.STATS, com.skarif.kairos.data.AppTab.SEARCH).forEach { t ->
                    ToggleRow(t.label, t !in s.look.hiddenTabs, { on ->
                        vm.updateSettings {
                            val hidden = if (on) it.look.hiddenTabs - t else it.look.hiddenTabs + t
                            // The start page can't be a page whose button is gone.
                            it.copy(look = it.look.copy(hiddenTabs = hidden, startTab = if (it.look.startTab in hidden) com.skarif.kairos.data.AppTab.HOME else it.look.startTab))
                        }
                    })
                }
                Text("Home is always there. A hidden page still opens from the menu and from links inside the app.", style = T.small, color = c.muted)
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
                            BackgroundMode.BLUR -> "The cover, softened and drifting: faster while music plays, a gentle sway otherwise."
                            BackgroundMode.GRADIENT -> "Just the cover's colours as a still gradient. The lightest on battery."
                            BackgroundMode.ARTWORK -> "The cover itself, lightly softened and still."
                            BackgroundMode.IMAGE -> "Your own picture, still. A copy is kept inside the app and isn't part of backups."
                            BackgroundMode.SOLID -> "No cover: the plain theme colour. The calmest, and the lightest on battery."
                            BackgroundMode.AURORA -> "Big soft blobs of the cover's colours drifting (faster while music plays), with no picture behind them."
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
                    KairosSlider(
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

            if (pg == "player") {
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
                SeekPreview(s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = 72.dp, knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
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
                    knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync,
                )
                val sliderColors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Height in the player", style = T.title, color = c.text)
                    Text("${s.look.seekHeightDp} dp", style = T.num, color = c.accent)
                }
                KairosSlider(
                    value = s.look.seekHeightDp.toFloat(),
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(seekHeightDp = v.toInt())) } },
                    valueRange = Look.MIN_SEEK_HEIGHT.toFloat()..Look.MAX_SEEK_HEIGHT.toFloat(),
                    colors = sliderColors,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Knob size", style = T.title, color = c.text)
                    Text("${(s.look.knobScale * 100).toInt()}%", style = T.num, color = c.accent)
                }
                KairosSlider(
                    value = s.look.knobScale,
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(knobScale = (Math.round(v * 20f) / 20f))) } },
                    valueRange = Look.MIN_KNOB_SCALE..Look.MAX_KNOB_SCALE,
                    colors = sliderColors,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Edge line", style = T.title, color = c.text)
                    Text("${"%.1f".format(s.look.edgeDp)} dp", style = T.num, color = c.accent)
                }
                KairosSlider(
                    value = s.look.edgeDp,
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(edgeDp = (Math.round(v * 10f) / 10f))) } },
                    valueRange = Look.MIN_EDGE_DP..Look.MAX_EDGE_DP,
                    colors = sliderColors,
                )
                Text("The line along the played part and its glow.", style = T.small, color = c.muted)
                Text("Edge line style", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.skarif.kairos.data.EdgeStyle.entries.forEach { e ->
                        Pill(e.label, { vm.updateSettings { it.copy(look = it.look.copy(edgeStyle = e)) } }, selected = s.look.edgeStyle == e)
                    }
                }
                Text("Outline", style = T.small, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.skarif.kairos.data.OutlineStyle.entries.forEach { o ->
                        Pill(o.label, { vm.updateSettings { it.copy(look = it.look.copy(outlineStyle = o)) } }, selected = s.look.outlineStyle == o)
                    }
                }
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
                    val hasFont = androidx.compose.runtime.remember(s.look.fontVersion) { java.io.File(ctx.filesDir, com.skarif.kairos.data.CUSTOM_FONT_FILE).exists() }
                    AppFont.entries.forEach { f ->
                        Pill(
                            f.label,
                            {
                                // "Your font" with no file yet goes straight to the picker.
                                if (f == AppFont.CUSTOM && !hasFont) pickFont.launch(arrayOf("*/*"))
                                else vm.updateSettings { it.copy(look = it.look.copy(font = f)) }
                            },
                            selected = s.look.font == f,
                            icon = if (f == AppFont.CUSTOM) Ic.Plus else null,
                        )
                    }
                }
                if (s.look.font == AppFont.CUSTOM) {
                    Pill("Change font file", { pickFont.launch(arrayOf("*/*")) }, icon = Ic.Plus)
                    Text("A .ttf or .otf. A copy is kept inside the app and isn't part of backups. A font with one weight shows bold text with a synthetic bold.", style = T.small, color = c.muted)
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
                ToggleRow(
                    "Reactive glow", s.look.reactiveGlow, { v -> vm.updateSettings { it.copy(look = it.look.copy(reactiveGlow = v)) } },
                    "The Blur background's glow pulses softly with the bass while music plays",
                )
                ToggleRow(
                    "Haptics", s.look.haptics, { v -> vm.updateSettings { it.copy(look = it.look.copy(haptics = v)) } },
                    "Vibration when you long-press, drag or tap controls. Off silences Kairos's vibrations only",
                )
            }

            Card(Modifier) {
                Text("Mini player", style = T.h2, color = c.text)
                Text("The bar above the dock. Play and pause are always there; swiping it sideways still changes song.", style = T.small, color = c.muted)
                ToggleRow("Favourite button", s.look.miniLike, { v -> vm.updateSettings { it.copy(look = it.look.copy(miniLike = v)) } })
                ToggleRow("Next button", s.look.miniNext, { v -> vm.updateSettings { it.copy(look = it.look.copy(miniNext = v)) } })
                ToggleRow("Progress line", s.look.miniProgress, { v -> vm.updateSettings { it.copy(look = it.look.copy(miniProgress = v)) } }, "The thin line along the bottom edge")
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

            if (pg == "lyrics") {
            val translateLanguages = listOf(
                "system" to "Phone language", "en" to "English", "hi" to "Hindi", "bn" to "Bengali",
                "ta" to "Tamil", "te" to "Telugu", "es" to "Spanish", "fr" to "French", "de" to "German",
                "pt" to "Portuguese", "ru" to "Russian", "ja" to "Japanese", "ko" to "Korean",
            )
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
                    "When a song has none, look it up on the sources below. Each sees only the title, artist, album and length; lyrics are saved so each song is fetched once",
                )
            }

            Card(Modifier) {
                Text("Lyrics sources", style = T.h2, color = c.text)
                Text(
                    "Asked from the top until one has the lyrics. Used by auto-fetch and by the download button on the lyrics page. Only the ones switched on are contacted.",
                    style = T.small, color = c.muted,
                )
                val on = s.lyricsProviders
                val ordered = on + LyricsProviderId.entries.filter { it !in on }
                ordered.forEach { p ->
                    val enabled = p in on
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Column(Modifier.weight(1f)) {
                            ToggleRow(
                                p.label, enabled,
                                { v ->
                                    vm.updateSettings {
                                        val list = if (v) it.lyricsProviders + p else it.lyricsProviders - p
                                        // One has to stay on: with none, there'd be nothing to ask.
                                        if (list.isEmpty()) it else it.copy(lyricsProviders = list)
                                    }
                                },
                                p.note + " (" + p.host + ")",
                            )
                        }
                        if (enabled && on.size > 1) {
                            CircleButton(
                                Ic.Up, "Ask ${p.label} earlier",
                                { vm.updateSettings { st -> st.copy(lyricsProviders = st.lyricsProviders.toMutableList().also { l -> val i = l.indexOf(p); if (i > 0) { l.removeAt(i); l.add(i - 1, p) } }) } },
                                size = 40.dp, container = c.tint,
                            )
                            CircleButton(
                                Ic.DownArrow, "Ask ${p.label} later",
                                { vm.updateSettings { st -> st.copy(lyricsProviders = st.lyricsProviders.toMutableList().also { l -> val i = l.indexOf(p); if (i in 0 until l.lastIndex) { l.removeAt(i); l.add(i + 1, p) } }) } },
                                size = 40.dp, container = c.tint,
                            )
                        }
                    }
                }
                Text(
                    "Lyrics sites don't promise to keep these open to apps, so a service may stop answering. The app just skips it.",
                    style = T.small, color = c.muted,
                )
            }

            Card(Modifier) {
                Text("Fetching", style = T.h2, color = c.text)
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
                if (s.onlineLyricsType == com.skarif.kairos.data.OnlineLyricsType.SYNCED) {
                    ToggleRow(
                        "Word-by-word lyrics", s.wordLyrics, { v -> vm.updateSettings { it.copy(wordLyrics = v) } },
                        "Prefer lyrics timed word by word: the line fills as each word is sung. Songs that only have line timing still work. Off: line timing only",
                    )
                    if (s.wordLyrics) ToggleRow(
                        "Replace line-synced lyrics from files", s.upgradeToWordLyrics, { v -> vm.updateSettings { it.copy(upgradeToWordLyrics = v) } },
                        "When a song's own lyrics are timed by line, look for a word-by-word version and use it if one exists. Your files are never changed",
                    )
                }
                ToggleRow(
                    "Fetch on Wi-Fi only", s.fetchLyricsWifiOnly, { v -> vm.updateSettings { it.copy(fetchLyricsWifiOnly = v) } },
                    "No automatic lookups on mobile data or other metered networks. Lyrics already saved still show, and the download button always works",
                )
                Text("Look again for songs with no lyrics after", style = T.small, color = c.muted)
                Segmented(com.skarif.kairos.data.MissRetry.entries.map { it.label }, s.lyricsMissRetry.ordinal, { i ->
                    vm.updateSettings { it.copy(lyricsMissRetry = com.skarif.kairos.data.MissRetry.entries[i]) }
                })
                Pill("Clear downloaded lyrics", vm::clearOnlineLyrics, icon = Ic.Close)
            }

            Card(Modifier) {
                Text("Translation", style = T.h2, color = c.text)
                ToggleRow(
                    "Translate lyrics", s.translateLyrics, { v -> vm.updateSettings { it.copy(translateLyrics = v) } },
                    "Shows each line translated under the original. Sends the words to Google Translate; each song is translated once and kept in the app",
                )
                if (s.translateLyrics) {
                    Text("Translate into", style = T.small, color = c.muted)
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((code, label) in translateLanguages) {
                            Pill(label, { vm.updateSettings { it.copy(translateTo = code) } }, selected = s.translateTo == code)
                        }
                    }
                }
            }

            Card(Modifier) {
                Text("Romanization", style = T.h2, color = c.text)
                ToggleRow(
                    "Show romanization", s.showRomanization, { v -> vm.updateSettings { it.copy(showRomanization = v) } },
                    "Lyrics in another script, like Hindi or Japanese, also shown in Latin letters, under the original. Done on this phone, nothing sent anywhere",
                )
                if (s.showRomanization) {
                    ToggleRow(
                        "Romanization as the main text", s.romanizationAsMain, { v -> vm.updateSettings { it.copy(romanizationAsMain = v) } },
                        "The Latin letters replace the original; the karaoke fill then sweeps evenly instead of word by word",
                    )
                }
            }

            Card(Modifier) {
                Text("Lyrics page", style = T.h2, color = c.text)
                // A live sample: it follows the three controls below the moment they move.
                val lk = s.look
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.tint).padding(14.dp)) {
                    val sample = T.h1.copy(
                        fontSize = 22.sp * lk.lyricsScale, lineHeight = 26.sp * lk.lyricsScale,
                        textAlign = if (lk.lyricsAlign == com.skarif.kairos.data.LyricsAlign.CENTER) TextAlign.Center else TextAlign.Start,
                    )
                    Text("The line being sung", Modifier.fillMaxWidth(), style = sample, color = c.text)
                    Text("and the one after it", Modifier.fillMaxWidth().padding(top = 8.dp * lk.lyricsSpacing), style = sample, color = c.muted)
                }
                LookSlider("Text size", "${(lk.lyricsScale * 100).toInt()}%", lk.lyricsScale,
                    com.skarif.kairos.data.Look.MIN_LYRICS_SCALE..com.skarif.kairos.data.Look.MAX_LYRICS_SCALE) { v ->
                    vm.updateSettings { it.copy(look = it.look.copy(lyricsScale = v)) }
                }
                LookSlider("Line spacing", "${(lk.lyricsSpacing * 100).toInt()}%", lk.lyricsSpacing,
                    com.skarif.kairos.data.Look.MIN_LYRICS_SPACING..com.skarif.kairos.data.Look.MAX_LYRICS_SPACING) { v ->
                    vm.updateSettings { it.copy(look = it.look.copy(lyricsSpacing = v)) }
                }
                Text("Alignment", style = T.small, color = c.muted)
                Segmented(com.skarif.kairos.data.LyricsAlign.entries.map { it.label }, lk.lyricsAlign.ordinal, { i ->
                    vm.updateSettings { it.copy(look = it.look.copy(lyricsAlign = com.skarif.kairos.data.LyricsAlign.entries[i])) }
                })
                Pill("Reset", { vm.updateSettings { it.copy(look = it.look.copy(lyricsScale = 1f, lyricsSpacing = 1f, lyricsAlign = com.skarif.kairos.data.LyricsAlign.LEFT)) } }, icon = Ic.Close)
                ToggleRow(
                    "Blur other lines", lk.lyricsBlur, { v -> vm.updateSettings { it.copy(look = it.look.copy(lyricsBlur = v)) } },
                    "Lines further from the one being sung are softer. Off keeps every line sharp",
                )
                ToggleRow(
                    "Line animations", lk.lyricsAnimations, { v -> vm.updateSettings { it.copy(look = it.look.copy(lyricsAnimations = v)) } },
                    "Lines glide, fade and grow as the song moves on. Off changes them at once, which is easier on the eyes and the battery. The sung-word sweep stays",
                )
                ToggleRow(
                    "Auto-scroll", lk.lyricsAutoScroll, { v -> vm.updateSettings { it.copy(look = it.look.copy(lyricsAutoScroll = v)) } },
                    "The list follows the song. Off keeps it where you scrolled it",
                )
            }

            }

            if (pg == "audio") {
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
                Text("Keep screen on", style = T.small, color = c.muted)
                Segmented(com.skarif.kairos.data.KeepScreenOn.entries.map { it.label }, s.keepScreenOn.ordinal, { i ->
                    vm.updateSettings { it.copy(keepScreenOn = com.skarif.kairos.data.KeepScreenOn.entries[i]) }
                })
                Text(
                    when (s.keepScreenOn) {
                        com.skarif.kairos.data.KeepScreenOn.NEVER -> "The screen turns off as your phone usually does"
                        com.skarif.kairos.data.KeepScreenOn.LYRICS -> "Stays on while the lyrics page is open, so you can read along"
                        com.skarif.kairos.data.KeepScreenOn.ALWAYS -> "Stays on while music plays and Kairos is open, and on the lyrics page"
                    },
                    style = T.small, color = c.muted,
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
                Text("Transitions and devices", style = T.h2, color = c.text)
                val bitPerfect = s.outputMode == OutputMode.BIT_PERFECT
                Text("Fade between songs", style = T.small, color = c.muted)
                val fadeChoices = listOf(0, 2, 4, 6, 8)
                Segmented(
                    listOf("Off", "2 s", "4 s", "6 s", "8 s"),
                    fadeChoices.indexOfFirst { it >= s.songFadeSeconds }.let { if (it < 0) fadeChoices.lastIndex else it },
                    { i -> vm.updateSettings { it.copy(songFadeSeconds = fadeChoices[i]) } },
                )
                Text(
                    if (bitPerfect) "Not available in Bit-perfect, which never changes the sound."
                    else "The end of a song fades out and the next one fades in. It is a dip, not an overlap, and songs of the same album are left alone.",
                    style = T.small, color = c.muted,
                )
                ToggleRow(
                    "Skip silence", s.skipSilence, { v -> vm.updateSettings { it.copy(skipSilence = v) } },
                    if (bitPerfect) "Off in Bit-perfect" else "Cuts the quiet stretches inside songs. Synced lyrics can run a little ahead after a cut",
                )
                ToggleRow(
                    "Pause when muted", s.pauseOnMute, { v -> vm.updateSettings { it.copy(pauseOnMute = v) } },
                    "Turning the volume all the way down pauses; turning it up plays again, but only if the mute paused it",
                )
                ToggleRow(
                    "Resume when headphones reconnect", s.resumeOnReconnect, { v -> vm.updateSettings { it.copy(resumeOnReconnect = v) } },
                    "If unplugging or Bluetooth stopped the music, plays again when they are back within 30 minutes",
                )
            }

            ScrobbleCard(vm)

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

            if (pg == "library") {
            Card(Modifier) {
                Text("Library", style = T.h2, color = c.text)
                Text(
                    "${java.text.NumberFormat.getIntegerInstance().format(songs.size)} songs, ${playlists.size} playlists, ${favs.size} favourites",
                    style = T.title, color = c.text,
                )
                ToggleRow(
                    "Ignore \"The\" and \"A\" when sorting", s.ignoreArticles, { v -> vm.updateSettings { it.copy(ignoreArticles = v) } },
                    "The Weeknd sorts under W",
                )
                MinSongLength(vm, s.minSongSeconds, "Leave out ringtones and voice notes shorter than this (scan again to apply)")
                Text("Album and genre columns", style = T.small, color = c.muted)
                Segmented(
                    (com.skarif.kairos.data.Look.MIN_LIBRARY_COLUMNS..com.skarif.kairos.data.Look.MAX_LIBRARY_COLUMNS).map { it.toString() },
                    s.look.libraryColumns - com.skarif.kairos.data.Look.MIN_LIBRARY_COLUMNS,
                    { i -> vm.updateSettings { it.copy(look = it.look.copy(libraryColumns = i + com.skarif.kairos.data.Look.MIN_LIBRARY_COLUMNS)) } },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(if (scan == com.skarif.kairos.ui.ScanState.Scanning) "Scanning…" else "Scan again", vm::scanNow, icon = Ic.Refresh)
                    Pill("Music folders", onFolders, icon = Ic.Folder)
                }
            }

            }

            if (pg == "content" && vm.onlineAvailable) {
            Card(Modifier) {
                Text("Hide from online results", style = T.h2, color = c.text)
                Text("Songs on this phone are never hidden. Applies to search, playlists, radio and Explore.", style = T.small, color = c.muted)
                ToggleRow(
                    "Hide explicit songs", s.hideExplicit, { v -> vm.updateSettings { it.copy(hideExplicit = v) } },
                    "Looks for the (Explicit) label in the title. Not every explicit song carries one, so some can still show.",
                )
                ToggleRow(
                    "Hide video songs", s.hideVideoSongs, { v -> vm.updateSettings { it.copy(hideVideoSongs = v) } },
                    "Keeps official audio tracks, drops plain YouTube videos. Not applied on the Videos tab. Where YouTube Music's song search is empty, this can hide every result.",
                )
                ToggleRow(
                    "Hide non-musical results", s.hideNonMusical, { v -> vm.updateSettings { it.copy(hideNonMusical = v) } },
                    "Podcasts, interviews, reactions and very long streams, found by title and length. Best effort.",
                )
            }
            Card(Modifier) {
                Text("Default content country", style = T.h2, color = c.text)
                Text("Decides which charts, trends and availability YouTube Music shows. Search results from before the change are dropped.", style = T.small, color = c.muted)
                val codes = (listOf("") + com.skarif.kairos.data.ContentCountries.common).let { l -> if (s.contentCountry in l) l else l + s.contentCountry }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    codes.forEach { code ->
                        Pill(
                            com.skarif.kairos.data.ContentCountries.name(code),
                            { vm.updateSettings { it.copy(contentCountry = code) } },
                            selected = s.contentCountry == code,
                        )
                    }
                }
            }
            Card(Modifier) {
                Text("Library tiles", style = T.h2, color = c.text)
                Text("Choose which tiles sit at the top of Library. The songs on this phone are always below them.", style = T.small, color = c.muted)
                com.skarif.kairos.data.LibraryCard.entries.forEach { card ->
                    ToggleRow(
                        card.label, com.skarif.kairos.data.LibraryCards.isShown(s.hiddenLibraryCards, card),
                        { on -> vm.updateSettings { it.copy(hiddenLibraryCards = com.skarif.kairos.data.LibraryCards.withShown(it.hiddenLibraryCards, card, on)) } },
                        card.blurb,
                    )
                }
            }
            }

            if (pg == "backup") {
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

            if (pg == "about") {
            Card(Modifier) {
                Text("Privacy", style = T.h2, color = c.text)
                ToggleRow(
                    "Block screenshots", s.look.blockScreenshots, { v -> vm.updateSettings { it.copy(look = it.look.copy(blockScreenshots = v)) } },
                    "Hides Kairos in the recent-apps view and stops screenshots and screen recording",
                )
            }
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
    // A short wait, so dragging the length slider asks the phone once, not at every step.
    LaunchedEffect(s.minSongSeconds) { kotlinx.coroutines.delay(250); vm.loadFolders() }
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
                MinSongLength(vm, s.minSongSeconds, "Ignore audio shorter than this, like ringtones and voice notes")
            }
            Pill(
                if (scan == ScanState.Scanning) "Scanning…" else "Scan $total files",
                vm::scanNow, accent = true, big = true, modifier = Modifier.fillMaxWidth(),
            )
            (scan as? ScanState.Done)?.let { Text("Library updated: ${it.songs} songs.", style = T.body, color = c.text) }
    }
}

/** Online build: stream quality, the offline cache, and a check of what works on this network. */
/** ListenBrainz: paste your token once; every song you listen to is added to your history there. */
@Composable
private fun ScrobbleCard(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val pending by vm.scrobblePending.collectAsStateWithLifecycle()
    // Plain remember, not rememberSaveable: a secret should not be written into saved instance state.
    var token by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val connected = s.listenBrainzToken.isNotBlank()
    Card(Modifier) {
        Text("Scrobbling (ListenBrainz)", style = T.h2, color = c.text)
        Text(
            "Adds the songs you listen to to your ListenBrainz history. It sends the artist, title, album, start time and length, and nothing else. Off until you connect.",
            style = T.small, color = c.muted,
        )
        if (!connected) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(com.skarif.kairos.ui.theme.Radius.item)).background(c.card).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (token.isEmpty()) Text("Paste your user token", style = T.body.copy(fontSize = 16.sp), color = c.muted)
                androidx.compose.foundation.text.BasicTextField(
                    token, { token = it.trim() }, Modifier.fillMaxWidth().semantics { contentDescription = "ListenBrainz token" }, singleLine = true,
                    textStyle = T.body.copy(fontSize = 16.sp, color = c.text),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                )
            }
            Pill("Check and connect", { vm.connectListenBrainz(token) }, icon = Ic.Refresh)
            Text("Find the token at listenbrainz.org, under Settings.", style = T.small, color = c.muted)
        } else {
            ToggleRow("Send listens", s.scrobble, { v -> vm.updateSettings { it.copy(scrobble = v) } },
                if (s.offlineMode) "Paused while Offline mode is on" else "A song counts after half of it, or four minutes. Songs left out of your taste are never sent")
            if (pending > 0) {
                Text("$pending listens waiting for a connection", style = T.small, color = c.muted)
                Pill("Send them now", vm::sendWaitingListens, icon = Ic.Refresh)
            }
            Pill("Disconnect", vm::disconnectListenBrainz, icon = Ic.Close)
        }
    }
}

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
        KairosSlider(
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

/**
 * The one place the app calls Material's Slider. Its plain overload is marked deprecated (the replacement wants a
 * SliderState and extra thumb/track slots we don't use), which printed one build warning per call. Wrapping it
 * here keeps the suppression in a single spot and the call sites short.
 */
@Suppress("DEPRECATION")
@Composable
private fun KairosSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    colors: androidx.compose.material3.SliderColors = androidx.compose.material3.SliderDefaults.colors(),
) = androidx.compose.material3.Slider(
    value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps, colors = colors,
)

/** A label with its value on the right and a slider under it, in the accent colour (Lyrics page, and the like). */
@Composable
private fun LookSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, onChange: (Float) -> Unit) {
    val c = P.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.title, color = c.text)
        Text(valueText, style = T.num, color = c.accent)
    }
    KairosSlider(
        value = value, onValueChange = onChange, valueRange = range, steps = steps,
        colors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
        ),
    )
}

/** "Off", "45 s", "2 min", "1 min 30 s". */
internal fun songLengthText(seconds: Int): String = when {
    seconds <= 0 -> "Off"
    seconds < 60 -> "$seconds s"
    seconds % 60 == 0 -> "${seconds / 60} min"
    else -> "${seconds / 60} min ${seconds % 60} s"
}

/** Songs shorter than this are left out of the library: 0 to 3 minutes in steps of 5 seconds. Shown on the Library page and the Folders page. */
@Composable
private fun MinSongLength(vm: MainViewModel, seconds: Int, hint: String) {
    val max = com.skarif.kairos.data.MAX_MIN_SONG_SECONDS
    LookSlider("Minimum song length", songLengthText(seconds), seconds.toFloat(), 0f..max.toFloat(), steps = max / 5 - 1) { v ->
        vm.updateSettings { it.copy(minSongSeconds = Math.round(v / 5f) * 5) }
    }
    Text(hint, style = T.small, color = P.colors.muted)
}
