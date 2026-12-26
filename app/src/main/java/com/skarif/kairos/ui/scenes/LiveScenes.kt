package com.skarif.kairos.ui.scenes

import com.skarif.kairos.R
import com.skarif.kairos.data.SceneId

/**
 * A picture the graphics chip works out, from Kairos Music for desktop. Its code is assets/scenes/<name>.glsl, after head.glsl.
 *
 * [colours]: light, richness and turn round the cover's hue, for each of its seven colours in the dark theme.
 * [sheets]: what doesn't move is painted once, on up to two sheets; [rolls]: the second one passes by, so all of it is needed.
 * [bits]: how many small things fly in it. [place]: it has colours of its own.
 *
 * The scenes are as wide as a computer's screen. On a narrow one [at] is the middle of what is seen (0 is the middle of the scene, 0.89 its edge) and
 * [wide] how much is seen at least: for it there is more sky and ground than on the desktop, all sky with [low] at 1.
 */
internal class LiveScene(
    val colours: List<Triple<Float, Float, Float>>, val sheets: Int = 0, val bits: Int = 0, val at: Float = 0f, val wide: Float = 0f, val low: Float = 0.5f,
    val place: Boolean = false, val rolls: Boolean = false, /** Photos the code reads as P: by night, by day. */ val photo: Pair<Int, Int>? = null,
) {
    /** It is slow to paint the first time, so a picture of it is in the app: to choose it by, and until it is there. [own]: in its own colours, not a cover's. */
    fun pictured(own: Boolean) = place || own && sheets > 0
}

private fun ink(vararg v: Int) = v.toList().chunked(3).map { (l, s, turn) -> Triple(l.toFloat(), s.toFloat(), turn.toFloat()) }
private val PLAIN = ink(8, 50, 0, 20, 50, 0, 36, 55, 0, 54, 60, 0, 70, 60, 0, 90, 40, 0, 44, 60, -50)

internal val LIVE: Map<SceneId, LiveScene> = mapOf(
    SceneId.SILK to LiveScene(ink(7, 55, -26, 17, 60, -16, 32, 64, 0, 48, 68, 16, 62, 66, 30, 90, 40, 16, 40, 66, -50)),
    SceneId.AURORA to LiveScene(ink(4, 60, -20, 11, 60, -10, 24, 56, 6, 58, 78, 46, 50, 76, -60, 92, 40, 10, 8, 46, -10), sheets = 2, at = 0.45f, wide = 0.7f, low = 0.8f),
    SceneId.OCEAN to LiveScene(ink(4, 62, -16, 12, 60, -8, 26, 56, 4, 46, 58, 20, 68, 60, 30, 94, 50, 24, 7, 66, -20), sheets = 1, at = 0.3f, wide = 0.6f),
    SceneId.NEBULA to LiveScene(ink(3, 60, -16, 13, 66, -40, 34, 72, -20, 54, 78, 16, 66, 80, 56, 95, 40, 10, 40, 74, -76)),
    SceneId.GLASS to LiveScene(ink(5, 56, -20, 12, 56, -10, 22, 56, 4, 40, 64, 20, 60, 74, 34, 92, 40, 20, 54, 74, -60), sheets = 1),
    SceneId.SNOW to LiveScene(ink(5, 52, -14, 13, 50, -6, 34, 44, 4, 7, 40, -10, 52, 34, 0, 95, 30, 6, 22, 44, -4), sheets = 1, bits = 3808, at = -0.25f, wide = 0.8f, low = 0.8f),
    SceneId.GRAMOPHONE to LiveScene(PLAIN, sheets = 2, bits = 35, at = 0.13f, wide = 0.7f, place = true, rolls = true),
    SceneId.GROVE to LiveScene(PLAIN, sheets = 1, bits = 26, at = 0.08f, wide = 0.6f, place = true),
    SceneId.FARM to LiveScene(PLAIN, sheets = 1, bits = 15, at = 0.15f, wide = 0.8f, place = true),
    SceneId.ABOVE to LiveScene(PLAIN, sheets = 1, at = -0.04f, wide = 0.62f, low = 0f, place = true),
    SceneId.CLIFF to LiveScene(PLAIN, sheets = 2, bits = 5, wide = 0.7f, place = true, rolls = true),
    SceneId.RIBBON to LiveScene(ink(8, 50, 0, 20, 50, 0, 36, 55, 0, 58, 74, 0, 74, 72, 30, 90, 40, 0, 56, 66, -60), sheets = 1, bits = 16, at = -0.05f, wide = 0.7f, place = true),
    SceneId.CAFE to LiveScene(ink(8, 50, 0, 20, 50, 0, 40, 80, 0, 58, 90, 0, 72, 90, 30, 92, 50, 0, 56, 86, -70), sheets = 1, at = -0.12f, wide = 0.8f, place = true),
    SceneId.DANDELION to LiveScene(PLAIN, sheets = 2, bits = 16, at = 0.25f, wide = 0.7f, low = 1f, place = true),
    SceneId.STUDY to LiveScene(PLAIN, sheets = 2, bits = 90, wide = 0.65f, place = true),
    SceneId.CAMP to LiveScene(PLAIN, sheets = 2, bits = 330, wide = 0.7f, place = true),
    SceneId.THUNDER to LiveScene(PLAIN, sheets = 2, bits = 200, at = -0.2f, wide = 0.7f, place = true),
    // The user's flower hill. The colours are only for a phone whose chip can't draw it: a wash from sky to grass.
    SceneId.MEADOW to LiveScene(ink(34, 60, 0, 48, 55, 0, 60, 50, 40, 16, 40, 0, 60, 50, 40, 90, 20, 0, 40, 50, 0), photo = R.drawable.scene_meadow to R.drawable.scene_meadow_day),
    // These never move.
    SceneId.FIELD to LiveScene(PLAIN, wide = 0.7f, place = true),
    SceneId.PRISM to LiveScene(PLAIN, at = 0.15f, wide = 0.7f, place = true),
    SceneId.SUNUP to LiveScene(PLAIN, wide = 0.7f, place = true),
    SceneId.SATIN to LiveScene(ink(5, 58, -20, 15, 60, -12, 32, 62, 0, 50, 66, 10, 66, 66, 22, 93, 44, 14, 40, 60, -36)),
    SceneId.WAVES to LiveScene(ink(5, 60, -24, 14, 64, -16, 30, 68, -4, 48, 72, 10, 64, 78, 26, 94, 50, 20, 38, 70, -54)),
    SceneId.BLOOM to LiveScene(ink(4, 56, -20, 12, 58, -14, 30, 62, -4, 50, 68, 8, 68, 72, 20, 95, 46, 16, 44, 66, -46)),
    SceneId.MARBLE to LiveScene(ink(4, 48, -16, 10, 50, -12, 22, 52, -2, 38, 56, 8, 62, 70, 24, 90, 62, 26, 28, 56, -50)),
    SceneId.SMOKE to LiveScene(ink(3, 56, -20, 9, 58, -14, 26, 62, -4, 48, 72, 10, 66, 78, 30, 95, 44, 18, 44, 74, -58)),
    SceneId.REEDED to LiveScene(ink(4, 60, -20, 14, 62, -12, 32, 68, 0, 52, 76, 14, 66, 84, 34, 96, 50, 24, 44, 74, -62)),
    SceneId.DUNES to LiveScene(ink(6, 50, -22, 16, 54, -14, 36, 58, -4, 54, 62, 6, 70, 64, 14, 92, 50, 18, 24, 50, -44)),
    SceneId.AURA to LiveScene(ink(4, 60, -24, 13, 66, -14, 34, 74, 0, 54, 82, 16, 66, 86, 42, 95, 50, 24, 46, 76, -66)),
)
