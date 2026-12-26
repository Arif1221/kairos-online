package com.skarif.kairos.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.util.LruCache
import android.view.View
import android.widget.RemoteViews
import com.skarif.kairos.AppContainer
import com.skarif.kairos.MainActivity
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.R
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.data.Settings
import com.skarif.kairos.playback.MOODS
import com.skarif.kairos.playback.ZenService
import com.skarif.kairos.playback.ZenState
import com.skarif.kairos.playback.zenName
import com.skarif.kairos.ui.scenes.OwnGifs
import com.skarif.kairos.ui.scenes.Painting
import com.skarif.kairos.ui.scenes.ScenePulse
import com.skarif.kairos.ui.scenes.makeScene
import com.skarif.kairos.ui.scenes.moodScene
import com.skarif.kairos.ui.scenes.ownColour
import com.skarif.kairos.ui.screens.ZEN_MOODS
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zen: the picture of the chosen place, still, with play, the time left and the next place on it. */
class KairosZenWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later(context) {}
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) = later(context) {}

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != NEXT) return super.onReceive(context, intent)
        later(context) { it.settings.update(::nextPlace) }
    }

    /** Does [work], then draws, and keeps the app alive until both are done. */
    private fun later(context: Context, work: suspend (AppContainer) -> Unit) {
        val done = goAsync()
        val c = (context.applicationContext as? PlayerApp ?: return).container
        c.scope.launch {
            runCatching { work(c); push(context, c.zen.state.value, c.settings.load()) }
            done?.finish()
        }
    }

    companion object {
        private const val NEXT = "com.skarif.kairos.widget.ZEN_NEXT"
        private val pictures = LruCache<String, Bitmap>(2)

        private fun ids(context: Context) = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, KairosZenWidget::class.java))

        internal fun nextPlace(s: Settings): Settings {
            val name = ZEN_MOODS[(ZEN_MOODS.indexOf(s.zenMood) + 1) % ZEN_MOODS.size]
            return s.copy(zenMood = name, zenMix = MOODS.getValue(name).mix, look = s.look.copy(zenGif = false))
        }

        /** Redraws when Zen starts, stops or changes place. The minutes tick by themselves (a Chronometer). */
        fun follow(context: Context, c: AppContainer) = c.scope.launch {
            c.settings.load()
            val place = c.settings.settings.map { Triple(it.zenMood, it.zenMix, it.look.zenGif) }.distinctUntilChanged()
            combine(c.zen.state, place) { z, _ -> z }.collect { runCatching { push(context, it, c.settings.settings.value) } }
        }

        suspend fun push(context: Context, zen: ZenState, s: Settings) {
            val manager = AppWidgetManager.getInstance(context)
            for (id in ids(context)) {
                val (w, h) = KairosWidget.size(context, manager, id)
                manager.updateAppWidget(id, build(context, zen, s, w, h, picture(s, w, h)))
            }
        }

        /** The place, painted once for this shape of widget. */
        private suspend fun picture(s: Settings, w: Int, h: Int): Bitmap = withContext(Painting) {
            val scene = if (s.look.zenGif && OwnGifs.has(SceneId.OWN_ZEN)) SceneId.OWN_ZEN else moodScene(s.zenMood)
            // Two pixels a dp, and never more than Android lets a widget hold.
            val k = minOf(2f, 900f / maxOf(w, h))
            val pw = (w * k).toInt().coerceAtLeast(1); val ph = (h * k).toInt().coerceAtLeast(1)
            val key = "$scene ${OwnGifs.version} $pw $ph"
            pictures[key] ?: Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888).also {
                makeScene(scene, pw.toFloat(), ph.toFloat(), ownColour(scene)).draw(Canvas(it), 20f, 0f, ScenePulse())
                pictures.put(key, it)
            }
        }

        internal fun build(context: Context, zen: ZenState, s: Settings, w: Int, h: Int, picture: Bitmap?) = RemoteViews(context.packageName, R.layout.widget_zen).apply {
            if (picture != null) setImageViewBitmap(R.id.widget_blur, picture)
            setTextViewText(R.id.widget_title, zenName(s.zenMood, s.zenMix))
            setViewVisibility(R.id.widget_words, if (w >= 150) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_next, if (w >= 230) View.VISIBLE else View.GONE)
            setTextViewTextSize(R.id.widget_title, android.util.TypedValue.COMPLEX_UNIT_SP, if (w >= 230 && h >= 100) 18f else 15f)
            val now = SystemClock.elapsedRealtime()
            val counting = zen.going && zen.minutes > 0
            setChronometerCountDown(R.id.widget_time, true)
            setChronometer(R.id.widget_time, now + zen.leftAt(now), "%s left", counting)
            if (!counting) setTextViewText(R.id.widget_time, if (!zen.on) "Zen" else if (zen.going) "Playing" else "Paused")
            setImageViewResource(R.id.widget_play_small, if (zen.going) R.drawable.widget_pause else R.drawable.widget_play)
            setContentDescription(R.id.widget_play_small, if (zen.going) "Pause Zen" else "Play Zen")
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            setOnClickPendingIntent(R.id.widget_play_small, PendingIntent.getForegroundService(context, 0, Intent(ZenService.PLAY).setClass(context, ZenService::class.java), flags))
            setOnClickPendingIntent(R.id.widget_next, PendingIntent.getBroadcast(context, 0, Intent(NEXT).setClass(context, KairosZenWidget::class.java), flags))
            setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, Intent(ZenService.OPEN).setClass(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags))
        }
    }
}
