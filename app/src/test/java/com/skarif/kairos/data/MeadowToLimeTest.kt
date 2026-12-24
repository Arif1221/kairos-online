package com.skarif.kairos.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An install left on Meadow (light, photo player) opens as Lime in full, not as Lime's name on Meadow's settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MeadowToLimeTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val round = intPreferencesKey("defaults_round")

    @After fun close() = scope.cancel()

    @Suppress("UNCHECKED_CAST")
    private fun disk(s: SettingsStore) =
        SettingsStore::class.java.getDeclaredField("ds").apply { isAccessible = true }.get(s) as DataStore<Preferences>

    private suspend fun awaitRound(ds: DataStore<Preferences>) = withTimeout(10_000) { while ((ds.data.first()[round] ?: 0) < 6) delay(20) }

    @Test fun aMeadowInstallBecomesLime() = runBlocking {
        val ds = disk(SettingsStore(ctx, scope))
        awaitRound(ds)
        ds.edit {
            it[stringPreferencesKey("look")] = """{"v":1,"template":"MEADOW","layout":"PHOTO","background":"BLUR"}"""
            it[stringPreferencesKey("theme")] = ThemeMode.LIGHT.name
            it[round] = 5
        }
        val store = SettingsStore(ctx, scope)
        awaitRound(ds)
        val s = store.load()
        assertEquals(AppTemplate.LIME, s.look.template)
        assertEquals(PlayerLayout.SPOTLIGHT, s.look.layout)
        assertEquals(BackgroundMode.SOLID, s.look.background)
        assertEquals(ThemeMode.DARK, s.themeMode)
    }
}
