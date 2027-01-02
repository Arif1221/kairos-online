package com.skarif.kairos.online

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/**
 * How many people use Kairos on a day: once a day it opens one tiny page of Kairos's site, as a browser would, and the site counts
 * that the page was opened. Nothing is sent along: no id, no song, no name. It can be turned off in Settings > Online.
 */
object DailyCount {
    const val PAGE = "https://kairos-music.vercel.app/count/android"
    private const val CALM_MS = 30_000L
    private const val OPEN_MS = 20_000L
    private const val TRIES = 3

    /** The page calls itself this once the visit has really gone out. */
    private const val DONE = "Counted"

    /** Whether today is still to be counted. */
    fun due(last: String?, today: LocalDate): Boolean = last != today.toString()

    /** Call while the app is open. It waits until the app has long settled, and whatever goes wrong with it, the app doesn't notice. */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun count(app: Context, today: () -> LocalDate = LocalDate::now) {
        val prefs = app.getSharedPreferences("daily_count", Context.MODE_PRIVATE)
        if (!due(prefs.getString("counted", null), today())) return
        // The day is done only when the page says so. Tries are noted first and few, so a phone whose web view crashes stops trying.
        val tries = prefs.getString("tries", null)?.split(' ')?.takeIf { it[0] == today().toString() }?.getOrNull(1)?.toIntOrNull() ?: 0
        if (tries >= TRIES) return
        delay(CALM_MS)
        withContext(Dispatchers.Main) {
            prefs.edit().putString("tries", "${today()} ${tries + 1}").commit()
            val page = runCatching { WebView(app) }.getOrNull() ?: return@withContext
            try {
                page.settings.javaScriptEnabled = true
                page.loadUrl(PAGE)
                withTimeoutOrNull(OPEN_MS) { while (page.title != DONE) delay(250) } ?: return@withContext
                prefs.edit().putString("counted", today().toString()).apply()
            } finally { runCatching { page.destroy() } }
        }
    }
}
