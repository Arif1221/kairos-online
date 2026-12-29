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
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.SceneId
import com.skarif.kairos.ui.components.LocalBackdrop
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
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
internal fun pictureOf(id: SceneId): Bitmap =
    checkNotNull(sceneResources).assets.open("scenes/${id.name.lowercase()}.webp").use(BitmapFactory::decodeStream)

/** Its part to choose it by: without the sky and ground that only a tall page shows. */
private fun tileOf(id: SceneId): Bitmap = pictureOf(id).let { b ->
    val high = b.width * 4 / 3
    Bitmap.createBitmap(b, 0, ((b.height - high) * LIVE.getValue(id).low).toInt(), b.width, high)
}

/** One still picture of a scene, small, to choose it by. */
@Composable
internal fun ScenePicture(id: SceneId, day: Boolean, own: Boolean, modifier: Modifier) {
    val want = Still(id, if (own) ownColour(id) to null else sceneInks(), day, if (id.kind == SceneKind.OWN) OwnGifs.version else 0)
    val picture by produceState(stills[want], want) {
        value = stills[want] ?: painting.withLock {
            stills[want] ?: withContext(Painting) {
                (if (LIVE[id]?.pictured(own) == true) tileOf(id) else Bitmap.createBitmap(162, 216, Bitmap.Config.ARGB_8888).also {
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
fun PictureTile(label: String, id: SceneId?, on: Boolean, modifier: Modifier = Modifier, day: Boolean = false, own: Boolean = false, shape: Float = 0.95f, onClick: () -> Unit) =
    Tile(label, on, modifier, shape, onClick) {
        if (id != null && (id.kind != SceneKind.OWN || OwnGifs.has(id))) ScenePicture(id, day, own, Modifier.fillMaxSize())
        else Box(Modifier.fillMaxSize().background(P.colors.chip), contentAlignment = Alignment.Center) { Icon(if (id == null) Ic.Close else Ic.Plus, null, tint = P.colors.muted) }
    }

@Composable
private fun Tile(label: String, on: Boolean, modifier: Modifier, shape: Float, onClick: () -> Unit, picture: @Composable () -> Unit) {
    val c = P.colors
    Column(
        modifier.clip(Shapes.small).selectable(on, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(shape).clip(Shapes.small).then(if (on) Modifier.border(2.5.dp, c.ink, Shapes.small) else Modifier)) { picture() }
        Text(label, style = if (on) T.smallBold else T.small, color = if (on) c.text else c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** A background to choose by how it looks, made of the song that plays. */
@Composable
internal fun BackgroundTile(mode: BackgroundMode, on: Boolean, modifier: Modifier = Modifier, label: String = mode.label, onClick: () -> Unit) = Tile(label, on, modifier, SHAPE, onClick) {
    val c = P.colors
    val back = LocalBackdrop.current
    val a = back.tints?.a ?: c.accent; val b = back.tints?.b ?: c.chip
    val fill = Modifier.fillMaxSize()
    when (mode) {
        BackgroundMode.BLUR -> Box(fill.background(Brush.radialGradient(listOf(b, a.copy(alpha = 0.55f).compositeOver(c.bg)))))
        BackgroundMode.GRADIENT -> Box(fill.background(Brush.linearGradient(listOf(a, b))))
        BackgroundMode.AURORA -> Box(fill.background(c.bg).background(Brush.radialGradient(0f to a, 0.5f to a.copy(alpha = 0.3f), 1f to Color.Transparent)))
        BackgroundMode.SOLID -> Box(fill.background(c.bg).border(1.dp, c.hairline, Shapes.small))
        BackgroundMode.SCENE -> ScenePicture(SceneId.SILK, !P.nightPage, own = false, fill)
        BackgroundMode.ARTWORK, BackgroundMode.IMAGE -> Box(fill.background(c.chip), contentAlignment = Alignment.Center) { Icon(if (mode == BackgroundMode.IMAGE) Ic.Plus else Ic.Disc, null, tint = c.muted) }
    }
}

/** Zen's places and the moods, a kind at a time, in one row to swipe. [first] stands before them in every kind. */
@Composable
internal fun MoodPicker(selected: String?, first: @Composable (Modifier) -> Unit, onPick: (String) -> Unit) {
    val kinds = com.skarif.kairos.playback.ZEN_KINDS
    var kind by rememberSaveable { mutableStateOf(kinds.firstOrNull { selected in it.second }?.first ?: kinds.first().first) }
    val names = kinds.first { it.first == kind }.second
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PillGroup(kinds.map { it.first }, kind, { it }, { kind = it }, Modifier.horizontalScroll(rememberScrollState()))
        key(kind) {
            LazyRow(Modifier.fillMaxWidth().selectableGroup(), rememberLazyListState(names.indexOf(selected).coerceAtLeast(0)), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { first(Modifier.width(TILE)) }
                items(names) { n -> PictureTile(n, moodScene(n), n == selected, Modifier.width(TILE), own = true, shape = SHAPE) { onPick(n) } }
            }
        }
    }
}

/**
 * Choose a scene by its picture, a kind at a time: tabs, and under them one row to swipe. With [bySong], the first choice (null) leaves it to
 * each song, shown as this song's own scene. [own]: in their own colours, not the cover's. [gif]: the place for one's own. [same], if given, adds the app's own background as the first choice, on when true.
 */
@Composable
fun ScenePicker(kinds: List<SceneKind>, selected: SceneId?, gif: SceneId, modifier: Modifier = Modifier, bySong: SceneId? = null, day: Boolean = false, own: Boolean = false, side: Dp = 0.dp, same: Boolean? = null, onSame: () -> Unit = {}, onPick: (SceneId?) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(selected?.kind ?: kinds.first()) }
    val ids = (if (bySong != null && kind == kinds.first()) listOf(null) else emptyList()) + SceneId.of(kind)
    val tile: @Composable (SceneId?, Modifier) -> Unit = { id, m ->
        PictureTile(id?.label ?: "By song", id ?: bySong, same != true && id == selected, m, day, own, shape = SHAPE) { onPick(id) }
    }
    Column(modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PillGroup(kinds + SceneKind.OWN, kind, { it.label }, { kind = it }, Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = side))
        val app: @Composable () -> Unit = { BackgroundTile(LocalBackdrop.current.mode, on = same == true, Modifier.width(TILE), "Same as app", onSame) }
        if (kind == SceneKind.OWN) Row(Modifier.padding(horizontal = side), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            GifTile(gif, same != true && selected == gif, Modifier.width(TILE), day, SHAPE) { onPick(gif) }
            Text("Any GIF from this phone, up to 40 MB. A copy stays in the app, and goes into backups if it's small.", Modifier.weight(1f), style = T.small, color = P.colors.muted)
        }
        else key(kind) {
            LazyRow(
                Modifier.fillMaxWidth().selectableGroup(), rememberLazyListState(if (same == true) 0 else (ids.indexOf(selected) - 1).coerceAtLeast(0)), // the chosen one in view, and a bit of the one before it
                contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (same != null) item { app() }
                items(ids) { tile(it, Modifier.width(TILE)) }
            }
        }
    }
}

private val TILE = 104.dp
private const val SHAPE = 0.72f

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
    SceneId.SILK -> 0xFF9A2A78
    SceneId.SATIN -> 0xFFC8265E
    SceneId.VELVET -> 0xFF6A2AB8
    SceneId.DRAPE, SceneId.NORTH -> 0xFF1FB58C
    SceneId.SWIRL -> 0xFFC87A2A
    SceneId.SMOKE -> 0xFF3A6AD0
    SceneId.FLOW -> 0xFFC83A9A
    SceneId.LIQUID -> 0xFF2A50E0
    else -> 0xFF4A62D0
}.toInt()
