package com.skarif.kairos.ui

import com.skarif.kairos.refreshFor
import com.skarif.kairos.ui.screens.novelties
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WhatsNewTest {
    @Test fun theNewYearIsGreetedOnlyWhileItIsNew() {
        val then = novelties(LocalDate.of(2027, 1, 1))
        val later = novelties(LocalDate.of(2027, 2, 1))
        assertEquals("Happy New Year", then.first().title)
        assertNotEquals("Happy New Year", later.first().title)
        assertEquals(later, then.drop(1))
    }

    @Test fun batterySaverAsksForSixtyPictures() {
        val phone = listOf(120f, 60.000004f, 90f, 30f)
        assertEquals(120f, refreshFor(phone, saver = false))
        assertEquals(60.000004f, refreshFor(phone, saver = true))
        assertEquals("nothing smooth to choose", 50f, refreshFor(listOf(50f), saver = true))
        assertEquals(null, refreshFor(emptyList(), saver = true))
    }
}
