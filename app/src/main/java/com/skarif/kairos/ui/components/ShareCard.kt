package com.skarif.kairos.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.skarif.kairos.R
import java.io.File
import android.text.TextUtils

/**
 * Shareable images (a lyric line, a Wrapped card), drawn with plain android.graphics: no extra
 * library, no off-screen Compose. 1080 x 1350 (Instagram's 4:5), the cover blurred behind,
 * the album colour as an accent, the Urbanist type of the app.
 */
object ShareCard {
    private const val W = 1080
    private const val H = 1350

    /**
     * @param headline the big text (a lyric line, "126 hours"). Long text gets smaller to fit.
     * @param kicker small caps above it ("LYRICS", "YOUR NOVEMBER").
     */
    fun render(
        context: Context,
        cover: Bitmap?,
        accent: Int,
        kicker: String,
        headline: String,
        title: String,
        subtitle: String,
        /** Lyrics: the lines sit in a frosted panel under a big quote mark, with a soft glow. */
        lyrics: Boolean = false,
        /** The app's template: the card is drawn in its look (Kairos dark blur, Meadow milky light, Midnight black glow, Mono flat paper). */
        template: com.skarif.kairos.data.AppTemplate = com.skarif.kairos.data.AppTemplate.KAIROS,
    ): Bitmap {
        val t = template
        fg = when (t) { com.skarif.kairos.data.AppTemplate.MEADOW -> 0xFF161915.toInt(); com.skarif.kairos.data.AppTemplate.MONO -> 0xFF111111.toInt(); else -> 0xFFFFFFFF.toInt() }
        corner = if (t == com.skarif.kairos.data.AppTemplate.MONO) 4f else 26f
        @Suppress("NAME_SHADOWING")
        val accent = if (t == com.skarif.kairos.data.AppTemplate.MONO) fg else accent
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val font = runCatching { ResourcesCompat.getFont(context, R.font.urbanist) }.getOrNull() ?: Typeface.DEFAULT

        // Background: the cover, blurred (same blur as the app's backdrop), darkened toward the bottom.
        // Mono: flat paper. Midnight: black with the album colour glowing from the top. Meadow: the blur under a milky wash.
        cv.drawColor(when (t) { com.skarif.kairos.data.AppTemplate.MONO -> 0xFFEEEEEE.toInt(); com.skarif.kairos.data.AppTemplate.MIDNIGHT -> 0xFF000000.toInt(); else -> 0xFF111112.toInt() })
        if (t == com.skarif.kairos.data.AppTemplate.MIDNIGHT) {
            cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
                shader = RadialGradient(W / 2f, 0f, H * 0.7f, (accent and 0x00FFFFFF) or 0x8C000000.toInt(), 0, Shader.TileMode.CLAMP)
            })
        } else if (cover != null && t != com.skarif.kairos.data.AppTemplate.MONO) {
            val blurred = blurredTiny(cover, side = BLUR_STILL_SIDE, radius = BLUR_STILL_RADIUS).asAndroidBitmap()
            val side = maxOf(W, H) * 1.2f
            val dst = RectF((W - side) / 2, (H - side) / 2, (W + side) / 2, (H + side) / 2)
            cv.drawBitmap(blurred, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        if (t == com.skarif.kairos.data.AppTemplate.KAIROS) cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0x33000000, 0xCC000000.toInt(), Shader.TileMode.CLAMP)
        })
        if (t == com.skarif.kairos.data.AppTemplate.MEADOW) cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0x80F2F4EE.toInt(), 0xE6F2F4EE.toInt(), Shader.TileMode.CLAMP)
        })

        val pad = 84f
        // Accent bar and kicker.
        cv.drawRoundRect(RectF(pad, 150f, pad + 96f, 162f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(font, Typeface.BOLD); color = soft(0xE6); textSize = 34f; letterSpacing = 0.12f
        }
        cv.drawText(kicker.uppercase(), pad, 230f, small)

        if (lyrics) drawLyrics(cv, font, accent, headline, pad) else drawHeadline(cv, font, headline, pad)

        // Footer: cover thumbnail, title and subtitle, and the app's name.
        drawFooter(cv, font, cover, accent, title, subtitle, pad)
        return out
    }

    /**
     * Lyrics: straight on the blurred cover (no panel over it), a big quote mark in the album colour
     * and the lines in heavy type with a soft white glow, each line on its own row, centred in the
     * middle block.
     */
    private fun drawLyrics(cv: Canvas, font: Typeface, accent: Int, text: String, pad: Float) {
        val top = 290f
        val bottom = H - pad - 132f - 64f
        val inner = 64f
        val boxW = (W - 2 * pad - 2 * inner).toInt()
        val quoteH = 118f
        val maxTextH = (bottom - top - 2 * inner - quoteH).toInt()
        val heavy = runCatching { Typeface.create(font, 800, false) }.getOrDefault(Typeface.create(font, Typeface.BOLD))
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = heavy; color = fg; letterSpacing = -0.01f
            if (fg == 0xFFFFFFFF.toInt()) setShadowLayer(26f, 0f, 0f, 0x59FFFFFF)
        }
        // Each lyric line is its own block: a wrapped line sits tight, the next lyric line clearly
        // apart, so the card reads line by line instead of as one paragraph.
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }
        var size = 92f
        var layouts: List<StaticLayout>
        var gap: Float
        var textH: Float
        do {
            paint.textSize = size
            gap = size * 0.42f
            layouts = lines.map { line ->
                StaticLayout.Builder.obtain(line, 0, line.length, paint, boxW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.04f).setMaxLines(4)
                    .setEllipsize(TextUtils.TruncateAt.END).build()
            }
            textH = layouts.sumOf { it.height }.toFloat() + gap * (layouts.size - 1)
            size -= 4f
        } while (textH > maxTextH && size > 38f)
        val panelH = inner * 2 + quoteH + textH
        val panelTop = top + (bottom - top - panelH) / 2f
        val panel = RectF(pad, panelTop, W - pad, panelTop + panelH)
        // No panel: the blurred cover stays untouched behind the lines.
        // The quote mark, in the album colour.
        val quote = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = heavy; color = accent; textSize = 220f }
        cv.drawText("\u201C", panel.left + inner - 8f, panel.top + inner + 150f, quote)
        cv.save()
        cv.translate(panel.left + inner, panel.top + inner + quoteH)
        layouts.forEach { l -> l.draw(cv); cv.translate(0f, l.height + gap) }
        cv.restore()
    }

    private fun drawHeadline(cv: Canvas, font: Typeface, headline: String, pad: Float) {
        // Headline: as big as fits in the middle block.
        val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); color = fg }
        val boxW = (W - 2 * pad).toInt()
        val boxH = 640
        var size = 104f
        var layout: StaticLayout
        do {
            big.textSize = size
            layout = StaticLayout.Builder.obtain(headline, 0, headline.length, big, boxW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.08f).setMaxLines(9).build()
            size -= 6f
        } while (layout.height > boxH && size > 40f)
        cv.save()
        cv.translate(pad, 300f + (boxH - layout.height) / 2f)
        layout.draw(cv)
        cv.restore()
    }

    private fun drawFooter(cv: Canvas, font: Typeface, cover: Bitmap?, accent: Int, title: String, subtitle: String, pad: Float) {
        val thumb = 132f
        val ty = H - pad - thumb
        if (cover != null) {
            val r = RectF(pad, ty, pad + thumb, ty + thumb)
            cv.save()
            cv.clipPath(Path().apply { addRoundRect(r, corner, corner, Path.Direction.CW) })
            val s = minOf(cover.width, cover.height)
            cv.drawBitmap(cover, Rect((cover.width - s) / 2, (cover.height - s) / 2, (cover.width + s) / 2, (cover.height + s) / 2), r, Paint(Paint.FILTER_BITMAP_FLAG))
            cv.restore()
        }
        val tx = if (cover != null) pad + thumb + 32f else pad
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); textSize = 44f; color = fg }
        val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; color = soft(0xB3); textSize = 34f }
        val maxTextW = W - pad - tx - 180f
        cv.drawText(ellipsize(title, name, maxTextW), tx, ty + 58f, name)
        cv.drawText(ellipsize(subtitle, sub, maxTextW), tx, ty + 108f, sub)
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(font, Typeface.BOLD); color = accent; textSize = 38f }
        cv.drawText("Kairos", W - pad - brand.measureText("Kairos"), ty + 108f, brand)
    }

    // The text colour of the card being drawn (set by render; drawing is on one thread).
    private var fg = 0xFFFFFFFF.toInt()
    private var corner = 26f
    private fun soft(alpha: Int) = (fg and 0x00FFFFFF) or (alpha shl 24)

    private fun ellipsize(text: String, paint: TextPaint, width: Float): String =
        TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END).toString()

    /** Saves [bmp] to the app's share folder and opens the system share sheet. */
    fun share(context: Context, bmp: Bitmap, fileName: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        // Only ever keep the latest card.
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60) + ".png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share"))
    }
}
