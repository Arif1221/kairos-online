package com.skarif.kairos.data

/**
 * One searchable setting: what it is called, which Settings page holds it, and extra words people might type
 * for it ("dark" for Pure black, "swipe" for the mini player). Pure data and string matching, so it is tested.
 */
data class SettingEntry(val title: String, val page: String, val pageLabel: String, val keywords: String = "")

object SettingsIndex {
    private const val APPEARANCE = "appearance"
    private const val GENERAL = "general"
    private const val PLAYER = "player"
    private const val LYRICS = "lyrics"
    private const val AUDIO = "audio"
    private const val LIBRARY = "library"
    private const val CONTENT = "content"
    private const val BACKUP = "backup"
    private const val ABOUT = "about"

    private fun e(title: String, page: String, keywords: String = "") = SettingEntry(title, page, labelOf(page), keywords)

    fun labelOf(page: String) = when (page) {
        APPEARANCE -> "Appearance"; PLAYER -> "Seekbar and player"; LYRICS -> "Lyrics"
        AUDIO -> "Audio and playback"; LIBRARY -> "Library"; CONTENT -> "Content"; BACKUP -> "Backup and data"; GENERAL -> "General"; else -> "About"
    }

    val entries: List<SettingEntry> = listOf(
        e("Theme", APPEARANCE, "light dark system mode night day"),
        e("Accent colour", APPEARANCE, "color swatch album fixed custom hue"),
        e("Colour style", APPEARANCE, "color palette vivid soft mono deep expressive warm cool saturation flavour"),
        e("System colours", APPEARANCE, "material you wallpaper dynamic color"),
        e("Pure black", APPEARANCE, "amoled oled battery dark"),
        e("Cover shape", APPEARANCE, "squircle circle cookie rounded artwork"),
        e("Interface size", APPEARANCE, "scale text size display density zoom compact"),
        e("Font", APPEARANCE, "typeface urbanist custom text"),
        e("Album background", APPEARANCE, "blur aurora gradient wallpaper glow picture"),
        e("Start page", GENERAL, "navigation default open tab home library startup"),
        e("Dock buttons", GENERAL, "navigation tabs hide show library statistics search bottom bar"),
        e("Seekbar style", PLAYER, "seek progress slider wave"),
        e("Knob", PLAYER, "thumb handle seek"),
        e("Player buttons", PLAYER, "controls rounded circle outline glyph minimal"),
        e("Player layout", PLAYER, "classic card cover"),
        e("Visualizer", PLAYER, "bars mirror curve spectrum"),
        e("Edge lighting", PLAYER, "glow screen chorus"),
        e("Frosted glass", PLAYER, "blur dock mini player transparent"),
        e("Reactive glow", PLAYER, "bass pulse beat"),
        e("Haptics", GENERAL, "vibration vibrate feedback buzz touch"),
        e("Mini player buttons", PLAYER, "heart favourite like next skip progress line"),
        e("Home card", APPEARANCE, "time of day seekbar"),
        e("Lyrics size", LYRICS, "text font bigger smaller scale"),
        e("Lyrics line spacing", LYRICS, "gap lines space height"),
        e("Lyrics alignment", LYRICS, "left centre center position"),
        e("Blur other lines", LYRICS, "progressive blur focus sharp soft lyrics"),
        e("Line animations", LYRICS, "animation motion reduce glide fade lyrics"),
        e("Auto-scroll", LYRICS, "follow scroll lyrics list stay"),
        e("Read embedded lyrics", LYRICS, "tags mp3 flac m4a"),
        e("Use .lrc files", LYRICS, "folder allow synced"),
        e("Fetch lyrics online", LYRICS, "lrclib download internet"),
        e("Lyrics sources", LYRICS, "providers lrclib netease kugou lyrics.ovh lrc.red order services online"),
        e("Translate lyrics", LYRICS, "translation language google translate"),
        e("Show romanization", LYRICS, "latin letters script hindi japanese korean"),
        e("Word-by-word lyrics", LYRICS, "karaoke word level timing enhanced lrc netease kugou"),
        e("Fetch on Wi-Fi only", LYRICS, "wifi mobile data metered lyrics download"),
        e("Retry missing lyrics", LYRICS, "look again miss day week month never"),
        e("Audio quality", AUDIO, "output hi-res bit-perfect replay gain loudness volume"),
        e("Resume where you left off", AUDIO, "queue restore start"),
        e("Keep screen on", AUDIO, "awake sleep display lyrics playing always never"),
        e("Autoplay", AUDIO, "similar songs queue ends radio"),
        e("Smart Shuffle", AUDIO, "suggestions random"),
        e("Skip silence", AUDIO, "gaps quiet trim"),
        e("Song fade", AUDIO, "crossfade transition seconds"),
        e("Pause when muted", AUDIO, "volume zero"),
        e("Resume when headphones reconnect", AUDIO, "bluetooth car device"),
        e("Scrobbling", ABOUT, "listenbrainz token listens"),
        e("Minimum song length", LIBRARY, "skip short files minimum duration seconds voice notes ringtones"),
        e("Album and genre columns", LIBRARY, "grid size tiles albums genres layout"),
        e("Folders", LIBRARY, "exclude scan music"),
        e("Hide explicit songs", CONTENT, "clean profanity parental family filter online"),
        e("Hide video songs", CONTENT, "music videos youtube uploads official audio filter online"),
        e("Hide non-musical results", CONTENT, "podcast interview reaction vlog talk filter online"),
        e("Default content country", CONTENT, "region location charts trending language youtube music online"),
        e("Library tiles", LIBRARY, "cards favourites playlists downloads liked artists albums recently played show hide"),
        e("Backup and restore", BACKUP, "export import settings playlists"),
        e("Clear listening history", BACKUP, "stats reset delete"),
        e("Block screenshots", GENERAL, "privacy secure recents screen recording hide app"),
    )

    /** Entries where every word typed appears in the title, the page name or the keywords. Title matches come first. */
    fun search(query: String, limit: Int = 8): List<SettingEntry> {
        val words = query.lowercase().split(' ', '\t').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        fun hay(en: SettingEntry) = "${en.title} ${en.pageLabel} ${en.keywords}".lowercase()
        return entries.filter { en -> val h = hay(en); words.all { it in h } }
            .sortedBy { en ->
                val t = en.title.lowercase()
                when {
                    words.all { t.startsWith(it) || " $it" in t } -> 0
                    words.all { it in t } -> 1
                    else -> 2
                }
            }
            .take(limit)
    }
}
