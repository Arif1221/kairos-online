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
    LIME(
        "Lime",
        "Near-black with one lime accent: a round cover on its own blurred light, pastel cards, a dock with a lime disc",
        true,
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
        "Charcoal and white (or paper and black in light mode): huge condensed headings, pictures edge to edge, a bar waveform to seek, pill actions",
        null, // both modes: see templatePalette's light Stage
    );

    companion object {
        /** A saved name. Meadow was replaced by Lime, so anyone on it lands there. */
        fun parse(name: String?): AppTemplate? = if (name == "MEADOW") LIME else entries.firstOrNull { it.name == name }
    }

    /** The settings this template sets. The user's other choices (lyrics, dock buttons, quality…) stay. */
    fun applyTo(s: Settings): Settings {
        // Leaving Stage drops its darker, softer blur so it doesn't carry over; your own blur settings are left alone.
        val fresh = Look()
        val stageBlur = s.look.bgVeil == STAGE_VEIL && s.look.bgBlur == STAGE_BLUR
        val l = if (stageBlur) s.look.copy(template = this, bgVeil = fresh.bgVeil, bgBlur = fresh.bgBlur, blurEffect = fresh.blurEffect)
        else s.look.copy(template = this)
        return pick(s, l).let { it.copy(blurBackground = it.look.background != BackgroundMode.SOLID) } // a template's background always shows
    }

    private fun pick(s: Settings, l: Look): Settings {
        return when (this) {
            KAIROS -> s.copy(
                look = l.copy(
                    background = BackgroundMode.SCENE, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.URBANIST, colorStyle = ColorStyle.NATURAL,
                    frostedGlass = true, // Mono turns both of these off
                ),
                themeMode = ThemeMode.SYSTEM, pureBlack = true, colorFromArt = true, seekStyle = SeekStyle.WAVE,
            )
            LIME -> s.copy(
                look = l.copy(
                    background = BackgroundMode.SOLID, layout = PlayerLayout.SPOTLIGHT, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.CIRCLE, font = AppFont.JAKARTA, colorStyle = ColorStyle.NATURAL, frostedGlass = true,
                    knob = KnobStyle.DOT, lyricsAlign = LyricsAlign.CENTER, visualizer = VisualizerStyle.OFF,
                ),
                themeMode = ThemeMode.DARK, pureBlack = false, colorFromArt = true, seekStyle = SeekStyle.LINE,
            )
            MIDNIGHT -> s.copy(
                look = l.copy(
                    background = BackgroundMode.AURORA, layout = PlayerLayout.ORBIT, coverShape = CoverShape.CIRCLE,
                    controls = ControlStyle.GLYPH, font = AppFont.INTER, colorStyle = ColorStyle.VIVID, frostedGlass = true,
                    knob = KnobStyle.RING, lyricsAlign = LyricsAlign.CENTER,
                ),
                themeMode = ThemeMode.DARK, pureBlack = true, colorFromArt = true, seekStyle = SeekStyle.LINE,
            )
            MONO -> s.copy(
                look = l.copy(
                    background = BackgroundMode.SOLID, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    controls = ControlStyle.MINIMAL, font = AppFont.INTER, colorStyle = ColorStyle.MONO, frostedGlass = false,
                    knob = KnobStyle.DOT, lyricsAlign = LyricsAlign.CENTER, visualizer = VisualizerStyle.OFF,
                ),
                themeMode = ThemeMode.SYSTEM, pureBlack = false, colorFromArt = false, seekStyle = SeekStyle.BARS,
            )
            STAGE -> s.copy(
                look = l.copy(
                    background = BackgroundMode.BLUR, layout = PlayerLayout.CLASSIC, coverShape = CoverShape.ROUNDED,
                    // A darker, smoother blur than Kairos': only soft colour is left, deep enough for white type.
                    bgVeil = STAGE_VEIL, bgBlur = STAGE_BLUR, blurEffect = BlurEffect.SOFT,
                    controls = ControlStyle.CIRCLE, font = AppFont.INTER, colorStyle = ColorStyle.NATURAL, frostedGlass = true,
                    knob = KnobStyle.DOT, lyricsAlign = LyricsAlign.CENTER, visualizer = VisualizerStyle.OFF,
                ),
                themeMode = ThemeMode.SYSTEM, pureBlack = false, colorFromArt = true, seekStyle = SeekStyle.BARS,
            )
        }
    }
}

/** Stage's background: a heavier shade and a wider blur than the defaults (see [Look.bgVeil], [Look.bgBlur]). */
const val STAGE_VEIL = 1.6f
const val STAGE_BLUR = 0.75f
