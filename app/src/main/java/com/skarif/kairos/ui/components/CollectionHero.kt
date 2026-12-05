package com.skarif.kairos.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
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

private val HERO_HEIGHT = 380.dp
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
                .clip(HeroShape).background(P.colors.accent),
        ) {
            art()
            Box(Modifier.fillMaxWidth().height(240.dp).align(Alignment.BottomCenter).background(HeroColors.scrim))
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
                    .statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleButton(Ic.Back, "Back", onBack, container = HeroColors.backContainer, content = HeroColors.backContent)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { topCenter() }
                // An empty slot the size of the button keeps the switch centred when there is no menu.
                if (onMore != null) CircleButton(Ic.More, moreLabel, onMore, container = HeroColors.moreContainer, content = Color.White)
                else Spacer(Modifier.size(52.dp))
            }
            Column(
                Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 22.dp, bottom = 30.dp),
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
    Text(text, style = T.kicker, color = HeroColors.subtitle)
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
