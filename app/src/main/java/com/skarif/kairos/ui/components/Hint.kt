package com.skarif.kairos.ui.components

import android.content.Context
import com.skarif.kairos.ui.theme.Shapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import androidx.compose.ui.unit.Dp

/** Which hints were closed; kept across launches. Settings can bring them all back. */
object Hints {
    private fun prefs(context: Context) = context.getSharedPreferences("hints", Context.MODE_PRIVATE)
    fun seen(context: Context, key: String) = prefs(context).getBoolean(key, false)
    fun dismiss(context: Context, key: String) = prefs(context).edit().putBoolean(key, true).apply()
    fun resetAll(context: Context) = prefs(context).edit().clear().apply()
}

/**
 * A short "what is this" card at the top of a screen, until it's closed. Plain text on the
 * card colour: it explains, it doesn't advertise.
 */
@Composable
fun HintCard(key: String, title: String, lines: List<String>, modifier: Modifier = Modifier, inset: Dp = 18.dp) {
    val ctx = LocalContext.current
    // Seen before: nothing at all. Closed now: it folds away instead of vanishing.
    if (remember(key) { Hints.seen(ctx, key) }) return
    var shown by remember(key) { mutableStateOf(true) }
    val c = P.colors
    androidx.compose.animation.AnimatedVisibility(
        shown, modifier,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) +
            androidx.compose.animation.shrinkVertically(com.skarif.kairos.ui.motion.Motion.sheet()) +
            androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(200), targetScale = 0.96f),
    ) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = inset).depth(Shapes.item).clip(Shapes.item).background(c.card).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Ic.Info, null, tint = c.accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = T.rowTitle, color = c.text)
            lines.forEach { Text(it, style = T.small, color = c.muted) }
        }
        CircleButton(Ic.Close, "Got it, hide this tip", { Hints.dismiss(ctx, key); shown = false }, size = 48.dp, container = androidx.compose.ui.graphics.Color.Transparent, content = c.muted, iconSize = 18.dp)
    }
    }
}
