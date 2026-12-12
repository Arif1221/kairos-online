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

/** The presets that come with the app, in the order they are shown. Bands: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz. */
val BUILTIN_EQ_PRESETS: Map<String, List<Float>> = linkedMapOf(
    "Flat" to List(EQ_BANDS) { 0f },
    // Genres
    "Rock" to listOf(5f, 4f, 2f, -1f, -2f, 0f, 2f, 4f, 5f, 5f),
    "Pop" to listOf(-1f, 2f, 4f, 4f, 2f, -1f, -2f, -2f, -1f, -1f),
    "Hip-hop" to listOf(5f, 4f, 1f, 3f, -1f, -1f, 1f, -1f, 2f, 3f),
    "Electronic" to listOf(5f, 4f, 1f, 0f, -2f, 2f, 1f, 2f, 4f, 5f),
    "Dance" to listOf(6f, 5f, 2f, 0f, 0f, -2f, -1f, 2f, 3f, 3f),
    "R&B" to listOf(4f, 6f, 4f, 1f, -2f, -1f, 1f, 2f, 3f, 3f),
    "Jazz" to listOf(3f, 2f, 1f, 2f, -1f, -1f, 0f, 1f, 2f, 3f),
    "Classical" to listOf(4f, 3f, 3f, 2f, -1f, -1f, 0f, 2f, 3f, 4f),
    "Acoustic" to listOf(3f, 3f, 2f, 1f, 1f, 1f, 2f, 3f, 3f, 2f),
    "Metal" to listOf(4f, 3f, 0f, -2f, -1f, 1f, 3f, 4f, 3f, 2f),
    "Latin" to listOf(3f, 2f, 0f, 0f, -1f, -1f, 0f, 2f, 3f, 4f),
    "Lo-fi" to listOf(3f, 3f, 2f, 1f, 0f, -1f, -2f, -3f, -5f, -7f),
    // Sound
    "Bass" to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Deep bass" to listOf(9f, 8f, 5f, 2f, 0f, -1f, 0f, 0f, 0f, 0f),
    "Treble" to listOf(0f, 0f, 0f, 0f, 0f, 1f, 2f, 4f, 5f, 6f),
    "Vocal" to listOf(-2f, -1f, 0f, 2f, 4f, 4f, 3f, 1f, 0f, -1f),
    "Warm" to listOf(3f, 3f, 2f, 1f, 0f, 0f, -1f, -2f, -3f, -3f),
    "Bright" to listOf(-1f, -1f, 0f, 0f, 0f, 1f, 2f, 3f, 4f, 5f),
    "Loudness" to listOf(6f, 4f, 2f, 0f, -1f, -1f, 0f, 2f, 4f, 5f),
    "Spoken word" to listOf(-6f, -4f, -1f, 1f, 3f, 4f, 4f, 2f, 0f, -2f),
    "Late night" to listOf(-2f, -1f, 0f, 1f, 2f, 2f, 1f, 0f, -2f, -3f),
    // Gear
    "Earbuds" to listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 3f, 3f, 2f),
    "Headphones" to listOf(2f, 2f, 1f, 0f, 0f, 0f, 1f, 2f, 1f, 1f),
    "Phone speaker" to listOf(-8f, -5f, 0f, 2f, 3f, 3f, 2f, 1f, 0f, -1f),
    "Car" to listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 2f),
)

/** The built-in presets in the groups the picker shows them in. */
val EQ_PRESET_GROUPS: List<Pair<String, List<String>>> = listOf(
    "Genres" to listOf("Flat", "Rock", "Pop", "Hip-hop", "Electronic", "Dance", "R&B", "Jazz", "Classical", "Acoustic", "Metal", "Latin", "Lo-fi"),
    "Sound" to listOf("Bass", "Deep bass", "Treble", "Vocal", "Warm", "Bright", "Loudness", "Spoken word", "Late night"),
    "Gear" to listOf("Earbuds", "Headphones", "Phone speaker", "Car"),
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
        // A saved preset whose name a newer built-in took is renamed, never dropped.
        .map { p -> if (BUILTIN_EQ_PRESETS.keys.any { it.equals(p.name, ignoreCase = true) }) p.copy(name = cleanEqPresetName("${p.name} (mine)")) else p }
        .distinctBy { it.name.lowercase() }
        .take(EQ_MAX_CUSTOM)
}

/** A finger height (0 = bottom, 1 = top) as a gain, in half-dB steps. */
fun snapEqGain(fraction: Float): Float =
    (Math.round((fraction.coerceIn(0f, 1f) * 2f * EQ_GAIN_LIMIT - EQ_GAIN_LIMIT) * 2f) / 2f).coerceIn(-EQ_GAIN_LIMIT, EQ_GAIN_LIMIT)

/** "+3 dB", "0 dB", "-1.5 dB". */
fun formatDb(g: Float): String {
    val body = if (g % 1f == 0f) g.toInt().toString() else String.format(Locale.ROOT, "%.1f", g)
    return (if (g > 0f) "+" else "") + body + " dB"
}


/** Bass and treble tone controls, in dB either way. */
const val EQ_TONE_LIMIT = 10f
/** The outputs that can each keep their own equalizer, with the names shown for them. */
val EQ_OUTPUTS = linkedMapOf("speaker" to "Phone speaker", "wired" to "Wired headphones", "bluetooth" to "Bluetooth", "usb" to "USB audio")

/** The equalizer part of [s] as one line: on, preamp, bass, treble, then the ten gains. */
fun eqSnapshot(s: Settings): String =
    listOf(if (s.eqEnabled) 1f else 0f, s.eqPreamp, s.eqBass, s.eqTreble).plus(s.eqGains).joinToString(",")

/** [s] with the equalizer from an [eqSnapshot] line; unchanged if the line is damaged. */
fun withEqSnapshot(s: Settings, line: String?): Settings {
    val v = line?.split(',')?.mapNotNull { it.trim().toFloatOrNull() }?.takeIf { it.size == 4 + EQ_BANDS } ?: return s
    return s.copy(
        eqEnabled = v[0] != 0f,
        eqPreamp = v[1].coerceIn(EQ_PREAMP_MIN, EQ_PREAMP_MAX),
        eqBass = v[2].coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT),
        eqTreble = v[3].coerceIn(-EQ_TONE_LIMIT, EQ_TONE_LIMIT),
        eqGains = v.drop(4).map { it.coerceIn(-EQ_GAIN_LIMIT, EQ_GAIN_LIMIT) },
    )
}

/**
 * The output changed to [route]: the equalizer in use is kept for the output it belonged to, and the one
 * saved for [route] comes back. An output with nothing saved yet keeps the current equalizer.
 */
fun switchEqOutput(s: Settings, route: String): Settings {
    if (route == s.eqOutput) return s
    val kept = if (s.eqOutput in EQ_OUTPUTS) s.eqByOutput + (s.eqOutput to eqSnapshot(s)) else s.eqByOutput
    return withEqSnapshot(s, kept[route]).copy(eqOutput = route, eqByOutput = kept)
}

fun encodeEqByOutput(m: Map<String, String>): String = m.entries.joinToString("\n") { "${it.key}=${it.value}" }

fun decodeEqByOutput(raw: String?): Map<String, String> =
    raw.orEmpty().lines().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 && it[0] in EQ_OUTPUTS } }
        .associate { it[0] to it[1] }
