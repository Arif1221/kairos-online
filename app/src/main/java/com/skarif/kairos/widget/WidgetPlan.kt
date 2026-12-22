package com.skarif.kairos.widget

import com.skarif.kairos.R
import com.skarif.kairos.widget.WidgetPart.*

/** A part of a widget that is shown only when there is room for it. */
enum class WidgetPart(val id: Int) {
    TITLE(R.id.widget_title), ARTIST(R.id.widget_artist), HEART(R.id.widget_heart),
    SEEK(R.id.widget_seek), TIMES(R.id.widget_times),
    /** The row with play in the middle. Without it, [PLAY_SMALL] sits beside the title. */
    CONTROLS(R.id.widget_controls), PLAY_SMALL(R.id.widget_play_small),
    /** Lyrics only: the quote mark, the line after this one, and the row with the song and buttons. */
    QUOTE(R.id.widget_quote), NEXT_LINE(R.id.widget_lyric_next), FOOTER(R.id.widget_footer), COVER(R.id.widget_cover_box),
    PREV(R.id.widget_prev), NEXT(R.id.widget_next), SHUFFLE(R.id.widget_shuffle), REPEAT(R.id.widget_repeat),
}

/**
 * What a widget shows at a size: its layout and the parts that fit. The launcher can make a widget any
 * size, so nothing is fixed: parts drop out, least needed first, before a button is squeezed or a title
 * is cut to two letters.
 */
data class WidgetPlan(val res: Int, val parts: Set<WidgetPart>, val titleSp: Float = 0f, val lyricLines: Int = 0) {
    companion object {
        private val MODES = setOf(SHUFFLE, REPEAT)
        private val SKIPS = setOf(PREV, NEXT)

        /** Sizes in dp. */
        fun nowPlaying(w: Int, h: Int): WidgetPlan = when {
            // Too small for words beside a picture.
            h < 100 && w < h + 122 || w < 110 -> WidgetPlan(R.layout.widget_np_tiny, emptySet())
            h < 100 -> bar(w, h)
            w >= h * 1.85f -> wide(R.layout.widget_np_wide, w - h - 28, h)
            else -> poster(R.layout.widget_np_poster, w, h, picture = 0)
        }

        fun vinyl(w: Int, h: Int): WidgetPlan =
            // Some home screens go below the smallest size asked for: no room for a record, so a plain row.
            if (h < 110) nowPlaying(w, h) else
            // The picture is one and a half times as wide as it is high.
            if (w >= (h - 24) * 1.5f + 150) wide(R.layout.widget_vinyl_wide, w - ((h - 24) * 1.5f).toInt() - 38, h - 24)
            else poster(R.layout.widget_vinyl, w, h, picture = 70)

        fun controls(w: Int, h: Int): WidgetPlan {
            val parts = buildSet {
                add(CONTROLS)
                if (w >= 150) addAll(SKIPS)
                if (w >= 240) addAll(MODES)
                if (h >= 96) add(TITLE)
                if (h >= 120) add(SEEK)
            }
            return WidgetPlan(if (h < 60) R.layout.widget_controls_low else R.layout.widget_controls, parts, if (h >= 150) 18f else 15f)
        }

        /** The line being sung always has the most room; what's around it comes in as the widget grows. */
        fun lyrics(w: Int, h: Int): WidgetPlan {
            val large = w >= 280 && h >= 270
            val parts = buildSet {
                if (h >= 118 && w >= 150) {
                    add(FOOTER); add(TITLE); add(ARTIST)
                    if (w >= 200) add(NEXT)
                    if (w >= 245) add(PREV)
                    if (w >= 292) add(COVER)
                    if (w >= 380) add(TIMES)
                }
                if (h >= 160) add(SEEK)
                if (h >= 195) add(NEXT_LINE)
                if (h >= 240) add(QUOTE)
            }
            return WidgetPlan(if (large) R.layout.widget_lyrics_large else R.layout.widget_lyrics, parts, if (large) 15f else 13f, lyricLines = if (h < 68) 1 else if (large) 6 else 4)
        }

        /** One row: words first, then Next, Previous and the heart as the row gets longer. */
        private fun bar(w: Int, h: Int): WidgetPlan {
            val room = w - h - 12 - 48 - 10 // cover, margin, play, end
            val parts = buildSet {
                add(TITLE)
                if (h >= 52) add(ARTIST)
                if (room >= 80 + 40) add(NEXT)
                if (room >= 90 + 80) add(PREV)
                if (room >= 120 + 120) add(HEART)
            }
            return WidgetPlan(R.layout.widget_np_bar, parts, 15f)
        }

        /** The words and buttons beside a picture, in [room] by [h] dp. */
        private fun wide(res: Int, room: Int, h: Int): WidgetPlan {
            val parts = buildSet {
                add(TITLE); add(ARTIST); add(CONTROLS)
                if (room >= 110) addAll(SKIPS)
                if (room >= 215) addAll(MODES)
                if (room >= 150) add(HEART)
                if (h >= 126) add(SEEK)
                if (h >= 148) add(TIMES)
            }
            return WidgetPlan(res, parts, if (room >= 190 && h >= 148) 18f else 16f)
        }

        /** Words and buttons under (or on the foot of) a picture that keeps at least [picture] dp. */
        private fun poster(res: Int, w: Int, h: Int, picture: Int): WidgetPlan {
            val left = h - 28 - picture
            val full = w >= 170 && left >= 150
            val parts = buildSet {
                add(TITLE); add(ARTIST)
                if (full) {
                    add(SEEK); add(CONTROLS); addAll(SKIPS)
                    if (left >= 168) add(TIMES)
                    if (w >= 240) addAll(MODES)
                    if (w >= 190) add(HEART)
                } else if (w < 150) {
                    // Too narrow for play beside the words: it goes under them, or stands alone.
                    if (left >= 100) add(CONTROLS) else { clear(); add(PLAY_SMALL) }
                } else {
                    add(PLAY_SMALL)
                    if (left >= 100) add(SEEK)
                    if (w >= 230) add(HEART)
                }
            }
            return WidgetPlan(res, parts, if (w >= 300 && h >= 300) 24f else if (full) 19f else 15f)
        }
    }
}
