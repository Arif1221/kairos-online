package com.skarif.kairos.playback

import androidx.annotation.OptIn
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection

/**
 * Live radio arrives only about as fast as it plays, so resuming a station after a stall with the usual
 * few seconds of cushion stalls again moments later: the stutter. After a stall, a station or podcast
 * episode (played from its https address) waits for [streamRebufferUs] of audio, and an online song for
 * [onlineRebufferUs]. Local files and the first start are unchanged, so everything still starts quickly.
 */
@OptIn(UnstableApi::class)
internal class StreamLoadControl(
    private val base: LoadControl,
    private val streamRebufferUs: Long = 10_000_000,
    private val onlineRebufferUs: Long = 6_000_000,
) : LoadControl {
    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
        if (!base.shouldStartPlayback(parameters)) return false
        if (!parameters.rebuffering) return true
        // Online songs fill faster than they play, so a smaller cushion is enough to stop the stop-start.
        val need = when (source(parameters.timeline, parameters.mediaPeriodId)) {
            Source.STREAM -> streamRebufferUs
            Source.ONLINE -> onlineRebufferUs
            Source.LOCAL -> return true
        }
        return parameters.bufferedDurationUs >= (need * parameters.playbackSpeed).toLong()
    }

    // Everything else is the base control's: listed one by one, since Kotlin's `by` skips Java default methods.
    override fun onPrepared(playerId: PlayerId) = base.onPrepared(playerId)
    override fun onTracksSelected(parameters: LoadControl.Parameters, trackGroups: TrackGroupArray, trackSelections: Array<out ExoTrackSelection?>) =
        base.onTracksSelected(parameters, trackGroups, trackSelections)
    override fun onStopped(playerId: PlayerId) = base.onStopped(playerId)
    override fun onReleased(playerId: PlayerId) = base.onReleased(playerId)
    override fun getAllocator(playerId: PlayerId) = base.getAllocator(playerId)
    override fun getBackBufferDurationUs(playerId: PlayerId) = base.getBackBufferDurationUs(playerId)
    override fun retainBackBufferFromKeyframe(playerId: PlayerId) = base.retainBackBufferFromKeyframe(playerId)
    override fun shouldContinueLoading(parameters: LoadControl.Parameters) = base.shouldContinueLoading(parameters)
    override fun shouldContinuePreloading(playerId: PlayerId, timeline: Timeline, mediaPeriodId: MediaSource.MediaPeriodId, bufferedDurationUs: Long) =
        base.shouldContinuePreloading(playerId, timeline, mediaPeriodId, bufferedDurationUs)

    companion object {
        enum class Source { STREAM, ONLINE, LOCAL }

        /** A station or episode plays straight from its https address; online songs and videos use the app's own schemes. */
        fun source(timeline: Timeline, id: MediaSource.MediaPeriodId): Source = runCatching {
            if (timeline.isEmpty) return Source.LOCAL
            val window = timeline.getPeriodByUid(id.periodUid, Timeline.Period()).windowIndex
            when (timeline.getWindow(window, Timeline.Window()).mediaItem.localConfiguration?.uri?.scheme) {
                "https" -> Source.STREAM
                null, "content", "file", "android.resource" -> Source.LOCAL
                else -> Source.ONLINE
            }
        }.getOrDefault(Source.LOCAL)
    }
}
