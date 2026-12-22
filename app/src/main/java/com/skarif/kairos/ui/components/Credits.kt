package com.skarif.kairos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** Something Kairos is built with or relies on, and its licence. */
class Credit(val name: String, val by: String, val licence: String, val url: String, val onlineOnly: Boolean = false, val kind: Kind = Kind.LIBRARY) {
    enum class Kind(val label: String) { LIBRARY("Built with"), FONT("Fonts"), SERVICE("Lyrics and music services") }
}

/** Everything Kairos uses, credited. Kept in step with gradle/libs.versions.toml and README's Credits. */
val CREDITS = listOf(
    Credit("Kotlin and kotlinx.coroutines", "JetBrains", "Apache 2.0", "https://kotlinlang.org"),
    Credit("Jetpack Compose and Material 3", "Google, Android Open Source Project", "Apache 2.0", "https://developer.android.com/jetpack/compose"),
    Credit("AndroidX Core, Activity, Lifecycle, Navigation", "Google, Android Open Source Project", "Apache 2.0", "https://developer.android.com/jetpack/androidx"),
    Credit("Media3: ExoPlayer and MediaSession", "Google, Android Open Source Project", "Apache 2.0", "https://developer.android.com/media/media3"),
    Credit("Room, DataStore and Palette", "Google, Android Open Source Project", "Apache 2.0", "https://developer.android.com/jetpack/androidx"),
    Credit("Guava", "Google", "Apache 2.0", "https://github.com/google/guava"),
    Credit("Urbanist font", "Corey Hu", "SIL Open Font License 1.1", "https://github.com/coreyhu/Urbanist", kind = Credit.Kind.FONT),
    Credit("Inter font", "The Inter Project Authors", "SIL Open Font License 1.1", "https://github.com/rsms/inter", kind = Credit.Kind.FONT),
    Credit("Outfit font", "The Outfit Project Authors", "SIL Open Font License 1.1", "https://github.com/Outfitio/Outfit-Fonts", kind = Credit.Kind.FONT),
    Credit("Manrope font", "The Manrope Project Authors", "SIL Open Font License 1.1", "https://github.com/sharanda/manrope", kind = Credit.Kind.FONT),
    Credit("Rubik font", "The Rubik Project Authors", "SIL Open Font License 1.1", "https://github.com/googlefonts/rubik", kind = Credit.Kind.FONT),
    Credit("Plus Jakarta Sans font", "Tokotype", "SIL Open Font License 1.1", "https://github.com/tokotype/PlusJakartaSans", kind = Credit.Kind.FONT),
    Credit("LRCLIB", "Free, open lyrics database", "Free public API", "https://lrclib.net", kind = Credit.Kind.SERVICE),
    Credit("lrc.red", "Free timed lyrics catalogue", "Free public API", "https://lrc.red", kind = Credit.Kind.SERVICE),
    Credit("NetEase Cloud Music", "NetEase. Lyrics only, when switched on", "Public web API", "https://music.163.com", kind = Credit.Kind.SERVICE),
    Credit("Kugou", "Kugou. Lyrics only, when switched on", "Public web API", "https://www.kugou.com", kind = Credit.Kind.SERVICE),
    Credit("ntfy.sh", "Philipp C. Heckel. Carries Listen together's encrypted messages", "Free public service", "https://ntfy.sh", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("Android time server", "Google. Lines up the clocks in Listen together", "Public SNTP service", "https://developer.android.com", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("Spotify", "Spotify AB. Song names of playlists you import and links you open", "Public web pages", "https://open.spotify.com", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("Apple Music and iTunes Search", "Apple. Song names of playlists you import and links you open", "Public web pages and free API", "https://music.apple.com", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("Deezer", "Deezer. Song names of playlists you import and links you open", "Free public API", "https://developers.deezer.com", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("Radio Browser", "A community directory of radio stations", "Free public API", "https://www.radio-browser.info", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("Apple Podcasts directory", "Apple. Finding podcasts and their feeds", "Free public API", "https://podcasts.apple.com", onlineOnly = true, kind = Credit.Kind.SERVICE),
    Credit("ListenBrainz", "MetaBrainz Foundation. Your listens, when switched on", "Free public API", "https://listenbrainz.org", kind = Credit.Kind.SERVICE),
    Credit("Google Translate", "Google. Lyrics translation, when switched on", "Public web endpoint", "https://translate.google.com", kind = Credit.Kind.SERVICE),
    Credit("lyrics.ovh", "Free plain lyrics", "Free public API", "https://lyrics.ovh", kind = Credit.Kind.SERVICE),
    Credit("NewPipe Extractor", "Team NewPipe", "GPL 3.0", "https://github.com/TeamNewPipe/NewPipeExtractor", onlineOnly = true),
    Credit("OkHttp and Okio", "Square", "Apache 2.0", "https://square.github.io/okhttp/", onlineOnly = true),
    Credit("Rhino JavaScript engine", "Mozilla", "Mozilla Public License 2.0", "https://github.com/mozilla/rhino", onlineOnly = true),
    Credit("jsoup", "Jonathan Hedley", "MIT", "https://jsoup.org", onlineOnly = true),
    Credit("nanojson", "Matt Mastracci", "MIT / Apache 2.0", "https://github.com/mmastrac/nanojson", onlineOnly = true),
    Credit("Protocol Buffers Lite", "Google", "BSD 3-Clause", "https://protobuf.dev", onlineOnly = true),
    Credit("Java library desugaring", "Google", "GPL 2.0 with Classpath Exception", "https://github.com/google/desugar_jdk_libs", onlineOnly = true),
    Credit("YouTube Music and YouTube", "Google. Kairos is not affiliated with them", "Music, videos and lyrics", "https://music.youtube.com", onlineOnly = true, kind = Credit.Kind.SERVICE),
)

/** Settings: who made what Kairos is built on, in three groups. Each group opens on its own. */
@Composable
fun CreditsCard(online: Boolean) {
    val c = P.colors
    val uri = LocalUriHandler.current
    val list = CREDITS.filter { online || !it.onlineOnly }
    var open by remember { mutableStateOf<Credit.Kind?>(null) }
    Card(Modifier) {
        SectionHeading("Credits")
        Text("Kairos stands on open-source work by these people and projects. Tap one to visit it.", style = T.small, color = c.muted)
        Credit.Kind.entries.forEach { kind ->
            val group = list.filter { it.kind == kind }
            if (group.isEmpty()) return@forEach
            val expanded = open == kind
            Row(
                Modifier.fillMaxWidth().cardClick(if (expanded) "Hide ${kind.label}" else "Show ${kind.label}") { open = if (expanded) null else kind }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(kind.label, Modifier.weight(1f), style = T.label, color = c.text)
                Text("${group.size}", style = T.num, color = c.muted)
                Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.padding(start = 8.dp).size(16.dp).rotate(if (expanded) 90f else 0f))
            }
            if (expanded) group.forEach { cr ->
                Row(
                    Modifier.fillMaxWidth().cardClick("Open ${cr.name}") { runCatching { uri.openUri(cr.url) } }.padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(cr.name, style = T.body, color = c.text)
                        Text("${cr.by} · ${cr.licence}", style = T.small, color = c.muted)
                    }
                    Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}
