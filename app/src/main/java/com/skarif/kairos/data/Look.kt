package com.skarif.kairos.data

import org.json.JSONObject
import kotlin.math.abs

/** The shape of the seek bar's moving knob. [GLOW] is the original look. */
enum class KnobStyle(val label: String) { GLOW("Glow"), RING("Ring"), DOT("Dot"), CRYSTAL("Crystal"), PILL("Pill"), STAR("Star"), HEART("Heart"), ORBIT("Orbit"), MOON("Moon"), FLOWER("Flower"), NOTE("Note") }

/**
 * How closely the painted seekbar follows the album's colour. [OFF]: each theme keeps its own palette (a hint of the
 * album in the glow). [BLEND]: the whole scene leans about 60% of the way to the album's hue. [ALBUM]: the scene's hue,
 * glow, played line and knob all take the album's colour, and it fades along with the cover. Shades and shapes are kept.
 */
enum class SeekSync(val label: String) { OFF("Theme colours"), BLEND("Blend"), ALBUM("Album colour") }

/** The line along the played part of the seek bar. */
enum class EdgeStyle(val label: String) { GLOW("Glow"), SOLID("Solid"), NEON("Neon"), DASHED("Dashed"), NONE("None") }

/** The outline around the seek bar pill. */
enum class OutlineStyle(val label: String) { GLOW("Glow"), THIN("Thin"), BOLD("Bold"), NONE("None") }

/** How the previous / play / next buttons under the seek bar look. [ROUNDED] is the original look. */
enum class ControlStyle(val label: String) { ROUNDED("Rounded"), CIRCLE("Circle"), OUTLINE("Outline"), GLYPH("Glyph"), MINIMAL("Minimal") }

/** A live picture of the music's pitch bands, shown above the seek bar in the full player. Needs real audio data (see AudioLevels). */
enum class VisualizerStyle(val label: String) { OFF("Off"), BARS("Bars"), MIRROR("Mirror"), CURVE("Curve") }

/**
 * How the full player's main page is laid out. [CLASSIC]: the cover is a full-width hero with the song's
 * album over it. [CARD]: the cover is an inset rounded square, and the album sits under the title.
 */
enum class PlayerLayout(val label: String) { CLASSIC("Classic"), CARD("Card"),
    /** A round cover inside a frosted glass ring that shows the progress, the neighbours peeking in (Midnight). */
    ORBIT("Orbit"),
    /** The cover fills the screen and melts into its colour, with the title, glass volume and glass buttons over it. */
    PHOTO("Photo"),
    /** A big round cover on its own blurred light, the title and three lyric lines centred under it (Lime). */
    SPOTLIGHT("Spotlight") }

/** Name of the saved background picture inside the app's private files folder. */
const val BACKGROUND_IMAGE_FILE = "background.jpg"

/** The app's typeface. [URBANIST] is the original. Every font is bundled (Latin subset); other scripts use the phone's own font. */
enum class AppFont(val label: String) {
    URBANIST("Urbanist"), INTER("Inter"), OUTFIT("Outfit"), MANROPE("Manrope"), RUBIK("Rubik"), JAKARTA("Plus Jakarta"),
    /** A .ttf or .otf the user picked; a copy is kept in the app (see [CUSTOM_FONT_FILE]). Falls back to Urbanist if it is gone. */
    CUSTOM("Your font"),
}

const val CUSTOM_FONT_FILE = "custom_font"

/** The shape of song covers in lists and sheets. The big player cover keeps its own morphing corners. */
enum class CoverShape(val label: String) { ROUNDED("Rounded"), SQUIRCLE("Squircle"), CIRCLE("Circle"), COOKIE("Cookie") }

/** The app's size: the whole interface (text and spacing together) scaled, like Android's Display size. */
enum class UiSize(val label: String, val scale: Float) {
    COMPACT("Compact", 0.92f), DEFAULT("Default", 1f), COMFORTABLE("Comfortable", 1.1f), LARGE("Large", 1.2f);
    companion object { fun of(scale: Float) = entries.minByOrNull { abs(it.scale - scale) } ?: DEFAULT }
}

/**
 * What is drawn behind every page. [BLUR] is the original living, drifting cover.
 * [GRADIENT]: two or three colours of the cover as a still gradient. [ARTWORK]: the cover, still and only lightly
 * softened. [IMAGE]: a picture the user chose (kept as a copy inside the app).
 */
enum class BackgroundMode(val label: String) {
    BLUR("Blur"), GRADIENT("Gradient"), ARTWORK("Artwork"), IMAGE("Image"),
    /** No cover at all: the plain theme colour. The calmest and the lightest on battery. */
    SOLID("Solid"),
    /** Two glowing orbs of the cover's colours circling each other, their light reflected from below. */
    AURORA("Aurora"),
    /** A picture that moves while music plays, see [Look.wallpaper]. */
    SCENE("Wallpaper"),
}

/** The four pages the dock opens. Home is the root of the back stack, so it can never be hidden. */
enum class AppTab(val route: String, val label: String) {
    HOME("home", "Home"), LIBRARY("library", "Library"), STATS("stats", "Statistics"), SEARCH("search", "Search");

    companion object {
        fun ofRoute(route: String?): AppTab? = entries.firstOrNull { it.route == route }
    }
}

/** Where the words of a lyric line sit. A duet's second voice goes to the right, or to the left when the lines are on the right. */
enum class LyricsAlign(val label: String) { LEFT("Left"), CENTER("Centre"), RIGHT("Right") }

/** How kinetic lyrics move. Each is drawn in KineticLyrics; the pickers list every entry. */
enum class KineticStyle(val label: String, val description: String) {
    STACK("Stack", "Words stack up in mixed sizes, the key word huge, each settling softly into place"),
    PUNCH("Punch", "One word at a time, full width, a soft zoom on every beat"),
    BLUR_RISE("Blur rise", "The line rises in word by word out of a blur"),
    LETTER_DROP("Letter drop", "Letters fall in one by one with a little spin and bounce");

    companion object {
        /** A saved name, older styles mapped to the nearest one now (they were replaced by these four). */
        fun parse(name: String?): KineticStyle? = entries.firstOrNull { it.name == name } ?: when (name) {
            "POSTER" -> STACK
            "SPOTLIGHT" -> PUNCH
            "GLOW" -> BLUR_RISE
            "DROP", "TYPEWRITER" -> LETTER_DROP
            else -> null
        }
    }
}

/** Goes up by one with a release that has something to show: "What's new" then opens once (see WhatsNew.kt). */
const val NEWS = 3

/** How a scene is made. [LIVE] and [CRAYON] can also lie behind the app, and [STILL] only does: it never moves. */
enum class SceneKind(val label: String) {
    MUSIC("Music"), STILL("Still"), LIVE("Live"), CRAYON("Crayon"), /** Only in Zen, by its mood. */ PIXEL("Pixel art"),
    /** A GIF of one's own, one for each place. */ OWN("Yours");

    companion object {
        /** What can be picked for a song. */
        val WITH_MUSIC = listOf(MUSIC, LIVE, CRAYON)

        /** The others are always nights, and the app can be light. */
        val BEHIND_APP = listOf(LIVE, STILL, CRAYON)
    }
}

/** The pictures that move: instead of lyrics, in Zen and behind the app. */
enum class SceneId(val label: String, val kind: SceneKind = SceneKind.MUSIC, /** What it shows in the light theme. */ val byDay: String = label) {
    RAIN("Rainy window"), DRIVE("Night drive"), FIRE("Campfire"), LIGHTS("Northern lights"), DEEP("Deep sea"), LANTERNS("Sky lanterns"),
    GRAMOPHONE("Petal gramophone", SceneKind.LIVE), GROVE("Lantern stag", SceneKind.LIVE), ABOVE("Cloud whales", SceneKind.LIVE), CLIFF("Balloon cliff", SceneKind.LIVE),
    RIBBON("Endless story", SceneKind.LIVE), MEADOW("Windy meadow", SceneKind.LIVE), SILK("Silk", SceneKind.LIVE),
    AURORA("Northern sky", SceneKind.LIVE), OCEAN("Moonlit sea", SceneKind.LIVE), SNOW("Winter night", SceneKind.LIVE), DANDELION("Dandelion moon", SceneKind.LIVE),
    CAFE("Carp café", SceneKind.LIVE), STUDY("Desk by the window", SceneKind.LIVE), CAMP("Tent in the rain", SceneKind.LIVE), THUNDER("Distant thunder", SceneKind.LIVE),
    FARM("Record mill", SceneKind.LIVE), GLASS("Rain on glass", SceneKind.LIVE), NEBULA("Nebula", SceneKind.LIVE),
    FIELD("Birdsong", SceneKind.STILL), SUNUP("Paper cranes", SceneKind.STILL), PRISM("The other sky", SceneKind.STILL),
    SATIN("Satin", SceneKind.STILL), WAVES("Paper waves", SceneKind.STILL), BLOOM("Bloom", SceneKind.STILL), MARBLE("Marble", SceneKind.STILL),
    SMOKE("Smoke", SceneKind.STILL), REEDED("Ribbed glass", SceneKind.STILL), DUNES("Dunes", SceneKind.STILL), AURA("Aura", SceneKind.STILL),
    TOWN("Night town", SceneKind.CRAYON, "Morning town"), SEA("Underwater", SceneKind.CRAYON), HILLS("Flower hills", SceneKind.CRAYON),
    ROOM("Rainy room", SceneKind.PIXEL), TRAIN("Last train", SceneKind.PIXEL), FALLS("Waterfall", SceneKind.PIXEL),
    OWN_LYRICS("Your GIF", SceneKind.OWN), OWN_APP("Your GIF", SceneKind.OWN), OWN_ZEN("Your GIF", SceneKind.OWN);

    /** The one the light theme shows for it: a night made pale is no day, so each night has a bright one that stands in. */
    fun inDay() = when (this) {
        AURORA, NEBULA -> RIBBON
        OCEAN, THUNDER -> ABOVE
        SNOW, GLASS -> SILK
        DANDELION, FARM -> GRAMOPHONE
        CAMP, STUDY -> GROVE
        CAFE -> CLIFF
        PRISM -> SUNUP
        else -> this
    }

    companion object {
        fun of(kind: SceneKind) = entries.filter { it.kind == kind }
    }
}

/** Lyrics, a scene, or the words over the picture. */
enum class SceneMode(val label: String) { LYRICS("Lyrics"), BEHIND("Both"), ONLY("Scene") }

/** The finish of the Blur background. Each is baked into the background picture once (see BlurEffects). */
enum class BlurEffect(val label: String, val description: String) {
    SOFT("Soft", "The cover, softly blurred: calm and clean"),
    FRACTAL("Fractal glass", "Seen through ribbed glass: tall flutes that bend the colours, each with a lit edge"),
    FROSTED("Frosted", "The cover behind frosted glass: fine crystal creases that bend it and catch the light"),
    TEXTURED("Textured glass", "Thick rippled glass, as in a bathroom window: the cover breaks into bright pieces"),
    RAIN("Rain", "A wet window: the cover behind hundreds of small drops"),
    SMOKE("Smoke", "Deep and dramatic: the colours twist into smoke over near-black"),
}

/**
 * The player's look beyond what [Settings] already holds (seek style, motion, colours, background).
 * Stored as ONE json string, so a new option is a new field here with a default: no new datastore key,
 * and an old backup or an older stored value simply falls back to the default for the missing field.
 */
data class Look(
    val knob: KnobStyle = KnobStyle.GLOW,
    /** Size of the seek bar knob, 1 = the designed size. */
    val knobScale: Float = 1f,
    val controls: ControlStyle = ControlStyle.CIRCLE,
    /** Height of the seek bar in the full player, in dp. */
    val seekHeightDp: Int = DEFAULT_SEEK_HEIGHT,
    /** Width of the line along the played part and its glow, in dp. */
    val edgeDp: Float = DEFAULT_EDGE_DP,
    val edgeStyle: EdgeStyle = EdgeStyle.GLOW,
    /** Plain by default: the soft album-tinted scene already sets the bar apart from the page. */
    val outlineStyle: OutlineStyle = OutlineStyle.NONE,
    /** The album-colour glow around the screen when a song starts and at the chorus. */
    val edgeLighting: Boolean = true,
    /** Blurred glass behind the dock and mini player (Android 12 and newer). */
    val frostedGlass: Boolean = true,
    /** The background glow pulses softly with the bass while music plays (only in the Blur background). Off by default: it redraws the page more often. */
    val reactiveGlow: Boolean = false,
    val font: AppFont = AppFont.URBANIST,
    val background: BackgroundMode = BackgroundMode.BLUR,
    /** Goes up each time a new background picture is saved, so the backdrop knows to load it again. */
    val bgImageVersion: Int = 0,
    val visualizer: VisualizerStyle = VisualizerStyle.OFF,
    val layout: PlayerLayout = PlayerLayout.CLASSIC,
    /** How closely the seekbar's colours follow the album. */
    val seekSync: SeekSync = SeekSync.ALBUM,
    /** How the accent is treated: as it is, stronger, paler or grey. */
    val colorStyle: ColorStyle = ColorStyle.NATURAL,
    /** Android 12+: take the accent from the wallpaper (Material You) instead of the cover or a swatch. */
    val systemColor: Boolean = false,
    /** Whole-interface scale, 0.85 to 1.25; 1 is as designed. See [UiSize]. */
    val uiScale: Float = 1f,
    val coverShape: CoverShape = CoverShape.ROUNDED,
    /** Goes up each time a new font file is saved, so the app loads it again. */
    val fontVersion: Int = 0,
    /** The page Kairos opens on. Never one of [hiddenTabs]. */
    val startTab: AppTab = AppTab.HOME,
    /** Dock buttons the user turned off. The pages still work; only the button goes. Home is never in here. */
    val hiddenTabs: Set<AppTab> = emptySet(),
    /** Mini player: the heart, the next button and the thin progress line. Play/pause is always there. */
    val miniLike: Boolean = true,
    val miniNext: Boolean = true,
    val miniProgress: Boolean = true,
    /** Size of the lyric lines, 1 = as designed. */
    val lyricsScale: Float = 1f,
    /** Gap between lyric lines, 1 = as designed. */
    val lyricsSpacing: Float = 1f,
    val lyricsAlign: LyricsAlign = LyricsAlign.CENTER,
    /** Hide the app in the recent-apps view and block screenshots and screen recording. */
    val blockScreenshots: Boolean = false,
    /** Lines further from the one being sung are blurred more. Off: every line is sharp. */
    val lyricsBlur: Boolean = true,
    /** Lines glide, fade and grow when the song moves on. Off: they change at once and the list jumps to the new line. */
    val lyricsAnimations: Boolean = true,
    /** The list follows the song. Off: it stays where you left it (the line being sung is still lit). */
    val lyricsAutoScroll: Boolean = true,
    /** Kinetic type: only the line being sung, set big, its words popping in on the beat like a lyric video. */
    val lyricsKinetic: Boolean = false,
    /** The scene to watch (see ui/scenes); null: each song has its own. */
    val scene: SceneId? = null,
    /** A scene where a song has no lyrics, and on Now playing with nothing in it. */
    val sceneNoLyrics: Boolean = true,
    /** What the lyrics page shows for a song that has lyrics. */
    val sceneMode: SceneMode = SceneMode.LYRICS,
    /** Which kinetic look: see [KineticStyle]. */
    val kineticStyle: KineticStyle = KineticStyle.STACK,
    /** Settings > Background > Veil: how much of the theme's wash covers the background. 1 = the built-in amount, 0 = none. */
    val bgVeil: Float = 1f,
    /** Settings > Background > Blur, for the Blur look: 0 = the cover's shapes stay clear, 1 = only colour is left. */
    val bgBlur: Float = DEFAULT_BG_BLUR,
    /** Settings > Blur > Effect, for the Blur look. */
    val blurEffect: BlurEffect = BlurEffect.SOFT,
    /** Settings > Background > Colour: the background's saturation. 1 = as built, 0 = grey, 2 = twice as vivid. */
    val bgColor: Float = 1f,
    /** Vibration feedback (taps, long presses, drags). Off: none from Kairos; the phone's own setting still applies when on. */
    val haptics: Boolean = true,
    /** Columns in the library's album and genre grids. Songs and artists stay one per row. */
    val libraryColumns: Int = DEFAULT_LIBRARY_COLUMNS,
    /** The whole-app template last applied (see [AppTemplate]); its colours and component styles follow it. */
    val template: AppTemplate = AppTemplate.KAIROS,
    /** The picture of [BackgroundMode.SCENE]; null: each song has its own. */
    val wallpaper: SceneId? = null,
    /** How soft that picture is, 0 (sharp) to 1, in steps of 0.05; and a scene under the lyrics. */
    val wallBlur: Float = DEFAULT_SCENE_BLUR,
    val sceneBlur: Float = DEFAULT_SCENE_BLUR,
    /** Zen shows a GIF of one's own instead of the mood's picture. */
    val zenGif: Boolean = false,
    /** Zen has been explained. */
    val zenSeen: Boolean = false,
    /** The last [NEWS] that was shown. */
    val news: Int = 0,
) {
    /** The dock's buttons in order, without the ones turned off. */
    val dockTabs: List<AppTab> get() = AppTab.entries.filter { it !in hiddenTabs }

    fun toJson(): String = JSONObject()
        .put("v", 1)
        .put("knob", knob.name)
        .put("knobScale", knobScale.toDouble())
        .put("controls", controls.name)
        .put("seekHeightDp", seekHeightDp)
        .put("edgeDp", edgeDp.toDouble())
        .put("edgeStyle", edgeStyle.name)
        .put("outlineStyle", outlineStyle.name)
        .put("edgeLighting", edgeLighting)
        .put("frostedGlass", frostedGlass)
        .put("reactiveGlow", reactiveGlow)
        .put("font", font.name)
        .put("background", background.name)
        .put("bgImageVersion", bgImageVersion)
        .put("visualizer", visualizer.name)
        .put("layout", layout.name)
        .put("seekSync", seekSync.name)
        .put("colorStyle", colorStyle.name)
        .put("systemColor", systemColor)
        .put("uiScale", uiScale.toDouble())
        .put("coverShape", coverShape.name)
        .put("fontVersion", fontVersion)
        .put("startTab", startTab.name)
        .put("hiddenTabs", hiddenTabs.joinToString(",") { it.name })
        .put("miniLike", miniLike)
        .put("miniNext", miniNext)
        .put("miniProgress", miniProgress)
        .put("lyricsScale", lyricsScale.toDouble())
        .put("lyricsSpacing", lyricsSpacing.toDouble())
        .put("lyricsAlign", lyricsAlign.name)
        .put("blockScreenshots", blockScreenshots)
        .put("lyricsBlur", lyricsBlur)
        .put("lyricsAnimations", lyricsAnimations)
        .put("lyricsAutoScroll", lyricsAutoScroll)
        .put("lyricsKinetic", lyricsKinetic)
        .put("scene", scene?.name ?: "")
        .put("sceneNoLyrics", sceneNoLyrics)
        .put("sceneMode", sceneMode.name)
        .put("kineticStyle", kineticStyle.name)
        .put("bgVeil", bgVeil.toDouble())
        .put("bgBlur", bgBlur.toDouble())
        .put("blurEffect", blurEffect.name)
        .put("bgColor", bgColor.toDouble())
        .put("haptics", haptics)
        .put("libraryColumns", libraryColumns)
        .put("template", template.name)
        .put("wallpaper", wallpaper?.name ?: BY_SONG)
        .put("wallBlur", wallBlur.toDouble())
        .put("sceneBlur", sceneBlur.toDouble())
        .put("zenGif", zenGif)
        .put("zenSeen", zenSeen)
        .put("news", news)
        .toString()

    companion object {
        /** Saved for a [wallpaper] left to each song. */
        private const val BY_SONG = "SONG"
        const val MAX_BG_VEIL = 2f
        const val MAX_BG_COLOR = 2f
        /** A clear, premium Blur: a 94 px soft cover (see Backdrop's blurSide). */
        const val DEFAULT_BG_BLUR = 0.5f
        const val DEFAULT_SCENE_BLUR = 0.1f
        const val DEFAULT_SEEK_HEIGHT = 54
        const val DEFAULT_EDGE_DP = 1.5f
        const val MIN_SEEK_HEIGHT = 40
        const val MAX_SEEK_HEIGHT = 110
        const val MIN_KNOB_SCALE = 0.7f
        const val MAX_KNOB_SCALE = 1.6f
        const val MIN_EDGE_DP = 1f
        const val MAX_EDGE_DP = 5f
        const val MIN_UI_SCALE = 0.85f
        const val MAX_UI_SCALE = 1.25f
        const val MIN_LYRICS_SCALE = 0.8f
        const val MAX_LYRICS_SCALE = 1.3f
        const val MIN_LYRICS_SPACING = 0.8f
        const val MAX_LYRICS_SPACING = 1.5f
        const val DEFAULT_LIBRARY_COLUMNS = 2
        const val MIN_LIBRARY_COLUMNS = 2
        const val MAX_LIBRARY_COLUMNS = 4

        /** Names like "LIBRARY,STATS" back to tabs; unknown names and Home are dropped. */
        internal fun tabsOf(text: String?): Set<AppTab> =
            text.orEmpty().split(',').mapNotNull { n -> AppTab.entries.firstOrNull { it.name == n.trim() } }
                .filter { it != AppTab.HOME }.toSet()

        /** Never throws: null, empty or damaged text gives the default look. */
        fun fromJson(text: String?): Look {
            val d = Look()
            if (text.isNullOrBlank()) return d
            val o = try { JSONObject(text) } catch (e: Exception) { return d }
            return Look(
                knob = KnobStyle.entries.firstOrNull { it.name == o.optString("knob") } ?: d.knob,
                knobScale = o.optDouble("knobScale", d.knobScale.toDouble()).toFloat().coerceIn(MIN_KNOB_SCALE, MAX_KNOB_SCALE),
                controls = ControlStyle.entries.firstOrNull { it.name == o.optString("controls") } ?: d.controls,
                seekHeightDp = o.optInt("seekHeightDp", d.seekHeightDp).coerceIn(MIN_SEEK_HEIGHT, MAX_SEEK_HEIGHT),
                edgeDp = o.optDouble("edgeDp", d.edgeDp.toDouble()).toFloat().coerceIn(MIN_EDGE_DP, MAX_EDGE_DP),
                edgeStyle = EdgeStyle.entries.firstOrNull { it.name == o.optString("edgeStyle") } ?: d.edgeStyle,
                outlineStyle = OutlineStyle.entries.firstOrNull { it.name == o.optString("outlineStyle") } ?: d.outlineStyle,
                edgeLighting = o.optBoolean("edgeLighting", d.edgeLighting),
                frostedGlass = o.optBoolean("frostedGlass", d.frostedGlass),
                reactiveGlow = o.optBoolean("reactiveGlow", d.reactiveGlow),
                font = AppFont.entries.firstOrNull { it.name == o.optString("font") } ?: d.font,
                background = BackgroundMode.entries.firstOrNull { it.name == o.optString("background") } ?: d.background,
                bgImageVersion = o.optInt("bgImageVersion", d.bgImageVersion).coerceAtLeast(0),
                visualizer = VisualizerStyle.entries.firstOrNull { it.name == o.optString("visualizer") } ?: d.visualizer,
                layout = PlayerLayout.entries.firstOrNull { it.name == o.optString("layout") } ?: d.layout,
                seekSync = SeekSync.entries.firstOrNull { it.name == o.optString("seekSync") } ?: d.seekSync,
                colorStyle = ColorStyle.entries.firstOrNull { it.name == o.optString("colorStyle") } ?: d.colorStyle,
                systemColor = o.optBoolean("systemColor", d.systemColor),
                uiScale = o.optDouble("uiScale", d.uiScale.toDouble()).toFloat().coerceIn(MIN_UI_SCALE, MAX_UI_SCALE),
                coverShape = CoverShape.entries.firstOrNull { it.name == o.optString("coverShape") } ?: d.coverShape,
                fontVersion = o.optInt("fontVersion", d.fontVersion).coerceAtLeast(0),
                startTab = AppTab.entries.firstOrNull { it.name == o.optString("startTab") } ?: d.startTab,
                hiddenTabs = tabsOf(o.optString("hiddenTabs", "")),
                miniLike = o.optBoolean("miniLike", d.miniLike),
                miniNext = o.optBoolean("miniNext", d.miniNext),
                miniProgress = o.optBoolean("miniProgress", d.miniProgress),
                lyricsScale = o.optDouble("lyricsScale", d.lyricsScale.toDouble()).toFloat().coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE),
                lyricsSpacing = o.optDouble("lyricsSpacing", d.lyricsSpacing.toDouble()).toFloat().coerceIn(MIN_LYRICS_SPACING, MAX_LYRICS_SPACING),
                lyricsAlign = LyricsAlign.entries.firstOrNull { it.name == o.optString("lyricsAlign") } ?: d.lyricsAlign,
                blockScreenshots = o.optBoolean("blockScreenshots", d.blockScreenshots),
                lyricsBlur = o.optBoolean("lyricsBlur", d.lyricsBlur),
                lyricsAnimations = o.optBoolean("lyricsAnimations", d.lyricsAnimations),
                lyricsAutoScroll = o.optBoolean("lyricsAutoScroll", d.lyricsAutoScroll),
                lyricsKinetic = o.optBoolean("lyricsKinetic", d.lyricsKinetic),
                scene = SceneId.entries.firstOrNull { it.name == o.optString("scene") && (it.kind in SceneKind.WITH_MUSIC || it == SceneId.OWN_LYRICS) },
                sceneNoLyrics = o.optBoolean("sceneNoLyrics", d.sceneNoLyrics),
                sceneMode = SceneMode.entries.firstOrNull { it.name == o.optString("sceneMode") } ?: d.sceneMode,
                kineticStyle = KineticStyle.parse(o.optString("kineticStyle")) ?: d.kineticStyle,
                bgVeil = o.optDouble("bgVeil", d.bgVeil.toDouble()).toFloat().coerceIn(0f, MAX_BG_VEIL),
                bgBlur = o.optDouble("bgBlur", d.bgBlur.toDouble()).toFloat().coerceIn(0f, 1f),
                blurEffect = BlurEffect.entries.firstOrNull { it.name == o.optString("blurEffect") } ?: d.blurEffect,
                bgColor = o.optDouble("bgColor", d.bgColor.toDouble()).toFloat().coerceIn(0f, MAX_BG_COLOR),
                haptics = o.optBoolean("haptics", d.haptics),
                libraryColumns = o.optInt("libraryColumns", d.libraryColumns).coerceIn(MIN_LIBRARY_COLUMNS, MAX_LIBRARY_COLUMNS),
                template = AppTemplate.parse(o.optString("template")) ?: d.template,
                wallpaper = if (o.optString("wallpaper") == BY_SONG) null else SceneId.entries.firstOrNull { it.name == o.optString("wallpaper") && (it.kind in SceneKind.BEHIND_APP || it == SceneId.OWN_APP) } ?: d.wallpaper,
                wallBlur = o.optDouble("wallBlur", d.wallBlur.toDouble()).toFloat().coerceIn(0f, 1f),
                sceneBlur = o.optDouble("sceneBlur", d.sceneBlur.toDouble()).toFloat().coerceIn(0f, 1f),
                zenGif = o.optBoolean("zenGif", d.zenGif),
                zenSeen = o.optBoolean("zenSeen", d.zenSeen),
                news = o.optInt("news", d.news),
            ).let { l -> if (l.startTab in l.hiddenTabs) l.copy(startTab = AppTab.HOME) else l }
        }
    }
}

/**
 * A one-tap player look: seek style, motion, knob, buttons, height and edge line. [visualizer],
 * [background], [reactiveGlow] and [frosted] are only set by the looks that are about them (null leaves
 * the user's choice alone): Power saving turns off everything that redraws the screen on its own.
 * New looks are added here; the Settings and onboarding pickers list every entry.
 */
enum class LookPreset(
    val label: String,
    val blurb: String,
    val seek: SeekStyle,
    val motion: SeekMotion,
    val knob: KnobStyle,
    val controls: ControlStyle,
    val heightDp: Int = Look.DEFAULT_SEEK_HEIGHT,
    val edgeDp: Float = Look.DEFAULT_EDGE_DP,
    val visualizer: VisualizerStyle? = null,
    val background: BackgroundMode? = null,
    val reactiveGlow: Boolean? = null,
    val frosted: Boolean? = null,
    val layout: PlayerLayout? = null,
) {
    DEFAULT(
        "Default", "The player as Kairos ships it",
        SeekStyle.WAVE, SeekMotion.NORMAL, KnobStyle.GLOW, ControlStyle.CIRCLE, layout = PlayerLayout.CLASSIC,
        background = BackgroundMode.BLUR,
    ),
    MINIMAL(
        "Minimal", "A slim, calm seekbar, a small dot and plain buttons",
        SeekStyle.WAVE, SeekMotion.CALM, KnobStyle.DOT, ControlStyle.MINIMAL, edgeDp = 1.2f,
        visualizer = VisualizerStyle.OFF,
    ),
    POWER_SAVING(
        "Power saving", "Nothing moves on its own: a still seekbar, no visualizer, a still background and no glass blur",
        SeekStyle.WAVE, SeekMotion.STILL, KnobStyle.DOT, ControlStyle.MINIMAL, edgeDp = 1.2f,
        visualizer = VisualizerStyle.OFF, background = BackgroundMode.GRADIENT, reactiveGlow = false, frosted = false,
    );

    fun applyTo(s: Settings): Settings = s.copy(
        seekStyle = seek,
        seekMotion = motion,
        look = s.look.copy(
            knob = knob, controls = controls, seekHeightDp = heightDp, edgeDp = edgeDp,
            visualizer = visualizer ?: s.look.visualizer,
            background = background ?: s.look.background,
            reactiveGlow = reactiveGlow ?: s.look.reactiveGlow,
            frostedGlass = frosted ?: s.look.frostedGlass,
            layout = layout ?: s.look.layout,
        ),
    )

    /** True when [s] is exactly this look (the parts it leaves alone don't count). */
    fun matches(s: Settings): Boolean =
        s.seekStyle == seek && s.seekMotion == motion && s.look.knob == knob && s.look.controls == controls &&
            s.look.seekHeightDp == heightDp && s.look.edgeDp == edgeDp &&
            (visualizer == null || s.look.visualizer == visualizer) &&
            (background == null || s.look.background == background) &&
            (reactiveGlow == null || s.look.reactiveGlow == reactiveGlow) &&
            (frosted == null || s.look.frostedGlass == frosted) &&
            (layout == null || s.look.layout == layout)
}
