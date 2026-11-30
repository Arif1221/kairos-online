package com.skarif.kairos.playback

/**
 * Pause when the phone's music volume goes to zero, play again when it comes back.
 * Pure logic so it can be tested; the service feeds it volume changes.
 *
 * The one rule that matters: it only resumes what *it* paused. If the user paused, or music was
 * not playing when the volume dropped, raising the volume never starts anything.
 */
class PauseOnMute {
    private var wasMuted: Boolean? = null
    private var heldByUs = false

    sealed interface Action { object None : Action; object Pause : Action; object Resume : Action }

    /** Forget what was seen (the setting was toggled, or the service restarted). */
    fun reset() { wasMuted = null; heldByUs = false }

    /** Somebody else (the user, a call, another app) changed playback: whatever we held is no longer ours. */
    fun release() { heldByUs = false }

    fun onVolume(muted: Boolean, enabled: Boolean, playing: Boolean): Action {
        val before = wasMuted
        wasMuted = muted
        if (!enabled) { heldByUs = false; return Action.None }
        // First reading only sets the baseline: starting the app at volume 0 must not pause or resume anything.
        if (before == null || before == muted) return Action.None
        return when {
            muted && playing -> { heldByUs = true; Action.Pause }
            !muted && heldByUs && !playing -> { heldByUs = false; Action.Resume }
            else -> Action.None
        }
    }
}

/**
 * Start playing again when headphones or a car stereo reconnect, but only if they are what
 * stopped the music a moment ago. A song the user paused, or one paused hours ago, stays paused:
 * connecting the car in the morning must not blast yesterday's queue.
 */
class RouteResume(private val windowMs: Long = WINDOW_MS) {
    private var lostAt = 0L

    /** The audio output went away and playback paused because of it (unplugged, Bluetooth off). */
    fun onRouteLost(now: Long) { lostAt = now }

    /** The user, or anything else, took over playback: nothing is waiting to resume. */
    fun onTakenOver() { lostAt = 0L }

    /** A new output appeared. True when it is time to resume; asks once, so a flapping link does not restart music twice. */
    fun onRouteAdded(now: Long, enabled: Boolean, playing: Boolean): Boolean {
        val ok = enabled && !playing && lostAt > 0 && now - lostAt in 0..windowMs
        if (ok) lostAt = 0L
        return ok
    }

    companion object { const val WINDOW_MS = 30 * 60_000L }
}
