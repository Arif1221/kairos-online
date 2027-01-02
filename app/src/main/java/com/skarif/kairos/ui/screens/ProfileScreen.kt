package com.skarif.kairos.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.Settings
import com.skarif.kairos.online.Persona
import com.skarif.kairos.online.Picture
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.PageHeader
import com.skarif.kairos.ui.components.ScreenBackground
import com.skarif.kairos.ui.components.SectionTitle
import com.skarif.kairos.ui.components.cardSurface
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import com.skarif.kairos.ui.theme.mixedHeadline
import kotlinx.coroutines.delay

private val INK = Color(0xFF17171B)

/** The built-in pictures, on a field of 88 by 88 around the middle. The same shapes as on Windows (src/ui/faces.tsx). */
private fun DrawScope.picture(p: Picture) {
    fun oval(x: Float, y: Float, rx: Float, ry: Float, c: Color) = drawOval(c, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))
    fun dot(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, r, Offset(x, y))
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) = drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))
    when (p) {
        Picture.RECORD -> {
            dot(0f, 0f, 30f, INK)
            for (r in listOf(25f, 20.5f, 16f)) drawCircle(Color.White.copy(alpha = 0.18f), r, Offset.Zero, style = Stroke(1f))
            dot(0f, 0f, 10f, Color.White); dot(0f, 0f, 2.2f, INK)
        }
        Picture.CAT -> {
            val fur = Color(0xFF2B2233)
            drawPath(Path().apply { moveTo(-24f, -26f); lineTo(-8f, -15f); lineTo(8f, -15f); lineTo(24f, -26f); lineTo(25f, 6f); cubicTo(22f, 30f, -22f, 30f, -25f, 6f); close() }, fur)
            for (s in listOf(-10f, 10f)) { oval(s, 2f, 4.6f, 6f, Color(0xFFFFE08A)); oval(s, 2f, 1.5f, 5f, fur) }
            drawPath(Path().apply { moveTo(-3f, 11f); lineTo(3f, 11f); lineTo(0f, 14.5f); close() }, Color(0xFFF39BB0))
        }
        Picture.MOON -> {
            dot(0f, 0f, 25f, Color(0xFFFFF6DA))
            val spot = Color(0xFFBEA56E).copy(alpha = 0.45f)
            dot(-9f, -7f, 5f, spot); dot(8f, 4f, 7f, spot); dot(-5f, 12f, 3.5f, spot); dot(10f, -12f, 3f, spot)
        }
        Picture.TAPE -> {
            val shell = Color(0xFFFBF4E6)
            box(-29f, -19f, 58f, 38f, 6f, shell); drawRect(Color(0xFFE8615A), Offset(-29f, -14f), Size(58f, 3f)); box(-19f, -8f, 38f, 15f, 7.5f, Color(0xFF22222A))
            dot(-11f, -0.5f, 4.5f, shell); dot(11f, -0.5f, 4.5f, shell)
        }
        Picture.GHOST -> {
            drawPath(Path().apply {
                moveTo(-21f, 24f); lineTo(-21f, -4f); cubicTo(-21f, -32f, 21f, -32f, 21f, -4f); lineTo(21f, 24f)
                lineTo(14f, 18f); lineTo(7f, 24f); lineTo(0f, 18f); lineTo(-7f, 24f); lineTo(-14f, 18f); close()
            }, Color.White)
            oval(-8f, -4f, 3.2f, 4.5f, INK); oval(8f, -4f, 3.2f, 4.5f, INK)
        }
        Picture.FLOWER -> {
            repeat(6) { i -> rotate(i * 60f, Offset.Zero) { oval(0f, -16f, 9.5f, 13f, Color.White) } }
            dot(0f, 0f, 9f, Color(0xFFFFC84A))
        }
        Picture.CUP -> {
            box(-20f, -10f, 33f, 30f, 8f, Color.White)
            drawArc(Color.White, -80f, 160f, false, Offset(6f, -5f), Size(16f, 16f), style = Stroke(4.5f, cap = StrokeCap.Round))
            for (x in listOf(-11f, -2f)) drawPath(Path().apply { moveTo(x, -16f); quadraticTo(x + 5f, -21f, x, -27f) }, Color.White, style = Stroke(3f, cap = StrokeCap.Round))
        }
        Picture.LETTER -> Unit
    }
}

/** Someone's picture on their colour. [plain]: one to pick, not picked. */
@Composable
internal fun Face(name: String, pic: Picture, colour: Int, size: Dp, modifier: Modifier = Modifier, plain: Boolean = false, ring: Boolean = false) {
    val col = if (plain) P.colors.text.copy(alpha = 0.14f) else Color(Persona.COLOURS[colour])
    Box(modifier.size(size).then(if (ring) Modifier.border(2.5.dp, Color.White.copy(alpha = 0.92f), CircleShape) else Modifier).padding(if (ring) 2.dp else 0.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            if (!plain) drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))))
            translate(this.size.width / 2, this.size.height / 2) { scale(this.size.width / 88f, this.size.width / 88f, Offset.Zero) { picture(pic) } }
        }
        if (pic == Picture.LETTER) Text(Persona.firstLetter(name), style = T.title.copy(fontSize = (size.value * 0.44f).sp, lineHeight = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold), color = if (plain) P.colors.text else Color.White)
    }
}
@Composable internal fun Face(who: Persona, size: Dp, modifier: Modifier = Modifier, ring: Boolean = false) = Face(who.name, who.pic, who.colour, size, modifier, ring = ring)

internal val Settings.picture: Picture get() = Picture.entries.firstOrNull { it.name == myPicture } ?: Picture.RECORD

/** Your name, picture and colour in Listen together. */
@Composable
fun ProfileScreen(vm: MainViewModel, onBack: () -> Unit) {
    val c = P.colors
    val s by vm.settings.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(vm.settings.value.myName) }
    LaunchedEffect(name) { delay(400); Persona.cleanName(name).let { n -> if (n != vm.settings.value.myName) vm.updateSettings { it.copy(myName = n) } } }
    fun done() { Persona.cleanName(name).let { n -> vm.updateSettings { it.copy(myName = n) } }; onBack() }
    ScreenBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp + navBarBottom() + LocalBottomClearance.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item(key = "head") { PageHeader(mixedHeadline("Your " to false, "profile" to true), ::done, name = "Profile") }
            item(key = "me") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Face(name, s.picture, s.myColour, 112.dp)
                    OutlinedTextField(
                        name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, textStyle = T.title.copy(color = c.text), shape = RoundedCornerShape(20.dp),
                        placeholder = { Text("Your name", style = T.title, color = c.muted) }, trailingIcon = { Icon(Ic.Edit, null, Modifier.size(20.dp), tint = c.muted) }, colors = fieldColors(),
                    )
                }
            }
            item(key = "pictures") {
                SectionTitle("Picture")
                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp).fillMaxWidth().cardSurface().padding(vertical = 18.dp, horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Picture.entries.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            row.forEach { p ->
                                val on = p == s.picture
                                Box(Modifier.size(72.dp).clip(CircleShape).selectable(on, role = Role.RadioButton) { vm.updateSettings { it.copy(myPicture = p.name) } }.semantics { contentDescription = p.label }, contentAlignment = Alignment.Center) {
                                    if (on) Box(Modifier.size(72.dp).border(2.5.dp, c.text, CircleShape))
                                    Face(name, p, s.myColour, 62.dp, plain = !on)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "colours") {
                SectionTitle("Colour")
                Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp).fillMaxWidth().cardSurface().padding(vertical = 12.dp, horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Persona.COLOURS.forEachIndexed { i, col ->
                        val on = i == s.myColour
                        Box(Modifier.weight(1f).height(48.dp).selectable(on, role = Role.RadioButton) { vm.updateSettings { it.copy(myColour = i) } }.semantics { contentDescription = "Colour ${i + 1}" }, contentAlignment = Alignment.Center) {
                            if (on) Box(Modifier.size(42.dp).border(2.5.dp, c.text, CircleShape))
                            Box(Modifier.size(32.dp).clip(CircleShape).background(Color(col)))
                        }
                    }
                }
            }
            item(key = "says") { Text("Friends see this when you listen together. It stays on this phone: no account, no photo, and nobody can search for you. In a room it travels sealed, so only your friends can read it.", Modifier.padding(horizontal = 24.dp), style = T.body, color = c.muted) }
        }
    }
}
