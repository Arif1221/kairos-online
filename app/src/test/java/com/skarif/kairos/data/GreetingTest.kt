package com.skarif.kairos.data

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingTest {
    @Test fun everyHourOfAYearHasAShortOne() {
        var t = LocalDateTime.of(2027, 1, 1, 0, 30)
        repeat(365 * 24) {
            val (a, b) = greeting(t)
            assertTrue("$a$b", a.endsWith(" ") && b.isNotBlank() && (a + b).length <= 21)
            assertTrue(greetingLine(t).length <= 36)
            t = t.plusHours(1)
        }
    }

    @Test fun itStaysForAPartOfTheDayAndChangesTheNextDay() {
        val tuesday = LocalDateTime.of(2027, 1, 5, 18, 0)
        assertEquals(greeting(tuesday), greeting(tuesday.plusHours(3)))
        assertNotEquals(greeting(tuesday), greeting(tuesday.plusDays(1)))
        assertNotEquals(greeting(tuesday), greeting(tuesday.plusHours(4)))
    }

    @Test fun newYearsDayIsGreeted() = assertEquals("Happy " to "New Year", greeting(LocalDateTime.of(2027, 1, 1, 0, 0)))
}
