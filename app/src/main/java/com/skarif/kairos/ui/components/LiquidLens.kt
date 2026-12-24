package com.skarif.kairos.ui.components

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi

// The highlight on the Photo player's glass (Android 13+, AGSL): it follows the rounded shape by its distance field.
private const val SDF = """
uniform float2 size;
uniform float radius;
uniform float rim;    // width of the specular highlight, px
uniform float shine;  // highlight strength

float sdf(float2 p) {
    float2 h = size * 0.5;
    float2 q = abs(p - h) - h + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

// Outward normal of the nearest edge.
float2 normalAt(float2 p) {
    float2 g = float2(sdf(p + float2(1.0, 0.0)) - sdf(p - float2(1.0, 0.0)),
                      sdf(p + float2(0.0, 1.0)) - sdf(p - float2(0.0, 1.0)));
    float l = length(g);
    return l > 0.0001 ? g / l : float2(0.0);
}

float specular(float2 p, float2 n) {
    float depth = -sdf(p);
    float edge = 1.0 - smoothstep(0.0, rim, depth);
    float2 light = normalize(float2(-1.0, -1.3));
    float lit = pow(max(dot(n, light), 0.0), 2.0) + 0.45 * pow(max(dot(n, -light), 0.0), 3.0);
    return edge * lit * shine;
}
"""

internal const val SPECULAR = SDF + """
half4 main(float2 p) {
    half s = half(clamp(specular(p, normalAt(p)), 0.0, 1.0));
    return half4(s, s, s, s);
}
"""

@RequiresApi(33)
private fun RuntimeShader.setPane(w: Float, h: Float, radius: Float, rimPx: Float, shine: Float) {
    setFloatUniform("size", w, h)
    setFloatUniform("radius", radius.coerceIn(0f, minOf(w, h) / 2f))
    setFloatUniform("rim", rimPx)
    setFloatUniform("shine", shine)
}

/** A shader drawing only the shape-following highlight; set its size with [setSpecularPane] before drawing. */
@RequiresApi(33)
internal fun specularShader(): RuntimeShader = RuntimeShader(SPECULAR)

@RequiresApi(33)
internal fun RuntimeShader.setSpecularPane(w: Float, h: Float, radius: Float, density: Float, dark: Boolean) =
    setPane(w, h, radius, 2.5f * density, if (dark) 0.35f else 0.6f)
