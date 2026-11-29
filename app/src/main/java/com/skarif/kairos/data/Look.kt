package com.skarif.kairos.data

import org.json.JSONObject

/** The shape of the seek bar's moving knob. [GLOW] is the original look. */
enum class KnobStyle(val label: String) { GLOW("Glow"), RING("Ring"), DOT("Dot"), CRYSTAL("Crystal"), PILL("Pill") }

/**
 * How closely the painted seekbar follows the album's colour. [OFF]: each theme keeps its own palette (a hint of the
 * album in the glow). [BLEND]: the whole scene leans about 60% of the way to the album's hue. [ALBUM]: the scene's hue,
 * glow, played line and knob all take the album's colour, and it fades along with the cover. Shades and shapes are kept.
 */
enum class SeekSync(val label: String) { OFF("Theme colours"), BLEND("Blend"), ALBUM("Album colour") }

/** How the previous / play / next buttons under the seek bar look. [ROUNDED] is the original look. */
enum class ControlStyle(val label: String) { ROUNDED("Rounded"), CIRCLE("Circle"), OUTLINE("Outline"), GLYPH("Glyph"), MINIMAL("Minimal") }

/** A live picture of the music's pitch bands, shown above the seek bar in the full player. Needs real audio data (see AudioLevels). */
enum class VisualizerStyle(val label: String) { OFF("Off"), BARS("Bars"), MIRROR("Mirror"), CURVE("Curve") }

/**
 * How the full player's main page is laid out. [CLASSIC]: the cover is a full-width hero with the song's
 * album over it. [CARD]: the cover is an inset rounded square, and the album sits under the title.
 */
enum class PlayerLayout(val label: String) { CLASSIC("Classic"), CARD("Card") }

/** Name of the saved background picture inside the app's private files folder. */
const val BACKGROUND_IMAGE_FILE = "background.jpg"

/** The app's typeface. [URBANIST] is the original. Every font is bundled (Latin subset); other scripts use the phone's own font. */
enum class AppFont(val label: String) { URBANIST("Urbanist"), INTER("Inter"), OUTFIT("Outfit"), MANROPE("Manrope"), RUBIK("Rubik"), JAKARTA("Plus Jakarta") }

/**
 * What is drawn behind every page. [BLUR] is the original living, drifting cover.
 * [GRADIENT]: two or three colours of the cover as a still gradient. [ARTWORK]: the cover, still and only lightly
 * softened. [IMAGE]: a picture the user chose (kept as a copy inside the app).
 */
enum class BackgroundMode(val label: String) { BLUR("Blur"), GRADIENT("Gradient"), ARTWORK("Artwork"), IMAGE("Image") }

/**
 * The player's look beyond what [Settings] already holds (seek style, motion, colours, background).
 * Stored as ONE json string, so a new option is a new field here with a default: no new datastore key,
 * and an old backup or an older stored value simply falls back to the default for the missing field.
 */
data class Look(
    val knob: KnobStyle = KnobStyle.GLOW,
    val controls: ControlStyle = ControlStyle.CIRCLE,
    /** Height of the seek bar in the full player, in dp. */
    val seekHeightDp: Int = DEFAULT_SEEK_HEIGHT,
    /** Width of the line along the played part and its glow, in dp. */
    val edgeDp: Float = DEFAULT_EDGE_DP,
    /** The album-colour glow around the screen when a song starts and at the chorus. */
    val edgeLighting: Boolean = true,
    /** Blurred glass behind the dock and mini player (Android 12 and newer). */
    val frostedGlass: Boolean = true,
    val font: AppFont = AppFont.URBANIST,
    val background: BackgroundMode = BackgroundMode.BLUR,
    /** Goes up each time a new background picture is saved, so the backdrop knows to load it again. */
    val bgImageVersion: Int = 0,
    val visualizer: VisualizerStyle = VisualizerStyle.OFF,
    val layout: PlayerLayout = PlayerLayout.CLASSIC,
    /** How closely the seekbar's colours follow the album. */
    val seekSync: SeekSync = SeekSync.ALBUM,
) {
    fun toJson(): String = JSONObject()
        .put("v", 1)
        .put("knob", knob.name)
        .put("controls", controls.name)
        .put("seekHeightDp", seekHeightDp)
        .put("edgeDp", edgeDp.toDouble())
        .put("edgeLighting", edgeLighting)
        .put("frostedGlass", frostedGlass)
        .put("font", font.name)
        .put("background", background.name)
        .put("bgImageVersion", bgImageVersion)
        .put("visualizer", visualizer.name)
        .put("layout", layout.name)
        .put("seekSync", seekSync.name)
        .toString()

    companion object {
        const val DEFAULT_SEEK_HEIGHT = 84
        const val DEFAULT_EDGE_DP = 1.5f
        const val MIN_SEEK_HEIGHT = 56
        const val MAX_SEEK_HEIGHT = 110
        const val MIN_EDGE_DP = 1f
        const val MAX_EDGE_DP = 5f

        /** Never throws: null, empty or damaged text gives the default look. */
        fun fromJson(text: String?): Look {
            val d = Look()
            if (text.isNullOrBlank()) return d
            val o = try { JSONObject(text) } catch (e: Exception) { return d }
            return Look(
                knob = KnobStyle.entries.firstOrNull { it.name == o.optString("knob") } ?: d.knob,
                controls = ControlStyle.entries.firstOrNull { it.name == o.optString("controls") } ?: d.controls,
                seekHeightDp = o.optInt("seekHeightDp", d.seekHeightDp).coerceIn(MIN_SEEK_HEIGHT, MAX_SEEK_HEIGHT),
                edgeDp = o.optDouble("edgeDp", d.edgeDp.toDouble()).toFloat().coerceIn(MIN_EDGE_DP, MAX_EDGE_DP),
                edgeLighting = o.optBoolean("edgeLighting", d.edgeLighting),
                frostedGlass = o.optBoolean("frostedGlass", d.frostedGlass),
                font = AppFont.entries.firstOrNull { it.name == o.optString("font") } ?: d.font,
                background = BackgroundMode.entries.firstOrNull { it.name == o.optString("background") } ?: d.background,
                bgImageVersion = o.optInt("bgImageVersion", d.bgImageVersion).coerceAtLeast(0),
                visualizer = VisualizerStyle.entries.firstOrNull { it.name == o.optString("visualizer") } ?: d.visualizer,
                layout = PlayerLayout.entries.firstOrNull { it.name == o.optString("layout") } ?: d.layout,
                seekSync = SeekSync.entries.firstOrNull { it.name == o.optString("seekSync") } ?: d.seekSync,
            )
        }
    }
}

/**
 * A one-tap combination of seek style, motion, knob, buttons, height and edge line. It leaves the
 * theme, colours, background and the two on/off effects alone: those are the user's own choices.
 */
enum class LookPreset(
    val label: String,
    val seek: SeekStyle,
    val motion: SeekMotion,
    val knob: KnobStyle,
    val controls: ControlStyle,
    val heightDp: Int = Look.DEFAULT_SEEK_HEIGHT,
    val edgeDp: Float = Look.DEFAULT_EDGE_DP,
) {
    SAKURA("Sakura", SeekStyle.SAKURA, SeekMotion.NORMAL, KnobStyle.GLOW, ControlStyle.ROUNDED),
    AURORA("Aurora", SeekStyle.AURORA, SeekMotion.CALM, KnobStyle.RING, ControlStyle.CIRCLE, 88, 2f),
    NIGHT_DRIVE("Night Drive", SeekStyle.HIGHWAY, SeekMotion.LIVELY, KnobStyle.CRYSTAL, ControlStyle.OUTLINE, 80, 2.5f),
    FOREST("Forest", SeekStyle.FIREFLY, SeekMotion.CALM, KnobStyle.DOT, ControlStyle.GLYPH),
    OCEAN("Ocean", SeekStyle.COASTAL, SeekMotion.NORMAL, KnobStyle.PILL, ControlStyle.ROUNDED, 92),
    SPACE("Space", SeekStyle.COSMIC, SeekMotion.NORMAL, KnobStyle.GLOW, ControlStyle.MINIMAL, 76, 1.2f);

    fun applyTo(s: Settings): Settings = s.copy(
        seekStyle = seek,
        seekMotion = motion,
        look = s.look.copy(knob = knob, controls = controls, seekHeightDp = heightDp, edgeDp = edgeDp),
    )

    /** True when [s] is exactly this preset (the toggles don't count). */
    fun matches(s: Settings): Boolean =
        s.seekStyle == seek && s.seekMotion == motion && s.look.knob == knob && s.look.controls == controls &&
            s.look.seekHeightDp == heightDp && s.look.edgeDp == edgeDp
}
