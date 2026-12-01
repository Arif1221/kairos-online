package com.skarif.kairos.ui.screens

import com.skarif.kairos.ui.components.Segmented
import androidx.compose.runtime.LaunchedEffect
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.Backup
import com.skarif.kairos.ui.components.Hints
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.UpdateState
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.KairosDialog
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.SmoothProgressBar
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import java.text.DateFormat
import java.util.Date

private const val DAY_MS = 86_400_000L

/** "3 days ago", "yesterday", or a date for anything older than a week. */
private fun ago(ms: Long): String =
    DateUtils.getRelativeTimeSpanString(ms, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()

private fun dateTime(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

/** A round icon badge, tinted by how things stand. */
@Composable
private fun StatusBadge(icon: ImageVector, tint: Color, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}

/** A plain row inside a card: label left, value right. */
@Composable
private fun FactRow(label: String, value: String) {
    val c = P.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = T.small, color = c.muted)
        Text(value, style = T.smallStrong, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- Backup and data

/**
 * Backup and data, top to bottom: how safe your data is right now (one status card with the
 * two main actions), automatic backup, then the tools that change or delete things.
 */
@Composable
fun BackupPage(vm: MainViewModel, onConfirmClear: () -> Unit) {
    val c = P.colors
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val last by vm.lastBackup.collectAsStateWithLifecycle()
    val busy by vm.backupBusy.collectAsStateWithLifecycle()
    val autoFolder by vm.autoBackupFolder.collectAsStateWithLifecycle()
    val autoLast by vm.autoBackupLast.collectAsStateWithLifecycle()
    val autoError by vm.autoBackupError.collectAsStateWithLifecycle()
    val every by vm.autoBackupEvery.collectAsStateWithLifecycle()
    val keep by vm.autoBackupKeep.collectAsStateWithLifecycle()
    val inFolder by vm.folderBackups.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(autoFolder) { vm.refreshFolderBackups() }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.backupTo(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.restoreFrom(uri)
    }
    val pickAutoFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.setAutoBackupFolder(uri)
    }
    RestoreDialogs(vm)

    // ---- Where you stand
    val age = if (last > 0) System.currentTimeMillis() - last else Long.MAX_VALUE
    val hasData = favs.isNotEmpty() || playlists.isNotEmpty()
    val (icon, tint, headline) = when {
        last == 0L -> Triple(Ic.Info, if (hasData) c.accent else c.muted, "Not backed up yet")
        age > 30 * DAY_MS -> Triple(Ic.Clock, c.accent, "Last backup ${age / DAY_MS} days ago")
        else -> Triple(Ic.Check, c.accent, "Backed up ${ago(last)}")
    }
    Card(Modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(icon, tint)
            Column(Modifier.weight(1f)) {
                Text(headline, style = T.title, color = c.text)
                Text(
                    when {
                        busy -> "Working…"
                        last == 0L -> if (hasData) "Your playlists and favourites live only on this phone." else "Nothing to lose yet. Settings and history are saved too."
                        age > 30 * DAY_MS -> "Anything since then would be lost with this phone."
                        else -> dateTime(last)
                    },
                    style = T.small, color = c.muted,
                )
            }
        }
        if (busy) SmoothProgressBar(null, height = 6.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FactRow("Favourites", "%,d".format(favs.size))
            FactRow("Playlists", "%,d".format(playlists.size))
            FactRow("Also saved", "History, lyrics fixes, hidden songs, settings")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Back up", { if (!busy) backupLauncher.launch("kairos-backup-${java.time.LocalDate.now()}.json") },
                Modifier.weight(1f), accent = true, icon = Ic.DownArrow)
            Pill("Restore", { if (!busy) restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                Modifier.weight(1f), icon = Ic.Up)
        }
        Pill("Send to Drive, email or chat", { vm.shareBackup(ctx) }, Modifier.fillMaxWidth(), icon = Ic.Share)
        Text(
            "One portable file. Restoring only adds: nothing you have now is deleted, and you choose what to bring back.",
            style = T.small, color = c.muted,
        )
    }

    // ---- Automatic
    Card(Modifier) {
        SectionHeading("Automatic backup")
        if (autoFolder == null) {
            Text(
                "A dated backup goes to a folder you choose, as often as you like, and only the newest few are kept. " +
                    "Pick a folder that syncs (Drive, Syncthing) and it survives losing this phone.",
                style = T.small, color = c.muted,
            )
            Pill("Choose a folder", { pickAutoFolder.launch(null) }, icon = Ic.Folder, accent = true)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(if (autoError != null) Ic.Info else Ic.Folder, c.accent, 40)
                Column(Modifier.weight(1f)) {
                    Text(readableTree(autoFolder!!), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            autoError != null -> "Last try failed: $autoError"
                            autoLast > 0 -> "${everyLabel(every)} · last ${ago(autoLast)}"
                            else -> "${everyLabel(every)} · none yet"
                        },
                        style = T.small, color = if (autoError != null) c.accent else c.muted,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Run now", { if (!busy) vm.backupToFolderNow() }, Modifier.weight(1f), icon = Ic.Refresh)
                Pill("Change", { pickAutoFolder.launch(null) }, Modifier.weight(1f), icon = Ic.Folder)
                Pill("Off", { vm.disableAutoBackup() }, icon = Ic.Close)
            }
            Text("How often", style = T.smallStrong, color = c.muted)
            Segmented(listOf("Daily", "Weekly", "Monthly"), listOf(1, 7, 30).indexOf(every).coerceAtLeast(0), { i -> vm.setAutoBackupEvery(listOf(1, 7, 30)[i]) })
            Text("Keep", style = T.smallStrong, color = c.muted)
            Segmented(listOf("3 newest", "5 newest", "10 newest"), listOf(3, 5, 10).indexOf(keep).coerceAtLeast(0), { i -> vm.setAutoBackupKeep(listOf(3, 5, 10)[i]) })
            Text("Runs when you open Kairos and it's due.", style = T.small, color = c.muted)
            if (inFolder.isNotEmpty()) {
                Text("In this folder", style = T.smallStrong, color = c.muted)
                inFolder.take(10).forEach { b ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (b.modified > 0) dateTime(b.modified) else b.name, style = T.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${b.bytes / 1024} KB${if (b.name.startsWith("kairos-auto-")) "" else " · by hand"}", style = T.small, color = c.muted)
                        }
                        Pill("Restore", { if (!busy) vm.restoreFrom(b.uri) }, icon = Ic.Up)
                    }
                }
            }
        }
    }

    // ---- Things that remove data
    Card(Modifier) {
        SectionHeading("Listening history")
        Text("Clearing resets Stats, Most played, On repeat and your mixes. Favourites and playlists stay.", style = T.small, color = c.muted)
        Pill("Clear history…", onConfirmClear, icon = Ic.Trash)
    }
}

/** Step two of a restore (choose what comes back) and the result afterwards. */
@Composable
private fun RestoreDialogs(vm: MainViewModel) {
    val c = P.colors
    val pending by vm.pendingRestore.collectAsStateWithLifecycle()
    pending?.let { pr ->
        val p = pr.preview
        var library by remember(pr) { mutableStateOf(true) }
        var history by remember(pr) { mutableStateOf(true) }
        var settings by remember(pr) { mutableStateOf(p.hasSettings) }
        KairosDialog(
            onDismissRequest = { vm.cancelRestore() },
            containerColor = c.sheet,
            title = {
                Column {
                    Text("RESTORE", style = T.kicker, color = c.muted)
                    Text("Backup from ${if (p.createdAt > 0) dateTime(p.createdAt) else "an unknown date"}", style = T.h2, color = c.text)
                    if (p.appVersion.isNotBlank()) Text("Made with Kairos ${p.appVersion}", style = T.small, color = c.muted)
                }
            },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ToggleRow(
                        "Library", library, { library = it },
                        "${p.favourites} favourites, ${p.playlists} playlists" +
                            (if (p.covers > 0) " (${p.covers} covers)" else "") +
                            (if (p.editedLyrics > 0) ", ${p.editedLyrics} lyrics edits" else "") + ", hidden songs",
                    )
                    ToggleRow("Listening history", history, { history = it }, "%,d plays, for Stats and your mixes".format(p.plays))
                    if (p.hasSettings) ToggleRow("Settings", settings, { settings = it }, "Theme, player look, lyrics sources and the rest. Replaces what's set now")
                    Text(
                        "Nothing you have is deleted. Playlists already here aren't added twice; one with the same name gets the songs it's missing.",
                        Modifier.padding(top = 8.dp), style = T.small, color = c.muted,
                    )
                }
            },
            confirmButton = {
                val parts = Backup.Parts(library, history, settings)
                Pill("Restore", { if (parts.any) vm.confirmRestore(parts) }, accent = parts.any)
            },
            dismissButton = { Pill("Cancel", { vm.cancelRestore() }) },
        )
    }

    val result by vm.restoreResult.collectAsStateWithLifecycle()
    result?.let { r ->
        KairosDialog(
            onDismissRequest = { vm.dismissRestoreResult() },
            containerColor = c.sheet,
            title = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(Ic.Check, c.accent, 40)
                    Text("Restored", style = T.h2, color = c.text)
                }
            },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FactRow("Favourites added", "${r.favourites}")
                    FactRow("Playlists added", "${r.playlists}")
                    if (r.mergedPlaylists > 0) FactRow("Playlists topped up", "${r.mergedPlaylists}")
                    if (r.skippedPlaylists > 0) FactRow("Already here", "${r.skippedPlaylists}")
                    if (r.covers > 0) FactRow("Covers", "${r.covers}")
                    FactRow("Plays added", "%,d".format(r.plays))
                    if (r.settingsRestored) FactRow("Settings", "Restored")
                    if (r.missingSongs > 0) {
                        Text(
                            "${r.missingSongs} ${if (r.missingSongs == 1) "song isn't" else "songs aren't"} on this phone, so they were left out:",
                            Modifier.padding(top = 8.dp), style = T.smallStrong, color = c.text,
                        )
                        r.missingSample.forEach { Text(it, style = T.small, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        if (r.missingSongs > r.missingSample.size) Text("and ${r.missingSongs - r.missingSample.size} more", style = T.small, color = c.muted)
                        Text("Copy them to this phone and restore again: nothing is added twice.", style = T.small, color = c.muted)
                    }
                }
            },
            confirmButton = { Pill("Done", { vm.dismissRestoreResult() }, accent = true) },
        )
    }
}

// ---------------------------------------------------------------- About

/**
 * About, top to bottom: what this is (name, version, the three promises), whether it's up to
 * date, where to read more, help, the person who makes it, and who it's built on.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutPage(vm: MainViewModel, onReplayOnboarding: () -> Unit, services: @Composable () -> Unit) {
    val c = P.colors
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val online = vm.onlineName != null
    val name = "Kairos Music"
    val repo = "https://github.com/" + if (online) com.skarif.kairos.ui.REPO else "Arif1221/kairos"
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
    fun open(url: String) { runCatching { uri.openUri(url) } }

    // ---- Who we are
    Card(Modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            com.skarif.kairos.ui.components.KairosLogo(64.dp)
            Column(Modifier.weight(1f)) {
                Text(name, style = T.h2, color = c.text)
                Text("Version $version", style = T.small, color = c.muted)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Open source · GPL-3.0", "No ads", "No tracking", "No account").forEach { f ->
                Text(f, Modifier.clip(CircleShape).background(c.chip).padding(horizontal = 10.dp, vertical = 5.dp), style = T.smallStrong, color = c.text)
            }
        }
        Text(
            if (online) "Your music and YouTube Music in one player. Not affiliated with YouTube or Google."
            else "An offline music player. Everything stays on this phone, unless you turn on fetching lyrics online.",
            style = T.small, color = c.muted,
        )
    }

    // ---- Updates (only the GitHub build updates itself)
    if (online) UpdateCard(vm)

    // ---- Read more
    Card(Modifier) {
        HubRow(Ic.Book, "What's new", "Every change, release by release") { open("$repo/blob/main/CHANGELOG.md") }
        HubRow(Ic.Code, "Source code", repo.removePrefix("https://")) { open(repo) }
        HubRow(Ic.Shield, "Privacy", "What leaves your phone, and when") { open("$repo/blob/main/PRIVACY.md") }
        HubRow(Ic.Bug, "Report a bug", "Or ask for a feature on GitHub") { open("$repo/issues") }
    }

    // ---- Help
    Card(Modifier) {
        HubRow(Ic.Info, "Show tips again", "The one-time hints on each screen") {
            Hints.resetAll(ctx)
            vm.notify("Tips will show on each screen again")
        }
        HubRow(Ic.Refresh, "Replay the welcome", "Theme, player look, font and music access") {
            vm.updateSettings { it.copy(onboarded = false) }
            onReplayOnboarding()
        }
    }

    services()
    com.skarif.kairos.ui.components.DeveloperCard()
    com.skarif.kairos.ui.components.CreditsCard(online)
}

/** The app's own update state, in one card: where it stands, and the one thing to do about it. */
@Composable
private fun UpdateCard(vm: MainViewModel) {
    val c = P.colors
    val update by vm.onlineUi.update.collectAsStateWithLifecycle()
    Card(Modifier) {
        val u = update
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(
                when (u) {
                    is UpdateState.Available -> Ic.DownArrow
                    UpdateState.UpToDate -> Ic.Check
                    UpdateState.Failed -> Ic.Info
                    else -> Ic.Refresh
                },
                c.accent,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    when (u) {
                        is UpdateState.Available -> "Version ${u.version} is out"
                        UpdateState.Checking -> "Checking for updates…"
                        UpdateState.UpToDate -> "You're up to date"
                        UpdateState.Failed -> "Couldn't check for updates"
                        UpdateState.Idle -> "Updates"
                    },
                    style = T.title, color = c.text,
                )
                Text(
                    when (u) {
                        is UpdateState.Available -> "Installs in place. Your music and settings stay."
                        UpdateState.Failed -> "Check your connection and try again."
                        else -> "Kairos Music checks GitHub once each time it opens."
                    },
                    style = T.small, color = c.muted,
                )
            }
        }
        if (u is UpdateState.Checking) SmoothProgressBar(null, height = 6.dp)
        when (u) {
            is UpdateState.Available -> Pill("See what's new and update", { vm.onlineUi.showUpdate() }, Modifier.fillMaxWidth(), accent = true, icon = Ic.DownArrow)
            UpdateState.Checking -> {}
            else -> Pill("Check now", { vm.onlineUi.checkForUpdate() }, Modifier.fillMaxWidth(), icon = Ic.Refresh)
        }
    }
}

private fun everyLabel(days: Int) = when (days) { 1 -> "Daily"; 30 -> "Monthly"; else -> "Weekly" }
