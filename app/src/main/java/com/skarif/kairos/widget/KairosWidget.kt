package com.skarif.kairos.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.core.graphics.scale
import com.skarif.kairos.MainActivity
import com.skarif.kairos.R
import com.skarif.kairos.playback.PlaybackService
import android.graphics.BitmapFactory
import java.io.File
import android.os.SystemClock
import android.text.format.DateUtils
import android.view.View
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.skarif.kairos.PlayerApp
import com.skarif.kairos.data.db.FavoriteEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The home-screen widgets. Now playing, Music controls and Vinyl share one look with Lyrics: the song's
 * own cover, shaded, with white words and buttons on it. Behind the text the cover is blurred;
 * RemoteViews can't blur, so that is made once per song by shrinking it to 12 px and stretching it back.
 *
 * They resize freely: [WidgetPlan] says what fits at each size, and they are redrawn when resized.
 */
class KairosWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Added to the home screen, or Android asked: show the last known song until playback updates it.
        refresh(context)
    }

    // Heart, shuffle, repeat and the seek bar: the media-button intent has no key for them, so they come here and go
    // to the player through a MediaController (a broadcast works in the background on every version).
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != SHUFFLE && action != REPEAT && action != FAVORITE && action != SEEK) return super.onReceive(context, intent)
        val done = goAsync()
        // The app's context: a receiver's own may not bind to a service, and these buttons crashed the app.
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            val c = runCatching { future.get() }.getOrNull()
            if (c == null) { done.finish(); return@addListener }
            when (action) {
                SHUFFLE -> c.shuffleModeEnabled = !c.shuffleModeEnabled
                SEEK -> if (c.duration > 0) c.seekTo((c.duration * intent.getFloatExtra(SEEK, 0f)).toLong())
                REPEAT -> c.repeatMode = (c.repeatMode + 1) % 3 // off, one, all
            }
            val id = c.currentMediaItem?.mediaId?.toLongOrNull()?.takeIf { action == FAVORITE && it > 0 }
            c.release()
            if (id == null) { done.finish(); return@addListener }
            // The playback service watches favourites, so the widget redraws once this lands.
            val favs = (context.applicationContext as PlayerApp).container.db.favorites()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { if (id in favs.observeIds().first()) favs.remove(id) else favs.add(FavoriteEntity(id, System.currentTimeMillis())) }
                done.finish()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Resized: pick the layout for the new size.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        refresh(context)
    }

    companion object {
        const val SHUFFLE = "com.skarif.kairos.widget.SHUFFLE"
        const val REPEAT = "com.skarif.kairos.widget.REPEAT"
        const val FAVORITE = "com.skarif.kairos.widget.FAVORITE"

        private const val SEEK = "com.skarif.kairos.widget.SEEK"
        private const val ZONES = 25 // taps along the seek bar: 4% of the song each
        private fun prefs(context: Context) = context.getSharedPreferences("widget", Context.MODE_PRIVATE)

        private fun ids(context: Context) =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, KairosWidget::class.java))

        private fun controlIds(context: Context) =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, KairosControlsWidget::class.java))

        private fun lyricsIds(context: Context) =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, KairosLyricsWidget::class.java))

        private fun vinylIds(context: Context) =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, KairosVinylWidget::class.java))

        /** True when a Lyrics widget is on the home screen: only then are lines worked out at all. */
        fun lyricsActive(context: Context) = lyricsIds(context).isNotEmpty()

        // The line on show, kept so a full redraw (play/pause, new cover) doesn't blank it.
        @Volatile private var line: String? = null
        @Volatile private var nextLine: String? = null

        /** How many letters of [line] have been sung: the rest is dimmer. */
        @Volatile private var lit = Int.MAX_VALUE

        /** Which of the two words views shows the line; the other holds the one that leaves. */
        @Volatile private var face = 0

        /**
         * Sets the Lyrics widget to [text] (null = none yet), with [next] under it and [sung] letters of it lit. Text only, as a
         * partial update: no cover, no layout, so it costs one small binder call.
         */
        fun pushLyrics(context: Context, text: String?, next: String?, sung: Int = Int.MAX_VALUE) {
            line = text; nextLine = next; lit = sung
            sendLyrics(context) { setLyrics() }
        }

        /**
         * As [pushLyrics], but a new line glides up into place while the old one leaves. Drawn here step by step: Android replays
         * a widget's last update on every tick of its seek bar, and an animation of its own, replayed each time, made the line blink.
         */
        suspend fun moveLyrics(context: Context, text: String?, next: String?, sung: () -> Int) {
            val old = line
            if (text == old) return pushLyrics(context, text, next, sung())
            line = text; nextLine = next; face = 1 - face
            for (step in 1..GLIDE_STEPS) {
                lit = sung()
                val left = 1f - step / GLIDE_STEPS.toFloat()
                sendLyrics(context) { setLyrics(1f - left * left * left, old) }
                if (step < GLIDE_STEPS) delay(GLIDE_STEP_MS)
            }
        }

        private const val GLIDE_STEPS = 9
        private const val GLIDE_STEP_MS = 33L
        /** How far a line glides, in dp: the room the layout keeps above and below the words. */
        private const val GLIDE_DP = 6

        private fun sendLyrics(context: Context, set: RemoteViews.() -> Unit) {
            val ids = lyricsIds(context)
            if (ids.isNotEmpty()) send(context, ids, WidgetPlan::lyrics, partial = true) { RemoteViews(context.packageName, it.res).apply(set) }
        }

        /** The line, [at] 0..1 of the way in; [old] is on its way out. */
        private fun RemoteViews.setLyrics(at: Float = 1f, old: String? = null) {
            val views = intArrayOf(R.id.widget_lyric, R.id.widget_lyric_b)
            val room = 2 * GLIDE_DP * android.content.res.Resources.getSystem().displayMetrics.density
            fun put(id: Int, text: String?, sung: Int, alpha: Float, /** 1 below its place, 0 in it, -1 above. */ off: Float) {
                setTextViewText(id, if (alpha <= 0f) "" else words(text ?: "\u266A", sung, alpha))
                // Above and below together stay the same, so the words keep their size while they move.
                val top = (room / 2 * (1 + off)).toInt()
                setViewPadding(id, 0, top, 0, room.toInt() - top)
            }
            put(views[face], line, lit, ((at - 0.25f) / 0.75f).coerceIn(0f, 1f), 1 - at)
            put(views[1 - face], old, Int.MAX_VALUE, (1 - at / 0.6f).coerceIn(0f, 1f), -at)
            setTextViewText(R.id.widget_lyric_next, nextLine.orEmpty())
        }

        /** White as far as it is sung, dimmer after that. */
        private fun words(text: String, sung: Int, alpha: Float) = android.text.SpannableString(text).apply {
            val end = sung.coerceIn(0, text.length)
            fun ink(from: Int, to: Int, a: Float) { if (from < to) setSpan(android.text.style.ForegroundColorSpan(android.graphics.Color.argb((255 * a * alpha).toInt(), 255, 255, 255)), from, to, 0) }
            ink(0, end, 1f)
            ink(end, text.length, 0.45f)
        }

        /** True when at least one widget is on the home screen (skip the work otherwise). */
        fun active(context: Context) = ids(context).isNotEmpty() || controlIds(context).isNotEmpty() || lyricsActive(context) || vinylIds(context).isNotEmpty()

        /** Called by the playback service when the song or play state changes. */
        /**
         * [live] = the playback service is running, so the buttons can control it directly. When it
         * isn't (app closed), they open Kairos instead: starting the service from a widget with an
         * empty player would have nothing to play, and Android would stop it with an error.
         */
        /** Set by the playback service while it runs: redraws with the live song and working buttons. */
        @Volatile var live: (() -> Unit)? = null

        /** Redraws (added, resized, or Android asked): live, or with the last known song and cover. */
        fun refresh(context: Context) {
            live?.let { return it() }
            val p = prefs(context)
            push(
                context, p.getString("title", null), p.getString("artist", null), cover = null, playing = p.getBoolean("playing", false),
                live = false, positionMs = p.getLong("position", 0), durationMs = p.getLong("duration", 0),
            )
        }

        /**
         * [positionMs] and [durationMs] set the time line: the elapsed time is a Chronometer, which the launcher
         * ticks by itself, so a playing song needs no updates until it pauses, seeks or changes.
         * [favorite] null = no heart (an online song, or none).
         */
        fun push(
            context: Context, title: String?, artist: String?, cover: Bitmap?, playing: Boolean, live: Boolean = true,
            positionMs: Long = 0, durationMs: Long = 0, shuffle: Boolean = false, repeat: Int = 0, favorite: Boolean? = null,
        ) {
            val ids = ids(context)
            val controlIds = controlIds(context)
            val lyricsIds = lyricsIds(context)
            val vinylIds = vinylIds(context)
            if (ids.isEmpty() && controlIds.isEmpty() && lyricsIds.isEmpty() && vinylIds.isEmpty()) return
            prefs(context).edit().putString("title", title).putString("artist", artist).putBoolean("playing", playing && live)
                .putLong("position", positionMs).putLong("duration", durationMs).apply()
            // Keep the last cover, so the widget still shows it after the app closes or the phone restarts.
            // 480 px: the poster layout shows it across the whole widget.
            val file = File(context.filesDir, "widget_cover.png")
            val art = cover?.scale(480, 480)?.also { bmp -> runCatching { file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
                // The saved cover only when the app isn't running; while it plays, a song with no cover shows none
                // (not the last song's).
                ?: if (!live) runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() else null
            val blurred = art?.let { blur(it) }
            fun build(res: Int) = RemoteViews(context.packageName, res).apply {
                setTextViewText(R.id.widget_title, title ?: "Kairos Music")
                setTextViewText(R.id.widget_artist, artist ?: "Tap play to start")
                for (id in PLAY_BUTTONS) {
                    setImageViewResource(id, if (playing) R.drawable.widget_pause else R.drawable.widget_play)
                    setContentDescription(id, if (playing) "Pause" else "Play")
                }
                if (art != null) {
                    setImageViewBitmap(R.id.widget_blur, blurred)
                    setImageViewBitmap(R.id.widget_cover, if (res == R.layout.widget_lyrics || res == R.layout.widget_lyrics_large) rounded(art, 84f) else art)
                } else {
                    setImageViewResource(R.id.widget_cover, R.drawable.ic_launcher_foreground)
                    setImageViewResource(R.id.widget_blur, android.R.color.transparent) // not the last song's colours
                }
                val open = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                setOnClickPendingIntent(R.id.widget_prev, if (live) mediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) else open)
                for (id in PLAY_BUTTONS) setOnClickPendingIntent(id, if (live) mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) else open)
                setOnClickPendingIntent(R.id.widget_next, if (live) mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) else open)
                setOnClickPendingIntent(R.id.widget_root, open)
                // Layouts without a view simply ignore the calls for it.
                setChronometer(R.id.widget_time, SystemClock.elapsedRealtime() - positionMs, null, playing && live)
                // Paused: plain text, or the clock would move on each time the launcher draws the widget again.
                if (!(playing && live)) setTextViewText(R.id.widget_time, android.text.format.DateUtils.formatElapsedTime(positionMs / 1000))
                setProgress(positionMs, durationMs)
                // Each tap zone jumps to its middle. Only while the player runs; otherwise a tap opens the app.
                removeAllViews(R.id.widget_zones)
                if (live && durationMs > 0 && res != R.layout.widget_np_tiny && res != R.layout.widget_np_bar) for (i in 0 until ZONES) {
                    addView(R.id.widget_zones, RemoteViews(context.packageName, R.layout.widget_seek_zone).apply { setOnClickPendingIntent(R.id.widget_zone, seekTo(context, i)) })
                }
                setTextViewText(R.id.widget_duration, if (durationMs > 0) DateUtils.formatElapsedTime(durationMs / 1000) else "")
                setImageViewResource(R.id.widget_repeat, if (repeat == Player.REPEAT_MODE_ONE) R.drawable.widget_repeat_one else R.drawable.widget_repeat)
                setInt(R.id.widget_repeat, "setImageAlpha", if (repeat != Player.REPEAT_MODE_OFF) 255 else 110)
                setInt(R.id.widget_shuffle, "setImageAlpha", if (shuffle) 255 else 110)
                setImageViewResource(R.id.widget_heart, if (favorite == true) R.drawable.widget_heart_on else R.drawable.widget_heart_white)
                setContentDescription(R.id.widget_heart, if (favorite == true) "Remove from favourites" else "Add to favourites")
                setOnClickPendingIntent(R.id.widget_shuffle, if (live) own(context, SHUFFLE) else open)
                setOnClickPendingIntent(R.id.widget_repeat, if (live) own(context, REPEAT) else open)
                setOnClickPendingIntent(R.id.widget_heart, if (live) own(context, FAVORITE) else open)
            }
            fun sized(plan: WidgetPlan) = build(plan.res).apply { fit(plan, hasHeart = favorite != null) }
            send(context, ids, WidgetPlan::nowPlaying, build = ::sized)
            send(context, controlIds, WidgetPlan::controls, build = ::sized)
            send(context, lyricsIds, WidgetPlan::lyrics) { plan ->
                sized(plan).apply {
                    setLyrics()
                    // The quote card shows the photo itself under a dark shade, like the shared lyrics card.
                    art?.let { setImageViewBitmap(R.id.widget_blur, it) }
                    setTextViewText(R.id.widget_title, title ?: "Lyrics")
                }
            }
            if (vinylIds.isNotEmpty()) {
                val deck = sleeve(art, playing && live)
                send(context, vinylIds, WidgetPlan::vinyl) { plan -> sized(plan).apply { setImageViewBitmap(R.id.widget_disc, deck) } }
            }
        }

        private val PLAY_BUTTONS = intArrayOf(R.id.widget_play, R.id.widget_play_small)

        /** Shows the parts [plan] has room for and hides the rest. */
        private fun RemoteViews.fit(plan: WidgetPlan, hasHeart: Boolean) {
            fun show(id: Int, on: Boolean) = setViewVisibility(id, if (on) View.VISIBLE else View.GONE)
            for (part in WidgetPart.entries) show(part.id, part in plan.parts && (part != WidgetPart.HEART || hasHeart))
            // As many lines as fit whole: on a one-row widget a second one would show sliced in half.
            if (plan.lyricLines > 0) for (id in intArrayOf(R.id.widget_lyric, R.id.widget_lyric_b)) setInt(id, "setMaxLines", plan.lyricLines)
            if (plan.titleSp > 0) setTextViewTextSize(R.id.widget_title, android.util.TypedValue.COMPLEX_UNIT_SP, plan.titleSp)
        }

        /**
         * Moves the seek bars, and nothing else: no cover, no text, so it can run about once a second.
         */
        fun pushProgress(context: Context, positionMs: Long, durationMs: Long) {
            fun bar(res: Int) = RemoteViews(context.packageName, res).apply { setProgress(positionMs, durationMs) }
            send(context, lyricsIds(context), WidgetPlan::lyrics, partial = true) { bar(it.res) }
            send(context, ids(context), WidgetPlan::nowPlaying, partial = true) { bar(it.res) }
            send(context, controlIds(context), WidgetPlan::controls, partial = true) { bar(it.res) }
            send(context, vinylIds(context), WidgetPlan::vinyl, partial = true) { bar(it.res) }
        }

        private fun RemoteViews.setProgress(positionMs: Long, durationMs: Long) =
            setProgressBar(R.id.widget_progress, 1000, if (durationMs > 0) (positionMs * 1000 / durationMs).toInt().coerceIn(0, 1000) else 0, false)

        /**
         * Sends each widget what fits its size. Not Android 12's "all layouts at once" form:
         * that ignores partial updates, so the seek bar would stand still. A resize redraws (onAppWidgetOptionsChanged).
         */
        private fun send(context: Context, ids: IntArray, plan: (Int, Int) -> WidgetPlan, partial: Boolean = false, build: (WidgetPlan) -> RemoteViews) {
            val manager = AppWidgetManager.getInstance(context)
            for (id in ids) {
                val (w, h) = size(context, manager, id)
                val rv = build(plan(w, h))
                if (partial) manager.partiallyUpdateAppWidget(id, rv) else manager.updateAppWidget(id, rv)
            }
        }

        /** Width and height in dp. The launcher reports two sizes: narrow and tall (portrait), wide and short (landscape). */
        internal fun size(context: Context, manager: AppWidgetManager, id: Int): Pair<Int, Int> {
            val wide = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val o = manager.getAppWidgetOptions(id)
            val w = o.getInt(if (wide) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250
            val h = o.getInt(if (wide) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 110
            return w to h
        }

        /** A media-button press sent to the playback service, as a headset button would. */
        private fun mediaKey(context: Context, code: Int): PendingIntent {
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON).setClass(context, PlaybackService::class.java)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code))
            return PendingIntent.getForegroundService(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        private fun own(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context, action.hashCode(), Intent(action).setClass(context, KairosWidget::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun seekTo(context: Context, zone: Int): PendingIntent = PendingIntent.getBroadcast(
            context, zone, Intent(SEEK).setClass(context, KairosWidget::class.java).putExtra(SEEK, (zone + 0.5f) / ZONES),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /**
         * The Vinyl widget's picture: the cover as a record sleeve, with the record half out of it while playing
         * and tucked nearly all the way in when paused. RemoteViews can't spin anything, so sliding out is how it moves.
         */
        private fun sleeve(art: Bitmap?, playing: Boolean): Bitmap {
            val s = 400f
            val out = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
            val cv = Canvas(out)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val r = 186f
            val cx = if (playing) 600f - r - 4f else 268f
            val cy = s / 2f
            p.color = 0xFF0C0C0E.toInt(); cv.drawCircle(cx, cy, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f
            var g = r - 8f
            while (g > r * 0.42f) { p.color = if ((g / 5f).toInt() % 4 == 0) 0xFF34343A.toInt() else 0xFF1C1C20.toInt(); cv.drawCircle(cx, cy, g, p); g -= 5f }
            p.color = 0x40FFFFFF; cv.drawCircle(cx, cy, r - 1f, p) // an edge, so it stands out on a dark album
            p.style = Paint.Style.FILL
            // Light catching the grooves: two faint wedges across from each other.
            p.shader = android.graphics.SweepGradient(cx, cy, intArrayOf(0, 0x3DFFFFFF, 0, 0, 0x3DFFFFFF, 0, 0), floatArrayOf(0f, 0.08f, 0.16f, 0.5f, 0.58f, 0.66f, 1f))
            cv.drawCircle(cx, cy, r - 6f, p); p.shader = null
            val lr = r * 0.36f
            fun picture(box: RectF, path: android.graphics.Path) {
                cv.save(); cv.clipPath(path)
                if (art != null) cv.drawBitmap(art, null, box, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) else cv.drawColor(0xFF3A3B42.toInt())
                cv.restore()
            }
            val label = RectF(cx - lr, cy - lr, cx + lr, cy + lr)
            picture(label, android.graphics.Path().apply { addOval(label, android.graphics.Path.Direction.CW) })
            p.color = 0xFF0C0C0E.toInt(); cv.drawCircle(cx, cy, 9f, p)
            // The sleeve lies over the record, with a soft shadow falling on it.
            p.shader = android.graphics.LinearGradient(s, 0f, s + 26f, 0f, 0x99000000.toInt(), 0, Shader.TileMode.CLAMP)
            cv.save(); cv.clipPath(android.graphics.Path().apply { addCircle(cx, cy, r, android.graphics.Path.Direction.CW) }); cv.drawRect(s, 0f, s + 26f, s, p); cv.restore(); p.shader = null
            val cover = RectF(0f, 0f, s, s)
            picture(cover, android.graphics.Path().apply { addRoundRect(cover, 30f, 30f, android.graphics.Path.Direction.CW) })
            return out
        }

        /** Grown back in small steps (one big step shows the 12 px squares), and a little more colourful: the shade over it dulls it again. */
        private fun blur(src: Bitmap): Bitmap {
            var soft = src.scale(12, 12, filter = true)
            for (px in intArrayOf(18, 27, 40, 60, 90, 135, 240)) soft = soft.scale(px, px, filter = true)
            val out = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
            val paint = Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(1.5f) }) }
            Canvas(out).drawBitmap(soft, 0f, 0f, paint)
            return out
        }

        private fun rounded(src: Bitmap, radius: Float): Bitmap {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
            Canvas(out).drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radius, radius, paint)
            return out
        }
    }
}
