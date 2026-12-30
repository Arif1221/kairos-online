package com.skarif.kairos.data

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.MonthDay

private val MORNING = listOf(
    "Rise and " to "shine", "Sunrise " to "sounds", "Wake up " to "slowly", "Good " to "morning", "Coffee and " to "a chorus",
    "First light, " to "play", "Morning " to "melodies", "Birdsong and " to "bass", "Hello, " to "sunshine", "Tea and " to "a tune",
    "Fresh day, " to "new songs", "Up with " to "the sun", "Stretch, then " to "sing", "Today's " to "overture", "Press play " to "on today",
    "Track one " to "of today", "Good things, " to "loud", "Curtains up, " to "play", "Breakfast " to "beats", "Start on " to "a high note",
    "Tune up " to "the day", "Toast and " to "treble", "Bright and " to "early", "Easy " to "does it", "New day, " to "same love",
    "Morning, " to "maestro", "Sing in " to "the shower", "Dew and " to "drums", "Let the day " to "begin", "Warm up " to "the speakers",
)
private val AFTERNOON = listOf(
    "Midday " to "melodies", "Sunny side " to "up", "Lunch break " to "beats", "Good " to "afternoon", "Keep it " to "rolling",
    "Side B of " to "the day", "Turn it " to "up", "Halfway " to "there", "Hum " to "along", "Noon " to "tunes",
    "A song for " to "the road", "Catch " to "the groove", "Daydream " to "in stereo", "Second wind, " to "play", "Desk " to "disco",
    "Sunshine and " to "synths", "Take five, " to "press play", "Loud and " to "clear", "Still " to "in tune", "Afternoon " to "anthems",
    "Bridge to " to "the evening", "Beat " to "the heat", "Work now, " to "dance later", "Good vibes, " to "no skips", "Find " to "your rhythm",
    "Snack and " to "a song", "Louder than " to "lunch", "In full " to "swing", "Tap " to "your feet", "Between " to "two songs",
)
private val EVENING = listOf(
    "Golden " to "hour", "Sunset " to "session", "Unwind " to "a little", "Good " to "evening", "Day's done, " to "play",
    "Lights low, " to "volume up", "Tonight's " to "encore", "Dinner and " to "a record", "Shoes off, " to "songs on", "Homeward " to "harmonies",
    "Dusk and " to "drums", "Lamp on, " to "slow songs", "Roll " to "the credits", "Kitchen " to "concert", "Sofa, " to "front row",
    "The night " to "warms up", "Evening, " to "superstar", "Dance it " to "off", "Dim the lights, " to "play", "You made it, " to "play",
    "Sky's pink, " to "play", "Your stage " to "tonight", "Turn down " to "the day", "Needle " to "down", "Sing it " to "out",
    "Blue hour " to "blues", "Curtain " to "call", "Good times, " to "loud", "Let it " to "play", "Slow dance " to "o'clock",
)
private val NIGHT = listOf(
    "Night owl " to "hours", "Moonlight " to "mode", "One more " to "song", "Stars out, " to "sound on", "Dream in " to "stereo",
    "City's asleep, " to "play", "Quiet " to "hours", "Hush, " to "it's playing", "Pillow " to "playlist", "Under " to "the covers",
    "Lullaby " to "or loud?", "Late night " to "radio", "Midnight " to "melodies", "Moon's up, " to "play", "Headphones " to "on",
    "The world " to "on mute", "Insomnia " to "FM", "Soft songs, " to "low light", "Last song, " to "promise", "Neon and " to "notes",
    "Counting " to "beats", "Stay up " to "a little", "Just you and " to "the bass", "Night " to "train tunes", "Starlight " to "serenade",
    "Whisper " to "quiet", "Drift " to "away", "After dark, " to "in tune", "Can't sleep? " to "Play", "Fade " to "to dream",
)

/** Said all day on these days. */
private val DAYS = mapOf(
    MonthDay.of(1, 1) to ("Happy " to "New Year"),
    MonthDay.of(2, 14) to ("Love songs, " to "all day"),
    MonthDay.of(6, 21) to ("World " to "Music Day"),
    MonthDay.of(8, 12) to ("Vinyl " to "Record Day"),
    MonthDay.of(10, 31) to ("Spooky " to "sounds"),
    MonthDay.of(12, 25) to ("Merry " to "Christmas"),
    MonthDay.of(12, 31) to ("The year's " to "last songs"),
)

/** Some mornings and evenings have words of their own, another one each week. */
private fun ofTheWeek(day: DayOfWeek, hour: Int): List<Pair<String, String>>? = when (hour) {
    in 5..11 -> when (day) {
        DayOfWeek.MONDAY -> listOf("Monday, " to "softly", "New week, " to "new songs", "Monday needs " to "bass")
        DayOfWeek.SATURDAY -> listOf("Hello, " to "Saturday", "No alarm, " to "just songs", "Weekend, " to "track one")
        DayOfWeek.SUNDAY -> listOf("Slow " to "Sunday", "Sunday " to "sounds", "Lazy day, " to "good songs")
        else -> null
    }
    in 17..21 -> when (day) {
        DayOfWeek.WEDNESDAY -> listOf("Midweek " to "mixtape", "Halfway to " to "Friday")
        DayOfWeek.FRIDAY -> listOf("Friday " to "feeling", "Weekend, " to "turned up", "Friday, " to "finally")
        DayOfWeek.SATURDAY -> listOf("Saturday " to "spins", "Tonight we " to "dance", "Party of " to "one")
        else -> null
    }
    else -> null
}

/** Home's greeting, its first words and its bold ones: another one each day, the same all through a part of the day. Short enough for one line beside the icons. */
fun greeting(now: LocalDateTime): Pair<String, String> {
    DAYS[MonthDay.from(now)]?.let { return it }
    ofTheWeek(now.dayOfWeek, now.hour)?.let { return it[now.dayOfYear / 7 % it.size] }
    return when (now.hour) { in 5..11 -> MORNING; in 12..16 -> AFTERNOON; in 17..21 -> EVENING; else -> NIGHT }.let { it[now.dayOfYear % it.size] }
}

/** The quiet line under the greeting: one for the special days, else another one each day for the part of the day. */
fun greetingLine(now: LocalDateTime): String = when (MonthDay.from(now)) {
    MonthDay.of(1, 1) -> "Track one of a new year."
    MonthDay.of(12, 31) -> "A collection for the ending."
    else -> when (now.hour) {
        in 5..11 -> listOf("Something to wake up to.", "A soft start to the day.", "Songs for the first light.", "Good company for your coffee.", "Begin with a song you love.")
        in 12..16 -> listOf("A little lift for the day.", "Songs to keep you moving.", "Your day, with a soundtrack.", "Good songs for a long afternoon.", "Take a break, take a song.")
        in 17..21 -> listOf("Let the day fade out.", "Songs for the way home.", "Something warm for the evening.", "The day is done, the music isn't.", "Sit back, press play.")
        else -> listOf("Quiet songs for late hours.", "For when the world is asleep.", "Low lights, good songs.", "A soundtrack for the small hours.", "One more before you sleep.")
    }.let { it[now.dayOfYear % it.size] }
}
