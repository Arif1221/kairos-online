package com.skarif.kairos.ui.components

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The AGSL highlight compiles (a typo would crash the Photo player on Android 13+) and its uniforms exist. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LiquidLensTest {
    @Test fun shaderCompiles() {
        specularShader().setSpecularPane(200f, 60f, 30f, 3f, dark = false)
    }
}
