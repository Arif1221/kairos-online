package com.skarif.kairos.playback

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SleepState(
    val active: Boolean = false,
    /** Wall-clock time music stops (for display only), or 0 when the timer counts songs. */
    val endsAt: Long = 0,
    /** Songs still to finish before the music stops; 0 = the timer counts minutes, 1 = "end of song". */
    val songsLeft: Int = 0,
    val fade: Boolean = true,
) {
    val bySongs: Boolean get() = songsLeft > 0
    val endOfSong: Boolean get() = songsLeft == 1
}

/** Lives in the app scope, so it keeps running when the screen is closed. */
class SleepTimer(private val player: PlayerConnection, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(SleepState())
    val state: StateFlow<SleepState> = _state.asStateFlow()
    private var job: Job? = null
    private var endListener: (() -> Unit)? = null

    /** Deadline on a clock that keeps counting while the phone sleeps (delay() does not). */
    private var endElapsed = 0L

    fun start(minutes: Int, fade: Boolean) {
        cancel()
        val now = SystemClock.elapsedRealtime()
        endElapsed = now + minutes * 60_000L
        _state.value = SleepState(active = true, endsAt = System.currentTimeMillis() + minutes * 60_000L, fade = fade)
        job = scope.launch(Dispatchers.Main) { runTimed() }
    }

    /** Adds time to a running minutes timer. Does nothing for a song timer. */
    fun extend(minutes: Int) {
        val s = _state.value
        if (!s.active || s.bySongs) return
        endElapsed += minutes * 60_000L
        job?.cancel()
        OutputGain.sleep.value = 1f // extending during the fade brings the volume back
        _state.value = s.copy(endsAt = s.endsAt + minutes * 60_000L)
        job = scope.launch(Dispatchers.Main) { runTimed() }
    }

    /** Stops after [songs] songs have finished; 1 is "end of song". Skipping a song does not count it. */
    fun startSongs(songs: Int, fade: Boolean) {
        cancel()
        _state.value = SleepState(active = true, songsLeft = songs.coerceAtLeast(1), fade = fade)
        // A song that ends by itself (or repeats) counts down; on the last one, stop instead.
        val l = { onSongFinished() }
        endListener = l
        player.onAutoTransition(l)
        job = scope.launch(Dispatchers.Main) { watchLastSong() }
    }

    fun cancel() {
        job?.cancel()
        job = null
        endListener?.let { player.removeAutoTransition(it) }
        endListener = null
        OutputGain.sleep.value = 1f
        _state.value = SleepState()
    }

    private suspend fun runTimed() {
        val fadeMs = if (_state.value.fade) TIMED_FADE_MS else 0L
        while (true) {
            val left = endElapsed - SystemClock.elapsedRealtime()
            if (left <= fadeMs) break
            // Short sleeps, then re-check against the real clock: a long delay() stops counting in deep sleep.
            delay(minOf(left - fadeMs, 15_000L))
        }
        // Expired while nothing was playing (phone slept, music paused): don't pause a song the user started on purpose.
        if (!player.livePlaying() && SystemClock.elapsedRealtime() - endElapsed > 60_000L) {
            cancel()
            return
        }
        if (fadeMs > 0) {
            while (true) {
                val left = endElapsed - SystemClock.elapsedRealtime()
                if (left <= 0) break
                OutputGain.sleep.value = cube(left / fadeMs.toFloat())
                delay(100)
            }
        }
        finish()
    }

    private fun onSongFinished() {
        val s = _state.value
        if (!s.active || !s.bySongs) return
        if (s.songsLeft <= 1) finish() else _state.value = s.copy(songsLeft = s.songsLeft - 1)
    }

    /**
     * Watches the song that is playing once it is the last one, and pauses just before it ends:
     * the auto-transition fires only after the next song has started, and not at all for
     * repeat-one or the end of the queue.
     */
    private suspend fun watchLastSong() {
        while (_state.value.active) { // cancel() stops this through delay()
            val s = _state.value
            val dur = player.liveDurationMs()
            if (s.songsLeft == 1 && dur > 0) {
                val speed = player.liveSpeed().coerceAtLeast(0.25f)
                val leftMs = ((dur - player.livePositionMs()) / speed).toLong() // wall-clock time left
                if (player.liveEnded() || leftMs <= STOP_MARGIN_MS) { finish(); return }
                val fadeMs = minOf(SONG_FADE_MS, dur / 4)
                OutputGain.sleep.value = if (s.fade && leftMs < fadeMs) cube(leftMs / fadeMs.toFloat()) else 1f
            }
            delay(if (player.livePlaying()) 50 else 250)
        }
    }

    /**
     * Fades like drifting off: loudness falls evenly to the ear, which means the volume level
     * follows a cube curve (a straight line sounds like nothing happens, then a sudden drop).
     */
    private fun cube(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * t }

    private fun finish() {
        player.pause()
        endListener?.let { player.removeAutoTransition(it) }
        endListener = null
        job = null
        _state.value = SleepState()
        // pause() reaches the service a moment later; bringing the volume back right away would
        // blip at full level just before the music stops.
        scope.launch(Dispatchers.Main) {
            var waited = 0
            while (player.livePlaying() && waited < 20) { delay(50); waited++ }
            if (!_state.value.active) OutputGain.sleep.value = 1f
        }
    }

    private companion object {
        const val TIMED_FADE_MS = 60_000L
        const val SONG_FADE_MS = 6_000L
        const val STOP_MARGIN_MS = 120L
    }
}
