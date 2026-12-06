package com.skarif.kairos.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.GraphicsLayer

/*
 * The real lens behind Meadow's liquid glass (Android 13+, AGSL).
 *
 * The pane is a rounded rectangle; its signed distance field gives, for every pixel, how deep inside
 * the pane it is and which way the nearest edge faces. Near the edge the background is sampled further
 * inward (it bends, like light through the thick rim of a lens), the red and blue channels bend by
 * slightly different amounts (a thin colour fringe on the rim), and a highlight is added where the
 * edge faces the light (top left), with a weaker one on the far side. The centre is left unbent.
 */

private const val SDF = """
uniform float2 size;
uniform float radius;
uniform float band;   // how far in from the edge the bending reaches, px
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

internal const val LENS = SDF + """
uniform shader content;
uniform float bend;   // largest displacement at the very edge, px

half4 main(float2 p) {
    float depth = max(-sdf(p), 0.0);
    float2 n = normalAt(p);
    float t = 1.0 - clamp(depth / band, 0.0, 1.0);
    float2 off = -n * bend * t * t;          // sample inward, strongest at the rim
    half4 g = content.eval(p + off);
    half r = content.eval(p + off * 1.18).r; // slight chromatic split, only where it bends
    half b = content.eval(p + off * 0.82).b;
    half s = half(specular(p, n));
    return half4(min(half3(r, g.g, b) + s * g.a, g.a), g.a);
}
"""

/** Highlight only, for panes with no background to bend (inside the player, pop-ups). */
internal const val SPECULAR = SDF + """
half4 main(float2 p) {
    half s = half(clamp(specular(p, normalAt(p)), 0.0, 1.0));
    return half4(s, s, s, s);
}
"""

/** Bend at most this share of the shorter side's half (a thin pill can't bend as far in as a card). */
internal fun lensBand(w: Float, h: Float, maxPx: Float): Float = minOf(minOf(w, h) / 2f, maxPx).coerceAtLeast(1f)

@RequiresApi(33)
private fun RuntimeShader.setPane(w: Float, h: Float, radius: Float, band: Float, rimPx: Float, shine: Float) {
    setFloatUniform("size", w, h)
    setFloatUniform("radius", radius.coerceIn(0f, minOf(w, h) / 2f))
    setFloatUniform("band", band)
    setFloatUniform("rim", rimPx)
    setFloatUniform("shine", shine)
}

/**
 * Sets blur + lens as one effect chain on [layer] (the blur runs first, the lens bends its output).
 * Rebuilt only when the pane's geometry changes, so a still pane keeps its effect between frames.
 */
@RequiresApi(33)
internal fun GraphicsLayer.setLiquidLens(blurPx: Float, w: Float, h: Float, radius: Float, density: Float, strength: Float) {
    val key = listOf(blurPx, w, h, radius, strength)
    if (lastEffect[this] == key && renderEffect != null) return
    val band = lensBand(w, h, 26f * density)
    val shader = RuntimeShader(LENS).apply {
        setPane(w, h, radius, band, 2.5f * density, 0.55f)
        setFloatUniform("bend", band * strength)
    }
    val blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
    renderEffect = RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), blur).asComposeRenderEffect()
    lastEffect[this] = key
}

/** A shader drawing only the shape-following highlight; set its size with [setSpecularPane] before drawing. */
@RequiresApi(33)
internal fun specularShader(): RuntimeShader = RuntimeShader(SPECULAR)

@RequiresApi(33)
internal fun RuntimeShader.setSpecularPane(w: Float, h: Float, radius: Float, density: Float, dark: Boolean) =
    setPane(w, h, radius, 1f, 2.5f * density, if (dark) 0.35f else 0.6f)
