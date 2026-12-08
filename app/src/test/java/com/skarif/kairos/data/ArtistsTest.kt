package com.skarif.kairos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistsTest {

    @Test
    fun singleArtistStaysWhole() {
        assertEquals(listOf("Arijit Singh"), splitArtists("Arijit Singh"))
    }

    @Test
    fun splitsFeaturingForms() {
        assertEquals(listOf("Akon", "Eminem"), splitArtists("Akon feat. Eminem"))
        assertEquals(listOf("Akon", "Eminem"), splitArtists("Akon ft Eminem"))
        assertEquals(listOf("Akon", "Eminem"), splitArtists("Akon featuring Eminem"))
        assertEquals(listOf("A", "B"), splitArtists("A FEAT. B"))
    }

    @Test
    fun splitsSeparators() {
        assertEquals(listOf("A", "B", "C", "D"), splitArtists("A, B; C / D"))
        assertEquals(listOf("A", "B"), splitArtists("A & B"))
        assertEquals(listOf("A", "B"), splitArtists("A x B"))
        assertEquals(listOf("A", "B"), splitArtists("A vs. B"))
        assertEquals(listOf("A", "B"), splitArtists("A with B"))
    }

    @Test
    fun splitsBracketedFeaturing() {
        assertEquals(listOf("A", "B"), splitArtists("A (feat. B)"))
        assertEquals(listOf("(G)I-DLE"), splitArtists("(G)I-DLE"))
        assertEquals(listOf("Nirvana (UK)"), splitArtists("Nirvana (UK)"))
    }

    @Test
    fun removesDuplicatesIgnoringCase() {
        assertEquals(listOf("Pritam", "Arijit Singh"), splitArtists("Pritam, Arijit Singh, PRITAM"))
    }

    @Test
    fun doesNotSplitInsideWords() {
        // "x" and "with" only split as whole words between spaces
        assertEquals(listOf("Xavier Rudd"), splitArtists("Xavier Rudd"))
        assertEquals(listOf("Withered Hand"), splitArtists("Withered Hand"))
    }

    @Test
    fun ampersandWithoutSpacesIsKept() {
        assertEquals(listOf("Simon&Garfunkel"), splitArtists("Simon&Garfunkel"))
    }

    @Test
    fun wellKnownNamesWithASeparatorStayWhole() {
        assertEquals(listOf("AC/DC"), splitArtists("AC/DC"))
        assertEquals(listOf("Kali Uchis", "Tyler, The Creator", "Bootsy Collins"), splitArtists("Kali Uchis feat. Tyler, The Creator & Bootsy Collins"))
        assertEquals(listOf("Simon & Garfunkel", "Earth, Wind & Fire"), splitArtists("Simon & Garfunkel, Earth, Wind & Fire"))
    }

    @Test
    fun blankInputFallsBackToTheTrimmedRawValue() {
        assertEquals(listOf(""), splitArtists("   "))
        assertEquals(listOf(","), splitArtists(","))
    }
}
