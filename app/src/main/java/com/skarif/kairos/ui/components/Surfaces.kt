package com.skarif.kairos.ui.components

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.skarif.kairos.ui.theme.OnTop
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.ceil
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import com.skarif.kairos.ui.motion.Motion
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.graphics.ComposeShader
import android.graphics.PorterDuff
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.theme.T

/*
 * Small building blocks the screens share, so a card, a section title or a progress bar is written
 * once and looks the same everywhere. Colours, radii and the hairline come from the theme tokens
 * (P.colors.cardSoft, P.colors.hairline, Radius), so a change there reaches every screen.
 */

/**
 * What fills a card or a panel over the scenes: the soft wallpaper shows through a light tint, like frosted glass, and
 * words still read on it. Null with any other background: cards are solid there.
 */
@Composable
internal fun frostFill(): Color? {
    if (!P.colors.dark && P.nightPage) return topWhite()
    val back = LocalBackdrop.current
    if (!LocalOnGlass.current && (P.style.template != com.skarif.kairos.data.AppTemplate.KAIROS || !back.enabled || back.mode != com.skarif.kairos.data.BackgroundMode.SCENE)) return null
    if (!P.colors.dark) return Color.White.copy(alpha = 0.38f)
    // On a sheet or a menu, which are grey glass themselves, and on the light theme's night page, a card stays grey.
    if (LocalOnGlass.current || com.skarif.kairos.ui.theme.LocalTopLayer.current != null) return Color(0xFF3A3A45).copy(alpha = 0.46f)
    return cardGlass(pageHue())
}

/** The colour the page's picture is painted in: the cover's own, whatever accent the theme uses. */
@Composable
internal fun pageHue(): Color = com.skarif.kairos.ui.theme.LocalCoverColor.current ?: LocalBackdrop.current.tints?.a ?: P.colors.accent

/** Light and strength of the dark theme's cards and header: clear glass, as bright as white words allow. Over a pale cover ([paleness]) the firm ones. */
internal const val CARD_LIGHT = 0.40f
internal const val CARD_GLASS = 0.58f
internal const val CARD_LIGHT_FIRM = 0.26f
internal const val CARD_GLASS_FIRM = 0.72f

/** Light and strength of the dark theme's bars, which pages pass under. */
internal const val BAR_LIGHT = 0.33f
internal const val BAR_LIGHT_FIRM = 0.24f
internal const val BAR_GLASS = 0.56f

/** How much light falls on a clear pane's top left corner in the dark theme, and on a bar's, where covers pass under the words. */
private const val PANE_SHINE = 0.15f
private const val BAR_SHINE = 0.08f

/** How much of the song's colour the header and the bottom panel take: about half a card's, so the frame stays calm. */
internal const val PANEL_COLOUR = 0.28f

/** The dark theme's cards. */
internal fun cardGlass(hue: Color, colour: Float = GLASS_COLOUR): Color = paleness(hue).let { p ->
    deepGlass(hue, CARD_LIGHT + (CARD_LIGHT_FIRM - CARD_LIGHT) * p, colour).copy(alpha = CARD_GLASS + (CARD_GLASS_FIRM - CARD_GLASS) * p)
}

/** The dark theme's header: a card's glass with less of the song's colour in it. */
internal fun headerGlass(hue: Color): Color = cardGlass(hue, PANEL_COLOUR)

/** The dark theme's dock and small title bar, likewise calmer than a card. */
internal fun barGlass(hue: Color): Color = deepGlass(hue, BAR_LIGHT + (BAR_LIGHT_FIRM - BAR_LIGHT) * paleness(hue), PANEL_COLOUR).copy(alpha = BAR_GLASS)

/** Whether a card here is Kairos' clear glass, with light on its edge: over its moving pictures in the dark theme, everywhere on the light one's page. Not on a sheet. */
@Composable
internal fun clearPane(): Boolean =
    !LocalOnGlass.current && if (P.colors.dark) com.skarif.kairos.ui.theme.LocalTopLayer.current == null && frostFill() != null else P.nightPage

/** A dark pane's [fill] with light falling on it from its top left corner, in one go. */
internal fun shine(fill: Color, bar: Boolean = false): Brush {
    val lit = Color.White.copy(alpha = if (bar) BAR_SHINE else PANE_SHINE).compositeOver(fill)
    return Brush.linearGradient(0f to lit, 0.45f to fill, 1f to fill)
}

/** The light on a clear pane's edge: bright where it falls, faint between, bright again at the far corner. */
internal fun edgeLight(dark: Boolean, end: Offset = Offset.Infinite): Brush = Brush.linearGradient(
    0f to Color.White, 0.12f to Color.White.copy(alpha = 0.75f),
    0.42f to Color.White.copy(alpha = if (dark) 0.30f else 0.45f), 0.62f to Color.White.copy(alpha = if (dark) 0.30f else 0.45f),
    0.9f to Color.White.copy(alpha = 0.85f), 1f to Color.White.copy(alpha = 0.7f), start = Offset.Zero, end = end,
)

private val EDGE = 1.2.dp

/** A clear pane's bright edge. One thin line, in place of the hairline it would have. */
internal fun Modifier.clearEdge(shape: androidx.compose.ui.graphics.Shape, dark: Boolean): Modifier = border(EDGE, edgeLight(dark), shape)

/** The bright edge of a bar that runs from side to side: only where it faces the page. [top]: it hangs from the bottom of the screen. */
internal fun DrawScope.barEdge(shape: androidx.compose.ui.graphics.Shape, dark: Boolean, top: Boolean = false, height: Float = size.height) {
    val line = EDGE.toPx()
    val past = 40.dp.toPx() // the other end of the outline, well off the bar
    val whole = Size(size.width + 2 * line, height + past)
    clipRect(0f, size.height - height, size.width, size.height) {
        translate(-line, if (top) line / 2 else size.height - height - past - line / 2) {
            drawOutline(shape.createOutline(whole, layoutDirection, this), edgeLight(dark, Offset(whole.width, whole.height)), style = Stroke(line))
        }
    }
}

/**
 * Frosted white: the blurred page, white tinted with the song's colour, and light falling across it. (A real luminosity blend
 * looks the same this light, but made the chip read the screen back for every card: scrolling was twice as slow as in the dark theme.)
 */
internal const val TOP_WHITE = 0.60f

/**
 * How much of the song's colour is in that white: a trace, or so thin a white goes grey ("muddy"). Much more white than this
 * and the panels are blank paper patches on the page.
 */
internal const val TOP_HUE = 0.045f

/** The bottom panel (mini player and dock) in the light theme: the header's frosted white, calmer — less white, half the song's colour — so it belongs to the page under it. */
internal const val PANEL_WHITE = 0.44f
internal const val PANEL_HUE = TOP_HUE / 2

/** [solid], or frosted white where that is a white card of the light theme. */
@Composable
internal fun frostedWhite(solid: Color): Color = if (!P.colors.dark && P.nightPage) topWhite() else solid

/** That white with a [share] of the song's colour in it, for what is filled with one colour. */
@Composable
internal fun topWhite(share: Float = TOP_HUE, alpha: Float = TOP_WHITE): Color = androidx.compose.ui.graphics.lerp(Color.White, P.colors.accent, share).copy(alpha = alpha)

/** Fills a pane with [top] (running to [bottom]); in the light theme light falls across it. */
@Composable
internal fun Modifier.pane(top: Color, bottom: Color = top): Modifier =
    if (P.colors.dark || com.skarif.kairos.ui.theme.LocalTopLayer.current == null) background(if (top == bottom) SolidColor(top) else Brush.verticalGradient(listOf(top, bottom)))
    else drawWithCache {
        val brush = paneBrush(size, top, bottom)
        onDrawBehind { drawRect(brush) }
    }

/**
 * The colour and the light falling across it from its top corner, painted in one go. As layers each pane was as many draws
 * and blends for the graphics chip, and a page has dozens (measured: 5 to 20% more of its time). No grain: it is dark specks, and looked like dirt.
 */
internal fun paneBrush(size: Size, top: Color, bottom: Color = top): ShaderBrush {
    val light = LinearGradientShader(
        Offset.Zero, Offset(size.width, size.height),
        listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.16f)), listOf(0f, 0.5f, 1f),
    )
    return ShaderBrush(ComposeShader(LinearGradientShader(Offset.Zero, Offset(0f, size.height), listOf(top, bottom)), light, PorterDuff.Mode.SRC_OVER))
}

/** A bar's frosted white over the page's own blur ([shared], see [LocalSharedBlur]), which lies [at] this far from the bar. */
internal fun DrawScope.frostBar(shared: GraphicsLayer, hue: Color, at: Offset = Offset.Zero, white: Float = TOP_WHITE, share: Float = TOP_HUE) {
    translate(-at.x, -at.y) { drawLayer(shared) }
    drawRect(paneBrush(size, androidx.compose.ui.graphics.lerp(Color.White, hue, share).copy(alpha = white)))
}

/** What a control is let into on a frosted card or sheet (the track of a switcher, a plain pill): a shade of the glass itself. [solid] anywhere else. */
@Composable
internal fun wellFill(solid: Color): Color =
    if (!P.colors.dark && P.nightPage) Color.Black.copy(alpha = 0.06f) else if (frostFill() == null) solid else if (P.colors.dark) Color.Black.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.4f)

/** One row of a list that lies on a single frosted panel over the scenes: its [first] and [last] rows round the corners. [gap]: what the list leaves between rows, filled too. */
@Composable
internal fun Modifier.listPanel(first: Boolean = true, last: Boolean = true, inset: Dp = 8.dp, gap: Dp = 0.dp): Modifier {
    // On the light theme's night page the panel takes the calmer white of the bottom panel, not a card's.
    val fill = (if (!P.colors.dark && P.nightPage) topWhite(alpha = PANEL_WHITE) else frostFill()) ?: return this
    val edge = Color.White.copy(alpha = if (P.colors.dark) 0.14f else 0.55f)
    val top = if (first) Radius.card else 0.dp
    val end = if (last) Radius.card else 0.dp
    return padding(horizontal = inset).drawWithCache {
        val panel = RoundedCornerShape(top, top, end, end).createOutline(Size(size.width, size.height + if (last) 0f else gap.toPx()), layoutDirection, this)
        onDrawBehind { drawOutline(panel, fill); drawOutline(panel, edge, style = androidx.compose.ui.graphics.drawscope.Stroke(0.75.dp.toPx())) }
    }.padding(top = if (first) PANEL_ROOM else 0.dp, bottom = if (last) PANEL_ROOM else 0.dp)
}

/** Room between a panel's edge and its first and last rows, so a filled row (the playing one) stays inside the round corners. */
internal val PANEL_ROOM = 8.dp

/**
 * The app's card surface: clipped to [radius], filled with [color] and edged with the hairline.
 * Chain click handlers, padding and sharedCard before or after it as usual.
 */
@Composable
fun Modifier.cardSurface(radius: Dp = Radius.card, color: Color = P.colors.cardSoft): Modifier {
    // One with a colour of its own keeps it.
    val frost = frostFill()?.takeIf { color.copy(alpha = 1f) == P.colors.card }
    @Suppress("NAME_SHADOWING") val color = frost ?: color
    val shape = RoundedCornerShape(radius)
    val st = P.style
    // Lavender: cards float on a soft lilac shadow. Glass templates: a brighter edge, like light on glass.
    val lifted = if (st.softTiles) this.shadow(14.dp, shape, ambientColor = st.shadow.copy(alpha = 0.18f), spotColor = st.shadow.copy(alpha = 0.22f)) else this.depth(shape)
    val edge = if (st.glass) P.colors.line else P.colors.hairline
    // Mono: flat paper, no outline. Lime: flat charcoal, no outline.
    if (st.template == com.skarif.kairos.data.AppTemplate.MONO || st.template == com.skarif.kairos.data.AppTemplate.LIME) return lifted.clip(shape).background(color)
    if (st.glass) return lifted.clip(shape).background(color).border(P.colors.hairlineWidth, edge, shape)
    // Kairos: lit from above, a faint sheen in the fill and a brighter top edge fading into the hairline.
    val dark = P.colors.dark
    val sheen = Color.White.copy(alpha = if (dark) 0.035f else 0.10f)
    val rim = Color.White.copy(alpha = if (dark) 0.11f else 0.7f)
    // Clear glass: its own light and edge.
    if (frost != null && clearPane()) return lifted.clip(shape).then(if (dark) Modifier.background(shine(color)) else Modifier.pane(color)).clearEdge(shape, dark)
    // Fill and sheen in one go: each see-through layer over a whole card costs the graphics chip as much as the card itself.
    return lifted.clip(shape).then(sheen.compositeOver(color).let { if (frost != null) Modifier.pane(it, color) else Modifier.background(Brush.verticalGradient(listOf(it, color))) })
        .border(P.colors.hairlineWidth, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(rim, edge)), shape)
}

/**
 * A soft shadow under anything that sits on the blurred page, so it floats on it. Drawn only outside
 * [shape]: see-through glass stays clean and the blur itself is never washed. Put it before the clip.
 */
@Composable
fun Modifier.depth(shape: Shape, blur: Dp = 12.dp): Modifier {
    // Mono is flat paper.
    if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) return this
    val color = Color.Black.copy(alpha = if (P.colors.dark) 0.45f else 0.20f).toArgb()
    return drawWithCache {
        // The shadow is baked once per size into a small bitmap and only drawn after that. Drawn live, a
        // shadow layer under an inverse clip was blurred again on every frame for every button and card on
        // screen (a dozen on Home), and was most of the render thread's work while scrolling.
        val r = blur.toPx()
        val pad = ceil(r * 2f + r / 3f)
        val w = ceil((size.width + 2f * pad) / DEPTH_SCALE).toInt().coerceAtLeast(1)
        val h = ceil((size.height + 2f * pad) / DEPTH_SCALE).toInt().coerceAtLeast(1)
        // Rows and buttons of one size share one shadow: baking it again for each that scrolled in ran on the main thread.
        val image = bakedShadows.getOrBake(BakedShadow(shape, size, layoutDirection, density, r, color)) {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }.asAndroidPath()
        path.transform(android.graphics.Matrix().apply { setTranslate(pad, pad); postScale(1f / DEPTH_SCALE, 1f / DEPTH_SCALE) })
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bitmap).run {
            // Only the shadow outside the shape, as before: the surface itself may be see-through.
            clipOutPath(path)
            drawPath(path, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                setShadowLayer(r / DEPTH_SCALE, 0f, r / 3f / DEPTH_SCALE, color)
            })
        }
        bitmap.asImageBitmap()
        }
        val at = IntOffset(-pad.toInt(), -pad.toInt())
        val shown = IntSize((w * DEPTH_SCALE).toInt(), (h * DEPTH_SCALE).toInt())
        onDrawBehind { drawImage(image, dstOffset = at, dstSize = shown, filterQuality = FilterQuality.Low) }
    }
}

/** What a baked shadow looks like depends on these and nothing else. */
private data class BakedShadow(
    val shape: Shape, val size: androidx.compose.ui.geometry.Size, val direction: androidx.compose.ui.unit.LayoutDirection,
    val density: Float, val blur: Float, val color: Int,
)

/** The last shadows baked, up to 3 MB. Drawing is on the main thread only. */
private val bakedShadows = object : android.util.LruCache<BakedShadow, androidx.compose.ui.graphics.ImageBitmap>(3 * 1024 * 1024) {
    override fun sizeOf(key: BakedShadow, value: androidx.compose.ui.graphics.ImageBitmap) = value.width * value.height * 4
}

private inline fun android.util.LruCache<BakedShadow, androidx.compose.ui.graphics.ImageBitmap>.getOrBake(
    key: BakedShadow, bake: () -> androidx.compose.ui.graphics.ImageBitmap,
): androidx.compose.ui.graphics.ImageBitmap = get(key) ?: bake().also { put(key, it) }

/** The baked shadow is this much smaller than shown; it is a blur, so stretching it back loses nothing. */
private const val DEPTH_SCALE = 4f

/** A hair-thin edge on cover art, so a white (or black) cover keeps its shape on a page of the same colour. */
@Composable
fun Modifier.coverEdge(shape: Shape): Modifier =
    border(0.5.dp, if (P.colors.dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f), shape)

/**
 * A section heading with an optional match count and an optional pill action on the right ("See all").
 * Side margin is the page margin. Marked as a heading for screen readers; a count is read with it.
 */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    count: Int? = null,
) {
    val c = P.colors
    when (P.style.template) {
        // Midnight: a small spaced-out label and a plain "See all".
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> {
            Row(modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (count != null) "$title · $count" else title).uppercase(), Modifier.weight(1f).semantics { heading() },
                    style = T.kicker.copy(letterSpacing = 2.sp), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (action != null) Text(action, Modifier.padding(vertical = 10.dp).cardClick(action, onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp), style = T.small, color = c.text)
            }
            return
        }
        // Lime: a calm title and a plain grey "See all".
        com.skarif.kairos.data.AppTemplate.LIME -> {
            Row(modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (count != null) "$title  $count" else title, Modifier.weight(1f).semantics { heading() }, style = T.h2, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (action != null) Text(action, Modifier.cardClick(action, onClick = onAction).padding(horizontal = 6.dp, vertical = 15.dp), style = T.small, color = c.muted)
            }
            return
        }
        // Mono: a bold small title and a plain grey "See all".
        com.skarif.kairos.data.AppTemplate.MONO -> {
            Row(modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (count != null) "$title  $count" else title, Modifier.weight(1f).semantics { heading() },
                    style = T.title.copy(fontSize = 18.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (action != null) Text(action, Modifier.padding(vertical = 10.dp).cardClick(action, onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp), style = T.small, color = c.muted)
            }
            return
        }
        else -> Unit
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f).semantics(mergeDescendants = true) {
                heading()
                if (count != null) contentDescription = "$title, $count"
            },
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, Modifier.weight(1f, fill = false), style = T.h2, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (count != null) Text("$count", Modifier.padding(bottom = 3.dp), style = T.smallStrong, color = c.muted)
        }
        if (action != null) {
            // A plain word, tall enough to tap (48 dp).
            Text(action, Modifier.cardClick(action, onClick = onAction).padding(horizontal = 6.dp, vertical = 15.dp), style = T.small, color = c.muted)
        }
    }
}

/** The heading of a card or a settings group: the same type as [SectionTitle], and a heading for screen readers. */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.settingAnchor(text).semantics { heading() }, style = T.h2, color = P.colors.text)
}

/**
 * A level above sections: where the content below comes from (this phone, a streaming service).
 * A small tracked label with an icon and a hairline, so it reads as a divider and not as another section.
 */
@Composable
fun GroupLabel(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val c = P.colors
    Row(
        modifier.fillMaxWidth().padding(horizontal = 18.dp).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = c.muted, modifier = Modifier.size(14.dp))
        Text(title.uppercase(), style = T.small.copy(fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(1.dp).background(c.hairlineSoft))
    }
}

/** A thin rounded bar filled to [fraction] (0..1): top songs, top artists, any "share of the total". */
@Composable
fun ShareBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 7.dp) {
    val r = RoundedCornerShape(height / 2)
    // Fills in from the left when it appears, and eases when the value changes. Drawn, not laid out,
    // so the animation never recomposes.
    val fill = remember { Animatable(0f) }
    LaunchedEffect(fraction) { fill.animateTo(fraction.coerceIn(0.02f, 1f), Motion.spatial()) }
    Box(
        modifier.fillMaxWidth().height(height).clip(r).background(P.colors.text.copy(alpha = 0.08f))
            .drawBehind { drawRoundRect(color, size = Size(size.width * fill.value, size.height), cornerRadius = CornerRadius(size.height / 2)) },
    )
}

/** Runs [action] (usually "scroll to the top") when the person taps the dock's [tab] again. */
@Composable
fun OnTabReselected(vm: MainViewModel, tab: String, action: suspend () -> Unit) {
    LaunchedEffect(Unit) { vm.tabReselected.collect { if (it == tab) action() } }
}
