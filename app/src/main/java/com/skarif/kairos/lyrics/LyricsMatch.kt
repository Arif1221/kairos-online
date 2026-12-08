package com.skarif.kairos.lyrics

import com.skarif.kairos.data.words
import kotlin.math.abs

/**
 * Picks the search result that is really the song asked for. The services other than LRCLIB have
 * no "exact match" endpoint, only a search, so a wrong pick would show another song's lyrics:
 * a candidate must have a matching title and (when both lengths are known) a length within
 * [MAX_SECONDS_APART], and the best of those wins. Pure, tested.
 */
object LyricsMatch {
    const val MAX_SECONDS_APART = 3.0

    class Candidate<T>(val title: String, val artist: String, val durationSec: Double, val ref: T)

    private val BRACKETS = Regex("[(\\[（【][^)\\]）】]*[)\\]）】]")
    private val FEAT = Regex("\\s(?:feat|ft|featuring)\\.?\\s.*$", RegexOption.IGNORE_CASE)
    /** In so many names that sharing one says nothing: The Weeknd is not The Beatles. */
    private val COMMON = setOf("the", "and", "a", "of")
    private val UNKNOWN = setOf("", "unknown", "unknown artist", "youtube")

    /** Local files with no artist tag read as "<unknown>"; searching for that only adds noise. */
    fun isUnknown(artist: String): Boolean = norm(artist) in UNKNOWN

    /** "Song (Remastered 2011) [feat. X]" and "song" compare equal, and so do "Beyoncé" and "beyonce". */
    fun norm(s: String): String =
        words(FEAT.replace(BRACKETS.replace(s, " "), "")).ifEmpty { words(s) }.joinToString(" ")

    private fun tokens(s: String) = norm(s).split(' ').filter { it.isNotEmpty() }.toSet()

    /** 0 = a different song; higher = closer title. */
    internal fun titleScore(want: String, got: String): Double {
        val a = norm(want)
        val b = norm(got)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 3.0
        // Whole words only: "Air" is not in "Fairytale".
        if (a.length >= 3 && b.length >= 3 && (" $a " in " $b " || " $b " in " $a ")) return 1.5
        val ta = tokens(want)
        val tb = tokens(got)
        val share = ta.intersect(tb).size.toDouble() / maxOf(ta.size, tb.size).coerceAtLeast(1)
        return if (share >= 0.75) 1.0 else 0.0
    }

    /** Artists are compared by their words; "A, B" and "A & B" both contain "A". 0 when unknown. */
    internal fun artistScore(want: String, got: String): Double {
        if (isUnknown(want) || isUnknown(got)) return 0.0
        if ((tokens(want) - COMMON).intersect(tokens(got)).isNotEmpty()) return 1.0
        // "TheWeekndVEVO" and "The Weeknd".
        val a = norm(want).replace(" ", "")
        val b = norm(got).replace(" ", "")
        return if (a == b || a.length >= 4 && a in b || b.length >= 4 && b in a) 1.0 else -1.0
    }

    /** The best candidate, or null when none is the same song. */
    fun <T> best(title: String, artist: String, durationSec: Double, candidates: List<Candidate<T>>): T? {
        var top: T? = null
        var topScore = 0.0
        for (c in candidates) {
            val t = titleScore(title, c.title)
            if (t <= 0.0) continue
            val a = artistScore(artist, c.artist)
            val lengths = durationSec > 0 && c.durationSec > 0
            // Another artist's name can be the same one in another script, so it doesn't rule a song out;
            // but then the title must be the same and the length must agree.
            if (a < 0 && (t < 3.0 || !lengths)) continue
            var s = t + a
            if (lengths) {
                val gap = abs(durationSec - c.durationSec)
                if (gap > MAX_SECONDS_APART) continue
                s -= gap * 0.2
            }
            if (s > topScore) { topScore = s; top = c.ref }
        }
        return top
    }
}

/** What a lookup found, from whichever service. [synced] is LRC text, with word tags when [words] is true. */
data class LyricsFound(val synced: String?, val plain: String?, val source: String = "LRCLIB", val words: Boolean = false) {
    val any: Boolean get() = synced != null || plain != null
}

/** Compares lookup results so providers can be tried in order and the best answer kept. Pure, tested. */
object LyricsPick {
    /** Higher is better for what is wanted. 0 = nothing usable. */
    fun score(f: LyricsFound?, wantSynced: Boolean, wantWords: Boolean): Int {
        if (f == null) return 0
        return if (wantSynced) when {
            f.synced != null && f.words && wantWords -> 4
            f.synced != null -> 3
            f.plain != null -> 1
            else -> 0
        } else when {
            f.plain != null -> 3
            f.synced != null -> 1 // words without timing, made from the synced text
            else -> 0
        }
    }

    /** The best score there is, so there is no reason to ask the next provider. */
    fun top(wantSynced: Boolean, wantWords: Boolean): Int = if (wantSynced) (if (wantWords) 4 else 3) else 3

    fun better(a: LyricsFound?, b: LyricsFound?, wantSynced: Boolean, wantWords: Boolean): LyricsFound? =
        if (score(b, wantSynced, wantWords) > score(a, wantSynced, wantWords)) b else a
}
