package com.skarif.kairos.ui.theme

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Outlines for cover shapes as plain points in the unit square, (x0, y0, x1, y1, ...) with 0..1 on both
 * axes. No Compose here, so the geometry is tested; CoverShapes.kt turns it into a Shape.
 */
object CoverGeometry {
    /** A squircle: the superellipse |x|^4 + |y|^4 = 1, rounder than a rounded square, squarer than a circle. */
    fun squircle(points: Int = 160): FloatArray {
        val out = FloatArray(points * 2)
        for (i in 0 until points) {
            val t = 2.0 * PI * i / points
            val c = cos(t); val s = sin(t)
            val x = sign(c) * abs(c).pow(0.5)
            val y = sign(s) * abs(s).pow(0.5)
            out[2 * i] = ((x + 1.0) / 2.0).toFloat()
            out[2 * i + 1] = ((y + 1.0) / 2.0).toFloat()
        }
        return out
    }

    /** A cookie: a circle whose edge swells and dips [lobes] times. [depth] 0 is a circle. */
    fun cookie(lobes: Int = 9, depth: Float = 0.05f, points: Int = 270): FloatArray {
        val out = FloatArray(points * 2)
        for (i in 0 until points) {
            val t = 2.0 * PI * i / points
            val r = (1.0 + depth * cos(lobes * t)) / (1.0 + depth)
            out[2 * i] = (0.5 + 0.5 * r * cos(t)).toFloat()
            out[2 * i + 1] = (0.5 + 0.5 * r * sin(t)).toFloat()
        }
        return out
    }
}
