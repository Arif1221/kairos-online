package com.skarif.kairos.online

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.data.VideoQuality
import com.skarif.kairos.playback.VIDEO_SCHEME
import com.skarif.kairos.data.db.ONLINE_VOLUME
import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.skarif.kairos.data.db.isOnline
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_VIDEOS
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeStreamLinkHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * YouTube Music through NewPipeExtractor (YouTube's internal API, no key).
 *
 * Unofficial: it breaks when YouTube changes things, and the fix is usually bumping the
 * NewPipeExtractor version in libs.versions.toml.
 */
@OptIn(UnstableApi::class)
internal object YouTubeMusic : OnlineMusic {
    private const val SCHEME = "kairos-yt"

    /** The same video ids, played with their picture (see [videoUri]). */
    private const val SCHEME_VIDEO = VIDEO_SCHEME

    /** Album shown for plain YouTube videos; YouTube Music "Topic" songs show [name] instead. */
    private const val VIDEO_ALBUM = com.skarif.kairos.data.ContentFilter.VIDEO_ALBUM

    /** Stream URLs expire after about 6 hours; refresh well before that. */
    private const val URL_TTL_MS = 3 * 3600_000L

    override val name = "YouTube Music"

    private class Resolved(val url: String, val at: Long)
    private val streamUrls = ConcurrentHashMap<String, Resolved>()
    private val videoUrls = ConcurrentHashMap<String, Resolved>()

    private fun putResolved(map: ConcurrentHashMap<String, Resolved>, key: String, url: String) {
        val now = System.currentTimeMillis()
        map[key] = Resolved(url, now)
        if (map.size > 100) {
            map.entries.removeIf { now - it.value.at >= URL_TTL_MS }
            if (map.size > 100) map.entries.minByOrNull { it.value.at }?.let { map.remove(it.key) }
        }
    }

    override fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        // A pause YouTube wants goes on when the app is closed and opened again.
        val prefs = app.getSharedPreferences("youtube_pace", Context.MODE_PRIVATE)
        youtubePace.restore(prefs.getString("pauses", "").orEmpty())
        youtubePace.keep = { prefs.edit().putString("pauses", it).apply() }
        runCatching {
            val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
            var last = cm.getLinkProperties(cm.activeNetwork)?.let(::networkId)?.also(youtubePace::onNetwork)
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onLinkPropertiesChanged(network: android.net.Network, link: android.net.LinkProperties) {
                    val id = networkId(link)
                    youtubePace.onNetwork(id)
                    if (id != last) { last = id; NewPipeDownloader.newConnections(); NewPipeDownloader.forgetVisitor() }
                }
            })
        }
    }

    /** Tells one network from another without asking for your location: Wi-Fi by its router's address at home, the rest by kind. Stays on the phone. */
    private fun networkId(link: android.net.LinkProperties): String {
        val kind = link.interfaceName.orEmpty().takeWhile { it.isLetter() }
        val router = link.routes.firstOrNull { it.isDefaultRoute && it.gateway is java.net.Inet4Address }?.gateway?.hostAddress
        return if (kind == "wlan" && router != null) "$kind $router" else kind
    }

    /**
     * One YouTube extraction per video, shared by the song's sound and its picture. The song is already
     * playing when the picture is asked for, so video mode starts at once instead of asking YouTube
     * a second time (which was slow, and fails more often when repeated).
     */
    private class Extracted(val info: StreamInfo, val at: Long)
    private val extracted = ConcurrentHashMap<String, Extracted>()
    private class Flight(val lane: Pace.Lane?) { val info = java.util.concurrent.CompletableFuture<StreamInfo>() }
    private val inFlightInfo = ConcurrentHashMap<String, Flight>()
    /** All the requests for one song's address together, a second try included. */
    internal var addressMs = 18_000L
    /** Longer than any lookup takes once it has its turn. */
    private const val FLIGHT_MS = 25_000L
    private val starts = SongStarts()

    override fun waitingFor(videoId: String): Waiting? = starts.waiting(videoId)

    /** Coalesces concurrent StreamInfo extractions for the same [videoId] into one network call. */
    private fun infoFor(videoId: String): StreamInfo {
        extracted[videoId]?.let { if (System.currentTimeMillis() - it.at < URL_TTL_MS) return it.info }
        var owner = false
        val flight = inFlightInfo.computeIfAbsent(videoId) {
            owner = true
            Flight(youtubePace.current)
        }
        if (!owner) {
            // Prepared in the background, and now you tapped it: no more waiting its turn.
            val hurry = youtubePace.current == null
            if (hurry) flight.lane?.urgency = Urgency.NOW
            return try {
                flight.info.get(FLIGHT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
            } catch (e: java.util.concurrent.TimeoutException) {
                inFlightInfo.remove(videoId, flight) // never again a wait for that one
                throw java.net.SocketTimeoutException(NO_ANSWER)
            } catch (e: CancellationException) {
                infoFor(videoId) // whoever began it gave up
            } catch (e: java.util.concurrent.ExecutionException) {
                if (hurry && e.cause is RestingException) return infoFor(videoId) // the background wasn't let through; you may be
                throw (e.cause as? Exception) ?: IOException(e)
            }
        }
        return try {
            val info = NewPipeDownloader.within(addressMs) { a ->
                try {
                    retry { StreamInfo.getInfo(ServiceList.YouTube, watchUrl(videoId)) }.also { if (a.late && it.audioStreams.isEmpty()) throw java.net.SocketTimeoutException(NO_ANSWER) }
                } catch (e: Exception) {
                    // The extractor may make something else of a request that got no answer.
                    if (!a.late || isPermanentError(e) || generateSequence<Throwable>(e) { it.cause }.any { it is java.net.SocketTimeoutException }) throw e
                    throw java.net.SocketTimeoutException(NO_ANSWER).initCause(e)
                }
            }
            extracted[videoId] = Extracted(info, System.currentTimeMillis())
            if (extracted.size > 40) extracted.entries.minByOrNull { it.value.at }?.let { extracted.remove(it.key) }
            inFlightInfo.remove(videoId, flight)
            flight.info.complete(info)
            info
        } catch (t: Throwable) {
            inFlightInfo.remove(videoId, flight)
            flight.info.completeExceptionally(t)
            throw t
        }
    }

    /**
     * The quality each song is played at, fixed the first time it is opened in this process.
     * Seeks reopen the stream at a byte offset, so switching quality mid-song would corrupt it.
     */
    private val pinned = ConcurrentHashMap<String, StreamQuality>()
    @Volatile private var appContext: Context? = null

    /** The country the user chose in Settings > Content, or "" to follow the phone. */
    @Volatile private var countryOverride = ""

    private fun contentCountry(): ContentCountry = ContentCountry(countryOverride.ifEmpty { Locale.getDefault().country.ifBlank { "US" } })

    private val initOnce = lazy {
        NewPipe.init(NewPipeDownloader, Localization.fromLocale(Locale.getDefault()), contentCountry())
    }
    private val init: Unit get() = initOnce.value

    override fun setContentCountry(code: String) {
        val c = code.trim().uppercase()
        if (c == countryOverride) return
        countryOverride = c
        // Answers cached for the old country would keep showing until they age out.
        searches.clear(); collections.clear(); radios.clear(); artists.clear()
        noSongs = 0; noSongsUntil = 0
        if (initOnce.isInitialized()) runCatching { NewPipe.setupLocalization(Localization.fromLocale(Locale.getDefault()), contentCountry()) }
    }

    /** YouTube wants fewer requests from this network, whether it was just said or is being waited out. */
    private fun isRefusal(e: Throwable?): Boolean = generateSequence(e) { it.cause }.any {
        it is RestingException || it is RefusedException || it is org.schabi.newpipe.extractor.exceptions.ReCaptchaException ||
            it is org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
    }

    /** Non-transient YouTube failures that should not be retried in a tight loop. */
    private fun isPermanentError(e: Throwable): Boolean {
        if (isRefusal(e)) return true
        var cur: Throwable? = e
        while (cur != null) {
            when (cur) {
                is CancellationException,
                is org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException -> return true
            }
            cur = cur.cause
        }
        return false
    }

    /** Turns NewPipe / network exceptions into concise, user-facing stream errors. */
    private fun friendlyStreamError(e: Throwable, fallback: String): IOException {
        var cur: Throwable? = e
        while (cur != null) {
            when (cur) {
                is RestingException -> return cur
                is RefusedException, is org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException ->
                    return IOException(REFUSED_HERE, e)
                is org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException ->
                    return IOException("Age-restricted on YouTube", e)
                is org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException ->
                    return IOException("Not available in your region", e)
                is org.schabi.newpipe.extractor.exceptions.PrivateContentException ->
                    return IOException("This video is private", e)
                is org.schabi.newpipe.extractor.exceptions.PaidContentException ->
                    return IOException("Paid content cannot be streamed", e)
                is org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException ->
                    return IOException("Unavailable on YouTube", e)
                is org.schabi.newpipe.extractor.exceptions.ReCaptchaException ->
                    return IOException(REFUSED_HERE, e)
                is java.net.UnknownHostException,
                is java.net.ConnectException ->
                    return IOException("No internet connection", e)
                is java.net.SocketTimeoutException ->
                    return NoAnswerException(e)
            }
            cur = cur.cause
        }
        return (e as? IOException)?.takeIf { !it.message.isNullOrBlank() } ?: IOException(fallback, e)
    }

    /** Where the extractor asks for a song's address. */
    private const val PLAYER_HOST = "youtubei.googleapis.com"

    /** YouTube sometimes fails a request that works a moment later. */
    private inline fun <T> retry(times: Int = 2, block: () -> T): T {
        var last: Exception? = null
        repeat(times) { attempt ->
            val started = youtubePace.now()
            try { return block() } catch (e: InterruptedException) {
                throw e // cancelled or timed out: stop here instead of fetching again in the background
            } catch (e: Exception) {
                // "Confirm you're not a bot" comes as an ordinary answer, so only here is it known to be a refusal.
                if (generateSequence<Throwable>(e) { it.cause }.any { it is org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException }) youtubePace.refused(started, PLAYER_HOST)
                if (isPermanentError(e)) throw e
                last = e
                if (attempt < times - 1) Thread.sleep(500L * (attempt + 1))
            }
        }
        throw last!!
    }

    // ---- Browsing ----------------------------------------------------------------------------

    private class Cursor(val extractor: SearchExtractor, val page: Page, val kind: OnlineKind, val query: String)

    /** Small in-memory caches so tab switches and going back are instant. */
    private class Lru<V>(private val max: Int, private val ttlMs: Long) {
        private val map = object : LinkedHashMap<String, Pair<Long, V>>(16, 0.75f, true) {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Pair<Long, V>>) = size > max
        }
        @Synchronized fun get(k: String): V? = map[k]?.takeIf { System.currentTimeMillis() - it.first < ttlMs }?.second
        @Synchronized fun put(k: String, v: V) { map[k] = System.currentTimeMillis() to v }
        @Synchronized fun remove(k: String) { map.remove(k) }
        @Synchronized fun clear() { map.clear() }
    }
    private val searches = Lru<OnlinePage>(40, 10 * 60_000L)
    private val collections = Lru<OnlineCollection>(30, 30 * 60_000L)
    private val radios = Lru<List<SongEntity>>(20, 30 * 60_000L)
    private val found = Lru<SongEntity?>(200, 24 * 3600_000L)
    /** Song's video id; "" is a remembered "no video found". */
    private val videos = Lru<String>(200, 24 * 3600_000L)

    override suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        init
        runCatching { ServiceList.YouTube.suggestionExtractor.suggestionList(query.trim()).take(8) }.getOrDefault(emptyList())
    }

    override suspend fun search(query: String, kind: OnlineKind, after: OnlinePage?): OnlinePage = withContext(Dispatchers.IO) {
        init
        val cursor = after?.cursor as? Cursor
        if (cursor != null) {
            val page = retry { cursor.extractor.getPage(cursor.page) }
            return@withContext OnlinePage(toItems(page.items, cursor.kind, cursor.query), page.nextPage?.let { Cursor(cursor.extractor, it, cursor.kind, cursor.query) })
        }
        val q = query.trim()
        val cacheKey = "$kind|${q.lowercase()}"
        searches.get(cacheKey)?.let { return@withContext it }
        val result = when (kind) {
            // YouTube Music's song search answers empty in some regions; ranked music videos stand in.
            // Where it always is, only the videos are asked for, and the songs again after an hour.
            OnlineKind.SONGS -> (if (System.currentTimeMillis() < noSongsUntil) null else first(q, MUSIC_SONGS, kind).takeIf { it.items.isNotEmpty() }.also { noteSongs(it != null) })
                ?: first(q, MUSIC_VIDEOS, kind)
            OnlineKind.VIDEOS -> first(q, YoutubeSearchQueryHandlerFactory.VIDEOS, kind)
            OnlineKind.ARTISTS -> first(q, MUSIC_ARTISTS, kind).takeIf { it.items.isNotEmpty() }
                ?: first(q, YoutubeSearchQueryHandlerFactory.CHANNELS, kind)
            OnlineKind.PLAYLISTS -> coroutineScope {
                val albums = async { runCatching { first(q, MUSIC_ALBUMS, kind) }.getOrNull() }
                val lists = async { first(q, MUSIC_PLAYLISTS, kind) }
                val listPage = lists.await()
                val merged = (albums.await()?.items.orEmpty() + listPage.items).distinctBy { it.key }
                    .sortedByDescending { (it as? OnlineItem.Collection)?.isAlbum == true }
                OnlinePage(merged, listPage.cursor)
            }
        }
        result.also { if (it.items.isNotEmpty()) searches.put(cacheKey, it) }
    }

    /** Song searches in a row that found nothing at all; after three they are left out until [noSongsUntil]. */
    @Volatile private var noSongs = 0
    @Volatile private var noSongsUntil = 0L
    private fun noteSongs(found: Boolean) {
        if (found) noSongs = 0 else if (++noSongs >= 3) { noSongs = 0; noSongsUntil = System.currentTimeMillis() + 3600_000L }
    }

    private fun first(query: String, filter: String, kind: OnlineKind): OnlinePage = retry {
        val ex = ServiceList.YouTube.getSearchExtractor(query, listOf(filter), "")
        ex.fetchPage()
        val page = ex.initialPage
        OnlinePage(toItems(page.items, kind, query), page.nextPage?.takeIf { Page.isValid(it) }?.let { Cursor(ex, it, kind, query) })
    }

    private fun toItems(items: List<InfoItem>, kind: OnlineKind, query: String): List<OnlineItem> = when (kind) {
        OnlineKind.SONGS -> songsFrom(items, query).map { OnlineItem.Track(it) }
        OnlineKind.VIDEOS -> items.filterIsInstance<StreamInfoItem>().filterNot { it.isShortFormContent }
            .mapNotNull { it.toSong(tidy = true) }.map { OnlineItem.Track(it) }
        OnlineKind.ARTISTS -> items.filterIsInstance<ChannelInfoItem>().map {
            OnlineItem.Artist(it.url, it.name.removeSuffix(" - Topic"), art(it.thumbnails, square = true),
                it.subscriberCount.takeIf { n -> n > 0 }?.let(::subscribers))
        }
        OnlineKind.PLAYLISTS -> items.filterIsInstance<PlaylistInfoItem>().map { it.toCollection() }
    }.distinctBy { it.key }

    /** Stream results as songs, best match first when they came from a video search. */
    private fun songsFrom(items: List<InfoItem>, query: String): List<SongEntity> {
        val streams = items.filterIsInstance<StreamInfoItem>().filterNot { it.isShortFormContent }
        val ranked = SongMatch.rank(streams, query) { SongMatch.Raw(it.name, it.uploaderName.orEmpty(), it.duration, it.viewCount, it.isUploaderVerified) }
        return ranked.mapNotNull { it.toSong(tidy = true, query = query) }.distinctBy { it.fileName }
    }

    override suspend fun collection(id: String): OnlineCollection = withContext(Dispatchers.IO) {
        collections.get(id)?.let { return@withContext it }
        init
        val yt = ServiceList.YouTube
        val info = retry { PlaylistInfo.getInfo(yt, id) }
        val items = info.relatedItems.toMutableList()
        var next = info.nextPage
        var pages = 0
        while (next != null && Page.isValid(next) && items.size < 200 && pages++ < 4) {
            val more = runCatching { PlaylistInfo.getMoreItems(yt, id, next) }.getOrNull() ?: break
            items += more.items
            next = more.nextPage
        }
        val album = isAlbum(id)
        OnlineCollection(
            title = info.name,
            owner = info.uploaderName?.removeSuffix(" - Topic")?.takeIf { it.isNotBlank() },
            art = art(info.thumbnails, square = true) ?: items.firstOrNull()?.let { art(it.thumbnails, square = true) },
            isAlbum = album,
            songs = items.filterNot { it.isShortFormContent }.mapNotNull { it.toSong(tidy = !album) }.distinctBy { it.fileName },
        ).also { collections.put(id, it) }
    }

    override suspend fun playlist(id: String, onProgress: (Int) -> Unit): OnlineCollection = withContext(Dispatchers.IO) {
        init
        val yt = ServiceList.YouTube
        val info = retry { PlaylistInfo.getInfo(yt, id) }
        val items = info.relatedItems.toMutableList()
        onProgress(items.size)
        var next = info.nextPage
        var pages = 0
        // An endless mix (list=RD…) never ends, so there is a ceiling; a page that fails keeps what was read.
        while (next != null && Page.isValid(next) && items.size < MAX_IMPORT_SONGS && pages++ < 100) {
            val page: Page = next ?: break
            val more = runCatching { retry { PlaylistInfo.getMoreItems(yt, id, page) } }.getOrNull() ?: break
            items += more.items
            next = more.nextPage
            onProgress(items.size)
        }
        val album = isAlbum(id)
        OnlineCollection(
            title = info.name,
            owner = info.uploaderName?.removeSuffix(" - Topic")?.takeIf { it.isNotBlank() },
            art = art(info.thumbnails, square = true) ?: items.firstOrNull()?.let { art(it.thumbnails, square = true) },
            isAlbum = album,
            songs = items.filterNot { it.isShortFormContent }.mapNotNull { it.toSong(tidy = !album) }.distinctBy { it.fileName },
        )
    }

    private const val MAX_IMPORT_SONGS = 2000

    private val artists = Lru<OnlineArtist>(20, 30 * 60_000L)

    /** Runs a blocking NewPipe call with a deadline, so one slow request can't hold a page forever. */
    private suspend fun <T> within(ms: Long, block: () -> T): T? =
        withTimeoutOrNull(ms) { runCatching { runInterruptible(Dispatchers.IO) { block() } }.getOrNull() }

    override suspend fun song(videoId: String): SongEntity? = withContext(Dispatchers.IO) {
        init
        val info = retry { StreamInfo.getInfo(ServiceList.YouTube, watchUrl(videoId)) }
        val uploader = info.uploaderName.orEmpty()
        val topic = uploader.endsWith(" - Topic")
        val (title, artist) = SongMatch.clean(info.name, uploader, "")
        onlineSong(videoId, title, artist.ifBlank { "Unknown artist" }, info.duration.coerceAtLeast(0) * 1000, if (topic) name else VIDEO_ALBUM, art(info.thumbnails, square = topic))
    }

    /** All songs of an artist, best known first: the list behind "Top songs" on their YouTube Music page. A channel tab or a search gives only about 20. */
    private fun allSongs(channel: String): List<SongEntity> {
        val list = songListIn(innerTube("browse", org.json.JSONObject().put("browseId", channel)) ?: return emptyList()) ?: return emptyList()
        val yt = ServiceList.YouTube
        val url = "https://www.youtube.com/playlist?list=$list"
        val info = PlaylistInfo.getInfo(yt, url)
        val items = info.relatedItems.toMutableList()
        var next = info.nextPage
        var pages = 0
        while (next != null && Page.isValid(next) && pages++ < 5) {
            val more = runCatching { PlaylistInfo.getMoreItems(yt, url, next) }.getOrNull() ?: break
            items += more.items
            next = more.nextPage
        }
        // They are the songs themselves, not their videos.
        return items.mapNotNull { it.toSong(tidy = false)?.copy(album = this.name) }.distinctBy { it.fileName }
    }

    override suspend fun artist(id: String, name: String): OnlineArtist = withContext(Dispatchers.IO) {
        artists.get("$id|$name")?.let { return@withContext it }
        init
        val yt = ServiceList.YouTube
        coroutineScope {
            // The searches only start when the channel's own page comes back without songs or albums: most don't, and
            // each was a request or two for nothing. No step waits more than about 12 s.
            val byName = async(start = kotlinx.coroutines.CoroutineStart.LAZY) { runCatching { search(name, OnlineKind.SONGS).items }.getOrDefault(emptyList()) }
            val listsByName = async(start = kotlinx.coroutines.CoroutineStart.LAZY) { runCatching { search(name, OnlineKind.PLAYLISTS).items }.getOrDefault(emptyList()) }
            val all = async { if ("/channel/" in id) within(12_000) { allSongs(id.substringAfter("/channel/").substringBefore('/')) }.orEmpty() else emptyList() }
            val info = if (id.isBlank()) null else within(12_000) { ChannelInfo.getInfo(yt, id) }
            val tabs = info?.tabs.orEmpty()
            fun tab(f: String) = async {
                tabs.firstOrNull { f in it.contentFilters }?.let { within(10_000) { ChannelTabInfo.getInfo(yt, it).relatedItems } }.orEmpty()
            }
            val tracks = tab(ChannelTabs.TRACKS)
            val videos = tab(ChannelTabs.VIDEOS)
            val albums = tab(ChannelTabs.ALBUMS)
            val lists = tab(ChannelTabs.PLAYLISTS)
            val songs = all.await().ifEmpty {
                tracks.await().ifEmpty { videos.await() }
                    .filterIsInstance<StreamInfoItem>().filterNot { it.isShortFormContent }
                    .mapNotNull { it.toSong(tidy = true) }
            }.toMutableList()
            val releases = (albums.await() + lists.await())
                .filterIsInstance<PlaylistInfoItem>().map { it.toCollection() }.distinctBy { it.id }.toMutableList()
            val artistName = info?.name?.removeSuffix(" - Topic")?.takeIf { it.isNotBlank() } ?: name
            // Channel pages often come back empty; their songs and albums are still a search away.
            if (songs.size < 5 && all.await().isEmpty()) {
                val hits = (withTimeoutOrNull(12_000) { byName.await() } ?: emptyList())
                    .filterIsInstance<OnlineItem.Track>().map { it.song }
                val theirs = hits.filter { artistName.lowercase() in it.artist.lowercase() }
                songs += (theirs.ifEmpty { hits }).filter { s -> songs.none { it.fileName == s.fileName } }
            } else byName.cancel()
            if (releases.isEmpty()) {
                releases += (withTimeoutOrNull(12_000) { listsByName.await() } ?: emptyList())
                    .filterIsInstance<OnlineItem.Collection>().take(12)
            } else listsByName.cancel()
            if (songs.isEmpty() && releases.isEmpty()) throw IOException("Nothing found for $name")
            OnlineArtist(
                name = artistName,
                art = info?.avatars?.let { art(it, square = true) } ?: songs.firstOrNull()?.artUrl,
                songs = songs,
                collections = releases,
            ).also { artists.put("$id|$name", it) }
        }
    }

    override suspend fun radio(song: SongEntity): List<SongEntity> = withContext(Dispatchers.IO) {
        val seed = if (song.isOnline) song else findSong(song.title, song.artist) ?: return@withContext emptyList()
        val id = seed.fileName
        radios.get(id)?.let { return@withContext it }
        // YouTube Music's own radio: the songs themselves, with their covers and singers. YouTube's mix, below, has mostly
        // videos, and each of those took a search of its own to become a song.
        val music = runCatching { musicRadio(id) }.getOrDefault(emptyList())
            .filter { it.durationMs !in 1L..44_999L && it.durationMs <= 900_000L && it.fileName != id && SongMatch.titleKey(it.title) != SongMatch.titleKey(song.title) }
            .distinctBy { SongMatch.titleKey(it.title) }
        if (music.size >= 8) return@withContext music.take(50).also { radios.put(id, it) }
        init
        val yt = ServiceList.YouTube
        val mix = runCatching {
            retry { PlaylistInfo.getInfo(yt, "https://www.youtube.com/watch?v=$id&list=RD$id") }.relatedItems
        }.getOrNull().orEmpty()
        val items = mix.ifEmpty {
            // No mix for this video: fall back to the "up next" list.
            runCatching { StreamInfo.getInfo(yt, watchUrl(id)).relatedItems.filterIsInstance<StreamInfoItem>() }.getOrDefault(emptyList())
        }
        items.filterNot { it.isShortFormContent || it.duration in 1..44 || it.duration > 900 }
            .mapNotNull { it.toSong(tidy = true) }
            .filter { it.fileName != id && it.fileName != song.fileName && SongMatch.titleKey(it.title) != SongMatch.titleKey(song.title) }
            // A mix holds the same song's video, audio and lyric uploads: once is enough.
            .distinctBy { SongMatch.titleKey(it.title) }
            .take(50)
            .also { if (it.isNotEmpty()) radios.put(id, it) }
    }

    private fun musicRadio(id: String): List<SongEntity> = innerTube(
        "next", org.json.JSONObject().put("videoId", id).put("playlistId", "RDAMVM$id")
            .put("isAudioOnly", true).put("enablePersistentPlaylistPanel", true).put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL"),
    )?.let { songsInQueue(it, name) }.orEmpty().map { it.copy(artUrl = it.artUrl?.let(::squareArt)) }

    override suspend fun findSong(title: String, artist: String): SongEntity? = withContext(Dispatchers.IO) {
        val key = "${title.lowercase()}|${artist.lowercase()}"
        found.get(key)?.let { return@withContext it }
        val q = if (artist.isBlank() || artist.startsWith("Unknown")) title else "$title $artist"
        val hits = runCatching { search(q, OnlineKind.SONGS).items }.getOrNull() ?: return@withContext null
        SongMatch.find(title, artist, hits.filterIsInstance<OnlineItem.Track>().map {
            com.skarif.kairos.lyrics.LyricsMatch.Candidate(it.song.title, it.song.artist, 0.0, it.song)
        }).also { found.put(key, it) }
    }

    override fun lyricsFor(title: String, artist: String, videoId: String?): String? = youtubePace.blocking(Urgency.SOON) { lyrics(title, artist, videoId) }

    private fun lyrics(title: String, artist: String, videoId: String?): String? {
        val id = videoId ?: kotlinx.coroutines.runBlocking { youtubePace.at(Urgency.SOON) { findSong(title, artist) } }?.fileName ?: return null
        lyricsCache.get(id)?.let { return it.ifEmpty { null } }
        val next = innerTube("next", org.json.JSONObject().put("videoId", id)) ?: return null
        val browseId = Regex("\"browseId\":\"(MPLY[^\"]+)\"").find(next)?.groupValues?.get(1)
        val text = browseId?.let { b ->
            val page = innerTube("browse", org.json.JSONObject().put("browseId", b)) ?: return@let null
            // musicDescriptionShelfRenderer.description.runs[*].text
            val shelf = Regex("\"musicDescriptionShelfRenderer\":").find(page) ?: return@let null
            val o = org.json.JSONObject(page.substring(shelf.range.last + 1).let { jsonPrefix(it) })
            val runs = o.optJSONObject("description")?.optJSONArray("runs") ?: return@let null
            buildString { for (i in 0 until runs.length()) append(runs.optJSONObject(i)?.optString("text").orEmpty()) }
        }.orEmpty()
        lyricsCache.put(id, text)
        return text.ifEmpty { null }
    }

    private val lyricsCache = Lru<String>(64, 60L * 60 * 1000)

    /**
     * YouTube Music's own kind of [videoId]: MUSIC_VIDEO_TYPE_OMV (an official music video),
     * _UGC (anyone's upload: lyric videos, fan edits), _ATV (an album's art track), and so on.
     * Null when it couldn't be asked. Remembered per id.
     */
    /**
     * True when the upload isn't really a video: a still picture over the audio (many artists'
     * official uploads, like Cigarettes After Sex's or The 1975's "About You"), or a lyric video or
     * visualiser, even an animated one. Lyric videos and visualisers are told by their title.
     * Pictures are told by YouTube's storyboard, the strip of small frames it keeps for the seek-bar
     * preview: in a real video about a tenth or more of the pixels change from one frame to the next;
     * in a still upload almost none do (measured: still uploads 0.00-0.03, real videos 0.10-0.18).
     * The storyboard is a few small images, and the extraction it comes from is reused for playback.
     * Unknown (no storyboard, or the lookup failed) counts as a real video; a refused lookup throws, since the answer is kept.
     */
    private fun isStillPicture(videoId: String, title: String? = null): Boolean {
        if (title != null && NOT_A_VIDEO.containsMatchIn(title)) return true
        val info = runCatching { infoFor(videoId) }.getOrElse { if (it is CancellationException || isRefusal(it)) throw it else return false }
        if (NOT_A_VIDEO.containsMatchIn(info.name)) return true
        return runCatching {
            val f = info.previewFrames.filter { it.frameWidth > 0 && it.frameHeight > 0 && it.totalCount > 4 }
                .minByOrNull { it.frameWidth } ?: return@runCatching false
            val w = f.frameWidth
            val h = f.frameHeight
            val frames = ArrayList<IntArray>()
            for (url in f.urls.take(4)) {
                val sheet = java.net.URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it) } ?: continue
                try {
                    val px = IntArray(w * h)
                    for (y in 0 until f.framesPerPageY) for (x in 0 until f.framesPerPageX) {
                        if (frames.size >= f.totalCount || (x + 1) * w > sheet.width || (y + 1) * h > sheet.height) continue
                        sheet.getPixels(px, 0, w, x * w, y * h, w, h)
                        frames.add(IntArray(px.size) { k -> val c = px[k]; ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10 })
                    }
                } finally { sheet.recycle() }
            }
            // The first and last few frames are often a title card or a fade; leave them out.
            val core = frames.subList(frames.size / 20, frames.size - frames.size / 20)
            if (core.size < 5) return@runCatching false
            val changed = (1 until core.size).map { k ->
                val a = core[k - 1]; val b = core[k]
                a.indices.count { i -> kotlin.math.abs(a[i] - b[i]) > 24 }.toDouble() / a.size
            }.sorted()
            changed[changed.size / 2] < STILL_CHANGE
        }.getOrDefault(false)
    }

    private fun musicVideoType(videoId: String): String? {
        videoTypes.get(videoId)?.let { return it }
        val page = runCatching { innerTube("next", org.json.JSONObject().put("videoId", videoId)) }.getOrNull() ?: return null
        val type = Regex("\"musicVideoType\":\"(\\w+)\"").find(page)?.groupValues?.get(1) ?: "UNKNOWN"
        videoTypes.put(videoId, type)
        return type
    }

    private val videoTypes = Lru<String>(256, 7L * 24 * 3600 * 1000)

    /** One InnerTube call as the YouTube Music web client; null on 4xx, throws on other failures. */
    private fun innerTube(endpoint: String, body: org.json.JSONObject): String? {
        val ctx = org.json.JSONObject().put("client", org.json.JSONObject()
            .put("clientName", "WEB_REMIX").put("clientVersion", "1.20241127.01.00")
            .put("hl", "en").put("gl", contentCountry().countryCode))
        body.put("context", ctx)
        return NewPipeDownloader.innerTube(endpoint, body.toString())
    }

    /** The JSON object that starts [s] (s begins at '{'), cut at its matching brace. */
    private fun jsonPrefix(s: String): String {
        var depth = 0; var inStr = false; var esc = false
        for ((i, ch) in s.withIndex()) {
            if (inStr) { if (esc) esc = false else if (ch == '\\') esc = true else if (ch == '"') inStr = false; continue }
            when (ch) { '"' -> inStr = true; '{' -> depth++; '}' -> if (--depth == 0) return s.substring(0, i + 1) }
        }
        return s
    }

    override suspend fun diagnose(): List<OnlineCheck> = youtubePace.at(Urgency.SOON, probe = true) { checks() }

    private suspend fun checks(): List<OnlineCheck> = withContext(Dispatchers.IO) {
        init
        val out = mutableListOf<OnlineCheck>()
        suspend fun check(name: String, block: suspend () -> String) {
            val t = System.currentTimeMillis()
            out += try {
                OnlineCheck(name, true, "${block()} · ${System.currentTimeMillis() - t} ms")
            } catch (e: Exception) {
                OnlineCheck(name, false, (e.message ?: e.javaClass.simpleName).take(300))
            }
        }
        // Radio and streams come from other addresses than searches, so they are tried even when no song was found.
        var sample = "dQw4w9WgXcQ"
        check("Suggestions") { "${ServiceList.YouTube.suggestionExtractor.suggestionList("arijit").size} found" }
        check("Song search") {
            val songs = first("kesariya", MUSIC_SONGS, OnlineKind.SONGS).items
            val videos = if (songs.isEmpty()) first("kesariya", MUSIC_VIDEOS, OnlineKind.SONGS).items else songs
            (videos.firstOrNull() as? OnlineItem.Track)?.let { sample = it.song.fileName }
            if (videos.isEmpty()) error("No results")
            if (songs.isEmpty()) "${videos.size} via videos (songs tab empty)" else "${songs.size} songs"
        }
        check("Artists") { "${first("arijit singh", MUSIC_ARTISTS, OnlineKind.ARTISTS).items.size} found" }
        check("Playlists") { "${first("bollywood hits", MUSIC_PLAYLISTS, OnlineKind.PLAYLISTS).items.size} found" }
        check("Radio") { musicRadio(sample).size.let { if (it == 0) error("No songs") else "$it songs" } }
        check("Radio, the other way") { "${PlaylistInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$sample&list=RD$sample").relatedItems.size} songs" }
        check("Stream") {
            val url = streamUrl(sample, StreamQuality.LOW)
            val code = NewPipeDownloader.probe(url)
            if (code !in 200..299) error("HTTP $code — streams are blocked on this network")
            // Some addresses give the start of a song and refuse the rest.
            val late = lengthOf(url)?.let { NewPipeDownloader.probe(url, it * 3 / 4) } ?: code
            if (late !in 200..299) error("HTTP $late after the start of the song — streams are cut off on this network")
            "plays (HTTP $code)"
        }
        out
    }

    private fun PlaylistInfoItem.toCollection() = OnlineItem.Collection(
        id = url,
        title = name,
        owner = uploaderName?.removeSuffix(" - Topic")?.takeIf { it.isNotBlank() },
        art = art(thumbnails, square = true),
        isAlbum = isAlbum(url),
        count = streamCount.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
    )

    private fun isAlbum(url: String) = "OLAK5uy" in url

    private fun subscribers(n: Long) = when {
        n >= 1_000_000 -> "%.1fM subscribers".format(n / 1_000_000.0).replace(".0M", "M")
        n >= 1_000 -> "${n / 1000}K subscribers"
        else -> "$n subscribers"
    }

    private fun watchUrl(id: String) = "https://www.youtube.com/watch?v=$id"

    override fun mediaUri(song: SongEntity): Uri = Uri.parse("$SCHEME:${song.fileName}")

    override fun videoUri(videoId: String): Uri = Uri.parse("$SCHEME_VIDEO:$videoId")

    override fun audioUri(videoId: String): Uri = Uri.parse("$SCHEME:$videoId")

    @Volatile private var videoTier: () -> VideoQuality = { VideoQuality.AUTO }
    @Volatile private var offline: () -> Boolean = { false }
    override fun setOfflineProvider(offline: () -> Boolean) { this.offline = offline }

    override fun setVideoQualityProvider(provider: () -> VideoQuality) { videoTier = provider }

    /**
     * An explicit picture quality gets its own cache entries (a different file behind the same key
     * would play as garbage). AUTO keeps the original key, and downloads always use it, so videos
     * saved earlier stay playable whatever the picture setting is now.
     */
    private fun videoCacheKey(videoId: String, quality: StreamQuality, tier: VideoQuality = videoTier()) =
        "yt-video:$videoId:$quality" + if (tier == VideoQuality.AUTO) "" else ":${tier.name}"

    /** Resolve the current video and cache only its opening range; playback continues on audio meanwhile. */
    override suspend fun prefetchVideo(context: Context, song: SongEntity, quality: StreamQuality): Unit = withContext(Dispatchers.IO) {
        appContext = context.applicationContext
        val videoId = videoFor(song) ?: throw IOException("No video match for ${song.title}")
        // Resolve now so playback does not pay the extractor/API latency after the user switches.
        val app = context.applicationContext
        val selectedQuality = qualityFor(app, videoId) { quality }
        videoStreamUrl(videoId, selectedQuality)
        val videoKey = videoCacheKey(videoId, selectedQuality)
        val audioKey = cacheKey(videoId, selectedQuality)
        val videoBytes = when (selectedQuality) {
            StreamQuality.LOW -> 128L * 1024L
            StreamQuality.NORMAL -> 384L * 1024L
            StreamQuality.HIGH -> 768L * 1024L
        }
        val audioBytes = when (selectedQuality) {
            StreamQuality.LOW -> 64L * 1024L
            StreamQuality.NORMAL -> 96L * 1024L
            StreamQuality.HIGH -> 128L * 1024L
        }
        // The merged video source also needs the matched video's audio track. Warm both sides
        // concurrently so the stream swap does not wait for a second extractor/network startup.
        coroutineScope {
            listOf(
                async(Dispatchers.IO) {
                    prefetchRange(
                        videoDataSourceFactory(app, videoId, selectedQuality).createDataSource(),
                        videoUri(videoId), videoKey, videoBytes,
                    )
                },
                async(Dispatchers.IO) {
                    prefetchRange(
                        audioPrefetchDataSourceFactory(app, videoId, selectedQuality),
                        audioUri(videoId), audioKey, audioBytes,
                    )
                },
            ).awaitAll()
        }
        Unit
    }

    /** Next-track preparation is metadata-only: no video payload is downloaded. */
    override suspend fun prefetchVideoMetadata(song: SongEntity, quality: StreamQuality) = withContext(Dispatchers.IO) {
        val videoId = videoFor(song) ?: return@withContext
        infoFor(videoId)
        // Prepare both component URLs used by MergingMediaSource; still no media bytes.
        videoStreamUrl(videoId, quality)
        streamUrl(videoId, quality)
    }

    override suspend fun prefetchAudio(context: Context, song: SongEntity, quality: StreamQuality) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        appContext = app
        val id = song.fileName
        // Pinned like playback pins it, so playback reads these bytes under the same key.
        val q = qualityFor(app, id) { quality }
        prefetchRange(audioPrefetchDataSourceFactory(app, id, q), audioUri(id), cacheKey(id, q), 512L * 1024L)
    }

    private suspend fun prefetchRange(source: CacheDataSource, uri: Uri, key: String, length: Long) {
        val spec = DataSpec.Builder().setUri(uri).setKey(key).setLength(length).build()
        val writer = CacheWriter(source, spec, null, null)
        try {
            runInterruptible { writer.cache() }
        } catch (e: CancellationException) {
            writer.cancel()
            throw e
        } finally {
            source.close()
        }
    }

    private fun audioPrefetchDataSourceFactory(context: Context, videoId: String, quality: StreamQuality): CacheDataSource {
        val key = cacheKey(videoId, quality)
        val streamed = CacheDataSource.Factory()
            .setCache(StreamCache.get(context))
            .setUpstreamDataSourceFactory(resolving { quality })
            .setCacheKeyFactory { key }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return CacheDataSource.Factory()
            .setCache(StreamCache.downloads(context))
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(streamed)
            .setCacheKeyFactory { key }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .createDataSource()
    }

    /** Writable persistent layer used only by explicit offline-video downloads. */
    private fun audioDownloadDataSourceFactory(context: Context, videoId: String, quality: StreamQuality): CacheDataSource {
        val key = cacheKey(videoId, quality)
        val streamed = CacheDataSource.Factory()
            .setCache(StreamCache.get(context))
            .setUpstreamDataSourceFactory(resolving { quality })
            .setCacheKeyFactory { key }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return CacheDataSource.Factory()
            .setCache(StreamCache.downloads(context))
            .setUpstreamDataSourceFactory(streamed)
            .setCacheKeyFactory { key }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .createDataSource()
    }

    private fun videoDataSourceFactory(context: Context, videoId: String, quality: StreamQuality, tier: VideoQuality = videoTier()): CacheDataSource.Factory {
        val key = videoCacheKey(videoId, quality, tier)
        val upstream = http { videoStreamUrl(videoId, quality, tier) }
        return CacheDataSource.Factory()
            .setCache(StreamCache.videos(context))
            .setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory { key }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun videoDataSourceFactory(context: Context, quality: () -> StreamQuality): DataSource.Factory =
        DataSource.Factory {
            val app = context.applicationContext
            appContext = app
            // Resolve by the requested id per DataSpec, preserving the quality chosen for that item.
            val upstream = http { id -> videoStreamUrl(id, qualityFor(app, id, quality)) }
            val streamed = CacheDataSource.Factory()
                .setCache(StreamCache.videos(app))
                .setUpstreamDataSourceFactory(upstream)
                .setCacheKeyFactory { spec ->
                    val id = spec.uri.schemeSpecificPart
                    videoCacheKey(id, qualityFor(app, id, quality))
                }
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            // Persistent completed video downloads are read first and never written by playback.
            CacheDataSource.Factory()
                .setCache(StreamCache.videoDownloads(app))
                .setCacheWriteDataSinkFactory(null)
                .setUpstreamDataSourceFactory(streamed)
                .setCacheKeyFactory { spec ->
                    val id = spec.uri.schemeSpecificPart
                    val key = videoCacheKey(id, qualityFor(app, id, quality), VideoQuality.AUTO) // downloads keep the original key
                    // An unfinished download may be another picture size than the stream: mixing the two plays as garbage.
                    if (StreamCache.isComplete(StreamCache.videoDownloads(app), key)) key else "$key:unfinished"
                }
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource()
        }

    override fun forgetStream(uri: Uri) {
        val id = uri.schemeSpecificPart ?: return
        streamUrls.keys.removeIf { it.startsWith("$id|") }
        videoUrls.keys.removeIf { it.startsWith("$id|") }
        extracted.remove(id)
    }

    override fun forgetVideoMatch(song: SongEntity) {
        videos.remove(song.fileName)
        appContext?.getSharedPreferences(VIDEO_MATCH_PREFS, Context.MODE_PRIVATE)?.edit()?.remove(song.fileName)?.remove(NO_VIDEO + song.fileName)?.apply()
    }

    override fun chooseVideo(song: SongEntity, videoId: String) {
        videos.put(song.fileName, videoId)
        appContext?.getSharedPreferences(VIDEO_MATCH_PREFS, Context.MODE_PRIVATE)?.edit()?.putString(song.fileName, videoId)?.apply()
    }

    override fun videoKnown(song: SongEntity): Boolean {
        val prefs = appContext?.getSharedPreferences(VIDEO_MATCH_PREFS, Context.MODE_PRIVATE)
        return !song.isOnline || videos.get(song.fileName) != null || prefs != null && (song.fileName in prefs || noVideo(prefs, song))
    }

    /** Looked for within the last week, and there was none. */
    private fun noVideo(prefs: android.content.SharedPreferences, song: SongEntity) =
        System.currentTimeMillis() - prefs.getLong(NO_VIDEO + song.fileName, 0) in 0..NO_VIDEO_MS

    override suspend fun videoFor(song: SongEntity): String? = withContext(Dispatchers.IO) {
        if (!song.isOnline) return@withContext null
        val prefs = appContext?.getSharedPreferences(VIDEO_MATCH_PREFS, Context.MODE_PRIVATE)
        prefs?.getString(song.fileName, null)?.let { saved ->
            if (saved.isNotBlank()) { videos.put(song.fileName, saved); return@withContext saved }
            if (saved.isEmpty()) return@withContext null
        }
        videos.get(song.fileName)?.let { return@withContext it.ifEmpty { null } }
        if (prefs != null && noVideo(prefs, song)) return@withContext null
        init
        // Found as a video (Videos tab, Home, or a region where song search is empty): it is its own
        // video only when YouTube says it is an official music video. Most such uploads are lyric
        // videos or a still picture over the audio, which made the player "play" a picture.
        // Anything else falls through to the normal search for the song's real video.
        if (song.album == VIDEO_ALBUM && musicVideoType(song.fileName) == "MUSIC_VIDEO_TYPE_OMV" && !isStillPicture(song.fileName, song.title)) {
            videos.put(song.fileName, song.fileName)
            prefs?.edit()?.putString(song.fileName, song.fileName)?.apply()
            return@withContext song.fileName
        }
        // Search with the song's plain name and first artist: "(From ...)" and "feat." only dilute the results.
        val query = "${VideoMatch.coreTitle(song.title)} ${song.artist.split(',', '&').first().trim()}".trim()
        fun lookup(filter: String) = runCatching {
            retry {
                val ex = ServiceList.YouTube.getSearchExtractor(query, listOf(filter), "")
                ex.fetchPage()
                ex.initialPage.items.filterIsInstance<StreamInfoItem>().filterNot { it.isShortFormContent }
            }
        }
        // Music-video search often answers with the Topic audio or nothing (empty in some regions), so
        // plain videos are searched in parallel and the best match is picked from both.
        val (music, plain) = coroutineScope {
            val m = async(Dispatchers.IO) { lookup(MUSIC_VIDEOS) }
            val p = async(Dispatchers.IO) { lookup(YoutubeSearchQueryHandlerFactory.VIDEOS) }
            m.await() to p.await()
        }
        // A failed search is not evidence that no video exists. If both searches failed, or
        // every successful search returned no candidates while another search failed, propagate
        // the error so the caller can retry instead of caching a false negative for 24 hours.
        (music.exceptionOrNull() as? InterruptedException)?.let { throw it }
        (plain.exceptionOrNull() as? InterruptedException)?.let { throw it }
        val hits = (music.getOrDefault(emptyList()) + plain.getOrDefault(emptyList())).distinctBy { it.url }
        if (hits.isEmpty() && (music.isFailure || plain.isFailure)) {
            throw music.exceptionOrNull() ?: plain.exceptionOrNull()!!
        }
        // The song's own id is its audio, never its video (a Topic art track found by the search).
        val ownId = song.fileName
        val usable = hits.filter { h -> runCatching { YoutubeStreamLinkHandlerFactory.getInstance().getId(h.url) }.getOrNull() != ownId }
        val candidates = usable.map { VideoMatch.Candidate(it.name, it.uploaderName.orEmpty(), it.duration, it.viewCount) }
        // Strict first; if nothing passes, a looser second pass (covers, live takes and remixes are still
        // rejected) so fewer songs end up with a greyed-out Video button.
        val ranked = VideoMatch.rank(song.title, song.artist, song.durationMs / 1000, candidates)
            .ifEmpty { VideoMatch.rank(song.title, song.artist, song.durationMs / 1000, candidates, relaxed = true) }
        // The title match alone isn't proof of a video: a song with no music video still turns up
        // lyric videos, fan uploads and slowed/reverb edits, which are the audio over a still picture.
        // Picking one made a song with no video "play" a picture, so it never fell back to audio.
        // YouTube Music itself only offers Video for an official music video, and says which one is:
        // each upload carries a type (OMV official, UGC user upload, ATV art track). Only an OMV counts.
        // The best few matches are checked, in order.
        var best: Int? = null
        var unsure = false
        for (i in ranked.take(3)) {
            val vid = runCatching { YoutubeStreamLinkHandlerFactory.getInstance().getId(usable[i].url) }.getOrNull() ?: continue
            when (musicVideoType(vid)) {
                // Many artists' official uploads are still the cover over the audio; those don't count.
                "MUSIC_VIDEO_TYPE_OMV" -> if (!isStillPicture(vid, usable[i].name)) { best = i; break }
                null -> unsure = true // couldn't ask: not evidence either way
                else -> {}
            }
        }
        if (best == null && unsure) throw IOException("Couldn't confirm a music video for ${song.title}")
        // If the successful search produced no acceptable match but the other search failed,
        // the result is inconclusive rather than a confirmed no-video result.
        if (best == null && (music.isFailure || plain.isFailure)) {
            throw music.exceptionOrNull() ?: plain.exceptionOrNull()!!
        }
        val id = best?.let { runCatching { YoutubeStreamLinkHandlerFactory.getInstance().getId(usable[it].url) }.getOrNull() }
        videos.put(song.fileName, id ?: "")
        if (id != null) prefs?.edit()?.putString(song.fileName, id)?.apply()
        else prefs?.edit()?.putLong(NO_VIDEO + song.fileName, System.currentTimeMillis())?.apply()
        id
    }

    private fun cacheKey(videoId: String, q: StreamQuality) = "yt:$videoId:$q"

    override fun isCached(context: Context, song: SongEntity): Boolean =
        isDownloaded(context, song) || StreamQuality.values().any { StreamCache.isComplete(context, cacheKey(song.fileName, it)) }

    override fun cacheBytes(context: Context): Long =
        StreamCache.get(context).cacheSpace + StreamCache.videos(context).cacheSpace

    override fun clearCache(context: Context) {
        StreamCache.clear(context)
        pinned.clear()
    }

    // ---- Downloads ---------------------------------------------------------------------------

    override fun isDownloaded(context: Context, song: SongEntity): Boolean {
        val saved = StreamCache.downloads(context)
        return StreamQuality.values().any { StreamCache.isComplete(saved, cacheKey(song.fileName, it)) }
    }

    override fun downloadedIds(context: Context): Set<String> {
        val saved = StreamCache.downloads(context)
        val matches = context.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE).all
        val companionVideoIds = matches.values.filterIsInstance<String>().toSet()
        val songIds = matches.keys
        return saved.keys.filter { StreamCache.isComplete(saved, it) }
            .mapNotNull { it.split(':').getOrNull(1) }
            .filterTo(HashSet()) { it !in companionVideoIds || it in songIds }
    }

    override fun downloadedVideoIds(context: Context): Set<String> {
        val saved = StreamCache.videoDownloads(context)
        val mapping = context.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE).all
        val result = HashSet<String>()
        for ((songId, value) in mapping) {
            val videoId = value as? String ?: continue
            if (StreamQuality.values().any { q -> StreamCache.isComplete(saved, videoCacheKey(videoId, q, VideoQuality.AUTO)) }) result += songId
        }
        return result
    }

    override fun downloadBytes(context: Context): Long = StreamCache.downloads(context).cacheSpace + StreamCache.videoDownloads(context).cacheSpace

    override fun downloadInfo(context: Context): Map<String, com.skarif.kairos.data.DownloadInfo> {
        val matches = context.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE).all
        // A music video is saved under its own id; its bytes belong to the song it goes with.
        val songOf = HashMap<String, String>()
        for ((songId, videoId) in matches) if (videoId is String) songOf[videoId] = songId
        val found = HashMap<String, com.skarif.kairos.data.DownloadInfo>()
        fun add(cache: androidx.media3.datasource.cache.Cache, video: Boolean) = cache.keys.toList().forEach { key ->
            val id = key.split(':').getOrNull(1) ?: return@forEach
            val songId = if (id in matches) id else songOf[id] ?: id
            var bytes = 0L
            var saved = 0L
            for (span in cache.getCachedSpans(key)) {
                bytes += span.length
                saved = maxOf(saved, span.file?.lastModified() ?: 0L)
            }
            val was = found[songId] ?: com.skarif.kairos.data.DownloadInfo(0, 0, 0)
            // The video's own sound track counts as video: removing the video frees it.
            found[songId] = if (video || id != songId) was.copy(videoBytes = was.videoBytes + bytes, savedAtMs = maxOf(was.savedAtMs, saved))
                else was.copy(audioBytes = was.audioBytes + bytes, savedAtMs = maxOf(was.savedAtMs, saved))
        }
        add(StreamCache.downloads(context), video = false)
        add(StreamCache.videoDownloads(context), video = true)
        return found
    }

    override fun removeDownload(context: Context, videoId: String) {
        val saved = StreamCache.downloads(context)
        val videoSaved = StreamCache.videoDownloads(context)
        val matches = context.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE)
        val matchedVideoId = matches.getString(videoId, null)
        StreamQuality.values().forEach { q ->
            saved.removeResource(cacheKey(videoId, q))
            videoSaved.removeResource(videoCacheKey(videoId, q, VideoQuality.AUTO))
            if (matchedVideoId != null) {
                saved.removeResource(cacheKey(matchedVideoId, q))
                videoSaved.removeResource(videoCacheKey(matchedVideoId, q, VideoQuality.AUTO))
            }
        }
        matches.edit().remove(videoId).apply()
    }

    override fun removeAllDownloads(context: Context) {
        for (saved in listOf(StreamCache.downloads(context), StreamCache.videoDownloads(context))) saved.keys.toList().forEach(saved::removeResource)
        context.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE).edit().clear().apply()
    }

    override fun removeVideoDownload(context: Context, songId: String) {
        val matches = context.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE)
        val matchedVideoId = matches.getString(songId, null) ?: return
        StreamCache.videoDownloads(context).let { saved ->
            StreamQuality.values().forEach { saved.removeResource(videoCacheKey(matchedVideoId, it, VideoQuality.AUTO)) }
        }
        if (matchedVideoId != songId) StreamCache.downloads(context).let { saved ->
            StreamQuality.values().forEach { saved.removeResource(cacheKey(matchedVideoId, it)) }
        }
        matches.edit().remove(songId).apply()
    }

    override fun setCacheLimit(context: Context, bytes: Long) = StreamCache.setLimit(context, bytes)

    override suspend fun fetchM4a(song: SongEntity, into: java.io.File, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        init
        val info = retry { StreamInfo.getInfo(ServiceList.YouTube, watchUrl(song.fileName)) }
        val stream = info.audioStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == org.schabi.newpipe.extractor.MediaFormat.M4A }
            .maxByOrNull(::kbps) ?: throw IOException("No M4A audio for ${song.fileName}")
        NewPipeDownloader.downloadTo(stream.content, into, progress)
    }

    override suspend fun fetchMp4Video(song: SongEntity, into: java.io.File, picture: VideoQuality, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        init
        val videoId = videoFor(song) ?: throw IOException("No matching video for ${song.title}")
        val info = retry { StreamInfo.getInfo(ServiceList.YouTube, watchUrl(videoId)) }
        fun height(s: org.schabi.newpipe.extractor.stream.VideoStream) = s.resolution.substringBefore('p').toIntOrNull() ?: 0
        // H.264 only: MediaMuxer and every player take it; YouTube's AV1/VP9 files often don't play elsewhere.
        val cap = if (picture == VideoQuality.AUTO) 1080 else picture.maxHeight
        val all = info.videoOnlyStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == org.schabi.newpipe.extractor.MediaFormat.MPEG_4 && it.codec.orEmpty().startsWith("avc") }
        val pick = all.filter { height(it) <= cap }.maxByOrNull(::height) ?: all.minByOrNull(::height) ?: throw IOException("No H.264 video for ${song.title}")
        val sound = info.audioStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && it.format == org.schabi.newpipe.extractor.MediaFormat.M4A }
            .maxByOrNull(::kbps) ?: throw IOException("No M4A audio for ${song.title}")
        val v = java.io.File(into.path + ".v"); val a = java.io.File(into.path + ".a")
        try {
            NewPipeDownloader.downloadTo(pick.content, v) { progress(it * 0.75f) }
            NewPipeDownloader.downloadTo(sound.content, a) { progress(0.75f + it * 0.2f) }
            Mp4Mux.join(v, a, into)
        } finally { v.delete(); a.delete() }
        progress(1f)
    }

    override suspend fun download(context: Context, song: SongEntity, quality: StreamQuality, progress: (Float) -> Unit) {
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val id = song.fileName
            // The quality it's already playing or streamed at, so those bytes are reused instead of fetched again.
            // Never below the download setting: a song streamed at Data saver is fetched again at the chosen tier.
            val q = DownloadPlan.quality(quality, pinned[id]) { StreamCache.isComplete(app, cacheKey(id, it)) }
            pinned.putIfAbsent(id, q)
            val key = cacheKey(id, q)
            val streamed = CacheDataSource.Factory()
                .setCache(StreamCache.get(app))
                .setCacheWriteDataSinkFactory(null) // read what's there, don't fill the stream cache too
                .setUpstreamDataSourceFactory(resolving { q })
                .setCacheKeyFactory { key }
            val newSource = {
                CacheDataSource.Factory()
                    .setCache(StreamCache.downloads(app))
                    .setUpstreamDataSourceFactory(streamed)
                    .setCacheKeyFactory { key }
                    .createDataSource()
            }
            val total = runCatching { lengthOf(streamUrl(id, q)) }.getOrNull()
            cacheInChunks(newSource, StreamCache.downloads(app), mediaUri(song), key, total, progress)
            if (!StreamCache.isComplete(StreamCache.downloads(app), key)) throw IOException("Download of $id didn't finish")
        }
    }

    override suspend fun downloadVideo(context: Context, song: SongEntity, quality: StreamQuality, picture: VideoQuality, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        appContext = app
        val videoId = videoFor(song) ?: throw IOException("No matching video for ${song.title}")
        app.getSharedPreferences("video_download_matches", Context.MODE_PRIVATE).edit().putString(song.fileName, videoId).apply()
        val q = qualityFor(app, videoId) { quality }
        val videoKey = videoCacheKey(videoId, q, VideoQuality.AUTO)
        // Started at another picture size and not finished: those bytes are from a different file, so start over.
        val sizes = app.getSharedPreferences("video_download_sizes", Context.MODE_PRIVATE)
        if (sizes.getString(videoKey, VideoQuality.AUTO.name) != picture.name && !StreamCache.isComplete(StreamCache.videoDownloads(app), videoKey)) {
            StreamCache.videoDownloads(app).removeResource(videoKey)
            sizes.edit().putString(videoKey, picture.name).commit()
        }
        // A picture size chosen for downloads holds even when the sound is saved at Data saver.
        val pictureQ = if (picture == VideoQuality.AUTO) q else StreamQuality.HIGH
        val videoUpstream = videoDataSourceFactory(app, videoId, pictureQ, picture)
        val newVideoSource = {
            CacheDataSource.Factory()
                .setCache(StreamCache.videoDownloads(app))
                .setUpstreamDataSourceFactory(videoUpstream)
                .setCacheKeyFactory { videoKey }
                .createDataSource()
        }
        val videoTotal = runCatching { lengthOf(videoStreamUrl(videoId, pictureQ, picture)) }.getOrNull()
        cacheInChunks(newVideoSource, StreamCache.videoDownloads(app), videoUri(videoId), videoKey, videoTotal) { p -> progress((p * 0.5f).coerceIn(0f, 0.5f)) }

        // Video playback merges the picture with that video's own audio track. Persist that audio
        // under the same key used by audioUri(videoId), so the merged source works offline too.
        val audioKey = cacheKey(videoId, q)
        val audioTotal = runCatching { lengthOf(streamUrl(videoId, q)) }.getOrNull()
        cacheInChunks({ audioDownloadDataSourceFactory(app, videoId, q) }, StreamCache.downloads(app), audioUri(videoId), audioKey, audioTotal) { p ->
            progress((0.5f + p * 0.5f).coerceIn(0.5f, 1f))
        }
        if (!StreamCache.isComplete(StreamCache.videoDownloads(app), videoKey)) throw IOException("Video download of $videoId didn't finish")
        if (!StreamCache.isComplete(StreamCache.downloads(app), audioKey)) throw IOException("Video audio download of $videoId didn't finish")
        progress(1f)
    }

    /** The file's size from a stream URL's clen parameter, or null. */
    private fun lengthOf(url: String): Long? = DownloadPlan.lengthOf(url)

    /**
     * Saves [uri] into [cache] under [key]. YouTube slows one long request down to about playing
     * speed, so when the size is known the file is fetched as [DL_CHUNK] pieces, [DL_PARALLEL] at a
     * time (each a short request it serves at full speed). Unknown size: one request, as before.
     */
    private suspend fun cacheInChunks(
        newSource: () -> DataSource, cache: androidx.media3.datasource.cache.Cache, uri: Uri, key: String,
        total: Long?, progress: (Float) -> Unit,
    ) = coroutineScope {
        if (total == null) {
            val source = newSource()
            val writer = CacheWriter(source as CacheDataSource, DataSpec.Builder().setUri(uri).setKey(key).build(), null) { length, done, _ ->
                if (length > 0) progress(done.toFloat() / length)
            }
            try {
                val work = async(Dispatchers.IO) { writer.cache() }
                try { work.await() } catch (e: CancellationException) { writer.cancel(); throw e }
            } finally { runCatching { source.close() } }
            return@coroutineScope
        }
        // The length goes in first, so the finished file counts as complete.
        cache.applyContentMetadataMutations(
            key, androidx.media3.datasource.cache.ContentMetadataMutations().also {
                androidx.media3.datasource.cache.ContentMetadataMutations.setContentLength(it, total)
            },
        )
        val starts = DownloadPlan.pieces(total, DL_CHUNK).map { it.first }
        val done = java.util.concurrent.atomic.AtomicLongArray(starts.size)
        val gate = kotlinx.coroutines.sync.Semaphore(DL_PARALLEL)
        val report = { progress((((0 until done.length()).sumOf { done.get(it) }).toFloat() / total).coerceIn(0f, 1f)) }
        starts.mapIndexed { i, start ->
            async(Dispatchers.IO) {
                gate.acquire()
                try {
                    val len = minOf(DL_CHUNK, total - start)
                    if (cache.isCached(key, start, len)) { done.set(i, len); report(); return@async }
                    var attempt = 0
                    while (true) {
                        val source = newSource() as CacheDataSource
                        val writer = CacheWriter(source, DataSpec.Builder().setUri(uri).setKey(key).setPosition(start).setLength(len).build(), null) { _, cached, _ ->
                            done.set(i, cached); report()
                        }
                        try {
                            runInterruptible { writer.cache() }
                            break
                        } catch (e: CancellationException) {
                            writer.cancel(); throw e
                        } catch (e: Exception) {
                            if (++attempt >= 3) throw e
                            kotlinx.coroutines.delay(500L * attempt)
                        } finally { runCatching { source.close() } }
                    }
                } finally { gate.release() }
            }
        }.awaitAll()
        progress(1f)
    }

    /** Which quality to use for [videoId]: already pinned, else one downloaded, else the setting. One fully cached is used if it is as good, or without a connection. */
    private fun qualityFor(context: Context, videoId: String, setting: () -> StreamQuality): StreamQuality =
        pinned.getOrPut(videoId) {
            val saved = StreamCache.downloads(context)
            StreamQuality.values().reversed().firstOrNull { StreamCache.isComplete(saved, cacheKey(videoId, it)) }
                ?: run {
                    val kept = StreamQuality.values().reversed().firstOrNull { StreamCache.isComplete(context, cacheKey(videoId, it)) }
                    val wanted = setting()
                    val connected = context.getSystemService(android.net.ConnectivityManager::class.java)?.activeNetwork != null
                    if (kept != null && (kept >= wanted || !connected)) kept else wanted
                }
        }

    private val DL_CHUNK = 1L shl 21 // 2 MB
    private val DL_PARALLEL = 4

    /** Where the sound itself comes from. Tests put a made-up one here. */
    internal var sounds: DataSource.Factory? = null
    private val requests by lazy {
        DefaultHttpDataSource.Factory()
            .setUserAgent(NewPipeDownloader.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            // Every stream's download speed feeds the estimate Auto quality goes by.
            .setTransferListener(speed)
    }

    /** Reads what [address] gives for a video id. Our Uris become it only when bytes are actually fetched, so it is always fresh. */
    private fun http(address: (String) -> String) = DataSource.Factory {
        PiecesDataSource((sounds ?: requests).createDataSource(), DL_CHUNK, opened = { starts.opened(it.schemeSpecificPart) }) { uri, refused ->
            val id = uri.schemeSpecificPart
            if (refused != null) {
                forgetAddress(id, refused.toString())
                // It may be the address, or something that was kept until a restart. Once each for a song: the visitor the
                // address was given to, then the extractor's copy of YouTube's player, which works some addresses out.
                when (starts.refused(id)) {
                    1 -> NewPipeDownloader.forgetVisitor()
                    2 -> org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager.clearAllCaches()
                }
            } else starts.asking(id)
            Uri.parse(address(id)).also { starts.opening(id) }
        }
    }

    /** Only while it is still the one in use: of several requests refused together, the first gets the new address for all. */
    private fun forgetAddress(id: String, url: String) {
        if (streamUrls.values.removeIf { it.url == url } or videoUrls.values.removeIf { it.url == url }) extracted.remove(id)
    }

    private val speed = StreamSpeed()

    override fun measuredBitrate(): Long? = speed.estimate

    override fun releaseStreamPins(keep: Set<String>) {
        pinned.keys.retainAll(keep)
    }

    private fun resolving(quality: (String) -> StreamQuality) = http { id -> streamUrl(id, quality(id)) }

    override fun dataSourceFactory(context: Context, quality: () -> StreamQuality): DataSource.Factory {
        val app = context.applicationContext
        appContext = app
        val key = { spec: DataSpec -> spec.uri.schemeSpecificPart.let { cacheKey(it, qualityFor(app, it, quality)) } }
        // Downloads first (read only), then the stream cache, then the network.
        val streamed = CacheDataSource.Factory()
            .setCache(StreamCache.get(app))
            .setUpstreamDataSourceFactory(resolving { qualityFor(app, it, quality) })
            .setCacheKeyFactory(key)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val cached = CacheDataSource.Factory()
            .setCache(StreamCache.downloads(app))
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(streamed)
            .setCacheKeyFactory(key)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        // Video has its own bounded cache; prefetched startup bytes are reused by playback and
        // cannot evict audio. The rest of the clip streams through the same cache transparently.
        val video = videoDataSourceFactory(app, quality)
        val local = DefaultDataSource.Factory(app)
        return DataSource.Factory {
            RoutingDataSource(mapOf(SCHEME to cached.createDataSource(), SCHEME_VIDEO to video.createDataSource()), local.createDataSource())
        }
    }

    /** Called on the player's loading thread, so blocking here is fine. */
    private fun streamUrl(videoId: String, quality: StreamQuality): String {
        if (offline()) throw IOException("Offline mode is on")
        val key = "$videoId|$quality"
        streamUrls[key]?.let { if (System.currentTimeMillis() - it.at < URL_TTL_MS) return it.url }
        try {
            init
            val info = infoFor(videoId)
            // Audio-only streams here; the picture is only fetched by [videoStreamUrl], when the player is in video mode.
            val streams = info.audioStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
                .sortedBy(::kbps)
            if (streams.isEmpty()) throw IOException("No playable audio stream")
            val pick = when (quality) {
                StreamQuality.LOW -> streams.first()
                StreamQuality.HIGH -> streams.last()
                StreamQuality.NORMAL -> streams.lastOrNull { kbps(it) in 1..140 } ?: streams.first()
            }
            return pick.content.also { putResolved(streamUrls, key, it) }
        } catch (e: Exception) {
            throw friendlyStreamError(e, "Couldn't load audio stream") // the player only reports IOExceptions as load errors
        }
    }

    /**
     * The picture only (no sound): YouTube now serves almost nothing with picture and sound in one
     * file, so video mode plays this merged with the song's own audio (see PlaybackService).
     * Data saver takes the smallest. Called on the player's loading thread, so blocking is fine.
     */
    private fun videoStreamUrl(videoId: String, quality: StreamQuality, tier: VideoQuality = videoTier()): String {
        if (offline()) throw IOException("Offline mode is on")
        val key = "$videoId|$quality|${tier.name}"
        videoUrls[key]?.let { if (System.currentTimeMillis() - it.at < URL_TTL_MS) return it.url }
        try {
            init
            val info = infoFor(videoId)
            fun height(s: org.schabi.newpipe.extractor.stream.VideoStream) = s.resolution.substringBefore('p').toIntOrNull() ?: 0
            // Picture-only streams first; a muxed one (rare now) works too, its own sound is just not used.
            val all = (info.videoOnlyStreams + info.videoStreams)
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
            if (all.isEmpty()) throw IOException("No playable video stream")
            // MP4 (H.264) plays on every phone's hardware decoder; WebM only when it's all there is.
            val usable = all.filter { it.format == org.schabi.newpipe.extractor.MediaFormat.MPEG_4 }.ifEmpty { all }
                .sortedBy(::height)
            val pick = if (tier == VideoQuality.AUTO) {
                when (quality) {
                    StreamQuality.LOW -> usable.first()
                    else -> usable.lastOrNull { height(it) <= 720 } ?: usable.first()
                }
            } else {
                // The listener's choice; the mobile-data saver still caps it at 360p.
                val cap = if (quality == StreamQuality.LOW) minOf(tier.maxHeight, 360) else tier.maxHeight
                usable.lastOrNull { height(it) <= cap } ?: usable.first()
            }
            return pick.content.also { putResolved(videoUrls, key, it) }
        } catch (e: Exception) {
            throw friendlyStreamError(e, "Couldn't load video stream")
        }
    }

    /** Average bitrate in kbps; some streams only report the peak, in bits per second. */
    private fun kbps(s: AudioStream): Int = if (s.averageBitrate > 0) s.averageBitrate else s.bitrate / 1000

    private fun StreamInfoItem.toSong(tidy: Boolean, query: String = ""): SongEntity? {
        val videoId = runCatching { YoutubeStreamLinkHandlerFactory.getInstance().getId(url) }.getOrNull() ?: return null
        val uploader = uploaderName.orEmpty()
        val topic = uploader.endsWith(" - Topic")
        val (title, artist) = if (tidy) SongMatch.clean(name, uploader, query) else name to uploader.removeSuffix(" - Topic")
        return SongEntity(
            id = idFor(videoId),
            title = title,
            artist = artist.ifBlank { "Unknown artist" },
            album = if (topic) this@YouTubeMusic.name else VIDEO_ALBUM,
            albumId = 0,
            durationMs = duration.coerceAtLeast(0) * 1000,
            track = 0,
            year = 0,
            folder = "",
            fileName = videoId,
            volume = ONLINE_VOLUME,
            mimeType = "audio/opus",
            sizeBytes = 0,
            dateAddedSec = System.currentTimeMillis() / 1000,
            bitrate = 0,
            artUrl = art(thumbnails, square = topic),
        )
    }

    /** The largest image; YouTube Music art can be asked for as a large square. */
    private fun art(images: List<Image>, square: Boolean): String? =
        images.maxByOrNull { it.height }?.url?.let { if (square) squareArt(it) else it }

    /** YouTube Music art URLs end in a size like "=w60-h60-l90-rj"; ask for a large square instead. */
    private fun squareArt(url: String): String =
        if ("googleusercontent.com" in url) url.replace(Regex("=w\\d+-h\\d+.*$"), "=w1080-h1080-l90-rj") else url

    internal fun idFor(videoId: String): Long = onlineId(videoId)
}

/**
 * Saved video matches. "video_matches" (v1) holds matches made before Topic art tracks were
 * rejected: many of them are a song's own audio over its cover, which made Video show a still
 * picture and never fall back. v2 starts clean, so every song is looked up again with the fixed picker.
 */
private const val VIDEO_MATCH_PREFS = "video_matches_v6"
/** Before a song's id there: when it was last found to have no video. */
private const val NO_VIDEO = "none:"
private const val NO_VIDEO_MS = 7 * 86_400_000L
/** Below this share of pixels changing between storyboard frames, an upload is a still picture (see isStillPicture). */
private const val STILL_CHANGE = 0.06
/** Titles of uploads that are the song over lyrics or a visualiser, not a music video. */
private val NOT_A_VIDEO = Regex("""\b(lyrics?|lyric video|visuali[sz]er|official audio|audio only|letra|testo)\b""", RegexOption.IGNORE_CASE)

/**
 * The songs in YouTube Music's answer for a radio ([page]); none when it looks different. [topic]: the album shown for
 * a song that is its own upload, as against a video of it.
 */
internal fun songsInQueue(page: String, topic: String): List<SongEntity> = runCatching {
    fun org.json.JSONObject.at(vararg keys: String) = keys.fold(this as org.json.JSONObject?) { o, k -> o?.optJSONObject(k) }
    fun org.json.JSONObject?.text(): String = this?.optJSONArray("runs")?.let { r -> (0 until r.length()).joinToString("") { r.getJSONObject(it).optString("text") } }.orEmpty()
    val tab = org.json.JSONObject(page).at("contents", "singleColumnMusicWatchNextResultsRenderer", "tabbedRenderer", "watchNextTabbedResultsRenderer")!!
        .getJSONArray("tabs").getJSONObject(0)
    val list = tab.at("tabRenderer", "content", "musicQueueRenderer", "content", "playlistPanelRenderer")!!.getJSONArray("contents")
    (0 until list.length()).mapNotNull { i ->
        val o = list.getJSONObject(i).let { it.optJSONObject("playlistPanelVideoRenderer") ?: it.at("playlistPanelVideoWrapperRenderer", "primaryRenderer", "playlistPanelVideoRenderer") } ?: return@mapNotNull null
        val id = o.optString("videoId").ifEmpty { return@mapNotNull null }
        val name = o.optJSONObject("title").text().ifEmpty { return@mapNotNull null }
        // "Singer & Singer • Album • 2024", or "Channel • 5M views • 40K likes".
        val by = o.optJSONObject("longBylineText").text().substringBefore(" • ").trim()
        val length = o.optJSONObject("lengthText").text().split(':').mapNotNull { it.trim().toLongOrNull() }.fold(0L) { sum, n -> sum * 60 + n }
        val itself = o.at("navigationEndpoint", "watchEndpoint", "watchEndpointMusicSupportedConfigs", "watchEndpointMusicConfig")?.optString("musicVideoType") == "MUSIC_VIDEO_TYPE_ATV"
        val art = o.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.let { t -> t.optJSONObject(t.length() - 1)?.optString("url") }
        val (title, artist) = if (itself) name to by else SongMatch.clean(name, by, "")
        onlineSong(id, title, artist.ifBlank { "Unknown artist" }, length * 1000, if (itself) topic else com.skarif.kairos.data.ContentFilter.VIDEO_ALBUM, art)
    }
}.getOrDefault(emptyList())

/** The id of the list with all of an artist's songs, in the answer for their YouTube Music page; null when there is none. */
internal fun songListIn(page: String): String? = Regex("\"browseId\":\"VL(OLAK5uy_[\\w-]+)\"").find(page)?.groupValues?.get(1)
