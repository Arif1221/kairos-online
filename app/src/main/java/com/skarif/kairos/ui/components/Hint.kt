package com.skarif.kairos.ui.components

import com.skarif.kairos.ui.theme.OnTop
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.screens.IconBadge
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Radius
import com.skarif.kairos.ui.theme.T

/** Which hints were closed; kept across launches. Settings can bring them all back. */
object Hints {
    private fun prefs(context: Context) = context.getSharedPreferences("hints", Context.MODE_PRIVATE)
    fun seen(context: Context, key: String) = prefs(context).getBoolean(key, false)
    fun dismiss(context: Context, key: String) = prefs(context).edit().putBoolean(key, true).apply()
    fun resetAll(context: Context) = prefs(context).edit().clear().apply()
}

/** One thing worth knowing: what it is in a few words, then one short line. */
class Tip(val icon: ImageVector, val title: String, val text: String)

/**
 * The one-time tips of a screen, until they're closed: a title, then one row for each tip, set like the rows
 * in Settings. It opens and folds away smoothly, so the page around it never jumps.
 */
@Composable
fun HintCard(key: String, title: String, tips: List<Tip>, modifier: Modifier = Modifier, inset: Dp = 18.dp) {
    val ctx = LocalContext.current
    if (remember(key) { Hints.seen(ctx, key) }) return
    val c = P.colors
    // Opens once. Scrolled away and back, it is simply there.
    val shown = remember(key) { MutableTransitionState(key in opened) }
    LaunchedEffect(key) { if (opened.add(key)) shown.targetState = true }
    AnimatedVisibility(
        shown, modifier,
        enter = fadeIn(tween(220, delayMillis = 80)) + expandVertically(Motion.sheet()),
        exit = fadeOut(tween(150)) + shrinkVertically(Motion.sheet()),
    ) {
        OnTop { Column(
            Modifier.padding(horizontal = inset).fillMaxWidth().cardSurface(Radius.card, c.card).padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = T.title, color = c.text)
                CircleButton(
                    Ic.Close, "Got it, hide these tips", { Hints.dismiss(ctx, key); shown.targetState = false },
                    size = 48.dp, container = Color.Transparent, content = c.muted, iconSize = 18.dp,
                )
            }
            tips.forEach { t ->
                Row(Modifier.padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(t.icon)
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = T.label, color = c.text)
                        Text(t.text, style = T.small, color = c.muted)
                    }
                }
            }
        } }
    }
}

/** Tips already opened since the app started. */
private val opened = HashSet<String>()
