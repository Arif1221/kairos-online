package com.skarif.kairos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.motion.RubberBand
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * The header of a back-button list page (Artists, Albums, Playlists, Downloads, a Home shelf,
 * Import): the same frosted panel as the main tabs ([TabHeader]), with Back on the left and
 * [name] centred, then an optional kicker, the big [title], an optional muted line and [content]
 * (actions, hints). One look for every page, tab or not.
 *
 * Put it as the first item of the page's list, with no status-bar or top padding on the list.
 * [inset] is the list's own side padding (0 for none); the panel reaches past it to the edges.
 */
@Composable
fun PageHeader(
    title: AnnotatedString,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** The small centred page name in the top bar. */
    name: String = "",
    subtitle: String? = null,
    kicker: String? = null,
    /** The page's overscroll: the panel stretches and the title grows a little when the list is pulled down. */
    band: RubberBand? = null,
    inset: Dp = 0.dp,
    /** Replaces [name]: the Offline / Online switch, like the player's Audio / Video. */
    center: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val c = P.colors
    BackTabHeader(
        name, onBack,
        modifier = if (inset > 0.dp) modifier.bleed(inset) else modifier,
        pull = { band?.pull ?: 0f },
        center = center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (kicker != null) Text(kicker.uppercase(), style = T.kicker, color = c.muted)
            Text(
                title,
                if (band != null) Modifier.stretchTitle { band.pull } else Modifier,
                style = T.h1, color = c.text,
            )
            if (subtitle != null) Text(subtitle, style = T.small, color = c.muted)
        }
        content()
    }
}
