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
    MONO(
        "Mono",
        "Black, white and grey only: a square cover edge to edge, a thin line to seek, flat panels and thin icons",
        null,
    ),
    STAGE(
        "Stage",
        "Charcoal and white: huge condensed headings, pictures edge to edge, a bar waveform to seek, white pill actions",
        true,
    );
    /** The settings this template sets. The user's other choices (lyrics, dock buttons, quality…) stay. */
    fun applyTo(s: Settings): Settings {
        val l = s.look.copy(template = this)
        return when (this) {
            KAIROS -> s.copy(
                look = l.copy(
                    background = BackgroundMode.BLUR, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.URBANIST, colorStyle = ColorStyle.NATURAL,
                    frostedGlass = true, // Mono turns both of these off
                ),
                themeMode = ThemeMode.SYSTEM, pureBlack = true, colorFromArt = true, seekStyle = SeekStyle.WAVE,
            )
            MEADOW -> s.copy(
                look = l.copy(
                    background = BackgroundMode.BLUR, layout = PlayerLayout.PHOTO, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.INTER, colorStyle = ColorStyle.NATURAL, frostedGlass = true,
                    knob = KnobStyle.PILL, lyricsAlign = LyricsAlign.LEFT,
                ),
                themeMode = ThemeMode.LIGHT, pureBlack = false, colorFromArt = true, seekStyle = SeekStyle.MOUNTAIN,
            )
            MIDNIGHT -> s.copy(
                look = l.copy(
                    background = BackgroundMode.AURORA, layout = PlayerLayout.ORBIT, coverShape = CoverShape.CIRCLE,
                    controls = ControlStyle.GLYPH, font = AppFont.INTER, colorStyle = ColorStyle.VIVID, frostedGlass = true,
                    knob = KnobStyle.RING, lyricsAlign = LyricsAlign.CENTER,
                ),
                themeMode = ThemeMode.DARK, pureBlack = true, colorFromArt = true, seekStyle = SeekStyle.STARRY,
            )
            MONO -> s.copy(
                look = l.copy(
                    background = BackgroundMode.SOLID, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.MINIMAL, font = AppFont.INTER, colorStyle = ColorStyle.MONO, frostedGlass = false,
                    knob = KnobStyle.DOT, lyricsAlign = LyricsAlign.LEFT, visualizer = VisualizerStyle.OFF,
                ),
                themeMode = ThemeMode.SYSTEM, pureBlack = false, colorFromArt = false, seekStyle = SeekStyle.BARS,
            )
            STAGE -> s.copy(
                look = l.copy(
                    background = BackgroundMode.SOLID, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.INTER, colorStyle = ColorStyle.NATURAL, frostedGlass = true,
                    knob = KnobStyle.DOT, lyricsAlign = LyricsAlign.LEFT, visualizer = VisualizerStyle.OFF,
                ),
                themeMode = ThemeMode.DARK, pureBlack = false, colorFromArt = true, seekStyle = SeekStyle.BARS,
            )
        }
    }
}
