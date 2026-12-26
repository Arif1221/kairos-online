package com.skarif.kairos.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.T
import kotlin.math.PI
import kotlin.math.cos

/** A rhythm to breathe in: seconds in, held, out and held. */
internal enum class Breath(val label: String, val hint: String, private vararg val seconds: Int) {
    CALM("Calm", "4 seconds in, 6 out. For any moment", 4, 0, 6, 0),
    EVEN("Even", "4 in, 4 held, 4 out, 4 held. For a clear head", 4, 4, 4, 4),
    SLEEP("Sleep", "4 in, 7 held, 8 out. For falling asleep", 4, 7, 8, 0);

    /** What to do [t] seconds after the start, and how full the breath is then, 0 to 1. */
    fun at(t: Float): Pair<String, Float> {
        var left = t.coerceAtLeast(0f) % seconds.sum()
        for ((i, long) in seconds.withIndex()) {
            if (left < long) {
                val soft = (1 - cos(PI.toFloat() * left / long)) / 2
                return when (i) { 0 -> "Breathe in" to soft; 1 -> "Hold" to 1f; 2 -> "Breathe out" to 1 - soft; else -> "Hold" to 0f }
            }
            left -= long
        }
        return "Breathe in" to 0f
    }
}

/** A ring of light that fills and empties with the breath, its ripples a little behind. With reduced motion only the words change. */
@Composable
internal fun BreathRing(kind: Breath, across: Dp, modifier: Modifier = Modifier) {
    val still = rememberReducedMotion()
    var t by remember(kind) { mutableFloatStateOf(0f) }
    LaunchedEffect(kind) { val began = withFrameNanos { it }; while (true) t = (withFrameNanos { it } - began) / 1e9f }
    val word by remember(kind) { derivedStateOf { kind.at(t).first } }
    Box(
        modifier.size(across).drawBehind {
            val r = size.minDimension / 2
            // A little dusk, or white words are lost on a bright sky.
            drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = 0.42f), 0.6f to Color.Black.copy(alpha = 0.26f), 1f to Color.Transparent, radius = r * 1.25f), r * 1.25f)
            for (k in 2 downTo 0) {
                val full = if (still) 0.6f else kind.at(t - 0.4f * k).second
                val at = r * (0.46f + 0.44f * full + 0.05f * k * full)
                drawCircle(Color.White.copy(alpha = 0.10f - 0.02f * k), at)
                drawCircle(Color.White.copy(alpha = 0.75f / (1 + 2 * k)), at, style = Stroke((1.6f - 0.4f * k).dp.toPx()))
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(word, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, transitionSpec = { fadeIn(tween(500, 150)) togetherWith fadeOut(tween(250)) }, contentAlignment = Alignment.Center, label = "breath") {
            Text(it, style = T.title, color = Color.White, maxLines = 1, softWrap = false)
        }
    }
}
