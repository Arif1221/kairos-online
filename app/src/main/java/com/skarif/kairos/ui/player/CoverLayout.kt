package com.skarif.kairos.ui.player

import com.skarif.kairos.data.ControlStyle
/**
 * Geometry of the cover on the full player's main page, shared by PlayerSheet (which moves the cover
 * and animates it from the mini player) and NowPlayingPane (which reserves the room for it). Both must
 * agree, or the cover and the page would not line up. The Classic layout is a full-width hero and is
 * sized in those two places as before; this holds the numbers for the Card layout.
 */
object CoverLayout {
    /** Space left and right of the card. */
    const val CARD_MARGIN_DP = 28f
    /** The button row between the status bar and the card. */
    const val CARD_BAR_DP = 68f
    /** Gap between the card and the neighbouring songs' covers while swiping. */
    const val CARD_GAP_DP = 16f
    const val CARD_RADIUS_DP = 30f

    // ---- Orbit (the Midnight template): title on top, a round cover in a glass ring, glyph controls. ----
    /** The bar with close, the switch and the menu. */
    const val ORBIT_BAR_DP = 56f
    /** Title and artist, with the heart. */
    const val ORBIT_TITLE_DP = 86f
    /** Outer diameter of the glass ring. */
    fun orbitRingDp(widthDp: Float, windowDp: Float): Float = minOf(widthDp * 0.80f, windowDp * 0.42f).coerceIn(220f, 400f)
    /** Diameter of the round cover inside the ring. */
    fun orbitCoverDp(widthDp: Float, windowDp: Float): Float = orbitRingDp(widthDp, windowDp) * 0.74f
    /** Where the ring's centre is, from the top of the screen. */
    fun orbitCentreDp(statusDp: Float, widthDp: Float, windowDp: Float): Float =
        statusDp + ORBIT_BAR_DP + ORBIT_TITLE_DP + 18f + orbitRingDp(widthDp, windowDp) / 2f
    /** How far apart the covers sit while swiping: the neighbours peek in at the screen's edges. */
    fun orbitSlotDp(widthDp: Float): Float = widthDp * 0.56f

    /** Photo: the cover's height, as a share of the screen. */
    const val PHOTO_SHARE = 0.86f

    // ---- Spotlight (the Lime template): a plain bar, then one big round cover. ----
    const val SPOT_BAR_DP = 52f
    /** Between the status bar and the bar, and between the bar and the cover. */
    const val SPOT_TOP_DP = 8f
    const val SPOT_GAP_DP = 22f
    /** How much of the page's height the cover's own blurred light covers. */
    const val SPOT_GLOW_SHARE = 0.62f
    /** Diameter of the round cover: 72% of the width, less on a short screen so everything under it fits. */
    fun spotCoverDp(widthDp: Float, windowDp: Float): Float =
        minOf(widthDp * 0.72f, windowDp * if (windowDp < 720f) 0.30f else 0.36f).coerceAtLeast(150f)
    fun spotCentreDp(statusDp: Float, widthDp: Float, windowDp: Float): Float =
        statusDp + SPOT_TOP_DP + SPOT_BAR_DP + SPOT_GAP_DP + spotCoverDp(widthDp, windowDp) / 2f

    /** Side of the square card: as wide as fits, but never taller than 42% of the screen. */
    fun cardSideDp(screenWidthDp: Float, screenHeightDp: Float): Float =
        minOf(screenWidthDp - 2f * CARD_MARGIN_DP, screenHeightDp * 0.42f).coerceAtLeast(160f)

    /**
     * What the first page of the player works out for the screen it is on. The first page must always
     * hold the cover, title, seek bar, controls and tools without scrolling; scrolling only brings the
     * cards below into view. Nothing here is a fixed share of the screen and nothing jumps between
     * sizes: one [scale] factor, worked out smoothly from the screen's height and width, sizes the gaps,
     * title, heart, seek bar, transport buttons and dock together, and the cover takes what is left.
     * PlayerSheet (which moves the cover) and NowPlayingPane (which reserves its room) both read this,
     * so they always agree.
     */
    class Fit(
        /** Classic: height of the full-width hero, from the top of the screen. */
        val heroDp: Float,
        /** Card: side of the square cover. */
        val cardSideDp: Float,
        /** 1 = the designed size; smaller on short or narrow screens, a little larger on big ones. */
        val scale: Float,
        /** Height of the first page: the whole screen height. The tools bar and the details line sit at its bottom. */
        val pageDp: Float,
    )

    /** Height of the transport row for each control look (the play button is the tallest part). */
    fun controlsDp(style: ControlStyle): Float = when (style) {
        ControlStyle.CIRCLE, ControlStyle.GLYPH -> 104f
        ControlStyle.OUTLINE -> 100f
        else -> 78f
    }

    const val SCALE_MIN = 0.70f
    const val SCALE_MAX = 1.15f
    private const val HERO_MIN_DP = 200f

    fun fit(
        windowDp: Float, widthDp: Float, statusDp: Float, navDp: Float,
        card: Boolean, seekSettingDp: Float, barsStyle: Boolean, controlsDp: Float,
        visualizer: Boolean, fontScale: Float, stage: Boolean = false,
    ): Fit {
        val text = (fontScale - 1f).coerceIn(0f, 1f) // big system fonts make the text rows taller
        // The part of the page under the cover that scales (gaps, title, seek bar, buttons, tools),
        // at scale 1. The chips row (track details) comes after the tools and may sit below the fold.
        val gap = 14f
        val info = if (card) 92f else 64f
        val seekBlock = if (stage) 80f + 36f else if (barsStyle) 66f + 56f else seekSettingDp + 26f
        // Stage: three bare icons and nothing else under the buttons (no volume, no details line).
        val dock = if (stage) 48f + 3f * gap else 68f + 4f + 48f + 4f * gap // the tools bar, the volume slider (48 dp touch height) with its 4 dp spacer, and the four column gaps around them
        // Above the dock, always there so the dock never moves: the links line (Find video, Smart shuffle, speed)
        // and, except in Stage, the track-details line. Both are part of the first page.
        val chips = 18f + gap + if (stage) 0f else 18f
        val viz = if (visualizer) 56f + gap else 0f
        val scalable = info + gap + viz + seekBlock + gap + controlsDp + gap + dock + gap + chips
        // Fixed: the 16 dp under the cover, the nav bar, and the extra a big font adds to text rows.
        // The page now runs to the very bottom of the screen (the Lyrics card starts at the screen edge, not
        // above the gesture area). The details line keeps 10 dp plus the nav inset (at least 16 dp) clear.
        val fixed = 16f + 4f + 10f + maxOf(navDp, 16f) + (30f + 22f) * text
        val avail = windowDp - fixed             // the cover plus the scalable part
        // The cover aims for a bit under half the screen; the page scales so that it fits.
        // Stage: the picture takes half the screen, as in its mockup.
        val coverAim = (windowDp * if (stage) 0.51f else 0.46f).coerceIn(HERO_MIN_DP, 460f)
        val byHeight = (avail - coverAim) / scalable
        val byWidth = widthDp / 392f
        val scale = minOf(byHeight, byWidth.coerceIn(0.78f, SCALE_MAX)).coerceIn(SCALE_MIN, SCALE_MAX)
        val region = avail - scalable * scale    // what the cover (and, in Card, its button bar) gets
        val hero = region.coerceIn(HERO_MIN_DP, maxOf(HERO_MIN_DP, minOf(520f, windowDp * 0.55f)))
        val side = (region - statusDp - CARD_BAR_DP)
            .coerceIn(150f, maxOf(150f, minOf(widthDp - 2f * CARD_MARGIN_DP, windowDp * 0.5f)))
        return Fit(hero, side, scale, windowDp)
    }
}
