package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.DoodleTitle
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.shadow
import com.skarif.kairos.ui.components.Gate
import com.skarif.kairos.ui.UpdateState
import com.skarif.kairos.data.AppTemplate
import androidx.compose.runtime.CompositionLocalProvider
import com.skarif.kairos.ui.components.settingAnchor
import com.skarif.kairos.ui.components.LocalSettingTarget
import com.skarif.kairos.ui.components.SettingTarget
import androidx.compose.foundation.horizontalScroll
import com.skarif.kairos.ui.components.ChoiceRow
import com.skarif.kairos.ui.components.bleed
import com.skarif.kairos.ui.components.BackTabHeader
import android.net.Uri
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.skarif.kairos.ui.components.pressScale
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.skarif.kairos.ui.components.detectSidewaysFirst
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.LyricsPreference
import com.skarif.kairos.data.LyricsProviderId
import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.AppFont
import com.skarif.kairos.ui.theme.toShape
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.ControlStyle
import com.skarif.kairos.data.KnobStyle
import com.skarif.kairos.data.Look
import com.skarif.kairos.data.DEFAULT_BACKGROUND_GLOW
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
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ActionRow
import com.skarif.kairos.ui.components.RadioCard
import com.skarif.kairos.ui.components.SeekPreview
import com.skarif.kairos.ui.components.Segmented
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.skarif.kairos.data.AppTab
import com.skarif.kairos.data.BACKGROUND_IMAGE_FILE
import com.skarif.kairos.data.CUSTOM_FONT_FILE
import com.skarif.kairos.data.ColorStyle
import com.skarif.kairos.data.ContentCountries
import com.skarif.kairos.data.CoverShape
import com.skarif.kairos.data.HomeCardStyle
import com.skarif.kairos.data.EdgeStyle
import com.skarif.kairos.data.KeepScreenOn
import com.skarif.kairos.data.LibraryCard
import com.skarif.kairos.data.LibraryCards
import com.skarif.kairos.data.LyricsAlign
import com.skarif.kairos.data.MAX_MIN_SONG_SECONDS
import com.skarif.kairos.data.MissRetry
import com.skarif.kairos.data.OnlineLyricsType
import com.skarif.kairos.data.OutlineStyle
import com.skarif.kairos.data.SeekSync
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.SettingsIndex
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.UiSize
import com.skarif.kairos.data.VideoQuality
import com.skarif.kairos.perf.PerfLog
import com.skarif.kairos.ui.Loadable
import com.skarif.kairos.ui.components.KairosSheet
import com.skarif.kairos.ui.components.FoldCard
import com.skarif.kairos.ui.components.MoreOptions
import com.skarif.kairos.ui.motion.Motion
import java.io.File
import kotlin.math.round
import kotlinx.coroutines.delay

private val SWATCHES = listOf(
    0xFFBD3657.toInt() to "Raspberry", 0xFF288278.toInt() to "Teal", 0xFF5B85B4.toInt() to "Blue",
    0xFFEF75AD.toInt() to "Pink", 0xFFF8C630.toInt() to "Yellow",
    0xFF7C5CE0.toInt() to "Violet", 0xFFF07C2E.toInt() to "Orange", 0xFF3FA46A.toInt() to "Green", 0xFF2CB5C8.toInt() to "Cyan",
)

@Composable
private fun Header(title: String, onBack: () -> Unit, content: @Composable ColumnScope.(chip: Color) -> Unit = {}) {
    // The same panel as the main tabs, reaching past the page's side padding.
    BackTabHeader(title, onBack, Modifier.bleed(18.dp), content = content)
}

private fun pageTitle(page: String) = when (page) {
    "templates" -> "Templates"; "appearance" -> "Appearance"; "player" -> "Player"; "lyrics" -> "Lyrics"
    "audio" -> "Audio and playback"; "library" -> "Library"; "online" -> "Online"; "backup" -> "Backup and data"; "general" -> "General"; "moods" -> "Moods and Zen"; "backgrounds" -> "Backgrounds"; else -> "About"
}

/** One tappable category on the Settings hub: an icon in an accent circle, a title, a one-line summary of the current choices. */
@Composable
internal fun HubRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) = HubRow(icon, title, summary, false, onClick)

/** [open]: for a row that unfolds in place, its arrow turns down when open. */
@Composable
internal fun HubRow(icon: ImageVector, title: String, summary: String, open: Boolean, onClick: () -> Unit) {
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 90f else 0f, label = "hubArrow")
    val c = P.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // The chevron leans in the direction you are about to go while the row is held.
    val nudge by animateDpAsState(
        if (pressed) 5.dp else 0.dp, spring(dampingRatio = 0.5f, stiffness = 500f), label = "chevronNudge",
    )
    Row(
        Modifier.fillMaxWidth().pressScale(interaction, 0.98f).clip(Shapes.art)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconBadge(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = T.label, color = c.text, maxLines = 1)
            Text(summary, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = turn; translationX = nudge.toPx() })
    }
}

/** A rounded card holding a few hub rows. */
@Composable
private fun HubGroup(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, Modifier.padding(start = 6.dp).semantics { heading() }, style = T.title, color = P.colors.text)
        Card(Modifier, content = { content() })
    }
}

/** The seekbar style picker: a pinned live preview of the current choice over a scrolling list; tapping a row applies it at once. */
@Composable
private fun SeekStyleSheet(s: Settings, onPick: (SeekStyle) -> Unit, onDismiss: () -> Unit) {
    val c = P.colors
    KairosSheet(onDismiss) { close ->
        var group by remember { mutableIntStateOf(SEEK_GROUPS.indexOfFirst { s.seekStyle in it.second }.coerceAtLeast(0)) }
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionHeading("Seekbar style")
                    Text("${s.seekStyle.label}${if (s.seekStyle.tag.isNotEmpty()) " \u00B7 ${s.seekStyle.tag}" else ""}", style = T.small, color = c.muted)
                }
                Pill("Done", close, accent = true)
            }
            if (s.seekStyle != SeekStyle.BARS) {
                SeekPreview(s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = 64.dp, knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
            }
            Segmented(SEEK_GROUPS.map { it.first }, group, { group = it })
            // Two to a row: a whole group fits on one screen.
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(SEEK_GROUPS[group].second, key = { it.name }) { st ->
                    val sel = st == s.seekStyle
                    val shape = Shapes.item
                    Column(
                        Modifier.fillMaxWidth().clip(shape)
                            .background(if (sel) c.tint else c.chip)
                            .border(if (sel) 2.dp else c.hairlineWidth, if (sel) c.accent else c.hairline, shape)
                            .selectable(selected = sel, role = Role.RadioButton, onClick = { onPick(st) })
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SeekPreview(st, s.seekMotion, Modifier.fillMaxWidth(), height = 52.dp, animate = false, knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync)
                        Text(st.label, style = T.label.copy(fontSize = 15.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(st.blurb, style = T.small.copy(fontSize = 12.sp), color = c.muted, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** The seek bar picker's tabs. */
private val SEEK_GROUPS = listOf(
    "Playful" to SeekStyle.entries.filter { it.playful },
    "Simple" to SeekStyle.entries.filter { it == SeekStyle.LINE || it == SeekStyle.BARS || (it.simple && !it.playful) }.sortedByDescending { it == SeekStyle.LINE },
    "Scenes" to SeekStyle.entries.filter { !it.simple && it != SeekStyle.BARS },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onFolders: () -> Unit, onEqualizer: () -> Unit, onReplayOnboarding: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val art by vm.artwork.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.addLrcFolder(uri)
    }
    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.setCustomFont(uri)
    }
    // The custom colour picker: hue, saturation and brightness, seeded from the colour now in use.
    val picking = remember { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsQuery by rememberSaveable { mutableStateOf("") }
    // A search result opens its page and points at the setting itself (see settingAnchor).
    var target by remember { mutableStateOf<SettingTarget?>(null) }
    LaunchedEffect(page) { if (page == null) target = null }
    var pickingSeek by remember { mutableStateOf(false) }
    if (pickingSeek) SeekStyleSheet(s, { st -> vm.updateSettings { it.copy(seekStyle = st) } }, { pickingSeek = false })
    val seedHsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(s.fixedColor, it) } }
    val hue = remember { mutableFloatStateOf(seedHsv[0]) }
    val sat = remember { mutableFloatStateOf(seedHsv[1]) }
    val bri = remember { mutableFloatStateOf(seedHsv[2].coerceAtLeast(0.2f)) }
    fun applyCustomColour() {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue.floatValue, sat.floatValue, bri.floatValue))
        vm.updateSettings { it.copy(colorFromArt = false, fixedColor = argb) }
    }
    val songs by vm.songs.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val scan by vm.scan.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) ConfirmDialog(
        "Clear listening history?",
        "Stats, Most played, On repeat and your mixes start over. Favourites and playlists stay. Back up first if you might want it back.",
        confirm = "Clear", dismiss = "Keep",
        onConfirm = { vm.clearHistory(); confirmClear = false }, onDismiss = { confirmClear = false },
    )
    var confirmReset by remember { mutableStateOf(false) }
    if (confirmReset) ConfirmDialog(
        "Reset all settings?",
        "Look, player, lyrics, sound and online settings go back to how Kairos comes, and Offline mode turns off. Your music, playlists, downloads, history, folders and saved equalizer presets stay.",
        confirm = "Reset", dismiss = "Keep",
        onConfirm = { vm.resetSettings(); confirmReset = false }, onDismiss = { confirmReset = false },
    )

    // Every page opens at its top; going back returns to where the list was left.
    val scroll = rememberScrollState()
    var listAt by rememberSaveable { mutableIntStateOf(0) }
    var shownPage by rememberSaveable { mutableStateOf(page) }
    LaunchedEffect(page) {
        if (page == shownPage) return@LaunchedEffect
        if (shownPage == null) listAt = scroll.value
        shownPage = page
        withFrameNanos {} // the new page is laid out, so it can be scrolled
        scroll.scrollTo(if (page == null) listAt else 0)
    }
    CompositionLocalProvider(LocalSettingTarget provides target) {
    PageColumn(page?.let(::pageTitle) ?: "Settings", scroll) {
            // Going into a page slides it in from the right, going back slides it out the same way.
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState != null
                    (fadeIn(Motion.fadeIn()) + slideInHorizontally(Motion.sheet()) { if (forward) it / 7 else -it / 7 })
                        .togetherWith(fadeOut(Motion.fadeOut()) + slideOutHorizontally(Motion.sheet()) { if (forward) -it / 7 else it / 7 })
                        .using(SizeTransform(clip = false) { _, _ -> snap() })
                },
                label = "settingsPage",
            ) { pg ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (pg == null) {
                Header("Settings", onBack) { chip ->
                    DoodleTitle(mixedHeadline("Make it " to false, "yours" to true))
                    SearchField(settingsQuery, { settingsQuery = it }, "Search settings", container = chip, height = 52.dp)
                }
                if (settingsQuery.isNotBlank()) {
                    val found = SettingsIndex.search(settingsQuery)
                    if (found.isEmpty()) Text("Nothing matches \"${settingsQuery.trim()}\". Try a shorter word, like \"lyrics\" or \"dark\".", style = T.small, color = c.muted)
                    else HubGroup {
                        found.forEach { en -> HubRow(Ic.Search, en.title, en.pageLabel) { target = SettingTarget(en.row); page = en.page; settingsQuery = "" } }
                    }
                }
                if (settingsQuery.isBlank()) {
                val kind = if (s.colorFromArt) "album colours" else "fixed colour"
                HubGroup("Look") {
                    HubRow(Ic.Disc, "Templates", "${s.look.template.label}: the whole look in one tap") { page = "templates" }
                    HubRow(Ic.Scene, "Backgrounds", "Behind the app and player, and behind the lyrics") { page = "backgrounds" }
                    HubRow(Ic.Moon, "Moods and Zen", "Sounds beside the music, and places to rest") { page = "moods" }
                    HubRow(Ic.Palette, "Appearance", "${s.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} theme, $kind, text, shapes") { page = "appearance" }
                }
                HubGroup("Listening") {
                    HubRow(Ic.Wave, "Player", "${s.seekStyle.label} seekbar, buttons, mini player") { page = "player" }
                    HubRow(Ic.Lyrics, "Lyrics", "Size, sources, translation") { page = "lyrics" }
                    HubRow(Ic.Speed, "Audio and playback", "Output, fades, autoplay, shuffle") { page = "audio" }
                    HubRow(Ic.Sliders, "Equalizer", "Bands, presets, bass and reverb", onClick = onEqualizer)
                }
                HubGroup("Your music") {
                    HubRow(
                        Ic.Discover, "Online",
                        if (s.offlineMode) "Offline mode is on" else "${if (s.autoStreamQuality) "Auto" else s.streamQuality.label} quality, downloads, filters",
                    ) { page = "online" }
                    HubRow(Ic.Library, "Library", "${java.text.NumberFormat.getIntegerInstance().format(songs.size)} songs, ${playlists.size} playlists, folders") { page = "library" }
                    val lastBackup by vm.lastBackup.collectAsStateWithLifecycle()
                    val autoBackup by vm.autoBackupFolder.collectAsStateWithLifecycle()
                    HubRow(Ic.Folder, "Backup and data", vm.backupSummary(lastBackup, autoBackup != null)) { page = "backup" }
                }
                HubGroup("The app") {
                    HubRow(Ic.Settings, "General", "Start page, dock, haptics, screenshots") { page = "general" }
                    val u by vm.onlineUi.update.collectAsStateWithLifecycle()
                    HubRow(
                        Ic.Refresh, "Check for updates",
                        when (u) {
                            is UpdateState.Available -> "Version ${(u as UpdateState.Available).version} is out: tap to update"
                            UpdateState.Checking -> "Checking…"
                            UpdateState.UpToDate -> "You're up to date"
                            UpdateState.Failed -> "Couldn't check: tap to try again"
                            else -> "Tap to check GitHub now"
                        },
                    ) { if (u is UpdateState.Available) vm.onlineUi.showUpdate() else vm.onlineUi.checkForUpdate() }
                    HubRow(Ic.Info, "About", "Kairos, credits and services") { page = "about" }
                    HubRow(Ic.Trash, "Reset all settings", "Back to how Kairos comes. Your music stays") { confirmReset = true }
                }
                }
            } else {
                Header(pageTitle(pg), { page = null })
                BackHandler { page = null }
            }
            // A page with many cards shows them a few at a time, under tabs, not as one long scroll.
            // Offline mode leaves only its own switch on Online, so there is nothing to split.
            val tabs = if (pg == "online" && vm.onlineName == null) emptyList() else PAGE_TABS[pg].orEmpty()
            var tab by rememberSaveable(pg, tabs.size) { mutableIntStateOf(0) }
            if (tabs.isNotEmpty()) {
                remember(target) { target?.exactOnly = true }
                Segmented(tabs, tab, { tab = it }, Modifier.fillMaxWidth())
                // Opened from a search: go through the tabs until the row that was looked for turns up.
                LaunchedEffect(target) {
                    val t = target?.takeIf { !it.claimed } ?: return@LaunchedEffect
                    for (exact in listOf(true, false)) {
                        t.exactOnly = exact
                        for (i in tabs.indices) {
                            tab = i
                            repeat(3) { withFrameNanos {} }
                            if (t.claimed) return@LaunchedEffect
                        }
                    }
                    tab = 0
                }
            }

            if (pg == "moods") { if (tab == 0) MoodsPanel(vm) else ZenCard(vm) }

            if (pg == "backgrounds") { if (tab == 0) BackgroundCard(vm) else LyricsBackgroundCard(vm) }

            if (pg == "templates") {
                TemplatesPage(s, onApply = vm::pickTemplate, onGoBack = vm::previousLook)
            }

            if (pg == "appearance") {
            val tpl = s.look.template
            if (tab == 0) Card(Modifier) {
                SectionHeading("Theme")
                Gate(
                    tpl.dark == null,
                    "${tpl.label} is made for ${if (tpl.dark == true) "dark" else "light"} mode. Switch to Kairos in Templates to choose.",
                ) {
                    Segmented(listOf("Light", "Dark", "System"), s.themeMode.ordinal, { i ->
                        vm.updateSettings { it.copy(themeMode = ThemeMode.entries[i]) }
                    })
                }
                Gate(
                    !s.look.systemColor && tpl != AppTemplate.MONO && tpl != AppTemplate.STAGE && tpl != AppTemplate.LIME,
                    if (tpl == AppTemplate.MONO || tpl == AppTemplate.STAGE) "${tpl.label} is black and white; colour comes only from the pictures. Switch template in Templates to pick a colour."
                    else if (tpl == AppTemplate.LIME) "Lime always uses its own lime. Switch template in Templates to pick a colour."
                    else "System colours is on, so the colour comes from your wallpaper.",
                ) {
                Text("Colour", Modifier.settingAnchor("Colour"), style = T.title, color = c.text)
                // One row that scrolls sideways, instead of three wrapped rows of swatches.
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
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
                    val pickColors = SliderDefaults.colors(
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
                }
                // Mono and Stage have no colour and Lime only its own, so the style and source would change nothing.
                Gate(tpl != AppTemplate.MONO && tpl != AppTemplate.STAGE && tpl != AppTemplate.LIME, null) {
                ChoiceRow("Colour style", ColorStyle.entries, s.look.colorStyle, { it.label }) { st -> vm.updateSettings { it.copy(look = it.look.copy(colorStyle = st)) } }
                Text(s.look.colorStyle.blurb + ", whichever colour is used.", style = T.small, color = c.muted)
                ToggleRow(
                    "System colours", s.look.systemColor, { v -> vm.updateSettings { it.copy(look = it.look.copy(systemColor = v)) } },
                    if (Build.VERSION.SDK_INT >= 31) "Takes the accent from your wallpaper (Material You), over the choice above" else "Needs Android 12 or newer",
                    enabled = Build.VERSION.SDK_INT >= 31 && tpl != AppTemplate.MONO && tpl != AppTemplate.STAGE && tpl != AppTemplate.LIME,
                )
                }
                // The other templates paint their own page colours; only Kairos has a pure black variant.
                val darkPossible = s.themeMode != ThemeMode.LIGHT && tpl == AppTemplate.KAIROS
                ToggleRow(
                    "Pure black in dark mode", s.pureBlack, { v -> vm.updateSettings { it.copy(pureBlack = v) } },
                    when {
                        tpl != AppTemplate.KAIROS -> "${tpl.label} uses its own page colours"
                        darkPossible -> "Saves battery on AMOLED screens"
                        else -> "Only in dark mode"
                    },
                    enabled = darkPossible,
                )
            }

            if (tab == 0) Card(Modifier) {
                SectionHeading("Home card")
                Segmented(HomeCardStyle.entries.map { it.label }, s.homeCardStyle.ordinal, { i ->
                    vm.updateSettings { it.copy(homeCardStyle = HomeCardStyle.entries[i]) }
                })
                Text(
                    if (s.homeCardStyle == HomeCardStyle.TIME_OF_DAY) "Petals at sunrise, waves in the afternoon, a ringed planet at dusk, stars at night."
                    else "The big card on Home uses the seekbar's style.",
                    style = T.small, color = c.muted,
                )
            }

            if (tab == 1) FoldCard("Font", s.look.font.label, start = true) {
                val hasFont = remember(s.look.fontVersion) { File(ctx.filesDir, CUSTOM_FONT_FILE).exists() }
                ChoiceRow("Typeface", AppFont.entries, s.look.font, { it.label }) { f ->
                    // "Your font" with no file yet goes straight to the picker.
                    if (f == AppFont.CUSTOM && !hasFont) pickFont.launch(arrayOf("*/*"))
                    else vm.updateSettings { it.copy(look = it.look.copy(font = f)) }
                }
                if (s.look.font == AppFont.CUSTOM) {
                    Pill("Change font file", { pickFont.launch(arrayOf("*/*")) }, icon = Ic.Plus)
                    Text("A .ttf or .otf. A copy is kept inside the app and goes into backups. A font with one weight shows bold text with a synthetic bold.", style = T.small, color = c.muted)
                }
                Text("Letters outside Latin (Hindi, Bengali, Japanese...) always use your phone's own font.", style = T.small, color = c.muted)
            }

            if (tab == 1) FoldCard("Shapes and size", "Covers, interface size") {
                Text("Cover shape", Modifier.settingAnchor("Cover shape"), style = T.title, color = c.text)
                Text("Song covers in lists, queues and sheets. The big player cover keeps its own corners.", style = T.small, color = c.muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    CoverShape.entries.forEach { shp ->
                        val on = s.look.coverShape == shp
                        Column(
                            Modifier
                                .clip(Shapes.art)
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
                ChoiceRow("Interface size", UiSize.entries, UiSize.of(s.look.uiScale), { it.label }) { sz ->
                    vm.updateSettings { it.copy(look = it.look.copy(uiScale = sz.scale)) }
                }
                Text("Scales text and spacing together, like Android's Display size. Compact fits more on screen but makes buttons a little smaller.", style = T.small, color = c.muted)
            }



            }

            if (pg == "general") {
                Card(Modifier) {
                    SectionHeading("Navigation")
                    ChoiceRow("Start page", AppTab.entries, s.look.startTab, { it.label }) { t -> vm.updateSettings { it.copy(look = it.look.copy(startTab = t, hiddenTabs = it.look.hiddenTabs - t)) } }
                    Text("Kairos opens on this page. Choosing one you had hidden brings its dock button back.", style = T.small, color = c.muted)
                    Text("Dock buttons", Modifier.settingAnchor("Dock buttons"), style = T.title, color = c.text)
                    listOf(AppTab.LIBRARY, AppTab.STATS, AppTab.SEARCH).forEach { t ->
                        ToggleRow(t.label, t !in s.look.hiddenTabs, { on ->
                            vm.updateSettings {
                                val hidden = if (on) it.look.hiddenTabs - t else it.look.hiddenTabs + t
                                // The start page can't be a page whose button is gone.
                                it.copy(look = it.look.copy(hiddenTabs = hidden, startTab = if (it.look.startTab in hidden) AppTab.HOME else it.look.startTab))
                            }
                        })
                    }
                    Text("Home is always there. A hidden page still opens from the menu and from links inside the app.", style = T.small, color = c.muted)
            }

                Card(Modifier) {
                    SectionHeading("Behaviour")
                    ToggleRow(
                        "Haptics", s.look.haptics, { v -> vm.updateSettings { it.copy(look = it.look.copy(haptics = v)) } },
                        "Vibration when you long-press, drag or tap controls. Off silences Kairos's vibrations only",
                    )
                    ToggleRow(
                        "Block screenshots", s.look.blockScreenshots, { v -> vm.updateSettings { it.copy(look = it.look.copy(blockScreenshots = v)) } },
                        "Hides Kairos in the recent-apps view and stops screenshots and screen recording",
                    )
                }

            }

            if (pg == "player") {
            val ownBar = s.look.layout == PlayerLayout.ORBIT || s.look.layout == PlayerLayout.PHOTO || s.look.layout == PlayerLayout.SPOTLIGHT
            val barWhy = if (s.look.layout == PlayerLayout.ORBIT) "The Orbit layout uses its ring as the seekbar, so these don't show in the player."
                else "The ${s.look.layout.label} layout has its own thin seekbar, so these don't show in the player."

            if (tab == 0) Card(Modifier) {
                SectionHeading("Seekbar")
                Gate(!ownBar, barWhy) {
                Text("How the song's progress looks in the player. Animated scenes, coloured by the album (see Seekbar colours below).", style = T.small, color = c.muted)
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
                ChoiceRow("Animation", SeekMotion.entries, s.seekMotion, { it.label }) { m -> vm.updateSettings { it.copy(seekMotion = m) } }
                Text(
                    when (s.seekMotion) {
                        SeekMotion.STILL -> "Scenes are drawn but don't move. Easiest on the battery."
                        SeekMotion.REACTIVE -> "Normal speed, and the player's scene pulses with the real music. It reads the audio only while the full player is moving, and keeps a steady pulse if the audio can't be read."
                        else -> "The scenes move while a song plays, and the Home card moves while you look at it."
                    },
                    style = T.small, color = c.muted,
                )
                ChoiceRow("Seekbar colours", SeekSync.entries, s.look.seekSync, { it.label }) { sy -> vm.updateSettings { it.copy(look = it.look.copy(seekSync = sy)) } }
                Text("Album colour recolours the whole scene to match the cover, and changes with each song.", style = T.small, color = c.muted)
                }
            }

            if (tab == 0) FoldCard("Seekbar size", "Knob, height, edge line") {
                Gate(!ownBar, barWhy) {
                ChoiceRow("Seekbar knob", KnobStyle.entries, s.look.knob, { it.label }) { k -> vm.updateSettings { it.copy(look = it.look.copy(knob = k)) } }
                // Still: the bar above already moves, and two running scenes cost battery for no reason.
                SeekPreview(
                    s.seekStyle, s.seekMotion, Modifier.fillMaxWidth(), height = s.look.seekHeightDp.dp, animate = false,
                    knob = s.look.knob, knobScale = s.look.knobScale, edgeDp = s.look.edgeDp, sync = s.look.seekSync,
                )
                val sliderColors = SliderDefaults.colors(
                    thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Height in the player", Modifier.settingAnchor("Height in the player"), style = T.title, color = c.text)
                    Text("${s.look.seekHeightDp} dp", style = T.num, color = c.accent)
                }
                KairosSlider(
                    value = s.look.seekHeightDp.toFloat(),
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(seekHeightDp = v.toInt())) } },
                    valueRange = Look.MIN_SEEK_HEIGHT.toFloat()..Look.MAX_SEEK_HEIGHT.toFloat(),
                    colors = sliderColors,
                )
                MoreOptions("More options", "Knob size, edge line, outline") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Knob size", Modifier.settingAnchor("Knob size"), style = T.title, color = c.text)
                    Text("${(s.look.knobScale * 100).toInt()}%", style = T.num, color = c.accent)
                }
                KairosSlider(
                    value = s.look.knobScale,
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(knobScale = (Math.round(v * 20f) / 20f))) } },
                    valueRange = Look.MIN_KNOB_SCALE..Look.MAX_KNOB_SCALE,
                    colors = sliderColors,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Edge line", Modifier.settingAnchor("Edge line"), style = T.title, color = c.text)
                    Text("${"%.1f".format(s.look.edgeDp)} dp", style = T.num, color = c.accent)
                }
                KairosSlider(
                    value = s.look.edgeDp,
                    onValueChange = { v -> vm.updateSettings { it.copy(look = it.look.copy(edgeDp = (Math.round(v * 10f) / 10f))) } },
                    valueRange = Look.MIN_EDGE_DP..Look.MAX_EDGE_DP,
                    colors = sliderColors,
                )
                Text("The line along the played part and its glow.", style = T.small, color = c.muted)
                ChoiceRow("Edge line style", EdgeStyle.entries, s.look.edgeStyle, { it.label }) { e -> vm.updateSettings { it.copy(look = it.look.copy(edgeStyle = e)) } }
                ChoiceRow("Outline", OutlineStyle.entries, s.look.outlineStyle, { it.label }) { o -> vm.updateSettings { it.copy(look = it.look.copy(outlineStyle = o)) } }
                }
                }
            }

            if (tab == 1) Card(Modifier) {
                SectionHeading("Buttons, layout and visualizer")
                Gate(!ownBar, if (s.look.layout == PlayerLayout.ORBIT) "Orbit always uses thin outlined buttons." else if (s.look.layout == PlayerLayout.SPOTLIGHT) "Spotlight has its own round buttons." else "Photo uses glass buttons on the cover.") {
                    ChoiceRow("Playback buttons", ControlStyle.entries, s.look.controls, { it.label }) { cs -> vm.updateSettings { it.copy(look = it.look.copy(controls = cs)) } }
                }
                ChoiceRow("Now Playing layout", PlayerLayout.entries, s.look.layout, { it.label }) { l -> vm.updateSettings { it.copy(look = it.look.copy(layout = l)) } }
                Text(
                    when (s.look.layout) {
                        PlayerLayout.CARD -> "The cover is an inset rounded card and the album is under the title. Vinyl mode, video and swiping to change song work the same."
                        PlayerLayout.CLASSIC -> "The cover fills the top of the player with the album over it."
                        PlayerLayout.ORBIT -> "A round cover inside a frosted glass ring. The ring is the seekbar: drag along it. The next and previous covers peek in at the sides."
                        PlayerLayout.PHOTO -> "The cover fills the screen and melts into its colour at the bottom; the title, a glass volume pill and glass buttons sit over it."
                        PlayerLayout.SPOTLIGHT -> "A big round cover on its own blurred light, the title and three lines of the lyrics centred under it, and a thin line to seek."
                    },
                    style = T.small, color = c.muted,
                )
                Gate(!ownBar, "The visualizer shows in the Classic and Card layouts.") {
                ChoiceRow("Visualizer", VisualizerStyle.entries, s.look.visualizer, { it.label }) { v -> vm.updateSettings { it.copy(look = it.look.copy(visualizer = v)) } }
                Text(
                    "Moves with the real music above the seek bar in the full player. It reads the audio as it plays, only while it is on screen. " +
                        "Songs played as compressed pass-through or offload can't be read, and the bars stay flat.",
                    style = T.small, color = c.muted,
                )
                }
            }

            if (tab == 2) Card(Modifier) {
                SectionHeading("Effects")
                ToggleRow(
                    "Edge lighting", s.look.edgeLighting, { v -> vm.updateSettings { it.copy(look = it.look.copy(edgeLighting = v)) } },
                    "A soft glow of the album's colour around the screen when a song starts and at the chorus",
                )
                ToggleRow(
                    "Frosted glass", s.look.frostedGlass, { v -> vm.updateSettings { it.copy(look = it.look.copy(frostedGlass = v)) } },
                    when {
                        Build.VERSION.SDK_INT < 31 -> "Needs Android 12 or newer"
                        s.look.template == AppTemplate.MONO -> "Mono uses flat panels"
                        else -> "Blurred glass behind the dock and mini player"
                    },
                    enabled = Build.VERSION.SDK_INT >= 31 && s.look.template != AppTemplate.MONO,
                )
                ToggleRow(
                    "Power saving", LookPreset.POWER_SAVING.matches(s), vm::setPowerSaving,
                    "Stops everything that moves by itself: a still seekbar and background, no visualizer and no glass blur. Off brings your look back",
                )
            }

            if (tab == 1) FoldCard("Mini player", "Buttons, progress, lyrics") {
                Text("The bar above the dock. Play and pause are always there; swiping it sideways still changes song.", style = T.small, color = c.muted)
                ToggleRow("Favourite button", s.look.miniLike, { v -> vm.updateSettings { it.copy(look = it.look.copy(miniLike = v)) } })
                ToggleRow("Next button", s.look.miniNext, { v -> vm.updateSettings { it.copy(look = it.look.copy(miniNext = v)) } })
                ToggleRow("Progress line", s.look.miniProgress, { v -> vm.updateSettings { it.copy(look = it.look.copy(miniProgress = v)) } }, "The thin line along the bottom edge")
                ToggleRow("Lyrics in the mini player", s.miniLyrics, { v -> vm.updateSettings { it.copy(miniLyrics = v) } }, "The current synced line replaces the artist name")
            }

            }

            if (pg == "lyrics") {
            val translateLanguages = listOf(
                "system" to "Phone language", "en" to "English", "hi" to "Hindi", "bn" to "Bengali",
                "ta" to "Tamil", "te" to "Telugu", "es" to "Spanish", "fr" to "French", "de" to "German",
                "pt" to "Portuguese", "ru" to "Russian", "ja" to "Japanese", "ko" to "Korean",
            )
            if (tab == 1) FoldCard("Online lyrics", if (s.fetchLyricsOnline) "On" else "Off", start = true) {
                ToggleRow(
                    "Fetch lyrics online", s.fetchLyricsOnline, { v -> vm.updateSettings { it.copy(fetchLyricsOnline = v) } },
                    if (s.offlineMode) "Offline mode is on: no lookups" else
                    "When a song has none, look it up once on the sources below. They see only its title, artist, album and length",
                    enabled = !s.offlineMode,
                )
                if (s.fetchLyricsOnline) {
                    if (s.onlineLyricsType == OnlineLyricsType.SYNCED) {
                        ToggleRow(
                            "Word-by-word lyrics", s.wordLyrics, { v -> vm.updateSettings { it.copy(wordLyrics = v) } },
                            "Prefer lyrics timed word by word: the line fills as each word is sung. Songs that only have line timing still work. Off: line timing only",
                        )
                    }
                    ToggleRow(
                        "Fetch on Wi-Fi only", s.fetchLyricsWifiOnly, { v -> vm.updateSettings { it.copy(fetchLyricsWifiOnly = v) } },
                        "No automatic lookups on mobile data or other metered networks. Lyrics already saved still show, and the download button always works",
                    )
                    MoreOptions("More options", "Timing, replacing, looking again") {
                    Text("Fetch", Modifier.settingAnchor("Fetch"), style = T.title, color = c.text)
                    Segmented(listOf("Time-synced", "Plain text"), s.onlineLyricsType.ordinal, { i ->
                        vm.updateSettings { it.copy(onlineLyricsType = OnlineLyricsType.entries[i]) }
                    })
                    Text(
                        if (s.onlineLyricsType == OnlineLyricsType.SYNCED)
                            "Synced lyrics when they exist, plain text otherwise. Also replaces plain lyrics from your files with synced ones."
                        else "Just the words, no timing. Your own lyrics always come first.",
                        style = T.small, color = c.muted,
                    )
                        if (s.wordLyrics && s.onlineLyricsType == OnlineLyricsType.SYNCED) ToggleRow(
                            "Replace line-synced lyrics from files", s.upgradeToWordLyrics, { v -> vm.updateSettings { it.copy(upgradeToWordLyrics = v) } },
                            "When a song's own lyrics are timed by line, look for a word-by-word version and use it if one exists. Your files are never changed",
                        )
                    ChoiceRow("Look again for missing lyrics", MissRetry.entries, s.lyricsMissRetry, { it.label }) { r ->
                        vm.updateSettings { it.copy(lyricsMissRetry = r) }
                    }
                    }
                }
                Pill("Clear downloaded lyrics", vm::clearOnlineLyrics, icon = Ic.Close)
            }

            if (tab == 1) FoldCard("Lyrics in your files", "Embedded and .lrc") {
                ToggleRow(
                    "Read embedded lyrics", s.readEmbeddedLyrics, { v -> vm.updateSettings { it.copy(readEmbeddedLyrics = v) } },
                    "Synced and plain lyrics inside MP3, FLAC and M4A files",
                )
                ToggleRow(
                    "Use .lrc files", s.readLrcFiles, { v -> vm.updateSettings { it.copy(readLrcFiles = v) } },
                    "Same name as the song, in the same folder",
                )
                Text("When a song has both, use", Modifier.settingAnchor("When a song has both, use"), style = T.title, color = c.text)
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
                Pill("Allow a folder", { pickFolder.launch(null) }, icon = Ic.Plus, accent = true)

            }

            if (tab == 1) FoldCard("Lyrics sources", s.lyricsProviders.joinToString(", ") { it.label }) {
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

            if (tab == 2) Card(Modifier) {
                SectionHeading("Translation")
                ToggleRow(
                    "Translate lyrics", s.translateLyrics, { v -> vm.updateSettings { it.copy(translateLyrics = v) } },
                    "Shows each line translated under the original. Sends the words to Google Translate; each song is translated once and kept in the app",
                )
                if (s.translateLyrics) {
                    val langCodes = translateLanguages.map { it.first }
                    ChoiceRow(
                        "Translate into", langCodes, s.translateTo.takeIf { it in langCodes } ?: langCodes.first(),
                        { code -> translateLanguages.first { it.first == code }.second },
                    ) { code -> vm.updateSettings { it.copy(translateTo = code) } }
                }
            }

            if (tab == 2) Card(Modifier) {
                SectionHeading("Romanization")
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

            if (tab == 0) LyricsPageCard(vm)

            }

            if (pg == "audio") {
            if (tab == 0) Card(Modifier) {
                SectionHeading("Audio quality")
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
                Text("Volume levelling (ReplayGain)", Modifier.settingAnchor("Volume levelling (ReplayGain)"), style = T.title, color = c.text)
                Segmented(listOf("Off", "Track", "Album"), s.replayGain.ordinal, { i ->
                    vm.updateSettings { it.copy(replayGain = ReplayGainMode.entries[i]) }
                })
            }

            if (tab == 1) Card(Modifier) {
                SectionHeading("Playback")
                ToggleRow(
                    "Resume where you left off", s.resumeQueue, { v -> vm.updateSettings { it.copy(resumeQueue = v) } },
                    "Opening the app brings back your last queue, song and position",
                )
                Text("Keep screen on", Modifier.settingAnchor("Keep screen on"), style = T.title, color = c.text)
                Segmented(KeepScreenOn.entries.map { it.label }, s.keepScreenOn.ordinal, { i ->
                    vm.updateSettings { it.copy(keepScreenOn = KeepScreenOn.entries[i]) }
                })
                Text(
                    when (s.keepScreenOn) {
                        KeepScreenOn.NEVER -> "The screen turns off as your phone usually does"
                        KeepScreenOn.LYRICS -> "Stays on while the lyrics page is open, so you can read along"
                        KeepScreenOn.ALWAYS -> "Stays on while music plays and Kairos is open, and on the lyrics page"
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

            if (tab == 2) Card(Modifier) {
                SectionHeading("Transitions and devices")
                val bitPerfect = s.outputMode == OutputMode.BIT_PERFECT
                val fadeChoices = listOf(0, 2, 4, 6, 8)
                ChoiceRow(
                    "Fade between songs", fadeChoices, fadeChoices.firstOrNull { it >= s.songFadeSeconds } ?: fadeChoices.last(),
                    { if (it == 0) "Off" else "$it s" },
                ) { sec -> vm.updateSettings { it.copy(songFadeSeconds = sec) } }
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



            }

            if (pg == "library") {
            if (tab == 0) Card(Modifier) {
                SectionHeading("Library")
                Text(
                    "${java.text.NumberFormat.getIntegerInstance().format(songs.size)} songs, ${playlists.size} playlists, ${favs.size} favourites",
                    style = T.title, color = c.text,
                )
                Text(
                    "${folders.count { it.key !in s.excludedFolders }} of ${folders.size} music folders included",
                    style = T.small, color = c.muted,
                )
                ToggleRow(
                    "Ignore \"The\" and \"A\" when sorting", s.ignoreArticles, { v -> vm.updateSettings { it.copy(ignoreArticles = v) } },
                    "The Weeknd sorts under W",
                )
                MinSongLength(vm, s.minSongSeconds, "Leave out ringtones and voice notes shorter than this (scan again to apply)")
                Text("Album and genre columns", Modifier.settingAnchor("Album and genre columns"), style = T.title, color = c.text)
                Segmented(
                    (Look.MIN_LIBRARY_COLUMNS..com.skarif.kairos.data.Look.MAX_LIBRARY_COLUMNS).map { it.toString() },
                    s.look.libraryColumns - Look.MIN_LIBRARY_COLUMNS,
                    { i -> vm.updateSettings { it.copy(look = it.look.copy(libraryColumns = i + Look.MIN_LIBRARY_COLUMNS)) } },
                )
                ActionRow {
                    Pill(if (scan == ScanState.Scanning) "Scanning…" else "Scan again", vm::scanNow, icon = Ic.Refresh)
                    Pill("Music folders", onFolders, icon = Ic.Folder)
                }
            }

            if (tab == 1) Card(Modifier) {
                SectionHeading("Hidden songs and your taste")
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

            if (tab == 2) Card(Modifier) {
                SectionHeading("Library tiles")
                Text("Choose which shortcuts sit at the top of Library. Downloads and Recently played only show once they have songs.", style = T.small, color = c.muted)
                // Liked artists and albums are the Online side of the Artists and Albums pages now, not tiles.
                LibraryCard.entries.filter { it != LibraryCard.LIKED_ARTISTS && it != LibraryCard.LIKED_ALBUMS }.forEach { card ->
                    ToggleRow(
                        card.label, LibraryCards.isShown(s.hiddenLibraryCards, card),
                        { on -> vm.updateSettings { it.copy(hiddenLibraryCards = LibraryCards.withShown(it.hiddenLibraryCards, card, on)) } },
                        card.blurb,
                    )
                }
            }

            }

            if (pg == "online") {
            if (tab == 0) Card(Modifier) {
                ToggleRow(
                    "Offline mode", s.offlineMode, { v -> vm.setOfflineMode(v) },
                    if (s.offlineMode) "On: only the music on this phone and your downloads. No streaming, no online search, no lyrics or update lookups."
                    else "Off: streaming and online search are available alongside the music on this phone.",
                )
            }
            if (tab == 0) vm.onlineName?.let { source -> Gate(!s.offlineMode, "Offline mode is on: nothing streams.") { StreamingCard(vm, source) } }
            if (tab == 1) vm.onlineName?.let { DownloadsCard(vm); LinksCard() }
            if (tab == 2) FoldCard("Hide from online results", "Explicit, videos, podcasts", start = true) {
                Gate(!s.offlineMode, "Offline mode is on: there are no online results.") {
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
            }
            if (tab == 2) FoldCard("Default content country", ContentCountries.name(s.contentCountry)) {
                Text("Decides which charts, trends and availability YouTube Music shows. Search results from before the change are dropped.", style = T.small, color = c.muted)
                val codes = (listOf("") + ContentCountries.common).let { l -> if (s.contentCountry in l) l else l + s.contentCountry }
                ChoiceRow("Country", codes, s.contentCountry, { ContentCountries.name(it) }) { code -> vm.updateSettings { it.copy(contentCountry = code) } }
            }
            }

            if (pg == "backup") {
            BackupPage(vm) { confirmClear = true }

            }

            if (pg == "about") {
                AboutPage(vm, tab, onReplayOnboarding) { ScrobbleCard(vm) }
                if (tab == 1) PerformanceCard()

            }
            }
            }
    }
    }
}

/** A picked folder (a SAF tree Uri) as a short path: "/Music/Backups". */
internal fun readableTree(uri: String): String = runCatching {
    "/" + DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':')
}.getOrDefault(uri)

@Composable
fun FoldersScreen(vm: MainViewModel, onBack: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val scan by vm.scan.collectAsStateWithLifecycle()
    // A short wait, so dragging the length slider asks the phone once, not at every step.
    LaunchedEffect(s.minSongSeconds) { delay(250); vm.loadFolders() }
    val included = folders.filter { it.key !in s.excludedFolders }
    val total = included.sumOf { it.count }
    fun files(n: Int) = "$n " + if (n == 1) "file" else "files"

    PageColumn("Music folders") {
            Header("Music folders", onBack) {
                DoodleTitle(mixedHeadline("Choose " to false, "where" to true, " to look for " to false, "music" to true))
            }
            if (folders.isEmpty()) {
                EmptyState(Ic.Folder, "No music folders found", "No audio files on this phone yet. Add some music, then scan again.", inset = 0.dp)
            } else {
                // How much is switched on, with quick all/none for phones with many folders.
                Text("${included.size} of ${folders.size} folders · ${files(total)}", style = T.body, color = c.muted)
                if (folders.size > 3) ActionRow {
                    Pill("Select all", { vm.updateSettings { st -> st.copy(excludedFolders = st.excludedFolders - folders.map { it.key }.toSet()) } }, selected = included.size == folders.size)
                    Pill("None", { vm.updateSettings { st -> st.copy(excludedFolders = st.excludedFolders + folders.map { it.key }) } }, selected = included.isEmpty())
                }
                Card {
                    folders.forEach { f ->
                        ToggleRow(f.label, f.key !in s.excludedFolders, { include ->
                            vm.updateSettings { st ->
                                st.copy(excludedFolders = if (include) st.excludedFolders - f.key else st.excludedFolders + f.key)
                            }
                        }, files(f.count))
                    }
                }
            }
            // A folder Android hasn't indexed yet (copied over USB, made by a file manager): pick it here.
            val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
                if (uri != null) vm.addFolder(uri)
            }
            Pill("Add a folder", { pickFolder.launch(null) }, icon = Ic.Plus, modifier = Modifier.fillMaxWidth())
            Text("Pick any folder with music: it's switched on, Android is asked to index its songs, and the library scans.", style = T.small, color = c.muted)
            Pill(
                if (scan == ScanState.Scanning) "Scanning…" else if (total == 0) "Nothing to scan" else "Scan ${files(total)}",
                { if (total == 0) vm.notify("Switch on a folder with music first") else vm.scanNow() },
                accent = total > 0, big = true, modifier = Modifier.fillMaxWidth(),
            )
            Text("Changes apply when you scan.", style = T.small, color = c.muted)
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
    var token by remember { mutableStateOf("") }
    val connected = s.listenBrainzToken.isNotBlank()
    Card(Modifier) {
        SectionHeading("Scrobbling (ListenBrainz)")
        Text(
            "Adds the songs you listen to to your ListenBrainz history. It sends the artist, title, album, start time and length, and nothing else. Off until you connect.",
            style = T.small, color = c.muted,
        )
        if (!connected) {
            Box(
                // The card is already c.card: the field needs its own shade to be seen.
                Modifier.fillMaxWidth().height(52.dp).clip(Shapes.item).background(c.text.copy(alpha = 0.06f)).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (token.isEmpty()) Text("Paste your user token", style = T.bodyLarge, color = c.muted)
                BasicTextField(
                    token, { token = it.trim() }, Modifier.fillMaxWidth().semantics { contentDescription = "ListenBrainz token" }, singleLine = true,
                    textStyle = T.bodyLarge.copy(color = c.text),
                    cursorBrush = SolidColor(c.accent),
                    visualTransformation = PasswordVisualTransformation(),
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
        SectionHeading("Streaming")
        Text("$source songs play as audio; videos are shown on the player's Video switch.", style = T.small, color = c.muted)
        Segmented(listOf("Auto") + StreamQuality.entries.map { it.label }, if (s.autoStreamQuality) 0 else s.streamQuality.ordinal + 1, { i ->
            vm.updateSettings { if (i == 0) it.copy(autoStreamQuality = true) else it.copy(autoStreamQuality = false, streamQuality = StreamQuality.entries[i - 1]) }
        })
        Text(
            if (s.autoStreamQuality) "Auto: each song picks High, Normal or Data saver from how fast your connection is right now, so it climbs back up as soon as the network gets better. Downloads use High."
            else "About ${s.streamQuality.kbps} kbps, roughly ${"%.1f".format(s.streamQuality.kbps * 60 / 8 / 1000.0)} MB a minute. Applies from the next song.",
            style = T.small, color = c.muted,
        )
        Text("Video quality", Modifier.settingAnchor("Video quality"), style = T.title, color = c.text)
        Segmented(VideoQuality.entries.map { it.label }, s.videoQuality.ordinal, { i ->
            vm.updateSettings { it.copy(videoQuality = VideoQuality.entries[i]) }
        })
        Text(
            if (s.videoQuality == VideoQuality.AUTO) "Auto: about 720p, the smallest picture on data saver. Applies from the next video."
            else "Up to ${s.videoQuality.label} when the video has it; data saver on mobile data still caps at 360p. Higher means much more data. Applies from the next video.",
            style = T.small, color = c.muted,
        )
        ToggleRow("Lyrics as subtitles on videos", s.videoSubtitles, { v -> vm.updateSettings { it.copy(videoSubtitles = v) } }, "Synced lyrics, when the song has them")
        ToggleRow("Hide buttons over videos", s.videoAutoHide, { v -> vm.updateSettings { it.copy(videoAutoHide = v) } }, "They fade after a few seconds; tap the video to see them")
        ToggleRow(
            "Data saver on mobile data", s.dataSaverOnMobile, { v -> vm.updateSettings { it.copy(dataSaverOnMobile = v) } },
            "Uses ${com.skarif.kairos.data.StreamQuality.LOW.label} quality when you're not on Wi-Fi",
        )
        Text("Online check", Modifier.settingAnchor("Online check"), style = T.title, color = c.text)
        Text("Tries search, radio and playback once, to see what works on your network.", style = T.small, color = c.muted)
        when (val st = checks) {
            Loadable.Loading -> Text("Checking...", style = T.small, color = c.muted)
            is Loadable.Failed -> Text(st.message, style = T.small, color = c.muted)
            is Loadable.Ready -> st.value.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (r.ok) "✓" else "✕", style = T.title, color = if (r.ok) c.text else c.accent)
                    Column {
                        Text(r.name, style = T.body, color = c.text)
                        Text(r.detail, style = T.small, color = c.muted, maxLines = 6, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            null -> {}
        }
        Pill(if (checks == null) "Run check" else "Run again", { vm.onlineUi.runChecks() }, icon = Ic.Refresh)
    }
}

/** The tabs of the settings pages that hold more than fits a screen or two. */
private val PAGE_TABS = mapOf(
    "backgrounds" to listOf("App and player", "Lyrics"),
    "moods" to listOf("Moods", "Zen"),
    "appearance" to listOf("Colour", "Text and shapes"),
    "player" to listOf("Seekbar", "Buttons", "Effects"),
    "lyrics" to listOf("Look", "Sources", "Language"),
    "audio" to listOf("Sound", "Playback", "Devices"),
    "library" to listOf("Songs", "Hidden", "Tiles"),
    "online" to listOf("Streaming", "Downloads", "Filters"),
    "about" to listOf("Kairos", "Help", "Credits"),
)

/** What to send when something lags. */
@Composable
private fun PerformanceCard() {
    val c = P.colors
    val ctx = LocalContext.current
    Card(Modifier) {
        // On-device frame timing: what to send when something lags.
        SectionHeading("Performance log")
        var summary by remember { mutableStateOf(PerfLog.summary()) }
        LaunchedEffect(Unit) {
            while (true) { summary = PerfLog.summary(); delay(1000) }
        }
        Text(summary, style = T.title, color = c.text)
        Text(
            "Every frame that took too long since the app started, with what was happening at that moment. " +
                "If something lags, do it a few times, then share this. It stays on your phone until you share it.",
            style = T.small, color = c.muted,
        )
        ActionRow {
            Pill("Share log", {
                val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
                val text = PerfLog.report(version, "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}")
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                runCatching { ctx.startActivity(Intent.createChooser(send, "Share performance log")) }
            }, icon = Ic.Up, accent = true)
            Pill("Reset", { PerfLog.clear(); summary = PerfLog.summary() }, icon = Ic.Refresh)
        }
    }
}

/** Opening music links from other apps in Kairos. Android 12+ asks the user to allow each site for an app that doesn't own it. */
@Composable
private fun LinksCard() {
    val c = P.colors
    val ctx = LocalContext.current
    Card(Modifier) {
        SectionHeading("Open links in Kairos")
        Text(
            "Share a song, album or playlist from YouTube, Spotify, Apple Music or Deezer and pick Kairos. Songs play at once; playlists from other apps are imported.",
            style = T.small, color = c.muted,
        )
        if (Build.VERSION.SDK_INT >= 31) {
            Text("To open them with a plain tap too: Open settings, then Add link, and tick the sites you want.", style = T.small, color = c.muted)
            Pill("Open settings", {
                runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }
            }, icon = Ic.Settings)
        }
    }
}

/** What Download saves and how: on Settings > Online and on the Downloads page. */
@Composable
internal fun ColumnScope.DownloadOptions(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    ChoiceRow(
        "What to save", DownloadMode.entries, s.downloadMode,
        { when (it) { DownloadMode.AUDIO_ONLY -> "Audio only"; DownloadMode.AUDIO_VIDEO -> "Audio + video"; DownloadMode.SAVE_TO_PHONE -> "Save to phone"; DownloadMode.SAVE_VIDEO_TO_PHONE -> "Save video to phone" } },
    ) { m -> vm.updateSettings { it.copy(downloadMode = m) } }
    ToggleRow(
        "Always save it this way", s.rememberDownloadChoice,
        { enabled -> vm.updateSettings { current -> current.copy(rememberDownloadChoice = enabled) } },
        subtitle = if (s.rememberDownloadChoice) "New Download taps use ${when (s.downloadMode) { DownloadMode.AUDIO_ONLY -> "audio only"; DownloadMode.AUDIO_VIDEO -> "audio + video"; DownloadMode.SAVE_TO_PHONE -> "Save to phone"; DownloadMode.SAVE_VIDEO_TO_PHONE -> "Save video to phone" }} automatically. Change it here any time."
            else "Off: Kairos asks what to save every time you tap Download.",
    )
    Text(
        when (s.downloadMode) {
            DownloadMode.AUDIO_ONLY -> "Audio is kept inside Kairos for offline playback."
            DownloadMode.AUDIO_VIDEO -> "Audio and the matched music video are kept inside Kairos for offline playback. Video downloads use additional storage."
            DownloadMode.SAVE_TO_PHONE -> "Saves an M4A file with title, artist, cover and lyrics in Music/${com.skarif.kairos.data.PhoneSaver.FOLDER}. Other apps can play it."
            DownloadMode.SAVE_VIDEO_TO_PHONE -> "Saves the music video as an MP4 file in Movies/${com.skarif.kairos.data.PhoneSaver.FOLDER}. Gallery and video apps can play it."
        },
        style = T.small, color = c.muted,
    )

    ToggleRow(
        "Download on Wi-Fi only", s.downloadWifiOnly, { v -> vm.updateSettings { it.copy(downloadWifiOnly = v) } },
        subtitle = "On mobile data, downloads wait in the queue until you're back on Wi-Fi.",
    )

    Text("Download quality", Modifier.settingAnchor("Download quality"), style = T.title, color = c.text)
    Segmented(StreamQuality.entries.map { it.label }, s.downloadQuality.ordinal, { i ->
        vm.updateSettings { it.copy(downloadQuality = StreamQuality.entries[i]) }
    })
    Text(
        "Separate from streaming, so Auto or Data saver while streaming never makes a download worse. " +
            "A song already played in full is saved at the quality it played at, without fetching it again. " +
            "Save to phone always takes the best M4A.",
        style = T.small, color = c.muted,
    )

    Text("Download video quality", style = T.title, color = c.text, modifier = Modifier.settingAnchor("Download video quality"))
    Segmented(VideoQuality.entries.map { it.label }, s.downloadVideoQuality.ordinal, { i ->
        vm.updateSettings { it.copy(downloadVideoQuality = VideoQuality.entries[i]) }
    })
    Text(
        (if (s.downloadVideoQuality == VideoQuality.AUTO) "Auto: up to 720p inside Kairos (the smallest picture when download quality is ${StreamQuality.LOW.label}), up to 1080p for videos saved to the phone. "
            else "Up to ${s.downloadVideoQuality.label} when the video has it. ") +
            "Higher takes more storage. Videos you already downloaded stay as they are: remove and download one again to change it.",
        style = T.small, color = c.muted,
    )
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
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.onlineUi.refreshCacheSize() }
    Card(Modifier) {
        SectionHeading("Downloads & storage")

        DownloadOptions(vm)

        Text("Downloaded inside Kairos", Modifier.settingAnchor("Downloaded inside Kairos"), style = T.title, color = c.text)
        Text(
            if (dlCount == 0) (if (dlBytes > 0) "Unfinished downloads: ${dlBytes / 1_048_576} MB." else "Nothing downloaded yet.")
            else "$dlCount songs, ${dlBytes / 1_048_576} MB. Kept until you remove them.",
            style = T.small, color = c.muted,
        )
        if (dlCount > 0 || dlBytes > 0) Pill("Remove all downloads", { confirmRemove = true }, icon = Ic.Trash)
        if (onPhone > 0) Text("Saved to the phone: $onPhone songs in Music/${com.skarif.kairos.data.PhoneSaver.FOLDER}.", style = T.small, color = c.muted)

        val cacheLimitLabel = if (s.streamCacheMb < 1024) "${s.streamCacheMb} MB" else String.format("%.1f GB", s.streamCacheMb / 1024f).replace(".0 GB", " GB")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Streaming cache limit", Modifier.settingAnchor("Streaming cache limit"), style = T.title, color = c.text)
            Text(cacheLimitLabel, style = T.num, color = c.accent)
        }
        KairosSlider(
            value = s.streamCacheMb.toFloat().coerceIn(256f, 10240f),
            onValueChange = { v ->
                val snapped = (round(v / 256f).toInt() * 256).coerceIn(256, 10240)
                vm.updateSettings { it.copy(streamCacheMb = snapped) }
            },
            valueRange = 256f..10240f,
            steps = (10240 - 256) / 256 - 1,
            colors = SliderDefaults.colors(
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

/** Zen's own choices, and the way in. */
@Composable
private fun ZenCard(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    Card(Modifier) {
        SectionHeading("Zen")
        Text("The music rests, and a place fills the screen with its sounds. Choose where it opens; the sounds, their volume and a timer are inside.", style = T.small, color = c.muted)
        Pill("Open Zen", { vm.zen.open() }, icon = Ic.Zen, accent = true)
        val gif = s.look.zenGif && com.skarif.kairos.ui.scenes.OwnGifs.has(com.skarif.kairos.data.SceneId.OWN_ZEN)
        com.skarif.kairos.ui.scenes.MoodPicker(s.zenMood.takeIf { !gif }, { m ->
            com.skarif.kairos.ui.scenes.GifTile(com.skarif.kairos.data.SceneId.OWN_ZEN, gif, m, shape = 0.72f) { vm.updateSettings { it.copy(look = it.look.copy(zenGif = true)) } }
        }) { name -> vm.updateSettings { it.copy(zenMood = name, zenMix = com.skarif.kairos.playback.MOODS.getValue(name), look = it.look.copy(zenGif = false)) } }
    }
}

/** What is behind every page. Also in the control panel. */
@Composable
internal fun BackgroundCard(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.setBackgroundImage(uri)
    }
    // One choice, behind every page: Solid is the old "Album background off".
    val shownMode = if (s.blurBackground) s.look.background else BackgroundMode.SOLID
    Card(Modifier) {
        SectionHeading("Background")
        run {
            val hasPicture = remember(s.look.bgImageVersion) {
                File(ctx.filesDir, BACKGROUND_IMAGE_FILE).exists()
            }
            Row(Modifier.settingAnchor("Style").fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The two most used come first, so the chosen one is mostly in view.
                BackgroundMode.entries.sortedBy { it != BackgroundMode.BLUR && it != BackgroundMode.SCENE }.forEach { m ->
                    com.skarif.kairos.ui.scenes.BackgroundTile(m, m == shownMode, Modifier.width(84.dp)) {
                        // Image with no picture yet goes straight to the picker.
                        if (m == BackgroundMode.IMAGE && !hasPicture) pickBackground.launch("image/*")
                        else vm.updateSettings { it.copy(blurBackground = m != BackgroundMode.SOLID, look = it.look.copy(background = m)) }
                    }
                }
            }
            Text(
                when (shownMode) {
                    BackgroundMode.BLUR -> "The cover, softly blurred. Still, so it costs no battery."
                    BackgroundMode.GRADIENT -> "The cover's colours as a still wash. Costs no battery."
                    BackgroundMode.ARTWORK -> "The cover itself, still. Costs no battery."
                    BackgroundMode.IMAGE -> "Your own picture. A copy stays in the app and goes into backups."
                    BackgroundMode.SOLID -> "The plain theme colour. The lightest on the battery."
                    BackgroundMode.AURORA -> "Two glowing lights in the cover's colours. Moves, so it uses some battery."
                    BackgroundMode.SCENE -> "They all move, in the colours of the cover or in their own. They use some battery, and rest in battery saver."
                },
                style = T.small, color = c.muted,
            )
            val lk = s.look
            if (shownMode == BackgroundMode.BLUR) {
                ChoiceRow("Effect", com.skarif.kairos.data.BlurEffect.entries, lk.blurEffect, { it.label }) { e -> vm.updateSettings { it.copy(look = it.look.copy(blurEffect = e)) } }
                LookSlider("Amount", "${(lk.bgBlur * 100).toInt()}%", lk.bgBlur, 0f..1f) { v -> vm.updateSettings { it.copy(look = it.look.copy(bgBlur = v)) } }
            }
            if (shownMode == BackgroundMode.IMAGE) {
                ActionRow {
                    Pill("Change picture", { pickBackground.launch("image/*") }, icon = Ic.Plus)
                    Pill("Remove picture", vm::removeBackgroundImage, icon = Ic.Close)
                }
            }
            if (shownMode == BackgroundMode.SCENE) {
                com.skarif.kairos.ui.scenes.ScenePicker(
                    com.skarif.kairos.data.SceneKind.BEHIND_APP, lk.wallpaper, com.skarif.kairos.data.SceneId.OWN_APP, Modifier.settingAnchor("Wallpaper"),
                    bySong = com.skarif.kairos.ui.scenes.wallpaperOf(vm.currentSong.collectAsStateWithLifecycle().value?.id ?: 0L), day = !P.nightPage, own = !lk.wallAlbum,
                ) { id -> vm.updateSettings { it.copy(look = it.look.copy(wallpaper = id)) } }
                if (lk.wallpaper != com.skarif.kairos.data.SceneId.OWN_APP) ToggleRow(
                    "Album colours", lk.wallAlbum, { v -> vm.updateSettings { it.copy(look = it.look.copy(wallAlbum = v)) } },
                    "Dyed in the colours of the cover. Off, each has its own",
                )
                BlurSlider("Background blur", lk.wallBlur) { v -> vm.updateSettings { it.copy(look = it.look.copy(wallBlur = v)) } }
            }
        }
        MoreOptions("Fine-tune", "Glow, veil and colour") {
            Gate(shownMode != BackgroundMode.SOLID, "Solid has no cover colour to glow.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Background glow", Modifier.settingAnchor("Background glow"), style = T.title, color = c.text)
                Text("${(s.backgroundGlow * 100).toInt()}%", style = T.num, color = c.accent)
            }
            KairosSlider(
                value = s.backgroundGlow,
                onValueChange = { v -> vm.updateSettings { it.copy(backgroundGlow = v) } },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.muted.copy(alpha = 0.25f),
                ),
            )
            Text("More glow lets the cover's colour show through; less keeps text on a darker, calmer background.", style = T.small, color = c.muted)
            if (shownMode == BackgroundMode.BLUR) ToggleRow(
                "Reactive glow", s.look.reactiveGlow, { v -> vm.updateSettings { it.copy(look = it.look.copy(reactiveGlow = v)) } },
                "Pulses softly with the bass while music plays",
            )
            val lk = s.look
            LookSlider("Veil", "${(lk.bgVeil * 100).toInt()}%", lk.bgVeil, 0f..Look.MAX_BG_VEIL) { v ->
                vm.updateSettings { it.copy(look = it.look.copy(bgVeil = v)) }
            }
            Text("The theme's wash over the background. Lower shows more of the cover; higher keeps text calm over bright covers.", style = T.small, color = c.muted)
            LookSlider("Colour", "${(lk.bgColor * 100).toInt()}%", lk.bgColor, 0f..Look.MAX_BG_COLOR) { v ->
                vm.updateSettings { it.copy(look = it.look.copy(bgColor = v)) }
            }
            Text("How vivid the background's colours are: 0% is grey, 200% twice as strong.", style = T.small, color = c.muted)
            Pill("Reset background", {
                vm.updateSettings {
                    it.copy(backgroundGlow = DEFAULT_BACKGROUND_GLOW, look = it.look.copy(bgVeil = 1f, bgBlur = Look.DEFAULT_BG_BLUR, wallBlur = Look.DEFAULT_SCENE_BLUR, bgColor = 1f, blurEffect = Look().blurEffect))
                }
            }, icon = Ic.Refresh)
            }
        }
    }
}

/** How the words look. Also in the control panel. */
@Composable
internal fun LyricsPageCard(vm: MainViewModel) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    Card(Modifier) {
        SectionHeading("Lyrics page")
        // A live sample: it follows the three controls below the moment they move.
        val lk = s.look
        Column(Modifier.fillMaxWidth().clip(Shapes.art).background(c.tint).padding(14.dp)) {
            val sample = T.h1.copy(
                fontSize = 22.sp * lk.lyricsScale, lineHeight = 26.sp * lk.lyricsScale,
                textAlign = lk.lyricsAlign.text(),
            )
            Text("The line being sung", Modifier.fillMaxWidth(), style = sample, color = c.text)
            Text("and the one after it", Modifier.fillMaxWidth().padding(top = 8.dp * lk.lyricsSpacing), style = sample, color = c.muted)
        }
        LookSlider("Text size", "${(lk.lyricsScale * 100).toInt()}%", lk.lyricsScale,
            Look.MIN_LYRICS_SCALE..com.skarif.kairos.data.Look.MAX_LYRICS_SCALE) { v ->
            vm.updateSettings { it.copy(look = it.look.copy(lyricsScale = v)) }
        }
        LookSlider("Line spacing", "${(lk.lyricsSpacing * 100).toInt()}%", lk.lyricsSpacing,
            Look.MIN_LYRICS_SPACING..com.skarif.kairos.data.Look.MAX_LYRICS_SPACING) { v ->
            vm.updateSettings { it.copy(look = it.look.copy(lyricsSpacing = v)) }
        }
        Text("Alignment", Modifier.settingAnchor("Alignment"), style = T.title, color = c.text)
        Segmented(LyricsAlign.entries.map { it.label }, lk.lyricsAlign.ordinal, { i ->
            vm.updateSettings { it.copy(look = it.look.copy(lyricsAlign = LyricsAlign.entries[i])) }
        })
        Pill("Reset", { vm.updateSettings { it.copy(look = it.look.copy(lyricsScale = 1f, lyricsSpacing = 1f, lyricsAlign = Look().lyricsAlign)) } }, icon = Ic.Refresh)
        MoreOptions("Motion and focus", "Blur, animations, auto-scroll, kinetic type") {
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
        ToggleRow(
            "Kinetic type", lk.lyricsKinetic, { v -> vm.updateSettings { it.copy(look = it.look.copy(lyricsKinetic = v)) } },
            "Synced lyrics as a lyric video: the line being sung set big, word by word on the beat. Also under the lyrics mode button",
        )
        if (lk.lyricsKinetic) {
            Text("Kinetic style", Modifier.settingAnchor("Kinetic style"), style = T.title, color = c.text)
            KineticStylePicker(lk.kineticStyle, { k -> vm.updateSettings { it.copy(look = it.look.copy(kineticStyle = k)) } })
            Text(lk.kineticStyle.description, style = T.small, color = c.text.copy(alpha = 0.7f))
        }
        }
    }
}

/** What the words lie on: the app's background, or a scene. Also in the control panel, and under the button on the lyrics page. */
@Composable
internal fun LyricsBackgroundCard(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val lk = s.look
    Card(Modifier) {
        SectionHeading("Lyrics background")
        com.skarif.kairos.ui.scenes.ScenePicker(
            com.skarif.kairos.data.SceneKind.WITH_MUSIC, lk.scene, com.skarif.kairos.data.SceneId.OWN_LYRICS,
            bySong = com.skarif.kairos.ui.scenes.sceneOf(vm.currentSong.collectAsStateWithLifecycle().value?.id ?: 0L),
            same = !lk.lyricsScene, onSame = { vm.updateSettings { it.copy(look = it.look.copy(lyricsScene = false)) } },
        ) { id -> vm.updateSettings { it.copy(look = it.look.copy(lyricsScene = true, scene = id)) } }
        if (lk.lyricsScene) BlurSlider("Lyrics blur", lk.sceneBlur) { v -> vm.updateSettings { it.copy(look = it.look.copy(sceneBlur = v)) } }
        else Text("Scenes move with the music, and use more battery than the album does.", style = T.small, color = P.colors.muted)
    }
}

/**
 * The one place the app calls Material's Slider. Its plain overload is marked deprecated (the replacement wants a
 * SliderState and extra thumb/track slots we don't use), which printed one build warning per call. Wrapping it
 * here keeps the suppression in a single spot and the call sites short.
 */
@Suppress("DEPRECATION")
@Composable
internal fun KairosSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    colors: SliderColors = SliderDefaults.colors(thumbColor = P.colors.accent, activeTrackColor = P.colors.accent),
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
) {
    val now by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    Slider(
        value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps, colors = colors,
        onValueChangeFinished = onValueChangeFinished,
        // Moved only by a sideways drag, from anywhere on it and by as much as the finger moves: Material's own
        // touch made it jump to wherever a finger landed, also one that was only scrolling the page.
        modifier = modifier
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.changedToDown()) it.consume() } } }
            .pointerInput(valueRange, steps) {
                val span = valueRange.endInclusive - valueRange.start
                var raw = 0f
                detectSidewaysFirst(
                    onStart = { raw = now },
                    onDrag = { dx ->
                        raw = (raw + dx / size.width * span).coerceIn(valueRange)
                        change(if (steps == 0) raw else valueRange.start + Math.round((raw - valueRange.start) / span * (steps + 1)) * span / (steps + 1))
                    },
                    onEnd = { finished?.invoke() }, onCancel = { finished?.invoke() },
                )
            },
    )
}

/** A finger on a slider: [at] is where it is, or null. What it changes is told about ten times a second (see [LookSlider]). */
internal class SliderDrag(private val change: (Float) -> Unit) {
    var at by mutableStateOf<Float?>(null)
    var letGo by mutableIntStateOf(0)
        private set
    fun end() { at?.let(change); letGo++ }
}

@Composable
internal fun rememberDrag(onChange: (Float) -> Unit): SliderDrag {
    val change by rememberUpdatedState(onChange)
    val drag = remember { SliderDrag { change(it) } }
    val held = drag.at != null
    LaunchedEffect(held) {
        var sent: Float? = null
        while (held) {
            kotlinx.coroutines.delay(100)
            val d = drag.at
            if (d != null && d != sent) { sent = d; change(d) }
        }
    }
    // After letting go, keep showing the finger's value until the setting has had time to arrive.
    LaunchedEffect(drag.letGo) { if (drag.letGo > 0) { kotlinx.coroutines.delay(300); drag.at = null } }
    return drag
}

/** How soft a picture behind words is, in steps of 5%. */
@Composable
internal fun BlurSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    fun step(v: Float) = Math.round(v * 20) / 20f
    fun text(v: Float) = if (step(v) == 0f) "Sharp" else "${Math.round(v * 20) * 5}%"
    LookSlider(label, text(value), value, 0f..1f, format = ::text) { onChange(step(it)) }
}

/**
 * A label with its value on the right and a slider under it, in the accent colour (Lyrics page, and the like).
 *
 * While a finger is on it the slider follows the finger by itself, and [onChange] is called about ten times
 * a second and once on letting go: each change rebuilds every screen that reads the settings, which at
 * the 60 a second a drag makes was what made sliders lag. [format] shows the value under the finger.
 */
@Composable
internal fun LookSlider(
    label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0,
    format: ((Float) -> String)? = null, onChange: (Float) -> Unit,
) {
    val c = P.colors
    val drag = rememberDrag(onChange)
    val shown = drag.at ?: value
    Row(Modifier.settingAnchor(label).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.title, color = c.text)
        Text(drag.at?.let { format?.invoke(it) } ?: valueText, style = T.num, color = c.accent)
    }
    KairosSlider(
        value = shown, onValueChange = { drag.at = it }, valueRange = range, steps = steps,
        onValueChangeFinished = drag::end,
        colors = SliderDefaults.colors(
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
    val max = MAX_MIN_SONG_SECONDS
    LookSlider("Minimum song length", songLengthText(seconds), seconds.toFloat(), 0f..max.toFloat(), steps = max / 5 - 1) { v ->
        vm.updateSettings { it.copy(minSongSeconds = Math.round(v / 5f) * 5) }
    }
    Text(hint, style = T.small, color = P.colors.muted)
}


/**
 * A settings row's icon, in each template's own way: Kairos' tinted circle, Lime's flat
 * charcoal disc, Midnight's bare thin icon, Lavender's white tile on a soft shadow.
 */
@Composable
internal fun IconBadge(icon: ImageVector) {
    val c = P.colors
    val st = P.style
    when (st.template) {
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.text.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
        }
        com.skarif.kairos.data.AppTemplate.LIME -> Box(
            Modifier.size(40.dp).clip(CircleShape).background(c.chip),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = c.text, modifier = Modifier.size(20.dp)) }
        // Mono: a thin grey icon on a light grey square.
        com.skarif.kairos.data.AppTemplate.MONO -> Box(Modifier.size(40.dp).clip(Shapes.small).background(c.chip), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.text, modifier = Modifier.size(20.dp))
        }
        // Stage: a clear glass circle with a thin rim, white icon.
        com.skarif.kairos.data.AppTemplate.STAGE -> Box(
            Modifier.size(40.dp).clip(CircleShape).background(c.chip).border(1.dp, c.hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = c.text, modifier = Modifier.size(20.dp)) }
        com.skarif.kairos.data.AppTemplate.KAIROS -> Box(Modifier.size(40.dp).clip(CircleShape).background(com.skarif.kairos.ui.components.wellFill(c.tint)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
        }
    }
}
