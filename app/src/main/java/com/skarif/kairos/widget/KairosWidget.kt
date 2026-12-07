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
import kotlinx.coroutines.launch

/**
 * Home-screen widget: the song's cover, blurred, fills the card, with the cover, title and
 * controls on top. RemoteViews can't blur, so the blur is made once per song by shrinking the
 * cover to 12 px and stretching it back (smooth scaling smears it); cheap, and no extra library.
 *
 * Resizable from 1x1 to the whole screen: five layouts, and the one that fits the widget's size is
 * shown (see [Layout]). Android 12+ switches between them itself as the widget is resized; older
 * versions get the one that fits the size the launcher reports.
 */
class KairosWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Added to the home screen, or Android asked: show the last known song until playback updates it.
        refresh(context)
    }

    // Heart, shuffle and repeat: the media-button intent has no key for them, so they come here and go
    // to the player through a MediaController (a broadcast works in the background on every version).
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != SHUFFLE && action != REPEAT && action != FAVORITE) return super.onReceive(context, intent)
        val done = goAsync()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            val c = runCatching { future.get() }.getOrNull()
            if (c == null) { done.finish(); return@addListener }
            when (action) {
                SHUFFLE -> c.shuffleModeEnabled = !c.shuffleModeEnabled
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

    // Resized on Android 11 or older: pick the layout for the new size.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        refresh(context)
    }

    /** The five layouts, smallest first, with the smallest size (dp) each one needs. */
    private enum class Layout(val res: Int, val minW: Float, val minH: Float) {
        TINY(R.layout.widget_np_tiny, 40f, 40f), // 1x1, 2x1: cover and play
        SQUARE(R.layout.widget_np_square, 110f, 110f), // 2x2: cover, song, play
        ROW(R.layout.widget_np_row, 180f, 40f), // 4x1: one row with all three buttons
        MEDIUM(R.layout.widget_np_medium, 250f, 110f), // 4x2 (the default): cover beside song and buttons
        LARGE(R.layout.widget_np_large, 180f, 220f), // 3x3 and up: big cover over song and buttons
    }

    companion object {
        const val SHUFFLE = "com.skarif.kairos.widget.SHUFFLE"
        const val REPEAT = "com.skarif.kairos.widget.REPEAT"
        const val FAVORITE = "com.skarif.kairos.widget.FAVORITE"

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

        /**
         * Moves the Lyrics widget to [text] (null = none yet), with [next] under it. Text only, as a
         * partial update: no cover, no layout, so a line change costs one small binder call.
         */
        fun pushLyrics(context: Context, text: String?, next: String?) {
            line = text
            nextLine = next
            val ids = lyricsIds(context)
            if (ids.isEmpty()) return
            val rv = RemoteViews(context.packageName, R.layout.widget_lyrics).apply { setLyrics(flip = true) }
            AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(ids, rv)
        }

        // Which face of the line flipper shows the current line, and the line it shows.
        @Volatile private var face = 0
        @Volatile private var shown: String? = null

        /** [flip]: a new line goes on the hidden face and slides in; otherwise both faces just show it. */
        private fun RemoteViews.setLyrics(flip: Boolean = false) {
            val text = line ?: "\u266A"
            if (flip && text != shown) {
                face = 1 - face
                setTextViewText(if (face == 0) R.id.widget_lyric else R.id.widget_lyric_b, text)
            } else {
                setTextViewText(R.id.widget_lyric, text)
                setTextViewText(R.id.widget_lyric_b, text)
            }
            setDisplayedChild(R.id.widget_lyric_flip, face)
            shown = text
            setTextViewText(R.id.widget_lyric_next, nextLine.orEmpty())
        }

        /** True when at least one widget is on the home screen (skip the work otherwise). */
        fun active(context: Context) = ids(context).isNotEmpty() || controlIds(context).isNotEmpty() || lyricsActive(context) || vinylIds(context).isNotEmpty()

        /** Called by the playback service when the song or play state changes. */
        /**
         * [live] = the playback service is running, so the buttons can control it directly. When it
         * isn't (app closed), they open Kairos instead: starting the service from a widget with an
         * empty player would have nothing to play, and Android would stop it with an error.
         */
        /** Redraws with the last known song, play state and cover (added, resized, or Android asked). */
        fun refresh(context: Context) {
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
            // 320 px: the large layout shows it across most of the widget.
            val file = File(context.filesDir, "widget_cover.png")
            val art = cover?.scale(320, 320)?.also { bmp -> runCatching { file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
                // The saved cover only when the app isn't running; while it plays, a song with no cover shows none
                // (not the last song's).
                ?: if (!live) runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() else null
            val blurred = art?.let { blur(it) }
            val roundedArt = art?.let { rounded(it, 40f) }
            fun build(res: Int) = RemoteViews(context.packageName, res).apply {
                setTextViewText(R.id.widget_title, title ?: "Kairos Music")
                setTextViewText(R.id.widget_artist, artist ?: "Tap play to start")
                setImageViewResource(R.id.widget_play, if (playing) R.drawable.widget_pause else R.drawable.widget_play)
                setContentDescription(R.id.widget_play, if (playing) "Pause" else "Play")
                if (art != null) {
                    setImageViewBitmap(R.id.widget_blur, blurred)
                    setImageViewBitmap(R.id.widget_cover, roundedArt)
                } else {
                    setImageViewResource(R.id.widget_cover, R.drawable.ic_launcher_foreground)
                }
                val open = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                setOnClickPendingIntent(R.id.widget_prev, if (live) mediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) else open)
                setOnClickPendingIntent(R.id.widget_play, if (live) mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) else open)
                setOnClickPendingIntent(R.id.widget_next, if (live) mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) else open)
                setOnClickPendingIntent(R.id.widget_root, open)
                // Layouts without a view simply ignore the calls for it.
                setChronometer(R.id.widget_time, SystemClock.elapsedRealtime() - positionMs, null, playing && live)
                setTextViewText(R.id.widget_duration, if (durationMs > 0) DateUtils.formatElapsedTime(durationMs / 1000) else "")
                setImageViewResource(R.id.widget_repeat, if (repeat == Player.REPEAT_MODE_ONE) R.drawable.widget_repeat_one else R.drawable.widget_repeat)
                setInt(R.id.widget_repeat, "setImageAlpha", if (repeat != Player.REPEAT_MODE_OFF) 255 else 110)
                setInt(R.id.widget_shuffle, "setImageAlpha", if (shuffle) 255 else 110)
                setViewVisibility(R.id.widget_heart, if (favorite == null) View.GONE else View.VISIBLE)
                setImageViewResource(R.id.widget_heart, if (favorite == true) R.drawable.widget_heart_on else R.drawable.widget_heart)
                setContentDescription(R.id.widget_heart, if (favorite == true) "Remove from favourites" else "Add to favourites")
                setOnClickPendingIntent(R.id.widget_shuffle, if (live) own(context, SHUFFLE) else open)
                setOnClickPendingIntent(R.id.widget_repeat, if (live) own(context, REPEAT) else open)
                setOnClickPendingIntent(R.id.widget_heart, if (live) own(context, FAVORITE) else open)
            }
            fun build(layout: Layout) = build(layout.res)
            val manager = AppWidgetManager.getInstance(context)
            if (controlIds.isNotEmpty()) manager.updateAppWidget(controlIds, build(R.layout.widget_controls))
            if (lyricsIds.isNotEmpty()) manager.updateAppWidget(lyricsIds, build(R.layout.widget_lyrics).apply {
                setLyrics()
                // The quote card shows the photo, only softly blurred (the shared blur is too smeared for it).
                art?.let { setImageViewBitmap(R.id.widget_blur, it.scale(48, 48, filter = true).scale(320, 320, filter = true)) }
                setTextViewText(R.id.widget_title, title ?: "Lyrics")
            })
            if (vinylIds.isNotEmpty()) {
                val deck = turntable(art, playing && live)
                fun vinyl(res: Int) = build(res).apply {
                    setImageViewBitmap(R.id.widget_disc, deck)
                    // The square layout has one line: "Artist - Song", like a record sleeve.
                    if (res == R.layout.widget_vinyl_square) setTextViewText(R.id.widget_title, listOfNotNull(artist, title).joinToString(" - ").ifEmpty { "Kairos Music" })
                }
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    manager.updateAppWidget(vinylIds, RemoteViews(mapOf(
                        android.util.SizeF(110f, 110f) to vinyl(R.layout.widget_vinyl_square),
                        android.util.SizeF(230f, 100f) to vinyl(R.layout.widget_vinyl),
                    )))
                } else for (id in vinylIds) {
                    val w = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                    manager.updateAppWidget(id, vinyl(if (w >= 230) R.layout.widget_vinyl else R.layout.widget_vinyl_square))
                }
            }
            if (ids.isEmpty()) return
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                // Android picks the largest layout that fits, live, while the widget is resized.
                val sized = Layout.entries.associate { android.util.SizeF(it.minW, it.minH) to build(it) }
                manager.updateAppWidget(ids, RemoteViews(sized))
            } else {
                // Older Android: the size the launcher reports (narrowest width, tallest height in portrait).
                for (id in ids) {
                    val o = manager.getAppWidgetOptions(id)
                    val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).toFloat()
                    val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).toFloat()
                    manager.updateAppWidget(id, build(pick(w, h)))
                }
            }
        }

        /** The largest layout that fits [w] x [h] dp (by area), the same rule Android 12+ uses. */
        private fun pick(w: Float, h: Float): Layout =
            Layout.entries.filter { w >= it.minW && h >= it.minH }.maxByOrNull { it.minW * it.minH } ?: Layout.TINY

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

        /**
         * The Vinyl widget's turntable: a black record with fine grooves and a sheen, the cover as its round
         * label, and a tonearm that rests beside it when paused and lies on the record while playing.
         * RemoteViews can't spin anything, so the record stands still.
         */
        private fun turntable(art: Bitmap?, playing: Boolean): Bitmap {
            val w = 420; val h = 360
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val cv = Canvas(out)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val cx = 180f; val cy = 180f; val r = 172f
            p.color = 0x33000000; cv.drawCircle(cx + 3f, cy + 5f, r, p) // soft drop shadow
            p.color = 0xFF111113.toInt(); cv.drawCircle(cx, cy, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f
            var g = r - 10f
            while (g > r * 0.40f) {
                p.color = if (((g / 6f).toInt()) % 3 == 0) 0xFF2A2A2E.toInt() else 0xFF1B1B1E.toInt()
                cv.drawCircle(cx, cy, g, p); g -= 4.5f
            }
            p.style = Paint.Style.FILL
            // Light catching the grooves: two faint wedges across from each other.
            p.shader = android.graphics.SweepGradient(cx, cy, intArrayOf(0, 0x22FFFFFF, 0, 0, 0x22FFFFFF, 0, 0), floatArrayOf(0f, 0.08f, 0.16f, 0.5f, 0.58f, 0.66f, 1f))
            cv.drawCircle(cx, cy, r - 6f, p); p.shader = null
            val lr = r * 0.36f
            val label = RectF(cx - lr, cy - lr, cx + lr, cy + lr)
            if (art != null) {
                cv.save(); cv.clipPath(android.graphics.Path().apply { addOval(label, android.graphics.Path.Direction.CW) })
                cv.drawBitmap(art, null, label, Paint(Paint.FILTER_BITMAP_FLAG)); cv.restore()
            } else { p.color = 0xFFF4F4F2.toInt(); cv.drawCircle(cx, cy, lr, p) }
            p.color = 0xFFD9DADD.toInt(); cv.drawCircle(cx, cy, 7f, p) // spindle
            // Tonearm: pivot top right, swung onto the record while playing.
            val px = 380f; val py = 52f
            p.color = 0xFFB9BCC2.toInt(); cv.drawCircle(px, py, 26f, p)
            p.color = 0xFF7E8187.toInt(); cv.drawCircle(px, py, 10f, p)
            cv.save(); cv.rotate(if (playing) 22f else 0f, px, py)
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 9f; p.color = 0xFF9A9DA3.toInt()
            cv.drawPath(android.graphics.Path().apply { moveTo(px, py); lineTo(px, py + 200f); lineTo(px - 26f, py + 244f) }, p)
            p.style = Paint.Style.FILL; p.color = 0xFF2A2B2E.toInt()
            cv.save(); cv.rotate(30f, px - 30f, py + 254f)
            cv.drawRoundRect(RectF(px - 44f, py + 236f, px - 16f, py + 276f), 5f, 5f, p)
            cv.restore(); cv.restore()
            return out
        }

        private fun blur(src: Bitmap): Bitmap = src.scale(12, 12, filter = true).scale(240, 240, filter = true)

        private fun rounded(src: Bitmap, radius: Float): Bitmap {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
            Canvas(out).drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radius, radius, paint)
            return out
        }
    }
}
