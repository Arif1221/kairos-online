package com.skarif.kairos.ui.components

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.skarif.kairos.ui.theme.P
import android.provider.Settings
import androidx.compose.foundation.layout.Box

/**
 * The phone's music volume, as a thick, softly glowing bar just above the player's dock. It moves the
 * real system volume (the same one the hardware keys change) and follows it when the keys are used.
 * Simple on purpose: a speaker at each end, one fill in the accent colour, a halo that swells while touched.
 */
@Composable
fun VolumeSlider(modifier: Modifier = Modifier, scale: Float = 1f) {
    val c = P.colors
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    fun system() = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max

    var level by remember { mutableFloatStateOf(system()) }
    var dragging by remember { mutableStateOf(false) }

    // The hardware keys (and the system panel) change the same volume: follow them while we are not being dragged.
    DisposableEffect(Unit) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { if (!dragging) level = system() }
        }
        ctx.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        level = system()
        onDispose { ctx.contentResolver.unregisterContentObserver(observer) }
    }

    fun push(v: Float) {
        val f = v.coerceIn(0f, 1f)
        val step = Math.round(f * max)
        // Show the volume that was actually applied, not the finger's position: the system
        // volume moves in whole steps, so the fill would otherwise sit up to half a step off
        // and stay there, because the observer's correction is skipped while dragging.
        level = step.toFloat() / max
        if (step != audio.getStreamVolume(AudioManager.STREAM_MUSIC)) {
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0) }
        }
    }

    // A little thicker than a usual slider, and thicker still under the finger.
    // Slim at rest, thicker under the finger.
    val bar by animateDpAsState((if (dragging) 12.dp else 6.dp) * scale, tween(160), label = "volBar")
    val glowOn by animateDpAsState(if (dragging) 1.dp else 0.dp, tween(200), label = "volGlow")

    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Ic.VolumeLow, null, tint = c.muted, modifier = Modifier.size(20.dp * scale))
        Box(
            Modifier
                .weight(1f)
                // 48 dp touch target, like the seek bar's; the bar itself is drawn thinner.
                .height(48.dp * scale)
                .pointerInput(Unit) { detectTapGestures { o -> push(o.x / size.width) } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> dragging = true; push(o.x / size.width) },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        change.consume()
                        push(change.position.x / size.width)
                    }
                }
                .semantics {
                    contentDescription = "Volume"
                    progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f)
                    setProgress { v -> push(v); true }
                },
        ) {
            Canvas(Modifier.fillMaxWidth().height(48.dp * scale)) {
                val h = bar.toPx()
                val y = (size.height - h) / 2f
                val r = CornerRadius(h / 2f)
                val accent = c.fixed.accent
                // The track.
                drawRoundRect(c.fixed.text.copy(alpha = if (c.fixed.dark) 0.14f else 0.10f), Offset(0f, y), Size(size.width, h), r)
                val w = (size.width * level).coerceIn(h, size.width).let { if (level <= 0.001f) 0f else it }
                if (w > 0f) {
                    // The glow: the same bar, wider and fainter, three times over, so it fades out softly.
                    val boost = 1f + 0.5f * glowOn.value
                    // The glow only while it's held: at rest a lit bar is enough.
                    if (glowOn.value > 0.01f) for ((grow, a0) in listOf(18f to 0.07f, 11f to 0.12f, 5f to 0.20f)) {
                        val a = a0 * glowOn.value
                        val g = grow * density * boost
                        // Keep the glow inside the track: unclamped it washes over the speaker icons.
                        val gx = (-g / 2f).coerceAtLeast(0f)
                        val gw = (w + g - gx).coerceAtMost(size.width - gx)
                        drawRoundRect(
                            accent.copy(alpha = a), Offset(gx, y - g / 2f),
                            Size(gw, h + g), CornerRadius((h + g) / 2f),
                        )
                    }
                    drawRoundRect(accent, Offset(0f, y), Size(w, h), r)
                    // A soft highlight along the top, so the fill reads as a lit tube and not a flat strip.
                    drawRoundRect(
                        Color.White.copy(alpha = 0.28f), Offset(h * 0.4f, y + h * 0.16f),
                        Size((w - h * 0.8f).coerceAtLeast(0f), h * 0.28f), CornerRadius(h * 0.14f),
                    )
                    // The thumb: a white disc on a soft shadow, a little bigger while held.
                    val kr = (7f + 2f * glowOn.value) * density * scale
                    val kx = w.coerceIn(kr, size.width - kr)
                    val ky = y + h / 2f
                    drawCircle(Color.Black.copy(alpha = 0.10f), kr + 2f * density, Offset(kx, ky + 1f * density))
                    drawCircle(Color.White, kr, Offset(kx, ky))
                }
            }
        }
        Icon(Ic.VolumeHigh, null, tint = c.muted, modifier = Modifier.size(20.dp * scale))
    }
}
