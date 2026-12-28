package com.skarif.kairos.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.skarif.kairos.playback.AmbientSound
import com.skarif.kairos.playback.AmbientSound.*

private const val CLOUD = "M7 14a4 4 0 0 1 .5-8 5.5 5.5 0 0 1 10.4 1.4A3.4 3.4 0 0 1 17.5 14z"

private val drawn = AmbientSound.entries.associateWith { lazy { Ic.stroke(it.name, line(it), 1.7f) } }

/** A small drawing of each sound, for the mixer. */
internal val AmbientSound.icon: ImageVector get() = drawn.getValue(this).value

private fun line(s: AmbientSound) = when (s) {
    RAIN -> CLOUD + "M8 17.5l-1 3.5M12.5 17.5l-1 3.5M17 17.5l-1 3.5"
    DRIZZLE -> CLOUD + "M8.5 17.5v1M15.5 17.5v1M12 20v1"
    WINDOW -> "M5 3h14v18H5zM12 3v18M5 12h14M8.5 6v2.5M15.5 7v2M8.5 15.5v2M15.5 15v3"
    TENT -> "M12 5 2 20h20zM12 11l-4 9M12 11l4 9"
    FOREST -> "M9 3 4 10h3l-4 7h12l-4-7h3zM9 17v4M20 4v3M18 11v3M21 15v3"
    STORM -> CLOUD + "M13 14l-3 3.5h4L11 21.5"
    THUNDER -> "M13 2 4 14h7l-1 8 9-12h-7z"
    WAVES -> "M2 7c2.5-2.5 4.2-2.5 6.7 0s4.1 2.5 6.6 0 4.2-2.5 6.7 0M2 12.5c2.5-2.5 4.2-2.5 6.7 0s4.1 2.5 6.6 0 4.2-2.5 6.7 0M2 18c2.5-2.5 4.2-2.5 6.7 0s4.1 2.5 6.6 0 4.2-2.5 6.7 0"
    STREAM -> "M12 3c4 4.5 6 7.5 6 10.5a6 6 0 0 1-12 0C6 10.5 8 7.5 12 3z"
    BOAT -> "M3 16h18l-3 5H6zM12 3v13M12 4l6 9h-6"
    WIND -> "M3 9h10a3 3 0 1 0-3-3M3 13h15a3 3 0 1 1-3 3M3 17h7"
    PINES -> "M12 2 7 9h3l-5 8h14l-5-8h3zM12 17v5"
    BIRDS -> "M3 10c3-3 6-2.5 9 2 3-4.5 6-5 9-2M8 18.5c1.5-1.5 2.7-1.2 4 .8 1.3-2 2.5-2.3 4-.8"
    WOODS -> "M5 19C4 10 9 4 20 4c0 11-6 16-15 15zM4 20 14 10"
    NIGHT -> "M18 15A7.5 7.5 0 0 1 8 5a7.5 7.5 0 1 0 10 10zM17 4v4M15 6h4"
    FIRE -> "M12 3c1 4 6 6 6 11a6 6 0 0 1-12 0c0-2 1-3.5 2.5-4.5C9 11 10 12 11 12c1-3-1-5 1-9z"
    TRAIN -> "M7 3h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM5 11h14M9 14h.01M15 14h.01M8 17l-2 4M16 17l2 4"
    PLANE -> "M12 2c1.2 0 1.6 1.5 1.6 3v4.5L21 14v2l-7.4-2.3V18l2.4 2v1.5L12 20.5 8 21.5V20l2.4-2v-4.3L3 16v-2l7.4-4.5V5c0-1.5.4-3 1.6-3z"
    MURMUR -> "M4 9h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h1.5a2.5 2.5 0 0 1 0 5H17M8 3v3M12.5 3v3"
    VINYL -> "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 14.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5zM12 6a6 6 0 0 1 6 6"
    WHITE -> "M4 7v10M8 7v10M12 7v10M16 7v10M20 7v10"
    GREEN -> "M4 11v2M8 8v8M12 4v16M16 8v8M20 11v2"
    HUM -> "M4 4v16M8 6.5v11M12 8.5v7M16 10v4M20 11.5v1"
    PIANO -> "M3 5h18v14H3zM9 13v6M15 13v6M7.5 5v8h3V5M13.5 5v8h3V5"
    GUITAR -> "M9 18V5l12-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"
    PAD -> "M2 12c3.3-9 6.7-9 10 0s6.7 9 10 0"
    LOFI -> "M3 6h18v12H3zM8 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM16 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM8 18l1.5-1.5h5L16 18"
}
