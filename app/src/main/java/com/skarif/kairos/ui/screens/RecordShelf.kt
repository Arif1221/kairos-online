package com.skarif.kairos.ui.screens

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import com.skarif.kairos.ui.components.PlainIcon
import com.skarif.kairos.ui.components.PickHeading
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.SeekMotion
import com.skarif.kairos.data.db.SongEntity
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.ShelfPlaces
import com.skarif.kairos.ui.ShelfTab
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.PillGroup
import com.skarif.kairos.ui.components.detectSidewaysFirst
import com.skarif.kairos.ui.components.rememberHot
import com.skarif.kairos.ui.components.rememberSceneClock
import com.skarif.kairos.ui.besideTab
import com.skarif.kairos.ui.countLabel
import com.skarif.kairos.ui.player.LocalPlayer
import com.skarif.kairos.ui.shelfTabs
import com.skarif.kairos.ui.shownTab
import com.skarif.kairos.ui.theme.OnTop
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One record of the shelf. Neighbours with the same [label] share a mark on the ruler; the mark of the one in front
 * says [lead] before it ("Goes with" an artist of yours). [fact]: what else there is to say, over the title.
 */
class ShelfRecord(val song: SongEntity, val label: String, val fact: String, val lead: String = "") {
    /** The words under the dot while this record is in front. */
    val reason: String get() = if (lead.isEmpty()) label else "$lead $label"
}

/** Where each record stands on the ruler: a whole step per label, its songs spread evenly over it. */
internal fun rulerSpots(labels: List<String>): Pair<List<String>, FloatArray> {
    val names = ArrayList<String>()
    val spots = FloatArray(labels.size)
    var i = 0
    while (i < labels.size) {
        var end = i
        while (end < labels.size && labels[end] == labels[i]) end++
        for (k in i until end) spots[k] = names.size + (k - i) / (end - i).toFloat()
        names += labels[i]
        i = end
    }
    return names to spots
}

private fun dayLabel(at: Long): String {
    val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (LocalDate.now().toEpochDay() - day.toEpochDay()) {
        0L -> "Today"
        1L -> "Yesterday"
        in 2L..6L -> day.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH))
        else -> day.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
    }
}

/**
 * The top of Home: songs picked for you as a row of records to sweep through, with the reason for each. Explore has
 * artists you have never played; [explore], songs from the page's other shelves (title and songs), fills it until some
 * are found (someone new, or no online source), and leads while there are no picks.
 */
@Composable
internal fun RecordShelf(vm: MainViewModel, explore: List<Pair<String, List<SongEntity>>>, modifier: Modifier = Modifier, onSong: (song: SongEntity, picked: Boolean) -> Unit) {
    val picks by vm.songPicks.picks.collectAsStateWithLifecycle()
    val busy by vm.songPicks.busy.collectAsStateWithLifecycle()
    val found by vm.newArtists.picks.collectAsStateWithLifecycle()
    val finding by vm.newArtists.busy.collectAsStateWithLifecycle()
    val played by vm.lastPlayed.collectAsStateWithLifecycle()
    val blocked by vm.blocked.collectAsStateWithLifecycle()
    val online by vm.onlineUi.networkUp.collectAsStateWithLifecycle()
    // On coming back to the app too: they are made again after six hours, and once there is a connection.
    LaunchedEffect(online) { vm.refreshPicks() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.refreshPicks() }

    var want by rememberSaveable { mutableStateOf(ShelfTab.PICKED) }
    // Going to another list and back returns to the record you left.
    val kept = rememberSaveable { LongArray(ShelfTab.entries.size * 2) }
    val places = remember(kept) { ShelfPlaces(kept) }
    val feed = remember(explore, blocked) {
        explore.flatMap { (title, songs) -> songs.filter { it.id !in blocked }.take(12).map { ShelfRecord(it, title, "") } }.distinctBy { it.song.id }
    }
    val mine = remember(picks.songs, blocked) { picks.songs.filter { it.song.id !in blocked }.map { ShelfRecord(it.song, it.by, "", lead = "Goes with") } }
    val new = remember(found.songs, blocked) { found.songs.filter { it.song.id !in blocked }.map { ShelfRecord(it.song, it.by, "New artist", lead = "Goes with") } }
    val last = remember(played) { played.map { p -> ShelfRecord(p.song, dayLabel(p.at), countLabel(p.plays, "play")) } }
    val canFind = vm.onlineName != null
    val tabs = shelfTabs(picked = mine.isNotEmpty(), finding = busy, last = last.isNotEmpty(), explore = feed.isNotEmpty() || canFind && mine.isNotEmpty())
    val on = shownTab(want, tabs)
    // Found when Explore is opened, not before: most visits to Home don't need the lookups.
    LaunchedEffect(on, online) { if (on == ShelfTab.EXPLORE) vm.refreshNewArtists() }
    val exploring = canFind && (new.isNotEmpty() || finding && mine.isNotEmpty())
    val list = when (on) { ShelfTab.PICKED -> mine; ShelfTab.LAST -> last; ShelfTab.EXPLORE -> if (exploring) new else feed }
    val madeAt = when { on == ShelfTab.PICKED -> picks.at; on == ShelfTab.EXPLORE && exploring -> found.at; else -> 0L }
    val waiting = if (on == ShelfTab.EXPLORE) finding else busy

    Column(modifier.padding(horizontal = 18.dp)) {
        PickHeading(tabs.map { it.title }, tabs.indexOf(on), { want = tabs[it] }, beside = tabs.indexOf(besideTab(on, tabs)))
        OnTop {
            val ink = P.colors
            Column(Modifier.fillMaxWidth().clearGlass(28.dp).padding(top = 12.dp)) {
                if (list.isEmpty()) {
                    Column(Modifier.fillMaxWidth().height(300.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                        Text(if (!waiting) "No songs yet" else if (on == ShelfTab.EXPLORE) "Finding artists new to you" else "Finding songs for you", style = T.title, color = ink.text)
                        if (!waiting) {
                            Text("Play a few songs and what goes with them stands here.", Modifier.padding(horizontal = 40.dp), style = T.small, color = ink.muted, textAlign = TextAlign.Center)
                            Pill("Try again", { if (on == ShelfTab.EXPLORE) vm.refreshNewArtists(force = true) else vm.refreshPicks(force = true) })
                        }
                    }
                } else androidx.compose.runtime.key(on, madeAt) {
                    Records(
                        vm, list, if (on == ShelfTab.LAST) "Recently played" else on.title, radio = on == ShelfTab.PICKED,
                        place = places.of(on, madeAt), onPlace = { places.keep(on, madeAt, it) },
                        onLook = { if (on == ShelfTab.PICKED) vm.songPicks.looked(it) else if (on == ShelfTab.EXPLORE && exploring) vm.newArtists.looked(it) },
                    ) { onSong(it, on == ShelfTab.PICKED || on == ShelfTab.EXPLORE && exploring) }
                }
            }
        }
    }
}

@Composable
private fun Records(vm: MainViewModel, list: List<ShelfRecord>, from: String, radio: Boolean, place: Int, onPlace: (Int) -> Unit, onLook: (SongEntity) -> Unit, onSong: (SongEntity) -> Unit) {
    val c = P.colors
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val still = settings.seekMotion == SeekMotion.STILL
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val nowId by vm.nowSongId.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val items by rememberUpdatedState(list)

    // Which record is in front, as a place between them; read only where it is drawn.
    val pos = remember { Animatable(place.coerceIn(0, list.size - 1).toFloat()) }
    val index by remember { derivedStateOf { pos.value.roundToInt().coerceIn(0, (items.size - 1).coerceAtLeast(0)) } }
    var dragging by remember { mutableStateOf(false) }
    val out = remember { Animatable(0f) }
    fun go(to: Int, speed: Float = 0f) {
        val end = to.coerceIn(0, items.size - 1)
        onPlace(end)
        scope.launch { if (still) pos.snapTo(end.toFloat()) else pos.animateTo(end.toFloat(), spring(0.9f, 90f, 0.002f), speed) }
    }
    // The list changed (a song you play goes to the front of "Played last"): the record in front stays there.
    var front by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(list) {
        val i = list.indexOfFirst { it.song.id == front }
        if (i >= 0 && i != pos.targetValue.roundToInt()) { onPlace(i); pos.snapTo(i.toFloat()) }
        else if (pos.targetValue > list.size - 1) go(list.size - 1)
    }
    // The record comes out of its sleeve when the row stands still, and goes back before it moves.
    val moving by remember { derivedStateOf { dragging || abs(pos.targetValue - pos.value) > 0.03f } }
    LaunchedEffect(moving) {
        if (still) out.snapTo(1f) else if (moving) out.animateTo(0f, tween(120, easing = FastOutLinearInEasing)) else out.animateTo(1f, tween(440, easing = EaseOutCubic))
    }

    val item = list[index.coerceAtMost(list.size - 1)]
    val song = item.song
    LaunchedEffect(index) { front = items.getOrNull(index)?.song?.id }
    val spins = isPlaying && nowId == song.id
    val ctrl = LocalPlayer.current
    val covered by remember { derivedStateOf { ctrl.progress.value > 0.001f } }
    // Two seconds in front count as a look, unless the player is over it.
    LaunchedEffect(song.id) { delay(2_000); if (!covered) onLook(song) }
    // Only the record that plays turns, at about 30 frames a second, not on a hot phone and not under the player (it would keep the glass over it busy).
    val clock = rememberSceneClock(spins && !covered && !still && !rememberHot(), 1f, pauseOnScroll = true, halfRate = true)

    fun play(i: Int) {
        // Picked for you: playing a pick starts that song's radio, not the rest of the shelf.
        if (nowId == items[i].song.id) vm.toggle()
        else if (radio) vm.startRadio(items[i].song)
        else vm.play(items.drop(i).map { it.song }, 0, from)
    }

    val density = LocalDensity.current
    val step = with(density) { 84.dp.toPx() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = constraints.maxWidth.toFloat()
        val cover = minOf(w * 0.4f, with(density) { 190.dp.toPx() })
        val stageH = cover * 1.24f
        val art = remember { mutableStateMapOf<Long, Bitmap>() }
        LaunchedEffect(list, index) {
            val near = list.subList((index - 5).coerceAtLeast(0), (index + 9).coerceAtMost(list.size)).map { it.song }.sortedBy { s -> abs(list.indexOfFirst { it.song.id == s.id } - index) }
            art.keys.retainAll(near.mapTo(HashSet()) { it.id })
            for (s in near) if (s.id !in art) (vm.cachedArt(s, 360) ?: vm.art(s, 360))?.let { art[s.id] = it }
        }
        val stage = remember { Stage() }
        val textInk = c.text
        val muted = c.muted
        val accent = c.accent
        val measurer = rememberTextMeasurer()
        val mono = T.small.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        val (names, spots) = remember(list) { rulerSpots(list.map { it.label }) }
        val gap = with(density) { 132.dp.toPx() }
        val marks: List<TextLayoutResult> = remember(names, mono, gap) {
            names.map { measurer.measure(it, mono, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = (gap * 0.9f).toInt())) }
        }
        val reason = remember(item.reason, mono, gap) { measurer.measure(item.reason, mono, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = (gap * 1.7f).toInt())) }

        Column(
            Modifier.pointerInput(Unit) {
                detectSidewaysFirst(
                    onStart = { dragging = true; scope.launch { pos.stop() } },
                    onDrag = { dx -> scope.launch { pos.snapTo((pos.value - dx / step).coerceIn(-0.4f, items.size - 0.6f)) } },
                    onEnd = { v -> dragging = false; go((pos.value - v * 0.16f / step).roundToInt(), -v / step) },
                    onCancel = { dragging = false; go(pos.value.roundToInt()) },
                )
            },
        ) {
            Canvas(
                Modifier.fillMaxWidth().height(with(density) { stageH.toDp() })
                    .graphicsLayer { clip = true }
                    .semantics {
                        contentDescription = "Records. ${song.title} by ${song.artist} in front"
                        onClick(if (spins) "Pause" else "Play") { play(index); true }
                        onLongClick("More options") { onSong(song); true }
                        customActions = listOf(
                            CustomAccessibilityAction("Next record") { go(pos.targetValue.roundToInt() + 1); true },
                            CustomAccessibilityAction("Previous record") { go(pos.targetValue.roundToInt() - 1); true },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = { at -> stage.hit(at, pos.value, items.size)?.let { onSong(items[it].song) } },
                            onTap = { at -> stage.hit(at, pos.value, items.size)?.let { if (it == index) play(it) else go(it) } },
                        )
                    },
            ) {
                stage.size(size.width, size.height, cover)
                with(stage) { draw(items, pos.value, out.value, clock.value * 330f) { art[it] } }
            }
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val time = song.durationMs.takeIf { it > 0 }?.let { "%d:%02d".format(it / 60_000, it / 1000 % 60) }
                Text(
                    listOfNotNull("%02d / %02d".format(index + 1, list.size), time, item.fact.ifEmpty { null }).joinToString("  "),
                    style = mono, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(song.title, style = T.h1.copy(fontSize = 26.sp, lineHeight = 32.sp), color = textInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, style = T.body, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val liked = song.id in favorites
            PlainIcon(if (liked) Ic.HeartFilled else Ic.Heart, if (liked) "Unlike" else "Like", { vm.toggleFavorite(song.id) }, tint = if (liked) accent else textInk)
            }
            // The ruler: a slice of a huge circle that turns under the dot, a mark for each song of yours (or each day).
            Canvas(Modifier.fillMaxWidth().height(54.dp).graphicsLayer { clip = true }.semantics { contentDescription = item.reason }) {
                val p = pos.value.coerceIn(0f, (spots.size - 1).toFloat())
                val i = p.toInt()
                val next = if (i + 1 < spots.size) spots[i + 1] else spots[i]
                val at = spots[i] + (next - spots[i]) * (p - i)
                val here = spots[p.roundToInt()].toInt()
                val r = 1300.dp.toPx()
                val top = 15.dp.toPx()
                val mid = size.width / 2
                drawCircle(accent, 2.5.dp.toPx(), Offset(mid, top - 8.dp.toPx()))
                val frontX = (here - at) * gap
                val first = ((at - mid / gap) * 6).toInt() - 1
                val end = ((at + mid / gap) * 6).toInt() + 1
                for (k in first..end) {
                    val x = (k / 6f - at) * gap
                    val name = k.takeIf { it >= 0 && it % 6 == 0 }?.let { marks.getOrNull(it / 6) }
                    val away = abs(x) / mid
                    val fade = (1f - away * away).coerceIn(0f, 1f)
                    translate(mid + x, top + x * x / (2 * r)) {
                        rotate(Math.toDegrees((x / r).toDouble()).toFloat(), Offset.Zero) {
                            drawLine(muted.copy(alpha = muted.alpha * fade * (if (name != null) 1f else 0.5f)), Offset.Zero, Offset(0f, (if (name != null) 12 else 6).dp.toPx()), 1.dp.toPx())
                            // The one in front has its reason, kept inside the card; a neighbour's name waits until it is clear of it.
                            if (name != null && k / 6 == here) drawText(reason, textInk, Offset((-reason.size.width / 2f).coerceAtLeast(8.dp.toPx() - mid - x), 17.dp.toPx()), fade)
                            else if (name != null && abs(x - frontX) > (reason.size.width + name.size.width) / 2f + 8.dp.toPx()) drawText(name, muted, Offset(-name.size.width / 2f, 17.dp.toPx()), fade)
                        }
                    }
                }
            }
        }
    }
}

/** The records in space. Drawn in one go on one canvas: twelve sleeves as layers of their own cost far more. */
private class Stage {
    private val matrix = Matrix()
    private val inverse = Matrix()
    private val values = FloatArray(9)
    private val rect = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val flat = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG)
    private var w = 0f
    private var h = 0f
    private var c = 0f
    private var disc: Bitmap? = null
    private var label: Pair<Bitmap, BitmapShader>? = null

    // Where a record stands (see stand): its corner, and the ways its width, its height and its back point.
    private val o = FloatArray(3)
    private val u = FloatArray(3)
    private val v = FloatArray(3)
    private val n = FloatArray(3)

    fun size(w: Float, h: Float, c: Float) {
        if (this.w == w && this.h == h && this.c == c) return
        this.w = w; this.h = h; this.c = c
        disc = vinyl((c * 0.95f).roundToInt().coerceAtLeast(1))
        edge.shader = LinearGradient(0f, 0f, c * THICK, 0f, 0xFFCCD4D8.toInt(), 0xFF6D7377.toInt(), Shader.TileMode.CLAMP)
    }

    /** The place of a record [d] steps from the one in front, older ones to the right (the numbers of Kairos for Windows). */
    private fun stand(d: Float) {
        val r = abs(d).coerceAtMost(1f)
        val k = r * r * (3 - 2 * r)
        val far = (abs(d) - 1).coerceAtLeast(0f)
        val x: Float; val y: Float; val z: Float; val turn: Float; val tilt: Float
        if (d > 0) { x = 0.98f * k + 0.40f * far; y = 0.09f * k + 0.035f * far; z = 0.17f - 0.34f * k - 0.27f * far; turn = -10 - 46 * k; tilt = -2 + 6 * k }
        else { x = -0.86f * k - 0.46f * far; y = 0.01f * (k - far); z = 0.17f - 0.22f * k - 0.04f * far; turn = -10 - 42 * k - 3 * far; tilt = -2 - 2 * k }
        turned(1f, 0f, 0f, turn, tilt, u)
        turned(0f, 1f, 0f, turn, tilt, v)
        turned(0f, 0f, 1f, turn, tilt, n)
        o[0] = x * c - (u[0] + v[0]) * c / 2
        o[1] = y * c - (u[1] + v[1]) * c / 2
        o[2] = z * c - (u[2] + v[2]) * c / 2
    }

    /** Turned about the upright axis, leaned 4 degrees, then tilted in its own plane. */
    private fun turned(x: Float, y: Float, z: Float, turn: Float, tilt: Float, to: FloatArray) {
        val a = turn * PI.toFloat() / 180
        val x1 = x * cos(a) + z * sin(a)
        val z1 = -x * sin(a) + z * cos(a)
        val y2 = y * LEAN_COS - z1 * LEAN_SIN
        val z2 = y * LEAN_SIN + z1 * LEAN_COS
        val b = tilt * PI.toFloat() / 180
        to[0] = x1 * cos(b) - y2 * sin(b)
        to[1] = x1 * sin(b) + y2 * cos(b)
        to[2] = z2
    }

    /** The flat sheet that starts at ([x], [y], [z]) on the record that [stand]s, as seen from the front. */
    private fun sheet(p: Float, x: Float, y: Float, z: Float, across: FloatArray = u, sign: Float = 1f) {
        // Nothing is newer than the first, so there the row makes room for the older ones.
        val room = 0.07f * ((p / 2).coerceIn(0f, 1f) - 1) * w
        val cx = 0.37f * w + room
        val ex = 0.52f * w + room
        val ey = 0.4f * h
        val d = c * 4.3f
        val px = o[0] + u[0] * x + v[0] * y + n[0] * z + cx - ex
        val py = o[1] + u[1] * x + v[1] * y + n[1] * z + h / 2 - ey
        val pz = o[2] + u[2] * x + v[2] * y + n[2] * z
        val a0 = across[0] * sign; val a1 = across[1] * sign; val a2 = -across[2] * sign / d
        val b2 = -v[2] / d
        val w0 = 1 - pz / d
        values[0] = a0 + ex * a2; values[1] = v[0] + ex * b2; values[2] = px + ex * w0
        values[3] = a1 + ey * a2; values[4] = v[1] + ey * b2; values[5] = py + ey * w0
        values[6] = a2; values[7] = b2; values[8] = w0
        matrix.setValues(values)
    }

    /** The record under a finger, the ones in front first. */
    fun hit(at: Offset, p: Float, count: Int): Int? {
        if (c <= 0f) return null
        return (0 until count).filter { it - p > -4 && it - p < 8 }.sortedBy { abs(it - p) }.firstOrNull { i ->
            stand(i - p)
            sheet(p, 0f, 0f, 0f)
            val q = floatArrayOf(at.x, at.y)
            matrix.invert(inverse) && run { inverse.mapPoints(q); q[0] in 0f..c && q[1] in 0f..c }
        }
    }

    fun DrawScope.draw(list: List<ShelfRecord>, p: Float, out: Float, turn: Float, art: (Long) -> Bitmap?) {
        val canvas = drawContext.canvas.nativeCanvas
        val front = p.roundToInt().coerceIn(0, list.size - 1)
        // From the outside in, so the one in front covers its neighbours on both sides.
        val order = (0 until list.size).filter { it - p > -5 && it - p < 9 }.sortedByDescending { abs(it - p) }
        for (i in order) {
            val d = i - p
            val alpha = (minOf(5 + d, 9 - d).coerceIn(0f, 1f) * 255).toInt()
            if (alpha == 0) continue
            stand(d)
            val cover = art(list[i].song.id)
            if (i == front && out > 0f) {
                sheet(p, c * (0.025f + 0.494f * out), c * 0.025f, -0.014f * c)
                canvas.save(); canvas.concat(matrix)
                drawDisc(canvas, cover, turn)
                canvas.restore()
            }
            // The side of the sleeve, towards its back.
            sheet(p, c, 0f, 0f, n, -1f)
            canvas.save(); canvas.concat(matrix)
            edge.alpha = alpha
            canvas.drawRect(0f, 0f, c * THICK, c, edge)
            canvas.restore()

            sheet(p, 0f, 0f, 0f)
            canvas.save(); canvas.concat(matrix)
            rect.set(0f, 0f, c, c)
            if (cover != null) { paint.alpha = alpha; canvas.drawBitmap(cover, null, rect, paint) }
            else { flat.color = 0xFF33363D.toInt(); flat.alpha = alpha; canvas.drawRect(rect, flat) }
            paint.alpha = alpha
            canvas.drawBitmap(light, null, rect, paint)
            // The ones behind stand in less light.
            flat.color = Color.Black.copy(alpha = 0.26f * abs(d).coerceAtMost(3f) / 3 * alpha / 255).toArgb()
            canvas.drawRect(rect, flat)
            canvas.restore()
        }
    }

    private fun drawDisc(canvas: android.graphics.Canvas, cover: Bitmap?, turn: Float) {
        val d = c * 0.95f
        paint.alpha = 255
        rect.set(0f, 0f, d, d)
        disc?.let { canvas.drawBitmap(it, null, rect, paint) }
        if (cover == null) return
        val shader = label?.takeIf { it.first === cover }?.second
            ?: BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { label = cover to it }
        val r = d * 0.2f
        inverse.setScale(2 * r / cover.width, 2 * r / cover.height)
        inverse.postTranslate(d / 2 - r, d / 2 - r)
        shader.setLocalMatrix(inverse)
        paint.shader = shader
        canvas.save()
        canvas.rotate(turn % 360f, d / 2, d / 2)
        canvas.drawCircle(d / 2, d / 2, r, paint)
        canvas.restore()
        paint.shader = null
        flat.color = 0xFF0C0C0E.toInt()
        canvas.drawCircle(d / 2, d / 2, d * 0.012f, flat)
    }

    private companion object {
        const val THICK = 0.03f
        val LEAN_COS = cos(4 * PI.toFloat() / 180)
        val LEAN_SIN = sin(4 * PI.toFloat() / 180)

        /** Black vinyl with fine grooves and two soft reflections, which stay still while the label turns. */
        fun vinyl(px: Int): Bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b ->
            val canvas = android.graphics.Canvas(b)
            val m = px / 2f
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E0E11.toInt() }
            canvas.drawCircle(m, m, m, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1f
            var r = m * 0.44f
            var k = 0
            while (r < m - 2) { p.color = Color.White.copy(alpha = if (k++ % 9 == 0) 0.10f else 0.04f).toArgb(); canvas.drawCircle(m, m, r, p); r += 4f }
            p.style = Paint.Style.FILL
            val none = 0x00FFFFFF
            p.shader = android.graphics.SweepGradient(m, m, intArrayOf(none, 0x38FFFFFF, none, none, 0x2CFFFFFF, none, none), floatArrayOf(0f, 0.1f, 0.2f, 0.5f, 0.6f, 0.7f, 1f))
            canvas.drawCircle(m, m, m, p)
        }

        /** The light on a sleeve: the fold at the spine, a soft shine from the corner, a thin bright rim. */
        val light: Bitmap by lazy {
            val size = 256
            Bitmap.createBitmap(IntArray(size * size) { i ->
                val x = (i % size) / size.toFloat()
                val y = (i / size) / size.toFloat()
                val foldLight = if (x < 0.016f) 0.28f * (1 - x / 0.016f) else 0f
                val foldDark = if (x < 0.016f) 0.2f * x / 0.016f else 0.2f * (1 - (x - 0.016f) / 0.024f).coerceAtLeast(0f)
                val shine = 0.2f * (1 - (x * 0.82f + y * 0.57f) / 1.39f / 0.32f).coerceAtLeast(0f)
                val rim = if (x < 0.005f || y < 0.005f || x > 0.995f || y > 0.995f) 0.16f else 0f
                val white = (foldLight + shine + rim).coerceAtMost(0.5f)
                val a = white + foldDark * (1 - white)
                val g = if (a > 0) (white / a * 255).toInt() else 0
                (a * 255).toInt() shl 24 or (g shl 16) or (g shl 8) or g
            }, size, size, Bitmap.Config.ARGB_8888)
        }
    }
}
