package com.skarif.kairos.ui.components

import com.skarif.kairos.ui.theme.onTop
import androidx.compose.animation.AnimatedContent
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.ControlStyle
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * Previous / play-pause / next under the seek bar, in one of five looks ([ControlStyle]).
 * [ControlStyle.ROUNDED] is the original: two round buttons around a wide "Play" pill.
 */
@Composable
fun PlayerControls(
    style: ControlStyle,
    playing: Boolean,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** Sizes every button by this factor, so the row fits any screen (see CoverLayout.fit). */
    scale: Float = 1f,
) {
    if (style == ControlStyle.ROUNDED) {
        RoundedControls(playing, onPrevious, onToggle, onNext, modifier, leading, trailing, scale)
    } else {
        IconControls(style, playing, onPrevious, onToggle, onNext, modifier, leading, trailing, scale)
    }
}

@Composable
private fun RoundedControls(
    playing: Boolean, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier,
    leading: (@Composable () -> Unit)?, trailing: (@Composable () -> Unit)?, k: Float,
) {
    val c = P.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * k)) {
        leading?.invoke()
        CircleButton(Ic.Prev, "Previous song", onPrevious, size = 60.dp * k, iconSize = 24.dp * k)
        val playPress = remember { MutableInteractionSource() }
        Row(
            Modifier
                .weight(1f)
                .height(76.dp * k)
                .then(PressScaleHolder.modifier(playPress, 0.95f))
                .clip(Shapes.card)
                .background(c.ink)
                .clickable(interactionSource = playPress, indication = ripple(), role = Role.Button, onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            AnimatedContent(
                playing,
                transitionSpec = { (fadeIn(tween(160)) + scaleIn(tween(200), 0.7f)) togetherWith fadeOut(tween(120)) },
                label = "playPause",
            ) { isPlaying ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(if (isPlaying) Ic.Pause else Ic.Play, null, tint = c.inkFg, modifier = Modifier.size(26.dp))
                    Text(if (isPlaying) "Pause" else "Play", color = c.inkFg, style = T.cardTitle)
                }
            }
        }
        CircleButton(Ic.Next, "Next song", onNext, size = 60.dp * k, iconSize = 24.dp * k)
        trailing?.invoke()
    }
}

/** The four icon-only looks. They differ only in size, fill and outline, so one row serves all of them. */
@Composable
private fun IconControls(
    style: ControlStyle, playing: Boolean,
    onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier,
    leading: (@Composable () -> Unit)?, trailing: (@Composable () -> Unit)?, k: Float,
) {
    val c = P.colors
    // The side buttons: (size, icon size, fill, outline colour, outline width, icon colour).
    val white = com.skarif.kairos.ui.theme.onNightPage()
    val side: ButtonLook
    val play: ButtonLook
    when (style) {
        ControlStyle.CIRCLE -> {
            // Kairos: the side buttons are a soft tint of the text colour, no outline, so they sit in the
            // page instead of on it like stickers; the play disc stays the one solid shape.
            side = if (P.style.template == com.skarif.kairos.data.AppTemplate.KAIROS) if (white) ButtonLook(60.dp, 32.dp, onPageFill(), null, 0.dp, c.text.onTop()) else ButtonLook(60.dp, 32.dp, c.text.copy(alpha = 0.07f), null, 0.dp, c.text)
            else ButtonLook(60.dp, 32.dp, if (c.dark) c.chip else c.card, c.hairlineSoft, c.hairlineWidth, c.text)
            play = ButtonLook(104.dp, 54.dp, c.ink, null, 0.dp, c.inkFg)
        }
        ControlStyle.OUTLINE -> {
            side = ButtonLook(58.dp, 30.dp, null, c.text.copy(alpha = 0.35f), 1.5.dp, c.text)
            play = ButtonLook(100.dp, 50.dp, null, c.text, 2.dp, c.text)
        }
        ControlStyle.GLYPH -> {
            side = ButtonLook(60.dp, 30.dp, null, null, 0.dp, c.text)
            // Midnight: the play button is a thin ring round the glyph; the others stay bare.
            play = if (P.style.template == com.skarif.kairos.data.AppTemplate.MIDNIGHT) ButtonLook(84.dp, 34.dp, null, c.text.copy(alpha = 0.6f), 1.5.dp, c.text)
            else ButtonLook(104.dp, 58.dp, null, null, 0.dp, c.text)
        }
        else -> { // MINIMAL
            side = ButtonLook(50.dp, 22.dp, null, null, 0.dp, c.muted)
            // Mono: one solid ink disc with a soft grey ring; the rest stay thin grey glyphs.
            play = if (P.style.template == com.skarif.kairos.data.AppTemplate.MONO) ButtonLook(68.dp, 26.dp, c.ink, c.muted.copy(alpha = 0.3f), 5.dp, c.inkFg)
            else ButtonLook(78.dp, 38.dp, null, null, 0.dp, c.text)
        }
    }
    val sideK = side.scaled(k)
    val playK = play.scaled(k)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        leading?.invoke()
        IconControl(Ic.Prev, "Previous song", onPrevious, sideK)
        IconControl(if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", onToggle, playK)
        IconControl(Ic.Next, "Next song", onNext, sideK)
        trailing?.invoke()
    }
}

/** Size, icon size, fill, outline colour and width, and icon colour of one button. */
private class ButtonLook(val size: Dp, val icon: Dp, val fill: Color?, val line: Color?, val lineWidth: Dp, val tint: Color) {
    fun scaled(k: Float) = if (k == 1f) this else ButtonLook(size * k, icon * k, fill, line, lineWidth, tint)
}

@Composable
private fun IconControl(icon: ImageVector, description: String, onClick: () -> Unit, look: ButtonLook) {
    val interaction = remember { MutableInteractionSource() }
    val view = LocalView.current
    Box(
        Modifier
            .size(look.size)
            .pressScale(interaction)
            .then(if (look.fill != null && look.fill.alpha > 0.5f) Modifier.depth(CircleShape, 16.dp) else Modifier)
            .clip(CircleShape)
            .then(if (look.fill != null) Modifier.background(look.fill) else Modifier)
            .then(if (look.line != null) Modifier.border(look.lineWidth, look.line, CircleShape) else Modifier)
            .clickable(interactionSource = interaction, indication = ripple(), role = Role.Button) { view.tick(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(icon, animationSpec = tween(180), label = "controlIcon") { ic ->
            Icon(ic, description, tint = look.tint, modifier = Modifier.size(look.icon))
        }
    }
}
