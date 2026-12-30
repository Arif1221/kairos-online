package com.skarif.kairos.ui

import com.skarif.kairos.ui.ShelfTab.EXPLORE
import com.skarif.kairos.ui.ShelfTab.LAST
import com.skarif.kairos.ui.ShelfTab.PICKED
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfLogicTest {
    @Test fun `other songs never stand under Picked for you`() {
        // Someone new: nothing picked, but there is something to explore.
        val new = shelfTabs(picked = false, finding = false, last = false, explore = true)
        assertEquals(listOf(EXPLORE), new)
        assertEquals(EXPLORE, shownTab(PICKED, new))
        // Nothing at all: the page says so under its own name.
        assertEquals(listOf(PICKED), shelfTabs(picked = false, finding = false, last = false, explore = false))
        assertEquals(listOf(PICKED, EXPLORE), shelfTabs(picked = false, finding = true, last = false, explore = true))
        assertEquals(EXPLORE, shownTab(PICKED, shelfTabs(picked = false, finding = false, last = true, explore = true)))
    }

    @Test fun `the button beside the heading leads to Explore and back`() {
        val all = listOf(PICKED, LAST, EXPLORE)
        assertEquals(EXPLORE, besideTab(PICKED, all))
        assertEquals(EXPLORE, besideTab(LAST, all))
        assertEquals(PICKED, besideTab(EXPLORE, all))
        assertEquals(null, besideTab(PICKED, listOf(PICKED, LAST)))
        assertEquals(null, besideTab(EXPLORE, listOf(EXPLORE)))
    }

    @Test fun `each list keeps its place until it is made anew`() {
        val places = ShelfPlaces(LongArray(6))
        places.keep(PICKED, madeAt = 7, at = 5)
        places.keep(EXPLORE, madeAt = 9, at = 2)
        assertEquals(5, places.of(PICKED, 7))
        assertEquals(2, places.of(EXPLORE, 9))
        assertEquals(0, places.of(LAST, 0))
        assertEquals(0, places.of(PICKED, 8))
    }
}
