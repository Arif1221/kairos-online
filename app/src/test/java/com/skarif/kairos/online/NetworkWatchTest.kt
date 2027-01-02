package com.skarif.kairos.online

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities

/** "You're offline" only when the phone is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NetworkWatchTest {
    private val cm = RuntimeEnvironment.getApplication().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifi: Network = ShadowNetwork.newInstance(7)
    private fun caps(works: Boolean): NetworkCapabilities = ShadowNetworkCapabilities.newInstance().also { if (works) shadowOf(it).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }

    @Test fun `being kept off the network in the background is not being offline`() {
        val said = ArrayList<Boolean>(); var back = 0
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val was = shadowOf(cm).networkCallbacks.toSet()
        scope.launch { cm.connection({ it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }, { back++ }).collect { said += it } }
        val phone = (shadowOf(cm).networkCallbacks - was).single()
        said.clear()
        phone.onCapabilitiesChanged(wifi, caps(true))
        phone.onBlockedStatusChanged(wifi, false)
        assertEquals("nothing had kept it off", 0, back)
        // In the background: the phone keeps Kairos off, and would now say that there is no network.
        phone.onBlockedStatusChanged(wifi, true)
        phone.onCapabilitiesChanged(wifi, caps(true))
        phone.onBlockedStatusChanged(wifi, false)
        assertEquals(1, back)
        assertEquals("never offline", false, false in said.dropWhile { !it })
        phone.onLost(wifi)
        assertEquals("the Wi-Fi went", false, said.last())
        phone.onCapabilitiesChanged(wifi, caps(true))
        assertEquals(true, said.last())
        phone.onCapabilitiesChanged(wifi, caps(false))
        assertEquals("connected, but to nothing", false, said.last())
        scope.cancel()
    }

    @Test fun `a short gap is no gap`() = runBlocking {
        suspend fun heard(vararg said: Pair<Boolean, Long>) = flow { for ((up, ms) in said) { emit(up); delay(ms) } }.steady(200).toList()
        assertEquals(listOf(true), heard(true to 20, false to 50, true to 20))
        assertEquals(listOf(true, false, true), heard(true to 20, false to 500, true to 20))
        assertEquals("offline from the start is said at once", listOf(false), heard(false to 20))
    }
}
