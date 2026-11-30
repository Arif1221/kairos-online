package com.skarif.kairos.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.skarif.kairos.data.CoverShape

/** The chosen cover shape; set by [PlayerTheme] from the look. Song covers in lists and sheets read it. */
val LocalCoverShape = staticCompositionLocalOf { CoverShape.ROUNDED }

private val squircle by lazy { PointShape(CoverGeometry.squircle()) }
private val cookie by lazy { PointShape(CoverGeometry.cookie()) }

/** The shape for a cover that would otherwise have rounded corners of [corner]. */
fun CoverShape.toShape(corner: Dp): Shape = when (this) {
    CoverShape.ROUNDED -> RoundedCornerShape(corner)
    CoverShape.CIRCLE -> CircleShape
    CoverShape.SQUIRCLE -> squircle
    CoverShape.COOKIE -> cookie
}

/** A closed outline through points given in the unit square (see [CoverGeometry]), stretched to the size. */
private class PointShape(private val points: FloatArray) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        for (i in points.indices step 2) {
            val x = points[i] * size.width
            val y = points[i + 1] * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}
