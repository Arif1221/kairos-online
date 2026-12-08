package com.skarif.kairos.data

import java.util.Locale
/** A curve the listener saved: ten gains in dB, 31 Hz to 16 kHz. */
data class EqPreset(val name: String, val gains: List<Float>)

const val EQ_BANDS = 10
const val EQ_GAIN_LIMIT = 12f
const val EQ_MAX_CUSTOM = 12
/** Extra level on top of the automatic headroom. Boosting past 0 can clip, so the top is kept low. */
const val EQ_PREAMP_MIN = -12f
const val EQ_PREAMP_MAX = 6f

/** The reverbs, at the same numbers as Android's PresetReverb presets, so the saved number is sent as it is. */
val REVERBS = listOf("Off", "Small room", "Medium room", "Large room", "Medium hall", "Large hall", "Plate")

/** The presets that come with the app, in the order they are shown. */
val BUILTIN_EQ_PRESETS: Map<String, List<Float>> = linkedMapOf(
    "Flat" to List(EQ_BANDS) { 0f },
    "Bass" to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Treble" to listOf(0f, 0f, 0f, 0f, 0f, 1f, 2f, 4f, 5f, 6f),
    "Vocal" to listOf(-2f, -1f, 0f, 2f, 4f, 4f, 3f, 1f, 0f, -1f),
    "Acoustic" to listOf(3f, 3f, 2f, 1f, 1f, 1f, 2f, 3f, 3f, 2f),
    "Rock" to listOf(5f, 4f, 2f, -1f, -2f, 0f, 2f, 4f, 5f, 5f),
    "Electronic" to listOf(5f, 4f, 1f, 0f, -2f, 2f, 1f, 2f, 4f, 5f),
    "Hip-hop" to listOf(5f, 4f, 1f, 3f, -1f, -1f, 1f, -1f, 2f, 3f),
    "Classical" to listOf(4f, 3f, 3f, 2f, -1f, -1f, 0f, 2f, 3f, 4f),
    "Pop" to listOf(-1f, 2f, 4f, 4f, 2f, -1f, -2f, -2f, -1f, -1f),
)

/** A name that is safe to store: no separators, single spaces, at most 24 characters. */
fun cleanEqPresetName(raw: String): String =
    raw.replace(Regex("[|;\\r\\n]"), " ").trim().replace(Regex("\\s+"), " ").take(24).trim()

/** Why [raw] can't be saved as a preset name, or null if it can. */
fun eqPresetNameError(existing: List<EqPreset>, raw: String): String? {
    val name = cleanEqPresetName(raw)
    return when {
        name.isEmpty() -> "Give it a name."
        BUILTIN_EQ_PRESETS.keys.any { it.equals(name, ignoreCase = true) } -> "That name belongs to a built-in preset."
        existing.size >= EQ_MAX_CUSTOM && existing.none { it.name.equals(name, ignoreCase = true) } ->
            "You can keep up to $EQ_MAX_CUSTOM presets. Delete one first."
        else -> null
    }
}

/** [existing] with this curve added, or replacing the saved one that has the same name. Check [eqPresetNameError] first. */
fun withEqPreset(existing: List<EqPreset>, raw: String, gains: List<Float>): List<EqPreset> {
    val preset = EqPreset(cleanEqPresetName(raw), gains.take(EQ_BANDS).map { it.coerceIn(-EQ_GAIN_LIMIT, EQ_GAIN_LIMIT) })
    val at = existing.indexOfFirst { it.name.equals(preset.name, ignoreCase = true) }
    return if (at >= 0) existing.toMutableList().also { it[at] = preset } else existing + preset
}

fun encodeEqPresets(list: List<EqPreset>): String =
    list.joinToString("\n") { p -> p.name + "|" + p.gains.joinToString(",") }

/** Reads what [encodeEqPresets] wrote; a damaged line is skipped rather than losing the rest. */
fun decodeEqPresets(raw: String?): List<EqPreset> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lines().mapNotNull { line ->
        val at = line.lastIndexOf('|')
        if (at <= 0) return@mapNotNull null
        val name = cleanEqPresetName(line.substring(0, at))
        val gains = line.substring(at + 1).split(',').mapNotNull { it.trim().toFloatOrNull() }
        if (name.isEmpty() || gains.size != EQ_BANDS) null
        else EqPreset(name, gains.map { it.coerceIn(-EQ_GAIN_LIMIT, EQ_GAIN_LIMIT) })
    }
        .filter { p -> BUILTIN_EQ_PRESETS.keys.none { it.equals(p.name, ignoreCase = true) } }
        .distinctBy { it.name.lowercase() }
        .take(EQ_MAX_CUSTOM)
}

/**
 * The gain applied before the bands. The loudest boost is taken off first so boosted bands don't clip,
 * and the preamp is added on top. Zero when the equalizer is off.
 */
fun eqInputGain(gains: List<Float>, preamp: Float, enabled: Boolean): Float {
    if (!enabled) return 0f
    // Half the biggest boost: the limiter after the bands catches what is left, so a bass preset
    // no longer makes the whole song quieter than Flat.
    val headroom = (gains.maxOrNull() ?: 0f).coerceAtLeast(0f) / 2f
    return (-headroom + preamp.coerceIn(EQ_PREAMP_MIN, EQ_PREAMP_MAX)).coerceIn(-24f, EQ_PREAMP_MAX)
}

/** A finger height (0 = bottom, 1 = top) as a gain, in half-dB steps. */
fun snapEqGain(fraction: Float): Float =
    (Math.round((fraction.coerceIn(0f, 1f) * 2f * EQ_GAIN_LIMIT - EQ_GAIN_LIMIT) * 2f) / 2f).coerceIn(-EQ_GAIN_LIMIT, EQ_GAIN_LIMIT)

/** "+3 dB", "0 dB", "-1.5 dB". */
fun formatDb(g: Float): String {
    val body = if (g % 1f == 0f) g.toInt().toString() else String.format(Locale.ROOT, "%.1f", g)
    return (if (g > 0f) "+" else "") + body + " dB"
}

/** The 10 bands' centres, in Hz. */
val EQ_CENTERS = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

/**
 * The curve's gain at [hz], read between the two nearest bands on a log-frequency scale: how a phone
 * equalizer with other bands (often five) is set from the 10-band curve.
 */
fun eqGainAt(gains: List<Float>, hz: Float): Float {
    if (hz <= EQ_CENTERS.first()) return gains.first()
    if (hz >= EQ_CENTERS.last()) return gains.last()
    val i = EQ_CENTERS.indexOfLast { it <= hz }
    val t = (kotlin.math.ln(hz / EQ_CENTERS[i]) / kotlin.math.ln(EQ_CENTERS[i + 1] / EQ_CENTERS[i])).toFloat()
    return gains[i] + (gains[i + 1] - gains[i]) * t
}
