package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsIndexTest {
    @Test fun aBlankQueryFindsNothing() {
        assertTrue(SettingsIndex.search("").isEmpty())
        assertTrue(SettingsIndex.search("   ").isEmpty())
    }

    @Test fun titlesAndKeywordsBothMatchAndCaseDoesNotMatter() {
        assertEquals("Pure black", SettingsIndex.search("AMOLED").first().title)
        assertEquals("Pure black", SettingsIndex.search("pure").first().title)
    }

    @Test fun everyWordMustMatch() {
        val r = SettingsIndex.search("lyrics size")
        assertTrue(r.isNotEmpty())
        assertTrue(r.all { "lyrics" in "${it.title} ${it.pageLabel} ${it.keywords}".lowercase() })
        assertTrue(SettingsIndex.search("lyrics zebra").isEmpty())
    }

    @Test fun aTitleMatchComesBeforeAKeywordMatch() {
        val r = SettingsIndex.search("mini")
        assertEquals("Mini player buttons", r.first().title)
    }

    @Test fun resultsAreCapped() = assertTrue(SettingsIndex.search("a", limit = 3).size <= 3)

    @Test fun everyEntryPointsAtARealPageAndHasATitle() {
        val pages = setOf("templates", "appearance", "general", "player", "lyrics", "audio", "library", "online", "backup", "about", "moods", "backgrounds")
        SettingsIndex.entries.forEach {
            assertTrue(it.title.isNotBlank())
            assertTrue("${it.title} -> ${it.page}", it.page in pages)
            assertEquals(SettingsIndex.labelOf(it.page), it.pageLabel)
        }
    }

    @Test fun titlesAreUnique() = assertEquals(SettingsIndex.entries.size, SettingsIndex.entries.map { it.title }.toSet().size)
}
