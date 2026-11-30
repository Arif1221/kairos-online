package com.skarif.kairos.playback

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlin.math.PI
import kotlin.math.sin

/**
 * Everything that wants to change the loudness does it here instead of writing `player.volume`
 * itself, so the writers never overwrite each other. The service is the only one that touches the
 * player: it multiplies the three gains and applies the result. (The app and the service share a
 * process, so a plain object is enough.)
 *
 * - [replay]: ReplayGain for the current song (set by the service).
 * - [sleep]: the sleep timer's fade-out.
 * - [transition]: the soft fade at the ends of a song (see [SongFade]).
 */
object OutputGain {
    val replay = MutableStateFlow(1f)
    val sleep = MutableStateFlow(1f)
    val transition = MutableStateFlow(1f)

    val product: Flow<Float> = combine(replay, sleep, transition) { a, b, c -> (a * b * c).coerceIn(0f, 1f) }
}

/**
 * The soft fade between songs: the last [fadeMs] of a song fade out and the first [fadeMs] of the
 * next one fade in. This is a dip, not an overlap: Kairos runs one player, so two songs never
 * sound together. The curve is equal-power (a quarter sine / cosine), which sounds even to the
 * ear where a straight line seems to drop late.
 */
object SongFade {
    const val MIN_SECONDS = 1
    const val MAX_SECONDS = 8

    /** A song shorter than this many fades is left alone, so a short clip is not mostly fade. */
    private const val MIN_FADES_PER_SONG = 3

    /**
     * Gain (0..1) at [positionMs] of a song [durationMs] long.
     * [fadeIn] / [fadeOut] say which ends take part: the first song of a queue, an album that
     * plays straight on, and the last song of a queue are better left untouched.
     */
    fun gain(positionMs: Long, durationMs: Long, fadeMs: Long, fadeIn: Boolean, fadeOut: Boolean): Float {
        if (fadeMs <= 0 || durationMs <= 0 || positionMs < 0) return 1f
        if (durationMs < fadeMs * MIN_FADES_PER_SONG) return 1f
        var g = 1f
        if (fadeIn && positionMs < fadeMs) g = minOf(g, quarter(positionMs.toFloat() / fadeMs))
        val left = durationMs - positionMs
        if (fadeOut && left in 0 until fadeMs) g = minOf(g, quarter(left.toFloat() / fadeMs))
        return g
    }

    /** t = 0 is silence, t = 1 is full level; a quarter sine, so the loudness changes evenly. */
    private fun quarter(t: Float): Float = sin(t.coerceIn(0f, 1f) * (PI.toFloat() / 2f))

    /** Fade seconds the setting allows: 0 means off. */
    fun clampSeconds(seconds: Int): Int = if (seconds <= 0) 0 else seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)

    /** Same album on both sides of a seam means it was meant to flow: no fade there. */
    fun sameAlbum(a: String?, b: String?): Boolean =
        !a.isNullOrBlank() && !b.isNullOrBlank() && a.trim().equals(b.trim(), ignoreCase = true)
}
