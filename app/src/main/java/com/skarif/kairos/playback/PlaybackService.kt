package com.skarif.kairos.playback

import android.app.PendingIntent
import com.skarif.kairos.online.isStream
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.skarif.kairos.lyrics.Lyrics
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.SystemClock
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.skarif.kairos.MainActivity
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.LyricsRepository
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.ReplayGainMode
import com.skarif.kairos.data.ScrobbleRule
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.db.PlayEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.pow
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.PlaybackException
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.skarif.kairos.data.StreamQuality
import com.skarif.kairos.online.Flavor
import com.skarif.kairos.widget.KairosWidget
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex

/**
 * Owns the ExoPlayer. Runs in the background, shows the media notification and lock-screen
 * controls, and keeps playing when the UI is closed.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val effects = AudioEffects()
    private val container get() = (application as PlayerApp).container
    private var builtWithFloat = false
    private var bitPerfectLabel: String? = null

    // Listening time for the current song, for Stats.
    private var currentSongId: Long? = null
    private var currentIsStream = false
    private var playingSince = 0L
    private var listenedMs = 0L
    private var songStartedAt = 0L
    private var songLengthMs = 0L
    /** Listening time at the last write, see [listenSaveDue]. */
    private var savedMs = 0L
    /** Row id of the current song's play event once saved, so later saves update the same row. */
    private var eventRow = EventRow()
    private val saveLock = Mutex()
    private var tickJob: Job? = null

    // Device behaviours (see DeviceBehaviours.kt) and the soft fade between songs (see SongFade).
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val muteState = PauseOnMute()
    private val route = RouteResume()
    private var lastPauseOnMute = false
    /** Our own pause/play calls come back through the listener as "user requests"; this tells them apart. */
    private var ownChangeTo: Boolean? = null
    private var ownChangeUntil = 0L
    private var fadeJob: Job? = null
    private var fadeMsApplied = -1L
    private var fadeInThisSong = false
    private var lastAlbum: String? = null
    /** For the current play: whether its listen and its "now playing" have already been sent. */
    private var scrobbled = false
    private var nowPlayingSent = false

    override fun onCreate() {
        super.onCreate()
        val s = container.settings.settings.value
        builtWithFloat = s.outputMode != OutputMode.STANDARD
        // Renderers: decoder fallback (a phone whose first VP9/AV1 decoder fails to start tries the next one
        // instead of dropping to audio) and asynchronous codec queueing, which keeps frames flowing when
        // the playback thread is busy (fewer dropped video frames).
        // The audio sink is wrapped: Kairos's own EQ and reverb (DspAudioSink), then the tap the Reactive seek bar
        // and the visualizer listen to (TapAudioSink), so they see the music as it is played.
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink? =
                super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)?.let { DspAudioSink(TapAudioSink(it)) }
        }
            .setEnableAudioFloatOutput(builtWithFloat)
            .setEnableDecoderFallback(true)
            .forceEnableMediaCodecAsynchronousQueueing()
        // Buffering: the default target is sized for video (about 125 MB of memory), which means heap
        // pressure and GC pauses during playback. A 1080p stream needs ~25 MB for 50 s, so 48 MB loses
        // nothing for songs or video and cuts the memory. Playback also starts after 1.5 s of data
        // (default 2.5 s) and resumes after a stall at 3.5 s (default 5 s); a radio station waits for 10 s (StreamLoadControl).
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(50_000, 50_000, 1_500, 3_500)
            .setTargetBufferBytes(48 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
            .let(::StreamLoadControl)
        val player = ExoPlayer.Builder(this, renderers)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            // A data source that also understands streamed songs' Uris.
            .apply {
                val online = Flavor.online
                online.setVideoQualityProvider { container.settings.settings.value.videoQuality }
                val data = online.dataSourceFactory(this@PlaybackService, ::streamQuality)
                val retries = com.skarif.kairos.online.SongRetries()
                val default = DefaultMediaSourceFactory(data).setLoadErrorHandlingPolicy(retries)
                // Video mode: the picture-only stream merged with the song's own audio.
                setMediaSourceFactory(object : MediaSource.Factory by default {
                    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                        val uri = mediaItem.localConfiguration?.uri
                        if (uri?.scheme != VIDEO_SCHEME) return default.createMediaSource(mediaItem)
                        val videoId = uri.schemeSpecificPart.orEmpty()
                        if (videoId.isBlank()) {
                            Log.w("KairosVideo", "Empty video id in $uri; falling back to default source")
                            return default.createMediaSource(mediaItem)
                        }
                        return try {
                            val progressive = ProgressiveMediaSource.Factory(data).setLoadErrorHandlingPolicy(retries)
                            MergingMediaSource(
                                // Pass the original mediaItem so MergingMediaSource preserves mediaId and mediaMetadata in the Timeline.
                                progressive.createMediaSource(mediaItem),
                                progressive.createMediaSource(MediaItem.fromUri(online.audioUri(videoId))),
                            )
                        } catch (e: Exception) {
                            Log.w("KairosVideo", "Failed to build MergingMediaSource for $videoId; falling back to audio", e)
                            default.createMediaSource(mediaItem.buildUpon().setUri(online.audioUri(videoId)).build())
                        }
                    }
                })
            }
            // Streams need the network to stay up while the screen is off.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(playerListener)
        player.addAnalyticsListener(analytics)

        session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .build()

        scope.launch {
            container.settings.settings.collect { st ->
                effects.attach(player.audioSessionId, st)
                if (st.eqPerOutput) syncEqOutput(st)
                if (st.outputMode != OutputMode.BIT_PERFECT) BitPerfect.clear(this@PlaybackService)
                applyReplayGain(st)
                // Bit-perfect must not touch the audio: no silence cutting there.
                player.skipSilenceEnabled = st.skipSilence && st.outputMode != OutputMode.BIT_PERFECT
                if (fadeMs() != fadeMsApplied) syncFade()
                if (st.pauseOnMute != lastPauseOnMute) {
                    lastPauseOnMute = st.pauseOnMute
                    muteState.reset()
                    checkMute() // only sets the baseline
                }
            }
        }
        // The one place the player's volume is written: ReplayGain x sleep fade x song fade.
        scope.launch { OutputGain.product.collect { player.volume = it } }

        contentResolver.registerContentObserver(android.provider.Settings.System.CONTENT_URI, true, volumeObserver)
        audio.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(
            this, screenReceiver, IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        KairosWidget.live = ::updateWidget
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        // The buttons can't reach a stopped service: point them at the app until it plays again.
        KairosWidget.live = null
        container.ambient.songPlaying.value = false
        runCatching { KairosWidget.refresh(this) }
        recordListening()
        effects.release()
        BitPerfect.clear(this)
        runCatching { contentResolver.unregisterContentObserver(volumeObserver) }
        runCatching { audio.unregisterAudioDeviceCallback(deviceCallback) }
        runCatching { unregisterReceiver(screenReceiver) }
        OutputGain.transition.value = 1f
        OutputGain.replay.value = 1f
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** Items arrive from the UI with only a media id; turn that into the file's content Uri here. */
    private val callback = object : MediaSession.Callback {
        /**
         * The lock screen / notification / system media controls connect through the "media
         * notification controller". Without the timeline command, Media3 stops mirroring the
         * whole queue to Android's media session: with a 2,000-song queue that mirror was rebuilt
         * on the main thread on every queue change and froze the app for 100-540 ms (measured
         * with the in-app performance log). Play/pause, next/previous, seeking and the song's
         * details keep working there; only the queue list is not shared with the system.
         */
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            if (!session.isMediaNotificationController(controller)) return super.onConnect(session, controller)
            val commands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                .remove(Player.COMMAND_GET_TIMELINE)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailablePlayerCommands(commands)
                .build()
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.map(::resolve).toMutableList())
    }

    private fun resolve(item: MediaItem): MediaItem {
        if (item.localConfiguration != null) return item
        item.requestMetadata.mediaUri?.let { return item.buildUpon().setUri(it).build() } // online song
        val id = item.mediaId.toLongOrNull() ?: return item
        return item.buildUpon()
            .setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
            .build()
    }

    /** Online songs skipped in a row because they failed to load; stops a dead network racing through the queue. */
    private var onlineSkips = 0

    /** The song that already got its one fresh-address retry after an error. */
    private var retriedItem: String? = null

    private var widgetJob: Job? = null

    /**
     * Keeps the home-screen widgets in step: song, cover, play/pause, time, shuffle, repeat and heart.
     * Runs on song change, play/pause, seek and mode changes only (the elapsed time ticks in the launcher).
     * Nothing to do without a widget.
     */
    private fun updateWidget() {
        widgetSoon?.cancel()
        // A song change calls this several times, just when the app needs its main thread: once, a moment later.
        widgetSoon = scope.launch {
            delay(150)
            updateLyricsWidget()
            moveWidgetSeekBar()
            pushWidget()
        }
    }

    private var widgetSoon: Job? = null

    private fun pushWidget() {
        if (!KairosWidget.active(this)) { widgetJob?.cancel(); return }
        val p = session?.player ?: return
        val item = p.currentMediaItem
        val id = item?.mediaId?.toLongOrNull()
        val playing = p.isPlaying
        widgetJob?.cancel()
        widgetJob = scope.launch {
            val song = id?.let { container.db.songs().observe(it).first() }
            val cover = song?.let { container.artwork.load(it, 480) }
            // Stays subscribed until the next update, so a heart tapped here or in the app shows at once.
            val favorite = if (id != null && id > 0) container.db.favorites().observeIds().map { id in it } else flowOf(null)
            favorite.distinctUntilChanged().collect { fav ->
                KairosWidget.push(
                    this@PlaybackService,
                    song?.title ?: item?.mediaMetadata?.title?.toString(),
                    song?.artist ?: item?.mediaMetadata?.artist?.toString(),
                    cover, playing,
                    positionMs = p.currentPosition,
                    durationMs = p.duration.takeIf { it != C.TIME_UNSET } ?: song?.durationMs ?: 0,
                    shuffle = p.shuffleModeEnabled, repeat = p.repeatMode, favorite = fav,
                )
            }
        }
    }

    private var seekBarJob: Job? = null

    /** Moves the widgets' seek bars along, only while a song plays, the screen is on and a widget exists. */
    private fun moveWidgetSeekBar() {
        seekBarJob?.cancel()
        val p = session?.player ?: return
        if (!p.isPlaying || !KairosWidget.active(this) || !(getSystemService(POWER_SERVICE) as PowerManager).isInteractive) return
        seekBarJob = scope.launch {
            while (true) {
                val duration = p.duration.takeIf { it > 0 }
                if (duration != null) runCatching { KairosWidget.pushProgress(this@PlaybackService, p.currentPosition, duration) }
                // A step is about a pixel or two of the bar; more often would not show.
                delay(((duration ?: 0L) / 250).coerceAtLeast(1_000))
            }
        }
    }

    private val WIDGET_LEAD_MS = 120L
    private var lyricsJob: Job? = null
    private var lyricsFor: Long? = null
    private var lyricsLoaded: Lyrics? = null

    /**
     * The Lyrics widget's line. Sleeps until the next line, or the next word where words are timed, is due and moves it on, only while a song plays,
     * the screen is on and the widget exists: paused or screen off, nothing runs (the screen receiver
     * restarts it). Each move is a text-only partial update.
     */
    private fun updateLyricsWidget() {
        lyricsJob?.cancel()
        if (!KairosWidget.lyricsActive(this)) return
        val p = session?.player ?: return
        val id = p.currentMediaItem?.mediaId?.toLongOrNull()
        if (id != lyricsFor) KairosWidget.pushLyrics(this, null, null)
        if (id == null || !(getSystemService(POWER_SERVICE) as PowerManager).isInteractive) return
        lyricsJob = scope.launch {
            if (id != lyricsFor) {
                val song = container.db.songs().observe(id).first()
                lyricsLoaded = song?.let { runCatching { container.lyrics.load(it, container.settings.settings.value) }.getOrNull() }
                lyricsFor = id
            }
            val l = lyricsLoaded
            if (l == null || l.isEmpty) return@launch KairosWidget.pushLyrics(this@PlaybackService, "No lyrics for this song", null)
            if (!l.synced) return@launch KairosWidget.pushLyrics(this@PlaybackService, l.lines.firstOrNull { it.text.isNotBlank() }?.text, "Lyrics aren't timed for this song")
            // Follows the timing offset: nudging the lyrics earlier or later moves the widget at once
            // (it used to be read once, so the widget stayed off until the next song or play/pause).
            container.lyrics.observeOffset(id).distinctUntilChanged().collectLatest { offset ->
                while (true) {
                    // A little early: the home screen takes a moment to draw it.
                    fun at() = p.currentPosition - offset + WIDGET_LEAD_MS
                    val pos = at()
                    val i = l.indexAt(pos)
                    val shown = l.shownAt(pos) // the last words stay up; [i] keeps the time to the next change
                    val line = l.lines.getOrNull(shown)
                    val nextAt = l.lines.getOrNull(i + 1)?.timeMs
                    val words = if (line?.hasWords() == true) com.skarif.kairos.lyrics.KineticType.words(line, nextAt ?: (line.timeMs + 10_000)) else emptyList()
                    KairosWidget.moveLyrics(this@PlaybackService, line?.text?.ifBlank { null }, l.lines.getOrNull(shown + 1)?.text) {
                        if (words.isEmpty()) Int.MAX_VALUE else { val now = at(); words.lastOrNull { it.startMs <= now }?.let { it.char + it.text.length } ?: 0 }
                    }
                    if (!p.isPlaying) return@collectLatest
                    // Asked again: a line takes a third of a second to glide in.
                    val now = at()
                    val due = listOfNotNull(words.firstOrNull { it.startMs > now }?.startMs, nextAt).minOrNull() ?: return@collectLatest
                    delay(((due - now) / p.playbackParameters.speed).toLong().coerceAtLeast(50))
                }
            }
        }
    }

    // Screen on: the Lyrics widget catches up; screen off: it stops.
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { updateLyricsWidget(); moveWidgetSeekBar() }
    }

    private val playerListener = object : Player.Listener {
        // An online song that fails to load (removed video, YouTube change, no network) is skipped
        // rather than stopping playback, up to 3 in a row. First it gets one more try with a fresh
        // stream address: addresses stop working when the phone changes network (Wi-Fi to mobile
        // data) and were kept for hours, so the same dead one was used again and the song was skipped.
        override fun onPlayerError(error: PlaybackException) {
            val p = session?.player ?: return
            val item = p.currentMediaItem
            val online = (item?.mediaId?.toLongOrNull() ?: 0L) < 0
            if (online) item?.localConfiguration?.uri?.let { Flavor.online.forgetStream(it) }
            // A video that fails is the screen's to handle: it goes back to the song's sound, not on to the next song.
            if (item?.requestMetadata?.mediaUri?.scheme == VIDEO_SCHEME) return
            val permanent = generateSequence<Throwable>(error) { it.cause }.any { t ->
                val m = t.message.orEmpty()
                "Age-restricted" in m || "Not available in your region" in m || "video is private" in m ||
                    "Paid content" in m || "Unavailable on YouTube" in m || "No playable audio" in m ||
                    "Offline mode is on" in m
            }
            if (online && !permanent && retriedItem != item?.mediaId) {
                retriedItem = item?.mediaId
                p.prepare()
                if (p.playWhenReady) p.play()
                return
            }
            if (online && onlineSkips < 3 && p.hasNextMediaItem()) {
                onlineSkips++
                p.seekToNextMediaItem()
                p.prepare() // no play(): the player keeps "playing" or "paused" as it was
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            when (reason) {
                // Headphones or Bluetooth went away: remember it, so reconnecting can pick the music back up.
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> route.onRouteLost(System.currentTimeMillis())
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> {
                    if (ownChangeTo == playWhenReady && SystemClock.uptimeMillis() < ownChangeUntil) { ownChangeTo = null; return }
                    // The user (or the notification, or a car) took over: nothing of ours is waiting to resume.
                    muteState.release()
                    route.onTakenOver()
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // The screen swapped this song's stream (sound <-> video): same song, same listen. Without
            // this it was counted as a new play each time, splitting one listen into several.
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                mediaItem != null && mediaItem.mediaId == currentSongId.toString()
            ) return
            // Soft fade: only a song that follows on by itself fades in, and not inside one album.
            val album = mediaItem?.mediaMetadata?.albumTitle?.toString()
            fadeInThisSong = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && fadeMs() > 0 &&
                session?.player?.repeatMode != Player.REPEAT_MODE_ONE && !SongFade.sameAlbum(lastAlbum, album)
            lastAlbum = album
            OutputGain.transition.value = if (fadeInThisSong) 0f else 1f
            updateWidget()
            recordListening()
            currentSongId = mediaItem?.mediaId?.toLongOrNull()
            // A station or podcast episode (played from its https address) isn't a song listen: kept out of the play log.
            currentIsStream = mediaItem?.localConfiguration?.uri?.scheme == "https"
            // Songs that are no longer current or next may pick their quality afresh when they play
            // again (the connection may have got better, or worse, since).
            session?.player?.let { p ->
                val keep = listOfNotNull(p.currentMediaItem, p.nextMediaItemIndex.takeIf { it >= 0 }?.let { p.getMediaItemAt(it) })
                    .mapNotNull { it.localConfiguration?.uri?.schemeSpecificPart }.toSet()
                Flavor.online.releaseStreamPins(keep)
            }
            songStartedAt = System.currentTimeMillis()
            listenedMs = 0
            songLengthMs = 0
            savedMs = 0
            noteLength()
            scrobbled = false
            nowPlayingSent = false
            playingSince = if (session?.player?.isPlaying == true) System.currentTimeMillis() else 0
            applyReplayGain(container.settings.settings.value)
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) = noteLength()

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) updateWidget() // the widget's time line jumps with it
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = updateWidget()

        override fun onRepeatModeChanged(repeatMode: Int) = updateWidget()

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            container.ambient.songPlaying.value = isPlaying
            if (isPlaying) container.zen.close(music = false) // you started music, from a headset for example
            updateWidget()
            syncFade()
            val now = System.currentTimeMillis()
            if (isPlaying) {
                onlineSkips = 0 // something is playing again
                retriedItem = null
                playingSince = now
                tickJob?.cancel()
                tickJob = scope.launch { while (true) { delay(15_000); saveListening(tick = true) } }
            } else {
                tickJob?.cancel()
                if (playingSince > 0) {
                    listenedMs += now - playingSince
                    playingSince = 0
                }
                saveListening()
            }
        }
    }

    private val analytics = object : AnalyticsListener {
        override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
            effects.attach(audioSessionId, container.settings.settings.value)
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            bitPerfectLabel = null
            if (container.settings.settings.value.outputMode == OutputMode.BIT_PERFECT && format.sampleRate > 0) {
                bitPerfectLabel = BitPerfect.apply(this@PlaybackService, format.sampleRate)
            }
        }

        // --- video diagnostics (tag KairosVideo): which stage of video mode fails shows up here ---
        override fun onTracksChanged(eventTime: AnalyticsListener.EventTime, tracks: Tracks) {
            val v = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
            val a = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            Log.i("KairosVideo", "tracks: video=${v.size} " + v.joinToString { g -> (0 until g.length).joinToString("/") { i -> "${g.getTrackFormat(i).sampleMimeType} ${g.getTrackFormat(i).width}x${g.getTrackFormat(i).height} supported=${g.isTrackSupported(i)} selected=${g.isTrackSelected(i)}" } } + " | audio=${a.size}")
        }
        override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            Log.i("KairosVideo", "video decoder: $decoderName")
        }
        override fun onVideoInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format, decoderReuseEvaluation: DecoderReuseEvaluation?) {
            Log.i("KairosVideo", "video format: ${format.sampleMimeType} ${format.width}x${format.height} ${format.codecs}")
        }
        // Throttling vs decoding: a low or falling kbps with "state=2" (buffering) lines means the network
        // side; healthy kbps with "dropped N frames" lines means the device (decode or drawing) side.
        override fun onBandwidthEstimate(eventTime: AnalyticsListener.EventTime, totalLoadTimeMs: Int, totalBytesLoaded: Long, bitrateEstimate: Long) {
            val p = session?.player
            val bufMs = if (p != null) p.bufferedPosition - p.currentPosition else -1L
            Log.i("KairosVideo", "net: ${bitrateEstimate / 1000} kbps (${totalBytesLoaded / 1024} KB in $totalLoadTimeMs ms) buffered ahead=$bufMs ms")
        }
        override fun onVideoCodecError(eventTime: AnalyticsListener.EventTime, videoCodecError: Exception) {
            Log.w("KairosVideo", "video codec error", videoCodecError)
        }
        override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
            Log.i("KairosVideo", "first frame rendered to $output")
        }
        override fun onSurfaceSizeChanged(eventTime: AnalyticsListener.EventTime, width: Int, height: Int) {
            Log.i("KairosVideo", "surface size: ${width}x$height")
        }
        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            Log.i("KairosVideo", "dropped $droppedFrames frames in ${elapsedMs}ms")
        }
        override fun onLoadError(eventTime: AnalyticsListener.EventTime, loadEventInfo: LoadEventInfo, mediaLoadData: MediaLoadData, error: IOException, wasCanceled: Boolean) {
            if (mediaLoadData.trackType == C.TRACK_TYPE_VIDEO || mediaLoadData.trackType == C.TRACK_TYPE_DEFAULT || mediaLoadData.trackType == C.TRACK_TYPE_UNKNOWN)
                Log.w("KairosVideo", "load error type=${mediaLoadData.trackType} canceled=$wasCanceled uri=${loadEventInfo.uri}", error)
        }
        override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
            if (session?.player?.currentMediaItem?.requestMetadata?.mediaUri?.scheme == VIDEO_SCHEME)
                Log.i("KairosVideo", "state=$state")
        }

        override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
            val label = bitPerfectLabel?.let { "$it, bit-perfect" }
                ?: "${BitPerfect.bits(audioTrackConfig.encoding)}-bit / ${BitPerfect.khz(audioTrackConfig.sampleRate)} kHz"
            session?.setSessionExtras(Bundle().apply {
                putString(EXTRA_OUTPUT, label)
                putBoolean(EXTRA_USB, BitPerfect.usbConnected(this@PlaybackService))
                putBoolean(EXTRA_NEEDS_RESTART, needsRestart())
            })
        }
    }

    /** The streaming tier for the next online song: data saver on mobile data if the user wants it. */
    private fun streamQuality(): StreamQuality {
        val s = container.settings.settings.value
        val metered = getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true
        return com.skarif.kairos.data.StreamTier.pick(s, metered, Flavor.online.measuredBitrate())
    }

    /** Float output is chosen when the player is built; changing the mode needs a new player. */
    private fun needsRestart(): Boolean =
        (container.settings.settings.value.outputMode != OutputMode.STANDARD) != builtWithFloat

    private fun applyReplayGain(s: Settings) {
        val player = session?.player ?: return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull()
        // Negative ids are online songs: no file tags to read.
        if (s.replayGain == ReplayGainMode.OFF || s.outputMode == OutputMode.BIT_PERFECT || id == null || id < 0) {
            OutputGain.replay.value = 1f
            return
        }
        scope.launch {
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            val tags = withContext(Dispatchers.IO) { LyricsRepository.readTags(this@PlaybackService, uri) }
            val gain = when (s.replayGain) {
                ReplayGainMode.TRACK -> tags?.trackGainDb ?: tags?.albumGainDb
                else -> tags?.albumGainDb ?: tags?.trackGainDb
            }
            // Volume can only go down, so positive gains are capped at 0 dB.
            if (player.currentMediaItem?.mediaId?.toLongOrNull() == id) {
                OutputGain.replay.value = gain?.let { 10.0.pow(it.coerceAtMost(0f) / 20.0).toFloat() } ?: 1f
            }
        }
    }

    // ---- Soft fade between songs ----

    private fun fadeMs(): Long {
        val s = container.settings.settings.value
        return if (s.outputMode == OutputMode.BIT_PERFECT) 0L else SongFade.clampSeconds(s.songFadeSeconds) * 1000L
    }

    /** Starts or stops the loop that follows the song's position, depending on the setting and on playing. */
    private fun syncFade() {
        val p = session?.player ?: return
        fadeJob?.cancel()
        fadeMsApplied = fadeMs()
        if (fadeMsApplied <= 0L) { OutputGain.transition.value = 1f; return }
        if (!p.isPlaying) return
        fadeJob = scope.launch {
            while (true) {
                val g = currentFadeGain(p)
                OutputGain.transition.value = g
                // Often while a fade is running, rarely otherwise.
                delay(if (g < 1f) 50 else 250)
            }
        }
    }

    private fun currentFadeGain(p: Player): Float {
        val ms = fadeMs()
        if (ms <= 0L || p.repeatMode == Player.REPEAT_MODE_ONE) return 1f
        val here = p.currentMediaItem?.mediaMetadata?.albumTitle?.toString()
        val next = if (p.hasNextMediaItem()) p.getMediaItemAt(p.nextMediaItemIndex).mediaMetadata.albumTitle?.toString() else null
        // The last song of a queue ends as it is; so does the end of an album.
        val fadeOut = p.hasNextMediaItem() && !SongFade.sameAlbum(here, next)
        val duration = p.duration.takeIf { it != C.TIME_UNSET } ?: -1L
        return SongFade.gain(p.currentPosition, duration, ms, fadeInThisSong, fadeOut)
    }

    // ---- ListenBrainz ----

    /**
     * Called with each save of the listening time. The decision is made here, on the main thread, and the
     * flags set at once, so a slow lookup cannot send one play twice; only the looking up and sending is
     * done in the background. Songs left out of your taste or hidden are never sent.
     */
    private fun maybeScrobble(songId: Long, listenedMs: Long, durationMs: Long, startedAtMs: Long) {
        val s = container.settings.settings.value
        if (!s.scrobbling || (scrobbled && nowPlayingSent)) return
        val key = songId.toString()
        if (key in s.tasteExcluded || key in s.hiddenSongs) return
        val announce = !nowPlayingSent && ScrobbleRule.nowPlayingDue(listenedMs, durationMs)
        val count = !scrobbled && ScrobbleRule.due(listenedMs, durationMs)
        if (!announce && !count) return
        if (announce) nowPlayingSent = true
        if (count) scrobbled = true
        container.scope.launch(Dispatchers.IO) {
            val song = container.db.songs().observe(songId).first() ?: return@launch
            if (song.isStream) return@launch // not music listens
            if (announce) container.scrobbler.nowPlaying(song.artist, song.title, song.album, durationMs)
            if (count) container.scrobbler.scrobble(startedAtMs / 1000, song.artist, song.title, song.album, durationMs)
        }
    }

    // ---- Pause on mute, resume on reconnect ----

    private fun markOwnChange(playWhenReady: Boolean) {
        ownChangeTo = playWhenReady
        ownChangeUntil = SystemClock.uptimeMillis() + 1_000
    }

    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = checkMute()
    }

    private fun checkMute() {
        val p = session?.player ?: return
        val muted = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 || audio.isStreamMute(AudioManager.STREAM_MUSIC)
        val wantsToPlay = p.playWhenReady && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED
        when (muteState.onVolume(muted, container.settings.settings.value.pauseOnMute, wantsToPlay)) {
            PauseOnMute.Action.Pause -> { markOwnChange(false); p.pause() }
            PauseOnMute.Action.Resume -> { markOwnChange(true); if (p.playbackState == Player.STATE_IDLE) p.prepare(); p.play() }
            PauseOnMute.Action.None -> Unit
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = syncEqOutput(container.settings.settings.value)

        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            syncEqOutput(container.settings.settings.value)
            if (addedDevices.none { it.isSink && isPersonalOutput(it.type) }) return
            val p = session?.player ?: return
            val on = container.settings.settings.value.resumeOnReconnect
            if (route.onRouteAdded(System.currentTimeMillis(), on, p.isPlaying) && p.mediaItemCount > 0) {
                markOwnChange(true)
                if (p.playbackState == Player.STATE_IDLE) p.prepare()
                p.play()
            }
        }
    }

    /** Puts the equalizer saved for the output now playing in place, when each output keeps its own. */
    private fun syncEqOutput(st: com.skarif.kairos.data.Settings) {
        if (!st.eqPerOutput) return
        val route = currentEqOutput()
        if (route != st.eqOutput) scope.launch { container.settings.update { com.skarif.kairos.data.switchEqOutput(it, route) } }
    }

    /** Where music goes now, as a key of EQ_OUTPUTS. Android sends it to the newest personal output, so the first one found wins. */
    private fun currentEqOutput(): String {
        val types = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }.toSet()
        val ble = if (Build.VERSION.SDK_INT >= 31) setOf(AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER) else emptySet()
        return when {
            types.any { it == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it in ble } -> "bluetooth"
            types.any { it == AudioDeviceInfo.TYPE_USB_HEADSET || it == AudioDeviceInfo.TYPE_USB_DEVICE } -> "usb"
            types.any { it == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it == AudioDeviceInfo.TYPE_WIRED_HEADSET } -> "wired"
            else -> "speaker"
        }
    }

    /** Headphones, earbuds, a car or any other output you carry or plug in; not the phone's own speaker or an HDMI screen. */
    private fun isPersonalOutput(type: Int): Boolean = type in PERSONAL_OUTPUTS ||
        (Build.VERSION.SDK_INT >= 31 && (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER))

    /**
     * Saves the current song's listening time. Called every 15 s while playing ([tick], which may skip
     * the write), on pause, and when the song changes. If the app is killed, at most two minutes are lost.
     */
    private fun saveListening(tick: Boolean = false) {
        val id = currentSongId?.takeUnless { currentIsStream } ?: return
        val total = listenedMs + if (playingSince > 0) System.currentTimeMillis() - playingSince else 0
        if (total < 2_000) return // a quick skip still says something
        noteLength()
        val duration = songLengthMs.takeIf { it > 0 } ?: Long.MAX_VALUE
        val row = eventRow
        val startedAt = songStartedAt
        maybeScrobble(id, total, songLengthMs, startedAt)
        if (tick && !listenSaveDue(total, savedMs)) return
        savedMs = total
        container.scope.launch(Dispatchers.IO) { saveLock.lock(); try {
            val dao = container.db.playEvents()
            val e = PlayEventEntity(id = row.id, songId = id, startedAt = startedAt, listenedMs = total, completed = total >= duration * 0.9)
            if (row.id == 0L) row.id = dao.insert(e) else dao.update(e)
        } finally { saveLock.unlock() } }
    }

    private fun noteLength() {
        val p = session?.player ?: return
        songLengthMs = listenLength(songLengthMs, currentSongId, p.currentMediaItem?.mediaId?.toLongOrNull(), p.duration)
    }

    /** Final save for the song that is ending; the next song starts a new row. */
    private fun recordListening() {
        saveListening()
        eventRow = EventRow()
        listenedMs = 0
        playingSince = 0
    }

    companion object {
        const val EXTRA_OUTPUT = "output"
        const val EXTRA_USB = "usb"
        const val EXTRA_NEEDS_RESTART = "needs_restart"
        private val PERSONAL_OUTPUTS = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE,
        )
    }
}

/** Row id of a song's play event once saved, so later saves update the same row. */
private class EventRow {
    var id = 0L
}
