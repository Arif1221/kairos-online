package com.skarif.kairos

import com.skarif.kairos.online.ListenTogether
import com.skarif.kairos.online.NtfyRelay
import android.app.Application
import com.skarif.kairos.data.ArtworkRepository
import com.skarif.kairos.data.LyricsRepository
import com.skarif.kairos.data.LyricsTranslation
import com.skarif.kairos.data.MediaScanner
import com.skarif.kairos.data.OnlineLyrics
import com.skarif.kairos.data.Romanizer
import com.skarif.kairos.data.Scrobbler
import com.skarif.kairos.data.SettingsStore
import com.skarif.kairos.data.db.PlayerDatabase
import com.skarif.kairos.playback.Ambient
import com.skarif.kairos.playback.PlayerConnection
import com.skarif.kairos.playback.SleepTimer
import com.skarif.kairos.playback.Zen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.createFontFamilyResolver
import com.skarif.kairos.ui.theme.Urbanist
import android.util.Log
import com.skarif.kairos.online.Flavor
import java.io.File
import kotlinx.coroutines.delay

class PlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Keep the last crash's stack trace so the app can show it on the next launch;
        // there is no other way to see it on a phone without a computer.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(filesDir, CRASH_FILE).writeText(
                    "Kairos ${packageManager.getPackageInfo(packageName, 0).versionName}\n" +
                        "Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n" +
                        Log.getStackTraceString(error),
                )
            }
            previous?.uncaughtException(thread, error)
        }
        Flavor.online.init(this)
        com.skarif.kairos.ui.scenes.OwnGifs.init(this)
        container = AppContainer(this)
        // Read the app font's weights off the main thread now, instead of one by one inside the first frames.
        container.scope.launch(Dispatchers.IO) { runCatching { createFontFamilyResolver(this@PlayerApp).preload(Urbanist) } }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}

/**
 * Hand-written dependency container. A DI library (Hilt) would add build setup without
 * adding anything this small app needs yet; swap it in if the graph grows.
 */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db = PlayerDatabase.create(app)
    val settings = SettingsStore(app, scope)
    private fun offline() = settings.settings.value.offlineMode
    val scanner = MediaScanner(app, db.songs())
    private val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "?"
    private val userAgent = "Kairos/$version (https://github.com/Arif1221/kairos)"
    val lyrics = LyricsRepository(app, db.lyricsOffsets(), OnlineLyrics(app, userAgent), db.editedLyrics())
    /** Lyric translation (Google Translate, only when the user turns it on) and romanization (on-device). */
    val translation = LyricsTranslation(app, userAgent)
    val romanizer = Romanizer()
    /** ListenBrainz listens. Does nothing until the user turns it on in Settings. */
    val scrobbler = Scrobbler(
        app, userAgent, version,
        token = { settings.settings.value.listenBrainzToken },
        enabled = { settings.settings.value.scrobbling },
        offline = ::offline,
    )
    val artwork = ArtworkRepository(app, ::offline)
    val player = PlayerConnection(app, scope)
    val sleep = SleepTimer(player, scope)
    /** Zen mode, and the sounds that play in it or beside the music. */
    val zen = Zen(app, scope, player)
    val ambient = Ambient(app, scope, settings.settings, zen.sound)
    /** Listen together: mirrors a host's player through the ntfy.sh relay, only while a session is on. */
    val together = ListenTogether(player, db, NtfyRelay(userAgent), scope)
    /** This phone as a remote for Kairos on your PC, over your own Wi-Fi. */
    val likedOnline = com.skarif.kairos.online.LikedOnline(app)
    val remote = com.skarif.kairos.online.Remote(app, player, scope).also { it.library = com.skarif.kairos.online.LibraryInStep(app.filesDir, db, likedOnline) }

    init {
        Flavor.online.setOfflineProvider(::offline)
        com.skarif.kairos.widget.KairosZenWidget.follow(app, this)
        // Listens kept from an offline stretch go out soon after the app starts.
        scope.launch { delay(8_000); scrobbler.flush() }
    }
}
