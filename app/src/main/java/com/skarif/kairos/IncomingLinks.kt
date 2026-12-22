package com.skarif.kairos

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

/** A link tapped in another app, or text shared to Kairos, waiting for the app to be ready for it. */
object IncomingLinks {
    val waiting = MutableStateFlow<String?>(null)

    fun take(intent: Intent?) {
        // Reopened from Recents: that link was dealt with the first time.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val text = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        if (!text.isNullOrBlank()) waiting.value = text.take(4_000)
    }
}
