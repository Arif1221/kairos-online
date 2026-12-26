package com.skarif.kairos.playback

import com.skarif.kairos.data.REVERBS
import com.skarif.kairos.data.Settings
import com.skarif.kairos.playback.AmbientSound.*
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Sounds to mix with the music: recordings, the same as in Kairos Music for desktop, whose authors are in CREDITS.md. Each is one or more
 * stereo loops of different lengths, so that together they hardly ever repeat: assets/sounds/<name>.webm, then <name>1.webm and so on.
 * [loud]: how loud it is by itself (LUFS), between how big and small speakers play it. [secs] of each go round. A file starts [LEAD] earlier and runs on past the end, so it loops without a gap.
 */
enum class AmbientSound(val label: String, private val loud: Double, vararg val secs: Double) {
    RAIN("Rain", -18.5, 50.0), DRIZZLE("Light rain", -22.4, 26.0), WINDOW("Window rain", -23.1, 50.0), TENT("Tent rain", -20.4, 50.0), FOREST("Forest rain", -16.8, 32.0, 39.0, 27.0, 43.0), STORM("Storm", -19.1, 25.663667), THUNDER("Thunder", -19.1, 75.0, 50.0),
    WAVES("Waves", -12.0, 50.0), STREAM("Stream", -19.2, 50.0), BOAT("Boat ropes", -22.6, 40.602771), WIND("Wind", -17.5, 14.839938), PINES("Wind in pines", -18.7, 51.935771),
    BIRDS("Birds", -21.9, 50.0), WOODS("Woodland", -24.1, 50.0), NIGHT("Crickets", -24.1, 49.320625), FIRE("Fire", -20.7, 25.537583, 26.496875),
    TRAIN("Train", -19.9, 7.23975), PLANE("Plane cabin", -20.6, 54.840833), MURMUR("Café", -25.2, 12.820771), VINYL("Vinyl crackle", -25.6, 18.0, 29.0),
    WHITE("White noise", -21.6, 30.0), GREEN("Green noise", -20.9, 8.971042), HUM("Brown noise", -21.9, 19.678),
    PIANO("Soft piano", -22.9, 132.413792), GUITAR("Soft guitar", -24.3, 124.041), PAD("Warm pads", -23.8, 157.607583), LOFI("Lofi beats", -22.8, 120.001);

    /** Its gain at [level], 1 to 100. The same number is as loud for all of them, and half of it is half as strong. */
    fun gain(level: Int): Float = (level / 100.0 * 10.0.pow((-9 - loud) / 20)).toFloat()

    /** Music: only for Zen, beside a song it would clash with it. */
    val tune get() = this >= PIANO
}

/** Seconds. */
const val LEAD = 0.3

/** The sounds in the order to choose them from. */
val SOUND_KINDS: List<Pair<String, List<AmbientSound>>> = run {
    fun from(a: AmbientSound, b: AmbientSound) = AmbientSound.entries.subList(a.ordinal, b.ordinal + 1)
    listOf(
        "Rain" to from(RAIN, THUNDER), "Water and wind" to from(WAVES, PINES), "Nature" to from(BIRDS, FIRE),
        "Places" to from(TRAIN, VINYL), "Noise" to from(WHITE, HUM), "Music" to from(PIANO, LOFI),
    )
}

/** How the song itself sounds. The order is what [DspParams.tone] counts. */
enum class SongTone(val label: String, val description: String) {
    NORMAL("Normal", "The song as it is"),
    WARM("Warm", "A big old loudspeaker: rounder below, softer on top"),
    LOFI("Lofi", "An old tape: soft highs, a warm sound, a pitch that sways a little"),
    RADIO("Old radio", "One small speaker in a wooden box"),
    NEXT_ROOM("Next room", "Heard through the wall"),
    SEA("Underwater", "The water takes the highs, and they come and go with the swell"),
}

/** How loud each sound is, 1 to 100. One that is off isn't in it. */
typealias Mix = Map<AmbientSound, Int>

/** You hear what you see: a stream where there is water, rain where it falls. No two have the same two loudest sounds, or they couldn't be told apart. */
val MOODS: Map<String, Mix> = linkedMapOf(
    "Off" to mapOf(),
    "Rainy day" to mapOf(WINDOW to 60),
    "Study" to mapOf(WINDOW to 45, PIANO to 40),
    "Late café" to mapOf(DRIZZLE to 50, PIANO to 40, MURMUR to 20),
    "Lofi" to mapOf(VINYL to 45, LOFI to 40, RAIN to 25),
    "Night train" to mapOf(TRAIN to 55, RAIN to 30),
    "Deep forest" to mapOf(TENT to 50, FOREST to 45),
    "Storm" to mapOf(STORM to 55, THUNDER to 40),
    "Golden wood" to mapOf(BIRDS to 50, PINES to 35),
    "Riverside" to mapOf(STREAM to 55, WHITE to 25),
    "Hilltop" to mapOf(PIANO to 55, WOODS to 30),
    "Windy meadow" to mapOf(WIND to 50, WOODS to 35),
    "Story hill" to mapOf(PAD to 50, GREEN to 30),
    "Farm at dusk" to mapOf(GUITAR to 60, NIGHT to 25),
    "Cliff house" to mapOf(WIND to 45, BIRDS to 30),
    "Above the clouds" to mapOf(PAD to 55, PLANE to 30),
    "Seaside" to mapOf(WAVES to 60, BOAT to 25),
    "Deep sea" to mapOf(HUM to 50, WAVES to 25),
    "River of lanterns" to mapOf(GUITAR to 50, STREAM to 35),
    "Night camp" to mapOf(NIGHT to 60, STREAM to 25),
    "Dandelion night" to mapOf(NIGHT to 45, PAD to 40),
    "Fireside" to mapOf(FIRE to 65, NIGHT to 20),
    "Winter cabin" to mapOf(WIND to 45, FIRE to 35),
)

/** Zen's places in groups. It has every mood but Off. */
val ZEN_KINDS: List<Pair<String, List<String>>> = (MOODS.keys - "Off").toList().let { all ->
    val fields = all.indexOf("Golden wood"); val night = all.indexOf("Seaside")
    listOf("Rain" to all.subList(0, fields), "Forest and fields" to all.subList(fields, night), "Water and night" to all.subList(night, all.size))
}

/** The places that are different beside a song: sounds in place of the music that leads them, or softer ones. */
private val INSTEAD: Map<String, Mix> = mapOf(
    "Late café" to mapOf(DRIZZLE to 35, MURMUR to 10), "Night train" to mapOf(TRAIN to 35, RAIN to 40), "Hilltop" to mapOf(WOODS to 50, WIND to 20),
    "Story hill" to mapOf(GREEN to 45, PINES to 25), "Farm at dusk" to mapOf(NIGHT to 45, WIND to 25), "Above the clouds" to mapOf(PLANE to 50, WIND to 25),
    "River of lanterns" to mapOf(STREAM to 45, NIGHT to 20),
)

/** The moods as they are beside a song: all of them, without their music. */
val ASIDE: Map<String, Mix> = MOODS.mapValues { (name, mix) -> INSTEAD[name] ?: mix.filterKeys { !it.tune } }

/** How the song itself sounds: its tone, and the space it rings in ([REVERBS]) with how much of it, 1 to 10. */
data class Air(val tone: SongTone, val reverb: Int, val amount: Int) {
    /** In words. */
    val label get() = listOfNotNull(tone.label.takeIf { tone != SongTone.NORMAL }, "${REVERBS[reverb]} ${amount * 10}%".takeIf { reverb > 0 }).joinToString(", ")
}

/** What each mood does to the song, as if it played there. */
val AIRS: Map<String, Air> = run {
    fun air(tone: SongTone, space: String = "Off", amount: Int = 6) = Air(tone, REVERBS.indexOf(space), amount)
    mapOf(
        "Rainy day" to air(SongTone.WARM, "Medium room", 5),
        "Study" to air(SongTone.LOFI),
        "Late café" to air(SongTone.NORMAL, "Medium room", 4),
        "Lofi" to air(SongTone.LOFI, "Medium room", 4),
        "Night train" to air(SongTone.WARM, "Plate", 3),
        "Deep forest" to air(SongTone.WARM, "Forest", 6),
        "Storm" to air(SongTone.WARM, "Medium hall", 4),
        "Golden wood" to air(SongTone.NORMAL, "Forest", 6),
        "Riverside" to air(SongTone.NORMAL, "Valley", 4),
        "Hilltop" to air(SongTone.NORMAL, "Valley", 3),
        "Windy meadow" to air(SongTone.WARM, "Valley", 4),
        "Story hill" to air(SongTone.NORMAL, "Plate", 4),
        "Farm at dusk" to air(SongTone.RADIO, "Forest", 4),
        "Cliff house" to air(SongTone.NORMAL, "Valley", 5),
        "Above the clouds" to air(SongTone.WARM, "Large hall", 4),
        "Seaside" to air(SongTone.WARM, "Valley", 3),
        "Deep sea" to air(SongTone.SEA, "Medium hall", 5),
        "River of lanterns" to air(SongTone.NORMAL, "Medium hall", 5),
        "Night camp" to air(SongTone.NORMAL, "Forest", 7),
        "Dandelion night" to air(SongTone.WARM, "Plate", 5),
        "Fireside" to air(SongTone.WARM, "Medium room", 6),
        "Winter cabin" to air(SongTone.RADIO, "Medium room", 5),
    )
}

/** These settings with a mood on, or with "Off". [Settings.moodOwn] keeps how the song sounded before, and Off brings that back. */
fun Settings.withMood(name: String): Settings {
    val own = moodOwn ?: Air(songTone, reverb, reverbAmount)
    val air = if (moodFeel) AIRS[name] else null
    return breathe(air ?: own).copy(moodMix = ASIDE.getValue(name), moodOwn = if (air != null) own else null)
}

/** Whether moods change the song too. The one that is on starts or stops doing so. */
fun Settings.withMoodFeel(on: Boolean): Settings {
    val s = copy(moodFeel = on)
    moodName(moodMix)?.let { return s.withMood(it) }
    return if (on || moodOwn == null) s else s.breathe(moodOwn).copy(moodOwn = null)
}

private fun Settings.breathe(a: Air) = copy(songTone = a.tone, reverb = a.reverb, reverbAmount = a.amount)

/** An [Air] as saved in the settings and in backups: "WARM,4,6". */
fun encodeAir(a: Air?): String = a?.run { "${tone.name},$reverb,$amount" }.orEmpty()

/** Reads [encodeAir]; null if there is none or it is damaged. */
fun decodeAir(text: String?): Air? {
    val (tone, reverb, amount) = text?.split(',')?.takeIf { it.size == 3 } ?: return null
    return Air(
        SongTone.entries.firstOrNull { it.name == tone } ?: return null,
        reverb.toIntOrNull()?.takeIf { it in REVERBS.indices } ?: return null, amount.toIntOrNull()?.coerceIn(1, 10) ?: return null,
    )
}

/** The two loudest sounds of a mix, as words. */
fun heard(mix: Mix): String = mix.entries.sortedByDescending { it.value }.take(2).joinToString(" · ") { it.key.label }

/** This mix with [id] at [level]; 0 takes it out. */
fun Mix.with(id: AmbientSound, level: Int): Mix = if (level > 0) this + (id to level) else this - id

/** What Zen starts with. */
const val ZEN_MOOD = "Golden wood"

fun isZenMood(name: String) = name != "Off" && name in MOODS

/** The name of this mix beside a song, or null for one of your own. */
fun moodName(mix: Mix): String? = ASIDE.entries.firstOrNull { it.value == mix }?.key

/** A mix as saved in the settings and in backups: "RAIN:60,THUNDER:40". */
fun encodeMix(mix: Mix): String = mix.entries.joinToString(",") { "${it.key.name}:${it.value}" }

/** Reads [encodeMix]; anything unknown or silent is left out, and nothing is louder than 100. */
fun decodeMix(text: String): Mix = text.split(',').mapNotNull { part ->
    val sound = AmbientSound.entries.firstOrNull { it.name == part.substringBefore(':') } ?: return@mapNotNull null
    val level = part.substringAfter(':', "").toIntOrNull()?.coerceAtMost(100) ?: return@mapNotNull null
    if (level > 0) sound to level else null
}.toMap()

/** How far down the sounds go to stay under a song, from its mean square at full volume: a quiet piano would drown in rain that suits a loud song. */
fun under(strength: Double): Double = 10.0.pow(min(0.0, max(-6.0, 0.4 * (10 * log10(strength + 1e-9) + 9))) / 20)
