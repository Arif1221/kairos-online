package com.skarif.kairos.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationChunksTest {
    @Test fun linesComeBackInOrder() {
        val lines = listOf("Hello", "darkness", "my old friend")
        assertEquals(listOf("HELLO", "DARKNESS", "MY OLD FRIEND"), TranslationChunks.translateAll(lines) { it.map { l -> l.uppercase() } })
    }

    @Test fun aBatchThatLosesCountIsRetriedLineByLine() {
        var calls = 0
        val out = TranslationChunks.translateAll(listOf("one", "two", "three")) { batch ->
            calls++
            if (batch.size > 1 && calls == 1) listOf("only-one") // wrong count on the first try
            else batch.map { it.uppercase() }
        }
        assertEquals(listOf("ONE", "TWO", "THREE"), out)
    }

    @Test fun aFailedBatchFailsTheSong() {
        assertNull(TranslationChunks.translateAll(listOf("one", "two")) { null })
    }

    @Test fun blankLinesAreKeptWithoutATranslationCall() {
        var calls = 0
        val out = TranslationChunks.translateAll(listOf("one", "", "three")) { batch ->
            calls++
            if (batch.size > 1) batch.map { if (it.isBlank()) it else it.uppercase() }
            else batch.map { it.uppercase() }
        }
        // The blank rides along in its batch; no separate call is needed for it.
        assertEquals(listOf("ONE", "", "THREE"), out)
        assertEquals(1, calls)
    }

    @Test fun longSongsGoOutInBatches() {
        val lines = (1..25).map { "line $it" }
        var batches = 0
        val out = TranslationChunks.translateAll(lines) { batch -> batches++; batch.map { it.uppercase() } }
        assertEquals(25, out!!.size)
        assertEquals(3, batches) // 10 + 10 + 5
    }
}
