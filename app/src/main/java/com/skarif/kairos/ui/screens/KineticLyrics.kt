package com.skarif.kairos.ui.screens

import android.provider.Settings as SystemSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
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
import com.skarif.kairos.data.KineticStyle
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import com.skarif.kairos.data.LyricsAlign
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.lyrics.KineticType
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** One line set as kinetic type: each word measured, placed, and timed. */
internal class Block(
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
    val style: KineticStyle,
)

/**
 * Kinetic lyrics for one screen size and look: builds each line's block on first use and draws the
 * frame for a song position. Plain Kotlin over a DrawScope, so the lyrics page and the shared video
 * ([KineticVideo]) draw exactly the same frames.
 */
internal class KineticPlayer(
    private val lyrics: Lyrics,
    private val measurer: TextMeasurer,
    private val density: Density,
    private val tpl: AppTemplate,
    private val st: KineticStyle,
    private val family: FontFamily,
    /** The words' base size (the page uses 40 sp times the lyrics size setting). */
    private val base: TextUnit,
    private val centered: Boolean,
    private val ink: Ink,
    private val motion: Boolean,
    /** Side margin and the room the words get, in px. */
    private val pad: Float,
    private val maxW: Float,
    private val maxH: Float,
    /** Only these lines are shown (the shared video's pick); null = all. */
    private val only: IntRange? = null,
) {
    private val blocks = HashMap<Int, Block?>()
    // The block on screen and the one before it, still leaving.
    private var cur: Block? = null
    private var prev: Block? = null

    fun blockAt(index: Int): Block? = if (blocks.containsKey(index)) blocks[index] else build(index).also { blocks[index] = it }

    fun DrawScope.frame(pos: Long) {
        val raw = lyrics.indexAt(pos)
        // Outside the picked lines: before them the first one waits faintly; after them, nothing new.
        val current = if (only == null) raw else raw.coerceIn(only.first - 1, only.last + 1)
        val block = if (only != null && current !in only) null else blockAt(current)
        // Remember the line that is leaving, so it can go out under the new one.
        if (block !== cur && (block != null || cur != null)) { prev = cur; cur = block }
        // Typewriter: the lines already typed stay above, fading up the page like a terminal.
        if (st == KineticStyle.TYPEWRITER) {
            var dy = 0f
            var k = 0
            var idx = current - 1
            val floor = only?.first ?: 0
            while (k < 3 && idx >= floor) {
                val h = blockAt(idx)
                if (h != null) {
                    dy -= h.place.height * h.fit + 18.dp.toPx()
                    drawBlock(h, LATER, pad, maxW, ink, motion, 1f, floatArrayOf(0.5f, 0.28f, 0.14f)[k], dy)
                    k++
                }
                idx--
            }
            prev = null
        }
        val leaving = prev
        if (leaving != null) {
            // Out from when this line (or break) starts.
            val since = lyrics.lines.getOrNull(current)?.timeMs ?: pos
            val out = KineticType.exit(pos - since, motion)
            if (out > 0f) drawBlock(leaving, LATER, pad, maxW, ink, motion, out, 1f) else prev = null
        }
        if (block != null) drawBlock(block, pos, pad, maxW, ink, motion, 1f, 1f)
        else if (prev == null) {
            // A break or the intro: the next line waits, faint and still, so the screen is never empty.
            val next = (current + 1 until (only?.let { it.last + 1 } ?: lyrics.lines.size)).firstOrNull { lyrics.lines[it].text.isNotBlank() }
            next?.let(::blockAt)?.let { drawBlock(it, LATER, pad, maxW, ink, false, 1f, 0.22f) }
        }
    }

    private fun build(index: Int): Block? {
        val line = lyrics.lines.getOrNull(index) ?: return null
        val end = lyrics.lines.getOrNull(index + 1)?.timeMs ?: (line.timeMs + 4000)
        val words = KineticType.words(line, end)
        if (words.isEmpty()) return null
        // Glow and Typewriter read as one even sentence: no key word.
        val key = if (st == KineticStyle.GLOW || st == KineticStyle.TYPEWRITER) -1 else KineticType.keyWord(words.map { it.text })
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
            // Each style has its own voice: Poster the template's weights, Drop playful lower-case,
            // Glow a wide-tracked neon sign, Spotlight one shouted word, Typewriter a monospace page.
            val (mul, weight) = when {
                st == KineticStyle.SPOTLIGHT -> 2.4f to heavy
                st == KineticStyle.GLOW -> 0.82f to FontWeight.Light
                st == KineticStyle.TYPEWRITER -> 0.62f to FontWeight.Normal
                i == key -> (if (st == KineticStyle.DROP) 1.45f else 1.5f) to heavy
                KineticType.isSmall(w.text) -> 0.62f to light
                else -> 1f to normal
            }
            val text = when (st) {
                KineticStyle.POSTER -> if (i == key && tpl != AppTemplate.MIDNIGHT) w.text.uppercase() else w.text // Midnight stays quiet
                KineticStyle.DROP -> w.text.lowercase()
                KineticStyle.GLOW, KineticStyle.SPOTLIGHT -> w.text.uppercase()
                KineticStyle.TYPEWRITER -> w.text
            }
            fun style(m: Float) = TextStyle(
                fontFamily = if (st == KineticStyle.TYPEWRITER) FontFamily.Monospace else family,
                fontWeight = weight, fontSize = base * m * size, lineHeight = base * m * size * 1.02f,
                letterSpacing = when {
                    st == KineticStyle.GLOW -> 3.sp
                    st == KineticStyle.TYPEWRITER -> 0.sp
                    tpl == AppTemplate.MIDNIGHT -> (-0.2).sp
                    else -> (-0.8).sp
                },
            )
            val first = measurer.measure(text, style(mul), softWrap = false, maxLines = 1, constraints = Constraints(), density = density)
            // A word wider than the screen (less the key word's ink block) is set smaller until it fits.
            val room = maxW * 0.9f
            if (first.size.width <= room) first
            else measurer.measure(text, style(mul * room / first.size.width), softWrap = false, maxLines = 1, constraints = Constraints(), density = density)
        }
        val rtl = layouts.first().getParagraphDirection(0).let { it == ResolvedTextDirection.Rtl }
        val scene = KineticType.scene(index, centered, lyrics.duet && line.voice == 2).let {
            // Glow and Typewriter keep one steady framing, like reading a page.
            when (st) {
                KineticStyle.GLOW -> KineticType.Scene(if (centered) KineticType.Align.CENTER else KineticType.Align.START, KineticType.Exit.RISE, 0f)
                KineticStyle.TYPEWRITER -> KineticType.Scene(KineticType.Align.START, KineticType.Exit.RISE, 0f) // a page is set flush left
                else -> it
            }
        }
        val place = KineticType.place(
            FloatArray(layouts.size) { layouts[it].size.width.toFloat() },
            FloatArray(layouts.size) { layouts[it].size.height.toFloat() },
            key, maxW, gap = with(density) { (base * 0.26f).toPx() }, align = scene.align, rtl = rtl,
        )
        return Block(line.timeMs, words, layouts, place, key, rtl, if (place.height > maxH) maxH / place.height else 1f, scene, soft, st)
    }
}

/** Kinetic type follows the phone: off when line animations are, the seek motion is Still, or Android's "remove animations" is on. */
internal fun kineticMotion(context: android.content.Context, look: com.skarif.kairos.data.Look, seekMotion: SeekMotion): Boolean {
    val systemStill = runCatching { SystemSettings.Global.getFloat(context.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    return look.lyricsAnimations && seekMotion != SeekMotion.STILL && !systemStill
}

/**
 * Lyrics as a lyric video: only the line being sung, set big, each word popping in on its own beat
 * (word times when the file has them, otherwise spread evenly over the line). The longest word is the
 * key word: set biggest and heaviest on a block of the theme's ink, which wipes in under it, a little
 * tilted. Filler words are small. Every line gets its own framing and exit (see [KineticType.scene]),
 * the block slowly pushes in while it is sung, and in a break the next line waits faintly.
 *
 * The position is read only while drawing, so the page recomposes once per line (for the screen
 * reader's text), not every frame.
 */
@Composable
internal fun KineticLyrics(vm: MainViewModel, lyrics: Lyrics, offsetMs: Long, position: State<Long>) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val look = settings.look
    val ctx = LocalContext.current
    val motion = remember(look, settings.seekMotion) { kineticMotion(ctx, look, settings.seekMotion) }
    val current by remember(lyrics, offsetMs) { derivedStateOf { lyrics.indexAt(position.value - offsetMs) } }
    val tpl = P.style.template
    val c = P.colors
    val ink = Ink(c.text, c.ink, c.inkFg, c.accent, underline = tpl == AppTemplate.MIDNIGHT, square = tpl == AppTemplate.MONO)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val family = T.family

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = with(density) { 28.dp.toPx() }
        val maxW = (constraints.maxWidth - 2 * pad).coerceAtLeast(1f)
        val maxH = constraints.maxHeight * 0.66f
        val base = 40.sp * look.lyricsScale
        val player = remember(lyrics, maxW, maxH, base, tpl, family, look.lyricsAlign, layoutRtl, look.kineticStyle, ink.text, ink.box, ink.accent, motion) {
            KineticPlayer(lyrics, measurer, density, tpl, look.kineticStyle, family, base, look.lyricsAlign == LyricsAlign.CENTER, ink, motion, pad, maxW, maxH)
        }
        val text = lyrics.lines.getOrNull(current)?.text.orEmpty()
        Spacer(
            Modifier.fillMaxSize()
                .semantics { contentDescription = text }
                .drawBehind { with(player) { frame(position.value - offsetMs) } },
        )
    }
}

/** A time long after any line: every word landed and settled. */
private const val LATER = Long.MAX_VALUE / 4

/**
 * The colours: [text] for words, [box]/[onBox] for the key word's ink block, [accent] (the album colour) for
 * Drop's key word, Glow's light and the Typewriter caret; Midnight underlines, Mono keeps corners square.
 */
internal class Ink(val text: Color, val box: Color, val onBox: Color, val accent: Color, val underline: Boolean, val square: Boolean)

private fun DrawScope.drawBlock(b: Block, pos: Long, pad: Float, maxW: Float, ink: Ink, motion: Boolean, out: Float, fade: Float, dy: Float = 0f) {
    if (b.style == KineticStyle.SPOTLIGHT) return drawSpotlight(b, pos, ink, motion, out, fade)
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
    // Glow shows the whole line from the start, so nothing re-flows.
    if (b.style == KineticStyle.GLOW) visible = p.height
    val h = p.height * b.fit
    val left = pad + (maxW - maxW * b.fit) / 2f
    // Typewriter: a fixed top (new rows type in below), so the lines above can stack over it.
    val top = if (b.style == KineticStyle.TYPEWRITER) size.height * 0.44f + dy
    else size.height * 0.46f - h / 2f + (p.height - visible) * b.fit / 2f + dy
    // A slow push-in over the line, like a camera move.
    val lineEnd = b.words.last().endMs
    val push = if (motion && pos < LATER && b.style != KineticStyle.TYPEWRITER) 1f + 0.04f * ((pos - b.startMs).toFloat() / (lineEnd - b.startMs).coerceAtLeast(1)).coerceIn(0f, 1f) else 1f
    // Leaving, in this line's own way.
    val gone = 1f - out
    var exitX = 0f
    var exitY = 0f
    var exitS = 1f
    if (b.style == KineticStyle.DROP) exitY = gone * gone * size.height * 0.5f // the line falls away under gravity
    else if (b.style == KineticStyle.GLOW) exitS = 1f + 0.06f * gone // a neon sign just switches off, blooming a little
    else when (b.scene.exit) {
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
            when (b.style) {
                KineticStyle.GLOW -> { glowWord(b, i, pos, ink, motion, out * fade); continue }
                KineticStyle.TYPEWRITER -> { typeWord(b, i, pos, ink, motion, out * fade); continue }
                else -> {}
            }
            if (b.style == KineticStyle.DROP) { dropWord(b, i, pos, ink, motion, out * fade); continue }
            val e = KineticType.enter(pos - w.startMs, motion)
            if (e <= 0f) continue
            val l = b.layouts[i]
            val ww = l.size.width.toFloat()
            val wh = l.size.height.toFloat()
            val rest = 1f - e
            var dx = 0f
            var wy = 0f
            var s = 1f
            when {
                i == b.key -> s = 1f + 0.9f * rest // slams in from big
                i % 3 == 0 -> wy = rest * wh * 0.7f // rises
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
            val isKey = i == b.key && b.style == KineticStyle.POSTER
            withTransform({
                translate(p.xs[i] + dx, p.ys[i] + wy)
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
                } else drawText(l, color = if (i == b.key) ink.accent else ink.text, alpha = alpha)
            }
        }
    }
}

/** A bounce like a dropped ball: 0 at the start, 1 once it has settled (three shrinking hops). */
private fun bounce(t: Float): Float {
    val n = 7.5625f
    val d = 2.75f
    return when {
        t >= 1f -> 1f
        t < 1f / d -> n * t * t
        t < 2f / d -> { val u = t - 1.5f / d; n * u * u + 0.75f }
        t < 2.5f / d -> { val u = t - 2.25f / d; n * u * u + 0.9375f }
        else -> { val u = t - 2.625f / d; n * u * u + 0.984375f }
    }
}

/**
 * Drop: each word falls in from above the screen under gravity, bounces as it lands, and keeps a
 * slight tilt of its own, so the line looks scattered by hand. The key word lands in the album colour.
 */
private fun DrawScope.dropWord(b: Block, i: Int, pos: Long, ink: Ink, motion: Boolean, alpha: Float) {
    val w = b.words[i]
    if (pos < w.startMs) return
    val l = b.layouts[i]
    val ww = l.size.width.toFloat()
    val wh = l.size.height.toFloat()
    val t = if (motion) ((pos - w.startMs) / 650f).coerceIn(0f, 1f) else 1f
    val fall = 1f - bounce(t)
    val tilt = ((i * 37 + b.key * 11) % 13 - 6).toFloat() // -6..6 degrees, fixed per word
    val angle = tilt * (0.35f + 0.65f * fall)
    // Squash on landing: wider and flatter for a moment, then back.
    val squash = if (motion && t in 0.33f..0.5f) 1f - 0.12f * kotlin.math.sin(((t - 0.33f) / 0.17f) * Math.PI.toFloat()) else 1f
    withTransform({
        translate(b.place.xs[i], b.place.ys[i] - fall * (size.height * 0.5f))
        rotate(angle, Offset(ww / 2f, wh))
        scale(2f - squash, squash, Offset(ww / 2f, wh))
    }) {
        drawText(l, color = if (i == b.key) ink.accent else ink.text, alpha = alpha * (if (b.soft) 0.75f else 1f))
    }
}

/**
 * Glow: a neon sign. Every word is there from the start as an unlit tube (a thin outline); as it is
 * sung it flickers on and burns with a double glow in the album colour, then calms to a steady light.
 */
private fun DrawScope.glowWord(b: Block, i: Int, pos: Long, ink: Ink, motion: Boolean, alpha: Float) {
    val w = b.words[i]
    val l = b.layouts[i]
    val wh = l.size.height.toFloat()
    val since = pos - w.startMs
    // Neon catching: on, off, on in the first 200 ms.
    val lit = when {
        since < 0 -> 0f
        !motion -> 1f
        since < 200 -> if ((since / 50) % 2 == 0L) 1f else 0.25f
        else -> 1f
    }
    val singing = if (pos in w.startMs until w.endMs) 1f else 0.45f
    val neon = lerp(ink.accent, Color.White, 0.6f)
    val soft = if (b.soft) 0.75f else 1f
    translate(b.place.xs[i], b.place.ys[i]) {
        // The unlit tube.
        drawText(l, color = ink.text, alpha = alpha * 0.32f * soft * (1f - lit), drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * density))
        if (lit > 0f) {
            // Wide halo, then a tight core glow, then the bright tube itself.
            drawText(l, color = neon, alpha = alpha * lit * soft, shadow = Shadow(ink.accent.copy(alpha = singing), blurRadius = wh * 0.9f))
            drawText(l, color = neon, alpha = alpha * lit * soft, shadow = Shadow(ink.accent, blurRadius = wh * 0.18f))
        }
    }
}

/**
 * Typewriter: a monospace page. Each word is typed out letter by letter from its beat, behind a
 * block caret in the album colour that blinks once it has caught up.
 */
private fun DrawScope.typeWord(b: Block, i: Int, pos: Long, ink: Ink, motion: Boolean, alpha: Float) {
    val w = b.words[i]
    if (pos < w.startMs) return
    val l = b.layouts[i]
    val ww = l.size.width.toFloat()
    val wh = l.size.height.toFloat()
    // About 45 ms a letter, never slower than the word itself; letters appear whole (monospace: equal steps).
    val letters = w.text.length.coerceAtLeast(1)
    val typeMs = minOf((w.endMs - w.startMs).coerceAtLeast(1), 45L * letters)
    val typed = if (motion) (((pos - w.startMs) * letters / typeMs).toInt() + 1).coerceIn(0, letters) else letters
    val reveal = ww * typed / letters
    val x = b.place.xs[i]
    val y = b.place.ys[i]
    clipRect(if (b.rtl) x + ww - reveal else x, y, if (b.rtl) x + ww else x + reveal, y + wh) {
        translate(x, y) { drawText(l, color = ink.text, alpha = alpha * (if (b.soft) 0.75f else 1f)) }
    }
    val newest = b.words.indexOfLast { pos >= it.startMs } == i
    val blinkOn = typed < letters || !motion || (pos / 500) % 2 == 0L
    if (newest && blinkOn && pos < b.words.last().endMs + 1500) {
        val cw = ww / letters * 0.9f
        val cx = if (b.rtl) x + ww - reveal - cw - 2f else x + reveal + 2f
        drawRect(ink.accent, Offset(cx, y + wh * 0.12f), Size(cw, wh * 0.78f), alpha = alpha * 0.85f)
    }
}

/**
 * Spotlight: only the word being sung, huge, under a soft pool of light in the album colour that
 * pulses on each new word; the word before shrinks away upward, and the next one waits faintly below.
 */
private fun DrawScope.drawSpotlight(b: Block, pos: Long, ink: Ink, motion: Boolean, out: Float, fade: Float) {
    // The faint preview in a break (fade < 1) shows the line's first word, not its last.
    val k = if (fade < 1f) 0 else b.words.indexOfLast { pos >= it.startMs }.coerceAtLeast(0)
    val cy = size.height * 0.46f
    fun word(i: Int, scale: Float, dy: Float, alpha: Float) {
        val l = b.layouts[i]
        val ww = l.size.width.toFloat()
        val wh = l.size.height.toFloat()
        val left = (size.width - ww) / 2f
        val top = cy - wh / 2f + dy
        withTransform({ translate(left, top); scale(scale, scale, Offset(ww / 2f, wh / 2f)) }) {
            drawText(l, color = if (i == b.key) ink.accent else ink.text, alpha = alpha.coerceIn(0f, 1f) * (if (b.soft) 0.75f else 1f))
        }
    }
    val since = pos - b.words[k].startMs
    val e = if (pos < b.words[k].startMs) 1f else KineticType.enter(since, motion)
    // The pool of light: swells on the beat, then breathes back.
    if (fade >= 1f) {
        val pulse = if (motion && since in 0 until 400) 1f + 0.35f * (1f - since / 400f) else 1f
        val r = maxOf(b.layouts[k].size.width, b.layouts[k].size.height) * 0.75f * pulse
        drawCircle(
            Brush.radialGradient(listOf(ink.accent.copy(alpha = 0.42f * out), Color.Transparent), Offset(size.width / 2f, cy), r),
            r, Offset(size.width / 2f, cy),
        )
    }
    if (motion && k > 0 && since in 0 until 220) {
        val t = since / 220f
        word(k - 1, 1f - 0.4f * t, -t * 90.dp.toPx(), (1f - t) * out * fade)
    }
    val fadeIn = if (motion && pos >= b.words[k].startMs) (since / 120f).coerceIn(0f, 1f) else 1f
    word(k, 1f + 0.6f * (1f - e), 0f, fadeIn * out * fade)
    // The next word, small and faint below: where the line is going.
    if (k + 1 < b.words.size && fade >= 1f) {
        val nl = b.layouts[k + 1]
        word(k + 1, 0.32f, b.layouts[k].size.height * 0.5f + nl.size.height * 0.2f, 0.28f * out)
    }
}

/**
 * The kinetic style picker: a row of tiles, each a small still of its style, the chosen one ringed in
 * the album colour. Used under the lyrics mode switch and in Settings > Lyrics.
 */
@Composable
internal fun KineticStylePicker(selected: KineticStyle, onPick: (KineticStyle) -> Unit, modifier: Modifier = Modifier) {
    val c = P.colors
    androidx.compose.foundation.layout.Row(
        modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        KineticStyle.entries.forEach { k ->
            val sel = k == selected
            val shape = com.skarif.kairos.ui.theme.Shapes.medium
            androidx.compose.foundation.layout.Column(
                Modifier.width(92.dp).clip(shape)
                    .background(c.text.copy(alpha = if (sel) 0.14f else 0.06f))
                    .border(2.dp, if (sel) c.accent else Color.Transparent, shape)
                    .selectable(sel, role = Role.RadioButton) { onPick(k) }
                    .semantics { contentDescription = "${k.label}: ${k.description}" }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(40.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { KineticSample(k) }
                Spacer(Modifier.height(6.dp))
                Text(k.label, style = T.smallBold, color = c.text.copy(alpha = if (sel) 1f else 0.7f))
            }
        }
    }
}

/** The tile's still: one or two words set the way the style sets them. */
@Composable
private fun KineticSample(k: KineticStyle) {
    val c = P.colors
    val heavy = TextStyle(fontFamily = T.family, fontWeight = FontWeight.Black, fontSize = 18.sp)
    when (k) {
        KineticStyle.POSTER -> Text("LOVE", Modifier.clip(RoundedCornerShape(4.dp)).background(c.ink).padding(horizontal = 5.dp), style = heavy, color = c.inkFg)
        KineticStyle.DROP -> androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.Bottom) {
            Text("the ", style = heavy.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = c.text)
            Text("rain", Modifier.offset(y = (-6).dp), style = heavy.copy(fontSize = 20.sp), color = c.accent)
        }
        KineticStyle.GLOW -> androidx.compose.foundation.layout.Row {
            Text("glow ", style = heavy.copy(fontWeight = FontWeight.SemiBold, shadow = Shadow(c.accent, blurRadius = 18f)), color = c.text)
            Text("on", style = heavy.copy(fontWeight = FontWeight.SemiBold), color = c.text.copy(alpha = 0.3f))
        }
        KineticStyle.SPOTLIGHT -> Text("ME", style = heavy.copy(fontSize = 30.sp, lineHeight = 30.sp), color = c.text)
        KineticStyle.TYPEWRITER -> androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
            Text("typ", style = heavy.copy(fontWeight = FontWeight.Light), color = c.text)
            Box(Modifier.padding(start = 1.dp).width(2.dp).height(18.dp).background(c.accent))
        }
    }
}
