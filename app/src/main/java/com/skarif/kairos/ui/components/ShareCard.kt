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
        /** Lyrics: a frosted quote card on the blurred cover (see drawLyricsCard). */
        lyrics: Boolean = false,
        /** The app's template: the card is drawn in its look (Kairos dark blur, Meadow milky light, Midnight black glow, Mono flat paper). */
        template: com.skarif.kairos.data.AppTemplate = com.skarif.kairos.data.AppTemplate.KAIROS,
        /** Lyrics: where the first shared line starts, shown in the card's corner (null = the app's name). */
        timeMs: Long? = null,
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
            // Raised to 512 px and smoothed there, so a 1080 px card shows no blocks or bands.
            val blurred = smoothedUp(blurredTiny(cover, side = BLUR_STILL_SIDE, radius = BLUR_STILL_RADIUS), 512).asAndroidBitmap()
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
        if (lyrics) {
            drawLyricsCard(cv, font, cover, accent, headline, title, subtitle, timeMs, light = t == com.skarif.kairos.data.AppTemplate.MEADOW || t == com.skarif.kairos.data.AppTemplate.MONO)
            return out
        }
        // Accent bar and kicker.
        cv.drawRoundRect(RectF(pad, 150f, pad + 96f, 162f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(font, Typeface.BOLD); color = soft(0xE6); textSize = 34f; letterSpacing = 0.12f
        }
        cv.drawText(kicker.uppercase(), pad, 230f, small)

        drawHeadline(cv, font, headline, pad)

        // Footer: cover thumbnail, title and subtitle, and the app's name.
        drawFooter(cv, font, cover, accent, title, subtitle, pad)
        return out
    }

    /**
     * Lyrics: a quote card floating on the blurred cover, the card itself filled with the lightly
     * softened photo under a dark shade. A small soft quote mark, the lines in medium type (each lyric
     * line its own block), and the song along the card's foot: cover, title, artist, and the time the
     * line is sung (the app's name when there is none).
     */
    private fun drawLyricsCard(
        cv: Canvas, font: Typeface, cover: Bitmap?, accent: Int, text: String, title: String, subtitle: String, timeMs: Long?, light: Boolean,
    ) {
        val margin = 72f
        val inner = 68f
        val cardW = W - 2 * margin
        val boxW = (cardW - 2 * inner).toInt()
        val quoteH = 76f
        val footH = 112f
        val footGap = 72f
        val maxTextH = H - 2 * margin - 2 * inner - quoteH - footGap - footH - 120f
        val semi = runCatching { Typeface.create(font, 600, false) }.getOrDefault(Typeface.create(font, Typeface.BOLD))
        val medium = runCatching { Typeface.create(font, 500, false) }.getOrDefault(font)
        // Semibold, like the reference quote card: medium looked thin over a photo.
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = semi; color = fg; letterSpacing = -0.015f }
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }
        var size = 84f
        var layouts: List<StaticLayout>
        var gap: Float
        var textH: Float
        do {
            paint.textSize = size
            // The lines read as one quote, not a list: only a small step between lyric lines.
            gap = size * 0.14f
            layouts = lines.map { line ->
                StaticLayout.Builder.obtain(line, 0, line.length, paint, boxW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.08f).setMaxLines(4)
                    .setEllipsize(TextUtils.TruncateAt.END).build()
            }
            textH = layouts.sumOf { it.height }.toFloat() + gap * (layouts.size - 1)
            size -= 3f
        } while (textH > maxTextH && size > 36f)
        val cardH = inner * 2 + quoteH + textH + footGap + footH
        val top = (H - cardH) / 2f
        val card = RectF(margin, top, W - margin, top + cardH)
        val radius = if (corner < 10f) corner else 56f
        val clip = Path().apply { addRoundRect(card, radius, radius, Path.Direction.CW) }
        if (cover != null && !light) {
            // The card is the photo: the cover only lightly softened (the page behind is the heavy blur),
            // under a dark shade that deepens toward the song line.
            cv.save(); cv.clipPath(clip)
            val s = minOf(cover.width, cover.height)
            val src = Bitmap.createBitmap(cover, (cover.width - s) / 2, (cover.height - s) / 2, s, s)
            // Lightly softened but smooth: a small blur raised to 720 px and smoothed there (scaling a
            // 96 px copy straight up showed its pixels as blocks).
            val soft = smoothedUp(blurredTiny(src, side = 140, radius = 1), 720).asAndroidBitmap()
            val side = maxOf(card.width(), card.height())
            val dst = RectF(card.centerX() - side / 2, card.centerY() - side / 2, card.centerX() + side / 2, card.centerY() + side / 2)
            cv.drawBitmap(soft, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            cv.drawRect(card, Paint().apply { shader = LinearGradient(0f, card.top, 0f, card.bottom, 0x66000000, 0xA6000000.toInt(), Shader.TileMode.CLAMP) })
            cv.restore()
        } else {
            // No cover, or a light look: a frosted panel instead.
            cv.drawRoundRect(card, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (light) 0xB3FFFFFF.toInt() else 0x40000000 })
        }
        cv.drawRoundRect(card, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = if (light) 0x1F000000 else 0x29FFFFFF
        })

        val quote = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = semi; color = soft(0x73); textSize = 120f }
        cv.drawText("“", card.left + inner - 4f, card.top + inner + 84f, quote)
        cv.save()
        cv.translate(card.left + inner, card.top + inner + quoteH)
        layouts.forEach { l -> l.draw(cv); cv.translate(0f, l.height + gap) }
        cv.restore()

        // The foot: the song, like the line under a quote.
        val fy = card.bottom - inner - footH
        val thumb = footH
        if (cover != null) {
            val r = RectF(card.left + inner, fy, card.left + inner + thumb, fy + thumb)
            cv.save()
            cv.clipPath(Path().apply { addRoundRect(r, minOf(corner, 22f), minOf(corner, 22f), Path.Direction.CW) })
            val s = minOf(cover.width, cover.height)
            cv.drawBitmap(cover, Rect((cover.width - s) / 2, (cover.height - s) / 2, (cover.width + s) / 2, (cover.height + s) / 2), r, Paint(Paint.FILTER_BITMAP_FLAG))
            cv.restore()
        }
        val tx = if (cover != null) card.left + inner + thumb + 30f else card.left + inner
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = medium; textSize = 40f; color = fg }
        val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; color = soft(0x99); textSize = 34f }
        // The corner: when the line is sung, as a player shows it; the app's name when there's no time.
        val stamp = timeMs?.let { android.text.format.DateUtils.formatElapsedTime(it / 1000) }
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (stamp != null) font else semi; color = if (stamp != null) soft(0xCC) else accent; textSize = 36f
            fontFeatureSettings = "tnum"
        }
        val label = stamp ?: "Kairos"
        val brandW = brand.measureText(label)
        val maxTextW = card.right - inner - brandW - 32f - tx
        cv.drawText(ellipsize(title, name, maxTextW), tx, fy + 50f, name)
        cv.drawText(ellipsize(subtitle, sub, maxTextW), tx, fy + 96f, sub)
        cv.drawText(label, card.right - inner - brandW, fy + 70f, brand)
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
        shareFile(context, file, "image/png")
    }

    /** A fresh file in the share folder (emptied first: only the latest card or video is kept). */
    fun newShareFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60))
    }

    /** Opens the system share sheet for [file], which must be in the share folder. */
    fun shareFile(context: Context, file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            // Lets the share sheet show a preview of the card or video.
            clipData = android.content.ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share"))
    }
}
