package com.skarif.kairos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * One setting with a fixed set of choices. The rule for every Settings page:
 * - up to 3 choices: the title, then a segmented control under it;
 * - 4 or more: one row (title, the current choice, a chevron) that opens a sheet with the choices.
 * Either way it is one row in its card, the same height and style as a [ToggleRow], instead of a
 * label over a wrapping cloud of pills. [note] is the muted line under it (often the choice's blurb).
 */
@Composable
fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    note: String? = null,
    onSelect: (T) -> Unit,
) {
    val c = P.colors
    if (options.size <= 3) {
        Column(Modifier.settingAnchor(title).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = T.title, color = c.text)
            Segmented(options.map(label), options.indexOf(selected).coerceAtLeast(0), { onSelect(options[it]) })
            if (note != null) Text(note, style = T.small, color = c.muted)
        }
        return
    }
    var open by remember { mutableStateOf(false) }
    Column(Modifier.settingAnchor(title).fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClickLabel = "Choose $title") { open = true },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, Modifier.weight(1f), style = T.title, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label(selected), Modifier.widthIn(max = 170.dp), style = T.body, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
            Icon(Ic.Chevron, null, tint = c.muted, modifier = Modifier.size(20.dp))
        }
        if (note != null) Text(note, style = T.small, color = c.muted)
    }
    // The choice is applied once the sheet has finished closing, not while it slides away. Some
    // choices rebuild the whole app (Interface size changes every measurement, a layout or theme
    // change re-lays out the player); doing that under the closing sheet is what left it stuck.
    var chosen by remember { mutableStateOf<Any?>(NONE) }
    if (open) ActionSheet(
        title = title,
        groups = listOf(options.map { o -> SheetAction(label(o), selected = o == selected) { if (o != selected) chosen = o } }),
        onDismiss = {
            open = false
            val pick = chosen
            chosen = NONE
            @Suppress("UNCHECKED_CAST")
            if (pick !== NONE) onSelect(pick as T)
        },
    )
}

/** "Nothing chosen" for [ChoiceRow]; null can be a real choice. */
private object NONE
