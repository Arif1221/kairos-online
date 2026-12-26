package com.skarif.kairos.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.skarif.kairos.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A widget can be dragged to any size: at none of them may a button be squeezed, a part cut off or a title shrink to nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w400dp-h800dp-mdpi")
class WidgetSizesTest {
    private val ctx = ApplicationProvider.getApplicationContext<Application>()
    private val manager = AppWidgetManager.getInstance(ctx)
    private val art = Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888)

    private fun problems(root: View): List<String> {
        val out = ArrayList<String>()
        fun walk(v: View, x: Int, y: Int) {
            if (v.visibility != View.VISIBLE || v.id == R.id.widget_zones) return
            val name = if (v.id == View.NO_ID) v.javaClass.simpleName else ctx.resources.getResourceEntryName(v.id)
            if (x < 0 || y < 0 || x + v.width > root.width || y + v.height > root.height) out += "$name is cut off"
            if (v is ViewGroup) for (i in 0 until v.childCount) v.getChildAt(i).let { walk(it, x + it.left, y + it.top) }
            else if (v is ImageView && v.isClickable && (v.width < 24 || v.height < 36)) out += "$name is squeezed to ${v.width}x${v.height}"
            else if (v is TextView && v.id == R.id.widget_title && v.width < 60) out += "title has only ${v.width} dp"
            if ((v.id == R.id.widget_lyric || v.id == R.id.widget_lyric_b) && v.height < 14) out += "the line has only ${v.height} dp"
            if ((v.id == R.id.widget_play || v.id == R.id.widget_play_small) && v.width != v.height) out += "$name isn't round: ${v.width}x${v.height}"
        }
        walk(root, 0, 0)
        return out
    }

    private val music = { _: Int, _: Int, _: Int -> KairosWidget.push(ctx, "Thinking out Loud", "Ed Sheeran", art, playing = false, live = true, positionMs = 141_000, durationMs = 282_000, favorite = true) }

    private fun check(cls: Class<out android.appwidget.AppWidgetProvider>, minW: Int, minH: Int, draw: (Int, Int, Int) -> Unit = music) {
        val id = shadowOf(manager).createWidget(cls, R.layout.widget_lyrics)
        val bad = ArrayList<String>()
        for (w in minW..720 step 20) {
            // Each size draws new pictures, held outside the Java heap: left alone they add up to gigabytes.
            System.gc(); System.runFinalization()
            for (h in minH..720 step 20) {
            manager.updateAppWidgetOptions(id, Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
            })
            draw(id, w, h)
            val v = shadowOf(manager).getViewFor(id)
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, w, h)
            problems(v).forEach { bad += "${w}x$h: $it" }
            }
        }
        assertEquals("${bad.size} problems, first: ${bad.filterIndexed { i, _ -> i % (bad.size / 14 + 1) == 0 }}", 0, bad.size)
    }

    @Test fun nowPlaying() = check(KairosWidget::class.java, 40, 40)
    @Test fun controls() = check(KairosControlsWidget::class.java, 110, 40)
    @Test fun lyrics() {
        KairosWidget.pushLyrics(ctx, "When your legs don't work like they used to before", "And I can't sweep you off of your feet")
        check(KairosLyricsWidget::class.java, 110, 40)
    }
    @Test fun zen() = check(KairosZenWidget::class.java, 110, 60) { id, w, h ->
        val state = com.skarif.kairos.playback.ZenState(on = true).timer(45, android.os.SystemClock.elapsedRealtime()).copy(going = true)
        manager.updateAppWidget(id, KairosZenWidget.build(ctx, state, com.skarif.kairos.data.Settings(zenMood = "Winter cabin"), w, h, null))
    }

    @Test fun nextPlaceGoesRoundThemAll() {
        val seen = generateSequence(com.skarif.kairos.data.Settings(), KairosZenWidget::nextPlace).take(com.skarif.kairos.ui.screens.ZEN_MOODS.size + 1).map { it.zenMood }.toList()
        assertEquals(com.skarif.kairos.ui.screens.ZEN_MOODS.size, seen.toSet().size)
        assertEquals(seen.first(), seen.last())
    }

    @Test fun vinyl() = check(KairosVinylWidget::class.java, 110, 40)
}
