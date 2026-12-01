package com.skarif.kairos.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * Offline | Online: which side of a page is showing. Same capsule as the player's Audio | Video
 * switch, so it reads as the same kind of control. [onArt] is for the top of a cover (dark glass,
 * white selection, like the player); otherwise it follows the theme.
 */
@Composable
fun SourceToggle(online: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier, onArt: Boolean = false) {
    val c = P.colors
    val track = if (onArt) Color(0x59000000) else if (c.dark) c.chip else c.line.copy(alpha = 0.5f)
    val edge = if (onArt) Color.White.copy(alpha = 0.14f) else c.hairline
    Row(
        modifier.clip(CircleShape).background(track).border(1.dp, edge, CircleShape).padding(3.dp).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Segment("Offline", !online, onArt) { onSelect(false) }
        Segment("Online", online, onArt) { onSelect(true) }
    }
}

@Composable
private fun Segment(label: String, selected: Boolean, onArt: Boolean, onClick: () -> Unit) {
    val c = P.colors
    val bg by animateColorAsState(
        if (!selected) Color.Transparent else if (onArt) Color.White else c.text, tween(220), label = "srcBg",
    )
    val fg by animateColorAsState(
        if (selected) (if (onArt) Color.Black else c.bg) else (if (onArt) Color.White else c.text), tween(220), label = "srcFg",
    )
    Row(
        Modifier.clip(CircleShape).background(bg)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(label, style = T.smallStrong, color = fg, maxLines = 1)
    }
}
