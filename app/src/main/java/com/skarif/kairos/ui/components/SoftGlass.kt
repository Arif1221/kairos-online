package com.skarif.kairos.ui.components

import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.skarif.kairos.data.AppTemplate
import com.skarif.kairos.data.BackgroundMode
import com.skarif.kairos.data.Settings
import com.skarif.kairos.ui.theme.P
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The cards, the header of a page and the buttons on the player's cover are glass too. What lies behind them is the page's own
 * background (or the cover), never the page itself, so it is blurred once, small, and each pane shows its own part of that one picture.
 */

/** The page's background, blurred, at 1/[SOFT_SCALE] of its size. Null where there is nothing to soften or the phone can't blur. */
val LocalSoftPage = staticCompositionLocalOf<GraphicsLayer?> { null }

private const val SOFT_SCALE = 8f

/** Backgrounds with shapes sharp enough to get in the way of words. The others are soft washes of colour already. */
internal fun wantsSoftPage(s: Settings): Boolean = Build.VERSION.SDK_INT >= 31 && s.look.frostedGlass && s.blurBackground && s.look.template == AppTemplate.KAIROS &&
    s.look.background in setOf(BackgroundMode.SCENE, BackgroundMode.ARTWORK, BackgroundMode.IMAGE, BackgroundMode.BLUR)

/** Records [LocalSoftPage]; shows nothing itself. */
@Composable
fun SoftPage(layer: GraphicsLayer) {
    Box(
        Modifier.fillMaxSize().graphicsLayer().drawWithContent {
            layer.setBlur(26.dp.toPx() / SOFT_SCALE)
            layer.record(IntSize(ceil(size.width / SOFT_SCALE).toInt(), ceil(size.height / SOFT_SCALE).toInt())) {
                scale(1f / SOFT_SCALE, 1f / SOFT_SCALE, pivot = Offset.Zero) { this@drawWithContent.drawContent() }
            }
        }.backdrop(), // also while the player covers the pages: its own cards lie on it
    )
}

/** The part of [page] that lies behind something [at] this place on the screen. */
internal fun DrawScope.drawSoftPage(page: GraphicsLayer, at: Offset) = translate(-at.x, -at.y) { scale(SOFT_SCALE, SOFT_SCALE, pivot = Offset.Zero) { drawLayer(page) } }

/** Where a pane is on the screen, for [drawSoftPage]; read it while drawing. */
@Composable
internal fun Modifier.whereItIs(at: androidx.compose.runtime.MutableState<Offset>): Modifier = onGloballyPositioned { at.value = it.positionInRoot() }

/** Lays the page's blur under a clear pane, if there is one. Put it after the clip and before the pane's own colour. */
@Composable
internal fun Modifier.softBehind(): Modifier {
    val page = LocalSoftPage.current ?: return this
    val at = remember { mutableStateOf(Offset.Zero) }
    return whereItIs(at).drawBehind { drawSoftPage(page, at.value) }
}

/** With the shapes behind it gone, a dark pane needs less of its own colour for the words on it. */
@Composable
internal fun Color.overSoft(): Color = if (LocalSoftPage.current == null) this else copy(alpha = alpha * 0.86f)

/** A song's cover, small and blurred, and how light it is (0..1). */
class SoftCover(val image: ImageBitmap, val luma: Float)

/** [cover] as [SoftCover], made off the main thread; null until then. */
@Composable
internal fun rememberSoftCover(cover: ImageBitmap?): SoftCover? {
    val soft: State<SoftCover?> = produceState<SoftCover?>(null, cover) {
        value = cover?.let { c ->
            withContext(Dispatchers.Default) { blurredTiny(c.asAndroidBitmap(), side = 64, radius = 2).let { SoftCover(saturated(it, 1.25f), lumaOf(it)) } }
        }
    }
    return soft.value
}

/** How dark the glass of a button on a cover is: a pale cover needs more of it under a white icon. */
internal fun coverTint(luma: Float): Float = 0.34f + 0.30f * ((luma - 0.35f) / 0.45f).coerceIn(0f, 1f)

/**
 * A button on the cover, as frosted glass: the cover blurred behind it, a little shade, and light on its edge. [cover] fills [area],
 * whose top left corner is [areaAt] on the screen. Without a picture to blur (a video, a spinning record) it is the plain dark glass it was.
 */
@Composable
internal fun Modifier.coverGlass(cover: SoftCover?, area: Size, areaAt: () -> Offset): Modifier {
    val shape = RoundedCornerShape(percent = 50)
    if (cover == null || area.width <= 0f) return clip(shape).drawBehind { drawRect(Color(0x66000000)) }
    var at by remember { mutableStateOf(Offset.Zero) }
    val tint = Color(0xFF1E181E).copy(alpha = coverTint(cover.luma))
    return onGloballyPositioned { at = it.positionInRoot() - areaAt() }.clip(shape).drawBehind {
        val img = cover.image
        val k = maxOf(area.width / img.width, area.height / img.height)
        val w = img.width * k; val h = img.height * k
        drawImage(
            img, dstOffset = IntOffset(((area.width - w) / 2f - at.x).toInt(), ((area.height - h) / 2f - at.y).toInt()),
            dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.High,
        )
        drawRect(tint)
        drawRect(Brush.linearGradient(0f to Color.White.copy(alpha = 0.20f), 0.45f to Color.Transparent))
    }.border(1.dp, edgeLight(dark = true), shape)
}
