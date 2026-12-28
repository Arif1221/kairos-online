package com.skarif.kairos.ui.screens

import android.provider.Settings as SystemSettings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.KineticStyle
import com.skarif.kairos.data.LyricsAlign
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.lyrics.KineticType
import com.skarif.kairos.lyrics.LyricLine
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One line set as kinetic type: each word measured, placed, and timed. */
internal class Block(
    val startMs: Long,
    val words: List<KineticType.Word>,
    val layouts: List<TextLayoutResult>,
    val place: KineticType.Placement,
    /** The line's stand-out word (album colour; in Stack also biggest, on a row of its own), or -1. */
    val key: Int,
    val rtl: Boolean,
    /** Shrinks a block taller than the space, so a long line still fits. */
    val fit: Float,
    /** Backing vocals: set smaller and softer. */
    val soft: Boolean,
    val style: KineticStyle,
    /** When this line starts to leave: just before the next line, so the two never overlap. */
    val exitAt: Long,
)

/**
 * Kinetic lyrics for one screen size and look: builds each line's block on first use and draws the
 * frame for a song position. Plain Kotlin over a DrawScope, so the lyrics page, the style picker's live
 * tiles and the shared video ([KineticVideo]) draw exactly the same frames.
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
    private val aligned: LyricsAlign,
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
    // When the leaving line started to go: its own exit time, or the moment it was left (a seek back).
    private var leftAt = 0L
    // The line shown faintly during the break before it: it fades out under its words as they come in.
    private var waiting: Block? = null

    fun blockAt(index: Int): Block? = if (blocks.containsKey(index)) blocks[index] else build(index).also { blocks[index] = it }

    fun DrawScope.frame(pos: Long) {
        val raw = lyrics.shownAt(pos)
        // Outside the picked lines: before them the first one waits faintly; after them, nothing new.
        val current = if (only == null) raw else raw.coerceIn(only.first - 1, only.last + 1)
        val block = if (only != null && current !in only) null else blockAt(current)
        // Remember the line that is leaving, so it can go out under the new one.
        if (block !== cur && (block != null || cur != null)) { prev = cur; cur = block; leftAt = prev?.exitAt?.coerceAtMost(pos) ?: pos }
        val leaving = prev
        if (leaving != null) {
            // Drawn at the real time, so whatever was still moving (a zoom, a shake, a landing word) carries
            // on as it fades. Drawing it "after everything" snapped all of that to rest in one frame.
            val out = KineticType.exit(pos - leftAt, motion)
            if (out > 0f) drawBlock(leaving, pos, pad, maxW, ink, motion, out, 1f) else prev = null
        }
        // The line on screen starts leaving a moment before the next one comes, so the old words are
        // gone by the time the new ones land.
        val out = if (block == null) 1f else KineticType.exit(pos - block.exitAt, motion)
        if (block != null) {
            if (out > 0f) drawBlock(block, pos, pad, maxW, ink, motion, out, 1f)
            // The faint copy it waited as fades out under the words coming in, instead of vanishing at once.
            val since = pos - block.startMs
            if (block === waiting && motion && since in 0 until HANDOVER_MS) drawBlock(block, LATER, pad, maxW, ink, false, 1f, WAIT_ALPHA * (1f - since.toFloat() / HANDOVER_MS))
            else if (since !in 0 until HANDOVER_MS) waiting = null
        } else if (prev == null) {
            // A break or the intro: the next line waits, faint and still, so the screen is never empty.
            // It fades in once the last line has gone, rather than popping up.
            val next = (current + 1 until (only?.let { it.last + 1 } ?: lyrics.lines.size)).firstOrNull { lyrics.lines[it].text.isNotBlank() }
            val shown = next?.let(::blockAt)
            waiting = shown
            val fadeIn = if (motion) ((pos - leftAt - KineticType.EXIT_MS) / HANDOVER_MS.toFloat()).coerceIn(0f, 1f) else 1f
            shown?.let { drawBlock(it, LATER, pad, maxW, ink, false, 1f, WAIT_ALPHA * fadeIn) }
        }
    }

    private fun build(index: Int): Block? {
        val line = lyrics.lines.getOrNull(index) ?: return null
        val end = lyrics.lines.getOrNull(index + 1)?.timeMs ?: (line.timeMs + 4000)
        val words = KineticType.words(line, end)
        if (words.isEmpty()) return null
        val key = KineticType.keyWord(words.map { it.text })
        val soft = line.isBackground()
        val size = if (soft) 0.72f else 1f
        // Each template's voice, as on the normal lyrics page: (light, word, key word).
        val (light, normal, heavy) = when (tpl) {
            AppTemplate.KAIROS -> Triple(FontWeight.Light, FontWeight.ExtraBold, FontWeight.Black)
            AppTemplate.LIME -> Triple(FontWeight.Light, FontWeight.SemiBold, FontWeight.Bold)
            AppTemplate.MIDNIGHT -> Triple(FontWeight.ExtraLight, FontWeight.Normal, FontWeight.Medium)
            AppTemplate.MONO -> Triple(FontWeight.Light, FontWeight.Bold, FontWeight.Black)
            AppTemplate.STAGE -> Triple(FontWeight.Normal, FontWeight.Normal, FontWeight.Normal) // Bebas: one weight
        }
        val tight = if (tpl == AppTemplate.MIDNIGHT) (-0.2).sp else (-0.8).sp
        val layouts = words.mapIndexed { i, w ->
            // Stack mixes type like an edit: small words in a serif italic, the key word huge and upper-case.
            // Punch shouts every word; Blur rise is thin and quiet; Letter drop is the plain bold line.
            val small = st == KineticStyle.STACK && i != key && KineticType.isSmall(w.text)
            val (mul, weight) = when (st) {
                KineticStyle.STACK -> when { i == key -> 1.6f to heavy; small -> 0.6f to FontWeight.SemiBold; else -> 1f to normal }
                KineticStyle.PUNCH -> 2.4f to heavy
                KineticStyle.BLUR_RISE -> 0.85f to light
                KineticStyle.LETTER_DROP -> 1f to normal
            }
            val text = when {
                st == KineticStyle.PUNCH || (st == KineticStyle.STACK && i == key) -> w.text.uppercase()
                st == KineticStyle.BLUR_RISE -> w.text.lowercase()
                else -> w.text
            }
            fun style(m: Float) = TextStyle(
                fontFamily = if (small) FontFamily.Serif else family,
                fontStyle = if (small) FontStyle.Italic else FontStyle.Normal,
                fontWeight = weight, fontSize = base * m * size, lineHeight = base * m * size * 1.02f,
                letterSpacing = if (st == KineticStyle.BLUR_RISE) 0.5.sp else tight,
            )
            val first = measurer.measure(text, style(mul), softWrap = false, maxLines = 1, constraints = Constraints(), density = density)
            // A word wider than the screen is set smaller until it fits.
            val room = maxW * 0.9f
            if (first.size.width <= room) first
            else measurer.measure(text, style(mul * room / first.size.width), softWrap = false, maxLines = 1, constraints = Constraints(), density = density)
        }
        val rtl = layouts.first().getParagraphDirection(0) == ResolvedTextDirection.Rtl
        val align = when {
            // The second singer on the other side.
            lyrics.duet && line.voice == 2 -> if (aligned == LyricsAlign.RIGHT) KineticType.Align.START else KineticType.Align.END
            aligned == LyricsAlign.CENTER || st == KineticStyle.PUNCH -> KineticType.Align.CENTER
            aligned == LyricsAlign.RIGHT -> KineticType.Align.END
            else -> KineticType.Align.START
        }
        val place = KineticType.place(
            FloatArray(layouts.size) { layouts[it].size.width.toFloat() },
            FloatArray(layouts.size) { layouts[it].size.height.toFloat() },
            if (st == KineticStyle.STACK) key else -1, maxW, gap = with(density) { (base * 0.26f).toPx() }, align = align, rtl = rtl,
        )
        // Leave just before the next line, but only once the last word has landed; lines back to back
        // still hand over at the next line's start. The song's last line has nothing to make room for.
        val exitAt = if (lyrics.isLastSung(index)) LATER
        else (end - KineticType.EXIT_MS).coerceAtLeast(words.last().startMs + KineticType.ENTER_MS).coerceAtMost(maxOf(end, line.timeMs))
        return Block(line.timeMs, words, layouts, place, key, rtl, if (place.height > maxH) maxH / place.height else 1f, soft, st, exitAt)
    }
}

/** Android's "remove animations" switch. */
private fun systemStill(context: android.content.Context) =
    runCatching { SystemSettings.Global.getFloat(context.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)

/** Kinetic type follows the phone: off when line animations are, the seek motion is Still, or Android's "remove animations" is on. */
internal fun kineticMotion(context: android.content.Context, look: com.skarif.kairos.data.Look, seekMotion: SeekMotion): Boolean =
    look.lyricsAnimations && seekMotion != SeekMotion.STILL && !systemStill(context)

/**
 * Lyrics as a reel edit: only the line being sung, set big, each word hitting on its own beat (word times
 * when the file has them, otherwise spread evenly over the line), in one of four looks ([KineticStyle]).
 *
 * Tap to play or pause. Swipe sideways for the next line, or back to the start of this one (or the one
 * before). The position is read only while drawing, so the page recomposes once per line, not every frame.
 */
@Composable
internal fun KineticLyrics(vm: MainViewModel, lyrics: Lyrics, offsetMs: Long, position: State<Long>) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val look = settings.look
    val ctx = LocalContext.current
    val motion = remember(look, settings.seekMotion) { kineticMotion(ctx, look, settings.seekMotion) }
    val current by remember(lyrics, offsetMs) { derivedStateOf { lyrics.shownAt(position.value - offsetMs) } }
    val tpl = P.style.template
    val c = P.colors
    val ink = Ink(c.text) { c.fixed.accent }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val family = T.family
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    fun jump(dir: Int): Boolean {
        val pos = position.value - offsetMs
        val to = KineticType.jumpTarget(lyrics.lines, lyrics.shownAt(pos), pos, dir) ?: return false
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        vm.seekTo(to + offsetMs)
        return true
    }
    // How to use it, shown for a moment each time the page opens.
    var hint by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(3500); hint = false }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = with(density) { 28.dp.toPx() }
        val maxW = (constraints.maxWidth - 2 * pad).coerceAtLeast(1f)
        val maxH = constraints.maxHeight * 0.66f
        val base = 40.sp * look.lyricsScale
        val player = remember(lyrics, maxW, maxH, base, tpl, family, look.lyricsAlign, layoutRtl, look.kineticStyle, c, motion) {
            KineticPlayer(lyrics, measurer, density, tpl, look.kineticStyle, family, base, look.lyricsAlign, ink, motion, pad, maxW, maxH)
        }
        val text = lyrics.lines.getOrNull(current)?.text.orEmpty()
        Spacer(
            Modifier.fillMaxSize()
                .pointerInput(lyrics, offsetMs) {
                    val far = 64.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val d = drag.value
                            if (abs(d) > far * 0.35f) jump(if (d < 0) 1 else -1)
                            scope.launch { drag.animateTo(0f, spring()) }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f, spring()) } },
                    ) { change, amount ->
                        change.consume()
                        // The words follow the finger a little, so the swipe is felt before it lands.
                        scope.launch { drag.snapTo((drag.value + amount * 0.35f).coerceIn(-far, far)) }
                    }
                }
                .pointerInput(Unit) { detectTapGestures(onTap = { vm.toggle() }) }
                .semantics {
                    contentDescription = text
                    onClick("Play or pause") { vm.toggle(); true }
                    customActions = listOf(
                        CustomAccessibilityAction("Next line") { jump(1) },
                        CustomAccessibilityAction("Previous line") { jump(-1) },
                    )
                }
                .graphicsLayer { translationX = drag.value }
                .drawBehind { with(player) { frame(position.value - offsetMs) } },
        )
        AnimatedVisibility(hint, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), enter = fadeIn(), exit = fadeOut()) {
            Text("Swipe for the next line · tap to pause", style = T.small, color = c.text.copy(alpha = 0.6f))
        }
    }
}

/** A time long after any line: every word landed and settled. */
private const val LATER = Long.MAX_VALUE / 4

/** How faint the waiting line is, and how long it takes to fade in or hand over to the real words. */
private const val WAIT_ALPHA = 0.22f
private const val HANDOVER_MS = 300L

/** The colours: [text] for words, [accent] (the album colour) for the key word and Punch's flash. */
/** The accent is read while drawing, so a new song's colour fades in without setting the words again. */
internal class Ink(val text: Color, private val accentNow: () -> Color) {
    val accent get() = accentNow()
}

private fun DrawScope.drawBlock(b: Block, pos: Long, pad: Float, maxW: Float, ink: Ink, motion: Boolean, out: Float, fade: Float) {
    if (b.style == KineticStyle.PUNCH) return drawPunch(b, pos, ink, motion, out, fade)
    val p = b.place
    // Every word appears in its final place, so nothing already on screen moves when a new row lands.
    // The block is scaled around its own centre (below), so it stays centred by itself.
    val top = size.height * 0.46f - p.height / 2f
    // Stack: a camera punch on every new word. It rises over a few frames and eases back; one that
    // jumped to full in a single frame read as a glitch.
    var hit = 0f
    if (b.style == KineticStyle.STACK && motion && pos < LATER) {
        val k = b.words.indexOfLast { pos >= it.startMs }
        if (k >= 0) {
            val t = (pos - b.words[k].startMs).toFloat()
            hit = (1f - exp(-t / 25f)) * exp(-t / 110f)
        }
    }
    // Leaving: the line zooms through the screen as it fades.
    val s = b.fit * (1f + 0.025f * hit) * (1f + 0.15f * (1f - out))
    val alpha = out * fade * (if (b.soft) 0.75f else 1f)
    withTransform({
        translate(pad, top)
        scale(s, s, Offset(maxW / 2f, p.height / 2f))
    }) {
        for (i in b.words.indices) when (b.style) {
            KineticStyle.STACK -> stackWord(b, i, pos, ink, motion, alpha)
            KineticStyle.BLUR_RISE -> riseWord(b, i, pos, ink, motion, alpha)
            else -> dropLetters(b, i, pos, ink, motion, alpha)
        }
    }
}

/** Sung words step back a little, so the one being sung reads first. */
private fun settle(w: KineticType.Word, pos: Long, motion: Boolean): Float {
    val t = if (motion) ((pos - w.endMs) / 300f).coerceIn(0f, 1f) else if (pos >= w.endMs) 1f else 0f
    return 1f - 0.22f * t
}

private fun Block.color(i: Int, ink: Ink) = if (i == key) ink.accent else ink.text

/** Stack: each word settles in from a little bigger with a soft trail, and the stack builds down the screen. */
private fun DrawScope.stackWord(b: Block, i: Int, pos: Long, ink: Ink, motion: Boolean, alpha: Float) {
    val w = b.words[i]
    if (pos < w.startMs) return
    val l = b.layouts[i]
    val centre = Offset(l.size.width / 2f, l.size.height / 2f)
    // A smooth ease-out with no overshoot: the springy slam from 1.7x read as jumpy.
    val t = if (motion) ((pos - w.startMs) / 320f).coerceIn(0f, 1f) else 1f
    val rest = (1f - t) * (1f - t) * (1f - t)
    val a = alpha * (1f - rest) * settle(w, pos, motion)
    translate(b.place.xs[i], b.place.ys[i]) {
        // The trail: two faint, slightly bigger copies the word shrinks out of, gone as it lands.
        if (rest > 0.02f) for (g in 2 downTo 1) {
            val gs = 1f + 0.25f * rest + 0.08f * g * rest
            withTransform({ scale(gs, gs, centre) }) { drawText(l, color = b.color(i, ink), alpha = a * 0.15f) }
        }
        val sc = 1f + 0.25f * rest
        withTransform({ scale(sc, sc, centre) }) { drawText(l, color = b.color(i, ink), alpha = a) }
    }
}

/** Blur rise: each word drifts up into place out of a soft vertical trail, slow and cinematic. */
private fun DrawScope.riseWord(b: Block, i: Int, pos: Long, ink: Ink, motion: Boolean, alpha: Float) {
    val w = b.words[i]
    if (pos < w.startMs) return
    val l = b.layouts[i]
    val wh = l.size.height.toFloat()
    val t = if (motion) ((pos - w.startMs) / 450f).coerceIn(0f, 1f) else 1f
    val o = 1f - (1f - t) * (1f - t) * (1f - t)
    val a = alpha * o * settle(w, pos, motion)
    val dy = (1f - o) * wh * 0.6f
    translate(b.place.xs[i], b.place.ys[i] + dy) {
        // The trail below the word while it moves reads as motion blur (no blur filter, so the video draws it too).
        if (o < 0.98f) for (g in 1..4) translate(0f, g * wh * 0.09f * (1f - o)) { drawText(l, color = b.color(i, ink), alpha = a * 0.22f * (1f - g / 5f)) }
        drawText(l, color = b.color(i, ink), alpha = a)
    }
}

/** Letter drop: the word's letters fall in one after another with a spin and a small bounce. */
private fun DrawScope.dropLetters(b: Block, i: Int, pos: Long, ink: Ink, motion: Boolean, alpha: Float) {
    val w = b.words[i]
    if (pos < w.startMs) return
    val l = b.layouts[i]
    val wh = l.size.height.toFloat()
    val text = l.layoutInput.text.text
    val a0 = alpha * settle(w, pos, motion)
    // Joined scripts (right to left, combining marks, emoji) can't be cut into letters: the word drops as one.
    val whole = b.rtl || text.any { it.isSurrogate() || Character.getType(it).let { t -> t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() } }
    val n = if (whole) 1 else text.length
    // All the letters land within the word's own time, never more than 35 ms apart.
    val stagger = if (n > 1) minOf(35f, (w.endMs - w.startMs) * 0.6f / (n - 1)) else 0f
    translate(b.place.xs[i], b.place.ys[i]) {
        for (j in 0 until n) {
            if (!whole && text[j].isWhitespace()) continue
            val t = pos - w.startMs - (j * stagger).toLong()
            if (t < 0) continue
            val e = KineticType.enter(t, motion)
            val a = a0 * (if (motion) (t / 70f).coerceIn(0f, 1f) else 1f)
            val box = if (whole) androidx.compose.ui.geometry.Rect(0f, 0f, l.size.width.toFloat(), wh) else l.getBoundingBox(j)
            val angle = (1f - e) * (if (j % 2 == 0) -28f else 28f)
            withTransform({
                translate(0f, -(1f - e) * wh * 0.9f)
                rotate(angle, box.center)
            }) {
                clipRect(box.left - 1f, -wh * 0.2f, box.right + 1f, wh * 1.2f) { drawText(l, color = b.color(i, ink), alpha = a) }
            }
        }
    }
}

/**
 * Punch: one word at a time, as big as fits, cut on each beat with a soft zoom; the key word lands in the
 * album colour with a faint flash. In a break the line's first word waits faintly.
 */
private fun DrawScope.drawPunch(b: Block, pos: Long, ink: Ink, motion: Boolean, out: Float, fade: Float) {
    val k = if (fade < 1f) 0 else b.words.indexOfLast { pos >= it.startMs }.coerceAtLeast(0)
    val l = b.layouts[k]
    val ww = l.size.width.toFloat()
    val wh = l.size.height.toFloat()
    val since = pos - b.words[k].startMs
    val live = motion && fade >= 1f && since >= 0 && pos < LATER
    // A short, soft zoom on each beat that eases back over about 0.3 s. No shake: with a big zoom it read as jumpy.
    val punch = if (live) exp(-since / 110f) else 0f
    val fadeIn = if (live) (since / 60f).coerceIn(0f, 1f) else 1f
    val sc = (1f + 0.12f * punch) * (1f + 0.15f * (1f - out))
    val cx = size.width / 2f
    val cy = size.height * 0.46f
    withTransform({
        translate(cx - ww / 2f, cy - wh / 2f)
        scale(sc, sc, Offset(ww / 2f, wh / 2f))
    }) {
        drawText(l, color = b.color(k, ink), alpha = fadeIn * out * fade * (if (b.soft) 0.75f else 1f))
    }
    if (live && k == b.key && since < 160) drawRect(ink.accent, alpha = 0.12f * (1f - since / 160f) * out)
}

/** The picker's tiles all play this, so each style is seen moving before it is chosen. */
private val DEMO = Lyrics(
    true,
    listOf(
        LyricLine(0, "we were young and wild"),
        LyricLine(2600, "running through the city lights"),
        LyricLine(5200, "never coming down"),
        LyricLine(7800, ""),
    ),
    "demo",
)
private const val DEMO_LOOP = 8200L

/**
 * The kinetic style picker: a row of live tiles, each playing a short demo line in its style, the chosen
 * one ringed in the album colour. Used under the lyrics mode switch and in Settings > Lyrics.
 */
@Composable
internal fun KineticStylePicker(selected: KineticStyle, onPick: (KineticStyle) -> Unit, modifier: Modifier = Modifier) {
    val c = P.colors
    val ctx = LocalContext.current
    val still = remember { systemStill(ctx) }
    // One clock for every tile; read only while drawing.
    val clock = remember { mutableLongStateOf(1500L) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val t0 = withFrameMillis { it }
        while (true) withFrameMillis { clock.longValue = (it - t0) % DEMO_LOOP }
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KineticStyle.entries.forEach { k ->
            val sel = k == selected
            val shape = com.skarif.kairos.ui.theme.Shapes.medium
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(c.text.copy(alpha = if (sel) 0.14f else 0.06f))
                    .border(2.dp, if (sel) c.accent else Color.Transparent, shape)
                    .selectable(sel, role = Role.RadioButton) { onPick(k) }
                    .semantics { contentDescription = "${k.label}: ${k.description}" }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                KineticTile(k, clock, !still, Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.height(6.dp))
                Text(k.label, style = T.smallBold, color = c.text.copy(alpha = if (sel) 1f else 0.7f), maxLines = 1)
            }
        }
    }
}

/** One live tile: the demo lyrics drawn by the real [KineticPlayer], small. */
@Composable
private fun KineticTile(style: KineticStyle, clock: State<Long>, motion: Boolean, modifier: Modifier) {
    val c = P.colors
    val tpl = P.style.template
    val family = T.family
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val pad = with(density) { 6.dp.toPx() }
        val maxW = (constraints.maxWidth - 2 * pad).coerceAtLeast(1f)
        val maxH = constraints.maxHeight * 0.8f
        val player = remember(style, maxW, maxH, tpl, family, c, motion) {
            KineticPlayer(DEMO, measurer, density, tpl, style, family, 13.sp, LyricsAlign.CENTER, Ink(c.fixed.text) { c.fixed.accent }, motion, pad, maxW, maxH)
        }
        Box(Modifier.fillMaxSize().drawBehind { with(player) { frame(clock.value) } })
    }
}
