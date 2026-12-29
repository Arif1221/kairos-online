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
    enum class Kind(val label: String, val note: String? = null) { LIBRARY("Built with"), FONT("Fonts"), SOUND("Sound recordings", "Cut, set to an even volume and made to loop for Kairos. Their authors don't endorse it."), SERVICE("Lyrics and music services") }
}

/** Everything Kairos uses, credited. Kept in step with gradle/libs.versions.toml, README's Credits and, for the sounds, CREDITS.md. */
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
    Credit("Rain: rain ambience", "alex36917", "CC BY 4.0", "https://freesound.org/people/alex36917/sounds/524605/", kind = Credit.Kind.SOUND),
    Credit("Storm: Infinite Storm", "digifishmusic", "CC BY 4.0", "https://freesound.org/people/digifishmusic/sounds/41739/", kind = Credit.Kind.SOUND),
    Credit("Waves: oceanwavescrushing", "Luftrum", "CC BY 4.0", "https://freesound.org/people/Luftrum/sounds/48412/", kind = Credit.Kind.SOUND),
    Credit("Train: Trains of the Yamanote Line", "SDLx", "CC BY 3.0", "https://freesound.org/people/SDLx/sounds/259988/", kind = Credit.Kind.SOUND),
    Credit("Tent rain: Regen in de tent", "Luc de Bruijn", "CC BY 3.0", "https://commons.wikimedia.org/wiki/File:Regen_in_de_tent_-_SoundCloud_-_luc_de_bruijn.ogg", kind = Credit.Kind.SOUND),
    Credit("Thunder: rbh thunder storm", "RHumphries", "CC BY 3.0", "https://commons.wikimedia.org/wiki/File:Rhumphries_-_rbh-thunder-storm.ogg", kind = Credit.Kind.SOUND),
    Credit("Stream: Stream", "gluckose", "CC0", "https://freesound.org/people/gluckose/sounds/333987/", kind = Credit.Kind.SOUND),
    Credit("Birds: Morning in Shawnee Forest", "kvgarlic", "CC0", "https://freesound.org/people/kvgarlic/sounds/156826/", kind = Credit.Kind.SOUND),
    Credit("Wind: Wind", "felix.blume", "CC0", "https://freesound.org/people/felix.blume/sounds/217506/", kind = Credit.Kind.SOUND),
    Credit("Wind in pines: Wind_pine", "sinewave1kHz", "CC0", "https://freesound.org/s/202989/", kind = Credit.Kind.SOUND),
    Credit("Boat ropes: Ambience_Sea_Boat_Night_Ropes_4", "Falcet", "CC0", "https://freesound.org/people/Falcet/sounds/439365/", kind = Credit.Kind.SOUND),
    Credit("Plane cabin: Interior airplane", "ikbenraar", "CC0", "https://freesound.org/s/133496/", kind = Credit.Kind.SOUND),
    Credit("Soft piano: Sleepy Upright Piano Seamless Loop", "Cody Bromley, for Blankie", "CC0", "https://freesound.org/people/blankie.rest/sounds/859607/", kind = Credit.Kind.SOUND),
    Credit("Soft guitar: acoustic guitar in open D", "yunclas", "CC0", "https://freesound.org/s/653928/", kind = Credit.Kind.SOUND),
    Credit("Warm pads: Couple' Morning", "ChristmasKrumble666", "CC0", "https://freesound.org/s/742808/", kind = Credit.Kind.SOUND),
    Credit("Lofi beats: Laundry On The Wire", "Holizna", "CC0", "https://freemusicarchive.org/music/holiznacc0/lazy-summer-lofi-1/laundry-on-the-wiremp3/", kind = Credit.Kind.SOUND),
    Credit("Brown noise: Brown Noise (Stereo)", "Blankie", "CC0", "https://blankie.rest/credits", kind = Credit.Kind.SOUND),
    Credit("Green noise: Green Noise (Stereo)", "Blankie", "CC0", "https://blankie.rest/credits", kind = Credit.Kind.SOUND),
    Credit("Crickets: Crickets Chirping At Night", "Lisa Redfern", "Public domain", "https://soundbible.com/2083-Crickets-Chirping-At-Night.html", kind = Credit.Kind.SOUND),
    Credit("Café: Restaurant Ambiance", "stephan", "Public domain", "https://soundbible.com/1664-Restaurant-Ambiance.html", kind = Credit.Kind.SOUND),
    Credit("Fire: Fireplace", "ezwa", "Public domain", "https://soundbible.com/1543-Fireplace.html", kind = Credit.Kind.SOUND),
    Credit("Fire, second: Woodstove", "NPS & MSU Acoustic Atlas", "Public domain", "https://www.nps.gov/media/video/view.htm?id=1E69FA23-BC88-460E-8EFD-8D3BA8B06C53", kind = Credit.Kind.SOUND),
    Credit("Window rain: Rain against the window", "cori", "Public domain", "https://commons.wikimedia.org/wiki/File:Rain_against_the_window.ogg", kind = Credit.Kind.SOUND),
    Credit("Light rain: Rain on a veranda", "ezwa", "Public domain", "https://commons.wikimedia.org/wiki/File:Rain_on_a_veranda_and_t.ogg", kind = Credit.Kind.SOUND),
    Credit("Thunder, second: Rain and thunder", "ezwa", "Public domain", "https://commons.wikimedia.org/wiki/File:Rain_and_thunder_%281%29.ogg", kind = Credit.Kind.SOUND),
    Credit("Woodland: 20090610 0 ambience", "nille", "Public domain", "https://commons.wikimedia.org/wiki/File:20090610_0_ambience.ogg", kind = Credit.Kind.SOUND),
    Credit("LRCLIB", "Free, open lyrics database", "Free public API", "https://lrclib.net", kind = Credit.Kind.SERVICE),
    Credit("lrc.red", "Free timed lyrics catalogue", "Free public API", "https://lrc.red", kind = Credit.Kind.SERVICE),
    Credit("NetEase Cloud Music", "NetEase. Lyrics only, when switched on", "Public web API", "https://music.163.com", kind = Credit.Kind.SERVICE),
    Credit("Kugou", "Kugou. Lyrics only, when switched on", "Public web API", "https://www.kugou.com", kind = Credit.Kind.SERVICE),
    Credit("ZXing Android Embedded", "JourneyApps and the ZXing authors. Reads the code that pairs a PC", "Apache 2.0", "https://github.com/journeyapps/zxing-android-embedded"),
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

/** Settings: who made what Kairos is built on, in groups. Each group opens on its own. */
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
            if (expanded) kind.note?.let { Text(it, Modifier.padding(start = 10.dp), style = T.small, color = c.muted) }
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
