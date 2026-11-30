package com.skarif.kairos.lyrics

/**
 * Romanization: the same words in Latin letters, done on this phone with the ICU
 * transliterators Android ships (android.icu.text.Transliterator). No network, no account,
 * no downloads: the phone already knows how to turn Devanagari, Cyrillic, Hiragana and the
 * rest into Latin letters.
 *
 * This file is the pure half: which script a line is in, and which transliterator turns it
 * into Latin. The Android call itself lives in [com.skarif.kairos.data.Romanizer], so this
 * can be tested on the JVM with a fake transform.
 *
 * Limits, stated plainly: a transliterator turns letters into letters, it does not know the
 * language. Japanese kanji stay as they are (only the kana become romaji), Chinese comes out
 * as pinyin without tones, and Korean as Revised Romanization. That is still the words you
 * can sound out, which is the point; a dictionary romanizer would do better and would need
 * downloads, which this app does not do.
 */
object Romanization {

    /**
     * The non-Latin script a line is mostly written in. Latin letters, digits and punctuation
     * do not count. Japanese is special: any hiragana or katakana at all makes it Japanese,
     * because kanji alone cannot tell Japanese from Chinese, and kana are the giveaway.
     * Null when the line is already Latin (or has no letters at all).
     */
    enum class Script(val transliteratorId: String) {
        DEVANAGARI("Devanagari-Latin"),
        BENGALI("Bengali-Latin"),
        GURMUKHI("Gurmukhi-Latin"),
        GUJARATI("Gujarati-Latin"),
        ORIYA("Oriya-Latin"),
        TAMIL("Tamil-Latin"),
        TELUGU("Telugu-Latin"),
        KANNADA("Kannada-Latin"),
        MALAYALAM("Malayalam-Latin"),
        SINHALA("Sinhala-Latin"),
        THAI("Thai-Latin"),
        LAO("Lao-Latin"),
        TIBETAN("Tibetan-Latin"),
        MYANMAR("Any-Latin"),
        KHMER("Any-Latin"),
        MONGOLIAN("Any-Latin"),
        GEORGIAN("Georgian-Latin"),
        ARMENIAN("Armenian-Latin"),
        HEBREW("Hebrew-Latin"),
        ARABIC("Arabic-Latin"),
        CYRILLIC("Cyrillic-Latin"),
        GREEK("Greek-Latin"),
        /** Hiragana and katakana become romaji; kanji are left alone (see the note above). */
        JAPANESE("Hiragana-Latin; Katakana-Latin"),
        HANGUL("Hangul-Latin"),
        HAN("Han-Latin"),
    }

    private data class Range(val script: Script, val from: Char, val to: Char)

    private val RANGES = listOf(
        Range(Script.DEVANAGARI, '\u0900', '\u097F'),
        Range(Script.BENGALI, '\u0980', '\u09FF'),
        Range(Script.GURMUKHI, '\u0A00', '\u0A7F'),
        Range(Script.GUJARATI, '\u0A80', '\u0AFF'),
        Range(Script.ORIYA, '\u0B00', '\u0B7F'),
        Range(Script.TAMIL, '\u0B80', '\u0BFF'),
        Range(Script.TELUGU, '\u0C00', '\u0C7F'),
        Range(Script.KANNADA, '\u0C80', '\u0CFF'),
        Range(Script.MALAYALAM, '\u0D00', '\u0D7F'),
        Range(Script.SINHALA, '\u0D80', '\u0DFF'),
        Range(Script.THAI, '\u0E00', '\u0E7F'),
        Range(Script.LAO, '\u0E80', '\u0EFF'),
        Range(Script.TIBETAN, '\u0F00', '\u0FFF'),
        Range(Script.MYANMAR, '\u1000', '\u109F'),
        Range(Script.GEORGIAN, '\u10A0', '\u10FF'),
        Range(Script.HANGUL, '\u1100', '\u11FF'),
        Range(Script.ARMENIAN, '\u0530', '\u058F'),
        Range(Script.HEBREW, '\u0590', '\u05FF'),
        Range(Script.ARABIC, '\u0600', '\u06FF'),
        Range(Script.ARABIC, '\u0750', '\u077F'),
        Range(Script.ARABIC, '\u08A0', '\u08FF'),
        Range(Script.CYRILLIC, '\u0400', '\u04FF'),
        Range(Script.CYRILLIC, '\u0500', '\u052F'),
        Range(Script.GREEK, '\u0370', '\u03FF'),
        Range(Script.JAPANESE, '\u3040', '\u309F'),
        Range(Script.JAPANESE, '\u30A0', '\u30FF'),
        Range(Script.HANGUL, '\uAC00', '\uD7AF'),
        Range(Script.HAN, '\u4E00', '\u9FFF'),
        Range(Script.KHMER, '\u1780', '\u17FF'),
        Range(Script.MONGOLIAN, '\u1800', '\u18AF'),
    )

    fun scriptOf(text: String): Script? {
        var japanese = false
        val counts = LinkedHashMap<Script, Int>()
        for (c in text) {
            val s = RANGES.firstOrNull { c in it.from..it.to }?.script ?: continue
            if (s == Script.JAPANESE) japanese = true
            counts[s] = (counts[s] ?: 0) + 1
        }
        if (counts.isEmpty()) return null
        if (japanese) return Script.JAPANESE
        return counts.maxByOrNull { it.value }?.key
    }

    /**
     * The line in Latin letters, or the line unchanged when there is nothing to romanize or
     * the transliterator failed. [transform] turns (text, transliteratorId) into Latin text
     * or null; on Android it is android.icu.text.Transliterator.
     */
    fun romanize(text: String, transform: (String, String) -> String?): String {
        val script = scriptOf(text) ?: return text
        val out = runCatching { transform(text, script.transliteratorId) }.getOrNull()
        return out?.takeIf { it.isNotBlank() } ?: text
    }

    /**
     * Every line romanized where it can be, the rest left as they are. The result is the same
     * length as [lines], so line i of the result is always line i of the original.
     */
    fun romanizeLines(lines: List<String>, transform: (String, String) -> String?): List<String> =
        lines.map { romanize(it, transform) }
}
