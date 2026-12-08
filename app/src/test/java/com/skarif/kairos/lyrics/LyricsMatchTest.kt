package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMatchTest {
    private fun c(title: String, artist: String, sec: Double, ref: String) = LyricsMatch.Candidate(title, artist, sec, ref)

    @Test fun normIgnoresBracketsFeaturingCaseAndPunctuation() {
        assertEquals("shape of you", LyricsMatch.norm("Shape of You (Remastered 2017)"))
        assertEquals("song", LyricsMatch.norm("Song [Live] feat. Someone"))
        assertEquals("song", LyricsMatch.norm("SONG - "))
        assertEquals("你好", LyricsMatch.norm("你好（Live）"))
    }

    @Test fun theSameSongWithTheRightLengthWins() {
        val got = LyricsMatch.best("Believer", "Imagine Dragons", 204.0, listOf(
            c("Believer (Live)", "Other Band", 260.0, "wrong"),
            c("Believer", "Imagine Dragons", 204.4, "right"),
        ))
        assertEquals("right", got)
    }

    @Test fun aDifferentSongIsNeverPickedEvenIfItIsTheOnlyResult() {
        assertNull(LyricsMatch.best("Believer", "Imagine Dragons", 204.0, listOf(c("Thunder", "Imagine Dragons", 204.0, "x"))))
    }

    @Test fun aLengthMoreThanThreeSecondsOffIsRejected() {
        assertNull(LyricsMatch.best("Believer", "Imagine Dragons", 204.0, listOf(c("Believer", "Imagine Dragons", 210.0, "x"))))
        assertEquals("x", LyricsMatch.best("Believer", "Imagine Dragons", 204.0, listOf(c("Believer", "Imagine Dragons", 206.5, "x"))))
    }

    @Test fun anUnknownLengthDoesNotRejectAnything() {
        assertEquals("x", LyricsMatch.best("Believer", "Imagine Dragons", 0.0, listOf(c("Believer", "Imagine Dragons", 210.0, "x"))))
        assertEquals("x", LyricsMatch.best("Believer", "Imagine Dragons", 204.0, listOf(c("Believer", "Imagine Dragons", 0.0, "x"))))
    }

    @Test fun theArtistBreaksTiesBetweenSameTitles() {
        val got = LyricsMatch.best("Home", "Daughtry", 235.0, listOf(
            c("Home", "Michael Bublé", 235.0, "bublé"),
            c("Home", "Daughtry", 235.0, "daughtry"),
        ))
        assertEquals("daughtry", got)
    }

    @Test fun anUnknownArtistTagDoesNotCountAgainstAResult() {
        assertEquals("x", LyricsMatch.best("Believer", "<unknown>", 204.0, listOf(c("Believer", "Imagine Dragons", 204.0, "x"))))
        assertTrue(LyricsMatch.isUnknown("<unknown>"))
        assertFalse(LyricsMatch.isUnknown("Imagine Dragons"))
    }

    @Test fun severalArtistsStillMatchOneOfThem() {
        assertEquals("x", LyricsMatch.best("Closer", "The Chainsmokers", 244.0, listOf(c("Closer", "The Chainsmokers, Halsey", 244.0, "x"))))
    }

    @Test fun anotherArtistsSongWithASimilarTitleIsRefused() {
        assertNull(LyricsMatch.best("Love", "Lana Del Rey", 235.0, listOf(c("Love Story", "Taylor Swift", 235.0, "x"))))
        assertNull(LyricsMatch.best("Air", "<unknown>", 200.0, listOf(c("Fairytale", "Alexander Rybak", 200.0, "x"))))
        // "The" is not an artist in common.
        assertNull(LyricsMatch.best("Help", "The Weeknd", 0.0, listOf(c("Help", "The Beatles", 138.0, "x"))))
        // The same name in another script: the title and the length are enough.
        assertEquals("x", LyricsMatch.best("晴天", "Jay Chou", 269.0, listOf(c("晴天", "周杰伦", 269.0, "x"))))
    }

    @Test fun accentsAndApostrophesDontMatter() {
        assertEquals("x", LyricsMatch.best("Dont Hurt Yourself", "Beyonce", 0.0, listOf(c("Don’t Hurt Yourself", "Beyoncé", 0.0, "x"))))
    }

    @Test fun noCandidatesIsNull() = assertNull(LyricsMatch.best("a", "b", 1.0, emptyList<LyricsMatch.Candidate<String>>()))
}
