package com.skarif.kairos.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.util.Log
import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.eqGainAt
import com.skarif.kairos.data.eqInputGain

/**
 * 10-band EQ, bass boost, virtualizer and reverb on the player's audio session.
 *
 * Uses DynamicsProcessing (Android 9+) rather than the old Equalizer effect, because Equalizer's
 * band count depends on the phone (often only 5). The design has 10 bands.
 * Everything is bypassed in bit-perfect mode, since any processing would change the bits.
 *
 * Effects are requested at a high priority: at 0, a phone's own sound effects (Xiaomi's, Dolby) could
 * take the session over and the EQ went silent with no sign. If control is lost and comes back, the
 * settings are applied again. Where DynamicsProcessing is missing, the phone's Equalizer is used,
 * its bands set from the 10-band curve.
 */
class AudioEffects {
    private var session = 0
    private var dp: DynamicsProcessing? = null
    private var bass: BassBoost? = null
    private var virt: Virtualizer? = null
    private var eq: Equalizer? = null
    private var reverb: PresetReverb? = null
    private var last: Settings? = null

    fun attach(sessionId: Int, s: Settings) {
        if (sessionId != session || dp == null) {
            release()
            session = sessionId
            if (sessionId <= 0) return
            dp = runCatching {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,          // stereo
                    true, BANDS, // pre-EQ with 10 bands
                    false, 0,   // no multiband compressor
                    false, 0,   // no post-EQ
                    true,       // a limiter, so boosts need less headroom taken off
                ).build()
                DynamicsProcessing(PRIORITY, sessionId, cfg)
            }.onFailure { Log.w(TAG, "DynamicsProcessing unavailable", it) }.getOrNull()
            if (dp == null) eq = runCatching { Equalizer(PRIORITY, sessionId) }.onFailure { Log.w(TAG, "Equalizer unavailable", it) }.getOrNull()
            bass = runCatching { BassBoost(PRIORITY, sessionId) }.getOrNull()
            virt = runCatching { Virtualizer(PRIORITY, sessionId) }.getOrNull()
            reverb = runCatching { PresetReverb(PRIORITY, sessionId) }.onFailure { Log.w(TAG, "Reverb unavailable", it) }.getOrNull()
            reverbAvailable.value = reverb != null
            // Taken over by another app's effect and then handed back: put our settings back.
            val regain = android.media.audiofx.AudioEffect.OnControlStatusChangeListener { _, has -> if (has) last?.let { apply(it) } }
            listOf(dp, eq, bass, virt, reverb).forEach { fx -> runCatching { fx?.setControlStatusListener(regain) } }
        }
        apply(s)
    }

    fun apply(s: Settings) {
        last = s
        val bypass = s.outputMode == OutputMode.BIT_PERFECT
        dp?.let { d ->
            val on = s.eqEnabled && !bypass
            runCatching {
                for (i in 0 until BANDS) {
                    d.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, CUTOFFS[i], if (on) s.eqGains[i] else 0f))
                }
                // Lower the input by the biggest boost so boosted bands do not clip, then add the listener's preamp.
                d.setInputGainAllChannelsTo(eqInputGain(s.eqGains, s.eqPreamp, on))
                // Catches the peaks the smaller headroom lets through: no clipping, no lost loudness.
                d.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, on, 0, 1f, 60f, 10f, -1f, 0f))
                d.enabled = on
            }.onFailure { Log.w(TAG, "EQ apply failed", it) }
        }
        eq?.let { e ->
            val on = s.eqEnabled && !bypass
            runCatching {
                val (lo, hi) = e.bandLevelRange.let { it[0] to it[1] }
                for (b in 0 until e.numberOfBands) {
                    val hz = e.getCenterFreq(b.toShort()) / 1000f
                    val mb = (eqGainAt(s.eqGains, hz) * 100).toInt().coerceIn(lo.toInt(), hi.toInt())
                    e.setBandLevel(b.toShort(), (if (on) mb else 0).toShort())
                }
                e.enabled = on
            }.onFailure { Log.w(TAG, "Equalizer apply failed", it) }
        }
        bass?.let { b -> runCatching { b.setStrength((s.bassBoost * 100).toShort()); b.enabled = !bypass && s.bassBoost > 0 } }
        virt?.let { v -> runCatching { v.setStrength((s.virtualizer * 100).toShort()); v.enabled = !bypass && s.virtualizer > 0 } }
        // REVERBS is in the order of PresetReverb's own presets (0 = none).
        reverb?.let { r -> runCatching { r.preset = s.reverb.toShort(); r.enabled = !bypass && s.reverb > 0 }.onFailure { Log.w(TAG, "Reverb apply failed", it) } }
    }

    fun release() {
        runCatching { dp?.release() }
        runCatching { bass?.release() }
        runCatching { virt?.release() }
        runCatching { eq?.release() }
        runCatching { reverb?.release() }
        dp = null; bass = null; virt = null; eq = null; reverb = null; session = 0
    }

    companion object {
        private const val TAG = "AudioEffects"
        const val BANDS = 10
        /** False once a phone has refused the reverb effect, so the equalizer can say so. */
        val reverbAvailable = kotlinx.coroutines.flow.MutableStateFlow(true)
        /** Above an ordinary app's 0, so a phone's own effects don't silently take the session. */
        private const val PRIORITY = 1000
        /** Upper edge of each band, halfway (geometrically) between the design's centres 31 Hz ... 16 kHz. */
        val CUTOFFS = floatArrayOf(44f, 88f, 177f, 354f, 707f, 1414f, 2828f, 5657f, 11314f, 20000f)
    }
}
