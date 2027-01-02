package com.skarif.kairos.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.datastore.preferences.core.floatPreferencesKey
import com.skarif.kairos.playback.MOODS
import com.skarif.kairos.playback.Mix
import com.skarif.kairos.playback.SongFade
import com.skarif.kairos.playback.SongTone
import com.skarif.kairos.playback.Air
import com.skarif.kairos.playback.decodeAir
import com.skarif.kairos.playback.encodeAir
import com.skarif.kairos.playback.withMood
import com.skarif.kairos.playback.ZEN_MOOD
import com.skarif.kairos.playback.decodeMix
import com.skarif.kairos.playback.encodeMix
import com.skarif.kairos.playback.isZenMood
import java.util.Locale

enum class ThemeMode { LIGHT, DARK, SYSTEM }

/**
 * STANDARD: Android mixer, 16-bit. Works everywhere.
 * HI_RES: 32-bit float output, so 24-bit files are not cut to 16 bits.
 * BIT_PERFECT: HI_RES plus Android 14's bit-perfect USB mixer. Volume and EQ are bypassed.
 */
enum class OutputMode { STANDARD, HI_RES, BIT_PERFECT }
enum class LyricsPreference { EMBEDDED, LRC_FILE }
/** What to ask for online: synced lyrics (plain if there are none), or plain text only. */
enum class OnlineLyricsType { SYNCED, PLAIN }

enum class ReplayGainMode { OFF, TRACK, ALBUM }
/** Streaming quality for the online source. [kbps] is what YouTube typically serves at that tier. */
enum class StreamQuality(val label: String, val kbps: Int) { LOW("Data saver", 50), NORMAL("Normal", 128), HIGH("High", 160) }

/**
 * Which tier the next online song streams at. Decided per song (a song keeps the tier it started
 * with, since its bytes are cached under it), so a connection that got better shows up on the next
 * song, and one that got worse too.
 *
 * Auto goes by the measured download speed of the last streams: High needs about 160 kbps, so it is
 * used from 800 kbps up (room for the cache to stay ahead), Normal from 300 kbps, Data saver below.
 */
object StreamTier {
    fun pick(s: Settings, metered: Boolean, measuredBps: Long?): StreamQuality {
        if (s.dataSaverOnMobile && metered) return StreamQuality.LOW
        if (!s.autoStreamQuality) return s.streamQuality
        val bps = measuredBps ?: return if (metered) StreamQuality.NORMAL else StreamQuality.HIGH
        return when {
            bps >= 800_000 -> StreamQuality.HIGH
            bps >= 300_000 -> StreamQuality.NORMAL
            else -> StreamQuality.LOW
        }
    }

    /** Downloads are kept, so they have their own setting (High unless changed), apart from streaming. */
    fun forDownload(s: Settings): StreamQuality = s.downloadQuality
}
/** Picture quality of online videos. [AUTO] follows the stream quality / data saver (about 720p, the smallest on data saver). */
enum class VideoQuality(val label: String, val maxHeight: Int) { AUTO("Auto", 0), P360("360p", 360), P480("480p", 480), P720("720p", 720), P1080("1080p", 1080) }
/** What the online Download action should save when the user chooses to remember it. */
enum class DownloadMode {
    AUDIO_ONLY, AUDIO_VIDEO, SAVE_TO_PHONE, SAVE_VIDEO_TO_PHONE;

    /** Saved as an ordinary file for other apps, not kept inside Kairos. */
    val toPhone: Boolean get() = this == SAVE_TO_PHONE || this == SAVE_VIDEO_TO_PHONE
}
enum class SongSort(val label: String) {
    TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), DATE_ADDED("Date added"), LENGTH("Length"), MOST_PLAYED("Most played")
}

/**
 * How the song's progress bar looks. Every style except [BARS] is a small animated scene (the
 * "Seekbar Collection": 7 scenes; the others were retired, see RETIRED). [tag] is the category chip.
 */
enum class SeekStyle(val label: String, val blurb: String, val tag: String = "") {
    SAKURA("Sakura Flow", "Falling petals with flowing waves", "Japanese"),
    AURORA("Aurora Drift", "Aurora lights across the horizon", "Arctic"),
    STARRY("Starry Horizon", "Moving stars with parallax sky", "Space"),
    WAVE("Minimal Wave+", "Fluid waves with gentle motion", "Minimal"),
    FIREFLY("Firefly Grove", "Floating fireflies in a quiet forest", "Forest"),
    DESERT("Desert Dunes", "Shifting dunes under a night sky", "Desert"),
    WINTER("Winter Snow", "Gentle snowfall in a calm night", "Winter"),
    BARS("Classic Bars", "The original bar waveform"),
    RIBBON("Ribbon", "Two strands twisting round each other", "Simple"),
    STRINGS("Strings", "Guitar strings that hum, with a pick for a knob", "Simple"),
    MELODY("Melody", "A little tune on a staff that colours in as it plays", "Simple"),
    PULSE("Pulse", "A heartbeat line that beats up to the knob", "Simple"),
    LINE("Line", "A thin line and a small dot, nothing else", "Plain"),
    BALLOON("Balloon", "Hold it and the time floats up on a string", "Playful"),
    LIQUID("Liquid", "A tube of colour that sloshes as you drag", "Playful"),
    YARN("Yarn", "A ball of yarn that unrolls as the song plays", "Playful"),
    VINE("Vine", "A stem that grows leaves, with a bud that opens", "Playful"),
    COMET("Comet", "A tail that stretches when you drag fast", "Playful"),
    DOMINOES("Dominoes", "They topple as it plays and stand up when you go back", "Playful"),
    ;

    /** One musical object in the album's colour, no scene behind it (see SimpleSeeks.kt). */
    val simple: Boolean get() = this == RIBBON || this == STRINGS || this == MELODY || this == PULSE || flat

    /** The plain line and the ones that react to the drag (see PlayfulSeeks.kt). Also counted as [simple]. */
    val flat: Boolean get() = this == LINE || playful
    val playful: Boolean get() = this == BALLOON || this == LIQUID || this == YARN || this == VINE || this == COMET || this == DOMINOES

    companion object {
        /**
         * Retired styles and the closest one still here, so a saved choice or an
         * older backup lands on the closest look instead of the default.
         */
        private val RETIRED = mapOf(
            "DREAM" to STARRY, "RIVERSIDE" to WAVE,
            "COSMIC" to STARRY, "MOUNTAIN" to AURORA, "LANTERN" to SAKURA, "AUTUMN" to SAKURA,
            // Dropped because they read as clutter in a bar this short.
            "COASTAL" to WAVE, "RUINS" to STARRY, "HIGHWAY" to SAKURA, "RAINY" to STARRY, "FIREWORKS" to SAKURA,
        )

        fun fromName(name: String?): SeekStyle? = name?.let { n -> entries.firstOrNull { it.name == n } ?: RETIRED[n] }
    }
}

/** How lively the animated seekbar and the Home card are. [speed] scales time, [amp] scales wave height. */
enum class SeekMotion(val label: String, val speed: Float, val amp: Float) {
    STILL("Still", 0f, 0.85f), CALM("Calm", 0.55f, 0.75f), NORMAL("Normal", 1f, 1f), LIVELY("Lively", 1.7f, 1.3f),
    /** Normal speed, but the pulse follows the real music (see AudioLevels). Falls back to the steady pulse when the audio can't be read. */
    REACTIVE("Reactive", 1f, 1f),
}


/** A little heavier veil than the old 0.5 so text stays easy to read over bright covers. */
const val DEFAULT_BACKGROUND_GLOW = 0.38f

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorFromArt: Boolean = true,
    val fixedColor: Int = 0xFFBD3657.toInt(),
    val blurBackground: Boolean = true,
    /** 0 = a heavy veil over the living background, 1 = almost none. [DEFAULT_BACKGROUND_GLOW] is the default look. */
    val backgroundGlow: Float = DEFAULT_BACKGROUND_GLOW,
    val pureBlack: Boolean = true,
    val seekStyle: SeekStyle = SeekStyle.WAVE,
    val seekMotion: SeekMotion = SeekMotion.NORMAL,
    /** Knob, buttons, seek bar height and the effects toggles. One json value; see [Look]. */
    val look: Look = Look(),
    /** The look before the last template change (see [PreviousLook]). About this phone only, so it is not in backups. */
    val previousLook: String? = null,
    /** Online build: no network use at all. Streaming, online search, lyrics fetching and update checks stop; the phone's music and downloads stay. */
    val offlineMode: Boolean = false,
    /**
     * The Offline / Online switch on artist, album, playlist, Artists and Albums pages. One value
     * for all of them, so moving it on one page moves it everywhere: 0 = Offline (songs on this
     * phone), 1 = Online, -1 = never chosen (Online). Hidden, and Offline, in offline mode.
     */
    val collectionSource: Int = -1,
    val readEmbeddedLyrics: Boolean = true,
    val readLrcFiles: Boolean = true,
    val lyricsPreference: LyricsPreference = LyricsPreference.EMBEDDED,
    /** Folders the user granted through the system picker, used to find .lrc files. */
    val lrcFolderUris: Set<String> = emptySet(),
    /** Look lyrics up on lrclib.net when the song has none. */
    val fetchLyricsOnline: Boolean = true,
    val onlineLyricsType: OnlineLyricsType = OnlineLyricsType.SYNCED,
    /** The online services to ask, in order. Only LRCLIB until the user adds more. */
    val lyricsProviders: List<LyricsProviderId> = LyricsProviderId.DEFAULT,
    /** Prefer lyrics timed word by word (the line fills as it is sung) over line-timed ones. */
    val wordLyrics: Boolean = true,
    /** Also replace line-synced lyrics from your own files with word-by-word ones, when a service has them. */
    val upgradeToWordLyrics: Boolean = true,
    /** Look up lyrics automatically only on Wi-Fi (or any unmetered network). Downloads you ask for always go. */
    val fetchLyricsWifiOnly: Boolean = false,
    val lyricsMissRetry: MissRetry = MissRetry.WEEK,
    /** Translate lyrics into [translateTargetLang]. Off by default: it sends the words to Google Translate. */
    val translateLyrics: Boolean = false,
    /** The language to translate into: "system" (the phone's language) or an ISO 639-1 code like "en". */
    val translateTo: String = "system",
    /** Also show each line in Latin letters, for lyrics in another script. Done on this phone, nothing sent anywhere. */
    val showRomanization: Boolean = false,
    /** Show the romanization as the main text instead of underneath the original. */
    val romanizationAsMain: Boolean = false,
    val outputMode: OutputMode = OutputMode.HI_RES,
    val replayGain: ReplayGainMode = ReplayGainMode.OFF,
    val excludedFolders: Set<String> = emptySet(),
    /** Playlists pinned to the top of the Playlists page (ids as text). */
    val pinnedPlaylists: Set<String> = emptySet(),
    /** How the Playlists page orders your playlists. */
    val playlistsOrder: PlaylistsOrder = PlaylistsOrder.RECENT,
    /** Songs shorter than this many seconds are left out of the library (ringtones, voice notes). 0 keeps everything. */
    val minSongSeconds: Int = DEFAULT_MIN_SONG_SECONDS,
    val eqEnabled: Boolean = false,
    /** Ten gains in dB, 31 Hz to 16 kHz. */
    val eqGains: List<Float> = List(10) { 0f },
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    /** An index into [REVERBS]; 0 is off. */
    val reverb: Int = 0,
    /** Extra level in dB on top of the automatic headroom, [EQ_PREAMP_MIN] to [EQ_PREAMP_MAX]. */
    val eqPreamp: Float = 0f,
    /** Curves the listener saved; the built-in ones are in [BUILTIN_EQ_PRESETS]. */
    val eqPresets: List<EqPreset> = emptyList(),
    /** Bass and treble tone in dB, [EQ_TONE_LIMIT] either way, added on top of the bands. */
    val eqBass: Float = 0f,
    val eqTreble: Float = 0f,
    /** How strong the reverb is, 1 to 10. */
    val reverbAmount: Int = 6,
    /** Loudness compressor, 0 (off) to 10. */
    val loudness: Int = 0,
    /** Headphone crossfeed: 0 off, 1 light, 2 medium, 3 strong. */
    val crossfeed: Int = 0,
    /** Stereo width 0 (mono) to 20; 10 is as recorded. */
    val stereoWidth: Int = 10,
    /** Balance -10 (left) to 10 (right). */
    val balance: Int = 0,
    val songTone: SongTone = SongTone.NORMAL,
    /** The sounds mixed with the music; empty is off. */
    val moodMix: Mix = emptyMap(),
    /** How loud they are against the song, 10 to 100; 50 is even. */
    val moodBlend: Int = 50,
    /** A mood changes the song too: its tone and its reverb. */
    val moodFeel: Boolean = true,
    /** How the song sounded before a mood changed it, see [withMood]. */
    val moodOwn: Air? = null,
    /** Zen mode: a name in [MOODS] (it picks the picture), its sounds, and how loud they are, 0 to 1. */
    val zenMood: String = ZEN_MOOD,
    val zenMix: Mix = MOODS.getValue(ZEN_MOOD),
    val zenVolume: Float = 0.7f,
    /** Each output (speaker, headphones, Bluetooth, USB) keeps its own equalizer. */
    val eqPerOutput: Boolean = false,
    /** The output the equalizer above belongs to, a key of [EQ_OUTPUTS]; "" before it is known. */
    val eqOutput: String = "",
    /** The equalizers of the other outputs, as [eqSnapshot] lines. */
    val eqByOutput: Map<String, String> = emptyMap(),
    val onboarded: Boolean = false,
    val songSort: SongSort = SongSort.TITLE,
    val sortDescending: Boolean = false,
    /** Keep playing similar songs from your library when the queue runs out. */
    val autoplay: Boolean = true,
    /** Shuffle adds a suggestion from your library after every few songs. */
    val smartShuffle: Boolean = false,
    /** Song ids kept out of mixes, shuffle-all, Smart Shuffle and autoplay. */
    val hiddenSongs: Set<String> = emptySet(),
    /** "songId:untilEpochMs": hidden like [hiddenSongs] until that time. */
    val snoozedSongs: Set<String> = emptySet(),
    /** Song ids whose plays don't shape mixes and suggestions (Stats still count them). */
    val tasteExcluded: Set<String> = emptySet(),
    /** Bring back the last queue, song and position when the app starts. */
    val resumeQueue: Boolean = true,
    /** When Kairos holds the screen awake. */
    val keepScreenOn: KeepScreenOn = KeepScreenOn.LYRICS,
    /** Sort "The Weeknd" under W and "A Day to Remember" under D. */
    val ignoreArticles: Boolean = false,
    /** Online flavor only: the tier used when [autoStreamQuality] is off. */
    val streamQuality: StreamQuality = StreamQuality.HIGH,
    /** Online flavor only: pick the tier for each song from how fast the connection is right now (see [StreamTier]). */
    val autoStreamQuality: Boolean = true,
    /** Online flavor only: the tier downloads are saved at (videos follow it: High about 720p). */
    val downloadQuality: StreamQuality = StreamQuality.HIGH,
    /** How sharp a downloaded music video is; apart from [videoQuality], which is for streaming. */
    val downloadVideoQuality: VideoQuality = VideoQuality.AUTO,
    /** Online flavor only: picture quality of videos. */
    val videoQuality: VideoQuality = VideoQuality.AUTO,
    /** Show the song's synced lyrics as subtitles over a playing video. */
    val videoSubtitles: Boolean = true,
    /** Over a playing video, fade the cover's buttons away after a few seconds. */
    val videoAutoHide: Boolean = true,
    /** Show the current synced lyric line in the mini player, in place of the artist. */
    val miniLyrics: Boolean = true,
    /** Online flavor only: use [StreamQuality.LOW] on metered (mobile) networks. */
    val dataSaverOnMobile: Boolean = true,
    /** Online flavor only: online search starts on Videos instead of Songs. */
    val searchVideosFirst: Boolean = false,
    /** Online flavor only: the Download button saves an M4A file to Music/Kairos instead of keeping it in the app. */
    val downloadToPhone: Boolean = false, // Legacy preference retained for migration compatibility.
    val downloadMode: DownloadMode = DownloadMode.AUDIO_ONLY,
    val rememberDownloadChoice: Boolean = false,
    /** Online flavor only: downloads wait for Wi-Fi (or any unmetered network). */
    val downloadWifiOnly: Boolean = false,
    /** Online flavor only: room for recently streamed songs, in MB. */
    val streamCacheMb: Int = 1024,
    /** Cut the silent stretches inside songs (long fades, gaps between live tracks). Off in Bit-perfect, which must not touch the audio. */
    val skipSilence: Boolean = false,
    /** The singer turned down, to sing along. */
    val softVocals: Boolean = false,
    /** Quiet and loud songs brought to about the same loudness, as they play. */
    val evenLoudness: Boolean = false,
    /** Soft fade at the end of a song and the start of the next, in seconds; 0 is off. See [com.skarif.kairos.playback.SongFade]. */
    val songFadeSeconds: Int = 0,
    /** Sleep timer: last minutes picked, last song count (0 = the timer counts minutes), and the fade toggle. */
    /** You in Listen together: a name, a built-in picture (online.Picture) and a colour (its number in online.Persona). */
    val myName: String = "",
    /** Counted once a day on Kairos's site (see online.DailyCount): 0 until you have been told, 1 yes, 2 no. */
    val dailyCount: Int = 0,
    val myPicture: String = "RECORD",
    val myColour: Int = 0,
    val sleepMinutes: Int = 30,
    val sleepSongs: Int = 0,
    val sleepFade: Boolean = true,
    /** Pause when the music volume is turned all the way down, and play again when it comes back. */
    val pauseOnMute: Boolean = false,
    /** Play again when headphones or a car reconnect, if they were what stopped the music. */
    val resumeOnReconnect: Boolean = false,
    /** Send listens to ListenBrainz. Needs [listenBrainzToken]; never runs in offline mode. */
    val scrobble: Boolean = false,
    /** The user's ListenBrainz token. A secret: kept out of backups. */
    val listenBrainzToken: String = "",
    /** Online results to leave out (see [ContentFilter]). */
    val hideExplicit: Boolean = false,
    val hideVideoSongs: Boolean = false,
    val hideNonMusical: Boolean = false,
    /** Two-letter country YouTube Music browses as; empty follows the phone's region. */
    val contentCountry: String = "",
    /** [LibraryCard.id]s of Library tiles switched off. */
    val hiddenLibraryCards: Set<String> = emptySet(),
) {
    val contentPrefs: ContentPrefs get() = ContentPrefs(hideExplicit, hideVideoSongs, hideNonMusical)
    val scrobbling: Boolean get() = scrobble && listenBrainzToken.isNotBlank() && !offlineMode
    val minDurationMs: Long get() = minSongSeconds.coerceIn(0, MAX_MIN_SONG_SECONDS) * 1000L
    /** The language translations go to: the phone's language, or the one picked in Settings. */
    val translateTargetLang: String
        get() = if (translateTo == "system") Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en" else translateTo
}

/** Every setting as Kairos comes. What the listener made or chose about the music itself stays, and so do folders and the ListenBrainz account. */
fun Settings.reset() = Settings(
    onboarded = onboarded, scrobble = scrobble, listenBrainzToken = listenBrainzToken,
    lrcFolderUris = lrcFolderUris, excludedFolders = excludedFolders,
    pinnedPlaylists = pinnedPlaylists, hiddenSongs = hiddenSongs, snoozedSongs = snoozedSongs, tasteExcluded = tasteExcluded,
    eqPresets = eqPresets, eqOutput = eqOutput,
    look = Look(bgImageVersion = look.bgImageVersion, fontVersion = look.fontVersion, zenSeen = look.zenSeen, news = look.news),
)

const val DEFAULT_MIN_SONG_SECONDS = 30
const val MAX_MIN_SONG_SECONDS = 180

/** When the screen is kept on. [LYRICS] is what the old "Keep screen on with lyrics" switch did when it was on. */
enum class KeepScreenOn(val label: String) {
    NEVER("Never"), LYRICS("With lyrics"), ALWAYS("While playing");

    companion object {
        /**
         * The stored mode, or, for settings saved before this had three choices, the old on/off switch:
         * on is [LYRICS], off is [NEVER]. Nothing stored at all is [LYRICS], as it always was.
         */
        fun fromStored(mode: String?, legacyLyricsSwitch: Boolean?): KeepScreenOn =
            entries.firstOrNull { it.name == mode } ?: when (legacyLyricsSwitch) { false -> NEVER; else -> LYRICS }
    }
}

/**
 * The stored minimum length in seconds, or, for settings saved before it was adjustable, the old
 * "Skip short files" switch: on was 30 seconds, off was none. Always between 0 and [MAX_MIN_SONG_SECONDS].
 */
fun minSongSecondsFrom(stored: Int?, legacySkipShort: Boolean?): Int =
    (stored ?: if (legacySkipShort == false) 0 else DEFAULT_MIN_SONG_SECONDS).coerceIn(0, MAX_MIN_SONG_SECONDS)

/** The last round of changed defaults; a backup says which one it is from. */
internal const val DEFAULTS_ROUND = 11

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(context: Context, scope: CoroutineScope) {
    private val app = context.applicationContext
    private val ds = app.dataStore

    private object K {
        val theme = stringPreferencesKey("theme")
        val colorFromArt = booleanPreferencesKey("color_from_art")
        val fixedColor = intPreferencesKey("fixed_color")
        val blur = booleanPreferencesKey("blur")
        val glow = floatPreferencesKey("bg_glow")
        val pureBlack = booleanPreferencesKey("pure_black")
        val seekStyle = stringPreferencesKey("seek_style")
        val seekMotion = stringPreferencesKey("seek_motion")
        val look = stringPreferencesKey("look")
        val previousLook = stringPreferencesKey("previous_look")
        val embedded = booleanPreferencesKey("lyrics_embedded")
        val offline = booleanPreferencesKey("offline_mode")
        val collectionSource = intPreferencesKey("collection_source")
        val lrc = booleanPreferencesKey("lyrics_lrc")
        val lyricsPref = stringPreferencesKey("lyrics_pref")
        val lrcFolders = stringSetPreferencesKey("lrc_folders")
        val fetchOnline = booleanPreferencesKey("lyrics_fetch_online")
        val onlineType = stringPreferencesKey("lyrics_online_type")
        val lyricsProviders = stringPreferencesKey("lyrics_providers")
        val wordLyrics = booleanPreferencesKey("lyrics_words")
        /** Which round of changed defaults has been applied to this install (see [applyNewDefaults]). */
        val defaultsRound = intPreferencesKey("defaults_round")
        val upgradeWords = booleanPreferencesKey("lyrics_upgrade_words")
        val fetchWifiOnly = booleanPreferencesKey("lyrics_fetch_wifi_only")
        val missRetry = stringPreferencesKey("lyrics_miss_retry")
        val translateLyrics = booleanPreferencesKey("lyrics_translate")
        val translateTo = stringPreferencesKey("lyrics_translate_to")
        val showRomanization = booleanPreferencesKey("lyrics_romanization")
        val romanizationAsMain = booleanPreferencesKey("lyrics_romanization_main")
        val output = stringPreferencesKey("output_mode")
        val replayGain = stringPreferencesKey("replay_gain")
        val excluded = stringSetPreferencesKey("excluded_folders")
        val pinnedPlaylists = stringSetPreferencesKey("pinned_playlists")
        val playlistsOrder = stringPreferencesKey("playlists_order")
        val skipShort = booleanPreferencesKey("skip_short") // legacy: read only, replaced by minSongSeconds
        val minSongSeconds = intPreferencesKey("min_song_seconds")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val eqGains = stringPreferencesKey("eq_gains")
        val bass = intPreferencesKey("bass_boost")
        val virt = intPreferencesKey("virtualizer")
        val reverb = intPreferencesKey("reverb")
        val eqPreamp = floatPreferencesKey("eq_preamp")
        val eqPresets = stringPreferencesKey("eq_presets")
        val eqBass = floatPreferencesKey("eq_bass")
        val eqTreble = floatPreferencesKey("eq_treble")
        val reverbAmount = intPreferencesKey("reverb_amount")
        val loudness = intPreferencesKey("loudness")
        val crossfeed = intPreferencesKey("crossfeed")
        val stereoWidth = intPreferencesKey("stereo_width")
        val balance = intPreferencesKey("balance")
        val songTone = stringPreferencesKey("song_tone")
        val moodMix = stringPreferencesKey("mood_mix")
        val moodBlend = intPreferencesKey("mood_blend")
        val moodFeel = booleanPreferencesKey("mood_feel")
        val moodOwn = stringPreferencesKey("mood_own")
        val zenMood = stringPreferencesKey("zen_mood")
        val zenMix = stringPreferencesKey("zen_mix")
        val zenVolume = floatPreferencesKey("zen_volume")
        val eqPerOutput = booleanPreferencesKey("eq_per_output")
        val eqOutput = stringPreferencesKey("eq_output")
        val eqByOutput = stringPreferencesKey("eq_by_output")
        val onboarded = booleanPreferencesKey("onboarded")
        val sort = stringPreferencesKey("song_sort")
        val sortDesc = booleanPreferencesKey("sort_desc")
        val autoplay = booleanPreferencesKey("autoplay")
        val smartShuffle = booleanPreferencesKey("smart_shuffle")
        val hidden = stringSetPreferencesKey("hidden_songs")
        val snoozed = stringSetPreferencesKey("snoozed_songs")
        val tasteExcluded = stringSetPreferencesKey("taste_excluded")
        val resumeQueue = booleanPreferencesKey("resume_queue")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on_lyrics") // legacy: read only, replaced by keepScreenMode
        val keepScreenMode = stringPreferencesKey("keep_screen_mode")
        val ignoreArticles = booleanPreferencesKey("ignore_articles")
        val streamQuality = stringPreferencesKey("stream_quality")
        val autoStreamQuality = booleanPreferencesKey("auto_stream_quality")
        val downloadQuality = stringPreferencesKey("download_quality")
        val downloadVideoQuality = stringPreferencesKey("download_video_quality")
        val videoQuality = stringPreferencesKey("video_quality")
        val videoSubtitles = booleanPreferencesKey("video_subtitles")
        val videoAutoHide = booleanPreferencesKey("video_auto_hide")
        val miniLyrics = booleanPreferencesKey("mini_lyrics")
        val dataSaver = booleanPreferencesKey("data_saver_mobile")
        val videosFirst = booleanPreferencesKey("search_videos_first")
        val downloadToPhone = booleanPreferencesKey("download_to_phone")
        val downloadMode = stringPreferencesKey("download_mode")
        val rememberDownloadChoice = booleanPreferencesKey("remember_download_choice")
        val downloadWifiOnly = booleanPreferencesKey("download_wifi_only")
        val streamCacheMb = intPreferencesKey("stream_cache_mb")
        val skipSilence = booleanPreferencesKey("skip_silence")
        val softVocals = booleanPreferencesKey("soft_vocals")
        val evenLoudness = booleanPreferencesKey("even_loudness")
        val songFade = intPreferencesKey("song_fade_seconds")
        val myName = stringPreferencesKey("my_name")
        val dailyCount = intPreferencesKey("daily_count")
        val myPicture = stringPreferencesKey("my_picture")
        val myColour = intPreferencesKey("my_colour")
        val sleepMinutes = intPreferencesKey("sleep_minutes")
        val sleepSongs = intPreferencesKey("sleep_songs")
        val sleepFade = booleanPreferencesKey("sleep_fade")
        val pauseOnMute = booleanPreferencesKey("pause_on_mute")
        val resumeOnReconnect = booleanPreferencesKey("resume_on_reconnect")
        val scrobble = booleanPreferencesKey("scrobble")
        val lbToken = stringPreferencesKey("listenbrainz_token")
        val hideExplicit = booleanPreferencesKey("hide_explicit")
        val hideVideoSongs = booleanPreferencesKey("hide_video_songs")
        val hideNonMusical = booleanPreferencesKey("hide_non_musical")
        val contentCountry = stringPreferencesKey("content_country")
        val hiddenCards = stringSetPreferencesKey("hidden_library_cards")
    }

    private val stored: StateFlow<Settings> = ds.data
        .map(::read)
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    /** A change shown at once, before the disk has it; null once the disk has caught up. */
    private val shown = MutableStateFlow<Settings?>(null)

    /**
     * What the app sees: a change the moment it is made, so a slider follows the finger and the sound
     * follows the slider, while the saving catches up behind.
     */
    val settings: StateFlow<Settings> = combine(stored, shown) { s, o -> o ?: s }
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    private val queued = mutableListOf<Pair<(Settings) -> Settings, CompletableDeferred<Unit>>>()
    private val writer = Mutex()

    /** Reads the stored settings directly, for decisions that must not see the defaults. */
    suspend fun load(): Settings = read(ds.data.first())

    init {
        scope.launch { applyNewDefaults(); leaveCrashingLook() }
    }

    /**
     * New defaults that should reach existing installs too, applied once per round. Round 1
     * (0.9.4.7): lyrics fetched online, word-by-word sources first (all sources on), word timing
     * preferred and upgraded to, lyrics centred, Gradient background. Round 2 (0.9.4.25): everyone
     * moves to the Kairos theme (Blur background with the Soft finish, pure black on).
     * Changing any of them afterwards sticks: a round never runs twice.
     */
    private suspend fun applyNewDefaults() {
        ds.edit { p ->
            val round = p[K.defaultsRound] ?: 0
            if (round < 1) applyRound1(p)
            if (round < 2) {
                val s = AppTemplate.KAIROS.applyTo(read(p))
                val fresh = Look()
                write(p, s.copy(blurBackground = true, look = s.look.copy(blurEffect = fresh.blurEffect, bgBlur = fresh.bgBlur, bgVeil = fresh.bgVeil, bgColor = fresh.bgColor)))
                p[K.defaultsRound] = 2
            }
            // Round 4: Stage now ships with a dark, smooth Blur background (it was flat); installs already on Stage get it too.
            if (round < 4) {
                val s = read(p)
                if (s.look.template == AppTemplate.STAGE) write(p, s.copy(blurBackground = true, look = s.look.copy(
                    background = BackgroundMode.BLUR, bgVeil = STAGE_VEIL, bgBlur = STAGE_BLUR, blurEffect = BlurEffect.SOFT,
                )))
                p[K.defaultsRound] = 4
            }
            // Round 5: leaving Stage kept its darker, softer blur on the next template. Put the default blur back
            // for anyone who isn't on Stage but still has Stage's exact values.
            if (round < 5) {
                val s = read(p)
                if (s.look.template != AppTemplate.STAGE && s.look.bgVeil == STAGE_VEIL && s.look.bgBlur == STAGE_BLUR) {
                    val fresh = Look()
                    write(p, s.copy(look = s.look.copy(bgVeil = fresh.bgVeil, bgBlur = fresh.bgBlur, blurEffect = fresh.blurEffect)))
                }
                p[K.defaultsRound] = 5
            }
            // Round 6: Meadow was replaced by Lime (AppTemplate.parse reads the old name as Lime). Set the rest of
            // Lime's look too, or its page would keep Meadow's light mode and photo player.
            if (round < 6) {
                val s = read(p)
                if (s.look.template == AppTemplate.LIME) write(p, AppTemplate.LIME.applyTo(s))
                p[K.defaultsRound] = 6
            }
            // Round 7: Stage and Mono used to put the lyrics on the left, and they stayed there on the next template.
            if (round < 7) {
                val s = read(p)
                if (s.look.lyricsAlign == LyricsAlign.LEFT) write(p, s.copy(look = s.look.copy(lyricsAlign = LyricsAlign.CENTER)))
                p[K.defaultsRound] = 7
            }
            // Round 8: the seek bar became slimmer. 64 was the old height for anyone who never set one.
            if (round < 8) {
                val s = read(p)
                if (s.look.seekHeightDp == 64) write(p, s.copy(look = s.look.copy(seekHeightDp = Look.DEFAULT_SEEK_HEIGHT)))
                p[K.defaultsRound] = 8
            }
            // Round 9: slimmer again, with the times under it. 54 was the default until now.
            if (round < 9) {
                val s = read(p)
                if (s.look.seekHeightDp == 54) write(p, s.copy(look = s.look.copy(seekHeightDp = Look.DEFAULT_SEEK_HEIGHT)))
                p[K.defaultsRound] = 9
            }
            // Round 10: 28 turned out a bit too thin.
            if (round < 10) {
                val s = read(p)
                if (s.look.seekHeightDp == 28) write(p, s.copy(look = s.look.copy(seekHeightDp = Look.DEFAULT_SEEK_HEIGHT)))
                p[K.defaultsRound] = 10
            }
            // Round 11: LRCLIB is asked first, for everyone.
            if (round < DEFAULTS_ROUND) {
                val s = read(p)
                write(p, s.copy(lyricsProviders = LyricsProviderId.lrclibFirst(s.lyricsProviders)))
                p[K.defaultsRound] = DEFAULTS_ROUND
            }
        }
    }

    /** Safety net: a template that crashed the app twice soon after it was picked gives way to the look before it. With no template to blame, whatever moves is switched off. */
    private suspend fun leaveCrashingLook() {
        val crashes = PreviousLook.recentCrashes(app)
        if (crashes.size < PreviousLook.CRASHES) return
        val now = load()
        if (!PreviousLook.keepsCrashing(PreviousLook.pickedAt(now), crashes) && !PreviousLook.keepsClosing(now, crashes)) return
        update { s ->
            when {
                PreviousLook.keepsCrashing(PreviousLook.pickedAt(s), crashes) -> PreviousLook.restore(s, afterCrash = true)
                PreviousLook.keepsClosing(s, crashes) -> PreviousLook.calm(s)
                else -> s
            }
        }
    }

    private fun applyRound1(p: MutablePreferences) {
            val s = read(p)
            write(p, s.copy(
                blurBackground = true, // the switch that shows the background at all
                fetchLyricsOnline = true,
                lyricsProviders = LyricsProviderId.DEFAULT,
                wordLyrics = true,
                upgradeToWordLyrics = true,
                onlineLyricsType = OnlineLyricsType.SYNCED,
                look = s.look.copy(lyricsAlign = LyricsAlign.CENTER, background = BackgroundMode.BLUR),
            ))
            p[K.defaultsRound] = 1
    }

    /**
     * Changes the settings. Shown at once; saved together with whatever else came in while the last
     * save was running, so a drag (dozens of changes a second) is a few writes, not a queue of them.
     * Returns once this change is on disk.
     */
    suspend fun update(change: (Settings) -> Settings) {
        val done = CompletableDeferred<Unit>()
        synchronized(queued) {
            queued += change to done
            shown.value = change(shown.value ?: stored.value)
        }
        writer.withLock {
            val batch = synchronized(queued) { queued.toList().also { queued.clear() } }
            if (batch.isNotEmpty()) {
                try {
                    val prefs = ds.edit { p -> write(p, batch.fold(read(p)) { st, (c, _) -> c(st) }) }
                    // Hand back to the stored settings once they hold this save, so nothing flickers back.
                    val landed = read(prefs)
                    withTimeoutOrNull(1000) { stored.first { it == landed } }
                    batch.forEach { it.second.complete(Unit) }
                } catch (e: Throwable) {
                    batch.forEach { it.second.completeExceptionally(e) }
                } finally {
                    synchronized(queued) { if (queued.isEmpty()) shown.value = null }
                }
            }
        }
        done.await()
    }

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            themeMode = enumOr(p[K.theme], d.themeMode),
            colorFromArt = p[K.colorFromArt] ?: d.colorFromArt,
            fixedColor = p[K.fixedColor] ?: d.fixedColor,
            blurBackground = p[K.blur] ?: d.blurBackground,
            backgroundGlow = (p[K.glow] ?: d.backgroundGlow).coerceIn(0f, 1f),
            pureBlack = p[K.pureBlack] ?: d.pureBlack,
            seekStyle = SeekStyle.fromName(p[K.seekStyle]) ?: d.seekStyle,
            seekMotion = enumOr(p[K.seekMotion], d.seekMotion),
            look = Look.fromJson(p[K.look]),
            previousLook = p[K.previousLook],
            offlineMode = p[K.offline] ?: d.offlineMode,
            collectionSource = p[K.collectionSource] ?: d.collectionSource,
            readEmbeddedLyrics = p[K.embedded] ?: d.readEmbeddedLyrics,
            readLrcFiles = p[K.lrc] ?: d.readLrcFiles,
            lyricsPreference = enumOr(p[K.lyricsPref], d.lyricsPreference),
            lrcFolderUris = p[K.lrcFolders] ?: d.lrcFolderUris,
            fetchLyricsOnline = p[K.fetchOnline] ?: d.fetchLyricsOnline,
            onlineLyricsType = enumOr(p[K.onlineType], d.onlineLyricsType),
            lyricsProviders = LyricsProviderId.decode(p[K.lyricsProviders]),
            wordLyrics = p[K.wordLyrics] ?: d.wordLyrics,
            upgradeToWordLyrics = p[K.upgradeWords] ?: d.upgradeToWordLyrics,
            fetchLyricsWifiOnly = p[K.fetchWifiOnly] ?: d.fetchLyricsWifiOnly,
            lyricsMissRetry = enumOr(p[K.missRetry], d.lyricsMissRetry),
            translateLyrics = p[K.translateLyrics] ?: d.translateLyrics,
            translateTo = p[K.translateTo] ?: d.translateTo,
            showRomanization = p[K.showRomanization] ?: d.showRomanization,
            romanizationAsMain = p[K.romanizationAsMain] ?: d.romanizationAsMain,
            outputMode = enumOr(p[K.output], d.outputMode),
            replayGain = enumOr(p[K.replayGain], d.replayGain),
            excludedFolders = p[K.excluded] ?: d.excludedFolders,
            pinnedPlaylists = p[K.pinnedPlaylists] ?: d.pinnedPlaylists,
            playlistsOrder = enumOr(p[K.playlistsOrder], d.playlistsOrder),
            minSongSeconds = minSongSecondsFrom(p[K.minSongSeconds], p[K.skipShort]),
            eqEnabled = p[K.eqEnabled] ?: d.eqEnabled,
            eqGains = p[K.eqGains]?.split(',')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 10 } ?: d.eqGains,
            bassBoost = p[K.bass] ?: d.bassBoost,
            virtualizer = p[K.virt] ?: d.virtualizer,
            reverb = (p[K.reverb] ?: d.reverb).coerceIn(REVERBS.indices),
            eqPreamp = (p[K.eqPreamp] ?: d.eqPreamp).coerceIn(EQ_PREAMP_MIN, EQ_PREAMP_MAX),
            eqPresets = decodeEqPresets(p[K.eqPresets]),
            eqBass = (p[K.eqBass] ?: d.eqBass).coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT),
            eqTreble = (p[K.eqTreble] ?: d.eqTreble).coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT),
            reverbAmount = (p[K.reverbAmount] ?: d.reverbAmount).coerceIn(1, 10),
            loudness = (p[K.loudness] ?: d.loudness).coerceIn(0, 10),
            crossfeed = (p[K.crossfeed] ?: d.crossfeed).coerceIn(0, 3),
            // Before it existed, the phone's "Wider sound" (0..10) did this: carry it over.
            stereoWidth = (p[K.stereoWidth] ?: (d.stereoWidth + (p[K.virt] ?: 0))).coerceIn(0, 20),
            balance = (p[K.balance] ?: d.balance).coerceIn(-10, 10),
            songTone = enumOr(p[K.songTone], d.songTone),
            moodMix = p[K.moodMix]?.let(::decodeMix) ?: d.moodMix,
            moodBlend = (p[K.moodBlend] ?: d.moodBlend).coerceIn(10, 100),
            moodFeel = p[K.moodFeel] ?: d.moodFeel,
            moodOwn = decodeAir(p[K.moodOwn]),
            zenMood = p[K.zenMood]?.takeIf(::isZenMood) ?: d.zenMood,
            zenMix = p[K.zenMix]?.let(::decodeMix) ?: d.zenMix,
            zenVolume = (p[K.zenVolume] ?: d.zenVolume).coerceIn(0f, 1f),
            eqPerOutput = p[K.eqPerOutput] ?: d.eqPerOutput,
            eqOutput = p[K.eqOutput] ?: d.eqOutput,
            eqByOutput = decodeEqByOutput(p[K.eqByOutput]),
            onboarded = p[K.onboarded] ?: d.onboarded,
            songSort = enumOr(p[K.sort], d.songSort),
            sortDescending = p[K.sortDesc] ?: d.sortDescending,
            autoplay = p[K.autoplay] ?: d.autoplay,
            smartShuffle = p[K.smartShuffle] ?: d.smartShuffle,
            hiddenSongs = p[K.hidden] ?: d.hiddenSongs,
            snoozedSongs = p[K.snoozed] ?: d.snoozedSongs,
            tasteExcluded = p[K.tasteExcluded] ?: d.tasteExcluded,
            resumeQueue = p[K.resumeQueue] ?: d.resumeQueue,
            keepScreenOn = KeepScreenOn.fromStored(p[K.keepScreenMode], p[K.keepScreenOn]),
            ignoreArticles = p[K.ignoreArticles] ?: d.ignoreArticles,
            streamQuality = enumOr(p[K.streamQuality], d.streamQuality),
            autoStreamQuality = p[K.autoStreamQuality] ?: d.autoStreamQuality,
            downloadQuality = enumOr(p[K.downloadQuality], d.downloadQuality),
            downloadVideoQuality = enumOr(p[K.downloadVideoQuality], d.downloadVideoQuality),
            videoQuality = enumOr(p[K.videoQuality], d.videoQuality),
            videoSubtitles = p[K.videoSubtitles] ?: d.videoSubtitles,
            videoAutoHide = p[K.videoAutoHide] ?: d.videoAutoHide,
            miniLyrics = p[K.miniLyrics] ?: d.miniLyrics,
            dataSaverOnMobile = p[K.dataSaver] ?: d.dataSaverOnMobile,
            searchVideosFirst = p[K.videosFirst] ?: d.searchVideosFirst,
            downloadToPhone = p[K.downloadToPhone] ?: d.downloadToPhone,
            downloadMode = enumOr(p[K.downloadMode], if (p[K.downloadToPhone] == true) DownloadMode.SAVE_TO_PHONE else d.downloadMode),
            rememberDownloadChoice = p[K.rememberDownloadChoice] ?: (p[K.downloadToPhone] != null),
            downloadWifiOnly = p[K.downloadWifiOnly] ?: d.downloadWifiOnly,
            streamCacheMb = p[K.streamCacheMb] ?: d.streamCacheMb,
            skipSilence = p[K.skipSilence] ?: d.skipSilence,
            softVocals = p[K.softVocals] ?: d.softVocals,
            evenLoudness = p[K.evenLoudness] ?: d.evenLoudness,
            songFadeSeconds = SongFade.clampSeconds(p[K.songFade] ?: d.songFadeSeconds),
            myName = p[K.myName] ?: d.myName,
            dailyCount = (p[K.dailyCount] ?: d.dailyCount).coerceIn(0, 2),
            myPicture = p[K.myPicture] ?: d.myPicture,
            myColour = (p[K.myColour] ?: d.myColour).coerceIn(0, 6),
            sleepMinutes = (p[K.sleepMinutes] ?: d.sleepMinutes).coerceIn(5, 180),
            sleepSongs = (p[K.sleepSongs] ?: d.sleepSongs).coerceIn(0, 20),
            sleepFade = p[K.sleepFade] ?: d.sleepFade,
            pauseOnMute = p[K.pauseOnMute] ?: d.pauseOnMute,
            resumeOnReconnect = p[K.resumeOnReconnect] ?: d.resumeOnReconnect,
            scrobble = p[K.scrobble] ?: d.scrobble,
            listenBrainzToken = p[K.lbToken] ?: d.listenBrainzToken,
            hideExplicit = p[K.hideExplicit] ?: d.hideExplicit,
            hideVideoSongs = p[K.hideVideoSongs] ?: d.hideVideoSongs,
            hideNonMusical = p[K.hideNonMusical] ?: d.hideNonMusical,
            contentCountry = ContentCountries.normalise(p[K.contentCountry]),
            hiddenLibraryCards = LibraryCards.sanitize(p[K.hiddenCards] ?: d.hiddenLibraryCards),
        )
    }

    private fun write(p: MutablePreferences, s: Settings) {
        p[K.theme] = s.themeMode.name
        p[K.colorFromArt] = s.colorFromArt
        p[K.fixedColor] = s.fixedColor
        p[K.blur] = s.blurBackground
        p[K.glow] = s.backgroundGlow.coerceIn(0f, 1f)
        p[K.pureBlack] = s.pureBlack
        p[K.seekStyle] = s.seekStyle.name
        p[K.seekMotion] = s.seekMotion.name
        p[K.look] = s.look.toJson()
        if (s.previousLook != null) p[K.previousLook] = s.previousLook else p.remove(K.previousLook)
        p[K.offline] = s.offlineMode
        p[K.collectionSource] = s.collectionSource
        p[K.embedded] = s.readEmbeddedLyrics
        p[K.lrc] = s.readLrcFiles
        p[K.lyricsPref] = s.lyricsPreference.name
        p[K.lrcFolders] = s.lrcFolderUris
        p[K.fetchOnline] = s.fetchLyricsOnline
        p[K.onlineType] = s.onlineLyricsType.name
        p[K.lyricsProviders] = LyricsProviderId.encode(s.lyricsProviders)
        p[K.wordLyrics] = s.wordLyrics
        p[K.upgradeWords] = s.upgradeToWordLyrics
        p[K.fetchWifiOnly] = s.fetchLyricsWifiOnly
        p[K.missRetry] = s.lyricsMissRetry.name
        p[K.translateLyrics] = s.translateLyrics
        p[K.translateTo] = s.translateTo
        p[K.showRomanization] = s.showRomanization
        p[K.romanizationAsMain] = s.romanizationAsMain
        p[K.output] = s.outputMode.name
        p[K.replayGain] = s.replayGain.name
        p[K.excluded] = s.excludedFolders
        p[K.pinnedPlaylists] = s.pinnedPlaylists
        p[K.playlistsOrder] = s.playlistsOrder.name
        p[K.minSongSeconds] = s.minSongSeconds.coerceIn(0, MAX_MIN_SONG_SECONDS)
        p[K.eqEnabled] = s.eqEnabled
        p[K.eqGains] = s.eqGains.joinToString(",")
        p[K.bass] = s.bassBoost
        p[K.virt] = s.virtualizer
        p[K.reverb] = s.reverb
        p[K.eqPreamp] = s.eqPreamp.coerceIn(EQ_PREAMP_MIN, EQ_PREAMP_MAX)
        p[K.eqPresets] = encodeEqPresets(s.eqPresets)
        p[K.eqBass] = s.eqBass.coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT)
        p[K.eqTreble] = s.eqTreble.coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT)
        p[K.reverbAmount] = s.reverbAmount.coerceIn(1, 10)
        p[K.loudness] = s.loudness.coerceIn(0, 10)
        p[K.crossfeed] = s.crossfeed.coerceIn(0, 3)
        p[K.stereoWidth] = s.stereoWidth.coerceIn(0, 20)
        p[K.balance] = s.balance.coerceIn(-10, 10)
        p[K.songTone] = s.songTone.name
        p[K.moodMix] = encodeMix(s.moodMix)
        p[K.moodBlend] = s.moodBlend.coerceIn(10, 100)
        p[K.moodFeel] = s.moodFeel
        p[K.moodOwn] = encodeAir(s.moodOwn)
        p[K.zenMood] = s.zenMood
        p[K.zenMix] = encodeMix(s.zenMix)
        p[K.zenVolume] = s.zenVolume.coerceIn(0f, 1f)
        p[K.eqPerOutput] = s.eqPerOutput
        p[K.eqOutput] = s.eqOutput
        p[K.eqByOutput] = encodeEqByOutput(s.eqByOutput)
        p[K.onboarded] = s.onboarded
        p[K.sort] = s.songSort.name
        p[K.sortDesc] = s.sortDescending
        p[K.autoplay] = s.autoplay
        p[K.smartShuffle] = s.smartShuffle
        p[K.hidden] = s.hiddenSongs
        p[K.snoozed] = s.snoozedSongs
        p[K.tasteExcluded] = s.tasteExcluded
        p[K.resumeQueue] = s.resumeQueue
        p[K.keepScreenMode] = s.keepScreenOn.name
        p[K.ignoreArticles] = s.ignoreArticles
        p[K.streamQuality] = s.streamQuality.name
        p[K.autoStreamQuality] = s.autoStreamQuality
        p[K.downloadQuality] = s.downloadQuality.name
        p[K.downloadVideoQuality] = s.downloadVideoQuality.name
        p[K.videoQuality] = s.videoQuality.name
        p[K.videoSubtitles] = s.videoSubtitles
        p[K.videoAutoHide] = s.videoAutoHide
        p[K.miniLyrics] = s.miniLyrics
        p[K.dataSaver] = s.dataSaverOnMobile
        p[K.videosFirst] = s.searchVideosFirst
        p[K.downloadMode] = s.downloadMode.name
        p[K.rememberDownloadChoice] = s.rememberDownloadChoice
        p[K.downloadWifiOnly] = s.downloadWifiOnly
        p[K.streamCacheMb] = s.streamCacheMb
        p[K.skipSilence] = s.skipSilence
        p[K.softVocals] = s.softVocals
        p[K.evenLoudness] = s.evenLoudness
        p[K.songFade] = s.songFadeSeconds
        p[K.myName] = s.myName
        p[K.dailyCount] = s.dailyCount
        p[K.myPicture] = s.myPicture
        p[K.myColour] = s.myColour
        p[K.sleepMinutes] = s.sleepMinutes
        p[K.sleepSongs] = s.sleepSongs
        p[K.sleepFade] = s.sleepFade
        p[K.pauseOnMute] = s.pauseOnMute
        p[K.resumeOnReconnect] = s.resumeOnReconnect
        p[K.scrobble] = s.scrobble
        p[K.lbToken] = s.listenBrainzToken
        p[K.hideExplicit] = s.hideExplicit
        p[K.hideVideoSongs] = s.hideVideoSongs
        p[K.hideNonMusical] = s.hideNonMusical
        p[K.contentCountry] = ContentCountries.normalise(s.contentCountry)
        p[K.hiddenCards] = LibraryCards.sanitize(s.hiddenLibraryCards)
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
}

/** Order of your playlists on the Playlists page (pinned ones always first). */
enum class PlaylistsOrder(val label: String) {
    RECENT("Recently made"), OLDEST("Oldest first"), AZ("A to Z"), SIZE("Most songs"), PLAYED("Recently played"),
}
