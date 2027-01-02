package com.skarif.kairos.playback

import com.skarif.kairos.data.OutputMode
import com.skarif.kairos.data.Settings

/**
 * Hands the sound settings to Kairos's own engine ([KairosDsp]). Everything runs inside the app, so no
 * phone effect (Xiaomi's, Dolby) can take it over. Bypassed in bit-perfect mode, since any processing
 * would change the bits.
 */
class AudioEffects {
    fun attach(@Suppress("UNUSED_PARAMETER") sessionId: Int, s: Settings) = apply(s)

    fun apply(s: Settings) {
        KairosDsp.params = DspParams(
            eqOn = s.eqEnabled, gains = s.eqGains, preamp = s.eqPreamp, bass = s.eqBass, treble = s.eqTreble,
            reverb = s.reverb, reverbAmount = s.reverbAmount,
            enhance = s.bassBoost, loudness = s.loudness, crossfeed = s.crossfeed, width = s.stereoWidth, balance = s.balance, tone = s.songTone.ordinal,
            vocals = s.softVocals, even = s.evenLoudness,
            bypass = s.outputMode == OutputMode.BIT_PERFECT,
        )
    }

    fun release() = Unit
}
