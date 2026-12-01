package com.skarif.kairos.data

/**
 * A whole-app look in one tap: colours for every surface, button shapes, type weight, the
 * background, the player layout and the cover shape, taken from a reference design. The colour
 * roles live in PlayerTheme (see templatePalette) and the component tokens in TemplateStyle; this
 * file is the data: which settings each template sets, and which light/dark mode it is made for.
 *
 * Applying a template sets those settings once; everything stays adjustable afterwards, and the
 * template's colours apply as long as the app is in the mode it was made for.
 */
enum class AppTemplate(val label: String, val blurb: String, val dark: Boolean?) {
    KAIROS("Kairos", "The app as it ships: warm neutrals, the album's colour, bold titles", null),
    MEADOW(
        "Meadow",
        "Photo-led and airy: the cover fills the page, frosted glass buttons and chips, white pill actions, light type",
        false,
    ),
    MIDNIGHT(
        "Midnight",
        "Black and glass: a round cover in the middle, soft colour glowing from the top, thin type, a floating glass dock",
        true,
    ),
    LAVENDER(
        "Lavender",
        "Soft and calm: pale lilac pages, white rounded-square buttons with soft shadows, a round cover, a dark play button",
        false,
    );

    /** The settings this template sets. The user's other choices (lyrics, dock buttons, quality…) stay. */
    fun applyTo(s: Settings): Settings {
        val l = s.look.copy(template = this)
        return when (this) {
            KAIROS -> s.copy(
                look = l.copy(
                    background = BackgroundMode.GRADIENT, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.URBANIST, colorStyle = ColorStyle.NATURAL,
                ),
                themeMode = ThemeMode.SYSTEM, pureBlack = false,
            )
            MEADOW -> s.copy(
                look = l.copy(
                    background = BackgroundMode.ARTWORK, layout = PlayerLayout.PHOTO, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.INTER, colorStyle = ColorStyle.NATURAL, frostedGlass = true,
                    knob = KnobStyle.PILL, lyricsAlign = LyricsAlign.LEFT,
                ),
                themeMode = ThemeMode.LIGHT, pureBlack = false, colorFromArt = true,
            )
            MIDNIGHT -> s.copy(
                look = l.copy(
                    background = BackgroundMode.AURORA, layout = PlayerLayout.ORBIT, coverShape = CoverShape.CIRCLE,
                    controls = ControlStyle.GLYPH, font = AppFont.INTER, colorStyle = ColorStyle.VIVID, frostedGlass = true,
                    knob = KnobStyle.RING, lyricsAlign = LyricsAlign.CENTER,
                ),
                themeMode = ThemeMode.DARK, pureBlack = true, colorFromArt = true,
            )
            LAVENDER -> s.copy(
                look = l.copy(
                    background = BackgroundMode.GRADIENT, layout = PlayerLayout.SPHERE, coverShape = CoverShape.CIRCLE,
                    controls = ControlStyle.ROUNDED, font = AppFont.MANROPE, colorStyle = ColorStyle.SOFT, frostedGlass = false,
                    knob = KnobStyle.DOT, lyricsAlign = LyricsAlign.CENTER,
                ),
                themeMode = ThemeMode.LIGHT, pureBlack = false,
            )
        }
    }
}
