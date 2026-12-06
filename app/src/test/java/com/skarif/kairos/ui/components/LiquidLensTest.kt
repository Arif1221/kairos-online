package com.skarif.kairos.ui.components

import android.graphics.RuntimeShader
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The AGSL lens compiles (a typo would crash every Meadow pane on Android 13+) and its uniforms exist. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LiquidLensTest {
    @Test fun shadersCompile() {
        RuntimeShader(LENS).apply {
            setFloatUniform("size", 200f, 60f); setFloatUniform("radius", 30f); setFloatUniform("band", 30f)
            setFloatUniform("rim", 3f); setFloatUniform("shine", 0.5f); setFloatUniform("bend", 10f)
        }
        specularShader().setSpecularPane(200f, 60f, 30f, 3f, dark = false)
    }

    @Test fun bandFitsThinPanes() {
        assertEquals(20f, lensBand(400f, 40f, 78f))
        assertEquals(78f, lensBand(400f, 400f, 78f))
    }
}
