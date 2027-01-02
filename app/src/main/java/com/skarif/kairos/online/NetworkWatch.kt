package com.skarif.kairos.online

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.withIndex

/**
 * Whether the phone's connection passes [check], as the phone reports it. Asked outright, a phone answers "no network" to an app it
 * keeps off the network while it is in the background (Android 15 does so a few minutes after the music stops). Kairos believed that
 * and said "You're offline" on coming back, until the connection next changed. So it asks once, at the start, and then only listens:
 * being kept off is not being offline. [onLetBack]: the phone lets Kairos use the network again.
 */
internal fun ConnectivityManager.connection(check: (NetworkCapabilities) -> Boolean, onLetBack: () -> Unit = {}): Flow<Boolean> = callbackFlow {
    trySend(getNetworkCapabilities(activeNetwork)?.let(check) == true)
    val callback = object : ConnectivityManager.NetworkCallback() {
        private var kept = false
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(check(caps)) }
        override fun onLost(network: Network) { trySend(false) }
        override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
            if (kept && !blocked) { getNetworkCapabilities(network)?.let { trySend(check(it)) }; onLetBack() }
            kept = blocked
        }
    }
    registerDefaultNetworkCallback(callback)
    awaitClose { unregisterNetworkCallback(callback) }
}.distinctUntilChanged()

/** A connection that is gone for less than [ms] (Wi-Fi handing over to mobile data) was never gone. What is so at the start counts at once. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Boolean>.steady(ms: Long): Flow<Boolean> =
    withIndex().transformLatest { (i, up) -> if (!up && i > 0) delay(ms); emit(up) }.distinctUntilChanged()
