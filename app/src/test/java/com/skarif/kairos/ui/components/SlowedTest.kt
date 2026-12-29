package com.skarif.kairos.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlowedTest {
    @Test fun aCappedChipIsHotAndStaysSoUntilItIsNearlyFree() {
        assertTrue(slowed(1324800f / 2304000f, before = false)) // a Redmi Note 10 Pro at 41 °C that said it was cool
        assertFalse(slowed(1f, before = true))
        assertFalse(slowed(0.8f, before = false)); assertTrue(slowed(0.8f, before = true))
        assertFalse(slowed(null, before = true)) // the phone won't tell
    }
}
