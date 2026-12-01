package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.Settings
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.TemplatePicker
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * Settings > Templates: pick a whole look, see what the current one sets, and put it back the way it
 * ships after you've changed parts of it.
 */
@Composable
fun TemplatesPage(s: Settings, onApply: (AppTemplate) -> Unit) {
    val c = P.colors
    val t = s.look.template
    Card(Modifier) {
        Text("A whole look in one tap: colours, buttons, type, background, player and cover shape. Fine-tune any of it in Appearance and Player afterwards.", style = T.small, color = c.muted)
        TemplatePicker(t) { onApply(it) }
    }
    Card(Modifier) {
        SectionHeading("${t.label} sets")
        val l = s.look
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Fact("Mode", when (t.dark) { true -> "Dark, pure black"; false -> "Light"; null -> "Follows the phone" })
            Fact("Background", l.background.label)
            Fact("Player layout", l.layout.label)
            Fact("Cover shape", l.coverShape.label)
            Fact("Buttons", l.controls.label)
            Fact("Font", l.font.label)
        }
        // Changed something the template sets? Offer to put it back.
        val drifted = t.applyTo(s) != s
        if (drifted) {
            Text("You've changed some of ${t.label}'s choices since you picked it.", style = T.small, color = c.muted)
            Pill("Reset to ${t.label}", { onApply(t) }, icon = Ic.Refresh, accent = true)
        } else {
            Text("Everything is as ${t.label} ships.", style = T.small, color = c.muted)
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    val c = P.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = T.body, color = c.muted)
        Text(value, style = T.body, color = c.text)
    }
}
