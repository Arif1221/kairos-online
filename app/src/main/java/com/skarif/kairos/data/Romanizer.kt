package com.skarif.kairos.data

import com.skarif.kairos.lyrics.Romanization
import android.icu.text.Transliterator

/**
 * The Android half of romanization: the ICU transliterators the phone ships. Instances
 * are kept by id (creating one is the slow part); a missing transliterator just means no
 * romanization for that script, never a crash.
 */
class Romanizer {
    private val instances = HashMap<String, Transliterator?>()

    /** The line in Latin letters, or the line unchanged when there is nothing to romanize. */
    fun romanize(text: String): String = Romanization.romanize(text) { t, id -> transform(t, id) }

    /** Every line romanized where it can be, the rest left as they are (same length as [lines]). */
    fun romanizeLines(lines: List<String>): List<String> = Romanization.romanizeLines(lines) { t, id -> transform(t, id) }

    private fun transform(text: String, id: String): String? {
        val tr = instances.getOrPut(id) {
            runCatching { Transliterator.getInstance(id) }.getOrNull()
        } ?: return null
        return runCatching { tr.transliterate(text) }.getOrNull()
    }
}
