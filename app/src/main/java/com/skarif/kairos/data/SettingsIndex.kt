package com.skarif.kairos.data

/**
 * One searchable setting: what it is called, which Settings page holds it, and extra words people might type
 * for it ("dark" for Pure black, "swipe" for the mini player). Pure data and string matching, so it is tested.
 */
data class SettingEntry(val title: String, val page: String, val pageLabel: String, val keywords: String = "", val rowTitle: String? = null) {
    /** The title of the row on the page, for scrolling to it (when it differs from the search title). */
    val row: String get() = rowTitle ?: title
}

object SettingsIndex {
    /** The row in Settings that opens the player's Sound panel. */
    const val SOUND_ROW = "Crossfade and skip silence"
    private const val TEMPLATES = "templates"
    private const val APPEARANCE = "appearance"
    private const val GENERAL = "general"
    private const val PLAYER = "player"
    private const val LYRICS = "lyrics"
    private const val AUDIO = "audio"
    private const val LIBRARY = "library"
    private const val ONLINE = "online"
    private const val BACKUP = "backup"
    private const val ABOUT = "about"
    private const val MOODS = "moods"
    private const val BACKGROUNDS = "backgrounds"

    private fun e(title: String, page: String, keywords: String = "", row: String? = null) = SettingEntry(title, page, labelOf(page), keywords, row)

    fun labelOf(page: String) = when (page) {
        TEMPLATES -> "Templates"; APPEARANCE -> "Appearance"; PLAYER -> "Player"; LYRICS -> "Lyrics"
        AUDIO -> "Audio and playback"; LIBRARY -> "Library"; ONLINE -> "Online"; BACKUP -> "Backup and data"; GENERAL -> "General"; MOODS -> "Moods and Zen"; BACKGROUNDS -> "Backgrounds"; else -> "About"
    }

    val entries: List<SettingEntry> = listOf(
        e("Templates", TEMPLATES, "theme look style lime midnight mono stage kairos design whole app preset reset"),
        e("Theme", APPEARANCE, "light dark system mode night day"),
        e("Accent colour", APPEARANCE, "color swatch album fixed custom hue", row = "Colour"),
        e("Colour style", APPEARANCE, "color palette vivid soft mono deep expressive warm cool saturation flavour"),
        e("System colours", APPEARANCE, "material you wallpaper dynamic color"),
        e("Pure black", APPEARANCE, "amoled oled battery dark"),
        e("Cover shape", APPEARANCE, "squircle circle cookie rounded artwork"),
        e("Interface size", APPEARANCE, "scale text size display density zoom compact"),
        e("Font", APPEARANCE, "typeface urbanist custom text", row = "Typeface"),
        e("Background", BACKGROUNDS, "album background blur aurora gradient wallpaper glow picture solid off", row = "Background"),
        e("Fine-tune background", BACKGROUNDS, "background glow veil colour vivid brightness darker lighter", row = "Fine-tune"),
        e("Seekbar height", PLAYER, "seek progress thicker thinner size", row = "Height in the player"),
        e("Wallpaper", BACKGROUNDS, "background live moving gif animated picture scene album colours silk satin velvet drape swirl smoke flow northern lights liquid hologram light sweep butterfly ember pour tunnel coils", row = "Background"),
        e("Background blur", BACKGROUNDS, "wallpaper picture soft sharp clear amount", row = "Background"),
        e("Lyrics blur", BACKGROUNDS, "scene lyrics picture soft sharp clear amount", row = "Lyrics background"),
        e("Blur effect", BACKGROUNDS, "blur fractal ribbed fluted glass frosted matte smoke glassmorphism", row = "Effect"),
        e("Start page", GENERAL, "navigation default open tab home library startup"),
        e("Dock buttons", GENERAL, "navigation tabs hide show library statistics search bottom bar"),
        e("Seekbar style", PLAYER, "seek progress slider wave", row = "Seekbar"),
        e("Knob", PLAYER, "thumb handle seek", row = "Seekbar knob"),
        e("Player buttons", PLAYER, "controls rounded circle outline glyph minimal", row = "Playback buttons"),
        e("Player layout", PLAYER, "classic card cover", row = "Now Playing layout"),
        e("Visualizer", PLAYER, "bars mirror curve spectrum"),
        e("Edge lighting", PLAYER, "glow screen chorus"),
        e("Power saving", PLAYER, "battery still motion animations off look preset minimal"),
        e("Frosted glass", PLAYER, "blur dock mini player transparent"),
        e("Reactive glow", BACKGROUNDS, "bass pulse beat"),
        e("Haptics", GENERAL, "vibration vibrate feedback buzz touch"),
        e("Mini player buttons", PLAYER, "heart favourite like next skip progress line", row = "Mini player"),
        e("Lyrics size", LYRICS, "text font bigger smaller scale", row = "Text size"),
        e("Lyrics line spacing", LYRICS, "gap lines space height", row = "Line spacing"),
        e("Lyrics alignment", LYRICS, "left right centre center position", row = "Alignment"),
        e("Blur other lines", LYRICS, "progressive blur focus sharp soft lyrics"),
        e("Line animations", LYRICS, "animation motion reduce glide fade lyrics"),
        e("Lyrics background", BACKGROUNDS, "scenes lyrics animation watch picture no lyrics instrumental rain campfire northern lights aurora night drive deep sea jellyfish lanterns"),
        e("Auto-scroll", LYRICS, "follow scroll lyrics list stay"),
        e("Read embedded lyrics", LYRICS, "tags mp3 flac m4a"),
        e("Use .lrc files", LYRICS, "folder allow synced"),
        e("Fetch lyrics online", LYRICS, "lrclib download internet"),
        e("Lyrics sources", LYRICS, "providers lrclib netease kugou lyrics.ovh lrc.red order services online"),
        e("Translate lyrics", LYRICS, "translation language google translate"),
        e("Show romanization", LYRICS, "latin letters script hindi japanese korean"),
        e("Word-by-word lyrics", LYRICS, "karaoke word level timing enhanced lrc netease kugou"),
        e("Fetch on Wi-Fi only", LYRICS, "wifi mobile data metered lyrics download"),
        e("Retry missing lyrics", LYRICS, "look again miss day week month never", row = "Look again for missing lyrics"),
        e("Moods", MOODS, "ambient sounds background noise rain thunder waves wind fire crickets birds train plane café vinyl crackle forest storm stream relax focus study sleep"),
        e("Zen", MOODS, "relax calm focus sleep timer clock full screen meditation breathe breathing"),
        e("Song tone", MOODS, "lofi lo-fi next room muffled tape normal warm old radio underwater"),
        e("Blend", MOODS, "ambient sounds volume louder quieter song level"),
        e("Scenes change the song", MOODS, "moods reverb tone echo effect"),
        e("Mix your own", MOODS, "ambient sounds mixer volume rain fire waves wind white brown green noise piano guitar"),
        e("Audio quality", AUDIO, "output hi-res bit-perfect replay gain loudness volume"),
        e("Resume where you left off", AUDIO, "queue restore start"),
        e("Keep screen on", AUDIO, "awake sleep display lyrics playing always never"),
        e("Autoplay", AUDIO, "similar songs queue ends radio"),
        e("Smart Shuffle", AUDIO, "suggestions random"),
        e("Skip silence", AUDIO, "gaps quiet trim sound panel", row = SOUND_ROW),
        e("Crossfade", AUDIO, "song fade transition seconds overlap sound panel", row = SOUND_ROW),
        e("Softer vocals", AUDIO, "karaoke sing along voice singer instrumental sound panel", row = SOUND_ROW),
        e("Even loudness", AUDIO, "normalize normalise volume level quiet loud sound panel", row = SOUND_ROW),
        e("Key", AUDIO, "pitch transpose semitone higher lower sound panel", row = SOUND_ROW),
        e("Pause when muted", AUDIO, "volume zero"),
        e("Resume when headphones reconnect", AUDIO, "bluetooth car device"),
        e("Scrobbling", ABOUT, "listenbrainz token listens"),
        e("Minimum song length", LIBRARY, "skip short files minimum duration seconds voice notes ringtones"),
        e("Album and genre columns", LIBRARY, "grid size tiles albums genres layout"),
        e("Folders", LIBRARY, "exclude scan music add folder usb sd card"),
        e("Hide explicit songs", ONLINE, "clean profanity parental family filter online"),
        e("Hide video songs", ONLINE, "music videos youtube uploads official audio filter online"),
        e("Hide non-musical results", ONLINE, "podcast interview reaction vlog talk filter online"),
        e("Default content country", ONLINE, "region location charts trending language youtube music online"),
        e("Library tiles", LIBRARY, "cards favourites playlists downloads liked artists albums recently played show hide"),
        e("Backup and restore", BACKUP, "export import settings playlists", row = "Backup"),
        e("Clear listening history", BACKUP, "stats reset delete", row = "Listening history"),
        e("Block screenshots", GENERAL, "privacy secure recents screen recording hide app"),
        e("Offline mode", ONLINE, "no internet airplane local only streaming off"),
        e("Streaming quality", ONLINE, "audio bitrate kbps auto high normal data saver online", row = "Streaming"),
        e("Video quality", ONLINE, "1080p 720p 480p 360p picture resolution auto"),
        e("Data saver on mobile data", ONLINE, "metered cellular 4g 5g wifi"),
        e("Lyrics as subtitles on videos", ONLINE, "captions video karaoke"),
        e("Download quality", ONLINE, "download bitrate kbps high normal data saver offline save"),
        e("Download video quality", ONLINE, "download music video picture 360p 480p 720p 1080p resolution offline save mp4"),
        e("Open links in Kairos", ONLINE, "share youtube spotify apple music deezer url default app", row = "Open links in Kairos"),
        e("Count me once a day", ONLINE, "analytics statistics users privacy tracking visits"),
        e("Download on Wi-Fi only", ONLINE, "wifi mobile data metered cellular offline save"),
        e("Downloads", ONLINE, "offline save m4a storage cache delete", row = "Downloads"),
        e("Lyrics in the mini player", PLAYER, "mini bar current line artist"),
        e("Performance log", ABOUT, "lag stutter frames slow jank debug"),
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
