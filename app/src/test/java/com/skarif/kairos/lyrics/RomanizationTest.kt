package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RomanizationTest {
    /** A fake transliterator: it marks which id it was asked for, so the tests check the choice, not ICU. */
    private val fake: (String, String) -> String? = { text, id -> "[$id]$text" }

    @Test fun latinTextIsLeftAlone() {
        assertNull(Romanization.scriptOf("Hello world, it's a beautiful day"))
        assertEquals("Hello world", Romanization.romanize("Hello world", fake))
    }

    @Test fun devanagariUsesDevanagariLatin() {
        assertEquals(Romanization.Script.DEVANAGARI, Romanization.scriptOf("नमस्ते दुनिया"))
        assertEquals("[Devanagari-Latin]नमस्ते", Romanization.romanize("नमस्ते", fake))
    }

    @Test fun cyrillicAndGreekUseTheirOwn() {
        assertEquals("[Cyrillic-Latin]Привет", Romanization.romanize("Привет", fake))
        assertEquals("[Greek-Latin]Γεια σου", Romanization.romanize("Γεια σου", fake))
    }

    @Test fun anyKanaMakesItJapanese() {
        // Kanji alone cannot tell Japanese from Chinese; the kana are the giveaway.
        assertEquals(Romanization.Script.JAPANESE, Romanization.scriptOf("こんにちは世界"))
        assertEquals("[Hiragana-Latin; Katakana-Latin]こんにちは", Romanization.romanize("こんにちは", fake))
        assertEquals(Romanization.Script.HAN, Romanization.scriptOf("你好世界"))
    }

    @Test fun hangulUsesHangulLatin() {
        assertEquals("[Hangul-Latin]안녕하세요", Romanization.romanize("안녕하세요", fake))
    }

    @Test fun majorityScriptWinsInMixedText() {
        assertEquals(Romanization.Script.DEVANAGARI, Romanization.scriptOf("Hello नमस्ते दुनिया"))
    }

    @Test fun aFailedTransliteratorLeavesTheLine() {
        val failing: (String, String) -> String? = { _, _ -> null }
        assertEquals("नमस्ते", Romanization.romanize("नमस्ते", failing))
    }

    @Test fun romanizeLinesKeepsItsLengthAndOrder() {
        val lines = listOf("Hello", "नमस्ते", "Привет")
        assertEquals(listOf("Hello", "[Devanagari-Latin]नमस्ते", "[Cyrillic-Latin]Привет"), Romanization.romanizeLines(lines, fake))
    }
}
