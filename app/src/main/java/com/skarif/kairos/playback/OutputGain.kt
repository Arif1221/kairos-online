package com.skarif.kairos.playback

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Everything that wants to change the loudness does it here instead of writing `player.volume`
 * itself, so the writers never overwrite each other. The service is the only one that touches the
 * player: it multiplies the two gains and applies the result. (The app and the service share a
 * process, so a plain object is enough.)
 *
 * - [replay]: ReplayGain for the current song (set by the service).
 * - [sleep]: the sleep timer's fade-out.
 */
object OutputGain {
    val replay = MutableStateFlow(1f)
    val sleep = MutableStateFlow(1f)

    val product: Flow<Float> = combine(replay, sleep) { a, b -> (a * b).coerceIn(0f, 1f) }
}

/** When songs overlap and for how long; [CrossfadeSink] does it. */
object SongFade {
    const val MIN_SECONDS = 1
    const val MAX_SECONDS = 12

    /** A song overlaps with at most this part of itself, so a short clip is not mostly fade. */
    private const val SHARE = 3

    /** How long the next song sounds over the end of this one: an album that plays straight on is left alone. Unknown lengths are 0 or less. */
    fun seam(fadeMs: Long, hereMs: Long, nextMs: Long, oneAlbum: Boolean): Long = when {
        fadeMs <= 0 || oneAlbum || hereMs <= 0 -> 0L
        nextMs > 0 -> minOf(fadeMs, hereMs / SHARE, nextMs / SHARE)
        else -> minOf(fadeMs, hereMs / SHARE)
    }

    /** Fade seconds the setting allows: 0 means off. */
    fun clampSeconds(seconds: Int): Int = if (seconds <= 0) 0 else seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)

    /** Same album on both sides of a seam means it was meant to flow: no fade there. */
    fun sameAlbum(a: String?, b: String?): Boolean =
        !a.isNullOrBlank() && !b.isNullOrBlank() && a.trim().equals(b.trim(), ignoreCase = true)
}
