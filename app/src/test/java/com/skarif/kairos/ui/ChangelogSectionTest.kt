package com.skarif.kairos.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ChangelogSectionTest {
    private val log = """
        # Changelog

        ## Unreleased
        - not yet

        ## 0.9.4.50 — 2027-01-01
        - wrong one

        ## 0.9.4.5 — 2026-11-30
        - Lyrics: smoother
        - Widget: resizable

        ## Online 0.9.3.7
        - old style heading
    """.trimIndent()

    @Test fun newStyleHeadingWithDate() = assertEquals(listOf("Lyrics: smoother", "Widget: resizable"), changelogSection(log, "0.9.4.5"))
    @Test fun oldOnlineHeading() = assertEquals(listOf("old style heading"), changelogSection(log, "0.9.3.7"))
    @Test fun longerVersionIsNotAPrefixMatch() = assertEquals(listOf("wrong one"), changelogSection(log, "0.9.4.50"))
    @Test fun unknownVersionIsEmpty() = assertEquals(emptyList<String>(), changelogSection(log, "1.0"))
}
