package com.skarif.kairos.online

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * How many people use Kairos on a day: once a day it opens one tiny page of Kairos's site, as a browser would, and the site counts
 * that the page was opened. Nothing is sent along: no id, no song, no name. It can be turned off in Settings > Online.
 */
object DailyCount {
    const val PAGE = "https://kairos-music.vercel.app/count/android"
    private const val CALM_MS = 30_000L
    private const val OPEN_MS = 12_000L

    /** Whether today is still to be counted. */
    fun due(last: String?, today: LocalDate): Boolean = last != today.toString()

    /** Call while the app is open. It waits until the app has long settled, and whatever goes wrong with it, the app doesn't notice. */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun count(app: Context, today: () -> LocalDate = LocalDate::now) {
        val prefs = app.getSharedPreferences("daily_count", Context.MODE_PRIVATE)
        if (!due(prefs.getString("last", null), today())) return
        delay(CALM_MS)
        withContext(Dispatchers.Main) {
            // Written first: a phone whose web view crashes must not try at every start.
            prefs.edit().putString("last", today().toString()).apply()
            val page = runCatching { WebView(app) }.getOrNull() ?: return@withContext
            try {
                page.settings.javaScriptEnabled = true
                page.loadUrl(PAGE)
                delay(OPEN_MS)
            } finally { runCatching { page.destroy() } }
        }
    }
}
