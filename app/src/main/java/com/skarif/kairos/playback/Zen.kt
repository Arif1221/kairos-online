package com.skarif.kairos.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.skarif.kairos.MainActivity
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** What the sound player needs to know of Zen. [fade] is 1 until the timer's last seconds. */
data class ZenSound(val on: Boolean, val going: Boolean, val fade: Float)

/**
 * Zen mode: only sounds and a picture. Times are on the clock that also counts while the phone sleeps.
 * The timer runs while the sounds do: pausing keeps the time that was left.
 */
data class ZenState(
    val on: Boolean = false,
    val going: Boolean = false,
    /** What the timer was set to, for the buttons; 0 is no timer. */
    val minutes: Int = 0,
    /** When it ends, while going. */
    val endsAt: Long = 0,
    /** What is left of it, while paused. */
    val left: Long = 0,
) {
    fun leftAt(now: Long): Long = when { minutes == 0 -> 0; going -> (endsAt - now).coerceAtLeast(0); else -> left }

    fun timer(min: Int, now: Long): ZenState = copy(minutes = min, endsAt = now + min * 60_000L, left = min * 60_000L)

    fun pause(now: Long): ZenState = if (!going) this else copy(going = false, left = leftAt(now))

    fun play(now: Long): ZenState = if (going) this else copy(going = true, endsAt = now + left)

    /** Minutes to show, rounded up so that a timer just set to 15 says 15. */
    fun minutesLeft(now: Long): Int = ((leftAt(now) + 59_999) / 60_000).toInt()
}

/** Runs Zen: pauses the music and gives it back, holds the phone's audio, and ends on its timer. All on the main thread. */
class Zen(private val app: Context, private val scope: CoroutineScope, private val player: PlayerConnection) {
    private val _state = MutableStateFlow(ZenState())
    val state: StateFlow<ZenState> = _state.asStateFlow()
    private val fade = MutableStateFlow(1f)
    val sound: Flow<ZenSound> = combine(_state, fade) { s, f -> ZenSound(s.on, s.going, f) }

    private var hadMusic = false
    /** Paused by a call or another app for a moment: goes on by itself afterwards. */
    private var interrupted = false
    private var timer: Job? = null
    private val audio = app.getSystemService(AudioManager::class.java)
    private val now get() = SystemClock.elapsedRealtime()

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> pause()
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (_state.value.going) { pause(); interrupted = true }
                AudioManager.AUDIOFOCUS_GAIN -> if (interrupted) play()
            }
        }.build()

    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = pause()
    }

    fun open() {
        if (_state.value.on) return
        hadMusic = player.livePlayWhenReady()
        player.pause()
        _state.value = ZenState(on = true)
        play()
        ContextCompat.registerReceiver(app, unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        // Without the service (Android can refuse it) Zen still plays while the app is open.
        runCatching { ContextCompat.startForegroundService(app, Intent(app, ZenService::class.java)) }
    }

    /** [music]: play on with the song that Zen paused. */
    fun close(music: Boolean = true) {
        if (!_state.value.on) return
        timer?.cancel()
        _state.value = ZenState()
        fade.value = 1f
        interrupted = false
        audio.abandonAudioFocusRequest(focus)
        runCatching { app.unregisterReceiver(unplugged) }
        if (music && hadMusic) player.resume()
        hadMusic = false
    }

    fun toggle() { if (_state.value.going) pause() else play() }

    fun play() {
        if (!_state.value.on || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        interrupted = false
        _state.value = _state.value.play(now)
        watch()
    }

    private fun pause() {
        interrupted = false
        timer?.cancel()
        _state.value = _state.value.pause(now)
    }

    fun setTimer(minutes: Int) {
        _state.value = _state.value.timer(minutes, now)
        watch()
    }

    private fun watch() {
        timer?.cancel()
        fade.value = 1f
        val s = _state.value
        if (!s.going || s.minutes == 0) return
        timer = scope.launch(Dispatchers.Main) {
            while (true) {
                val left = s.leftAt(now)
                if (left <= 0) break
                fade.value = (left / FADE_MS.toFloat()).coerceAtMost(1f).let { it * it }
                // Short sleeps: a long delay() stops counting while the phone sleeps.
                delay(if (left > FADE_MS) (left - FADE_MS).coerceIn(100, 15_000) else 100)
            }
            hadMusic = false // you may be asleep: closing Zen shouldn't start the music
            _state.value = _state.value.copy(going = false, minutes = 0, left = 0)
            audio.abandonAudioFocusRequest(focus)
        }
    }

    private companion object { const val FADE_MS = 20_000L }
}

/** Keeps Zen alive with the phone locked, and shows it in the notifications. */
class ZenService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as PlayerApp).container
    private val awake by lazy { getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kairos:zen").apply { setReferenceCounted(false) } }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // First of all: Android stops an app that is late with this.
        show()
        when (intent?.action) {
            PLAY -> container.zen.run { if (state.value.on) toggle() else open() }
            TOGGLE -> container.zen.toggle()
            CLOSE -> container.zen.close()
        }
        // Not before: the widget's play starts this service while Zen is still off, and off ends it.
        if (following == null) following = follow()
        return START_NOT_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(CHANNEL, "Zen", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        show()
    }

    private var following: Job? = null
    private fun follow() = scope.launch {
        combine(container.zen.state, container.settings.settings) { z, s -> z to zenName(s.zenMood, s.zenMix) }.collect { (z, _) ->
            if (!z.on) { stopSelf(); return@collect }
            @Suppress("WakelockTimeout") // the timer or the listener ends it
            if (z.going) awake.acquire() else awake.release()
            show()
            if (z.going && z.minutes > 0) minutes() else ticking?.cancel()
        }
    }

    private var ticking: Job? = null
    /** Keeps "24 min left" right. */
    private fun minutes() {
        ticking?.cancel()
        ticking = scope.launch { while (true) { delay(30_000); show() } }
    }

    private fun show() {
        val z = container.zen.state.value
        val s = container.settings.settings.value
        val left = z.minutesLeft(SystemClock.elapsedRealtime())
        fun act(action: String) = PendingIntent.getService(this, action.hashCode(), Intent(this, ZenService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)
        val note = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(zenName(s.zenMood, s.zenMix))
            .setContentText(listOfNotNull("Zen", if (z.going) null else "Paused", if (left > 0) "$left min left" else null).joinToString(" · "))
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(if (z.going) R.drawable.widget_pause else R.drawable.widget_play, if (z.going) "Pause" else "Play", act(TOGGLE))
            .addAction(0, "Close", act(CLOSE))
            .setOngoing(true).setSilent(true).setShowWhen(false).setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        runCatching { ServiceCompat.startForeground(this, NOTE, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) }
    }

    /** Swiped away from the recent apps: sounds that play go on, as music does; a paused Zen ends. */
    override fun onTaskRemoved(rootIntent: Intent?) { if (!container.zen.state.value.going) container.zen.close(music = false) }

    override fun onDestroy() {
        scope.cancel()
        if (awake.isHeld) awake.release()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "zen"
        private const val NOTE = 47
        /** From the widget: starts Zen, or pauses and goes on with it. */
        const val PLAY = "com.skarif.kairos.zen.PLAY"
        /** For [MainActivity]: open the app in Zen. */
        const val OPEN = "com.skarif.kairos.zen.OPEN"
        private const val TOGGLE = "com.skarif.kairos.zen.TOGGLE"
        private const val CLOSE = "com.skarif.kairos.zen.CLOSE"
    }
}

/** The mood, or that it is a mix of your own. */
fun zenName(mood: String, mix: Mix): String = if (MOODS[mood]?.mix == mix) mood else "Your mix"
