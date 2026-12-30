package com.skarif.kairos.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/** Colours of the hero's scrim and floating buttons. They sit on cover art, so they don't follow the theme. */
object HeroColors {
    val scrim = Brush.verticalGradient(listOf(Color.Transparent, Color(0x73000000), Color(0xB3000000)))
    val backContainer = Color(0xE6FFFFFF)
    val backContent = Color(0xFF151515)
    val moreContainer = Color(0x38FFFFFF)
    val subtitle = Color.White.copy(alpha = 0.85f)
}

/**
 * Set by the open cover page: true once its dark cover has scrolled away from the status bar, so the
 * clock and icons there can turn dark again in the light theme (they were white on a pale page).
 */
object CoverTop {
    var gone by mutableStateOf(false)
}

/** A page that is a night picture for now says so here, for the clock and icons over it. */
object DarkTop {
    var on by mutableStateOf(false)
}

/** Something white of the light theme lies under the phone's clock and icons (the small title bar, the menu): how many. */
object LightTop {
    var count by androidx.compose.runtime.mutableIntStateOf(0)
}

private val HERO_HEIGHT = 380.dp
/** Scrolled this far, the title on the cover is under the status bar: the small title bar takes over. */
val HERO_PAST = 320.dp
/** The slot is taller than the hero by this much: the parallax slide never goes further. */
private val HERO_SLACK = 20.dp
private val HeroShape = RoundedCornerShape(bottomStart = 46.dp, bottomEnd = 46.dp)

/**
 * The cover header every collection page uses (album, playlist, artist, mix, genre, and the
 * same pages opened from the streaming side). One place, so the online and offline pages can
 * never drift apart again.
 *
 * - [art] fills the hero behind a dark scrim.
 * - [kicker] sits above the title (album artist, "ALBUM", "PLAYLIST").
 * - [onMore] null hides the ••• button.
 * - [listState]: the slower scroll of the cover (parallax).
 */
@Composable
fun CollectionHero(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    onMore: (() -> Unit)? = null,
    moreLabel: String = "More options",
    kicker: @Composable ColumnScope.() -> Unit = {},
    /** Centred in the top bar between Back and •••: the Offline / Online switch, like the player's Audio / Video. */
    topCenter: @Composable () -> Unit = {},
    art: @Composable BoxScope.() -> Unit,
) {
    when (P.style.template) {
        com.skarif.kairos.data.AppTemplate.MONO -> { MonoHero(title, subtitle, onBack, modifier, onMore, moreLabel, kicker, topCenter, art); return }
        com.skarif.kairos.data.AppTemplate.LIME -> { LimeHero(title, subtitle, onBack, modifier, onMore, moreLabel, kicker, topCenter, art); return }
        com.skarif.kairos.data.AppTemplate.MIDNIGHT -> { MidnightHero(title, subtitle, onBack, modifier, onMore, moreLabel, kicker, topCenter, art); return }
        com.skarif.kairos.data.AppTemplate.STAGE -> { StageHero(title, subtitle, onBack, modifier, onMore, moreLabel, kicker, topCenter, art); return }
        else -> Unit
    }
    Box(Modifier.fillMaxWidth().height(HERO_HEIGHT + HERO_SLACK)) {
        Box(
            modifier.fillMaxWidth().height(HERO_HEIGHT)
                .graphicsLayer {
                    val pull = 0f
                    if (pull > 0f) {
                        val s = (size.height + pull) / size.height
                        scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    } else if (listState.firstVisibleItemIndex == 0) {
                        translationY = minOf(listState.firstVisibleItemScrollOffset * 0.45f, HERO_SLACK.toPx())
                    }
                }
                .depth(HeroShape).clip(HeroShape).background(P.colors.accent),
        ) {
            art()
            Box(Modifier.fillMaxWidth().height(240.dp).align(Alignment.BottomCenter).background(HeroColors.scrim))
            // The buttons are bare, so the cover is shaded behind them.
            Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.verticalGradient(listOf(Color(0x80000000), Color.Transparent))))
            Row(
                Modifier.fillMaxWidth()
                    // Undo the stretch for the buttons, so they keep their size and place.
                    .graphicsLayer {
                        val pull = 0f
                        if (pull > 0f) {
                            val s = HERO_HEIGHT.toPx() / (HERO_HEIGHT.toPx() + pull)
                            scaleX = s; scaleY = s
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                    }
                    .statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlainIcon(Ic.Back, "Back", onBack, tint = Color.White)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { topCenter() }
                // An empty slot the size of the button keeps the switch centred when there is no menu.
                if (onMore != null) PlainIcon(Ic.More, moreLabel, onMore, tint = Color.White)
                else Spacer(Modifier.size(48.dp))
            }
            Column(
                // 18 dp, the page margin: the title lines up with everything under the cover.
                Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                kicker()
                Text(
                    title, Modifier.semantics { heading() },
                    style = T.hero, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) Text(subtitle, style = T.small, color = HeroColors.subtitle)
            }
        }
    }
}

/** The small all-caps line above a hero title ("ALBUM", "PLAYLIST"). */
@Composable
fun HeroKicker(text: String) {
    // Mono sets the title under the cover, on the page, so the kicker is page grey there.
    // The templates set the title on the page (or on a light wash), so the kicker is page grey there.
    Text(text, style = T.kicker, color = if (P.style.template != com.skarif.kairos.data.AppTemplate.KAIROS) P.colors.muted else HeroColors.subtitle)
}

/**
 * Lime's collection header, after its player: a lilac light in the page's top corner, round charcoal
 * buttons, the cover as a rounded square in the middle, and the title centred under it.
 */
@Composable
private fun LimeHero(
    title: String, subtitle: String, onBack: () -> Unit, modifier: Modifier, onMore: (() -> Unit)?, moreLabel: String,
    kicker: @Composable ColumnScope.() -> Unit, topCenter: @Composable () -> Unit, art: @Composable BoxScope.() -> Unit,
) {
    val c = P.colors
    Column(modifier.fillMaxWidth().limeAurora(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            PlainIcon(Ic.Back, "Back", onBack)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { topCenter() }
            if (onMore != null) PlainIcon(Ic.More, moreLabel, onMore) else Spacer(Modifier.size(48.dp))
        }
        Box(Modifier.padding(top = 10.dp).size(230.dp).clip(RoundedCornerShape(32.dp)).background(c.card), content = art)
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            kicker()
            Text(
                title, Modifier.semantics { heading() },
                style = T.h1.copy(fontSize = 26.sp, lineHeight = 32.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) Text(subtitle, style = T.small, color = c.muted)
        }
    }
}

/** The pink and violet light in the top left corner of Lime's Home and collection pages. */
internal fun Modifier.limeAurora(): Modifier = drawBehind {
    fun glow(color: Color, x: Float, y: Float, r: Float) =
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), Offset(x, y), r), r, Offset(x, y))
    clipRect {
        glow(Color(0xCC2F3486), 0f, 90.dp.toPx(), 250.dp.toPx())
        glow(Color(0xD9C63E92), size.width * 0.42f, (-10).dp.toPx(), 170.dp.toPx())
        glow(Color(0xB3D9C9FF), 0f, (-20).dp.toPx(), 150.dp.toPx())
    }
}

/**
 * Midnight's collection header, after its player: black, the album colour glowing from the top,
 * the cover as a round disc in a faint glass ring, the title thin and centred under it.
 */
@Composable
private fun MidnightHero(
    title: String, subtitle: String, onBack: () -> Unit, modifier: Modifier, onMore: (() -> Unit)?, moreLabel: String,
    kicker: @Composable ColumnScope.() -> Unit, topCenter: @Composable () -> Unit, art: @Composable BoxScope.() -> Unit,
) {
    val c = P.colors
    Column(
        modifier.fillMaxWidth().background(Brush.verticalGradient(0f to c.accent.copy(alpha = 0.35f), 0.6f to Color.Transparent)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ic.Back, "Back", onBack, container = Color.Transparent, content = c.text)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { topCenter() }
            if (onMore != null) CircleButton(Ic.More, moreLabel, onMore, container = Color.Transparent, content = c.text) else Spacer(Modifier.size(52.dp))
        }
        Box(
            Modifier.padding(top = 8.dp).size(250.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape).padding(14.dp).clip(CircleShape).background(c.card),
            content = art,
        )
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            kicker()
            Text(
                title, Modifier.semantics { heading() },
                style = T.h1.copy(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) Text(subtitle, style = T.small, color = c.muted)
        }
    }
}

/**
 * Mono's collection header, after its reference player: the cover edge to edge with square corners
 * and nothing over it but bare buttons, then the title in bold ink on the page below.
 */
@Composable
private fun MonoHero(
    title: String, subtitle: String, onBack: () -> Unit, modifier: Modifier, onMore: (() -> Unit)?, moreLabel: String,
    kicker: @Composable ColumnScope.() -> Unit, topCenter: @Composable () -> Unit, art: @Composable BoxScope.() -> Unit,
) {
    val c = P.colors
    val disc = c.bg.copy(alpha = 0.55f)
    Column(Modifier.fillMaxWidth()) {
        Box(modifier.fillMaxWidth().height(320.dp).background(c.chip)) {
            art()
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleButton(Ic.Back, "Back", onBack, size = 44.dp, container = disc, content = c.text, iconSize = 20.dp)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { topCenter() }
                if (onMore != null) CircleButton(Ic.More, moreLabel, onMore, size = 44.dp, container = disc, content = c.text, iconSize = 20.dp)
                else Spacer(Modifier.size(44.dp))
            }
        }
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            kicker()
            Text(
                title, Modifier.semantics { heading() },
                style = T.h2.copy(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold), color = c.text,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) Text(subtitle, style = T.body, color = c.muted)
        }
    }
}

/**
 * Stage's collection header, like its player: the picture edge to edge with square corners, meeting
 * the charcoal page only along its foot (no veil over the picture), clear glass buttons on it, then
 * the name in big condensed capitals on the page, where white type always reads.
 */
@Composable
private fun StageHero(
    title: String, subtitle: String, onBack: () -> Unit, modifier: Modifier, onMore: (() -> Unit)?, moreLabel: String,
    kicker: @Composable ColumnScope.() -> Unit, topCenter: @Composable () -> Unit, art: @Composable BoxScope.() -> Unit,
) {
    val c = P.colors
    val glass = Color(0x33000000) // a light dark disc, so the white icon reads on a pale cover
    Column(Modifier.fillMaxWidth()) {
        Box(modifier.fillMaxWidth().height(380.dp).background(c.card)) {
            art()
            // The picture melts into the page at its foot, where the name sits: solid enough behind two lines of it to read on any picture.
            Box(Modifier.fillMaxWidth().height(240.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(0f to Color.Transparent, 0.4f to (if (c.dark) Color.Black else Color.White).copy(alpha = 0.6f), 1f to (if (c.dark) Color.Black else Color.White).copy(alpha = 0.85f))))
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                // The same rimmed glass buttons as the player's top bar.
                val rim = Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                PlainIcon(Ic.Back, "Back", onBack, tint = Color.White)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { topCenter() }
                if (onMore != null) PlainIcon(Ic.More, moreLabel, onMore, tint = Color.White) else Spacer(Modifier.size(48.dp))
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                kicker()
                Text(title, Modifier.semantics { heading() }, style = T.hero.copy(fontSize = 64.sp, lineHeight = 58.sp), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) Text(subtitle, style = T.small, color = c.muted)
            }
        }
    }
}

/** Placeholders breathe softly while their content loads (the same pulse everywhere). */
@Composable
fun Modifier.skeletonPulse(): Modifier {
    val t = rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "skeletonAlpha")
    return this.graphicsLayer { alpha = a }
}

/**
 * A collection page while it loads: the hero's own size and shape, the line under it and the
 * button row, so the real page lands in the same places instead of jumping.
 */
@Composable
fun CollectionHeroSkeleton(onBack: () -> Unit) {
    val c = P.colors
    Box(Modifier.fillMaxWidth().height(HERO_HEIGHT + HERO_SLACK)) {
        Box(Modifier.fillMaxWidth().height(HERO_HEIGHT).clip(HeroShape).background(c.tint).skeletonPulse())
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
            CircleButton(Ic.Back, "Back", onBack, container = HeroColors.backContainer, content = HeroColors.backContent)
        }
    }
    Column(Modifier.padding(horizontal = 18.dp).skeletonPulse(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.padding(top = 4.dp).size(190.dp, 16.dp).clip(RoundedCornerShape(8.dp)).background(c.tint))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(c.tint))
            repeat(3) { Box(Modifier.size(52.dp).clip(RoundedCornerShape(26.dp)).background(c.tint)) }
        }
    }
}
