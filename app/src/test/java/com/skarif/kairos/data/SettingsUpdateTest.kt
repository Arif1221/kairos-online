package com.skarif.kairos.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A slider drag: many changes at once, every one kept, and the last one is what stays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsUpdateTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After fun close() = scope.cancel()

    @Test fun aBurstOfChangesAllLandAndTheLastOneStays() = runBlocking {
        val store = SettingsStore(ctx, scope)
        store.update { it.copy(reverbAmount = 1, virtualizer = 0) }
        // Two kinds of change mixed, as when one slider moves while another setting flips.
        (1..60).map { i ->
            scope.async { store.update { it.copy(virtualizer = it.virtualizer + 1) } }
        }.awaitAll()
        store.update { it.copy(reverbAmount = 9) }
        assertEquals(60, store.settings.value.virtualizer)
        assertEquals(9, store.settings.value.reverbAmount)
        val disk = store.load()
        assertEquals(60, disk.virtualizer)
        assertEquals(9, disk.reverbAmount)
    }
}
