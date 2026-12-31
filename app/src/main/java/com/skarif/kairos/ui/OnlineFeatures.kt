package com.skarif.kairos.ui

import com.skarif.kairos.util.runCatchingCancellable
import com.skarif.kairos.online.Podcast
import com.skarif.kairos.online.Podcasts
import com.skarif.kairos.online.isStream
import com.skarif.kairos.online.RadioStations
import com.skarif.kairos.online.RadioLanguage
import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import com.skarif.kairos.AppContainer
import com.skarif.kairos.data.PLAY_SHOWN_MS
import com.skarif.kairos.data.PhoneSaver
import com.skarif.kairos.data.DownloadInfo
import com.skarif.kairos.data.DownloadMode
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.data.songOf
import com.skarif.kairos.lyrics.LyricsMatch
import com.skarif.kairos.online.Flavor
import com.skarif.kairos.online.OnlineArtist
import com.skarif.kairos.online.OnlineCheck
import com.skarif.kairos.online.OnlineCollection
import com.skarif.kairos.online.OnlineItem
import com.skarif.kairos.online.OnlineKind
import com.skarif.kairos.online.OnlinePage
import com.skarif.kairos.online.itemFromJson
import com.skarif.kairos.online.onlineId
import com.skarif.kairos.online.toJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import com.skarif.kairos.online.REFUSED_HERE
import com.skarif.kairos.online.RefusedException
import com.skarif.kairos.online.RestingException
import com.skarif.kairos.online.Urgency
import com.skarif.kairos.online.youtubePace
import com.skarif.kairos.online.DeezerImport
import com.skarif.kairos.online.FilteredOnlineMusic
import com.skarif.kairos.online.OnlineMusic
import com.skarif.kairos.online.AppleImport
import com.skarif.kairos.online.ListImport
import com.skarif.kairos.online.MusicLink
import com.skarif.kairos.online.MusicLinks
import com.skarif.kairos.online.WebText
import com.skarif.kairos.online.PlaylistLink
import com.skarif.kairos.online.PlaylistLinks
import com.skarif.kairos.online.SelfUpdate
import com.skarif.kairos.online.SongMatch
import com.skarif.kairos.online.SpotifyImport
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** How a shelf is drawn on Explore. */
enum class ShelfStyle { PICKS, CARDS, ARTISTS }

/** One row of Explore. */
data class Shelf(val key: String, val title: String, val subtitle: String?, val style: ShelfStyle, val items: List<OnlineItem>)

sealed interface ExploreState {
    data object Loading : ExploreState
    data class Ready(val shelves: List<Shelf>, val refreshing: Boolean) : ExploreState
    data class Failed(val message: String) : ExploreState
}

/** Explore's mood and genre chips: label and the words searched for. */
val EXPLORE_MOODS = listOf(
    "Chill" to "chill", "Romance" to "romantic", "Party" to "party", "Workout" to "workout",
    "Focus" to "focus", "Sad" to "sad", "Bollywood" to "bollywood", "Punjabi" to "punjabi",
    "Lo-fi" to "lofi", "Hip hop" to "hip hop", "Indie" to "indie", "Retro" to "90s",
    "Sleep" to "sleep",
)

/** A mood page: playlists and songs. */
data class MoodPage(val label: String, val playlists: List<OnlineItem.Collection>, val songs: List<SongEntity>)

/** Online search: what was asked, what came back, and whether more is loading. */
data class OnlineResults(
    val query: String = "",
    val kind: OnlineKind = OnlineKind.SONGS,
    val items: List<OnlineItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    internal val page: OnlinePage? = null,
) {
    val hasMore get() = page?.hasMore == true
}

/** Loads something once for a screen. */
sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>
    data class Ready<T>(val value: T) : Loadable<T>
    data class Failed(val message: String) : Loadable<Nothing>
}

const val REPO = "Arif1221/kairos-online"

/** Kairos Music (the online build) ships only on GitHub, so the app checks there for a newer release itself. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    /** [apkUrl] is the APK to install in the app; [url] the release page; [notes] what's new. */
    data class Available(val version: String, val url: String, val apkUrl: String?, val notes: List<String>) : UpdateState
    data object Failed : UpdateState
}

/**
 * The streaming side's state: Explore, online search, network awareness and the stream cache.
 * Kept out of [MainViewModel], which is large enough.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class OnlineFeatures(
    private val app: Application,
    private val ct: AppContainer,
    private val scope: CoroutineScope,
    /** Records songs seen in results, so they can be saved when favourited or added to a playlist. */
    private val seen: (List<SongEntity>) -> Unit,
    /** Shows a short message (download finished or failed). */
    private val notify: (String) -> Unit = {},
    /** A file was saved to Music/Kairos: rescan so it shows in the Library. */
    private val onSavedToPhone: () -> Unit = {},
    /** Offline mode: while true the app uses no network at all (see [networkUp]). */
    private val offline: StateFlow<Boolean> = MutableStateFlow(false),
    /** Stores a cover for a playlist an import made (playlist id, image bytes). Called off the main thread. */
    private val saveCover: (Long, ByteArray) -> Unit = { _, _ -> },
    online: OnlineMusic = Flavor.online,
) {
    /** What browsing shows: the online source with the user's content settings (hide explicit, ...) applied. */
    private val source: OnlineMusic = FilteredOnlineMusic(online) { ct.settings.settings.value.contentPrefs }

    /** True while the phone has a working connection and Offline mode is off. */
    val networkUp: StateFlow<Boolean> = combine(networkFlow(), offline) { net, off -> net && !off }
        .stateIn(scope, SharingStarted.Eagerly, true)

    /** True on Wi-Fi or any other network that isn't metered. */
    private val unmetered: StateFlow<Boolean> = networkFlow { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private fun networkFlow(
        check: (NetworkCapabilities) -> Boolean = {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        },
    ) = callbackFlow {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        fun up() = cm.getNetworkCapabilities(cm.activeNetwork)?.let(check) == true
        trySend(up())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(up()) }
            override fun onLost(network: Network) { trySend(up()) }
        }
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun offlineMessage() = "You're offline. ${source.name} needs a connection."

    /** Turns network and extractor exceptions into clear, actionable user-facing messages. */
    fun describeError(e: Throwable): String {
        if (!networkUp.value) return offlineMessage()
        for (t in generateSequence(e) { it.cause }) {
            val name = t.javaClass.simpleName
            val msg = t.message.orEmpty()
            when {
                t is RestingException -> return msg
                t is UnknownHostException || t is ConnectException ->
                    return "No internet connection. Check your network and try again."
                t is SocketTimeoutException ->
                    return "Connection timed out. Try again in a moment."
                t is RefusedException || name == "ReCaptchaException" || name == "SignInConfirmNotBotException" || "429" in msg ->
                    return "$REFUSED_HERE. Mobile data or another Wi-Fi may work."
                name == "AgeRestrictedContentException" ->
                    return "This is age-restricted on ${source.name}."
                name == "GeographicRestrictionException" ->
                    return "This isn't available in your region."
                name == "PrivateContentException" ->
                    return "This video is private."
                name == "PaidContentException" ->
                    return "Paid content cannot be streamed."
                name == "ContentNotAvailableException" ->
                    return "This isn't available on ${source.name} anymore."
                msg.startsWith("Nothing found for ") ->
                    return msg
            }
        }
        return "Couldn't reach ${source.name}. Try again in a moment."
    }

    private fun failMessage(e: Exception) = describeError(e)

    private fun seenItems(items: List<OnlineItem>) = seen(items.filterIsInstance<OnlineItem.Track>().map { it.song })

    // ---- From the database: works offline --------------------------------------------------

    /** Online songs you've played, most recent first. */
    val recentlyStreamed: StateFlow<List<SongEntity>> =
        combine(ct.db.songs().observeAll(), ct.db.playEvents().observeAll()) { songs, events ->
            val online = songs.filter { it.isOnline }.associateBy { it.id }
            events.filter { it.listenedMs >= PLAY_SHOWN_MS }.sortedByDescending { it.startedAt }.map { it.songId }.distinct().mapNotNull { online[it] }.take(40)
        }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val cacheChanged = MutableStateFlow(0)

    /** [recentlyStreamed] songs fully in the stream cache: they play with no connection. */
    val availableOffline: StateFlow<List<SongEntity>> =
        combine(recentlyStreamed, networkUp, cacheChanged) { list, _, _ -> list }
            .mapLatest { list -> withContext(Dispatchers.IO) { list.filter { source.isCached(app, it) } } }
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    fun refreshCacheSize() {
        scope.launch(Dispatchers.IO) { _cacheBytes.value = source.cacheBytes(app) }
    }

    fun clearCache() {
        scope.launch(Dispatchers.IO) {
            source.clearCache(app)
            _cacheBytes.value = source.cacheBytes(app)
            cacheChanged.value++
        }
    }

    // ---- Downloads ----------------------------------------------------------------------------

    /** Songs waiting or downloading, by id, with progress 0..1 (0 while waiting). */
    private val _downloading = MutableStateFlow<Map<Long, Float>>(emptyMap())
    val downloading: StateFlow<Map<Long, Float>> = _downloading.asStateFlow()

    /** The songs behind [downloading], in queue order, so the Downloads page can list them. */
    private val tasks = ConcurrentHashMap<Long, DownloadTask>()
    private val line = DownloadLine()
    /** Bumped whenever [line] changes, so its order is read again. */
    private val lineChanged = MutableStateFlow(0)

    /** Running downloads first, then the waiting ones in the order they will go. */
    private fun inOrder(ids: Set<Long>): List<DownloadTask> {
        val waiting = line.ids()
        val later = waiting.toSet()
        return (ids.filter { it !in later } + waiting.filter { it in ids }).mapNotNull { tasks[it] }
    }
    val downloadingSongs: StateFlow<List<SongEntity>> = combine(_downloading, lineChanged) { m, _ -> inOrder(m.keys).map { it.song } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Video ids of finished downloads. */
    private val _downloaded = MutableStateFlow<Set<String>>(emptySet())
    private val _downloadedVideo = MutableStateFlow<Set<String>>(emptySet())
    val downloadedVideoIds: StateFlow<Set<Long>> = _downloadedVideo.map { ids -> ids.mapTo(HashSet(), ::onlineId) }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())
    val downloadedIds: StateFlow<Set<Long>> = _downloaded.map { ids -> ids.mapTo(HashSet(), ::onlineId) }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Downloaded songs, newest first. They play with no connection and are never evicted. */
    val downloads: StateFlow<List<SongEntity>> = combine(ct.db.songs().observeAll(), _downloaded) { songs, ids ->
        songs.filter { it.isOnline && it.fileName in ids }.sortedByDescending { it.dateAddedSec }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _downloadBytes = MutableStateFlow(0L)
    val downloadBytes: StateFlow<Long> = _downloadBytes.asStateFlow()

    /** Size and saved time of each download inside Kairos, by song id. */
    private val _downloadInfo = MutableStateFlow<Map<Long, DownloadInfo>>(emptyMap())
    val downloadInfo: StateFlow<Map<Long, DownloadInfo>> = _downloadInfo.asStateFlow()

    /** Room left on the phone where downloads are kept. */
    private val _freeBytes = MutableStateFlow(0L)
    val freeBytes: StateFlow<Long> = _freeBytes.asStateFlow()

    /** When each song was last played. */
    val lastPlayed: StateFlow<Map<Long, Long>> = ct.db.playEvents().observeAll()
        .map { events -> HashMap<Long, Long>().apply { events.forEach { if (it.listenedMs >= PLAY_SHOWN_MS) put(it.songId, maxOf(it.startedAt, get(it.songId) ?: 0L)) } } }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Video ids saved to the phone as files (kept across launches), and where each file is ("ids:<video id>"). */
    private val phonePrefs = app.getSharedPreferences("saved_to_phone", Context.MODE_PRIVATE)
    private val _savedToPhone = MutableStateFlow(phonePrefs.getStringSet("ids", emptySet()).orEmpty())
    val savedToPhoneIds: StateFlow<Set<Long>> = _savedToPhone.map { ids -> ids.mapTo(HashSet(), ::onlineId) }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Video ids whose music video was saved to Movies/Kairos. */
    private val _videoToPhone = MutableStateFlow(phonePrefs.getStringSet("video_ids", emptySet()).orEmpty())
    val videoToPhoneIds: StateFlow<Set<Long>> = _videoToPhone.map { ids -> ids.mapTo(HashSet(), ::onlineId) }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Everything a download button shows, combined once here, so each song row collects one flow instead of five. */
    class DownloadMarks(val busy: Map<Long, Float>, val done: Set<Long>, val phone: Set<Long>, val video: Set<Long>, val videoPhone: Set<Long>)
    val downloadMarks: StateFlow<DownloadMarks> = combine(downloading, downloadedIds, savedToPhoneIds, downloadedVideoIds, videoToPhoneIds, ::DownloadMarks)
        .stateIn(scope, SharingStarted.Eagerly, DownloadMarks(emptyMap(), emptySet(), emptySet(), emptySet(), emptySet()))

    private fun markOnPhone(key: String, ids: MutableStateFlow<Set<String>>, videoId: String, file: Uri) {
        ids.update { it + videoId }
        phonePrefs.edit().putStringSet(key, ids.value).putString("$key:$videoId", file.toString()).apply()
    }

    /** Forgets files deleted outside Kairos, so their songs can be saved again. */
    fun checkPhoneFiles() {
        scope.launch(Dispatchers.IO) {
            checkPhoneFiles("ids", _savedToPhone, video = false)
            checkPhoneFiles("video_ids", _videoToPhone, video = true)
        }
    }

    private suspend fun checkPhoneFiles(key: String, ids: MutableStateFlow<Set<String>>, video: Boolean) {
        val known = ids.value
        // Saved by a version that didn't note where the file went: found by its name.
        val unplaced = known.filterTo(HashSet()) { phonePrefs.getString("$key:$it", null) == null }
        val rows = if (unplaced.isEmpty()) emptyMap() else ct.db.songs().observeAll().first().filter { it.fileName in unplaced }.associateBy { it.fileName }
        val gone = known.filterTo(HashSet()) { id ->
            val uri = phonePrefs.getString("$key:$id", null)?.let(Uri::parse)
                ?: rows[id]?.let { PhoneSaver.find(app, it, video) }?.also { markOnPhone(key, ids, id, it) }
            uri == null || !PhoneSaver.exists(app, uri)
        }
        if (gone.isEmpty()) return
        ids.update { it - gone }
        phonePrefs.edit().putStringSet(key, ids.value).also { e -> gone.forEach { e.remove("$key:$it") } }.apply()
    }

    /** Fires when Android 9 needs the storage permission before saving files; MainActivity asks for it. */
    private val _askStorage = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val askStorage: SharedFlow<Unit> = _askStorage

    /** One signal per download added to [line]; which one goes is decided when a worker is free. */
    private val queue = Channel<Unit>(Channel.UNLIMITED)
    private val queuePrefs = app.getSharedPreferences("download_queue", Context.MODE_PRIVATE)
    private val jobs = ConcurrentHashMap<Long, Job>()

    private val _paused = MutableStateFlow(queuePrefs.getBoolean("paused", false))

    private fun holdNow() = when {
        _paused.value -> DownloadHold.PAUSED
        !networkUp.value -> DownloadHold.OFFLINE
        ct.settings.settings.value.downloadWifiOnly && !unmetered.value -> DownloadHold.WIFI
        else -> DownloadHold.NONE
    }
    private val holdFlow = combine(_paused, networkUp, unmetered, ct.settings.settings.map { it.downloadWifiOnly }.distinctUntilChanged()) { _, _, _, _ -> holdNow() }
        .distinctUntilChanged()

    /** Why nothing is downloading, if something is waiting. */
    val downloadHold: StateFlow<DownloadHold> = holdFlow.stateIn(scope, SharingStarted.Eagerly, holdNow())

    /** Holds every download where it is, also after the app is closed, until resumed. What was fetched is kept. */
    fun pauseDownloads(paused: Boolean) {
        _paused.value = paused
        queuePrefs.edit().putBoolean("paused", paused).apply()
    }

    /** Downloads [song] before the others that are waiting. */
    fun downloadNext(song: SongEntity) {
        if (line.moveFirst(song.id)) { lineChanged.update { it + 1 }; notify("${song.title} is next") }
    }

    /** Downloads that didn't work, kept until tried again or dismissed. */
    class FailedDownload(val song: SongEntity, val reason: String)
    private val failedTasks = MutableStateFlow(DownloadTask.decode(queuePrefs.getString("failed", null)))
    val failedDownloads: StateFlow<List<FailedDownload>> = failedTasks
        .map { l -> l.map { FailedDownload(it.song, it.error ?: "Didn't finish") } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private fun setFailed(change: (List<DownloadTask>) -> List<DownloadTask>) {
        failedTasks.update(change)
        queuePrefs.edit().putString("failed", DownloadTask.encode(failedTasks.value)).apply()
    }

    /** Tries failed downloads again, each the way it was asked for. */
    fun retryDownloads(ids: Set<Long>) {
        val again = failedTasks.value.filter { it.song.id in ids }
        if (again.isEmpty()) return
        if (!networkUp.value) { notify("Downloading needs a connection"); return }
        start(again.map { DownloadTask(it.song, it.mode) })
    }

    /** Forgets failed downloads and deletes the pieces they left. */
    fun dismissFailed(ids: Set<Long>) {
        val gone = failedTasks.value.filter { it.song.id in ids }
        setFailed { l -> l.filterNot { it.song.id in ids } }
        scope.launch(Dispatchers.IO) { gone.forEach(::cleanUp); refreshDownloads() }
    }

    private fun cleanUp(task: DownloadTask) {
        val id = task.song.fileName
        when (task.cleanup(audioWasDownloaded = id in _downloaded.value)) {
            DownloadTask.Cleanup.NOTHING -> {}
            DownloadTask.Cleanup.VIDEO -> if (id !in _downloadedVideo.value) source.removeVideoDownload(app, id)
            DownloadTask.Cleanup.ALL -> source.removeDownload(app, id)
        }
    }

    fun refreshDownloads() {
        scope.launch(Dispatchers.IO) {
            _downloaded.value = source.downloadedIds(app)
            _downloadedVideo.value = source.downloadedVideoIds(app)
            _downloadBytes.value = source.downloadBytes(app)
            _downloadInfo.value = source.downloadInfo(app).mapKeys { onlineId(it.key) }
            _freeBytes.value = app.filesDir.usableSpace
        }
    }

    /** Uses the remembered choice for bulk actions; otherwise bulk Download defaults to audio-only. */
    fun download(songs: List<SongEntity>) {
        val settings = ct.settings.settings.value
        val mode = if (settings.rememberDownloadChoice) settings.downloadMode else DownloadMode.AUDIO_ONLY
        enqueue(songs, mode)
    }

    fun download(songs: List<SongEntity>, mode: DownloadMode) = enqueue(songs, mode)

    /** Saves [songs] as M4A files in Music/Kairos, whatever the remembered Download choice is. */
    fun saveToPhone(songs: List<SongEntity>) = enqueue(songs, DownloadMode.SAVE_TO_PHONE)

    private fun enqueue(songs: List<SongEntity>, mode: DownloadMode) {
        val todo = songs.filter { song ->
            if (!song.isOnline || song.isStream || song.id in _downloading.value) return@filter false
            when (mode) {
                DownloadMode.SAVE_TO_PHONE -> song.fileName !in _savedToPhone.value
                DownloadMode.SAVE_VIDEO_TO_PHONE -> song.fileName !in _videoToPhone.value
                DownloadMode.AUDIO_ONLY -> song.fileName !in _downloaded.value
                DownloadMode.AUDIO_VIDEO -> song.fileName !in _downloaded.value || song.fileName !in _downloadedVideo.value
            }
        }.distinctBy { it.id }
        if (todo.isEmpty()) {
            if (songs.isNotEmpty()) notify(when (mode) {
                DownloadMode.SAVE_TO_PHONE -> "Already saved to Music/${PhoneSaver.FOLDER}"
                DownloadMode.SAVE_VIDEO_TO_PHONE -> "Video already saved to Movies/${PhoneSaver.FOLDER}"
                DownloadMode.AUDIO_ONLY -> "Already downloaded"
                DownloadMode.AUDIO_VIDEO -> "Audio and video already downloaded"
            })
            return
        }
        if (!networkUp.value) { notify("Downloading needs a connection"); return }
        if (mode.toPhone && PhoneSaver.needsPermission &&
            app.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            _askStorage.tryEmit(Unit)
            notify("Allow storage access, then try again")
            return
        }
        start(todo.map { DownloadTask(it, mode) })
        val name = if (todo.size == 1) todo[0].title else "${todo.size} songs"
        notify(when (holdNow()) {
            DownloadHold.PAUSED -> "$name added. Downloads are paused"
            DownloadHold.WIFI -> "$name added. Waiting for Wi-Fi"
            else -> if (mode.toPhone) "Saving $name" else "Downloading $name"
        })
    }

    private fun start(list: List<DownloadTask>) {
        val new = list.filter { tasks.putIfAbsent(it.song.id, it) == null }
        if (new.isEmpty()) return
        _downloading.update { m -> m + new.associate { it.song.id to 0f } }
        val ids = new.mapTo(HashSet()) { it.song.id }
        if (failedTasks.value.any { it.song.id in ids }) setFailed { l -> l.filterNot { it.song.id in ids } }
        scope.launch {
            // Downloads need their rows, so they show up offline under Downloads.
            ct.db.songs().upsertAll(new.filterNot { it.mode.toPhone }.map { it.song })
            // Cancelled in the meantime: not waiting any more.
            line.add(new.filter { tasks[it.song.id] === it })
            lineChanged.update { it + 1 }
            repeat(new.size) { queue.send(Unit) }
        }
    }

    /** Stops a download (or takes it out of the queue) and deletes what was saved of it. */
    fun cancelDownload(song: SongEntity) {
        val task = tasks.remove(song.id) ?: return
        line.remove(song.id)
        _downloading.update { it - song.id }
        val job = jobs.remove(song.id)
        scope.launch(Dispatchers.IO) {
            job?.cancelAndJoin()
            cleanUp(task)
            refreshDownloads()
        }
    }

    fun removeDownload(song: SongEntity) = removeDownloads(listOf(song))

    fun removeDownloads(songs: List<SongEntity>) {
        val ids = songs.mapTo(HashSet()) { it.id }
        val artInUse = downloads.value.filter { it.id !in ids }.mapTo(HashSet()) { it.artUrl }
        scope.launch(Dispatchers.IO) {
            songs.forEach { song ->
                source.removeDownload(app, song.fileName)
                if (song.artUrl !in artInUse) ct.artwork.unkeep(song)
            }
            refreshDownloads()
            cacheChanged.value++
        }
    }

    /** Deletes only the music videos; the songs stay downloaded. */
    fun removeVideos(songs: List<SongEntity>) {
        scope.launch(Dispatchers.IO) {
            songs.forEach { source.removeVideoDownload(app, it.fileName) }
            refreshDownloads()
            cacheChanged.value++
        }
    }

    /** Every download, the unfinished ones too. */
    fun removeAllDownloads() {
        tasks.clear()
        line.clear()
        setFailed { emptyList() }
        _downloading.value = emptyMap()
        val running = jobs.values.toList()
        scope.launch(Dispatchers.IO) {
            running.forEach { it.cancelAndJoin() }
            source.removeAllDownloads(app)
            ct.artwork.unkeepAll()
            refreshDownloads()
            cacheChanged.value++
        }
    }

    private suspend fun runDownloads() {
        for (signal in queue) {
            holdFlow.first { it == DownloadHold.NONE } // paused, no connection, Offline mode or not on Wi-Fi: wait here
            val task = line.next() ?: continue // cancelled while waiting
            lineChanged.update { it + 1 }
            val song = task.song
            if (tasks[song.id] !== task) continue
            var failed: Exception? = null
            var partialFailure: Exception? = null
            val job = scope.launch {
                var shown = 0f
                // Every 2%: enough to look alive, few enough not to redraw lists constantly.
                val report = { p: Float ->
                    if (p - shown >= 0.02f || p >= 1f) {
                        shown = p
                        _downloading.update { if (song.id in it) it + (song.id to p) else it }
                    }
                }
                // A whole playlist to save is hundreds of requests: they take turns.
                try { youtubePace.at(Urgency.LATER, asked = true) {
                    when (task.mode) {
                        DownloadMode.SAVE_TO_PHONE -> {
                            val tmp = File(app.cacheDir, "save/${song.fileName}.m4a").apply { parentFile?.mkdirs() }
                            try {
                                source.fetchM4a(song, tmp) { p -> report(p * 0.95f) }
                                val lyrics = runCatchingCancellable { ct.lyrics.textFor(song, ct.settings.settings.value) }.getOrNull()
                                val file = PhoneSaver.save(app, song, tmp, ct.artwork.load(song, 720), lyrics)
                                markOnPhone("ids", _savedToPhone, song.fileName, file)
                            } finally { tmp.delete() }
                        }
                        DownloadMode.SAVE_VIDEO_TO_PHONE -> {
                            val tmp = File(app.cacheDir, "save/${song.fileName}.mp4").apply { parentFile?.mkdirs() }
                            try {
                                source.fetchMp4Video(song, tmp, ct.settings.settings.value.downloadVideoQuality) { p -> report(p * 0.95f) }
                                val file = PhoneSaver.saveVideo(app, song, tmp)
                                markOnPhone("video_ids", _videoToPhone, song.fileName, file)
                            } finally { tmp.delete() }
                        }
                        DownloadMode.AUDIO_ONLY, DownloadMode.AUDIO_VIDEO -> {
                            if (!source.isDownloaded(app, song)) source.download(app, song, com.skarif.kairos.data.StreamTier.forDownload(ct.settings.settings.value)) { p ->
                                report(if (task.mode == DownloadMode.AUDIO_VIDEO) p * 0.45f else p)
                            }
                            // The cover and lyrics go with the song, so it looks and reads the same offline.
                            runCatchingCancellable { ct.artwork.keep(song) }
                            runCatchingCancellable { ct.lyrics.textFor(song, ct.settings.settings.value) }
                            if (task.mode == DownloadMode.AUDIO_VIDEO && song.fileName !in _downloadedVideo.value) {
                                try {
                                    source.downloadVideo(app, song, com.skarif.kairos.data.StreamTier.forDownload(ct.settings.settings.value), ct.settings.settings.value.downloadVideoQuality) { p -> report(0.45f + p * 0.55f) }
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { partialFailure = e }
                            }
                        }
                    }
                } } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = e
                }
            }
            jobs[song.id] = job
            // Paused in the moment between being picked and being listed in [jobs].
            if (holdNow().stopsRunning) job.cancel()
            job.join()
            jobs.remove(song.id)
            // The connection went (Android may say so a moment after the download fails), or Offline mode
            // stopped it: the song stays in the queue and carries on later.
            val paused = job.isCancelled ||
                ((failed ?: partialFailure) is IOException && withTimeoutOrNull(2_000) { networkUp.first { !it } } != null)
            if (paused && tasks[song.id] === task) {
                when (holdNow()) {
                    DownloadHold.PAUSED -> {} // asked for on the page, which shows it
                    DownloadHold.WIFI -> notify("Downloads are waiting for Wi-Fi")
                    else -> notify("Downloads paused. They carry on when you're back online")
                }
                line.putBack(task)
                lineChanged.update { it + 1 }
                queue.send(Unit)
                continue
            }
            val wasCancelled = !tasks.remove(song.id, task)
            val problem = failed ?: partialFailure?.takeIf { it.message?.startsWith("No matching video") != true } // trying again won't find one
            if (!wasCancelled && problem != null) {
                val reason = (if (failed == null) "Video: " else "") + describeError(problem).removeSuffix(".")
                setFailed { l -> l.filterNot { it.song.id == song.id } + DownloadTask(song, task.mode, reason) }
            }
            if (!wasCancelled) _downloading.update { it - song.id }
            refreshDownloads()
            cacheChanged.value++
            when {
                wasCancelled -> {}
                failed != null -> notify("Couldn't download ${song.title}: ${describeError(failed).removeSuffix(".")}")
                task.mode == DownloadMode.SAVE_TO_PHONE && _downloading.value.isEmpty() -> notify("Saved to Music/${PhoneSaver.FOLDER}")
                task.mode == DownloadMode.SAVE_VIDEO_TO_PHONE && _downloading.value.isEmpty() -> notify("Video saved to Movies/${PhoneSaver.FOLDER}")
                partialFailure != null && _downloading.value.isEmpty() -> notify(
                    if (partialFailure.message?.startsWith("No matching video") == true) "Audio downloaded; no matching video for ${song.title}"
                    else "Audio downloaded; video download failed for ${song.title}"
                )
                _downloading.value.isEmpty() -> notify(if (task.mode == DownloadMode.AUDIO_VIDEO) "Downloaded audio and video for ${song.title}" else "Downloaded ${song.title}")
            }
            if (task.mode == DownloadMode.SAVE_TO_PHONE && failed == null && !wasCancelled && _downloading.value.isEmpty()) onSavedToPhone()
        }
    }

    // ---- Liked artists, albums and playlists -----------------------------------------------------

    /** Saved as JSON on the phone, newest first, so the Library tiles work offline. */
    private val likesPrefs = app.getSharedPreferences("liked_online", Context.MODE_PRIVATE)

    private fun loadLikes(key: String): List<OnlineItem> = runCatching {
        val arr = JSONArray(likesPrefs.getString(key, "[]"))
        (0 until arr.length()).mapNotNull { itemFromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private val _likedArtists = MutableStateFlow(loadLikes("artists").filterIsInstance<OnlineItem.Artist>())
    val likedArtists: StateFlow<List<OnlineItem.Artist>> = _likedArtists.asStateFlow()
    private val _likedCollections = MutableStateFlow(loadLikes("collections").filterIsInstance<OnlineItem.Collection>())
    val likedCollections: StateFlow<List<OnlineItem.Collection>> = _likedCollections.asStateFlow()

    /** What you opened from Search (songs, artists, albums, playlists), newest first, for "Recently searched". */
    private val _recentSearched = MutableStateFlow(loadLikes("recent_searched"))
    val recentSearched: StateFlow<List<OnlineItem>> = _recentSearched.asStateFlow()

    fun rememberSearched(item: OnlineItem) {
        _recentSearched.value = (listOf(item) + _recentSearched.value.filterNot { it.key == item.key }).take(20)
        saveLikes("recent_searched", _recentSearched.value)
    }

    fun clearSearched() { _recentSearched.value = emptyList(); saveLikes("recent_searched", emptyList()) }

    private fun saveLikes(key: String, items: List<OnlineItem>) =
        likesPrefs.edit().putString(key, JSONArray().apply { items.forEach { put(it.toJson()) } }.toString()).apply()

    /** Liked artists, albums and playlists, for a backup. */
    fun likesJson(): JSONObject = JSONObject()
        .put("artists", JSONArray().apply { _likedArtists.value.forEach { put(it.toJson()) } })
        .put("collections", JSONArray().apply { _likedCollections.value.forEach { put(it.toJson()) } })

    /** Downloaded songs (and whether their video is too), for a backup. */
    fun downloadsForBackup(): Map<Long, Boolean> = downloadedIds.value.associateWith { it in downloadedVideoIds.value }

    fun importedFrom(): Map<Long, String> = importPrefs.all.mapNotNull { (link, id) -> (id as? Long)?.let { it to link } }.toMap()
    fun setImportedFrom(playlistId: Long, link: String) = importPrefs.edit().putLong(link, playlistId).apply()

    /** Fetches a restored backup's downloads again, videos where there were videos. */
    fun downloadAgain(songs: List<SongEntity>, withVideo: Set<Long>) {
        val (video, audio) = songs.partition { it.id in withVideo }
        if (audio.isNotEmpty()) download(audio, DownloadMode.AUDIO_ONLY)
        if (video.isNotEmpty()) download(video, DownloadMode.AUDIO_VIDEO)
    }

    /** Adds a backup's likes after the ones already here; nothing is removed. */
    fun mergeLikes(o: JSONObject) {
        fun items(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).mapNotNull { itemFromJson(a.getJSONObject(it)) } }.orEmpty()
        _likedArtists.update { mine -> (mine + items("artists").filterIsInstance<OnlineItem.Artist>()).distinctBy { it.name.lowercase() } }
        _likedCollections.update { mine -> (mine + items("collections").filterIsInstance<OnlineItem.Collection>()).distinctBy { it.id } }
        saveLikes("artists", _likedArtists.value)
        saveLikes("collections", _likedCollections.value)
    }

    fun isLiked(id: String) = _likedArtists.value.any { it.id == id } || _likedCollections.value.any { it.id == id }

    /** Likes or unlikes an artist (by channel id; artists found by name are matched by name too). */
    fun toggleLike(artist: OnlineItem.Artist) {
        val had = _likedArtists.value.any { it.id == artist.id || it.name.equals(artist.name, true) }
        _likedArtists.value = if (had) _likedArtists.value.filterNot { it.id == artist.id || it.name.equals(artist.name, true) }
        else listOf(artist) + _likedArtists.value
        saveLikes("artists", _likedArtists.value)
        notify(if (had) "Removed ${artist.name} from your artists" else "Added ${artist.name} to your artists")
    }

    fun toggleLike(collection: OnlineItem.Collection) {
        val had = _likedCollections.value.any { it.id == collection.id }
        _likedCollections.value = if (had) _likedCollections.value.filterNot { it.id == collection.id }
        else listOf(collection) + _likedCollections.value
        saveLikes("collections", _likedCollections.value)
        notify(if (had) "Removed ${collection.title} from your albums" else "Added ${collection.title} to your albums")
    }

    // ---- Playlist import (links, files and lists) ------------------------------------------------

    sealed interface ImportState {
        data object Idle : ImportState
        data object Reading : ImportState
        /** Reading a long playlist page by page; [total] is 0 when the source does not say. */
        data class Reading2(val read: Int, val total: Int) : ImportState
        data class Matching(val name: String, val done: Int, val total: Int, val found: Int) : ImportState
        data class Done(
            val name: String, val playlistId: Long, val found: Int, val total: Int,
            val missing: List<SpotifyImport.Track>, val maybeCut: Boolean,
            val whyCut: String? = null,
            /** "Spotify", "YouTube Music", "Apple Music", "Deezer" or "file". */
            val provider: String = "",
            /** Set when the same link was imported before: this many new songs were added to that playlist. */
            val added: Int? = null,
        ) : ImportState
        data class Failed(val message: String) : ImportState
    }

    private val _import = MutableStateFlow<ImportState>(ImportState.Idle)
    val import: StateFlow<ImportState> = _import.asStateFlow()
    private var importJob: Job? = null

    fun resetImport() { importJob?.cancel(); _import.value = ImportState.Idle }

    /** A playlist as read from its service. [direct] is index-aligned with the tracks when the songs are already online songs (YouTube). */
    private class Fetched(val provider: String, val list: SpotifyImport.Source, val direct: List<SongEntity>? = null)

    /** Reads the playlist behind [t]. Blocking network work: run on IO. */
    private suspend fun fetchPlaylist(s: OnlineMusic, t: PlaylistLink): Fetched = when (t) {
        is PlaylistLink.Spotify -> {
            val conn = URL(SpotifyImport.embedUrl(t.kind, t.id)).openConnection() as HttpURLConnection
            val html = try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 20_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36")
                if (conn.responseCode == 404) error("Spotify can't find it. Is the playlist public?")
                conn.inputStream.use { it.readBytes().decodeToString() }
            } finally {
                conn.disconnect()
            }
            val first = SpotifyImport.parse(html)
            // Playlists past the embed's 100: read the rest with the page's own anonymous token.
            Fetched("Spotify", if (t.kind == "playlist") {
                SpotifyImport.fetchAll(t.id, html, first) { n, total -> _import.value = ImportState.Reading2(n, total) }
            } else first)
        }
        is PlaylistLink.Deezer ->
            Fetched("Deezer", DeezerImport.fetch(t.kind, t.id) { n, total -> _import.value = ImportState.Reading2(n, total) })
        is PlaylistLink.Apple -> Fetched("Apple Music", AppleImport.fetch(t.url))
        is PlaylistLink.Short -> fetchPlaylist(s, PlaylistLinks.parse(WebText.resolve(t.url)).takeIf { it !is PlaylistLink.Short } ?: error("That link doesn't lead to a playlist or album."))
        is PlaylistLink.YouTube -> {
            // Already YouTube songs: nothing to search for, so the match is exact.
            val col = s.playlist("https://www.youtube.com/playlist?list=${t.listId}") { n -> _import.value = ImportState.Reading2(n, 0) }
            val tracks = col.songs.map { SpotifyImport.Track(it.title, it.artist, it.durationMs) }
            Fetched("YouTube Music", SpotifyImport.Source(col.title, col.owner, col.art, tracks, full = true), col.songs)
        }
    }

    /** Playlists made from a link, so importing it again brings the new songs instead of a second copy. */
    private val importPrefs = app.getSharedPreferences("imports", Context.MODE_PRIVATE)

    /**
     * A public playlist or album link of Spotify, YouTube Music, Apple Music or Deezer → a Kairos playlist.
     * Songs that come from YouTube are used as they are; the others are matched (see [match]).
     */
    fun importPlaylist(link: String) {
        val target = PlaylistLinks.parse(link)
        if (target == null) {
            _import.value = ImportState.Failed(
                if (MusicLinks.parse(link) is MusicLink.Song) "That link is one song, not a playlist. Share it to Kairos to play it."
                else "That isn't a link I can read. Paste a Spotify, YouTube Music, Apple Music or Deezer playlist or album link.",
            )
            return
        }
        runImport(key = target.toString()) { fetchPlaylist(source, target) }
    }

    /** A list of songs from a file or pasted text (see [ListImport]). */
    fun importList(name: String, text: String) {
        val tracks = ListImport.parse(text).take(5000)
        if (tracks.isEmpty()) { _import.value = ImportState.Failed("No songs found in it. It needs a title and an artist for each song."); return }
        runImport(key = null) { Fetched("file", SpotifyImport.Source(name, null, null, tracks, full = true)) }
    }

    private fun runImport(key: String?, fetch: suspend () -> Fetched) {
        if (!networkUp.value) { _import.value = ImportState.Failed(offlineMessage()); return }
        importJob?.cancel()
        importJob = scope.launch {
            _import.value = ImportState.Reading
            try {
                val fetched = withContext(Dispatchers.IO) { fetch() }
                val list = fetched.list
                if (list.tracks.isEmpty()) error("That playlist is empty, or private.")
                val found = youtubePace.at(Urgency.SOON, asked = true) { match(list, fetched.direct) }
                val songs = found.filterNotNull().distinctBy { it.id }
                if (songs.isEmpty()) error("None of its ${list.tracks.size} songs could be found.")
                ct.db.songs().upsertAll(songs.filter { it.isOnline })
                seen(songs)
                val lists = ct.db.playlists()
                // Imported before and still here: only what's new is added, at the end, so your own changes stay.
                val before = key?.let { importPrefs.getLong(it, 0L) }?.takeIf { id -> id != 0L && lists.allLists().any { it.id == id } }
                val id: Long
                var added: Int? = null
                if (before != null) {
                    val there = lists.songIds(before).toHashSet()
                    val new = songs.map { it.id }.filter { it !in there }
                    if (new.isNotEmpty()) lists.append(before, new)
                    id = before
                    added = new.size
                } else {
                    id = lists.create(list.name, songs.map { it.id })
                    if (key != null) importPrefs.edit().putLong(key, id).apply()
                    list.cover?.let { url -> withContext(Dispatchers.IO) { WebText.image(url)?.let { saveCover(id, it) } } }
                }
                _import.value = ImportState.Done(
                    list.name, id, songs.size, list.tracks.size,
                    list.tracks.filterIndexed { i, _ -> found[i] == null }, list.maybeCut || list.whyCut != null, list.whyCut, fetched.provider, added,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _import.value = ImportState.Failed(
                    e.message?.takeIf { it.isNotBlank() && e is IllegalStateException } ?: failMessage(e),
                )
            }
        }
    }

    /**
     * The songs of [list], index for index; null where nothing fits. Online first, so an imported playlist
     * plays the same everywhere; a file on this phone stands in when a song can't be found online.
     */
    private suspend fun match(list: SpotifyImport.Source, direct: List<SongEntity>?): Array<SongEntity?> {
        val local = ct.db.songs().observeAll().first().filterNot { it.isOnline }.groupBy { SpotifyImport.key(it.title) }
        val found = arrayOfNulls<SongEntity>(list.tracks.size)
        val done = java.util.concurrent.atomic.AtomicInteger()
        val hits = java.util.concurrent.atomic.AtomicInteger()
        val gate = Semaphore(5)
        coroutineScope {
            list.tracks.forEachIndexed { i, t ->
                launch {
                    gate.withPermit {
                        val artist = SpotifyImport.firstArtist(t.artist).lowercase()
                        found[i] = direct?.getOrNull(i) ?: findOnline(t)
                            ?: local[SpotifyImport.key(t.title)]?.firstOrNull { artist.isEmpty() || artist in it.artist.lowercase() }
                        if (found[i] != null) hits.incrementAndGet()
                        _import.value = ImportState.Matching(list.name, done.incrementAndGet(), list.tracks.size, hits.get())
                    }
                }
            }
        }
        return found
    }

    private suspend fun findOnline(t: SpotifyImport.Track): SongEntity? = runCatchingCancellable {
        // "(feat. …)" and "[From …]" make the search worse, not better; "(Remix)" is part of which song it is.
        val plain = t.title.replace(Regex("""(?i)\s*[(\[](?:feat|ft|featuring|with|from)\b[^)\]]*[)\]]"""), "").trim().ifEmpty { t.title }
        withTimeoutOrNull(20_000) { source.findSong(plain, SpotifyImport.firstArtist(t.artist)) }
    }.getOrNull()

    /** Puts [song] in for a [missing] one of the last import, at the end of its playlist. */
    fun fixMissing(missing: SpotifyImport.Track, song: SongEntity) {
        val done = _import.value as? ImportState.Done ?: return
        scope.launch {
            if (song.isOnline) ct.db.songs().upsertAll(listOf(song))
            if (song.id !in ct.db.playlists().songIds(done.playlistId)) ct.db.playlists().append(done.playlistId, listOf(song.id))
            _import.update { st -> if (st is ImportState.Done && st.playlistId == done.playlistId && missing in st.missing) st.copy(missing = st.missing - missing, found = st.found + 1) else st }
        }
    }

    // ---- Opening links ---------------------------------------------------------------------------

    /** Where a link leads inside Kairos. */
    sealed interface LinkTarget {
        class Play(val song: SongEntity) : LinkTarget
        class Collection(val id: String) : LinkTarget
        class Artist(val id: String) : LinkTarget
        class Search(val query: String) : LinkTarget
        class Import(val link: String) : LinkTarget
    }

    /** Works out where [text] (a link, or a message with one in it) leads. Throws IllegalStateException with a plain message when it leads nowhere. */
    suspend fun openLink(text: String): LinkTarget {
        val link = MusicLinks.parse(text) ?: error("No music link in that. Kairos opens YouTube, Spotify, Apple Music and Deezer links.")
        if (!networkUp.value) error(offlineMessage())
        return try { withContext(Dispatchers.IO) { target(link, text) } }
        catch (e: CancellationException) { throw e }
        catch (e: IllegalStateException) { throw e }
        catch (e: Exception) { error(failMessage(e)) }
    }

    private suspend fun target(link: MusicLink, text: String): LinkTarget = when (link) {
        is MusicLink.Song -> {
            if (link.service == MusicLink.Service.YOUTUBE) LinkTarget.Play((source.song(link.id) ?: error("That video can't be played.")).also { seen(listOf(it)) })
            else {
                val t = when (link.service) {
                    MusicLink.Service.SPOTIFY -> SpotifyImport.parseSong(WebText.get(SpotifyImport.embedUrl("track", link.id), "Spotify"))
                    MusicLink.Service.DEEZER -> DeezerImport.parseSong(WebText.get("https://api.deezer.com/track/${link.id}", "Deezer"))
                    else -> AppleImport.parseSong(WebText.get(AppleImport.songUrl(link.id, link.country), "Apple Music"))
                } ?: error("${link.service.label} didn't say which song that is.")
                // Not found for sure: the search page, filled in, rather than a wrong song.
                findOnline(t)?.let { seen(listOf(it)); LinkTarget.Play(it) } ?: LinkTarget.Search("${t.title} ${SpotifyImport.firstArtist(t.artist)}")
            }
        }
        is MusicLink.Songs -> (link.link as? PlaylistLink.YouTube)?.let { LinkTarget.Collection("https://www.youtube.com/playlist?list=${it.listId}") } ?: LinkTarget.Import(text)
        is MusicLink.Artist -> LinkTarget.Artist(link.url)
        is MusicLink.Search -> LinkTarget.Search(link.query)
        is MusicLink.Short -> {
            val to = WebText.resolve(link.url)
            val next = MusicLinks.parse(to)
            if (next == null || next is MusicLink.Short) error("That link doesn't lead to music Kairos can open.")
            target(next, to)
        }
    }

    // ---- Search ----------------------------------------------------------------------------

    private val query = MutableStateFlow("")
    private val _kind = MutableStateFlow(OnlineKind.SONGS)
    val kind: StateFlow<OnlineKind> = _kind.asStateFlow()

    /** Search looks online (true) or in your library (false). */
    private val _searchOnline = MutableStateFlow(true)
    val searchOnline: StateFlow<Boolean> = _searchOnline.asStateFlow()
    fun setSearchOnline(on: Boolean) { _searchOnline.value = on }

    fun setQuery(q: String) { query.value = q }
    fun setKind(k: OnlineKind) { _kind.value = k }

    /** Completions for what's being typed. */
    val suggestions: StateFlow<List<String>> = query.debounce { if (it.isBlank()) 0L else 180L }
        .distinctUntilChanged()
        .mapLatest { q -> if (q.isBlank() || !networkUp.value || !_searchOnline.value) emptyList() else source.suggestions(q) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _results = MutableStateFlow(OnlineResults())
    val results: StateFlow<OnlineResults> = _results.asStateFlow()
    private var moreJob: Job? = null

    private fun runSearch(q: String, k: OnlineKind) {
        moreJob?.cancel()
        if (q.isBlank()) { _results.value = OnlineResults(kind = k); return }
        if (!networkUp.value) { _results.value = OnlineResults(q, k, error = offlineMessage()); return }
        moreJob = scope.launch {
            _results.value = OnlineResults(q, k, loading = true)
            _results.value = try {
                val page = source.search(q, k)
                seenItems(page.items)
                OnlineResults(q, k, page.items, page = page)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                OnlineResults(q, k, error = failMessage(e))
            }
        }
    }

    /** Online songs for [q], for pickers (new playlist). Empty when offline or on failure; never throws. */
    suspend fun searchSongs(q: String): List<SongEntity> {
        if (q.isBlank() || !networkUp.value) return emptyList()
        return try {
            source.search(q.trim(), OnlineKind.SONGS).items.filterIsInstance<OnlineItem.Track>().map { it.song }.also(seen)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
    }

    /** Next page of the current results; call when the list nears its end. */
    fun loadMore() {
        val r = _results.value
        if (r.loading || !r.hasMore || moreJob?.isActive == true) return
        moreJob = scope.launch {
            _results.value = r.copy(loading = true)
            _results.value = try {
                val page = source.search(r.query, r.kind, r.page)
                seenItems(page.items)
                val known = r.items.mapTo(HashSet()) { it.key }
                r.copy(items = r.items + page.items.filter { it.key !in known }, loading = false, page = page)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                r.copy(loading = false) // keep what's shown; scrolling again retries
            }
        }
    }

    fun retrySearch() = runSearch(query.value, _kind.value)

    // ---- Radio ------------------------------------------------------------------------------

    private val radioCache = java.util.concurrent.ConcurrentHashMap<RadioLanguage, List<SongEntity>>()

    /** Live music stations in [lang], kept for this run of the app once loaded. */
    suspend fun radioStations(lang: RadioLanguage): Loadable<List<SongEntity>> {
        radioCache[lang]?.let { return Loadable.Ready(it) }
        if (!networkUp.value) return Loadable.Failed("Radio needs a connection")
        return try { Loadable.Ready(RadioStations.load(lang, app.cacheDir).also { seen(it); radioCache[lang] = it }) }
        catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
    }

    // ---- Podcasts ---------------------------------------------------------------------------

    private val podcastCache = java.util.concurrent.ConcurrentHashMap<String, List<Any>>()

    /** Loads through [podcastCache] (kept for this run of the app), so going back and forth costs nothing. */
    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> cachedPodcasts(key: String, load: suspend () -> List<T>): Loadable<List<T>> {
        podcastCache[key]?.let { return Loadable.Ready(it as List<T>) }
        if (!networkUp.value) return Loadable.Failed("Podcasts need a connection")
        return try { Loadable.Ready(load().also { podcastCache[key] = it }) }
        catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
    }

    suspend fun podcastsTop(lang: RadioLanguage) = cachedPodcasts("top:$lang") { Podcasts.top(lang) }
    suspend fun podcastSearch(term: String) = cachedPodcasts("q:${term.trim().lowercase()}") { Podcasts.search(term.trim()) }
    /** Podcast playlists on YouTube for [term]; albums are left out, since a "podcast" search turns up music ones too. */
    suspend fun youtubePodcasts(term: String) = cachedPodcasts("yt:${term.trim().lowercase()}") {
        source.search("${term.trim()} podcast", OnlineKind.PLAYLISTS).items.filterIsInstance<OnlineItem.Collection>().filterNot { it.isAlbum }
    }
    suspend fun podcastEpisodes(p: Podcast) = cachedPodcasts("feed:${p.feed}") { Podcasts.episodes(p).also(seen) }

    // ---- Pages: album, playlist, artist ----------------------------------------------------

    suspend fun collection(id: String): Loadable<OnlineCollection> {
        return try { Loadable.Ready(source.collection(id).also { seen(it.songs) }) }
        catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
    }

    /** [id] "_" means "find them by [name]" (from the player or a song's menu, where only the name is known). */
    suspend fun artist(id: String, name: String): Loadable<OnlineArtist> {
        return try {
            val channel = if (id.isNotBlank() && id != "_" && !id.startsWith("_:")) id else
                source.search(name, OnlineKind.ARTISTS).items.filterIsInstance<OnlineItem.Artist>()
                    .let { l -> l.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) } ?: l.firstOrNull() }?.id ?: "" // a fan's channel can come first
            Loadable.Ready(source.artist(channel, name).also { seen(it.songs) })
        }
        catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
    }

    /**
     * The online album that matches a local one, or null when there is none. Searches
     * "Albums & playlists" for the title and artist and loads the album that is the same one;
     * null rather than some other album.
     */
    suspend fun findAlbum(title: String, artist: String): Loadable<OnlineCollection?> {
        return try {
            val albums = source.search("$title $artist".trim(), OnlineKind.PLAYLISTS).items
                .filterIsInstance<OnlineItem.Collection>().filter { it.isAlbum }
            val who = artist.takeUnless { it == "Various artists" }.orEmpty() // a compilation's online owner is a label
            val hit = LyricsMatch.best(title, who, 0.0, albums.map { LyricsMatch.Candidate(it.title, it.owner.orEmpty(), 0.0, it) })
            Loadable.Ready(hit?.let { source.collection(it.id).also { c -> seen(c.songs) } })
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
    }

    /** Songs for radio and autoplay after [song]; empty when offline or on failure. */
    suspend fun radio(song: SongEntity): List<SongEntity> {
        if (!networkUp.value) return emptyList()
        return try { source.radio(song).also(seen) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
    }

    /** The song of a [video] as the source has it: its own cover, its real artist. Null when there is no sure one, or no connection. */
    suspend fun songFor(video: SongEntity): SongEntity? {
        if (!networkUp.value) return null
        return try { songOf(video, source.findSong(video.title, video.artist))?.also { seen(listOf(it)) } }
        catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }

    private val _checks = MutableStateFlow<Loadable<List<OnlineCheck>>?>(null)
    val checks: StateFlow<Loadable<List<OnlineCheck>>?> = _checks.asStateFlow()

    /** Settings > Online check. */
    fun runChecks() {
        if (_checks.value == Loadable.Loading) return
        scope.launch {
            _checks.value = Loadable.Loading
            _checks.value = if (!networkUp.value) Loadable.Failed(offlineMessage())
            else try { Loadable.Ready(source.diagnose()) } catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
        }
    }

    // ---- Explore ---------------------------------------------------------------------------

    private val _explore = MutableStateFlow<ExploreState>(ExploreState.Loading)
    val explore: StateFlow<ExploreState> = _explore.asStateFlow()
    private var exploreJob: Job? = null
    private val exploreFile get() = File(app.filesDir, "explore.json")

    /** Shows the saved Explore at once, and rebuilds it when it's old, missing, or [force]d. */
    /** When the shelves on Home were built (from the cache's time stamp, or a fresh load). */
    private var exploreAt = 0L
    /** Refreshes in a row that didn't get every shelf, and when the last one was. */
    private var exploreMisses = 0
    private var exploreTried = 0L

    /**
     * Auto refresh: Home rebuilds itself, quietly in place, when its shelves are over an hour old or
     * were made for another part of the day (the "afternoon mix" in the evening), and sooner when the
     * last refresh didn't get every shelf (see [homeIsDue]). Called when Home
     * shows, when the app comes back, and every few minutes while Home is open. Nothing happens
     * offline, while a load is running, or when Home hasn't loaded at all yet (loadExplore does that).
     */
    fun refreshExploreIfStale() {
        if (_explore.value !is ExploreState.Ready || exploreAt == 0L || !networkUp.value) return
        val now = System.currentTimeMillis()
        val period = { t: Long -> dayPart(java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).hour) }
        if (homeIsDue(now, exploreAt, exploreMisses, exploreTried, period(now) != period(exploreAt))) loadExplore(force = true, asked = false)
    }

    private fun dayPart(hour: Int) = when (hour) { in 5..11 -> 0; in 12..16 -> 1; in 17..21 -> 2; else -> 3 }

    /** [asked]: you asked for it, so it is tried even while YouTube wants a pause. */
    fun loadExplore(force: Boolean = false, asked: Boolean = force) {
        if (exploreJob?.isActive == true) return
        exploreJob = scope.launch {
            val cached = if (_explore.value is ExploreState.Ready) null else withContext(Dispatchers.IO) { readExplore() }
            if (cached != null) { _explore.value = ExploreState.Ready(cached.second, refreshing = false); exploreAt = cached.first }
            val current = (_explore.value as? ExploreState.Ready)?.shelves
            val fresh = cached != null && System.currentTimeMillis() - cached.first < EXPLORE_TTL_MS
            if (!force && (fresh || current != null && cached == null)) return@launch
            if (!networkUp.value) {
                if (current == null) _explore.value = ExploreState.Failed(offlineMessage())
                return@launch
            }
            _explore.value = if (current != null) ExploreState.Ready(current, refreshing = true) else ExploreState.Loading
            // Behind what is on screen it can take its time; an empty Home can't.
            val (got, missing) = youtubePace.at(if (current == null) Urgency.SOON else Urgency.LATER, asked) { buildExplore(source.name) }
            exploreTried = System.currentTimeMillis()
            exploreMisses = if (missing.isEmpty()) 0 else exploreMisses + 1
            when {
                got.isNotEmpty() -> {
                    // A shelf that couldn't be had stays as it was, and Home keeps its old time: not all of it is new.
                    val shelves = keepShelves(current.orEmpty(), got, missing)
                    _explore.value = ExploreState.Ready(shelves, refreshing = false)
                    if (missing.isEmpty()) exploreAt = exploreTried
                    else if (exploreAt == 0L) exploreAt = exploreTried - EXPLORE_TTL_MS
                    withContext(Dispatchers.IO) { writeExplore(shelves) }
                }
                current != null -> _explore.value = ExploreState.Ready(current, refreshing = false)
                else -> _explore.value = ExploreState.Failed(
                    if (youtubePace.resting) "$REFUSED_HERE. Mobile data or another Wi-Fi may work, or try again in a while."
                    else "Couldn't reach ${source.name}. Try again in a moment.",
                )
            }
        }
    }

    /** Shelves built from what you listen to, fetched together, and the places (see [keepShelves]) of those that failed. */
    private suspend fun buildExplore(sourceName: String): Pair<List<Shelf>, Set<String>> = coroutineScope {
        val songs = ct.db.songs().observeAll().first()
        val byId = songs.associateBy { it.id }
        val monthAgo = System.currentTimeMillis() - 30L * 24 * 3600_000
        val events = ct.db.playEvents().observeAll().first().filter { it.listenedMs >= 30_000 }
        val recentEvents = events.filter { it.startedAt >= monthAgo }.ifEmpty { events }
        val topSongs = recentEvents.groupingBy { it.songId }.eachCount().entries
            .sortedByDescending { it.value }.mapNotNull { byId[it.key] }
        val topArtists = recentEvents.mapNotNull { byId[it.songId]?.artist?.substringBefore(",")?.substringBefore(" & ")?.trim() }
            .filter { it.isNotBlank() && !it.startsWith("Unknown") }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(4)
        val now = LocalDate.now()
        val month = now.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

        fun <T> safe(block: suspend () -> T?) = async {
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        }
        suspend fun tracks(q: String, n: Int) = source.search(q, OnlineKind.SONGS).items.filterIsInstance<OnlineItem.Track>().take(n)

        val picks = safe {
            // Mixes of what you play most (local songs are matched online first), woven together.
            val seeds = (topSongs.take(2) + recentlyStreamed.value.take(1)).distinctBy { it.title.lowercase() }.take(2)
            val mixes = seeds.map { seed -> async { runCatchingCancellable { source.radio(seed) }.getOrDefault(emptyList()) } }.awaitAll()
            val woven = mixes.flatMap { it.withIndex() }.sortedBy { it.index }.map { it.value }
                .distinctBy { SongMatch.titleKey(it.title) }.filter { m -> seeds.none { SongMatch.titleKey(it.title) == SongMatch.titleKey(m.title) } }
            val list = woven.ifEmpty { tracks("top hits ${now.year}", 20).map { it.song } }.take(20)
            list.takeIf { it.isNotEmpty() }?.let {
                Shelf("picks", "Quick picks", if (seeds.isEmpty()) "Popular right now" else "From what you play", ShelfStyle.PICKS, it.map(OnlineItem::Track))
            }
        }
        // One row is enough: the other artists are a tap away in "Your artists".
        val forArtist = topArtists.take(1).map { a ->
            safe { tracks(a, 12).takeIf { it.size >= 3 }?.let { Shelf("more:$a", "More from $a", null, ShelfStyle.CARDS, it) } }
        }
        val artists = safe {
            // Artists you liked first, then the ones you play most.
            val liked = _likedArtists.value
            val names = topArtists.filter { n -> liked.none { it.name.equals(n, true) } }
                .ifEmpty { if (liked.isEmpty()) listOf("Arijit Singh", "Taylor Swift", "Diljit Dosanjh", "The Weeknd") else emptyList() }
            val found = names.take(2).map { n -> async { runCatchingCancellable { source.search(n, OnlineKind.ARTISTS).items.firstOrNull() }.getOrNull() } }.awaitAll()
            (liked + found.filterNotNull()).distinctBy { it.key }.takeIf { it.size >= 2 }
                ?.let { Shelf("artists", if (topArtists.isEmpty() && liked.isEmpty()) "Artists to try" else "Your artists", null, ShelfStyle.ARTISTS, it) }
        }
        val playlists = safe {
            // Playlists around each of your artists, not one generic hits list.
            val qs = topArtists.take(2).map { "$it hits" }.ifEmpty { listOf("top hits ${now.year}") }
            val found = qs.map { q -> async { runCatchingCancellable { source.search(q, OnlineKind.PLAYLISTS).items }.getOrDefault(emptyList()) } }.awaitAll()
            found.flatMap { it.withIndex() }.sortedBy { it.index }.map { it.value }
                .distinctBy { it.key }.take(12).takeIf { it.isNotEmpty() }
                ?.let { Shelf("lists", "Playlists for you", null, ShelfStyle.CARDS, it) }
        }
        val fresh = safe {
            // New from your artists first, the month's general new songs behind them.
            val mine = topArtists.take(2).map { a ->
                async { runCatchingCancellable { tracks("$a new song ${now.year}", 8) }.getOrDefault(emptyList())
                    .filter { it.song.artist.contains(a, ignoreCase = true) } }
            }.awaitAll().flatMap { it.withIndex() }.sortedBy { it.index }.map { it.value }
            val rest = if (mine.size >= 10) emptyList() else tracks("new songs $month ${now.year}", 15)
            val woven = ArrayList<OnlineItem.Track>()
            var m = 0; var g = 0
            while (woven.size < 15 && (m < mine.size || g < rest.size)) {
                repeat(2) { if (m < mine.size) woven += mine[m++] }
                if (g < rest.size) woven += rest[g++]
            }
            woven.distinctBy { SongMatch.titleKey(it.song.title) }.takeIf { it.size >= 3 }
                ?.let { Shelf("new", "New releases", if (mine.isEmpty()) "$month ${now.year}" else "From your artists, and $month", ShelfStyle.CARDS, it) }
        }
        val charts = safe {
            source.search("top 50 ${now.year}", OnlineKind.PLAYLISTS).items.take(12).takeIf { it.isNotEmpty() }
                ?.let { Shelf("charts", "Charts", null, ShelfStyle.CARDS, it) }
        }
        val asked = listOf("picks" to picks) + forArtist.map { "more" to it } +
            listOf("artists" to artists, "lists" to playlists, "new" to fresh, "charts" to charts)
        val built = asked.map { (place, shelf) -> place to shelf.await() }
        val shelves = built.mapNotNull { it.second }
        shelves.forEach { seenItems(it.items) }
        shelves to built.filter { it.second == null }.mapTo(HashSet()) { it.first }
    }

    private val _mood = MutableStateFlow<Loadable<MoodPage>?>(null)
    val mood: StateFlow<Loadable<MoodPage>?> = _mood.asStateFlow()
    private val _moodIndex = MutableStateFlow(-1)
    val moodIndex: StateFlow<Int> = _moodIndex.asStateFlow()
    private var moodJob: Job? = null
    /** Mood pages already fetched this session: reopening one asks YouTube nothing. */
    private val moodCache = HashMap<Int, MoodPage>()

    /** Tapping a chip opens its page; tapping it again goes back to the shelves. */
    fun selectMood(i: Int) {
        moodJob?.cancel()
        if (_moodIndex.value == i || i !in EXPLORE_MOODS.indices) { _moodIndex.value = -1; _mood.value = null; return }
        _moodIndex.value = i
        moodCache[i]?.let { _mood.value = Loadable.Ready(it); return }
        val (label, words) = EXPLORE_MOODS[i]
        moodJob = scope.launch {
            _mood.value = Loadable.Loading
            _mood.value = if (!networkUp.value) Loadable.Failed(offlineMessage()) else try {
                coroutineScope {
                    // A mood through your taste first: your most-played and liked artists, searched
                    // with the mood, woven ahead of the generic list instead of a random YouTube page.
                    val byId = ct.db.songs().observeAll().first().associateBy { it.id }
                    val played = ct.db.playEvents().observeAll().first().filter { it.listenedMs >= 30_000 }
                        .mapNotNull { byId[it.songId]?.artist?.substringBefore(",")?.substringBefore(" & ")?.trim() }
                        .filter { it.isNotBlank() && !it.startsWith("Unknown") }
                        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
                    val yours = (played + _likedArtists.value.map { it.name }).distinctBy { it.lowercase() }.take(2)
                    suspend fun tracks(q: String) = runCatchingCancellable { source.search(q, OnlineKind.SONGS).items }
                        .getOrDefault(emptyList()).filterIsInstance<OnlineItem.Track>().map { it.song }
                    val lists = async { runCatchingCancellable { source.search("$words playlist", OnlineKind.PLAYLISTS).items }.getOrDefault(emptyList()) }
                    val generic = async { tracks("$words songs") }
                    val mine = yours.map { a -> async { tracks("$a $words").filter { it.artist.contains(a, ignoreCase = true) } } }
                    val woven = mine.awaitAll().flatMap { it.withIndex() }.sortedBy { it.index }.map { it.value }
                    val rest = generic.await()
                    val songs = ArrayList<SongEntity>()
                    var m = 0; var g = 0
                    while (songs.size < 30 && (m < woven.size || g < rest.size)) {
                        repeat(2) { if (m < woven.size) songs += woven[m++] }
                        if (g < rest.size) songs += rest[g++]
                    }
                    val page = MoodPage(
                        label,
                        lists.await().filterIsInstance<OnlineItem.Collection>().take(12),
                        songs.distinctBy { SongMatch.titleKey(it.title) },
                    )
                    seen(page.songs)
                    if (page.playlists.isEmpty() && page.songs.isEmpty()) Loadable.Failed("Couldn't load $label.") else { moodCache[i] = page; Loadable.Ready(page) }
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { Loadable.Failed(failMessage(e)) }
        }
    }

    fun retryMood() { val i = _moodIndex.value; if (i >= 0) { _moodIndex.value = -1; selectMood(i) } }

    // Explore is saved as JSON so it shows instantly on the next launch, even offline.
    private fun writeExplore(shelves: List<Shelf>) = runCatching {
        val arr = JSONArray()
        shelves.forEach { sh ->
            arr.put(JSONObject().put("key", sh.key).put("title", sh.title).put("sub", sh.subtitle).put("style", sh.style.name)
                .put("items", JSONArray().apply { sh.items.forEach { put(it.toJson()) } }))
        }
        val tmp = File(exploreFile.path + ".tmp")
        tmp.writeText(JSONObject().put("at", exploreAt).put("misses", exploreMisses).put("tried", exploreTried).put("v", 1).put("shelves", arr).toString())
        tmp.renameTo(exploreFile)
    }

    private fun readExplore(): Pair<Long, List<Shelf>>? = runCatching {
        if (!exploreFile.exists()) return null
        val o = JSONObject(exploreFile.readText())
        if (o.optInt("v") != 1) return null
        val arr = o.getJSONArray("shelves")
        exploreMisses = o.optInt("misses"); exploreTried = o.optLong("tried")
        o.getLong("at") to (0 until arr.length()).map { i ->
            val sh = arr.getJSONObject(i)
            val items = sh.getJSONArray("items")
            Shelf(
                sh.getString("key"), sh.getString("title"), sh.optString("sub").takeIf { it.isNotEmpty() && it != "null" },
                ShelfStyle.valueOf(sh.getString("style")),
                (0 until items.length()).mapNotNull { itemFromJson(items.getJSONObject(it)) },
            )
        }.filter { it.items.isNotEmpty() }.also { list -> list.forEach { seenItems(it.items) } }
    }.getOrNull()?.takeIf { it.second.isNotEmpty() }

    // ---- Updates ---------------------------------------------------------------------------

    /** This build's version without the "-online" suffix, e.g. "0.9.1.1". */
    val appVersion: String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty().removeSuffix("-online")
    }.getOrDefault("")

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update.asStateFlow()

    /** Looks for the newest `v<version>-online` release on GitHub. */
    fun checkForUpdate() {
        if (offline.value || _update.value == UpdateState.Checking) return
        scope.launch(Dispatchers.IO) {
            _update.value = UpdateState.Checking
            _update.value = try {
                val conn = URL("https://api.github.com/repos/$REPO/releases?per_page=20").openConnection() as HttpURLConnection
                val body = try {
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 10_000
                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                    conn.inputStream.use { it.readBytes().decodeToString() }
                } finally {
                    conn.disconnect()
                }
                val arr = JSONArray(body)
                val latest = (0 until arr.length()).map { arr.getJSONObject(it) }
                    .filter { !it.optBoolean("draft") && !it.optBoolean("prerelease") }
                    .filter { it.optString("tag_name").let { t -> t.startsWith("v") && t.endsWith("-online") } }
                    .maxWithOrNull { a, b -> compareVersions(a.optString("tag_name").version(), b.optString("tag_name").version()) }
                val v = latest?.optString("tag_name")?.version()
                if (latest == null || v == null || compareVersions(v, appVersion) <= 0) UpdateState.UpToDate else {
                    val assets = latest.optJSONArray("assets") ?: JSONArray()
                    val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                        .firstOrNull { it.optString("name").endsWith(".apk") }?.optString("browser_download_url")
                    UpdateState.Available(v, latest.optString("html_url"), apk, changelogFor(v))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed
            }
        }
    }

    /** "What's new" for [version]: its section of CHANGELOG.md on GitHub, as bullet lines. */
    private fun changelogFor(version: String): List<String> = runCatching {
        val text = URL("https://raw.githubusercontent.com/$REPO/main/CHANGELOG.md").readText()
        changelogSection(text, version)
    }.getOrDefault(emptyList())

    /** Downloads the update and installs it over this version (see [com.skarif.kairos.online.SelfUpdate]). */
    fun installUpdate() {
        val u = _update.value as? UpdateState.Available ?: return
        val apk = u.apkUrl ?: return
        updateJob?.cancel()
        updateJob = scope.launch { SelfUpdate.downloadAndInstall(app, apk) }
    }

    private var updateJob: kotlinx.coroutines.Job? = null

    /** Stops an update download part-way; nothing is installed and the popup can start it again. */
    fun cancelUpdate() {
        updateJob?.cancel()
        updateJob = null
        SelfUpdate.reset()
    }

    private val updatePrefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val _skipped = MutableStateFlow(updatePrefs.getString("skipped", null))
    /** The version the user said "Later" to; its popup isn't shown again (the banner stays). */
    val skippedUpdate: StateFlow<String?> = _skipped.asStateFlow()
    /** Shows the update popup again (from the Home banner or Settings). */
    /** Bumped by [showUpdate], so a popup hidden mid-download opens again. */
    val updateReopened = MutableStateFlow(0)

    fun showUpdate() {
        updateReopened.value++
        _skipped.value = null
        updatePrefs.edit().remove("skipped").apply()
    }

    fun skipUpdate(version: String) {
        _skipped.value = version
        updatePrefs.edit().putString("skipped", version).apply()
    }

    /** Until when the update popup stays away ("Remind me tomorrow / in a week"); the banner stays. */
    private val _snoozedUntil = MutableStateFlow(updatePrefs.getLong("snoozed_until", 0L))

    /** Ask again about this update after [ms]; a newer version still shows at once. */
    fun snoozeUpdate(ms: Long) {
        val until = System.currentTimeMillis() + ms
        _snoozedUntil.value = until
        updatePrefs.edit().putLong("snoozed_until", until).apply()
        // The popup is hidden by the same flag "Later" used; the snooze lifts it again (see UpdateDialog).
        (_update.value as? UpdateState.Available)?.let { skipUpdate(it.version) }
        updatePrefs.edit().putString("snoozed_version", (_update.value as? UpdateState.Available)?.version).apply()
    }

    /** A snooze that has run out brings the popup back for that version. */
    fun liftSnoozeIfDue() {
        val until = _snoozedUntil.value
        if (until == 0L || System.currentTimeMillis() < until) return
        val v = updatePrefs.getString("snoozed_version", null)
        _snoozedUntil.value = 0L
        updatePrefs.edit().remove("snoozed_until").remove("snoozed_version").apply()
        if (v != null && _skipped.value == v) showUpdate()
    }

    private fun String.version() = removePrefix("v").removeSuffix("-online")

    /** Compares dotted versions number by number: 0.7.10 > 0.7.9, 0.7.6.1 > 0.7.6. */
    private fun compareVersions(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = (x.getOrNull(i) ?: 0).compareTo(y.getOrNull(i) ?: 0)
            if (d != 0) return d
        }
        return 0
    }

    init {
        refreshDownloads()
        scope.launch {
            ct.settings.settings.map { it.contentCountry }.distinctUntilChanged().collect { source.setContentCountry(it) }
        }
        scope.launch {
            ct.settings.settings.map { it.streamCacheMb }.distinctUntilChanged().collect { mb ->
                withContext(Dispatchers.IO) { source.setCacheLimit(app, mb * 1_048_576L) }
                refreshCacheSize()
                cacheChanged.value++
            }
        }
        // Four songs at a time; each also fetches its file in parallel pieces.
        repeat(4) { scope.launch { runDownloads() } }
        // Downloads that were waiting when the app was closed go first; from then on the list is kept up to date.
        scope.launch {
            ct.settings.load() // Offline mode must be known before anything starts
            start(withContext(Dispatchers.IO) { DownloadTask.decode(queuePrefs.getString("tasks", null)) })
            combine(_downloading.map { it.keys }.distinctUntilChanged(), lineChanged) { ids, _ -> ids }.conflate().collect { ids ->
                withContext(Dispatchers.IO) { queuePrefs.edit().putString("tasks", DownloadTask.encode(inOrder(ids))).apply() }
            }
        }
        scope.launch { offline.filter { it }.collect { jobs.values.forEach { it.cancel() } } }
        scope.launch { holdFlow.filter { it.stopsRunning }.collect { jobs.values.forEach { it.cancel() } } }
        // One quiet update check per launch, once there is a connection.
        scope.launch {
            networkUp.filter { it }.first()
            checkForUpdate()
        }
        scope.launch {
            // Only while Search looks online: typing in "Your library" costs no data.
            combine(query.debounce { if (it.isBlank()) 0L else 450L }.distinctUntilChanged(), _kind, _searchOnline) { q, k, on -> Triple(q, k, on) }
                .collect { (q, k, on) -> if (on) runSearch(q, k) else if (q.isBlank()) runSearch("", k) }
        }
        // Coming back online retries whatever failed.
        scope.launch {
            networkUp.drop(1).filter { it }.collect {
                if (_explore.value is ExploreState.Failed || exploreMisses > 0) loadExplore(force = true, asked = false)
                if (_results.value.error != null) retrySearch()
                if (_mood.value is Loadable.Failed) retryMood()
            }
        }
    }

    private companion object {
        const val EXPLORE_TTL_MS = 6 * 3600_000L
    }
}

/**
 * The bullet lines under [version]'s heading in CHANGELOG.md. Headings have been written as
 * "## Online 0.9.3.7" and as "## 0.9.4.5 — 2026-11-30", so both are matched; a heading for
 * 0.9.4.50 doesn't match 0.9.4.5.
 */
internal fun changelogSection(text: String, version: String): List<String> {
    val head = Regex("""^## (?:Online )?v?${Regex.escape(version)}(?![\d.])[^\n]*$""", RegexOption.MULTILINE).find(text) ?: return emptyList()
    return text.substring(head.range.last + 1).substringBefore("\n## ")
        .lines().map { it.trim() }.filter { it.startsWith("- ") }.map { it.removePrefix("- ") }
}
