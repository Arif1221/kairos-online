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
import java.io.File

/** The design's colour roles. [accent]/[onAccent] come from the album art (or a fixed colour). */
@Immutable
data class PlayerColors(
    val bg: Color,
    val card: Color,
    val text: Color,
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
    val accent: Color,
    val onAccent: Color,
    val dark: Boolean,
) {
    /** Width of every outline: very thin in the dark theme, where a 1 dp line reads as a bright box. */
    val hairlineWidth: Dp get() = if (dark) 0.5.dp else 1.dp
    /** A soft wash of the accent, used for backgrounds and icon circles. */
    val tint: Color get() = lerp(card, accent, 0.2f)
    /** The one hairline for cards, tiles, rows and panels. */
    val hairline: Color get() = line.copy(alpha = if (dark) 0.45f else 0.30f)
    /** A lighter hairline for small controls (round buttons, pills, fields) so they don't look boxed in. */
    val hairlineSoft: Color get() = line.copy(alpha = if (dark) 0.30f else 0.20f)
    /** Cards that sit on the page: a touch see-through, so the cover's colour glows at the edges. */
    val cardSoft: Color get() = card.copy(alpha = if (dark) 0.85f else 0.92f)
}

val LocalPlayerColors = staticCompositionLocalOf<PlayerColors> { error("PlayerTheme missing") }

object P {
    val colors: PlayerColors
        @Composable @ReadOnlyComposable get() = LocalPlayerColors.current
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

    private class Styles(f: FontFamily) {
        val base = TextStyle(fontFamily = f)
        val h1 = base.copy(fontSize = 38.sp, lineHeight = 41.sp, letterSpacing = (-0.8).sp, fontWeight = FontWeight.Normal)
        val h2 = base.copy(fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp, fontWeight = FontWeight.Bold)
        val big = base.copy(fontSize = 46.sp, lineHeight = 48.sp, letterSpacing = (-1.2).sp, fontWeight = FontWeight.Bold)
        val title = base.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        val body = base.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
        val small = base.copy(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
        val label = base.copy(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
        val kicker = base.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        val num = small.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold)
        val hero = big.copy(fontSize = 38.sp, lineHeight = 40.sp)
        val cardTitle = title.copy(fontSize = 17.sp)
        val rowTitle = title.copy(fontSize = 15.sp)
        val bodyLarge = body.copy(fontSize = 16.sp)
        val smallStrong = small.copy(fontWeight = FontWeight.SemiBold)
        val smallBold = small.copy(fontWeight = FontWeight.Bold)
    }

    private var cached: Pair<FontFamily, Styles>? = null
    private val styles: Styles
        get() {
            val f = family
            cached?.let { if (it.first === f) return it.second }
            return Styles(f).also { cached = f to it }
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
    /** Big cards and panels. */
    val card = 30.dp
    /** Rows, list items and small cards. */
    val item = 24.dp
    /** Small panels inside a card, sheet groups, wide tiles. */
    val medium = 20.dp
    /** Cover thumbnails in rows. */
    val art = 16.dp
    /** Inner chips, small thumbnails and inputs. */
    val small = 12.dp
    /** Tiny marks: progress tracks, skeleton bars, badges. */
    val tiny = 8.dp
}

/** Shapes used across screens. Prefer these to a hand-typed RoundedCornerShape. */
object Shapes {
    /** Fully rounded ends whatever the height (pills, segmented controls). */
    val pill = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)
    val card = androidx.compose.foundation.shape.RoundedCornerShape(Radius.card)
    val item = androidx.compose.foundation.shape.RoundedCornerShape(Radius.item)
    val medium = androidx.compose.foundation.shape.RoundedCornerShape(Radius.medium)
    val art = androidx.compose.foundation.shape.RoundedCornerShape(Radius.art)
    val small = androidx.compose.foundation.shape.RoundedCornerShape(Radius.small)
    val tiny = androidx.compose.foundation.shape.RoundedCornerShape(Radius.tiny)
}

/** "Make it **yours**": the design's light/bold headline. Pass pairs of (text, bold). */
fun mixedHeadline(vararg parts: Pair<String, Boolean>): AnnotatedString = buildAnnotatedString {
    parts.forEach { (s, bold) ->
        if (bold) withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(s) } else append(s)
    }
}

@Composable
fun PlayerTheme(settings: Settings, album: AlbumColors?, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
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
    // Not animated. A 700 ms fade to each song's colour changed the app's colours on every frame
    // of it, and every screen (the open player included) reads them: the whole app recomposed
    // 40-odd times on each song change, which is the stutter when a song changes. The background
    // already crossfades between songs, so the switch doesn't look abrupt.
    val accent = Color(tuned)
    val onAccent = Color(ArtworkRepository.onColorFor(tuned))

    val target = if (dark && settings.pureBlack) {
        // AMOLED: true black everywhere, surfaces only a step above it, so the whole screen goes
        // dark (before, only the page background changed and every card and button stayed grey).
        PlayerColors(
            bg = Color.Black, card = Color(0xFF0E0E0F), text = Color(0xFFF4F4F0), muted = Color(0xFF9C9C97),
            ink = Color(0xFFF4F4F0), inkFg = Color.Black, veil = Color(0xE6000000),
            line = Color(0x24FFFFFF), sheet = Color.Black,
            panel = Color(0xF2000000), chip = Color(0xFF19191A), mini = Color(0xF70E0E0F), dots = Color(0x0FFFFFFF),
            accent = accent, onAccent = onAccent, dark = true,
        )
    } else if (dark) {
        // Neutral greys with the same slight warmth as the light theme's off-white, instead of flat #2A2A2A, which looked
        // muddy over a coloured background. Elevation goes bg < card < chip.
        PlayerColors(
            bg = Color(0xFF121211), card = Color(0xFF1D1D1B), text = Color(0xFFF4F4F0), muted = Color(0xFFA9A9A3),
            // ink = the selected pill and the big round buttons: a soft stone, not near-white glare.
            ink = Color(0xFFDEDED8), inkFg = Color(0xFF151515), veil = Color(0xD10E0E10),
            line = Color(0x29FFFFFF), sheet = Color(0xFF1D1D1B),
            panel = Color(0xEB161615), chip = Color(0xFF2B2B29), mini = Color(0xF2262624), dots = Color(0x14FFFFFF),
            accent = accent, onAccent = onAccent, dark = true,
        )
    } else {
        PlayerColors(
            bg = Color(0xFFF7F7F4), card = Color.White, text = Color(0xFF151515), muted = Color(0xFF5C5C58),
            ink = Color(0xFF151515), inkFg = Color.White, veil = Color(0x9EFAFAF7),
            line = Color(0x24151515), sheet = Color(0xFFF7F7F4),
            panel = Color.White.copy(alpha = 0.92f), chip = Color(0xFFF7F7F4), mini = Color(0xF5FFFFFF), dots = Color(0x337F7F7F),
            accent = accent, onAccent = onAccent, dark = false,
        )
    }
    // Switching light/dark (or to AMOLED) fades the surfaces instead of snapping. The accent already animates above.
    val fadeSpec = tween<Color>(300)
    @Composable fun fade(to: Color): Color = animateColorAsState(to, fadeSpec, label = "themeColor").value
    val c = target.copy(
        bg = fade(target.bg), card = fade(target.card), text = fade(target.text), muted = fade(target.muted),
        ink = fade(target.ink), inkFg = fade(target.inkFg), veil = fade(target.veil), line = fade(target.line),
        sheet = fade(target.sheet), panel = fade(target.panel), chip = fade(target.chip), mini = fade(target.mini),
        dots = fade(target.dots),
    )
    // Every Material role is set, so the few Material parts (dialog, menu, text field, check box, slider)
    // take Kairos' colours rather than Material's default purple-grey.
    val hairline = c.line.compositeOver(c.card)
    val error = Color(0xFFE5484D)
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent, onPrimary = onAccent, primaryContainer = c.tint, onPrimaryContainer = c.text,
            secondary = c.ink, onSecondary = c.inkFg, secondaryContainer = c.chip, onSecondaryContainer = c.text,
            tertiary = accent, onTertiary = onAccent,
            background = c.bg, onBackground = c.text, surface = c.card, onSurface = c.text,
            surfaceVariant = c.chip, onSurfaceVariant = c.muted, surfaceTint = Color.Transparent,
            inverseSurface = c.ink, inverseOnSurface = c.inkFg, inversePrimary = accent,
            error = error, onError = Color.White, outline = c.muted, outlineVariant = hairline, scrim = Color.Black,
            surfaceBright = c.chip, surfaceDim = c.bg, surfaceContainerLowest = c.bg, surfaceContainerLow = c.card,
            surfaceContainer = c.card, surfaceContainerHigh = c.chip, surfaceContainerHighest = c.chip,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onAccent, primaryContainer = c.tint, onPrimaryContainer = c.text,
            secondary = c.ink, onSecondary = c.inkFg, secondaryContainer = c.chip, onSecondaryContainer = c.text,
            tertiary = accent, onTertiary = onAccent,
            background = c.bg, onBackground = c.text, surface = c.card, onSurface = c.text,
            surfaceVariant = c.chip, onSurfaceVariant = c.muted, surfaceTint = Color.Transparent,
            inverseSurface = c.ink, inverseOnSurface = c.inkFg, inversePrimary = accent,
            error = error, onError = Color.White, outline = c.muted, outlineVariant = hairline, scrim = Color.Black,
            surfaceBright = c.card, surfaceDim = c.bg, surfaceContainerLowest = c.card, surfaceContainerLow = c.card,
            surfaceContainer = c.card, surfaceContainerHigh = c.card, surfaceContainerHighest = c.chip,
        )
    }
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
            LocalTextSelectionColors provides selection,
            LocalContentColor provides c.text,
            LocalTextStyle provides T.body,
            content = content,
        )
    }
}
