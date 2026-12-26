package com.skarif.kairos.ui.scenes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.skarif.kairos.ui.components.PillGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.data.SceneKind
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.sceneInks
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.Shapes
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private data class Still(val id: SceneId, val inks: Pair<Int, Int?>, val day: Boolean, val gif: Int)

/** Every scene for the last two covers or so, 140 KB each. */
private val stills = LruCache<Still, ImageBitmap>(48)
private val painting = Mutex() // one at a time: a page of them must not take every core

/** The picture in the app of a scene that is [LiveScene.pictured], as tall as a phone. */
internal fun pictureOf(id: SceneId, day: Boolean = false): Bitmap =
    checkNotNull(sceneResources).assets.open("scenes/${id.name.lowercase()}${if (day) "-day" else ""}.webp").use(BitmapFactory::decodeStream)

/** Its part to choose it by: without the sky and ground that only a tall page shows. */
private fun tileOf(id: SceneId, day: Boolean): Bitmap = pictureOf(id, day).let { b ->
    val high = b.width * 4 / 3
    Bitmap.createBitmap(b, 0, ((b.height - high) * LIVE.getValue(id).low).toInt(), b.width, high)
}

/** One still picture of a scene, small, to choose it by. */
@Composable
private fun ScenePicture(id: SceneId, day: Boolean, own: Boolean, modifier: Modifier) {
    @Suppress("NAME_SHADOWING") val id = if (day) id.inDay() else id
    val want = Still(id, if (own) ownColour(id) to null else sceneInks(), day, if (id.kind == SceneKind.OWN) OwnGifs.version else 0)
    val picture by produceState(stills[want], want) {
        value = stills[want] ?: painting.withLock {
            stills[want] ?: withContext(Painting) {
                (if (LIVE[id]?.pictured(own) == true) tileOf(id, day) else Bitmap.createBitmap(162, 216, Bitmap.Config.ARGB_8888).also {
                    makeScene(id, 162f, 216f, want.inks.first, day, want.inks.second).draw(Canvas(it), 20f, 0f, ScenePulse())
                }).asImageBitmap()
            }.also { stills.put(want, it) }
        }
    }
    Box(modifier.background(if (day) P.colors.chip else Color.Black)) {
        picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = if (id.kind == SceneKind.PIXEL) FilterQuality.None else FilterQuality.Medium) }
    }
}

/** Something to choose by its picture: a mood or a scene. Without an [id] it is the "off" one. [own]: in the scene's own colours, not the cover's. */
@Composable
fun PictureTile(label: String, id: SceneId?, on: Boolean, modifier: Modifier = Modifier, day: Boolean = false, own: Boolean = false, shape: Float = 0.95f, onClick: () -> Unit) {
    val c = P.colors
    Column(
        modifier.clip(Shapes.small).selectable(on, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val frame = Modifier.fillMaxWidth().aspectRatio(shape).clip(Shapes.small).then(if (on) Modifier.border(2.5.dp, c.ink, Shapes.small) else Modifier)
        if (id != null && (id.kind != SceneKind.OWN || OwnGifs.has(id))) ScenePicture(id, day, own, frame)
        else Box(frame.background(c.chip), contentAlignment = Alignment.Center) { Icon(if (id == null) Ic.Close else Ic.Plus, null, tint = c.muted) }
        Text(label, style = if (on) T.smallBold else T.small, color = if (on) c.text else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/**
 * Choose a scene by its picture, a kind at a time: tabs, and under them a page of big pictures, or with [strip] one row to swipe where
 * there is little room. With [bySong], the first choice (null) leaves it to each song, shown as this song's own scene. [gif]: the place for one's own.
 */
@Composable
fun ScenePicker(kinds: List<SceneKind>, selected: SceneId?, gif: SceneId, modifier: Modifier = Modifier, bySong: SceneId? = null, day: Boolean = false, side: Dp = 0.dp, strip: Boolean = false, onPick: (SceneId?) -> Unit) {
    @Suppress("NAME_SHADOWING") val selected = if (day) selected?.inDay() else selected
    var kind by rememberSaveable { mutableStateOf(selected?.kind ?: kinds.first()) }
    val ids = (if (bySong != null && kind == kinds.first()) listOf(null) else emptyList()) + SceneId.of(kind).map { if (day) it.inDay() else it }.distinct()
    val tile: @Composable (SceneId?, Modifier) -> Unit = { id, m ->
        PictureTile((if (day) id?.byDay else id?.label) ?: "By song", id ?: bySong, id == selected, m, day, shape = 0.72f) { onPick(id) }
    }
    Column(modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PillGroup(kinds + SceneKind.OWN, kind, { it.label }, { kind = it }, Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = side))
        if (kind == SceneKind.OWN) Row(Modifier.padding(horizontal = side), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GifTile(gif, selected == gif, Modifier.width(TILE), day, 0.72f) { onPick(gif) }
            Text("Any GIF from this phone, up to 40 MB. A copy stays in the app, and goes into backups if it's small.", Modifier.weight(1f), style = T.small, color = P.colors.muted)
        }
        else if (strip) key(kind) {
            LazyRow(
                Modifier.fillMaxWidth().selectableGroup(), rememberLazyListState((ids.indexOf(selected) - 1).coerceAtLeast(0)), // the chosen one in view, and a bit of the one before it
                contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) { items(ids) { tile(it, Modifier.width(TILE)) } }
        }
        else Column(Modifier.padding(horizontal = side).selectableGroup(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ids.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { tile(it, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val TILE = 104.dp

/** The picture of each mood: what Zen shows, and what the mood is chosen by. */
fun moodScene(mood: String): SceneId = when (mood) {
    "Study" -> SceneId.STUDY
    "Late café" -> SceneId.CAFE
    "Lofi" -> SceneId.ROOM
    "Night train" -> SceneId.TRAIN
    "Deep forest" -> SceneId.CAMP
    "Storm" -> SceneId.THUNDER
    "Golden wood" -> SceneId.GROVE
    "Riverside" -> SceneId.FALLS
    "Hilltop" -> SceneId.GRAMOPHONE
    "Windy meadow" -> SceneId.MEADOW
    "Story hill" -> SceneId.RIBBON
    "Farm at dusk" -> SceneId.FARM
    "Cliff house" -> SceneId.CLIFF
    "Above the clouds" -> SceneId.ABOVE
    "Seaside" -> SceneId.OCEAN
    "Deep sea" -> SceneId.DEEP
    "River of lanterns" -> SceneId.LANTERNS
    "Night camp" -> SceneId.AURORA
    "Dandelion night" -> SceneId.DANDELION
    "Fireside" -> SceneId.FIRE
    "Winter cabin" -> SceneId.SNOW
    else -> SceneId.GLASS
}

/** The colour a scene has by itself, for Zen: no song plays there, so there is no cover to take it from. */
internal fun ownColour(id: SceneId): Int = when (id) {
    SceneId.RAIN -> 0xFF3F6FB8
    SceneId.FIRE -> 0xFF4456B8
    SceneId.OCEAN -> 0xFF2C78C4
    SceneId.AURORA -> 0xFF1FB58C
    SceneId.GLASS -> 0xFF3D7CC0
    SceneId.SNOW -> 0xFF4F8FD0
    SceneId.ROOM -> 0xFF6A5AC8
    SceneId.TRAIN -> 0xFF4A62D0
    SceneId.FALLS -> 0xFF1F9A80
    SceneId.TOWN -> 0xFF2F5FC8
    SceneId.HILLS -> 0xFF3F9A5A
    else -> 0xFF4A62D0
}.toInt()
