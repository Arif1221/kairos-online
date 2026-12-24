package com.skarif.kairos.playback

import java.util.concurrent.atomic.AtomicInteger

/**
 * What the music sounds like right now, shared between the player (which writes it from the audio
 * thread) and the screens (which read it every frame). Same process, so a plain object is enough.
 *
 * Nothing is analysed unless a screen has called [acquire]: the Reactive seek bar and the visualizer
 * hold one while they are visible and playing, so the cost is zero otherwise.
 */
object AudioLevels {
    const val BANDS = SpectrumAnalyzer.BANDS
    /** Frame layout: [BANDS] band levels, then bass, then pulse. */
    private const val FRAME = BANDS + 2
    private const val RING = 64
    /** The audio sink is fed a little ahead of what the speaker plays; shifting the picture back lines it up. */
    private const val DELAY_NS = 120_000_000L
    /** No fresh frame for this long means paused, ended or not readable. */
    private const val STALE_NS = 300_000_000L

    private val users = AtomicInteger(0)
    private val frames = Array(RING) { FloatArray(FRAME) }
    private val stamps = LongArray(RING)
    @Volatile private var head = -1

    fun acquire() { users.incrementAndGet() }
    fun release() { if (users.decrementAndGet() < 0) users.set(0) }
    val wanted: Boolean get() = users.get() > 0

    /** Called from the audio thread with a finished analysis frame. */
    fun push(a: SpectrumAnalyzer, nowNs: Long = System.nanoTime()) {
        val i = (head + 1) and (RING - 1)
        val f = frames[i]
        System.arraycopy(a.bands, 0, f, 0, BANDS)
        f[BANDS] = a.bass
        f[BANDS + 1] = a.pulse
        stamps[i] = nowNs
        head = i
    }

    /** Forget everything (a new song or a seek), so old data is not shown. */
    fun clear() { head = -1 }

    private fun pick(nowNs: Long): Int {
        val h = head
        if (h < 0 || nowNs - stamps[h] > STALE_NS) return -1
        val target = nowNs - DELAY_NS
        var i = h
        for (n in 0 until RING) {
            if (stamps[i] <= target) return i
            i = (i - 1) and (RING - 1)
        }
        return h
    }

    /** Copies the current band levels (size >= [BANDS]) into [out]. False when there is no live audio. */
    fun readBands(out: FloatArray, nowNs: Long = System.nanoTime()): Boolean {
        val i = pick(nowNs)
        if (i < 0) return false
        System.arraycopy(frames[i], 0, out, 0, BANDS)
        return true
    }

    /** The beat alone, 0..1: jumps on a hit and falls. 0 when there is no live audio. */
    fun kick(nowNs: Long = System.nanoTime()): Float = pick(nowNs).let { if (it < 0) 0f else frames[it][BANDS + 1].coerceIn(0f, 1f) }

    /** Beat strength 0..1 for the Reactive seek bar, or -1 when there is no live audio (use the steady pulse). */
    fun beat(nowNs: Long = System.nanoTime()): Float {
        val i = pick(nowNs)
        if (i < 0) return -1f
        val f = frames[i]
        return (0.3f * f[BANDS] + 0.9f * f[BANDS + 1]).coerceIn(0f, 1f)
    }
}
