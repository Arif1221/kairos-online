package com.skarif.kairos.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.NEWS
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.delay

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
 * The one-time tips of a page, as a small pop-up the first time it is [ready] to be read; "Got it", Back or a tap beside it
 * closes it for good. It waits for the setup and the what's-new pop-up, so two never lie on top of each other.
 */
@Composable
fun TipPopup(vm: MainViewModel, key: String, title: String, tips: List<Tip>, ready: Boolean = true) {
    val ctx = LocalContext.current
    var open by remember(key) { mutableStateOf(false) }
    var seen by remember(key) { mutableStateOf(Hints.seen(ctx, key)) }
    if (seen) return
    val settings by vm.settings.collectAsStateWithLifecycle()
    val go = ready && settings.onboarded && settings.look.news >= NEWS && OpeningOn.count == 0
    LaunchedEffect(go) { if (go) { delay(700); open = true } }
    if (!open) return
    val c = P.colors
    val close = { Hints.dismiss(ctx, key); seen = true }
    KairosDialog(
        onDismissRequest = close,
        title = { Text(title, Modifier.semantics { heading() }, style = T.h2, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                tips.forEach { t ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(t.icon, null, tint = c.text, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = T.label, color = c.text)
                            Text(t.text, style = T.small, color = c.muted)
                        }
                    }
                }
            }
        },
        confirmButton = { Pill("Got it", close, accent = true) },
    )
}
