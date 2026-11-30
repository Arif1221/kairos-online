package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryCardsTest {
    @Test fun everyTileIsShownByDefault() = LibraryCard.entries.forEach { assertTrue(LibraryCards.isShown(emptySet(), it)) }

    @Test fun hidingAndShowingRoundTrips() {
        val hidden = LibraryCards.withShown(emptySet(), LibraryCard.DOWNLOADS, false)
        assertFalse(LibraryCards.isShown(hidden, LibraryCard.DOWNLOADS))
        assertTrue(LibraryCards.isShown(hidden, LibraryCard.PLAYLISTS))
        assertEquals(emptySet<String>(), LibraryCards.withShown(hidden, LibraryCard.DOWNLOADS, true))
    }

    @Test fun unknownIdsFromAnotherVersionAreDropped() {
        assertEquals(setOf("downloads"), LibraryCards.sanitize(listOf("downloads", "podcasts")))
    }

    @Test fun storedIdsAreUniqueAndLowerCase() {
        val ids = LibraryCard.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it == it.lowercase() })
    }

    @Test fun countryCodesAreTidied() {
        assertEquals("IN", ContentCountries.normalise(" in "))
        assertEquals("", ContentCountries.normalise("india"))
        assertEquals("", ContentCountries.normalise(null))
        assertEquals("", ContentCountries.normalise("1X"))
    }
}
