package com.skarif.kairos.ui.screens

import android.provider.Settings as SystemSettings
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.LyricsAlign
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.lyrics.KineticType
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** One line set as kinetic type: each word measured, placed, and timed. */
private class Block(
    val startMs: Long,
    val words: List<KineticType.Word>,
    val layouts: List<TextLayoutResult>,
    val place: KineticType.Placement,
    val key: Int,
    val rtl: Boolean,
    /** Shrinks a block taller than the space, so a long line still fits. */
    val fit: Float,
    val scene: KineticType.Scene,
    /** Backing vocals: set smaller and softer. */
    val soft: Boolean,
)

/** The block on screen and the one before it, which is still leaving. Plain fields: only drawing reads them. */
private class Shown { var cur: Block? = null; var prev: Block? = null }

/**
 * Lyrics as a lyric video: only the line being sung, set big, each word popping in on its own beat
 * (word times when the file has them, otherwise spread evenly over the line). The longest word is the
 * key word: set biggest and heaviest on a block of the theme's ink, which wipes in under it, a little
 * tilted. Filler words are small. Every line gets its own framing and exit (see [KineticType.scene]),
 * the block slowly pushes in while it is sung, and in a break the next line waits faintly.
 *
 * The position is read only while drawing, so the page recomposes once per line, not every frame.
 */
@Composable
internal fun KineticLyrics(vm: MainViewModel, lyrics: Lyrics, offsetMs: Long, position: State<Long>) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val look = settings.look
    val ctx = LocalContext.current
    // Still, line animations off, or the phone's "remove animations": words appear on their beat without moving.
    val systemStill = remember {
        runCatching { SystemSettings.Global.getFloat(ctx.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val motion = look.lyricsAnimations && settings.seekMotion != SeekMotion.STILL && !systemStill
    val current by remember(lyrics, offsetMs) { derivedStateOf { lyrics.indexAt(position.value - offsetMs) } }
    val tpl = P.style.template
    val c = P.colors
    val ink = Ink(c.text, c.ink, c.inkFg, underline = tpl == AppTemplate.MIDNIGHT, square = tpl == AppTemplate.MONO)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shown = remember(lyrics) { Shown() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = with(density) { 28.dp.toPx() }
        val maxW = (constraints.maxWidth - 2 * pad).coerceAtLeast(1f)
        val maxH = constraints.maxHeight * 0.66f
        val base = 40.sp * look.lyricsScale
        fun build(index: Int): Block? {
            val line = lyrics.lines.getOrNull(index) ?: return null
            val end = lyrics.lines.getOrNull(index + 1)?.timeMs ?: (line.timeMs + 4000)
            val words = KineticType.words(line, end)
            if (words.isEmpty()) return null
            val key = KineticType.keyWord(words.map { it.text })
            val soft = line.isBackground()
            val size = if (soft) 0.72f else 1f
            // Each template's voice, as on the normal lyrics page: (filler, word, key word).
            val (light, normal, heavy) = when (tpl) {
                AppTemplate.KAIROS -> Triple(FontWeight.SemiBold, FontWeight.ExtraBold, FontWeight.Black)
                AppTemplate.MEADOW -> Triple(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
                AppTemplate.MIDNIGHT -> Triple(FontWeight.ExtraLight, FontWeight.Light, FontWeight.Normal)
                AppTemplate.MONO -> Triple(FontWeight.Normal, FontWeight.Bold, FontWeight.Black)
            }
            val layouts = words.mapIndexed { i, w ->
                val (mul, weight) = when {
                    i == key -> 1.5f to heavy
                    KineticType.isSmall(w.text) -> 0.62f to light
                    else -> 1f to normal
                }
                // Midnight stays lower-case and quiet; the others shout the key word.
                val text = if (i == key && tpl != AppTemplate.MIDNIGHT) w.text.uppercase() else w.text
                fun style(m: Float) = TextStyle(
                    fontFamily = T.family, fontWeight = weight, fontSize = base * m * size, lineHeight = base * m * size * 1.02f,
                    letterSpacing = if (tpl == AppTemplate.MIDNIGHT) (-0.2).sp else (-0.8).sp,
                )
                val first = measurer.measure(text, style(mul), softWrap = false, maxLines = 1, constraints = Constraints())
                // A word wider than the screen (less the key word's ink block) is set smaller until it fits.
                val room = maxW * 0.9f
                if (first.size.width <= room) first
                else measurer.measure(text, style(mul * room / first.size.width), softWrap = false, maxLines = 1, constraints = Constraints())
            }
            val rtl = layouts.first().getParagraphDirection(0).let { it == ResolvedTextDirection.Rtl }
            val scene = KineticType.scene(index, look.lyricsAlign == LyricsAlign.CENTER, lyrics.duet && line.voice == 2)
            val place = KineticType.place(
                FloatArray(layouts.size) { layouts[it].size.width.toFloat() },
                FloatArray(layouts.size) { layouts[it].size.height.toFloat() },
                key, maxW, gap = with(density) { (base * 0.26f).toPx() }, align = scene.align, rtl = rtl,
            )
            return Block(line.timeMs, words, layouts, place, key, rtl, if (place.height > maxH) maxH / place.height else 1f, scene, soft)
        }
        val keys = arrayOf<Any?>(lyrics, maxW, maxH, base, tpl, T.family, look.lyricsAlign, layoutRtl)
        val block = remember(current, *keys) { build(current) }
        // A break or the intro: the next line waits, faint and still, so the screen is never empty.
        val ghost = remember(current, block == null, *keys) {
            if (block != null) null
            else (current + 1 until lyrics.lines.size).firstOrNull { lyrics.lines[it].text.isNotBlank() }?.let(::build)
        }
        // Remember the line that is leaving, so it can go out under the new one.
        if (block != null && shown.cur !== block) { shown.prev = shown.cur; shown.cur = block }
        if (block == null && shown.cur != null) { shown.prev = shown.cur; shown.cur = null }
        val text = lyrics.lines.getOrNull(current)?.text.orEmpty()
        Spacer(
            Modifier.fillMaxSize()
                .semantics { contentDescription = text }
                .drawBehind {
                    val pos = position.value - offsetMs
                    val leaving = shown.prev
                    if (leaving != null) {
                        // Out from when this line (or break) starts.
                        val since = lyrics.lines.getOrNull(current)?.timeMs ?: pos
                        val out = KineticType.exit(pos - since, motion)
                        if (out > 0f) drawBlock(leaving, LATER, pad, maxW, ink, motion, out, 1f)
                        else shown.prev = null
                    }
                    if (block != null) drawBlock(block, pos, pad, maxW, ink, motion, 1f, 1f)
                    else if (ghost != null && shown.prev == null) drawBlock(ghost, LATER, pad, maxW, ink, false, 1f, 0.22f)
                },
        )
    }
}

/** A time long after any line: every word landed and settled. */
private const val LATER = Long.MAX_VALUE / 4

/** The colours: [text] for words, [box]/[onBox] for the key word's ink block; Midnight underlines, Mono keeps corners square. */
private class Ink(val text: Color, val box: Color, val onBox: Color, val underline: Boolean, val square: Boolean)

private fun DrawScope.drawBlock(b: Block, pos: Long, pad: Float, maxW: Float, ink: Ink, motion: Boolean, out: Float, fade: Float) {
    val p = b.place
    // Re-flow: the block is centred on the rows that have arrived, so it grows downward and settles.
    val rowCount = p.rows.last() + 1
    var visible = 0f
    var rowStart = 0
    for (r in 0 until rowCount) {
        var top = Float.MAX_VALUE
        var bottom = 0f
        var first = -1
        for (i in rowStart until p.rows.size) {
            if (p.rows[i] != r) break
            if (first < 0) first = i
            top = minOf(top, p.ys[i]); bottom = maxOf(bottom, p.ys[i] + b.layouts[i].size.height)
            rowStart = i + 1
        }
        if (first < 0) continue
        visible += (bottom - top) * KineticType.enter(pos - b.words[first].startMs, motion).coerceIn(0f, 1f)
    }
    val h = p.height * b.fit
    val left = pad + (maxW - maxW * b.fit) / 2f
    val top = size.height * 0.46f - h / 2f + (p.height - visible) * b.fit / 2f
    // A slow push-in over the line, like a camera move.
    val lineEnd = b.words.last().endMs
    val push = if (motion && pos < LATER) 1f + 0.04f * ((pos - b.startMs).toFloat() / (lineEnd - b.startMs).coerceAtLeast(1)).coerceIn(0f, 1f) else 1f
    // Leaving, in this line's own way.
    val gone = 1f - out
    var exitX = 0f
    var exitY = 0f
    var exitS = 1f
    when (b.scene.exit) {
        KineticType.Exit.RISE -> { exitY = -gone * size.height * 0.12f; exitS = 1f - 0.08f * gone }
        KineticType.Exit.PUNCH -> exitS = 1f + 0.35f * gone
        KineticType.Exit.SWIPE -> exitX = gone * maxW * 0.4f * (if (b.rtl) 1f else -1f)
    }
    val corner = if (ink.square) 0f else 6.dp.toPx()
    withTransform({
        translate(left + exitX, top + exitY)
        val s = b.fit * push * exitS
        scale(s, s, Offset(maxW / 2f, p.height / 2f))
    }) {
        for (i in b.words.indices) {
            val w = b.words[i]
            val e = KineticType.enter(pos - w.startMs, motion)
            if (e <= 0f) continue
            val l = b.layouts[i]
            val ww = l.size.width.toFloat()
            val wh = l.size.height.toFloat()
            val rest = 1f - e
            var dx = 0f
            var dy = 0f
            var s = 1f
            when {
                i == b.key -> s = 1f + 0.9f * rest // slams in from big
                i % 3 == 0 -> dy = rest * wh * 0.7f // rises
                i % 3 == 1 -> s = 0.5f + 0.5f * e // grows
                else -> dx = rest * wh * (if (b.rtl) 0.9f else -0.9f) // slides in from the reading side
            }
            // The word being sung swells a touch.
            if (motion && pos in w.startMs until w.endMs) {
                val k = (pos - w.startMs).toFloat() / (w.endMs - w.startMs)
                s *= 1f + 0.05f * kotlin.math.sin(Math.PI.toFloat() * k)
            }
            val fadeIn = if (motion) ((pos - w.startMs) / 120f).coerceIn(0f, 1f) else 1f
            // Sung words step back a little, so the one being sung reads first.
            val settle = if (motion) ((pos - w.endMs) / 300f).coerceIn(0f, 1f) else if (pos >= w.endMs) 1f else 0f
            val alpha = fadeIn * (1f - 0.22f * settle) * out * fade * (if (b.soft) 0.75f else 1f)
            val isKey = i == b.key
            withTransform({
                translate(p.xs[i] + dx, p.ys[i] + dy)
                scale(s, s, Offset(ww / 2f, wh / 2f))
                if (isKey && b.scene.tilt != 0f && motion) rotate(b.scene.tilt, Offset(ww / 2f, wh / 2f))
            }) {
                if (isKey) {
                    // The ink block (or Midnight's underline) wipes in from the reading side as the word lands.
                    val wipe = if (motion) ((pos - w.startMs) / 220f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) } else 1f
                    val padX = wh * 0.12f
                    val bw = (ww + 2 * padX) * wipe
                    val bx = if (b.rtl) ww + padX - bw else -padX
                    if (ink.underline) drawRect(ink.text, Offset(bx, wh * 0.94f), Size(bw, 2.dp.toPx()), alpha = alpha)
                    else drawRoundRect(ink.box, Offset(bx, wh * 0.06f), Size(bw, wh * 0.92f), CornerRadius(corner), alpha = alpha)
                    drawText(l, color = if (ink.underline) ink.text else ink.onBox, alpha = alpha)
                } else drawText(l, color = ink.text, alpha = alpha)
            }
        }
    }
}
