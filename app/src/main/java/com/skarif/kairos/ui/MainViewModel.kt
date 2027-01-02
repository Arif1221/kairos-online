package com.skarif.kairos.ui

import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.PreviousLook
import com.skarif.kairos.util.runCatchingCancellable
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.isRadio
import com.skarif.kairos.online.waitNotice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import com.skarif.kairos.data.splitArtists
import com.skarif.kairos.data.AlbumGroup
import com.skarif.kairos.data.Listen
import com.skarif.kairos.data.PLAY_SHOWN_MS
import com.skarif.kairos.data.isListen
import com.skarif.kairos.data.liking
import com.skarif.kairos.data.listens
import com.skarif.kairos.data.rankMixes
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import com.skarif.kairos.data.Taste
import com.skarif.kairos.data.UNKNOWN_ARTIST_KEY
import com.skarif.kairos.data.genreKey
import com.skarif.kairos.data.groupAlbums
import com.skarif.kairos.data.groupGenres
import com.skarif.kairos.data.normalize
import com.skarif.kairos.data.ContentFilter
import com.skarif.kairos.data.sortKey
import kotlinx.coroutines.flow.first
import com.skarif.kairos.data.splitGenres
import com.skarif.kairos.data.spreadShuffle
import com.skarif.kairos.data.weightedSample
import com.skarif.kairos.data.Recap
import com.skarif.kairos.data.dayPart
import com.skarif.kairos.data.parseM3u
import com.skarif.kairos.data.similarSongs
import com.skarif.kairos.data.smartShuffle
import com.skarif.kairos.data.toM3u
import com.skarif.kairos.data.yearRecap
import android.os.SystemClock
import android.app.Application
import com.skarif.kairos.data.CoverColour
import com.skarif.kairos.data.coverHue
import android.content.Intent
import android.provider.DocumentsContract
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.AlbumColors
import com.skarif.kairos.data.FolderInfo
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.reset
import com.skarif.kairos.data.SongSort
import com.skarif.kairos.data.db.FavoriteEntity
import com.skarif.kairos.data.db.PlayEventEntity
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.online.Urgency
import com.skarif.kairos.online.youtubePace
import com.skarif.kairos.online.Flavor
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.VideoState
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.playback.NowPlaying
import com.skarif.kairos.playback.SleepState
import com.skarif.kairos.playback.restoredStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.ConnectivityManager
import android.provider.OpenableColumns
import android.util.Log
import android.view.View
import androidx.compose.runtime.mutableStateOf
import androidx.media3.common.Player
import com.skarif.kairos.data.AppFont
import com.skarif.kairos.data.BACKGROUND_IMAGE_FILE
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.Backup
import com.skarif.kairos.data.CUSTOM_FONT_FILE
import com.skarif.kairos.data.FontFile
import com.skarif.kairos.data.LyricsRepository
import com.skarif.kairos.data.OnlineLyricsType
import com.skarif.kairos.data.PlaylistOps
import com.skarif.kairos.data.Scrobbler
import com.skarif.kairos.data.SearchIndex
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.librarySortKey
import com.skarif.kairos.data.playedTogether
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.online.OnlineMusic
import com.skarif.kairos.perf.PerfLog
import com.skarif.kairos.ui.motion.PlayerMotion
import com.skarif.kairos.ui.screens.hasAudioPermission
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface LyricsState {
    data object Loading : LyricsState
    data object None : LyricsState
    data class Ready(val lyrics: Lyrics) : LyricsState
}

sealed interface ScanState {
    data object Idle : ScanState
    data object Scanning : ScanState
    data class Done(val songs: Int) : ScanState
}

/** How "Sort by" reorders a playlist. */
enum class PlaylistSort(val label: String) {
    TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), NEWEST("Newest first"), OLDEST("Oldest first"), REVERSE("Reverse order"), SHUFFLE("Shuffle order"),
}

/** A list of songs shown with the album-style screen: albums, playlists and mixes. */
data class Collection(val key: String, val title: String, val subtitle: String, val songs: List<SongEntity>, val playlistId: Long? = null)

/**
 * The one way to write a count: "1 song", "2 songs", "1,204 songs". Every screen uses this, so
 * counts read the same everywhere (grouped digits, singular at one).
 */
internal fun countLabel(n: Int, singular: String, plural: String = singular + "s"): String =
    NumberFormat.getIntegerInstance().format(n) + " " + if (n == 1) singular else plural

/** One artist, after splitting "A feat. B" tags, with every song they appear on. */
data class ArtistUi(val name: String, val songs: List<SongEntity>, val albums: Int = songs.distinctBy { it.albumId }.size)

data class GenreUi(val name: String, val songs: List<SongEntity>)

data class LibraryHits(val songs: Set<Long>, val albums: Set<Long>, val artists: Set<String>, val genres: Set<String>)

/** A short message at the bottom of the screen, with Undo when the action can be undone. */
data class Notice(
    val text: String, val undo: (() -> Unit)? = null, val isError: Boolean = false, val id: Long = System.nanoTime(),
    /** How long it stays; null = the default (4 s, 6 s with Undo). */
    val durationMs: Long? = null,
    /** The same message again while it was still showing: shown once, with "×2", "×3". */
    val count: Int = 1,
    /** Stays the same while a repeat bumps [count], so the bar doesn't animate as a new message. */
    val group: Long = id,
)

data class SearchHits(
    val artists: List<ArtistUi> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val genres: List<GenreUi> = emptyList(),
)

data class PlaylistUi(val id: Long, val name: String, val songs: List<SongEntity>)

enum class StatsRange(val label: String) { WEEK("W"), MONTH("M"), YEAR("Y"), ALL("All") }
/** [name] is what a screen reader says, when [label] is too short to mean much ("D"). */
data class StatBar(val label: String, val listenedMs: Long, val name: String = label)
data class TopSong(val song: SongEntity, val plays: Int, val listenedMs: Long)
data class StatsUi(
    val totalMs: Long = 0,
    val plays: Int = 0,
    val change: String = "",
    val bars: List<StatBar> = emptyList(),
    val top: List<TopSong> = emptyList(),
    val streakDays: Int = 0,
    val uniqueSongs: Int = 0,
    val avgPerDayMs: Long = 0,
    val completedPct: Int = 0,
    /** e.g. "9 PM", the hour you most often start listening. */
    val peakHour: String = "",
    val topArtists: List<Pair<String, Long>> = emptyList(),
)

/** How long after a song starts the next songs' lyrics are fetched, and how many. */
private const val LYRICS_PREFETCH_DELAY_MS = 4_000L
private const val LYRICS_PREFETCH_AHEAD = 2
/** How long a song plays before the next one's opening is fetched. */
private const val NEXT_PREFETCH_DELAY_MS = 8_000L
/** How long a song plays with the player open before its music video is looked for. */
private const val VIDEO_LOOKUP_DELAY_MS = 2_500L

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ct = (app as PlayerApp).container
    private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
    /** For indexes that are read with `.value` (queue rows, album lookups): always kept up to date. */
    private fun <T> Flow<T>.always(initial: T) = stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val settings: StateFlow<Settings> = ct.settings.settings
    val now: StateFlow<NowPlaying> = ct.player.state
    val position: StateFlow<Long> = ct.player.position

    /** Podcast episodes: where you stopped, bookmarks, played. */
    val podcast = com.skarif.kairos.data.PodcastProgress(app)
    private val _heard = MutableStateFlow<Map<Long, List<String>>>(emptyMap())
    /** What each radio station said it was playing while you listened, newest first (this run of the app). */
    val heard: StateFlow<Map<Long, List<String>>> = _heard.asStateFlow()
    val sleep: StateFlow<SleepState> = ct.sleep.state
    val zen: com.skarif.kairos.playback.Zen get() = ct.zen
    /** A mood's sound is being made for the first time. */
    val soundMaking: StateFlow<Boolean> get() = ct.ambient.making
    /** Every song row: the library plus online songs that were played, saved or added (online flavor). */
    // Null until the database has answered, so screens can tell "still loading" from "no songs".
    private val dbSongs: StateFlow<List<SongEntity>?> = ct.db.songs().observeAll().always(null)
    private val allSongs: StateFlow<List<SongEntity>> = dbSongs.map { it.orEmpty() }.always(emptyList())
    /** Your library: local files only. Albums, artists, mixes and search are built from this. */
    /** Ids of online songs downloaded in the app (fed from [onlineUi] once it exists). */
    private val downloadedOnline = MutableStateFlow<Set<Long>>(emptySet())

    /**
     * Your library: files on this phone, plus songs downloaded in the app, so
     * Songs, Artists and Search show both. Streamed-only songs stay out.
     */
    val songs: StateFlow<List<SongEntity>> = combine(allSongs, downloadedOnline) { l, dl ->
        l.filter { !it.isOnline || it.id in dl }
    }.flowOn(Dispatchers.Default).always(emptyList())
    /** True once the database has loaded and the library really has no songs; false while loading or when it has some. */
    val libraryEmpty: StateFlow<Boolean> = combine(dbSongs, downloadedOnline) { db, dl -> db != null && db.none { !it.isOnline || it.id in dl } }
        .always(false)
    private val allEvents: StateFlow<List<PlayEventEntity>> = ct.db.playEvents().observeAll().state(emptyList())
    /** Without the quickest skips, which only [history] learns from. */
    private val events: StateFlow<List<PlayEventEntity>> = allEvents.map { l -> l.filter { it.listenedMs >= PLAY_SHOWN_MS } }.state(emptyList())
    val favorites: StateFlow<Set<Long>> = ct.db.favorites().observeIds().map { it.toSet() }.always(emptySet())

    /**
     * Song lookup by id. Shared eagerly: the queue reads it for every row, and while it was only
     * started by other screens it could still be empty when the queue opened, so every row showed
     * "Unknown" with no cover. Screens should collect [songMap] so they redraw when it fills.
     */
    private val songById: StateFlow<Map<Long, SongEntity>> = allSongs.map { l -> l.associateBy { it.id } }
        .flowOn(Dispatchers.Default).always(emptyMap())
    val songMap: StateFlow<Map<Long, SongEntity>> get() = songById
    // Everything computed from the whole listening history runs off the main thread: it
    // updates on every song change and now and then while playing.
    val playCounts: StateFlow<Map<Long, Int>> = events.map { e -> e.groupingBy { it.songId }.eachCount() }
        .flowOn(Dispatchers.Default).state(emptyMap())
    /** When each song was last played (ms), for "Recently played" on the Playlists page. */
    val lastPlayedAt: StateFlow<Map<Long, Long>> = events.map { e ->
        val m = HashMap<Long, Long>(); for (x in e) if (x.startedAt > (m[x.songId] ?: 0L)) m[x.songId] = x.startedAt; m as Map<Long, Long>
    }.flowOn(Dispatchers.Default).state(emptyMap())
    /** Podcast episodes started and not finished, last listened first (Library's Podcasts tile, Continue listening). */
    val continueEpisodes: StateFlow<List<SongEntity>> = combine(podcast.resume, songById) { ids, byId -> ids.mapNotNull { byId[it] } }
        .always(emptyList())
    /** Radio stations you hearted (Library's Your stations tile). */
    val myStations: StateFlow<List<SongEntity>> = combine(favorites, songById) { favs, byId -> favs.mapNotNull { byId[it] }.filter { it.isRadio } }
        .always(emptyList())

    /** Albums merged across MediaStore ids; see [groupAlbums]. */
    // Downloaded online songs have no real album (id 0): they'd all land in one fake album.
    val albums: StateFlow<List<AlbumGroup>> = songs.map { l -> groupAlbums(l.filterNot { it.isOnline }) }.flowOn(Dispatchers.Default).always(emptyList())
    private val albumIndex: StateFlow<Map<Long, AlbumGroup>> = albums.map { l ->
        HashMap<Long, AlbumGroup>().apply { l.forEach { g -> g.albumIds.forEach { put(it, g) } } }
    }.always(emptyMap())
    fun albumGroup(albumId: Long): AlbumGroup? = albumIndex.value[albumId]

    private val sortKey = settings.map { it.songSort to it.sortDescending }.distinctUntilChanged()
    /** A-Z keys for every song, worked out once per library change (not on every re-sort). */
    val sortKeys: StateFlow<Map<String, String>> = combine(songs, settings.map { it.ignoreArticles }.distinctUntilChanged()) { list, articles ->
        HashMap<String, String>().apply {
            list.forEach { s -> for (t in arrayOf(s.title, s.artist, s.album)) getOrPut(t) { librarySortKey(t, articles) } }
        }
    }.flowOn(Dispatchers.Default).state(emptyMap()) // built when the Library is on screen, not at app start

    /**
     * The Library's order. Off the main thread, and it only listens to play counts when sorted by
     * most played: before, every saved listen re-sorted all songs on the main thread, right as
     * the player was opening.
     */
    val sortedSongs: StateFlow<List<SongEntity>> = sortKey.flatMapLatest { (sort, _) ->
        val counts = if (sort == SongSort.MOST_PLAYED) playCounts else flowOf(emptyMap())
        combine(songs, sortKey, counts, sortKeys) { list, k, c, keys -> Triple(list, k, c) to keys }
    }.map { (t, keys) ->
        val (list, sk, counts) = t
        val (sort, desc) = sk
        // Same rule as the letter headers (see librarySortKey), so the two never disagree.
        val key: (String) -> String = { s -> keys[s] ?: librarySortKey(s) }
        val sorted = when (sort) {
            SongSort.TITLE -> list.sortedBy { key(it.title) }
            SongSort.ARTIST -> list.sortedBy { key(it.artist) }
            SongSort.ALBUM -> list.sortedWith(compareBy({ key(it.album) }, { it.track }))
            SongSort.DATE_ADDED -> list.sortedBy { it.dateAddedSec }
            SongSort.LENGTH -> list.sortedBy { it.durationMs }
            SongSort.MOST_PLAYED -> list.sortedBy { counts[it.id] ?: 0 }
        }
        val naturallyDesc = sort == SongSort.DATE_ADDED || sort == SongSort.MOST_PLAYED
        if (desc != naturallyDesc) sorted.asReversed() else sorted
    }.flowOn(Dispatchers.Default).distinctUntilChanged().state(emptyList())

    /** Just the playing song, so lists that only mark the playing row don't recompose on every play, pause or queue change. */
    val nowSongId: StateFlow<Long?> = now.map { it.songId }.distinctUntilChanged().always(null)

    /** Just "is music playing", so screens that only need that don't recompose on every queue change. */
    val isPlaying: StateFlow<Boolean> = now.map { it.isPlaying }.distinctUntilChanged().state(false)

    /**
     * The playing song, straight from the in-memory library (falling back to the database for a
     * song not indexed yet). The database lookup alone made the player show the new song
     * about 200 ms after the tap.
     */
    // A null songId while the queue still has items is a stream swap in progress, not "nothing playing".
    private val currentSongRaw: Flow<SongEntity?> = now.filter { it.songId != null || it.queueSize == 0 }.map { it.songId }.distinctUntilChanged()
        .flatMapLatest { id ->
            when {
                id == null -> flowOf(null)
                else -> songById.map { it[id] }.distinctUntilChanged().flatMapLatest { s -> if (s != null) flowOf(s) else ct.db.songs().observe(id) }
            }
        }

    /**
     * [currentSongRaw], but a "no song" that lasts under a few seconds is ignored. Switching a song
     * between its sound and its video swaps the playing item, and for the seconds that takes the
     * player reports no current song; the whole player (and the mini player) used to disappear then.
     */
    val currentSong: StateFlow<SongEntity?> = currentSongRaw
        .transformLatest { s ->
            if (s != null) emit(s) else {
                // Cleared by hand: only long enough for an open player to slide away.
                delay(if (ct.player.emptied) 450 else 4_000)
                Log.w("KairosNow", "currentSong -> null after grace: queue=${now.value.queueSize} index=${now.value.queueIndex} playing=${now.value.isPlaying} video=${now.value.videoActive}")
                emit(null)
            }
        }
        .state(null)

    /**
     * The song and its cover, loaded together. Colours must be computed from this pair:
     * combining the current song with "the latest cover" separately gave the new song the
     * previous song's cover for a moment, and that wrong colour was then cached.
     */
    private val songArt: StateFlow<Pair<SongEntity, Bitmap?>?> = currentSong
        .mapLatest { s -> s?.let { it to ct.artwork.load(it) } }
        .state(null)

    val artwork: StateFlow<Bitmap?> = songArt.map { it?.second }.state(null)

    /** The song [artwork] belongs to: what is picked by song changes with the cover, not a moment before it. */
    val artworkSong: StateFlow<Long> = songArt.map { it?.first?.id ?: 0L }.state(0L)

    /**
     * The last song's colours are remembered, so the app opens already in them. Starting in the
     * default colours and switching a moment later redrew the whole app (362 ms, measured).
     */
    private val colorCache = app.getSharedPreferences("theme_cache", Context.MODE_PRIVATE)
    private val cachedColors: AlbumColors? = colorCache.takeIf { it.contains("accent") }
        ?.let { AlbumColors(it.getInt("accent", 0), it.getInt("onAccent", 0)) }

    val albumColors: StateFlow<AlbumColors?> = songArt.transformLatest { pair ->
        // No song loaded yet (app starting): keep the remembered colours instead of resetting.
        val (song, bmp) = pair ?: return@transformLatest
        val colors = bmp?.let { ct.artwork.colorsFor(song, it) }
        emit(colors)
        if (colors != null) colorCache.edit().putInt("accent", colors.accent).putInt("onAccent", colors.onAccent).apply()
    }.state(cachedColors)

    private val lyricsInputs = settings.map {
        listOf(it.readEmbeddedLyrics, it.readLrcFiles, it.lyricsPreference, it.lrcFolderUris, it.fetchLyricsOnline, it.onlineLyricsType, it.lyricsProviders, it.wordLyrics, it.upgradeToWordLyrics)
    }.distinctUntilChanged()

    /** Bumped to load the current song's lyrics again (after clearing downloaded lyrics). */
    private val lyricsReload = MutableStateFlow(0)

    val lyrics: StateFlow<LyricsState> = combine(currentSong, lyricsInputs, lyricsReload) { s, _, _ -> s }
        .transformLatest { s ->
            if (s == null) {
                emit(LyricsState.None)
            } else {
                emit(LyricsState.Loading)
                val l = ct.lyrics.load(s, settings.value)
                emit(if (l == null) LyricsState.None else LyricsState.Ready(l))
            }
        }.state(LyricsState.Loading)

    // Lyrics are fetched as soon as a song starts, not when the lyrics page is opened, and the next
    // two songs in the queue are fetched a few seconds later, so their lyrics are ready (and on
    // screen at once) when they play. Each answer is kept (in memory, and online ones on disk),
    // so this costs one lookup per song. Only when fetching lyrics online is on, never offline.
    init {
        viewModelScope.launch {
            combine(
                currentSong.map { it?.id }.distinctUntilChanged(),
                settings.map { it.fetchLyricsOnline && !it.offlineMode }.distinctUntilChanged(),
            ) { id, on -> id to on }.collectLatest { (id, on) ->
                if (id == null || !on) return@collectLatest
                val s = settings.value
                currentSong.value?.let { cur -> runCatchingCancellable { ct.lyrics.load(cur, s) } }
                delay(LYRICS_PREFETCH_DELAY_MS)
                val n = now.value
                val upcoming = n.queue.drop(n.queuePosition + 1).take(LYRICS_PREFETCH_AHEAD).mapNotNull { songMap.value[it.songId] }
                for (song in upcoming) runCatchingCancellable { ct.lyrics.load(song, s) }
            }
        }
    }

    /**
     * The current song's lyrics translated into the language from Settings (line for line, so
     * line i translated is always line i sung), or null when translation is off, the lyrics
     * are already in that language, or the service failed. Each song is translated once and
     * kept in the app; a new download re-translates.
     */
    val lyricsTranslation: StateFlow<List<String>?> = combine(currentSong, lyrics, settings) { song, st, s -> Triple(song, st, s) }
        .transformLatest { (song, st, s) ->
            val l = (st as? LyricsState.Ready)?.lyrics
            if (song == null || l == null || !s.translateLyrics || s.offlineMode) {
                emit(null)
                return@transformLatest
            }
            val lines = l.lines.map { it.text }
            val key = lines.joinToString("\n").hashCode().toString()
            val r = withContext(Dispatchers.IO) {
                ct.translation.translate(song.id, key, lines, s.translateTargetLang)
            }
            emit(r?.lines)
        }.state(null)

    /**
     * The "Kairos moment": when the chorus first hits. A chorus repeats as a block, so look for
     * two consecutive lines that come back together later in the song; the block that repeats
     * most wins (ties: the earliest), and the moment is its first line. A lone repeated ad-lib
     * ("yeah, yeah") doesn't count. Null without synced lyrics or a clear chorus.
     */
    val chorusMs: StateFlow<Long?> = lyrics.map { st ->
        val l = (st as? LyricsState.Ready)?.lyrics?.takeIf { it.synced } ?: return@map null
        val lines = l.lines.filter { it.text.isNotBlank() }
        val key = lines.map { it.text.lowercase().filter(Char::isLetterOrDigit) }
        var best = -1; var bestCount = 0
        for (i in 0 until lines.size - 1) {
            if (lines[i].timeMs < 15_000 || key[i].length < 6) continue
            var count = 0
            for (j in i + 2 until lines.size - 1) if (key[j] == key[i] && key[j + 1] == key[i + 1]) count++
            if (count > bestCount) { best = i; bestCount = count }
        }
        if (bestCount >= 1) lines[best].timeMs else null
    }.flowOn(Dispatchers.Default).distinctUntilChanged().state(null)

    val lyricsOffset: StateFlow<Long> = currentSong
        .flatMapLatest { s -> if (s == null) flowOf(0L) else ct.lyrics.observeOffset(s.id) }
        .state(0L)

    val playlists: StateFlow<List<PlaylistUi>> = combine(
        ct.db.playlists().observeAll(), ct.db.playlists().observeAllItems(), songById,
    ) { lists, items, byId ->
        val grouped = items.groupBy { it.playlistId }
        lists.map { p -> PlaylistUi(p.id, p.name, grouped[p.id].orEmpty().sortedBy { it.position }.mapNotNull { byId[it.songId] }) }
    }.flowOn(Dispatchers.Default).state(emptyList())

    /** Artists from split tags, most songs first. Computed off the main thread. */
    val artists: StateFlow<List<ArtistUi>> = songs.map { all ->
        val acc = LinkedHashMap<String, Pair<String, MutableList<SongEntity>>>()
        for (song in all) for (a in splitArtists(song.artist)) {
            acc.getOrPut(a.lowercase()) { a to ArrayList() }.second += song
        }
        acc.values.map { (name, l) -> ArtistUi(name, l.sortedBy { it.title.lowercase() }) }.sortedBy { sortKey(it.name) }
    }.flowOn(Dispatchers.Default).always(emptyList())

    /** "Pop; Rock" counts for both, and "Hip-Hop" / "hip hop" are one genre. */
    /** Artist by normalized name, so the player can find "about the artist" without scanning. */
    val artistByKey: StateFlow<Map<String, ArtistUi>> = artists.map { l -> l.associateBy { normalize(it.name) } }
        .flowOn(Dispatchers.Default).state(emptyMap())

    val genres: StateFlow<List<GenreUi>> = songs.map { all -> groupGenres(all).map { GenreUi(it.name, it.songs) } }
        .flowOn(Dispatchers.Default).always(emptyList())

    /** Hidden songs plus songs snoozed until a time still ahead. Re-checked every few minutes. */
    private val clock: Flow<Long> = flow {
        while (true) { emit(System.currentTimeMillis()); delay(5 * 60_000L) }
    }
    val blocked: StateFlow<Set<Long>> = combine(settings, clock) { s, t ->
        s.hiddenSongs.mapNotNullTo(HashSet()) { it.toLongOrNull() } +
            s.snoozedSongs.mapNotNull { e -> e.split(':').takeIf { it.size == 2 && (it[1].toLongOrNull() ?: 0L) > t }?.get(0)?.toLongOrNull() }
    }.distinctUntilChanged().always(emptySet())
    val hiddenIds: StateFlow<Set<Long>> = settings.map { s -> s.hiddenSongs.mapNotNullTo(HashSet()) { it.toLongOrNull() } }.always(emptySet())
    val snoozedIds: StateFlow<Set<Long>> = combine(blocked, hiddenIds) { b, h -> b - h }.always(emptySet())
    val tasteExcluded: StateFlow<Set<Long>> = settings.map { s -> s.tasteExcluded.mapNotNullTo(HashSet()) { it.toLongOrNull() } }
        .distinctUntilChanged().always(emptySet())
    /** The hour, so the daylist changes through the day. */
    private val hour: Flow<Int> = clock.map { LocalTime.now().hour }.distinctUntilChanged()

    /** Real listens (30 s, or half a short song) and skips, minus songs kept out of your taste. */
    private class History(val plays: List<PlayEventEntity>, val skips: List<PlayEventEntity>, val listens: List<Listen>, val taste: Taste)
    private data class MixIn(
        val songs: List<SongEntity>, val events: List<PlayEventEntity>, val history: History, val byId: Map<Long, SongEntity>, val genres: List<GenreUi>,
    )

    /**
     * The play log is rewritten now and then while a song plays, which changes only [PlayEventEntity.listenedMs].
     * "Played together" sorts and pairs every play, and depends only on which plays there are and when they
     * started, so it is kept until that changes instead of being rebuilt on every tick.
     */
    @Volatile private var togetherMemo: Pair<Long, Map<Long, Map<Long, Float>>>? = null

    private fun togetherFor(plays: List<PlayEventEntity>): Map<Long, Map<Long, Float>> {
        var key = plays.size.toLong()
        for (e in plays) key = key * 1_000_003L + (e.songId * 31L + e.startedAt)
        togetherMemo?.let { if (it.first == key) return it.second }
        return playedTogether(plays.map { it.songId to it.startedAt }).also { togetherMemo = key to it }
    }

    private fun history(ev: List<PlayEventEntity>, byId: Map<Long, SongEntity>, favs: Set<Long>, excluded: Set<Long>): History {
        val open = ev.filter { it.songId !in excluded }
        val (plays, skips) = open.partition { it.isListen(byId[it.songId]) }
        val listens = listens(open, byId)
        val artistMs = HashMap<String, Long>()
        // A song is usually played many times: split and normalise its artists once, not once per play.
        val artistsOf = HashMap<Long, List<String>>()
        for (e in plays) {
            val song = byId[e.songId] ?: continue
            val names = artistsOf.getOrPut(e.songId) { splitArtists(song.artist).map(::normalize) }
            for (a in names) if (a != UNKNOWN_ARTIST_KEY) artistMs.merge(a, e.listenedMs, Long::plus)
        }
        val lastAt = HashMap<Long, Long>()
        plays.forEach { e -> lastAt.merge(e.songId, e.startedAt, ::maxOf) }
        return History(plays, skips, listens, Taste(
            plays.groupingBy { it.songId }.eachCount(), favs, artistMs,
            together = togetherFor(plays),
            lastPlayedAt = lastAt, liking = liking(listens, byId, System.currentTimeMillis()),
        ))
    }

    private val historyFlow: StateFlow<History> = combine(allEvents, songById, favorites, tasteExcluded) { ev, byId, favs, ex -> history(ev, byId, favs, ex) }
        .flowOn(Dispatchers.Default).always(History(emptyList(), emptyList(), emptyList(), Taste(emptyMap(), emptySet(), emptyMap())))

    // Before [mixes]: it starts at once, and may be done before a later line of this class has run.
    private val _mixesReady = MutableStateFlow(false)

    /**
     * Auto playlists. The first four show on Home; all of them are under Playlists, Smart.
     *
     * Kept for the life of the app (not only while Home is showing), so going back to Home shows
     * them at once instead of building them again. Rebuilt only when something they depend on
     * really changes: a song added or removed, a new play or skip, a favourite. The play log
     * updates every 15 s while a song plays; that alone doesn't rebuild anything.
     */
    val mixes: StateFlow<List<Collection>> = combine(
        combine(
            songs,
            events.distinctUntilChangedBy { it.size },
            historyFlow.distinctUntilChangedBy { it.plays.size to it.skips.size },
            songById, genres,
        ) { a, b, c, d, e -> MixIn(a, b, c, d, e) },
        blocked, hour, favorites,
    ) { (allSongs, ev, hist, byId, gens), block, hr, favs ->
        val all = allSongs
        // Generated mixes leave out hidden and snoozed songs; your own lists (favourites, most played) don't.
        val open = all.filter { it.id !in block }
        val plays = hist.plays
        val taste = hist.taste
        val counts = taste.plays
        val anyPlay = ev.mapTo(HashSet()) { it.songId }
        val lastAt = plays.groupBy { it.songId }.mapValues { (_, l) -> l.maxOf { it.startedAt } }
        val now = System.currentTimeMillis()
        val monthAgo = now - 30L * 24 * 3600 * 1000
        val artistMs = taste.artistMs
        // New every day, and stable within the day: each mix has its own seed, so a play being
        // saved (every 15 s) only nudges the weights instead of reshuffling every mix.
        val day = LocalDate.now().toEpochDay()
        fun rng(key: String) = Random(day * 31 + key.hashCode())
        fun pick(key: String, pool: List<SongEntity>, n: Int, w: (SongEntity) -> Double = taste::score): List<SongEntity> {
            val r = rng(key)
            return spreadShuffle(weightedSample(pool, n, r, w), r)
        }

        // Recent plays count more: a play loses half its weight every 30 days.
        val decayed = HashMap<Long, Double>()
        plays.forEach { e -> decayed.merge(e.songId, Math.pow(0.5, (now - e.startedAt) / (30.0 * 24 * 3600 * 1000)), Double::plus) }
        val mostPlayed = counts.keys
            .sortedWith(compareByDescending<Long> { counts[it] ?: 0 }.thenByDescending { decayed[it] ?: 0.0 })
            .take(50).mapNotNull { byId[it] }
        val recent = all.sortedByDescending { it.dateAddedSec }.take(50)
        // Online songs you love sit after the library's, newest saved first.
        val favourites = all.filter { it.id in favs } + byId.values.filter { it.isOnline && it.id in favs && !it.isStream }.sortedByDescending { it.dateAddedSec }
        // Loved once (3+ plays) but not played for a month. Empty until that is true.
        val forgotten = counts.filter { (id, n) -> n >= 3 && (lastAt[id] ?: 0L) < monthAgo }
            .keys.sortedByDescending { counts[it] }.take(40).mapNotNull { byId[it] }
        val onRepeat = plays.filter { it.startedAt >= monthAgo }.groupingBy { it.songId }.eachCount()
            .filter { it.value >= 3 }.entries.sortedByDescending { it.value }.take(40).mapNotNull { byId[it.key] }
        val lastPlayed = plays.sortedByDescending { it.startedAt }.map { it.songId }.distinct().take(50).mapNotNull { byId[it] }
        // Never started at all; artists you already like come up first.
        val neverPlayed = pick("never", open.filter { it.id !in anyPlay }, 60, taste::discoveryScore)
        val quick = pick("quick", open.filter { it.durationMs in 60_000..180_000 }, 40)
        val longOnes = open.filter { it.durationMs >= 6 * 60_000 }.sortedByDescending { it.durationMs }.take(40)
        // Your top artists, plus songs that share their genres: like a radio station for each.
        val topArtists = artistMs.entries.sortedByDescending { it.value }.take(3).map { it.key }
        val artistMixes = topArtists.mapNotNull { key ->
            val own = open.filter { s -> splitArtists(s.artist).any { normalize(it) == key } }
            if (own.size < 3) return@mapNotNull null
            val name = splitArtists(own.first().artist).first { normalize(it) == key }
            val genreKeys = own.flatMap { splitGenres(it.genre) }.map(::genreKey).toSet()
            val ownIds = own.mapTo(HashSet()) { it.id }
            val related = if (genreKeys.isEmpty()) emptyList()
            else open.filter { s -> s.id !in ownIds && splitGenres(s.genre).any { genreKey(it) in genreKeys } }
            val r = rng("artist:$key")
            val songs = spreadShuffle(weightedSample(own, 20, r, taste::score) + weightedSample(related, 30, r, taste::score), r)
            Collection("mix-artist:$name", "$name radio", "$name and similar songs, new every day", songs)
        }
        val genreMixes = gens.filter { it.songs.size >= 3 }.take(6).map { g ->
            val songs = pick("genre:${g.name}", g.songs.filter { it.id !in block }, 50)
            Collection("mix-genre:${g.name}", "${g.name} mix", "${countLabel(songs.size, "song")}, new every day", songs)
        }
        // daylist: what you play at this time of day, plus songs like it. Changes through the day.
        val part = dayPart(hr)
        val zone = ZoneId.systemDefault()
        val partCounts = plays.filter { dayPart(Instant.ofEpochMilli(it.startedAt).atZone(zone).hour) == part }
            .groupingBy { it.songId }.eachCount().filterKeys { it !in block }
        val daylist = if (partCounts.size < 3) emptyList() else {
            val r = rng("day:${part.name}")
            val usual = weightedSample(partCounts.keys.mapNotNull { byId[it] }, 25, r) { s -> (partCounts[s.id] ?: 1) * taste.score(s) }
            spreadShuffle(usual + similarSongs(usual.take(15), open, taste, 20, r, usual.mapTo(HashSet()) { it.id }), r)
        }
        listOfNotNull(
            Collection("daylist", "Your ${part.label} mix", "What you play around this time, changes through the day", daylist).takeIf { daylist.isNotEmpty() },
        ) + listOf(
            Collection("most", "Most played", "Your most listened songs", mostPlayed),
            Collection("recent", "Recently added", countLabel(recent.size, "song"), recent),
            Collection("favourites", "Favourites", countLabel(favourites.size, "song"), favourites),
            Collection("forgotten", "Forgotten gems", "Loved once, not played this month", forgotten),
            Collection("onrepeat", "On repeat", "Played 3+ times this month", onRepeat),
            Collection("lastplayed", "Recently played", countLabel(lastPlayed.size, "song"), lastPlayed),
            Collection("never", "Never played", "Something new from your library", neverPlayed),
            Collection("quick", "Quick hits", "Under 3 minutes", quick),
            Collection("long", "Long listens", "6 minutes or more", longOnes),
        ) + artistMixes + genreMixes
    }.flowOn(Dispatchers.Default).distinctUntilChanged().onEach { _mixesReady.value = true }.always(emptyList())

    /** False until mixes have been worked out once, so Home doesn't flash its empty message. */
    val mixesReady: StateFlow<Boolean> = _mixesReady.asStateFlow()

    /** Songs from the album you were last listening to, for the "Continue" card. */
    val continueAlbum: StateFlow<Collection?> = combine(currentSong, albumIndex) { cur, idx ->
        cur?.let { c -> idx[c.albumId]?.toCollection() }
    }.state(null)

    /** This year's recap; in January, last year's until this year has some listening. */
    val recap: StateFlow<Recap?> = combine(events, songById) { ev, byId ->
        val y = LocalDate.now().year
        yearRecap(y, ev, byId, ZoneId.systemDefault())?.takeIf { it.minutes >= 30 || LocalDate.now().monthValue > 1 }
            ?: yearRecap(y - 1, ev, byId, ZoneId.systemDefault())
    }.flowOn(Dispatchers.Default).state(null)

    /** Custom playlist covers, kept as files: playlist id -> image file. */
    private val coverDir = File(app.filesDir, "playlist-covers").apply { mkdirs() }
    private val _covers = MutableStateFlow(readCovers())
    val playlistCovers: StateFlow<Map<Long, File>> = _covers.asStateFlow()
    /** The newest file per playlist: if an old one was left behind, it must not win. */
    private fun readCovers(): Map<Long, File> =
        coverDir.listFiles().orEmpty().mapNotNull { f ->
            val id = f.nameWithoutExtension.substringBefore('-').toLongOrNull() ?: return@mapNotNull null
            val stamp = f.nameWithoutExtension.substringAfter('-', "").toLongOrNull() ?: f.lastModified()
            Triple(id, stamp, f)
        }.groupBy { it.first }.mapValues { (_, v) -> v.maxByOrNull { it.second }!!.third }

    /** Saves [bytes] (a JPEG) as playlist [id]'s cover, then drops its older files. Call off the main thread. */
    private fun writeCover(id: Long, bytes: ByteArray) {
        val fresh = File(coverDir, "$id-${System.currentTimeMillis()}.jpg")
        fresh.writeBytes(bytes)
        coverDir.listFiles().orEmpty().filter { it.name.startsWith("$id-") && it != fresh }.forEach { it.delete() }
        _covers.value = readCovers()
    }

    private fun clearCover(id: Long) {
        coverDir.listFiles().orEmpty().filter { it.name.startsWith("$id-") }.forEach { it.delete() }
        _covers.value = readCovers()
    }

    private val _statsRange = MutableStateFlow(StatsRange.WEEK)
    val statsRange: StateFlow<StatsRange> = _statsRange.asStateFlow()
    private val _selectedBar = MutableStateFlow(-1)
    val selectedBar: StateFlow<Int> = _selectedBar.asStateFlow()

    val stats: StateFlow<StatsUi> = combine(events, songById, _statsRange) { ev, byId, range -> computeStats(ev, byId, range) }
        .flowOn(Dispatchers.Default).state(StatsUi())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    /** Built once per library change, so typing never re-normalizes the whole library. */
    private val searchIndex: StateFlow<SearchIndex> = combine(songs, albums, artists, genres) { s, al, ar, ge ->
        SearchIndex(s, al, ar.map { it.name }, ge.map { it.name })
    }.flowOn(Dispatchers.Default).state(SearchIndex(emptyList())) // built when Search or the Library filter is on screen

    /** Debounced: results follow typing after a short pause instead of on every key. */
    private val typedQuery = _query.debounce { if (it.isBlank()) 0L else 120L }

    val searchResults: StateFlow<List<SongEntity>> = combine(searchIndex, typedQuery) { idx, q -> idx.songs(q, 200) }
        .flowOn(Dispatchers.Default).state(emptyList())

    /** Artists, albums and genres matching the search, names starting with it first. */
    val searchHits: StateFlow<SearchHits> = combine(typedQuery, searchIndex, artists, genres) { q, idx, ar, ge ->
        if (q.isBlank()) SearchHits() else {
            val arBy = ar.associateBy { it.name }
            val geBy = ge.associateBy { it.name }
            SearchHits(
                artists = idx.artists(q).mapNotNull { arBy[it] }.take(20),
                albums = idx.albums(q).take(20),
                genres = idx.genres(q).mapNotNull { geBy[it] }.take(12),
            )
        }
    }.flowOn(Dispatchers.Default).state(SearchHits())

    // ---------------------------------------------------------------- library filter

    private val _libraryFilter = MutableStateFlow("")
    /** Library shows only songs with this cover colour (picked in Sort); null shows all. */
    val libraryColour = MutableStateFlow<com.skarif.kairos.data.CoverColour?>(null)
    fun setLibraryFilter(q: String) { _libraryFilter.value = q }

    /** What the Library filter box matches, per tab; null when the box is empty. */
    val libraryHits: StateFlow<LibraryHits?> = combine(_libraryFilter.debounce { if (it.isBlank()) 0L else 120L }, searchIndex) { q, idx ->
        if (q.isBlank()) null
        else LibraryHits(idx.songIds(q), idx.albums(q).mapTo(HashSet()) { it.id }, idx.artists(q).toSet(), idx.genres(q).toSet())
    }.flowOn(Dispatchers.Default).state(null)

    private val _folders = MutableStateFlow<List<FolderInfo>>(emptyList())
    val folders: StateFlow<List<FolderInfo>> = _folders.asStateFlow()

    private val _scan = MutableStateFlow<ScanState>(ScanState.Idle)
    val scan: StateFlow<ScanState> = _scan.asStateFlow()

    private val backup = Backup(ct.db, ct.settings)

    /** Checked that it reads back before it replaces anything: a half-made file is worse than none. */
    private suspend fun backupJson(): String =
        backup.export(ct.db.songs().observeAll().first(), playlistCovers.value, appVersionName(), onlineUi.likesJson(), Backup.Extras(onlineUi.downloadsForBackup(), podcast.toJson(), onlineUi.importedFrom(), Backup.ownFiles(getApplication<Application>().filesDir).first, songPicks.turnedDown())).also { backup.preview(it) }

    /** Writes a backup file (favourites, playlists, history, settings) to where you picked. */
    fun backupTo(uri: Uri) {
        _backupBusy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = backupJson()
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                markBackedUp(System.currentTimeMillis())
            }.onSuccess { toast(if (Backup.ownFiles(getApplication<Application>().filesDir).second.isEmpty()) "Backup saved" else "Backup saved, without your biggest GIFs or font") }.onFailure { toast("Couldn't save the backup: ${it.message}") }
            _backupBusy.value = false
        }
    }

    private val backupPrefs get() = getApplication<Application>().getSharedPreferences("backup", Context.MODE_PRIVATE)

    private val _lastBackup = MutableStateFlow(backupPrefs.getLong("last_backup_at", 0L))
    /** When the last backup of any kind (by hand or automatic) was made; 0 when never. */
    val lastBackup: StateFlow<Long> = _lastBackup.asStateFlow()

    private fun markBackedUp(at: Long) {
        backupPrefs.edit().putLong("last_backup_at", at).apply()
        _lastBackup.value = at
    }

    /** What the last restore did, for the result sheet; null when there's nothing to show. */
    private val _restoreResult = MutableStateFlow<Backup.Result?>(null)
    val restoreResult: StateFlow<Backup.Result?> = _restoreResult.asStateFlow()
    fun dismissRestoreResult() { _restoreResult.value = null }

    private val _backupBusy = MutableStateFlow(false)
    /** A backup or restore is running: the buttons wait instead of starting a second one. */
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private fun appVersionName(): String = runCatching {
        val a = getApplication<Application>()
        a.packageManager.getPackageInfo(a.packageName, 0).versionName
    }.getOrNull() ?: ""

    /** A backup file the person picked, read and checked, waiting for them to confirm the restore. */
    class PendingRestore(val json: String, val preview: Backup.Preview)

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    /** Step one of a restore: read the file and say what is in it. Nothing changes until [confirmRestore]. */
    fun restoreFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                PendingRestore(json, backup.preview(json))
            }.onSuccess { _pendingRestore.value = it }
                .onFailure { toast("Couldn't restore: ${it.message ?: "not a Kairos backup"}") }
        }
    }

    fun cancelRestore() { _pendingRestore.value = null }

    /** A picture, GIF or font out of a backup. The file may be damaged or not from here, so it must open as what it says it is. */
    private fun restoreOwnFile(name: String, bytes: ByteArray) {
        val dir = getApplication<Application>().filesDir
        val part = File(dir, "$name.restore")
        try {
            part.writeBytes(bytes)
            val good = when {
                name == CUSTOM_FONT_FILE -> FontFile.looksLikeFont(bytes.copyOf(4))
                name == BACKGROUND_IMAGE_FILE -> BitmapFactory.Options().apply { inJustDecodeBounds = true; BitmapFactory.decodeFile(part.path, this) }.outWidth > 0
                else -> com.skarif.kairos.ui.scenes.OwnGifs.opens(part)
            }
            if (good) part.renameTo(File(dir, name))
        } finally { part.delete() }
    }

    fun confirmRestore(parts: Backup.Parts = Backup.Parts()) {
        val pending = _pendingRestore.value ?: return
        _pendingRestore.value = null
        if (!parts.any) return
        _backupBusy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val before = ct.settings.settings.value.look
                backup.restore(pending.json, ct.db.songs().observeAll().first(), hasCover = { _covers.value.containsKey(it) }, saveCover = { id, bytes ->
                    writeCover(id, bytes)
                }, parts = parts, mergeLikes = onlineUi::mergeLikes, mergePodcasts = podcast::merge, setImportedFrom = onlineUi::setImportedFrom, saveFile = ::restoreOwnFile, mergeNotForMe = songPicks::mergeTurnedDown).also {
                    _covers.value = readCovers()
                    // New numbers, so that what shows the picture, the font or a GIF reads it again.
                    if (parts.settings) {
                        ct.settings.update { s -> s.copy(look = s.look.copy(
                            bgImageVersion = maxOf(before.bgImageVersion, s.look.bgImageVersion) + 1, fontVersion = maxOf(before.fontVersion, s.look.fontVersion) + 1,
                        )) }
                        com.skarif.kairos.ui.scenes.OwnGifs.reload()
                    }
                }
            }.onSuccess { r -> _restoreResult.value = r }
                .onFailure { toast("Couldn't restore, nothing was changed: ${it.message ?: "not a Kairos backup"}") }
            _backupBusy.value = false
        }
    }

    // ---- Automatic backup: a dated file in a folder the person picked, about once a week, newest five kept.

    private val _autoFolder = MutableStateFlow(backupPrefs.getString("auto_tree", null))
    /** The folder automatic backups go to, or null when they are off. */
    val autoBackupFolder: StateFlow<String?> = _autoFolder.asStateFlow()
    private val _autoLast = MutableStateFlow(backupPrefs.getLong("auto_last", 0L))
    val autoBackupLast: StateFlow<Long> = _autoLast.asStateFlow()
    private val _autoError = MutableStateFlow<String?>(null)
    /** Why the last automatic backup failed; null when it worked (or none ran yet). */
    val autoBackupError: StateFlow<String?> = _autoError.asStateFlow()

    fun setAutoBackupFolder(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        val ok = runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }.isSuccess
        if (!ok) { notify("That folder can't be written to. Pick another"); return }
        backupPrefs.edit().putString("auto_tree", uri.toString()).apply()
        _autoFolder.value = uri.toString()
        runAutoBackup(force = true)
    }

    fun disableAutoBackup() {
        backupPrefs.edit().remove("auto_tree").apply()
        _autoFolder.value = null
    }

    fun backupToFolderNow() = runAutoBackup(force = true)

    private val _autoEvery = MutableStateFlow(backupPrefs.getInt("auto_every_days", 7))
    /** Days between automatic backups: 1, 7 or 30. */
    val autoBackupEvery: StateFlow<Int> = _autoEvery.asStateFlow()
    private val _autoKeep = MutableStateFlow(backupPrefs.getInt("auto_keep", 5))
    /** How many automatic backups stay in the folder; older ones are removed. */
    val autoBackupKeep: StateFlow<Int> = _autoKeep.asStateFlow()

    fun setAutoBackupEvery(days: Int) { backupPrefs.edit().putInt("auto_every_days", days).apply(); _autoEvery.value = days }
    fun setAutoBackupKeep(n: Int) { backupPrefs.edit().putInt("auto_keep", n).apply(); _autoKeep.value = n }

    /** One backup file in the automatic folder. */
    class FolderBackup(val name: String, val uri: Uri, val bytes: Long, val modified: Long)

    private val _folderBackups = MutableStateFlow<List<FolderBackup>>(emptyList())
    /** The backups in the automatic folder, newest first (read by [refreshFolderBackups]). */
    val folderBackups: StateFlow<List<FolderBackup>> = _folderBackups.asStateFlow()

    fun refreshFolderBackups() {
        val tree = _autoFolder.value ?: run { _folderBackups.value = emptyList(); return }
        viewModelScope.launch(Dispatchers.IO) {
            _folderBackups.value = runCatching {
                val resolver = getApplication<Application>().contentResolver
                val treeUri = Uri.parse(tree)
                val treeId = DocumentsContract.getTreeDocumentId(treeUri)
                val out = ArrayList<FolderBackup>()
                resolver.query(
                    DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId),
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    ), null, null, null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        val name = c.getString(1) ?: continue
                        if (!name.startsWith("kairos-") || !name.endsWith(".json")) continue
                        out += FolderBackup(name, DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0)), c.getLong(2), c.getLong(3))
                    }
                }
                // By date, not by name: ones made by hand are named differently.
                out.sortedByDescending { it.modified }
            }.getOrDefault(emptyList())
        }
    }

    /** Writes a fresh backup into the app's share folder and opens the share sheet (Drive, mail, chat…). */
    fun shareBackup(context: Context) {
        if (_backupBusy.value) return
        _backupBusy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = backupJson()
                val dir = File(context.cacheDir, "share").apply { mkdirs() }
                dir.listFiles()?.filter { it.name.startsWith("kairos-backup-") }?.forEach { it.delete() }
                val file = File(dir, "kairos-backup-${java.time.LocalDate.now()}.json")
                file.writeText(json)
                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", file)
                val send = Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                withContext(Dispatchers.Main) {
                    context.startActivity(Intent.createChooser(send, "Send backup").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                markBackedUp(System.currentTimeMillis())
            }.onFailure { toast("Couldn't make the backup: ${it.message}") }
            _backupBusy.value = false
        }
    }

    /** One line for the Settings list. */
    fun backupSummary(last: Long, auto: Boolean): String = when {
        last == 0L -> "Not backed up yet"
        else -> "Last backup " + android.text.format.DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString().replaceFirstChar { it.lowercase() } +
            if (auto) ", automatic" else ""
    }

    private fun runAutoBackup(force: Boolean) {
        val tree = _autoFolder.value ?: return
        if (!force && System.currentTimeMillis() - _autoLast.value < _autoEvery.value * 24L * 3600 * 1000 - 3600_000L) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = backupJson()
                val resolver = getApplication<Application>().contentResolver
                val treeUri = Uri.parse(tree)
                val treeId = DocumentsContract.getTreeDocumentId(treeUri)
                val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
                val kids = ArrayList<Pair<String, String>>()
                resolver.query(
                    DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId),
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null,
                )?.use { c -> while (c.moveToNext()) kids += c.getString(0) to c.getString(1) }
                fun delete(docId: String) = runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)) }
                // Dated to the minute and written before anything old is removed: a failed write
                // never costs a backup that was already there.
                val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))
                val name = "kairos-auto-$stamp.json"
                val doc = DocumentsContract.createDocument(resolver, parent, "application/json", name) ?: error("couldn't create the file")
                try {
                    resolver.openOutputStream(doc, "wt")!!.use { it.write(json.toByteArray()) }
                } catch (e: Exception) {
                    runCatching { DocumentsContract.deleteDocument(resolver, doc) }
                    throw e
                }
                // Newest five kept (names sort by date); the one just written is always one of them.
                kids.filter { it.second.startsWith("kairos-auto-") && it.second.endsWith(".json") }
                    .sortedByDescending { it.second }.drop(_autoKeep.value - 1).forEach { delete(it.first) }
                val at = System.currentTimeMillis()
                backupPrefs.edit().putLong("auto_last", at).apply()
                markBackedUp(at)
                _autoLast.value = at
            }.onSuccess { _autoError.value = null; refreshFolderBackups(); if (force) toast("Backed up to your folder") }
                .onFailure {
                    // Shown on the Backup page too, so a weekly backup that quietly stopped working is noticed.
                    _autoError.value = it.message ?: "The folder can't be written to"
                    if (force) toast("Couldn't back up to that folder: ${it.message}")
                }
        }
    }

    /** Deletes all listening history (Stats and the mixes built from it start over). */
    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            ct.db.playEvents().clear()
            // What Home's records learned from it, too.
            pickMixes.clear(); songPicks.forget(); newArtists.forget(); refreshPicks()
            toast("Listening history cleared")
        }
    }

    // ---------------------------------------------------------------- resume queue

    private val queueFile = File(app.filesDir, "last-queue.txt")

    private fun saveQueue() {
        val n = now.value
        // A queue that was cleared must not be back the next time the app opens.
        if (n.queue.isEmpty() && ct.player.emptied) {
            viewModelScope.launch(queueIo) { queueFile.delete(); queueIdsFile.delete(); queueIdsSaved = null }
            return
        }
        if (n.queue.isEmpty() || !settings.value.resumeQueue || ct.player.filling.value) return
        // Play order, so a shuffled queue comes back in the order you were hearing it.
        // Only the cheap values are read here; the (possibly thousands of ids) text is built off the main thread.
        val queue = n.queue
        val index = n.queuePosition
        val at = ct.player.livePositionMs() // position.value is stale while no screen watches it
        val from = playingFrom.value.orEmpty()
        viewModelScope.launch(queueIo) {
            runCatching {
                // The ids (possibly thousands) are written only when the queue changes; the 10 s saves rewrite a few bytes.
                if (queueIdsSaved !== queue) {
                    queueIdsFile.writeText(queue.joinToString(",") { it.songId.toString() })
                    queueIdsSaved = queue
                }
                queueFile.writeText("$index\n$at\n$from\n") // trailing newline keeps a blank "from" as a 3rd line
            }
        }
    }

    private val queueIdsFile = File(app.filesDir, "last-queue-ids.txt")
    private var queueIdsSaved: List<*>? = null
    /** One save at a time, so the ids file and the position file never come from different queues. */
    private val queueIo = Dispatchers.IO.limitedParallelism(1)

    private suspend fun restoreQueue() {
        if (!ct.settings.load().resumeQueue) return
        val lines = runCatching { queueFile.readLines() }.getOrNull() ?: return
        if (lines.size < 3) return
        // Every row, not just the library: streamed songs are in the queue too.
        val all = ct.db.songs().observeAll().first().associateBy { it.id }
        // Before the ids had their own file they were the 4th line.
        val idText = lines.getOrNull(3) ?: runCatching { queueIdsFile.readText() }.getOrNull() ?: return
        val ids = idText.split(',').mapNotNull { it.toLongOrNull() }
        val list = ids.mapNotNull(all::get)
        if (list.isEmpty()) return
        val (start, same) = restoredStart(ids, lines[0].toIntOrNull() ?: 0, all::containsKey)
        _playingFrom.value = lines[2].ifBlank { null }
        ct.player.restoreIfEmpty(list, start, if (same) lines[1].toLongOrNull() ?: 0L else 0L)
    }

    /** The song autoplay last added songs for, so it adds only once per "end of queue". */
    private var autoplayedAfter: Long? = null

    // ---------------------------------------------------------------- collections

    fun albumOf(albumId: Long): Collection? = albumIndex.value[albumId]?.toCollection()

    private fun AlbumGroup.toCollection(): Collection {
        val mins = songs.sumOf { it.durationMs } / 60_000
        return Collection("album:$id", title, listOfNotNull(year.takeIf { it > 0 }?.toString(), countLabel(songs.size, "song"), "$mins min").joinToString(", "), songs)
    }

    fun collection(key: String): Collection? = when {
        key.startsWith("album:") -> key.removePrefix("album:").toLongOrNull()?.let { albumOf(it) }
        key.startsWith("playlist:") -> key.removePrefix("playlist:").toLongOrNull()?.let { id ->
            playlists.value.firstOrNull { it.id == id }?.let { p -> Collection(key, p.name, countLabel(p.songs.size, "song"), p.songs, p.id) }
        }
        key.startsWith("artist:") -> key.removePrefix("artist:").let { name ->
            val l = artists.value.firstOrNull { it.name.equals(name, true) }?.songs
                ?: songs.value.filter { s -> splitArtists(s.artist).any { it.equals(name, true) } }.sortedBy { it.title.lowercase() }
            Collection(key, name, "${countLabel(l.size, "song")}, ${countLabel(l.distinctBy { it.albumId }.size, "album")}", l)
        }
        key.startsWith("genre:") -> key.removePrefix("genre:").let { name ->
            val l = genres.value.firstOrNull { genreKey(it.name) == genreKey(name) }?.songs.orEmpty()
            Collection(key, name, countLabel(l.size, "song"), l)
        }
        else -> mixes.value.firstOrNull { it.key == key }
    }

    // ---------------------------------------------------------------- stats

    private fun computeStats(ev: List<PlayEventEntity>, byId: Map<Long, SongEntity>, range: StatsRange): StatsUi {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun dayOf(e: PlayEventEntity) = Instant.ofEpochMilli(e.startedAt).atZone(zone).toLocalDate()
        val (from, prevFrom) = when (range) {
            StatsRange.WEEK -> today.minusDays(6) to today.minusDays(13)
            StatsRange.MONTH -> today.minusDays(29) to today.minusDays(59)
            StatsRange.YEAR -> today.minusMonths(11).withDayOfMonth(1) to today.minusMonths(23).withDayOfMonth(1)
            StatsRange.ALL -> LocalDate.MIN to LocalDate.MIN
        }
        val inRange = ev.filter { !dayOf(it).isBefore(from) }
        val prev = ev.filter { val d = dayOf(it); !d.isBefore(prevFrom) && d.isBefore(from) }
        val total = inRange.sumOf { it.listenedMs }
        val prevTotal = prev.sumOf { it.listenedMs }
        val change = when {
            range == StatsRange.ALL -> "${countLabel(inRange.size, "play")} in total"
            prevTotal == 0L -> countLabel(inRange.size, "play")
            else -> {
                val pct = ((total - prevTotal) * 100 / prevTotal).toInt()
                if (pct >= 0) "$pct% more than the period before" else "${-pct}% less than the period before"
            }
        }
        val loc = Locale.getDefault()
        val bars = when (range) {
            StatsRange.WEEK -> (6 downTo 0).map { back ->
                val d = today.minusDays(back.toLong())
                StatBar(d.dayOfWeek.getDisplayName(TextStyle.SHORT, loc), inRange.filter { dayOf(it) == d }.sumOf { it.listenedMs })
            }
            StatsRange.MONTH -> (3 downTo 0).map { back ->
                val end = today.minusDays(back * 7L)
                // The range is 30 days: the first bar takes the two left over, so the bars add up to the total.
                val start = if (back == 3) from else end.minusDays(6)
                StatBar("${start.dayOfMonth}/${start.monthValue}", inRange.filter { val d = dayOf(it); !d.isBefore(start) && !d.isAfter(end) }.sumOf { it.listenedMs })
            }
            StatsRange.YEAR -> (11 downTo 0).map { back ->
                val m = today.minusMonths(back.toLong())
                StatBar(
                    // Twelve bars leave room for one letter each.
                    m.month.getDisplayName(TextStyle.NARROW_STANDALONE, loc),
                    inRange.filter { val d = dayOf(it); d.year == m.year && d.month == m.month }.sumOf { it.listenedMs },
                    name = m.month.getDisplayName(TextStyle.FULL_STANDALONE, loc),
                )
            }
            StatsRange.ALL -> {
                val years = ev.map { dayOf(it).year }.distinct().sorted().takeLast(6).ifEmpty { listOf(today.year) }
                years.map { y -> StatBar("$y", ev.filter { dayOf(it).year == y }.sumOf { it.listenedMs }) }
            }
        }
        val top = inRange.groupBy { it.songId }
            .mapNotNull { (id, l) -> byId[id]?.let { TopSong(it, l.size, l.sumOf { e -> e.listenedMs }) } }
            .sortedByDescending { it.listenedMs }.take(5)
        val days = ev.mapTo(HashSet()) { dayOf(it) }
        var streak = 0
        var d = if (today in days) today else today.minusDays(1)
        while (d in days) { streak++; d = d.minusDays(1) }
        val spanDays = when (range) {
            StatsRange.ALL -> (days.minOrNull()?.let { ChronoUnit.DAYS.between(it, today) + 1 } ?: 1L)
            // Days before you first played anything don't pull the average down.
            else -> ChronoUnit.DAYS.between(maxOf(from, days.minOrNull() ?: from), today) + 1
        }.coerceAtLeast(1L)
        val peak = inRange.groupingBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).hour }.eachCount().maxByOrNull { it.value }?.key
        val peakHour = peak?.let { h -> LocalTime.of(h, 0).format(DateTimeFormatter.ofPattern("h a", loc)) } ?: ""
        val artistTime = HashMap<String, Pair<String, Long>>()
        inRange.forEach { e ->
            byId[e.songId]?.let { s ->
                splitArtists(s.artist).forEach { a ->
                    val k = normalize(a)
                    if (k != UNKNOWN_ARTIST_KEY) artistTime[k] = a to ((artistTime[k]?.second ?: 0L) + e.listenedMs)
                }
            }
        }
        return StatsUi(
            total, inRange.size, change, bars, top, streak,
            uniqueSongs = inRange.mapTo(HashSet()) { it.songId }.size,
            avgPerDayMs = total / spanDays,
            completedPct = if (inRange.isEmpty()) 0 else inRange.count { it.completed } * 100 / inRange.size,
            peakHour = peakHour,
            topArtists = artistTime.values.sortedByDescending { it.second }.take(5),
        )
    }

    fun setStatsRange(r: StatsRange) { _statsRange.value = r; _selectedBar.value = -1 }
    fun selectBar(i: Int) { _selectedBar.value = i }

    // ---------------------------------------------------------------- actions

    fun scanNow() {
        if (_scan.value == ScanState.Scanning) return
        viewModelScope.launch {
            _scan.value = ScanState.Scanning
            val s = settings.value
            val n = runCatchingCancellable { ct.scanner.scan(s.excludedFolders, s.minDurationMs) }.getOrDefault(0)
            _scan.value = ScanState.Done(n)
        }
    }

    /**
     * Add a folder picked by the user: switches it (and its subfolders) on, asks Android to index the
     * audio files in it (a folder copied over USB or by a file manager may not be indexed yet), then scans.
     */
    private val AUDIO_EXT = setOf("mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "wma", "alac", "aiff", "ape", "mka", "wv")

    fun addFolder(tree: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val docId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return@launch
            val volume = docId.substringBefore(':')
            val rel = docId.substringAfter(':', "").trim('/').let { if (it.isEmpty()) "" else "$it/" }
            val root = if (volume.equals("primary", true)) "/storage/emulated/0/" else "/storage/$volume/"
            // Every audio file under it, a few levels deep.
            val paths = ArrayList<String>()
            fun walk(id: String, depth: Int) {
                if (depth > 6 || paths.size > 5000) return
                runCatching {
                    app.contentResolver.query(
                        DocumentsContract.buildChildDocumentsUriUsingTree(tree, id),
                        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE),
                        null, null, null,
                    )?.use { c ->
                        while (c.moveToNext()) {
                            val child = c.getString(0) ?: continue
                            val mime = c.getString(1) ?: ""
                            when {
                                mime == DocumentsContract.Document.MIME_TYPE_DIR -> walk(child, depth + 1)
                                mime.startsWith("audio/") || child.substringAfterLast('.').lowercase() in AUDIO_EXT ->
                                    paths += root + child.substringAfter(':')
                            }
                        }
                    }
                }
            }
            walk(docId, 0)
            ct.settings.update { st -> st.copy(excludedFolders = st.excludedFolders.filterTo(HashSet()) { !it.startsWith(rel) }) }
            if (paths.isNotEmpty()) kotlinx.coroutines.withTimeoutOrNull(60_000) { kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
                var left = paths.size
                android.media.MediaScannerConnection.scanFile(app, paths.toTypedArray(), null) { _, _ ->
                    synchronized(paths) { if (--left == 0 && cont.isActive) cont.resumeWith(Result.success(Unit)) }
                }
            } }
            withContext(Dispatchers.Main) {
                notify(if (paths.isEmpty()) "No audio files found in that folder" else "Added ${paths.size} files from /${rel.trimEnd('/')}")
                loadFolders()
                scanNow()
            }
        }
    }

    fun loadFolders() {
        viewModelScope.launch { _folders.value = ct.scanner.listFolders(settings.value.minDurationMs) }
    }

    fun setQuery(q: String) { _query.value = q; onlineUi.setQuery(q) }

    // ---------------------------------------------------------------- online (online flavor)

    // Offline mode as snapshot state, so every screen that reads [onlineName] recomposes when it flips.
    private val offlineState = mutableStateOf(settings.value.offlineMode)
    val offline: Boolean get() = offlineState.value

    /** The streaming source's name, or null while Offline mode is on. */
    val onlineName: String? get() = if (offlineState.value) null else Flavor.online.name

    private val activeOnline: OnlineMusic? get() = if (offlineState.value) null else Flavor.online

    fun setOfflineMode(on: Boolean) {
        updateSettings { it.copy(offlineMode = on) }
        offlineState.value = on
        if (on) {
            onlineUi.setSearchOnline(false)
            notify("Offline mode on. Kairos won't use the network")
        } else notify("Back online")
    }

    /** Online songs seen this session, so they can be saved when favourited or added to a playlist. */
    private val seenOnline = ConcurrentHashMap<Long, SongEntity>()

    private val offlineFlow: StateFlow<Boolean> = settings.map { it.offlineMode }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.value.offlineMode)

    /** The songs YouTube has sent, for both lists of Home's record shelf to choose from. */
    private val pickMixes = Mixes(
        viewModelScope, File(getApplication<Application>().filesDir, "pick_mixes.json"),
        allowed = { l -> ContentFilter.songs(l, settings.value.contentPrefs) },
    )

    /** Explore, online search, network state and the stream cache. */
    val onlineUi = OnlineFeatures(app, ct, viewModelScope,
        sent = { seed, songs ->
            pickMixes.sent(seed, songs)
            // The first picks: as soon as there is something to choose from.
            if (seed != null) viewModelScope.launch(Dispatchers.Main) { if (songPicks.thin) refreshPicks() }
        },
        seen = { l -> l.forEach { seenOnline[it.id] = it } },
        offline = offlineFlow,
        notify = { notify(it) },
        saveCover = { id, bytes -> writeCover(id, bytes) },
        onSavedToPhone = {
            // Android reads a new file's length a moment after it's written; scanning at once found
            // it with no duration, the short-clip filter dropped it, and it never showed in Library.
            if (hasAudioPermission(app)) viewModelScope.launch {
                delay(2_500); scanNow()
                delay(8_000); scanNow()
            }
        },
    )

    // Keeps the screens in step when the setting changes some other way (a restored backup).
    private val offlineSync = viewModelScope.launch { offlineFlow.collect { offlineState.value = it } }

    /** Online songs only exist in Room once kept; do that before they are played or referenced. */
    private fun keepOnline(songs: List<SongEntity>) {
        val online = songs.filter { it.isOnline && it.id !in songById.value }
        if (online.isNotEmpty()) ct.scope.launch { ct.db.songs().upsertAll(online) }
    }

    private suspend fun keepOnlineIds(ids: List<Long>) {
        val rows = ids.filter { it < 0 && it !in songById.value }.mapNotNull { seenOnline[it] }
        if (rows.isNotEmpty()) ct.db.songs().upsertAll(rows)
    }

    /** Home's record shelf: songs picked for you. */
    val songPicks: SongPicks = shelfPicks("picks.json", newArtists = false)

    /** Its Explore: only artists you have never played. Made when it is opened, not before. */
    val newArtists: SongPicks = shelfPicks("new_artists.json", newArtists = true)

    private fun shelfPicks(file: String, newArtists: Boolean): SongPicks = SongPicks(
        viewModelScope, File(getApplication<Application>().filesDir, file),
        input = {
            // Straight from the database: at a cold start the flows above are still empty when Home asks.
            val byId = ct.db.songs().observeAll().first().associateBy { it.id }
            val liked = ct.db.favorites().observeIds().first().toSet()
            val h = history(ct.db.playEvents().observeAll().first(), byId, liked, tasteExcluded.value)
            PickInput(
                h.listens, byId, songs.value.ifEmpty { byId.values.filter { !it.isOnline } }, liked,
                liked + ct.db.playlists().allItems().map { it.songId } + onlineUi.downloadedIds.value, h.taste, blocked.value,
                onlineUi.likedArtists.value.mapTo(HashSet()) { normalize(it.name) },
            )
        },
        mixes = pickMixes, seen = { l -> l.forEach { seenOnline[it.id] = it } },
        newArtists = newArtists, beside = { songPicks.picks.value }, plays = { allEvents.value.size },
        home = {
            val home = withTimeoutOrNull(30_000) { onlineUi.explore.first { it !is ExploreState.Loading } }
            // Not opened yet: its rows come when it is.
            home == null || (home as? ExploreState.Ready)?.shelves.orEmpty().any { sh -> sh.items.any { it is com.skarif.kairos.online.OnlineItem.Track } }
        },
    )

    init {
        // The first picks come once you have played something: not only when Home opens again.
        viewModelScope.launch { allEvents.collect { if (it.isNotEmpty() && songPicks.thin) refreshPicks() } }
    }

    fun refreshPicks(force: Boolean = false) = songPicks.refresh(online = onlineName != null, force = force)
    fun refreshNewArtists(force: Boolean = false) = newArtists.refresh(online = onlineName != null, force = force)

    fun notForMe(song: SongEntity) {
        // Picked for you remembers it for both lists; Explore's own record goes too.
        val back = songPicks.notForMe(song)
        val backNew = if (newArtists.picks.value.songs.any { it.song.id == song.id }) newArtists.notForMe(song) else null
        val undo = { back(); backNew?.invoke(); Unit }
        notify("Less like ${song.title}", undo = undo)
    }

    /** A song played lately: when, and how often in all. */
    class Played(val song: SongEntity, val at: Long, val plays: Int)
    val lastPlayed: StateFlow<List<Played>> = combine(historyFlow, songById, blocked) { h, byId, no ->
        h.taste.lastPlayedAt.entries.sortedByDescending { it.value }.asSequence().filter { it.key !in no }
            .mapNotNull { e -> byId[e.key]?.takeIf { !it.isStream }?.let { Played(it, e.value, h.taste.plays[e.key] ?: 0) } }.take(40).toList()
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Online songs aren't in [songById] until kept; this finds them either way. */
    fun anySong(id: Long): SongEntity? = songById.value[id] ?: seenOnline[id]

    // ---------------------------------------------------------------- video (online flavor)

    /**
     * The listener asked for the picture, not just the sound. Per song and per visit: it resets
     * when the song changes, when the player closes and when the app goes to the background
     * (video costs ten times the data of a song, and nothing is looking at it then).
     */
    private fun videoPrefetchQuality(): StreamQuality {
        val s = settings.value
        val metered = getApplication<Application>()
            .getSystemService(ConnectivityManager::class.java)
            ?.isActiveNetworkMetered == true
        return com.skarif.kairos.data.StreamTier.pick(s, metered, activeOnline?.measuredBitrate())
    }

    /**
     * The request to play this song as video: the Video choice, re-armed on every song change. It is
     * only the intent; what shows is [wantsVideo], which also needs this song's video to be found.
     */
    private val videoWanted = MutableStateFlow(false)

    // Remember the user's Song/Video choice while the full player is minimized. The active
    // request is still turned off in mini-player mode so video data/decoding is not kept running
    // without a visible video surface. Reopening the player restores this preference.
    private val videoPreferred = MutableStateFlow(false)

    /** The full player is open: only then is the song's video looked for (one search per song). */
    private val playerOpen = MutableStateFlow(false)
    private val videoRetryTick = MutableStateFlow(0)
    /** The last Retry that was acted on: it is about that song, not the ones after it. */
    private var videoRetriesSeen = 0
    private var minimizeVideoGraceJob: Job? = null
    /** The song whose video already got its one automatic retry after an error. */
    private var videoRetriedFor: Long? = null
    /** The "slow connection" notice on screen, so it can be removed when playback recovers. */
    private var slowNoticeId: Long? = null

    /** Search again for [song]'s video, also when an earlier search found nothing (that answer is cached for a day). */
    fun retryVideoCheck(song: SongEntity? = null) {
        if (song != null) Flavor.online.forgetVideoMatch(song)
        videoRetryTick.value++
    }

    /** Videos that came up when searching for [song], for picking one by hand. Throws on network errors. */
    suspend fun videoChoices(song: SongEntity): List<SongEntity> {
        val online = activeOnline ?: return emptyList()
        val query = "${song.title} ${song.artist.split(',', '&').first().trim()}".trim()
        return online.search(query, OnlineKind.VIDEOS).items
            .filterIsInstance<OnlineItem.Track>()
            .map { it.song }
    }

    /** The listener picked [videoId] as [song]'s video: remember it, look again, and switch to Video once it is ready. */
    fun chooseVideo(song: SongEntity, videoId: String) {
        val online = activeOnline ?: return
        online.chooseVideo(song, videoId)
        retryVideoCheck()
        viewModelScope.launch {
            val ready = withTimeoutOrNull(8_000) {
                videoState.first { it is VideoState.Available && it.songId == song.id }
            }
            if (ready != null) setVideo(true)
        }
    }

    val videoSize = ct.player.videoSize
    val videoFirstFrame = ct.player.firstFrame

    /** Whether the playing song can be shown as a video; [VideoState.None] hides the Song/Video switch. */
    val videoState: StateFlow<VideoState> = combine(
        currentSong.distinctUntilChangedBy { it?.id },
        combine(playerOpen, videoPreferred) { open, pref -> open || pref }.distinctUntilChanged(),
        videoRetryTick,
    ) { s, active, tick -> Triple(s, active, tick) }
        .distinctUntilChanged()
        .flatMapLatest { (s, open, retries) ->
            val online = activeOnline
            if (s == null || online == null || !s.isOnline || s.isStream || !open) flowOf<VideoState>(VideoState.None)
            else flow<VideoState> {
                emit(VideoState.Checking)
                try {
                    val t0 = SystemClock.elapsedRealtime()
                    // A song you skip isn't looked up at all, unless you are watching videos.
                    val again = retries != videoRetriesSeen
                    videoRetriesSeen = retries
                    if (!videoPreferred.value && !again && !online.videoKnown(s)) delay(VIDEO_LOOKUP_DELAY_MS)
                    val id = youtubePace.at(Urgency.SOON, asked = videoPreferred.value || again) { online.videoFor(s) }
                    Log.i("KairosVideo", "timing: match ${SystemClock.elapsedRealtime() - t0} ms (${if (id != null) "found" else "none"})")
                    emit(if (id != null) VideoState.Available(s.id, id) else VideoState.Unavailable)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("KairosVideo", "video lookup failed temporarily for ${s.id}", e)
                    emit(VideoState.Error(onlineUi.describeError(e)))
                }
            }
        }
        .always(VideoState.None)

    /**
     * Showing video right now: Video was chosen AND this song's video was found. Worked out from the
     * state, never set by hand, so it can't disagree with it. (It used to be a flag flipped by two
     * jobs; when a cached "no video" answer arrived before the song-change job ran, the second job
     * switched Video back on for a song that has none: the switch stayed on Video with the sound
     * playing, the "no video" card never showed, and a song from the phone after a video got the
     * empty video layer over its cover.) A song from the phone is never video.
     */
    val wantsVideo: StateFlow<Boolean> = combine(videoWanted, videoState, now.map { it.songId }.distinctUntilChanged()) { wanted, st, id ->
        wanted && st is VideoState.Available && st.songId == id
    }.always(false)

    /**
     * Video was chosen but this song has none (or the check failed): the sound plays and the cover
     * says so, with Find video and Retry. Also worked out from the state: it clears itself when the
     * song changes, a video turns up, or the listener goes back to Audio.
     */
    val videoFellBack: StateFlow<Boolean> = combine(videoPreferred, playerOpen, videoState) { pref, open, st ->
        pref && open && (st is VideoState.Unavailable || st is VideoState.Error)
    }.always(false)

    fun setVideo(on: Boolean) {
        if (on && ct.together.blocked()) return
        if (on && videoState.value !is VideoState.Available) return
        ct.together.userAct()
        minimizeVideoGraceJob?.cancel()
        videoPreferred.value = on
        videoWanted.value = on
    }

    /** Picks the picture's quality and, unlike in Settings, shows it at once: over to the sound and back to the new stream. */
    fun switchVideoQuality(q: com.skarif.kairos.data.VideoQuality) {
        if (settings.value.videoQuality == q) return
        updateSettings { it.copy(videoQuality = q) }
        if (!wantsVideo.value) return
        val sid = now.value.songId
        viewModelScope.launch {
            withTimeoutOrNull(1_000) { settings.first { it.videoQuality == q } }
            videoWanted.value = false
            withTimeoutOrNull(3_000) { now.first { !it.videoActive } }
            if (playerOpen.value && videoPreferred.value && now.value.songId == sid) videoWanted.value = true
        }
    }

    /**
     * App sent to the background: stop the picture (no data, no decoding) but keep the listener's
     * Song/Video choice, so coming back resumes the same mode instead of silently reverting to audio.
     */
    fun pauseVideoForBackground() {
        minimizeVideoGraceJob?.cancel()
        // No stream swap: the sound keeps playing without a hiccup, only the picture is switched off.
        ct.player.setVideoRendering(false)
    }

    /** App back in front with the full player open: restore the Song/Video choice. */
    fun resumeVideoIfPreferred() {
        if (playerOpen.value) ct.player.setVideoRendering(true)
        if (playerOpen.value && videoPreferred.value) videoWanted.value = true
    }

    fun setPlayerOpen(open: Boolean) {
        playerOpen.value = open
        minimizeVideoGraceJob?.cancel()
        if (open) {
            ct.player.setVideoRendering(true)
            videoWanted.value = videoPreferred.value
        } else if (videoWanted.value) {
            // Minimised: keep the stream (swapping back to audio would pause and rebuffer the song),
            // just stop drawing and decoding the picture. Reopening the player brings it back at once.
            ct.player.setVideoRendering(false)
        }
    }

    fun attachVideo(view: View) = ct.player.attachVideo(view)
    fun detachVideo(view: View) = ct.player.detachVideo(view)

    init {
        // Keep the user's Video preference across tracks. Tracks without a match remain audio-only;
        // the next track with a valid match can automatically return to video.
        viewModelScope.launch {
            now.map { it.songId }.filterNotNull().distinctUntilChanged().collect {
                videoRetriedFor = null
                // Only with the player open: a new song while minimised starts as plain sound (no
                // picture to prepare); the Video choice comes back when the player is opened.
                if (playerOpen.value) ct.player.setVideoRendering(true)
                videoWanted.value = playerOpen.value && videoPreferred.value
            }
        }
        // Video chosen, but this song has none: a short note once per song, on top of the card on the cover.
        viewModelScope.launch {
            var toldFor: Long? = null
            videoFellBack.collect { fell ->
                val id = now.value.songId
                if (fell && id != null && id != toldFor) {
                    toldFor = id
                    val failed = videoState.value is VideoState.Error
                    notify(if (failed) "Couldn't check for a video · Playing audio" else "No video for this song · Playing audio", durationMs = 4_000)
                }
            }
        }
        // No video for this song (or the lookup failed): nothing to do here. The request stays, so the
        // stream stays audio (the switcher below only swaps to a found video), [wantsVideo] reads false
        // and [videoFellBack] true; a later "Find video" or retry that succeeds turns it into video by itself.
        ct.player.onVideoError = { why ->
            val ready = videoState.value as? VideoState.Available
            val sid = now.value.songId
            val online = activeOnline
            if (videoWanted.value && ready != null && online != null && sid != null && videoRetriedFor != sid) {
                // One quiet retry with a fresh stream address (the address may simply have expired,
                // or the network switched), going back to the song's sound in between.
                videoRetriedFor = sid
                online.forgetStream(online.videoUri(ready.videoId))
                videoWanted.value = false
                viewModelScope.launch {
                    delay(400)
                    if (playerOpen.value && videoPreferred.value && now.value.songId == sid) videoWanted.value = true
                }
            } else {
                if (videoWanted.value) notify("Couldn't play video: $why · Playing audio instead", isError = true)
                // Keep the preference, but stop retrying this track in a tight loop. The next track
                // change re-arms videoWanted and can resume video if that track has a valid match.
                videoWanted.value = false
            }
        }
        // Slow or dropped network while streaming: the same notice for a song and a video, shown
        // while it lasts and taken away as soon as playback is running again.
        ct.player.onSlowNetwork = { video ->
            val what = if (video) "video" else "song"
            if (!onlineUi.networkUp.value) notify("You're offline. The $what will carry on when you reconnect.", isError = true, durationMs = 10_000)
            else {
                val id = if (video) (videoState.value as? VideoState.Available)?.videoId else currentSong.value?.takeIf { it.isOnline && !it.isStream }?.fileName
                notify(waitNotice(id?.let { activeOnline?.waitingFor(it) }, what), durationMs = 10_000)
            }
            slowNoticeId = _notice.value?.id
        }
        ct.player.onNetworkRecovered = {
            slowNoticeId?.let { dismissNotice(it) }
            slowNoticeId = null
        }
        ct.player.onPlaybackError = { title, why, skipped ->
            val prefix = if (!title.isNullOrBlank()) "Couldn't play \"$title\"" else "Couldn't play song"
            val suffix = if (skipped) " · Skipping" else ""
            notify("$prefix: $why$suffix", isError = true)
            ct.together.playbackFailed()
        }
        ct.together.lookup = ::anySong
        // A friend switched audio/video: take the same one (shown once this phone finds the video, with the player open).
        ct.together.videoSwitch = { on -> minimizeVideoGraceJob?.cancel(); videoPreferred.value = on; videoWanted.value = on }
        viewModelScope.launch { ct.together.notices.collect { notify(it) } }
        ct.remote.lookup = ::anySong
        ct.remote.keep = { list -> list.filter { it.id !in songById.value }.let { if (it.isNotEmpty()) ct.db.songs().upsertAll(it) } }
        viewModelScope.launch { ct.remote.notices.collect { notify(it) } }
        ct.together.persona = { settings.value.let { s -> com.skarif.kairos.online.Persona("", s.myName, com.skarif.kairos.online.Picture.entries.firstOrNull { it.name == s.myPicture } ?: com.skarif.kairos.online.Picture.RECORD, s.myColour) } }
        viewModelScope.launch { settings.map { Triple(it.myName, it.myPicture, it.myColour) }.distinctUntilChanged().drop(1).collect { ct.together.personaChanged() } }
        // In a room, what the PC does here counts as your own tap.
        ct.remote.mayAct = { if (ct.together.blocked()) false else { ct.together.userAct(); true } }
        ct.remote.skip = { forward -> if (forward) next() else previous() }
        ct.remote.isLiked = { it in favorites.value }
        ct.remote.like = { song, on -> if ((song.id in favorites.value) != on) toggleFavorite(song.id) }
        viewModelScope.launch { favorites.collect { ct.remote.heartChanged() } }
        // Keeps what plays in step with what was asked. Prepare a short video range while audio
        // continues, then swap. A failed prefetch is non-fatal: normal streaming remains the fallback.
        viewModelScope.launch {
            combine(videoWanted, videoState, now.map { it.videoActive }.distinctUntilChanged()) { wanted, st, active -> Triple(wanted, st, active) }
                .collectLatest { (wanted, st, active) ->
                    val online = activeOnline ?: return@collectLatest
                    val song = currentSong.value ?: return@collectLatest
                    // An answer for the song before this one must not turn this one into its video.
                    if (wanted && active && st is VideoState.Checking) return@collectLatest
                    val target = wanted && st is VideoState.Available && st.songId == now.value.songId && st.songId == song.id
                    when {
                        target && !active -> {
                            val quality = videoPrefetchQuality()
                            val t0 = SystemClock.elapsedRealtime()
                            try {
                                val prefetched = withTimeoutOrNull(6_000) {
                                    online.prefetchVideo(getApplication(), song, quality)
                                    true
                                } ?: false
                                if (!prefetched) Log.w("KairosVideo", "startup prefetch timed out; falling back to streaming")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w("KairosVideo", "startup prefetch failed; falling back to streaming", e)
                            }
                            // Do not switch if the user turned video off or changed songs while prefetching.
                            Log.i("KairosVideo", "timing: prefetch ${SystemClock.elapsedRealtime() - t0} ms")
                            if (videoWanted.value && now.value.songId == song.id) {
                                val ready = videoState.value as? VideoState.Available
                                if (ready?.songId == song.id) {
                                    val swapAt = SystemClock.elapsedRealtime()
                                    ct.player.swapStream(online.videoUri(ready.videoId))
                                    // Diagnostics: from the swap to the first picture.
                                    viewModelScope.launch {
                                        withTimeoutOrNull(20_000) { videoFirstFrame.first { it } }
                                        Log.i("KairosVideo", "timing: swap to first frame ${SystemClock.elapsedRealtime() - swapAt} ms")
                                    }
                                }
                            }
                        }
                        !target && active -> ct.player.swapStream(online.mediaUri(song))
                        // You watch videos, but not this moment: resolve the stream now (no video bytes), so
                        // coming back to the picture skips the slow lookup.
                        videoPreferred.value && !wanted && !active && st is VideoState.Available && st.songId == song.id -> runCatchingCancellable {
                            youtubePace.at(Urgency.SOON) { online.prefetchVideoMetadata(song, videoPrefetchQuality()) }
                        }
                    }
                }
        }

        // Prepares the next song: its video only while you watch videos. Finding a video takes about ten requests,
        // three times what its sound takes, so songs heard without the picture go without.
        viewModelScope.launch {
            now.map { n -> n.queue.getOrNull(n.queuePosition + 1)?.songId }
                .distinctUntilChanged()
                .collectLatest { nextId ->
                    val online = activeOnline ?: return@collectLatest
                    val id = nextId ?: return@collectLatest
                    val song = anySong(id) ?: songById.first { it.containsKey(id) }[id] ?: return@collectLatest
                    if (!song.isOnline || song.isStream) return@collectLatest
                    if (videoPreferred.value) try {
                        youtubePace.at(Urgency.SOON) { online.prefetchVideoMetadata(song, videoPrefetchQuality()) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d("KairosVideo", "next-track metadata prefetch skipped: ${e.message}")
                    }
                    // Then the opening bytes, once this song has played a little (a quick skip fetches nothing):
                    // its video when you watch videos, otherwise its sound. Either way the next song starts at once.
                    delay(NEXT_PREFETCH_DELAY_MS)
                    try {
                        youtubePace.at(Urgency.SOON) {
                            if (videoPreferred.value) online.prefetchVideo(getApplication(), song, videoPrefetchQuality())
                            else online.prefetchAudio(getApplication(), song, videoPrefetchQuality())
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d("KairosVideo", "next-track prefetch skipped: ${e.message}")
                    }
                }
        }
    }

    private val _playingFrom = MutableStateFlow<String?>(null)
    /** "Playing from" label for the player: the album, playlist or screen the queue came from. */
    val playingFrom: StateFlow<String?> = _playingFrom.asStateFlow()

    /** Clears what's playing (the mini player goes away), with Undo. */
    fun clearPlaying() {
        val undo = ct.player.clear() ?: return
        val from = _playingFrom.value
        _playingFrom.value = null
        notify("Cleared what was playing") { _playingFrom.value = from; undo() }
    }

    fun play(list: List<SongEntity>, index: Int, from: String? = null) { if (ct.remote.play(list, index)) return; ct.together.userControl(); keepOnline(list); _playingFrom.value = from; ct.player.play(list, index) }

    /** Song radio: this song, then similar songs from your library. */
    /**
     * Song radio: the song, then 50 that fit it, closest first and widening out (see similarSongs).
     * Autoplay keeps it going when those run out.
     */
    fun startRadio(song: SongEntity) {
        if (song.isStream) return play(listOf(song), 0, from = song.album)
        val alreadyPlaying = now.value.songId == song.id
        if (song.isOnline) {
            if (!alreadyPlaying) {
                play(listOf(song), 0, from = "${song.title} radio")
            } else {
                _playingFrom.value = "${song.title} radio"
                notify("Loading ${song.title} radio…")
            }
            viewModelScope.launch {
                val playedIds = if (alreadyPlaying) now.value.queue.take(now.value.queuePosition + 1).map { it.songId }.toSet() else emptySet()
                val mix = onlineUi.radio(song)
                val more = withContext(Dispatchers.Default) {
                    rankMixes(listOf(mix), historyFlow.value.taste, 50, setOf(SongMatch.titleKey(song.title)), blocked.value + playedIds + song.id)
                }
                if (more.isEmpty()) {
                    notify(if (onlineUi.networkUp.value) "Couldn't load radio for ${song.title}" else "Radio needs a connection")
                } else if (now.value.songId == song.id) {
                    keepOnline(more)
                    if (alreadyPlaying) ct.player.clearUpcoming()
                    ct.player.append(more)
                    if (alreadyPlaying) notify("Queue updated with ${countLabel(more.size, "radio song")}")
                }
            }
            return
        }
        val queuedIds = if (alreadyPlaying) now.value.queue.map { it.songId }.toSet() else emptySet()
        val more = similarSongs(listOf(song), songs.value, historyFlow.value.taste, 50, Random.Default, blocked.value + queuedIds, drift = true)
        if (alreadyPlaying) {
            _playingFrom.value = "${song.title} radio"
            ct.player.clearUpcoming()
            ct.player.append(more)
            notify("Queue updated with ${countLabel(more.size, "radio song")}")
        } else {
            play(listOf(song) + more, 0, from = "${song.title} radio")
        }
    }

    fun setSpeed(v: Float) { ct.player.setSpeed(v) }
    fun setKey(steps: Int) { ct.player.setKey(steps) }
    /**
     * Shuffles with artists spread out, then plays that order with the player's own shuffle off.
     * The queue shows exactly what will play, and play next / reorder keep working.
     */
    fun shuffle(list: List<SongEntity>, smart: Boolean = settings.value.smartShuffle, from: String? = null) {
        if (list.isEmpty()) return
        val r = Random.Default
        val order = if (smart) smartShuffle(list, songs.value, historyFlow.value.taste, r, blocked.value) else spreadShuffle(list, r)
        if (ct.remote.play(order, 0)) return
        ct.together.userControl()
        _playingFrom.value = from
        keepOnline(order)
        ct.player.play(order, 0)
    }

    /** Shuffle the whole library (or a big list), leaving out hidden and snoozed songs. */
    /**
     * The dock's play button with nothing loaded: something picked for you. The mix for this time of
     * day when there is one, else your library shuffled by taste (Smart shuffle), else the online Quick picks.
     * False when there is nothing at all.
     */
    fun playForYou(): Boolean {
        val day = mixes.value.firstOrNull { it.key == "daylist" }?.songs.orEmpty()
        if (day.size >= 8) { shuffle(day, smart = true, from = mixes.value.first { it.key == "daylist" }.title); return true }
        val all = songs.value.filter { it.id !in blocked.value }
        if (all.isEmpty()) {
            // Someone who only streams has no songs here: Home's Quick picks, or any mix there is.
            val picks = if (settings.value.offlineMode) emptyList() else
                (onlineUi.explore.value as? com.skarif.kairos.ui.ExploreState.Ready)?.shelves?.firstOrNull { it.style == com.skarif.kairos.ui.ShelfStyle.PICKS }
                    ?.items?.filterIsInstance<com.skarif.kairos.online.OnlineItem.Track>()?.map { it.song }.orEmpty().filter { it.id !in blocked.value }
            if (picks.isNotEmpty()) { play(picks.shuffled(), 0, "Quick picks"); return true }
            val mix = mixes.value.maxByOrNull { it.songs.size }?.takeIf { it.songs.isNotEmpty() } ?: return false
            shuffle(mix.songs, smart = true, from = mix.title)
            return true
        }
        shuffle(all, smart = true, from = "Picked for you")
        return true
    }

    fun shuffleAll(list: List<SongEntity>, from: String? = "Your library") = shuffle(list.filter { it.id !in blocked.value }.ifEmpty { list }, smart = false, from = from)

    // ---------------------------------------------------------------- hide, snooze, taste

    fun setHidden(songId: Long, hidden: Boolean) {
        updateSettings { s -> s.copy(hiddenSongs = if (hidden) s.hiddenSongs + "$songId" else s.hiddenSongs - "$songId") }
        if (hidden) notify("Hidden from mixes and autoplay") { setHidden(songId, false) }
    }

    /** Keeps a song out of mixes and autoplay for [days] days. */
    fun snooze(songId: Long, days: Int = 30) {
        updateSettings { s ->
            val until = System.currentTimeMillis() + days * 24L * 3600 * 1000
            s.copy(snoozedSongs = s.snoozedSongs.filterNot { it.startsWith("$songId:") }.toSet() + "$songId:$until")
        }
        notify("Snoozed for $days days") { unsnooze(songId) }
    }

    fun unsnooze(songId: Long) = updateSettings { s -> s.copy(snoozedSongs = s.snoozedSongs.filterNot { it.startsWith("$songId:") }.toSet()) }

    fun setTasteExcluded(songId: Long, excluded: Boolean) = updateSettings { s ->
        s.copy(tasteExcluded = if (excluded) s.tasteExcluded + "$songId" else s.tasteExcluded - "$songId")
    }

    fun clearHiddenAndSnoozed() = updateSettings { it.copy(hiddenSongs = emptySet(), snoozedSongs = emptySet()) }
    fun clearTasteExclusions() = updateSettings { it.copy(tasteExcluded = emptySet()) }

    // ---------------------------------------------------------------- playlist tools

    fun renamePlaylist(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { ct.db.playlists().rename(id, name.trim()) }
    }

    /** Saves [edit] of the whole saved list (second argument: the ids on screen); [message] comes with an Undo. */
    private fun editPlaylist(p: PlaylistUi, message: String?, edit: (full: List<Long>, shown: Set<Long>) -> List<Long>) {
        viewModelScope.launch {
            val dao = ct.db.playlists()
            val before = dao.songIds(p.id)
            dao.replaceSongs(p.id, edit(before, p.songs.mapTo(HashSet()) { it.id }))
            if (message != null) notify(message) { viewModelScope.launch { dao.replaceSongs(p.id, before) } }
        }
    }

    fun removeFromPlaylist(id: Long, index: Int) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        if (index !in p.songs.indices) return
        editPlaylist(p, "Removed ${p.songs[index].title} from ${p.name}") { full, shown -> PlaylistOps.removeShown(full, shown, setOf(index)) }
    }

    /** Reorders a whole playlist; Undo brings the old order back. */
    fun sortPlaylist(id: Long, by: PlaylistSort) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        val before = p.songs.map { it.id }
        val ci = String.CASE_INSENSITIVE_ORDER
        val sorted = when (by) {
            PlaylistSort.TITLE -> p.songs.sortedWith(compareBy<SongEntity, String>(ci) { it.title })
            PlaylistSort.ARTIST -> p.songs.sortedWith(compareBy<SongEntity, String>(ci) { it.artist }.thenBy(ci) { it.title })
            PlaylistSort.ALBUM -> p.songs.sortedWith(compareBy<SongEntity, String>(ci) { it.album }.thenBy { it.track })
            PlaylistSort.NEWEST -> p.songs.sortedByDescending { it.dateAddedSec }
            PlaylistSort.OLDEST -> p.songs.sortedBy { it.dateAddedSec }
            PlaylistSort.REVERSE -> p.songs.reversed()
            PlaylistSort.SHUFFLE -> p.songs.shuffled()
        }.map { it.id }
        if (sorted == before) return
        editPlaylist(p, "${p.name}: ${by.label.lowercase()}") { full, shown -> PlaylistOps.reorderShown(full, shown, sorted) }
    }

    /** Keeps each song's first place in the playlist and drops the repeats. */
    fun removePlaylistDuplicates(id: Long) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        val repeats = p.songs.size - p.songs.distinctBy { it.id }.size
        if (repeats == 0) { notify("No duplicates in ${p.name}"); return }
        editPlaylist(p, "Removed $repeats duplicates from ${p.name}") { full, _ -> full.distinct() }
    }

    fun duplicatePlaylist(id: Long) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val newId = ct.db.playlists().create("${p.name} copy", ct.db.playlists().songIds(id))
            // The copy keeps the cover too.
            _covers.value[id]?.let { f -> withContext(Dispatchers.IO) { runCatching { writeCover(newId, f.readBytes()) } } }
        }
        notify("Duplicated ${p.name}")
    }

    fun moveInPlaylist(id: Long, from: Int, to: Int) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        if (from !in p.songs.indices || to !in p.songs.indices || from == to) return
        val ids = p.songs.map { it.id }.toMutableList().apply { add(to, removeAt(from)) }
        editPlaylist(p, null) { full, shown -> PlaylistOps.reorderShown(full, shown, ids) }
    }

    /** Copies the picked image into app storage, scaled down, as the playlist's cover. */
    fun setPlaylistCover(id: Long, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            runCatching {
                // Decode at a sensible size (a 50 MP photo would run out of memory) and turn it the way the camera held it.
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1440) sample *= 2
                val raw = ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: error("unreadable image")
                val orientation = ctx.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
                val m = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
                }
                val src = if (m.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                val side = minOf(src.width, src.height)
                val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
                val out = 720.coerceAtMost(side)
                val scaled = Bitmap.createScaledBitmap(square, out, out, true)
                val bytes = ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
                // The new file is written before the old ones go, under a new name so screens that cached the old image reload it.
                writeCover(id, bytes)
            }.onFailure { toast("Couldn't use that image") }
        }
    }

    fun removePlaylistCover(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            clearCover(id)
        }
    }

    fun exportPlaylist(id: Long, uri: Uri) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(toM3u(p.songs).toByteArray()) }
            }.onSuccess { toast("Saved ${p.name} (${countLabel(p.songs.size, "song")})") }.onFailure { toast("Couldn't save the playlist") }
        }
    }

    /** Reads an .m3u/.m3u8 file and makes a playlist from the songs found on this phone. */
    fun importPlaylist(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            runCatching {
                val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                val name = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }?.substringBeforeLast('.') ?: "Imported playlist"
                val (found, missing) = parseM3u(text, songs.value)
                if (found.isEmpty()) { toast("None of those songs are on this phone"); return@runCatching }
                ct.db.playlists().create(name, found.map { it.id })
                toast("Imported $name: ${countLabel(found.size, "song")}" + if (missing > 0) ", $missing not found" else "")
            }.onFailure { toast("Couldn't read that file") }
        }
    }

    private val _reselect = MutableSharedFlow<String>(extraBufferCapacity = 1)
    /** A tab that was tapped while already open: its page scrolls back to the top. */
    val tabReselected: SharedFlow<String> = _reselect
    fun reselectTab(route: String) { _reselect.tryEmit(route) }

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()
    fun notify(text: String, isError: Boolean = false, durationMs: Long? = null, undo: (() -> Unit)? = null) {
        val cur = _notice.value
        // A repeat of what's showing (tapping "Add to queue" three times) counts up instead of
        // flashing the same message again. Undo messages never merge: each undoes its own thing.
        _notice.value = if (cur != null && undo == null && cur.undo == null && cur.text == text && cur.isError == isError)
            Notice(text, null, isError, durationMs = durationMs, count = cur.count + 1, group = cur.group)
        else Notice(text, undo, isError, durationMs = durationMs)
    }
    fun dismissNotice(id: Long) { if (_notice.value?.id == id) _notice.value = null }

    private suspend fun toast(text: String) = withContext(Dispatchers.Main) { notify(text) }
    fun playNext(list: List<SongEntity>) {
        if (list.isEmpty() || ct.remote.playNext(list)) return
        keepOnline(list)
        ct.player.playNext(list)
        notify(if (list.size == 1) "${list[0].title} plays next" else "${list.size} songs play next")
    }
    suspend fun firstPlayedAt(songId: Long): Long? = ct.db.playEvents().firstPlayedAt(songId)
    /** Adds to the end of the queue. */
    fun addToQueue(list: List<SongEntity>) {
        if (list.isEmpty() || ct.remote.playNext(list)) return
        keepOnline(list)
        ct.player.append(list)
        notify(if (list.size == 1) "Added to queue" else "${list.size} songs added to queue")
    }
    fun toggle() { if (ct.together.blocked()) return; ct.together.userAct(); ct.player.toggle() }

    /** Radio's Stop / Play: playing again joins the station live, not where the old buffer stopped. */
    fun toggleLive() { if (ct.together.blocked()) return; ct.together.userAct(); if (!now.value.isPlaying) ct.player.seekTo(0); ct.player.toggle() }
    fun next() { if (ct.together.blocked()) return; ct.together.userAct(); if (!ct.together.skip(forward = true)) ct.player.next() }
    fun previous() { if (ct.together.blocked()) return; ct.together.userAct(); if (!ct.together.skip(forward = false)) ct.player.previous() }
    /** Always the previous song, never a restart of this one. */
    fun previousTrack() { if (ct.together.blocked()) return; ct.together.userAct(); if (!ct.together.skip(forward = false)) ct.player.previousTrack() }
    fun seekTo(ms: Long) { if (ct.together.blocked()) return; ct.together.userAct(); ct.player.seekTo(ms) }
    fun playQueueItem(i: Int) { ct.together.userControl(); ct.player.playQueueItem(i) }

    /** This phone as a remote for a PC. */
    val remote = ct.remote

    // Listen together (the session itself lives in the app container).
    val together = ct.together.mode
    val togetherListeners = ct.together.listeners
    val togetherPeople = ct.together.people
    val togetherMe: String get() = ct.together.myId
    val togetherGuestsControl = ct.together.guestsControl
    fun setTogetherGuestsControl(on: Boolean) = ct.together.setGuestsControl(on)
    /** Starts hosting and returns the invite text to share. */
    fun hostTogether(): String = ct.together.host().text()
    fun joinTogether(text: String): Boolean = ct.together.join(text)
    fun stopTogether() = ct.together.stop()
    fun moveQueueItem(from: Int, to: Int) { ct.player.moveQueueItem(from, to) }
    fun removeQueueItem(i: Int) {
        val undo = ct.player.removeQueueItem(i) ?: return
        notify(if (undo.title.isNotBlank()) "Removed ${undo.title} from the queue" else "Removed from the queue") { undo.restore() }
    }
    fun moveToNext(i: Int) { ct.player.moveToNext(i) }
    fun moveToEnd(i: Int) { ct.player.moveToEnd(i) }
    /** Clears what is coming up, in the order it would play, and offers to put it back. */
    fun clearUpcoming() {
        val undo = ct.player.clearUpcoming() ?: return
        notify("Cleared ${undo.count} ${if (undo.count == 1) "song" else "songs"} from up next") { undo.restore() }
    }
    fun clearPlayed() {
        val undo = ct.player.clearPlayed() ?: return
        notify("Cleared ${undo.count} played ${if (undo.count == 1) "song" else "songs"}") { undo.restore() }
    }
    fun toggleShuffle() { ct.player.toggleShuffle() }
    /**
     * The player's Shuffle button, one tap at a time: Smart shuffle, then normal shuffle, then off.
     * Smart shuffle re-orders what is coming up (artists spread out, your taste mixed in) and keeps the
     * player's own shuffle off, like Shake does; normal shuffle is the player's own random order.
     */
    fun cycleShuffle() {
        val n = now.value
        when {
            settings.value.smartShuffle -> { // smart -> normal
                updateSettings { it.copy(smartShuffle = false) }
                if (!n.shuffle) ct.player.toggleShuffle()
                notify("Shuffle")
            }
            n.shuffle -> { // normal -> off
                ct.player.toggleShuffle()
                notify("Shuffle off")
            }
            else -> { // off -> smart
                updateSettings { it.copy(smartShuffle = true) }
                val rest = n.queue.drop(n.queuePosition + 1)
                val upcoming = rest.mapNotNull { songById.value[it.songId] }
                if (upcoming.size >= 3 && upcoming.size == rest.size) {
                    ct.player.replaceUpcoming(smartShuffle(upcoming, songs.value, historyFlow.value.taste, Random.Default, blocked.value))
                }
                notify("Smart shuffle")
            }
        }
    }
    fun reshuffle() {
        val n = now.value
        val upcoming = n.queue.drop(n.queuePosition + 1).mapNotNull { songById.value[it.songId] }
        val ok = if (!n.shuffle && upcoming.size >= 3 && upcoming.size == n.queue.size - n.queuePosition - 1) ct.player.replaceUpcoming(spreadShuffle(upcoming, Random.Default)) else ct.player.reshuffleUpcoming()
        if (ok) notify("Shuffled what's coming up")
    }
    fun cycleRepeat() { ct.player.cycleRepeat() }
    fun song(id: Long): SongEntity? = songById.value[id]

    fun startSleep(minutes: Int, fade: Boolean) {
        updateSettings { it.copy(sleepMinutes = minutes, sleepSongs = 0, sleepFade = fade) }
        ct.sleep.start(minutes, fade)
    }
    /** [songs] = 1 is "end of song". */
    fun startSleepSongs(songs: Int, fade: Boolean) {
        updateSettings { it.copy(sleepSongs = songs, sleepFade = fade) }
        ct.sleep.startSongs(songs, fade)
    }
    fun extendSleep(minutes: Int) = ct.sleep.extend(minutes)
    fun cancelSleep() = ct.sleep.cancel()

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            if (songId in favorites.value) {
                ct.db.favorites().remove(songId)
                notify("Removed from favourites") { viewModelScope.launch { ct.db.favorites().add(FavoriteEntity(songId, System.currentTimeMillis())) } }
            } else {
                keepOnlineIds(listOf(songId))
                ct.db.favorites().add(FavoriteEntity(songId, System.currentTimeMillis()))
                notify("Added to favourites")
            }
        }
    }

    // ---------------------------------------------------------------- Spotify-style playlist picking

    private val _playlistPick = MutableStateFlow<List<Long>?>(null)
    /** Songs waiting for the "Add to playlist" picker (null: picker closed). */
    val playlistPick: StateFlow<List<Long>?> = _playlistPick.asStateFlow()

    fun pickPlaylist(songIds: List<Long>) { if (songIds.isNotEmpty()) _playlistPick.value = songIds }
    fun closePlaylistPick() { _playlistPick.value = null }

    /**
     * The picker's Done: [songIds] go to the end of each playlist in [addTo] (only the songs it doesn't
     * already have), and leave each in [removeFrom]. One Undo puts every touched playlist back.
     */
    fun applyPlaylistPicks(songIds: List<Long>, addTo: Set<Long>, removeFrom: Set<Long>) {
        val touched = playlists.value.filter { it.id in addTo || it.id in removeFrom }
        if (touched.isEmpty()) return
        val before = HashMap<Long, List<Long>>()
        val wanted = songIds.distinct()
        viewModelScope.launch {
            keepOnlineIds(wanted)
            for (p in touched) {
                val ids = ct.db.playlists().songIds(p.id)
                before[p.id] = ids
                val next = PlaylistOps.apply(ids, wanted, add = p.id in addTo)
                if (next != ids) ct.db.playlists().replaceSongs(p.id, next)
            }
        }
        val added = touched.filter { it.id in addTo }
        val removed = touched.filter { it.id in removeFrom }
        val text = when {
            added.size == 1 && removed.isEmpty() -> "Added to ${added[0].name}"
            added.isEmpty() && removed.size == 1 -> "Removed from ${removed[0].name}"
            removed.isEmpty() -> "Added to ${added.size} playlists"
            added.isEmpty() -> "Removed from ${removed.size} playlists"
            else -> "Saved in ${added.size}, removed from ${removed.size}"
        }
        notify(text) { viewModelScope.launch { before.forEach { (id, ids) -> ct.db.playlists().replaceSongs(id, ids) } } }
    }

    /** New playlist from the picker, holding [songIds]; returns at once (the list updates when it's made). */
    fun createPlaylistWith(name: String, songIds: List<Long>) = createPlaylist(name, songIds)

    fun togglePinPlaylist(id: Long) {
        val key = id.toString()
        val pinned = key in settings.value.pinnedPlaylists
        updateSettings { it.copy(pinnedPlaylists = if (pinned) it.pinnedPlaylists - key else it.pinnedPlaylists + key) }
        notify(if (pinned) "Unpinned" else "Pinned to the top")
    }

    /** Removes the songs at [indices] of a playlist in one go; Undo puts them back. */
    fun removeFromPlaylistAt(id: Long, indices: Set<Int>) {
        val p = playlists.value.firstOrNull { it.id == id } ?: return
        val count = indices.count { it in p.songs.indices }
        if (count == 0) return
        editPlaylist(p, "Removed ${countLabel(count, "song")} from ${p.name}") { full, shown -> PlaylistOps.removeShown(full, shown, indices) }
    }

    fun createPlaylist(name: String, songIds: List<Long>) {
        viewModelScope.launch {
            keepOnlineIds(songIds)
            val title = name.ifBlank { "New playlist" }
            ct.db.playlists().create(title, songIds)
            notify("Created \"$title\" with ${countLabel(songIds.size, "song")}")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        val p = playlists.value.firstOrNull { it.id == playlistId }
        // Its cover is kept in memory until the Undo window passes, so Undo brings it back too.
        val coverBytes = _covers.value[playlistId]?.let { f -> runCatching { f.readBytes() }.getOrNull() }
        var ids = emptyList<Long>()
        viewModelScope.launch {
            ids = ct.db.playlists().songIds(playlistId)
            ct.db.playlists().delete(playlistId)
            withContext(Dispatchers.IO) { clearCover(playlistId) }
        }
        if (p != null) notify("Deleted ${p.name}") {
            viewModelScope.launch {
                keepOnlineIds(ids)
                val newId = ct.db.playlists().create(p.name, ids)
                if (coverBytes != null) withContext(Dispatchers.IO) { writeCover(newId, coverBytes) }
                notify("Restored \"${p.name}\"")
            }
        }
    }

    private val timingLock = Mutex()

    /** Positive = lyrics appear later. One at a time from the saved value, so quick taps all count. */
    fun nudgeLyrics(deltaMs: Long) {
        val s = currentSong.value ?: return
        viewModelScope.launch { timingLock.withLock { ct.lyrics.setOffset(s.id, ct.lyrics.observeOffset(s.id).first() + deltaMs) } }
    }

    fun resetLyricsTiming() {
        val s = currentSong.value ?: return
        viewModelScope.launch { timingLock.withLock { ct.lyrics.setOffset(s.id, 0L) } }
    }

    fun updateSettings(change: (Settings) -> Settings) {
        viewModelScope.launch { ct.settings.update(change) }
    }

    fun resetSettings() {
        val before = settings.value
        updateSettings { it.reset() }
        notify("Settings are back to how Kairos comes") { updateSettings { before } }
    }

    /** A template, with the way back: Undo now, or "Go back" on the Templates page later. */
    fun pickTemplate(t: AppTemplate) {
        val before = settings.value
        if (t.applyTo(before) == before) return
        updateSettings { PreviousLook.pick(t, it) }
        notify(if (before.look.template == t) "${t.label} is back to how it ships" else "${t.label} is on", undo = ::previousLook)
    }
    /** Everything that moves by itself, off; turning it back on brings the look before it. */
    fun setPowerSaving(on: Boolean) = updateSettings { s ->
        val saving = com.skarif.kairos.data.LookPreset.POWER_SAVING
        when {
            on -> PreviousLook.keep(s, saving.applyTo(s))
            PreviousLook.template(s) == s.look.template && !saving.matches(PreviousLook.restore(s)) -> PreviousLook.restore(s)
            else -> s.look.template.applyTo(s).copy(seekMotion = com.skarif.kairos.data.SeekMotion.NORMAL)
        }
    }
    /** Back to the look before the last template change. */
    fun previousLook() = updateSettings { PreviousLook.restore(it) }

    init {
        // A template that kept crashing was replaced at start (see SettingsStore.leaveCrashingLook): say so, once.
        viewModelScope.launch {
            val s = settings.first { PreviousLook.shouldTell(it) }
            notify(
                if (PreviousLook.wentCalm(s)) "Kairos kept closing, so moving pictures are off for now"
                else "${PreviousLook.template(s)?.label ?: "That template"} kept crashing, so your previous look is back",
                durationMs = 8_000,
            )
            ct.settings.update(PreviousLook::told)
        }
    }

    /** Listens waiting to be sent to ListenBrainz. */
    val scrobblePending: StateFlow<Int> = ct.scrobbler.pending

    /** Checks the token with ListenBrainz and, if it is real, keeps it and turns sending on. */
    fun connectListenBrainz(token: String) {
        viewModelScope.launch {
            when (val r = ct.scrobbler.check(token)) {
                is Scrobbler.Check.Valid -> {
                    ct.settings.update { it.copy(listenBrainzToken = token.trim(), scrobble = true) }
                    notify("Connected to ListenBrainz" + if (r.user.isNotBlank()) " as ${r.user}" else "")
                    ct.scrobbler.flush()
                }
                Scrobbler.Check.Invalid -> notify("That token isn't valid", isError = true)
                Scrobbler.Check.Failed -> notify("Couldn't reach ListenBrainz. Check the connection and try again", isError = true)
            }
        }
    }

    fun disconnectListenBrainz() {
        updateSettings { it.copy(listenBrainzToken = "", scrobble = false) }
        notify("Disconnected from ListenBrainz")
    }

    fun sendWaitingListens() {
        viewModelScope.launch { ct.scrobbler.flush() }
    }

    /**
     * Saves the picture the user picked as the app background: a copy, scaled so its longer side is at most
     * 1080 px and turned upright, kept in the app's own files (so deleting the original changes nothing).
     */
    fun setBackgroundImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val saved = try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val longest = maxOf(bounds.outWidth, bounds.outHeight)
                if (longest <= 0) return@launch toast("Couldn't use that picture")
                var sample = 1
                while (longest / (sample * 2) >= 1080) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@launch toast("Couldn't use that picture")
                val turn = try {
                    app.contentResolver.openInputStream(uri)?.use {
                        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    } ?: 0f
                } catch (e: Exception) { 0f }
                val k = (1080f / maxOf(decoded.width, decoded.height)).coerceAtMost(1f)
                val m = Matrix().apply { postScale(k, k); postRotate(turn) }
                val fitted = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                val tmp = File(app.filesDir, "background.tmp")
                tmp.outputStream().use { fitted.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                tmp.renameTo(File(app.filesDir, BACKGROUND_IMAGE_FILE))
            } catch (e: Exception) { false }
            if (!saved) return@launch toast("Couldn't use that picture")
            ct.settings.update { s ->
                s.copy(look = s.look.copy(background = BackgroundMode.IMAGE, bgImageVersion = s.look.bgImageVersion + 1))
            }
        }
    }

    /** Keeps a copy of the font file the user picked (.ttf / .otf) and switches to it. */
    fun setCustomFont(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val tmp = File(app.filesDir, "custom_font.tmp")
            val ok = try {
                val head = ByteArray(4)
                val n = app.contentResolver.openInputStream(uri)?.use { it.read(head) } ?: -1
                if (n < 4 || !FontFile.looksLikeFont(head)) return@launch toast("That isn't a .ttf or .otf font file")
                var total = 0L
                app.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = input.read(buf)
                            if (r < 0) break
                            total += r
                            if (total > FontFile.MAX_BYTES) throw IOException("too big")
                            out.write(buf, 0, r)
                        }
                    }
                } ?: throw IOException("unreadable")
                tmp.renameTo(File(app.filesDir, CUSTOM_FONT_FILE))
            } catch (e: Exception) { tmp.delete(); false }
            if (!ok) return@launch toast("Couldn't use that font")
            ct.settings.update { s ->
                s.copy(look = s.look.copy(font = AppFont.CUSTOM, fontVersion = s.look.fontVersion + 1))
            }
        }
    }

    /** Deletes the saved background picture; if it was in use, the background goes back to Blur. */
    fun removeBackgroundImage() {
        viewModelScope.launch(Dispatchers.IO) {
            File(getApplication<Application>().filesDir, BACKGROUND_IMAGE_FILE).delete()
            ct.settings.update { s ->
                val back = if (s.look.background == BackgroundMode.IMAGE) BackgroundMode.BLUR else s.look.background
                s.copy(look = s.look.copy(background = back, bgImageVersion = s.look.bgImageVersion + 1))
            }
        }
    }

    fun addLrcFolder(uri: Uri) {
        // Read and write when the picker gave both (so lyrics can also be saved there), else read.
        val resolver = getApplication<Application>().contentResolver
        runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            .onFailure { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        updateSettings { it.copy(lrcFolderUris = it.lrcFolderUris + uri.toString()) }
    }

    private val _lyricsDownloading = MutableStateFlow(false)
    /** True while the lyrics page is fetching from the online services. */
    val lyricsDownloading: StateFlow<Boolean> = _lyricsDownloading

    /** The lyrics page's download: fetch this song's lyrics now, synced or plain, and show them. */
    fun downloadLyrics(type: OnlineLyricsType) {
        val song = currentSong.value ?: return
        if (_lyricsDownloading.value) return
        if (settings.value.offlineMode) { notify("Offline mode is on"); return }
        _lyricsDownloading.value = true
        viewModelScope.launch {
            val r = try { ct.lyrics.download(song, type, settings.value) } finally { _lyricsDownloading.value = false }
            val edit = if (r.from != null) ct.lyrics.takeEdited(song) else null
            lyricsReload.value++
            val from = r.from?.let { " from $it" }.orEmpty()
            notifyNewLyrics(
                song, edit,
                when (r.result) {
                    LyricsRepository.Download.WORDS -> "Word-by-word lyrics downloaded$from"
                    LyricsRepository.Download.SYNCED -> "Time-synced lyrics downloaded$from"
                    LyricsRepository.Download.PLAIN -> "Lyrics downloaded$from"
                    LyricsRepository.Download.ONLY_PLAIN -> "No synced lyrics for this song, downloaded plain text$from"
                    LyricsRepository.Download.NOT_FOUND -> "No lyrics for this song from your sources"
                    LyricsRepository.Download.FAILED -> "Couldn't reach your lyrics sources. Check your connection"
                },
            )
        }
    }

    private val _lyricsHits = MutableStateFlow<List<LyricsHit>>(emptyList())
    /** The lyrics page's search: one entry per lyrics source, filled in as each answers. */
    val lyricsHits: StateFlow<List<LyricsHit>> = _lyricsHits
    private var lyricsSearchJob: Job? = null

    /** Asks every chosen lyrics source at once with the title and artist you typed; you pick a result. */
    fun searchLyrics(title: String, artist: String) {
        val song = currentSong.value ?: return
        if (title.isBlank()) return
        // Another song's results must not stay on screen to be picked.
        if (settings.value.offlineMode) { lyricsSearchJob?.cancel(); _lyricsHits.value = emptyList(); notify("Offline mode is on"); return }
        val ids = settings.value.lyricsProviders.ifEmpty { listOf(com.skarif.kairos.data.LyricsProviderId.LRCLIB) }
        val own = com.skarif.kairos.data.LyricsQuery.of(song)
        // The song's own video id only fits its own title: a changed search goes by the words.
        val q = if (title.trim() == own.title && artist.trim() == own.artist) own
        else com.skarif.kairos.data.LyricsQuery(title.trim(), artist.trim(), song.album, song.durationMs)
        lyricsSearchJob?.cancel()
        _lyricsHits.value = ids.map { LyricsHit(it) }
        lyricsSearchJob = viewModelScope.launch {
            for (id in ids) launch {
                val hit = try {
                    LyricsHit(id, searching = false, found = ct.lyrics.search(id, q)?.takeIf { it.any })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LyricsHit(id, searching = false, failed = true)
                }
                _lyricsHits.value = _lyricsHits.value.map { if (it.provider == id) hit else it }
            }
        }
    }

    /** Uses a search result as this song's lyrics, pinned like a download. */
    fun useLyrics(hit: LyricsHit) {
        val song = currentSong.value ?: return
        val found = hit.found ?: return
        viewModelScope.launch {
            ct.lyrics.use(song, found, settings.value)
            val edit = ct.lyrics.takeEdited(song)
            lyricsReload.value++
            notifyNewLyrics(song, edit, "Lyrics from ${hit.provider.label}")
        }
    }

    /** Your own edit always shows first, so picking other lyrics puts it aside; Undo brings it back. */
    private fun notifyNewLyrics(song: SongEntity, edit: String?, message: String) {
        if (edit == null) notify(message)
        else notify("$message. Your edit was replaced") { viewModelScope.launch { ct.lyrics.saveEdited(song, edit); lyricsReload.value++ } }
    }

    /**
     * Saves the downloaded lyrics as an .lrc next to the song. If no allowed folder covers it,
     * [onNeedFolder] runs so the screen can open the system folder picker once.
     */
    fun saveLyricsFile(onNeedFolder: () -> Unit) {
        val song = currentSong.value ?: return
        viewModelScope.launch {
            when (ct.lyrics.saveLrc(song)) {
                LyricsRepository.SaveLrc.SAVED -> notify("Saved ${song.fileName.substringBeforeLast('.')}.lrc next to the song")
                LyricsRepository.SaveLrc.NOTHING -> notify("Download lyrics first, then save them")
                LyricsRepository.SaveLrc.NEED_FOLDER -> onNeedFolder()
            }
        }
    }

    /** The folder picker's answer for saving lyrics: remember it (read and write), then save. */
    fun grantLyricsFolderAndSave(uri: Uri) {
        addLrcFolder(uri)
        saveLyricsFile { notify("That folder doesn't hold this song. Pick its folder, or one above it") }
    }

    /** Drops this song's downloaded lyrics and goes back to its own. */
    fun removeDownloadedLyrics() {
        val song = currentSong.value ?: return
        viewModelScope.launch {
            ct.lyrics.removeDownloaded(song)
            lyricsReload.value++
            notify("Downloaded lyrics removed")
        }
    }

    /** Keeps the editor's LRC text as this song's lyrics. */
    fun saveEditedLyrics(lrcText: String) {
        val song = currentSong.value ?: return
        viewModelScope.launch {
            ct.lyrics.saveEdited(song, lrcText)
            lyricsReload.value++
            notify("Lyrics saved for this song")
        }
    }

    /** Drops the edit; the song goes back to its own lyrics (or none). */
    fun clearEditedLyrics() {
        val song = currentSong.value ?: return
        viewModelScope.launch {
            ct.lyrics.clearEdited(song)
            lyricsReload.value++
            notify("Back to the original lyrics")
        }
    }

    /** Each line in Latin letters where it can be (on-device); the rest left as they are. */
    fun romanizeLines(lines: List<String>): List<String> = ct.romanizer.romanizeLines(lines)

    /** Deletes lyrics saved from the online services; songs are looked up again the next time they play. */
    fun clearOnlineLyrics() {
        viewModelScope.launch(Dispatchers.IO) {
            ct.lyrics.clearOnline()
            ct.translation.clear()
            lyricsReload.value++
        }
        notify("Downloaded lyrics cleared")
    }

    fun removeLrcFolder(uri: String) {
        runCatching {
            getApplication<Application>().contentResolver
                .releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        updateSettings { it.copy(lrcFolderUris = it.lrcFolderUris - uri) }
    }

    suspend fun thumbnail(song: SongEntity): Bitmap? = ct.artwork.load(song, 160)
    /** The thumbnail if it is already decoded; never touches the disk. */
    fun cachedThumbnail(song: SongEntity): Bitmap? = ct.artwork.peek(song, 160)

    // ---------------------------------------------------------------- colour mood

    /** Album id (song id without one) -> the cover's hue in degrees (null for a grey or black-and-white cover). */
    private var coverHues: MutableMap<Long, Float?>? = null
    private val huesFile get() = File(getApplication<Application>().filesDir, "cover_hues2.txt") // 2: the first one held averaged colours
    private val huesLock = Mutex()

    /**
     * Library's colour filter: the ids of the [list] songs whose cover is mostly [colour]. Each cover's
     * colour is worked out once from a small copy of its thumbnail and saved, so only the first
     * use (or a new album) reads covers.
     */
    suspend fun songsWithCover(colour: CoverColour, list: List<SongEntity>): Set<Long> = withContext(Dispatchers.Default) {
        huesLock.withLock {
            val hues = coverHues ?: loadHues().also { coverHues = it }
            // Streamed songs have no album id: each has its own cover.
            val byCover = list.groupBy { if (it.albumId > 0) it.albumId else it.id }
            val missing = byCover.filterKeys { it !in hues }
            if (missing.size > 20) notify("Reading your covers' colours…")
            for ((key, songs) in missing) {
                val bmp = ct.artwork.load(songs.first(), 160)
                // A streamed cover that didn't load (no connection) is tried again next time, not saved as grey.
                if (bmp != null || !songs.first().isOnline) hues[key] = bmp?.let(::coverHue)
            }
            if (missing.isNotEmpty()) saveHues(hues)
            byCover.filterKeys { hues[it]?.let(colour::contains) == true }.values.flatten().mapTo(HashSet()) { it.id }
        }
    }

    private fun loadHues(): MutableMap<Long, Float?> = runCatching {
        huesFile.readLines().mapNotNull { l ->
            val (k, v) = l.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            (k.toLongOrNull() ?: return@mapNotNull null) to v.toFloatOrNull()
        }.toMap(HashMap())
    }.getOrDefault(HashMap())

    private fun saveHues(h: Map<Long, Float?>) {
        runCatching { huesFile.writeText(h.entries.joinToString("\n") { "${it.key}=${it.value ?: "-"}" }) }
    }
    suspend fun cover(song: SongEntity): Bitmap? = ct.artwork.load(song, 720)
    /** Art at one of the sizes lists use (160, 480 or 720 px), and the same from memory only. */
    suspend fun art(song: SongEntity, px: Int): Bitmap? = ct.artwork.load(song, px)
    fun cachedArt(song: SongEntity, px: Int): Bitmap? = ct.artwork.peek(song, px)
    suspend fun remoteArt(url: String, sizePx: Int): Bitmap? = ct.artwork.loadUrl(url, sizePx)
    fun cachedRemoteArt(url: String, sizePx: Int): Bitmap? = ct.artwork.peekUrl(url, sizePx)
    fun cachedCover(song: SongEntity): Bitmap? = ct.artwork.peek(song, 720)

    // Kept last: Kotlin runs initialisers in file order, and these collectors start
    // immediately, so every field they touch must already exist.
    init {
        viewModelScope.launch { onlineUi.downloadedIds.collect { downloadedOnline.value = it } }
        ct.player.connect()
        // Long queues finish loading only once the player isn't animating.
        ct.player.busy = { PlayerMotion.animating }
        // Performance log context: queue loading, and the second after a song change.
        viewModelScope.launch { ct.player.filling.collect { PerfLog.state("queue", if (it) "loading" else null) } }
        viewModelScope.launch {
            now.map { it.songId }.distinctUntilChanged().collectLatest {
                PerfLog.state("song", "just changed")
                delay(1500)
                PerfLog.state("song", null)
            }
        }
        viewModelScope.launch { restoreQueue() }
        // Radio: keep each song a station announces, for its Heard list.
        viewModelScope.launch {
            now.map { it.songId to it.streamTitle }.distinctUntilChanged().collect { (id, t) ->
                if (id == null || t == null) return@collect
                val l = _heard.value[id].orEmpty()
                if (l.firstOrNull() != t) _heard.value = _heard.value + (id to (listOf(t) + l).take(30))
            }
        }
        // Podcasts: start an episode where you stopped it, and keep that place while it plays.
        viewModelScope.launch {
            now.map { it.songId }.distinctUntilChanged().collect { id ->
                val s = id?.let(::anySong) ?: return@collect
                if (!s.isStream || s.isRadio || id in podcast.played.value) return@collect
                val at = podcast.position(id)
                if (at > 5_000) ct.player.seekTo(at)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(5_000)
                val n = now.value
                val id = n.songId ?: continue
                val s = anySong(id)
                if (!n.isPlaying || s == null || !s.isStream || s.isRadio) continue
                val pos = position.value
                // Nearly at the end counts as heard; the outro and adverts are often the last minutes.
                if (n.durationMs > 0 && pos > n.durationMs * 0.95) podcast.setPlayed(id, true) else podcast.savePosition(id, pos)
            }
        }
        // Weekly automatic backup, a little after start so it never competes with the app opening.
        viewModelScope.launch { delay(20_000); runAutoBackup(force = false) }
        // Save the queue when it, the song, or play/pause changes, and every 10 s while playing.
        viewModelScope.launch {
            now.map { Triple(it.queue, it.queuePosition, it.isPlaying) }.distinctUntilChanged().collect { saveQueue() }
        }
        viewModelScope.launch { ct.player.filling.collect { if (!it) saveQueue() } }
        viewModelScope.launch {
            while (true) { delay(10_000); if (now.value.isPlaying) saveQueue() }
        }
        // Autoplay: when the queue is down to its last two songs, top it up (before the end, so there is never a gap).
        viewModelScope.launch {
            combine(now, ct.player.filling) { n, f -> Triple(n.queue.lastOrNull()?.songId, n.queue.isNotEmpty() && n.queuePosition >= n.queue.lastIndex - 1 && !f, n.repeatMode) }.distinctUntilChanged().collect { (id, last, repeat) ->
                if (id == null || !last || repeat != Player.REPEAT_MODE_OFF || !settings.value.autoplay) return@collect
                // A guest's queue is the host's one song; topping it up would wander off from the host.
                if (ct.together.following) return@collect
                // A long queue is still being added; the "last" song isn't really the last.
                if (ct.player.filling.value) return@collect
                if (autoplayedAfter == id) return@collect
                autoplayedAfter = id
                val queued = now.value.queue.mapNotNull { songById.value[it.songId] }
                // After an online song, continue with YouTube's mix for it; after a local one, from the library.
                val lastSong = queued.lastOrNull()
                // A station never ends, and after a podcast episode YouTube songs make no sense.
                if (lastSong?.isStream == true) return@collect
                if (lastSong != null && lastSong.isOnline) {
                    val inQueue = queued.mapTo(HashSet()) { it.id }
                    // The last three songs of the session, the newest first, without those you skipped: one odd song doesn't turn it.
                    val likes = historyFlow.value.taste.liking.songs
                    val from = queued.filter { it.isOnline && !it.isStream && (likes[it.id] ?: 0.0) >= 0 }.takeLast(3).reversed().ifEmpty { listOf(lastSong) }
                    val mixes = from.map { async { onlineUi.radio(it) } }.awaitAll()
                    // Off the main thread: comparing titles takes a tenth of a second, right as the song changes.
                    val online = withContext(Dispatchers.Default) {
                        val titles = queued.mapTo(HashSet()) { SongMatch.titleKey(it.title) }
                        rankMixes(mixes, historyFlow.value.taste, 15, titles, blocked.value + inQueue)
                    }
                    if (online.isNotEmpty()) { keepOnline(online); ct.player.append(online); return@collect }
                    // No connection, or no mix for it: go on with what is on this phone.
                }
                val more = withContext(Dispatchers.Default) {
                    similarSongs(queued.takeLast(10), songs.value, historyFlow.value.taste, 15, Random.Default, blocked.value + queued.map { it.id }, drift = true)
                }
                ct.player.append(more)
            }
        }
    }
}

/** Days between two instants; used by screens that show "x days ago". */

/** One lyrics source's answer in the lyrics page's search: still [searching], [found], nothing there, or [failed] to reach. */
data class LyricsHit(
    val provider: com.skarif.kairos.data.LyricsProviderId,
    val searching: Boolean = true,
    val found: com.skarif.kairos.lyrics.LyricsFound? = null,
    val failed: Boolean = false,
)
