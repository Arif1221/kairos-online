package com.skarif.kairos.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WidgetLayoutTest {
    /** Launchers refuse any other view ("Can't load widget"). A plain View once broke Now playing and Lyrics. */
    private val allowed = setOf("FrameLayout", "LinearLayout", "ImageView", "TextView", "Chronometer", "ViewFlipper", "ProgressBar", "include")

    @Test fun widgetsUseOnlyViewsALauncherCanShow() {
        val files = File("src/main/res/layout").listFiles { f -> f.name.startsWith("widget_") }.orEmpty()
        assertTrue("no widget layouts found", files.isNotEmpty())
        for (f in files) {
            val xml = f.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
            val bad = Regex("<([A-Za-z.]+)").findAll(xml).map { it.groupValues[1] }.filter { it !in allowed }.toSet()
            assertEquals(f.name, emptySet<String>(), bad)
        }
    }
}
