package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.PreviousLook
import com.skarif.kairos.data.Settings
import com.skarif.kairos.ui.components.Card
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.SectionHeading
import com.skarif.kairos.ui.components.StackDots
import com.skarif.kairos.ui.components.TemplateStack
import com.skarif.kairos.ui.motion.Motion
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T

/**
 * Settings > Templates: leaf through the stack, read what the front one sets, then use it. Below it, the way
 * back to the look you had before.
 */
@Composable
fun TemplatesPage(s: Settings, onApply: (AppTemplate) -> Unit, onGoBack: () -> Unit) {
    val c = P.colors
    val current = s.look.template
    val pager = rememberPagerState(current.ordinal) { AppTemplate.entries.size }
    // Undo, "Go back" and a restored backup change the template from outside: bring that one to the front.
    LaunchedEffect(current) { if (pager.currentPage != current.ordinal) pager.animateScrollToPage(current.ordinal, animationSpec = Motion.spatial()) }
    val front = AppTemplate.entries[pager.currentPage]
    val inUse = front == current
    val drifted = inUse && front.applyTo(s) != s
    Card(Modifier) {
        TemplateStack(pager, current, onUse = { if (it != current) onApply(it) })
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StackDots(AppTemplate.entries.size, pager.currentPage)
            Text(front.label, style = T.h2, color = c.text)
            Text(front.blurb, style = T.small, color = c.muted, textAlign = TextAlign.Center, minLines = 2)
        }
        when {
            !inUse -> Pill("Use ${front.label}", { onApply(front) }, Modifier.fillMaxWidth(), accent = true)
            drifted -> Pill("Reset to how ${front.label} ships", { onApply(front) }, Modifier.fillMaxWidth(), icon = Ic.Refresh)
            else -> Pill("In use", {}, Modifier.fillMaxWidth(), icon = Ic.Check)
        }
    }
    val before = PreviousLook.template(s)
    if (before != null) Card(Modifier) {
        val crashed = PreviousLook.cameBackAfterCrash(s)
        val calm = PreviousLook.wentCalm(s)
        SectionHeading(if (calm) "Kairos kept closing" else if (crashed) "${before.label} kept crashing" else "Your previous look")
        Text(
            if (calm) "Moving backgrounds, lyrics scenes, the visualizer and glass blur are off, in case one of them was the cause."
            else if (crashed) "The app closed twice soon after you picked it, so the look you had before is back."
            else "${before.label}, with every change you had made to it.",
            style = T.small, color = c.muted,
        )
        Pill(if (calm) "Turn them on again" else if (crashed) "Try ${before.label} again" else "Go back to it", onGoBack, icon = Ic.Refresh)
    }
    Card(Modifier) {
        SectionHeading(if (inUse) "Your look now" else "What ${front.label} sets")
        val l = if (inUse) s.look else front.applyTo(s).look
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Fact("Mode", when (front.dark) { true -> "Always dark"; false -> "Always light"; null -> "Follows the phone" })
            Fact("Background", l.background.label)
            Fact("Player layout", l.layout.label)
            Fact("Cover shape", l.coverShape.label)
            Fact("Buttons", l.controls.label)
            Fact("Font", l.font.label)
        }
        Text(
            if (drifted) "Some of this is your own choice, not ${front.label}'s." else "Fine-tune any of it in Appearance and Player.",
            style = T.small, color = c.muted,
        )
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
