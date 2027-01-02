package com.skarif.kairos.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.R
import com.skarif.kairos.data.AlbumColors
import com.skarif.kairos.data.AppFont
import com.skarif.kairos.data.ArtworkRepository
import com.skarif.kairos.data.ColorStyles
import com.skarif.kairos.data.CUSTOM_FONT_FILE
import com.skarif.kairos.data.Settings
import com.skarif.kairos.data.ThemeMode
import android.content.Context
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.skarif.kairos.data.Look
import com.skarif.kairos.data.AppTemplate
import java.io.File

/** The accent and what is written on it. */
@Immutable
data class Paint(val accent: Color, val onAccent: Color)

/**
 * The design's colour roles. [accent]/[onAccent] come from the album art (or a fixed colour). They change with every
 * song, so they sit in a state of their own: only what shows them follows, not every page that reads any colour.
 */
@Immutable
data class PlayerColors(
    val bg: Color,
    val card: Color,
    val text: Color,
    /** Second lines: [text] seen through, not a fixed grey, so it stays readable over any cover colour. */
    val muted: Color,
    val ink: Color,
    val inkFg: Color,
    val veil: Color,
    val line: Color,
    val sheet: Color,
    /** Tab header panels (Home, Library, Statistics, Search) and the compact title bar. */
    val panel: Color,
    /** Round buttons and pills sitting on a [panel]. */
    val chip: Color,
    /** The collapsed mini player. */
    val mini: Color,
    /** The backdrop's dot pattern. */
    val dots: Color,
    val paint: State<Paint>,
    val dark: Boolean,
    /** Kairos' pure black, for AMOLED screens: cards stand out by their fill and edge, not by light from behind. */
    val pure: Boolean = false,
) {
    val accent: Color get() = paint.value.accent
    val onAccent: Color get() = paint.value.onAccent
    /** Width of every outline: very thin in the dark theme, where a 1 dp line reads as a bright box. */
    val hairlineWidth: Dp get() = if (dark && !pure) 0.5.dp else 1.dp
    /** A soft wash of the accent, used for backgrounds and icon circles. */
    val tint: Color get() = lerp(card, accent, 0.2f)
    /** The one hairline for cards, tiles, rows and panels. */
    val hairline: Color get() = line.copy(alpha = if (pure) line.alpha else if (dark) 0.45f else 0.30f)
    /** A lighter hairline for small controls (round buttons, pills, fields) so they don't look boxed in. */
    val hairlineSoft: Color get() = line.copy(alpha = if (dark) 0.30f else 0.20f)
    /** Cards that sit on the page: a touch see-through, so the cover's colour glows at the edges. */
    val cardSoft: Color get() = card.copy(alpha = if (pure) 1f else if (dark) 0.85f else 0.92f)
}

val LocalPlayerColors = staticCompositionLocalOf<PlayerColors> { error("PlayerTheme missing") }
/** The colour of the cover that is playing, whatever accent the theme uses; null when there is none. */
val LocalCoverColor = androidx.compose.runtime.compositionLocalOf<Color?> { null }

/**
 * Component tokens of the active [AppTemplate], beyond colour: how buttons and cards are built.
 * Read through [P.style]. Kairos' own look is the default.
 */
@Immutable
data class TemplateStyle(
    val template: AppTemplate = AppTemplate.KAIROS,
    /** Cards, chips and round buttons are frosted glass: see-through, with a bright edge (Midnight, Stage). */
    val glass: Boolean = false,
    /** Buttons are rounded squares and cards float on soft coloured shadows (Lavender). */
    val softTiles: Boolean = false,
    /** Colour of the soft shadows. */
    val shadow: Color = Color.Transparent,
    /** Menus, pop-ups and the message bar, in the template's own look (null: Kairos' own). */
    val surfaces: TemplateSurfaces? = null,
)

/**
 * How a template's floating things look: the dim behind menus and pop-ups, the menu and pop-up
 * surface with its rim, the rows inside a menu, and the message bar ("toast").
 */
@Immutable
data class TemplateSurfaces(
    val scrim: Color,
    val sheet: Color,
    /** A bright edge (glass), or Transparent for none. */
    val rim: Color,
    val group: Color,
    val toast: Color,
    val toastFg: Color,
    /** The message bar as a full pill (Lime, Midnight, Stage) rather than a rounded card. */
    val pillToast: Boolean,
    /** Lift menus, pop-ups and the message bar on a soft coloured shadow (Lavender). */
    val softShadow: Boolean = false,
)

val LocalTemplateStyle = staticCompositionLocalOf { TemplateStyle() }

/**
 * Each template's colour roles (see [AppTemplate]); null for Kairos, or when the app is in the
 * other light/dark mode than the template was made for (then the usual palette applies).
 */
internal fun templatePalette(t: AppTemplate, dark: Boolean, paint: State<Paint>): PlayerColors? = when {
    t.dark != null && t.dark != dark -> null
    t == AppTemplate.LIME -> PlayerColors(
        // Near-black with a breath of violet, flat charcoal chips, and lime for whatever is on.
        bg = Color(0xFF09080F), card = Color(0xFF1A1922), text = Color(0xFFF7F6FA), muted = Color(0xA6F7F6FA),
        ink = LimeAccent, inkFg = OnLime, veil = Color(0xB309080F),
        line = Color(0x24FFFFFF), sheet = Color(0xFF14131B),
        panel = Color(0xF209080F), chip = Color(0xFF201F29), mini = Color(0xFF24232D),
        dots = Color.Transparent, paint = paint, dark = true,
    )
    t == AppTemplate.MIDNIGHT -> PlayerColors(
        // Black, with glass a step above it; light comes from the album colour glowing at the top.
        bg = Color.Black, card = Color(0xFF0E0C12), text = Color(0xFFF4F2F8), muted = Color(0xA3F4F2F8),
        ink = Color(0xFFF4F2F8), inkFg = Color.Black, veil = Color(0xB3000000),
        line = Color(0x33FFFFFF), sheet = Color(0xFF0C0A10),
        panel = Color(0xD9060509), chip = Color.White.copy(alpha = 0.08f), mini = Color(0xE6141118),
        dots = Color(0x0FFFFFFF), paint = paint, dark = true,
    )
    // Mono: paper greys, black ink, flat (no glass, no dots). Dark is the same scheme inverted.
    t == AppTemplate.MONO && !dark -> PlayerColors(
        bg = Color(0xFFEEEEEE), card = Color.White, text = Color(0xFF111111), muted = Color(0xFF6B6B6B),
        ink = Color(0xFF111111), inkFg = Color.White, veil = Color(0xB3EEEEEE),
        line = Color(0x1F000000), sheet = Color.White,
        panel = Color(0xFFEEEEEE), chip = Color(0xFFE2E2E2), mini = Color.White,
        dots = Color.Transparent, paint = paint, dark = false,
    )
    t == AppTemplate.MONO -> PlayerColors(
        bg = Color(0xFF111111), card = Color(0xFF1E1E1E), text = Color(0xFFF2F2F2), muted = Color(0xFF8C8C8C),
        ink = Color(0xFFF2F2F2), inkFg = Color(0xFF111111), veil = Color(0xB3111111),
        line = Color(0x24FFFFFF), sheet = Color(0xFF1E1E1E),
        panel = Color(0xFF111111), chip = Color(0xFF2A2A2A), mini = Color(0xFF1E1E1E),
        dots = Color.Transparent, paint = paint, dark = true,
    )
    // Stage, light: the same template on paper. Off-white page, black type and black pill actions.
    t == AppTemplate.STAGE && !dark -> PlayerColors(
        bg = Color(0xFFF3F2EF), card = Color.White, text = Color(0xFF111112), muted = Color(0xB8111112),
        ink = Color(0xFF111112), inkFg = Color(0xFFF3F2EF), veil = Color(0xB3F3F2EF),
        line = Color(0x24000000), sheet = Color.White,
        panel = Color(0xF2F3F2EF), chip = Color.Black.copy(alpha = 0.06f), mini = Color.White,
        dots = Color.Transparent, paint = paint, dark = false,
    )
    // Stage: charcoal page, white type and white pill actions, clear glass round buttons.
    t == AppTemplate.STAGE -> PlayerColors(
        bg = Color(0xFF111112), card = Color(0xFF1F1F21), text = Color(0xFFF2F2F0), muted = Color(0xB8F2F2F0),
        ink = Color(0xFFF2F2F0), inkFg = Color(0xFF111111), veil = Color(0xB3111112),
        line = Color(0x29FFFFFF), sheet = Color(0xFF1A1A1C),
        panel = Color(0xF2111112), chip = Color.White.copy(alpha = 0.07f), mini = Color(0xFF232325),
        dots = Color.Transparent, paint = paint, dark = true,
    )
    else -> null
}

/** Lime's one accent, whatever is playing, and the ink that sits on it. */
internal val LimeAccent = Color(0xFFC8DC50)
internal val OnLime = Color(0xFF15170A)

/**
 * The colours of the layer they are read on: the same `c.text` is white on the page and black on a white card inside it
 * (see [OnTop]), wherever `c` itself was taken. Drawing code can't look that up and uses [fixed], those of where `c` was taken.
 */
@JvmInline
value class Colours(val fixed: PlayerColors) {
    val bg: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.bg
    val card: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.card
    val text: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.text
    val muted: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.muted
    val ink: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.ink
    val inkFg: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.inkFg
    val veil: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.veil
    val line: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.line
    val sheet: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.sheet
    val panel: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.panel
    val chip: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.chip
    val mini: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.mini
    val dots: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.dots
    val accent: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.accent
    val onAccent: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.onAccent
    val tint: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.tint
    val hairline: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.hairline
    val hairlineSoft: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.hairlineSoft
    val cardSoft: Color @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.cardSoft
    val dark: Boolean @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.dark
    val hairlineWidth: Dp @Composable @ReadOnlyComposable get() = LocalPlayerColors.current.hairlineWidth
}

/** The second ink on the light theme's see-through white: a little stronger than on paper. */
internal const val TOP_MUTED = 0xE4151515

/** The light theme: the page is as at night, and cards, bars and sheets on it are white. This is their palette; null when everything has the same one. */
internal class TopLayer(
    val colors: PlayerColors, val scheme: androidx.compose.material3.ColorScheme,
    /** The song's colour that shines through the white. It glides to the next song's: read it while drawing. */
    val glow: State<Color>,
)
internal val LocalTopLayer = staticCompositionLocalOf<TopLayer?> { null }

/** Everything in [content] lies on a white card, bar or sheet in the light theme. Put it around the surface itself. */
@Composable
fun OnTop(on: Boolean = true, content: @Composable () -> Unit) {
    val top = LocalTopLayer.current
    if (!on || top == null || LocalPlayerColors.current === top.colors) { content(); return }
    val style = LocalTextStyle.current
    MaterialTheme(colorScheme = top.scheme) {
        CompositionLocalProvider(LocalPlayerColors provides top.colors, LocalContentColor provides top.colors.text, LocalTextStyle provides style, content = content)
    }
}

/** On the night page of the light theme: a card, bar or button drawn here has to go [OnTop]. */
@Composable @ReadOnlyComposable
internal fun onNightPage(): Boolean = LocalTopLayer.current.let { it != null && it.colors !== LocalPlayerColors.current }

/** A colour picked from the page's palette, as the white layer on top has it; one of its own stays. */
@Composable @ReadOnlyComposable
internal fun Color.onTop(): Color {
    val top = LocalTopLayer.current?.colors ?: return this
    val page = LocalPlayerColors.current
    if (page === top) return this
    return when (this) {
        page.text -> top.text; page.muted -> top.muted; page.card -> top.card; page.cardSoft -> top.cardSoft; page.sheet -> top.sheet
        page.chip -> top.chip; page.tint -> top.tint; page.ink -> top.ink; page.inkFg -> top.inkFg; page.accent -> top.accent; page.onAccent -> top.onAccent
        else -> this
    }
}

object P {
    val colors: Colours
        @Composable @ReadOnlyComposable get() = Colours(LocalPlayerColors.current)
    /** The page is dark, also under the white cards of the light theme. */
    val nightPage: Boolean
        @Composable @ReadOnlyComposable get() = LocalTopLayer.current != null || LocalPlayerColors.current.dark
    /** The active template's component tokens (glass, soft tiles). */
    val style: TemplateStyle
        @Composable @ReadOnlyComposable get() = LocalTemplateStyle.current
}

/** One variable font file, one instance per weight. */
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int): FontFamily = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

/** Urbanist, the design's typeface. */
val Urbanist = variable(R.font.urbanist)
private val inter by lazy { variable(R.font.inter) }
private val outfit by lazy { variable(R.font.outfit) }
private val manrope by lazy { variable(R.font.manrope) }
private val rubik by lazy { variable(R.font.rubik) }
private val jakarta by lazy { variable(R.font.plus_jakarta) }
/** Stage's headings: Bebas Neue, condensed capitals in one weight (lower case draws as capitals too). */
private val bebas by lazy { FontFamily(Font(R.font.bebas_neue, FontWeight.Normal)) }

/**
 * The font file the user picked (Settings > Text and effects). A static font has one weight, so it is
 * registered as Normal and Compose draws bold text with a synthetic bold. Gone or unreadable: Urbanist.
 */
object CustomFont {
    private var loadedVersion = -1
    private var family: FontFamily? = null

    fun familyFor(context: Context, version: Int): FontFamily {
        if (version != loadedVersion) {
            loadedVersion = version
            val file = File(context.filesDir, CUSTOM_FONT_FILE)
            family = if (file.exists()) runCatching { FontFamily(Font(file, FontWeight.Normal)) }.getOrNull() else null
        }
        return family ?: Urbanist
    }
}

fun fontFamilyFor(font: AppFont): FontFamily = when (font) {
    AppFont.CUSTOM -> Urbanist // PlayerTheme asks CustomFont first; this is only the fallback

    AppFont.URBANIST -> Urbanist
    AppFont.INTER -> inter
    AppFont.OUTFIT -> outfit
    AppFont.MANROPE -> manrope
    AppFont.RUBIK -> rubik
    AppFont.JAKARTA -> jakarta
}

/**
 * Type scale from the design. The typeface is a setting: [family] is snapshot state, so every text that
 * reads a style from here is redrawn when it changes. The styles are built once per family, not per read.
 */
object T {
    /** Set by [PlayerTheme] from Settings > Player look > Font. */
    var family: FontFamily by mutableStateOf(Urbanist)
    /** The bold half of a headline ("Make it **yours**"): ExtraBold in Kairos, lighter in the airy templates. */
    var strong: FontWeight by mutableStateOf(FontWeight.ExtraBold)

    /**
     * Each template has its own voice, not just its own colours: Kairos is bold, Lime calm and
     * medium, Midnight thin and quiet, Lavender soft and medium. [tone] picks the weights and sizes.
     */
    private class Styles(f: FontFamily, tone: AppTemplate) {
        private fun w(kairos: Int, lime: Int, midnight: Int, mono: Int) = FontWeight(
            when (tone) { AppTemplate.KAIROS -> kairos; AppTemplate.LIME -> lime; AppTemplate.MIDNIGHT -> midnight; AppTemplate.MONO -> mono; AppTemplate.STAGE -> lime },
        )
        val base = TextStyle(fontFamily = f)
        var h1 = base.copy(
            fontSize = if (tone == AppTemplate.MIDNIGHT) 36.sp else 38.sp,
            lineHeight = 41.sp,
            letterSpacing = if (tone == AppTemplate.KAIROS) (-0.8).sp else (-0.4).sp, fontWeight = w(400, 400, 300, 500),
        )
        var h2 = base.copy(fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp, fontWeight = w(700, 500, 400, 600))
        var big = base.copy(fontSize = 46.sp, lineHeight = 48.sp, letterSpacing = (-1.2).sp, fontWeight = w(700, 500, 300, 600))
        val title = base.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = w(700, 500, 500, 600))
        val body = base.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = w(500, 400, 400, 500))
        val small = base.copy(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = w(500, 400, 400, 500))
        val label = base.copy(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = w(600, 500, 500, 600))
        var kicker = base.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = w(700, 500, 500, 600), letterSpacing = 1.sp)
        val num = small.copy(fontFeatureSettings = "tnum", fontWeight = w(600, 500, 400, 600))
        var hero = big.copy(fontSize = 38.sp, lineHeight = 40.sp)
        var cardTitle = title.copy(fontSize = 17.sp)
        val rowTitle = title.copy(fontSize = 15.sp)
        val bodyLarge = body.copy(fontSize = 16.sp)
        val smallStrong = small.copy(fontWeight = w(600, 500, 500, 600))
        val smallBold = small.copy(fontWeight = w(700, 600, 500, 700))
    }

    /** Stage keeps the body font but sets headings in Bebas Neue, bigger because it is condensed. */
    private fun stage(st: Styles): Styles = st.also {
        val d = TextStyle(fontFamily = bebas, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp)
        it.h1 = d.copy(fontSize = 54.sp, lineHeight = 50.sp)
        it.h2 = d.copy(fontSize = 30.sp, lineHeight = 30.sp)
        it.big = d.copy(fontSize = 64.sp, lineHeight = 58.sp)
        it.hero = d.copy(fontSize = 56.sp, lineHeight = 52.sp)
        it.cardTitle = d.copy(fontSize = 21.sp, lineHeight = 21.sp)
        it.kicker = d.copy(fontSize = 15.sp, lineHeight = 16.sp, letterSpacing = 1.sp)
    }

    /** The active template's type voice (see [Styles]); set by [PlayerTheme]. */
    var tone: AppTemplate by mutableStateOf(AppTemplate.KAIROS)

    private var cached: Triple<FontFamily, AppTemplate, Styles>? = null
    private val styles: Styles
        get() {
            val f = family
            val t = tone
            cached?.let { if (it.first === f && it.second == t) return it.third }
            return Styles(f, t).let { if (t == AppTemplate.STAGE) stage(it) else it }.also { cached = Triple(f, t, it) }
        }

    val h1: TextStyle get() = styles.h1
    val h2: TextStyle get() = styles.h2
    val big: TextStyle get() = styles.big
    val title: TextStyle get() = styles.title
    val body: TextStyle get() = styles.body
    val small: TextStyle get() = styles.small
    val label: TextStyle get() = styles.label
    /** Small caps-style labels above titles ("PLAYING FROM", tile kickers). */
    val kicker: TextStyle get() = styles.kicker
    /** Times and counts: tabular digits, so "1:11" and "8:58" are the same width and don't jitter. */
    val num: TextStyle get() = styles.num
    /** Collection hero titles (over cover art). */
    val hero: TextStyle get() = styles.hero
    /** Titles on cover tiles and big cards. */
    val cardTitle: TextStyle get() = styles.cardTitle
    /** Titles in compact rows (settings, sheets, queue). */
    val rowTitle: TextStyle get() = styles.rowTitle
    /** Inputs and lead paragraphs. */
    val bodyLarge: TextStyle get() = styles.bodyLarge
    /** Small text that needs a little weight (meta lines, badges). */
    val smallStrong: TextStyle get() = styles.smallStrong
    /** Small labels that must stand out (section labels, counts). */
    val smallBold: TextStyle get() = styles.smallBold
}

/** Corner radii, so cards, tiles and rows match across screens. */
object Radius {
    /**
     * Corner scale of the active template: Midnight's glass
     * is tighter. Set by [PlayerTheme]; snapshot state, so every corner follows a template change.
     */
    var scale: Float by mutableStateOf(1f)
    /** Big cards and panels. */
    val card get() = 30.dp * scale
    /** Rows, list items and small cards. */
    val item get() = 24.dp * scale
    /** Small panels inside a card, sheet groups, wide tiles. */
    val medium get() = 20.dp * scale
    /** Cover thumbnails in rows. */
    val art get() = 16.dp * scale
    /** Inner chips, small thumbnails and inputs. */
    val small get() = 12.dp * scale
    /** Tiny marks: progress tracks, skeleton bars, badges. */
    val tiny = 8.dp
}

/** Shapes used across screens. Prefer these to a hand-typed RoundedCornerShape. */
object Shapes {
    /** Fully rounded ends whatever the height (pills, segmented controls). */
    val pill = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)
    val card get() = androidx.compose.foundation.shape.RoundedCornerShape(Radius.card)
    val item get() = androidx.compose.foundation.shape.RoundedCornerShape(Radius.item)
    val medium get() = androidx.compose.foundation.shape.RoundedCornerShape(Radius.medium)
    val art get() = androidx.compose.foundation.shape.RoundedCornerShape(Radius.art)
    val small get() = androidx.compose.foundation.shape.RoundedCornerShape(Radius.small)
    val tiny = androidx.compose.foundation.shape.RoundedCornerShape(Radius.tiny)
}

private fun c0(dark: Boolean, light: Color, night: Color) = if (dark) night else light

/** "Make it **yours**": the design's light/bold headline. Pass pairs of (text, bold). */
fun mixedHeadline(vararg parts: Pair<String, Boolean>): AnnotatedString = buildAnnotatedString {
    parts.forEach { (s, bold) ->
        if (bold) withStyle(SpanStyle(fontWeight = T.strong)) { append(s) } else append(s)
    }
}

/**
 * Every Material role is set, so the few Material parts (dialog, menu, text field, check box, slider)
 * take Kairos' colours rather than Material's default purple-grey.
 */
private fun schemeOf(c: PlayerColors): androidx.compose.material3.ColorScheme {
    val hairline = c.line.compositeOver(c.card)
    val error = Color(0xFFE5484D)
    return if (c.dark) {
        darkColorScheme(
            primary = c.ink, onPrimary = c.inkFg, primaryContainer = c.chip, onPrimaryContainer = c.text,
            secondary = c.ink, onSecondary = c.inkFg, secondaryContainer = c.chip, onSecondaryContainer = c.text,
            tertiary = c.ink, onTertiary = c.inkFg,
            background = c.bg, onBackground = c.text, surface = c.card, onSurface = c.text,
            surfaceVariant = c.chip, onSurfaceVariant = c.muted, surfaceTint = Color.Transparent,
            inverseSurface = c.ink, inverseOnSurface = c.inkFg, inversePrimary = c.inkFg,
            error = error, onError = Color.White, outline = c.muted, outlineVariant = hairline, scrim = Color.Black,
            surfaceBright = c.chip, surfaceDim = c.bg, surfaceContainerLowest = c.bg, surfaceContainerLow = c.card,
            surfaceContainer = c.card, surfaceContainerHigh = c.chip, surfaceContainerHighest = c.chip,
        )
    } else {
        lightColorScheme(
            primary = c.ink, onPrimary = c.inkFg, primaryContainer = c.chip, onPrimaryContainer = c.text,
            secondary = c.ink, onSecondary = c.inkFg, secondaryContainer = c.chip, onSecondaryContainer = c.text,
            tertiary = c.ink, onTertiary = c.inkFg,
            background = c.bg, onBackground = c.text, surface = c.card, onSurface = c.text,
            surfaceVariant = c.chip, onSurfaceVariant = c.muted, surfaceTint = Color.Transparent,
            inverseSurface = c.ink, inverseOnSurface = c.inkFg, inversePrimary = c.inkFg,
            error = error, onError = Color.White, outline = c.muted, outlineVariant = hairline, scrim = Color.Black,
            surfaceBright = c.card, surfaceDim = c.bg, surfaceContainerLowest = c.card, surfaceContainerLow = c.card,
            surfaceContainer = c.card, surfaceContainerHigh = c.card, surfaceContainerHighest = c.chip,
        )
    }
}

@Composable
fun PlayerTheme(settings: Settings, album: AlbumColors?, content: @Composable () -> Unit) {
    // A template made for one mode is always in it, whatever the switch says: its layout in the other mode's colours is no look at all.
    val dark = settings.look.template.dark ?: when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    // Before any child composes, so the first frame already uses the chosen font.
    val look = settings.look
    val context = LocalContext.current
    (if (look.font == AppFont.CUSTOM) CustomFont.familyFor(context, look.fontVersion) else fontFamilyFor(look.font))
        .let { if (T.family !== it) T.family = it }
    val useArt = settings.colorFromArt && album != null
    val useSystem = look.systemColor && Build.VERSION.SDK_INT >= 31
    // Album colours are tuned per theme so the accent never disappears into the background.
    val tuned = remember(useArt, album, settings.fixedColor, dark, useSystem, look.colorStyle) {
        val picked = when {
            useSystem -> context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
            useArt -> album.accent
            else -> settings.fixedColor
        }
        // The style is applied last, so Mono really is grey even if the tuning above would have kept some colour.
        ColorStyles.apply(ArtworkRepository.tuneAccent(picked, dark), look.colorStyle, dark)
    }
    // Mono has no colour at all: the accent is the ink itself.
    val mono = look.template == AppTemplate.MONO
    // Stage is white on charcoal (black on paper in the light mode): colour comes only from the pictures.
    val stage = look.template == AppTemplate.STAGE
    // Lime has one accent of its own, whatever is playing.
    val lime = look.template == AppTemplate.LIME && dark
    val accent = if (lime) LimeAccent else if (mono || stage) (if (dark) Color(0xFFF2F2F2) else Color(0xFF111111)) else Color(tuned)
    val onAccent = if (lime) OnLime else if (mono || stage) (if (dark) Color(0xFF111111) else Color.White) else Color(ArtworkRepository.onColorFor(tuned))

    // Only through [paint]: a new PlayerColors for each song's colour would redraw the whole app.
    val paint = remember { mutableStateOf(Paint(accent, onAccent)) }
    LaunchedEffect(accent, onAccent) {
        paint.value = Paint(accent, onAccent)
    }
    // What the night page under a light theme's cards uses: the accent as the dark theme has it.
    val nightTuned = remember(tuned, useArt, album) { ColorStyles.apply(ArtworkRepository.tuneAccent(if (useSystem) tuned else if (useArt) album.accent else settings.fixedColor, true), look.colorStyle, true) }
    val nightPaint = remember { mutableStateOf(Paint(accent, onAccent)) }
    LaunchedEffect(nightTuned) { nightPaint.value = Paint(Color(nightTuned), Color(ArtworkRepository.onColorFor(nightTuned))) }

    val template = look.template
    val templated = templatePalette(template, dark, paint)
    val activeTemplate = if (templated != null) template else AppTemplate.KAIROS
    val strong = when (activeTemplate) {
        AppTemplate.LIME -> FontWeight.SemiBold
        AppTemplate.MIDNIGHT -> FontWeight.Medium
        AppTemplate.MONO -> FontWeight.Bold
        AppTemplate.STAGE -> FontWeight.Normal // Bebas has one weight: no synthetic bold
        AppTemplate.KAIROS -> FontWeight.ExtraBold
    }
    if (T.strong != strong) T.strong = strong
    if (T.tone != activeTemplate) T.tone = activeTemplate
    val corner = when (activeTemplate) { AppTemplate.MIDNIGHT -> 0.8f; AppTemplate.MONO -> 0.4f; AppTemplate.STAGE -> 0.55f; else -> 1f }
    if (Radius.scale != corner) Radius.scale = corner
    val style = when (activeTemplate) {
        AppTemplate.LIME -> TemplateStyle(
            activeTemplate,
            surfaces = TemplateSurfaces(
                scrim = Color(0xA6000000), sheet = Color(0xFA14131B), rim = Color.White.copy(alpha = 0.08f),
                group = Color.White.copy(alpha = 0.05f), toast = Color(0xF52B2A35), toastFg = Color(0xFFF7F6FA), pillToast = true,
            ),
        )
        AppTemplate.MIDNIGHT -> TemplateStyle(
            activeTemplate, glass = true,
            surfaces = TemplateSurfaces(
                scrim = Color(0xA6000000), sheet = Color(0xF70D0B11), rim = Color.White.copy(alpha = 0.16f),
                group = Color.White.copy(alpha = 0.06f), toast = Color(0xF2181520), toastFg = Color(0xFFF4F2F8), pillToast = true,
            ),
        )
        AppTemplate.MONO -> TemplateStyle(
            activeTemplate,
            surfaces = TemplateSurfaces(
                scrim = Color(0x59000000), sheet = c0(dark, Color.White, Color(0xFF1E1E1E)), rim = Color.Transparent,
                group = c0(dark, Color(0xFFF4F4F4), Color(0xFF2A2A2A)), toast = c0(dark, Color(0xFF111111), Color(0xFFF2F2F2)),
                toastFg = c0(dark, Color.White, Color(0xFF111111)), pillToast = false,
            ),
        )
        AppTemplate.STAGE -> TemplateStyle(
            activeTemplate, glass = true,
            surfaces = TemplateSurfaces(
                scrim = c0(dark, Color(0x59000000), Color(0xA6000000)), sheet = c0(dark, Color(0xFAFFFFFF), Color(0xFA1A1A1C)), rim = c0(dark, Color.Black.copy(alpha = 0.10f), Color.White.copy(alpha = 0.12f)),
                group = c0(dark, Color.Black.copy(alpha = 0.04f), Color.White.copy(alpha = 0.05f)), toast = c0(dark, Color(0xFF111112), Color(0xFFF2F2F0)), toastFg = c0(dark, Color(0xFFF3F2EF), Color(0xFF111111)), pillToast = true,
            ),
        )
        AppTemplate.KAIROS -> TemplateStyle()
    }
    fun kairos(dark: Boolean, paint: State<Paint>) = if (dark && settings.pureBlack) {
        // AMOLED: true black everywhere, surfaces only a step above it, so the whole screen goes
        // dark (before, only the page background changed and every card and button stayed grey).
        PlayerColors(
            bg = Color.Black, card = Color(0xFF18181A), text = Color(0xFFF4F4F0), muted = Color(0xE6F4F4F0),
            ink = Color(0xFFF4F4F0), inkFg = Color.Black, veil = Color(0xE6000000),
            line = Color(0x47FFFFFF), sheet = Color.Black,
            panel = Color(0xF2000000), chip = Color(0xFF2C2C2F), mini = Color(0xF718181A), dots = Color(0x0FFFFFFF),
            paint = paint, dark = true, pure = true,
        )
    } else if (dark) {
        // Neutral greys with the same slight warmth as the light theme's off-white, instead of flat #2A2A2A, which looked
        // muddy over a coloured background. Elevation goes bg < card < chip.
        PlayerColors(
            bg = Color(0xFF121211), card = Color(0xFF1D1D1B), text = Color(0xFFF4F4F0), muted = Color(0xE3F4F4F0),
            // ink = the selected pill and the big round buttons: a soft stone, not near-white glare.
            ink = Color(0xFFDEDED8), inkFg = Color(0xFF151515), veil = Color(0xD10E0E10),
            line = Color(0x29FFFFFF), sheet = Color(0xFF1D1D1B),
            panel = Color(0xEB161615), chip = Color(0xFF2B2B29), mini = Color(0xF2262624), dots = Color(0x14FFFFFF),
            paint = paint, dark = true,
        )
    } else {
        PlayerColors(
            bg = Color(0xFFF7F7F4), card = Color.White, text = Color(0xFF151515), muted = Color(0xD1151515),
            ink = Color(0xFF151515), inkFg = Color.White, veil = Color(0x9EFAFAF7),
            line = Color(0x24151515), sheet = Color(0xFFF7F7F4),
            panel = Color.White.copy(alpha = 0.92f), chip = Color(0xFFF7F7F4), mini = Color(0xF5FFFFFF), dots = Color(0x337F7F7F),
            paint = paint, dark = false,
        )
    }
    // The light theme is the dark one with a white upper layer: a picture made pale enough for dark words had no colour left.
    val layered = !dark && templated == null && settings.blurBackground && look.background != com.skarif.kairos.data.BackgroundMode.SOLID
    val target = templated ?: kairos(dark || layered, if (layered) nightPaint else paint)
    // Switching light/dark (or to AMOLED) fades the surfaces instead of snapping.
    val fadeSpec = tween<Color>(300)
    @Composable fun fade(to: Color): Color = animateColorAsState(to, fadeSpec, label = "themeColor").value
    val c = target.copy(
        bg = fade(target.bg), card = fade(target.card), text = fade(target.text), muted = fade(target.muted),
        ink = fade(target.ink), inkFg = fade(target.inkFg), veil = fade(target.veil), line = fade(target.line),
        sheet = fade(target.sheet), panel = fade(target.panel), chip = fade(target.chip), mini = fade(target.mini),
        dots = fade(target.dots),
    )
    // No accent in it: Material hands the scheme down in a way that redraws everything when it changes.
    val scheme = remember(c) { schemeOf(c) }
    val glow = animateColorAsState(Color(nightTuned), tween(700), label = "glow")
    val top = remember(layered, settings.pureBlack) { if (layered) kairos(false, paint).copy(muted = Color(TOP_MUTED)).let { TopLayer(it, schemeOf(it), glow) } else null }
    val selection = TextSelectionColors(handleColor = accent, backgroundColor = accent.copy(alpha = 0.35f))
    // Interface size: the whole UI (spacing and text together) scales, like Android's Display size.
    val base = LocalDensity.current
    val k = look.uiScale.coerceIn(Look.MIN_UI_SCALE, Look.MAX_UI_SCALE)
    val density = if (k == 1f) base else Density(base.density * k, base.fontScale)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalCoverShape provides look.coverShape,
            LocalPlayerColors provides c,
            LocalTopLayer provides top,
            LocalCoverColor provides album?.let { Color(it.accent) },
            LocalTemplateStyle provides style,
            LocalTextSelectionColors provides selection,
            LocalContentColor provides c.text,
            LocalTextStyle provides T.body,
            content = content,
        )
    }
}
