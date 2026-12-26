package com.skarif.kairos.ui.scenes

import com.skarif.kairos.data.SceneId

/*
 * The still backgrounds' shaders: the same colours and helpers as the live ones, but painted once, in full detail.
 */
private const val LIGHT = """
// Shadow: black by night, but by day a deeper tone of the same colour, or it turns to grey.
vec3 dim(vec3 c, float k) { return mix(c * (1. - k), mix(c, C[0] * .95, min(k * 1.2, 1.)), D); }
const vec3 SUN = vec3(-.52, .62, .59);
// How a bent surface catches the light: how lit it is, its shine and its edge.
vec3 shade(vec3 n, float tight) { return vec3(max(dot(n, SUN), 0.), pow(max(dot(n, normalize(SUN + vec3(0, 0, 1))), 0.), tight), pow(1. - n.z, 2.)); }
"""

internal val STILL: Map<SceneId, LiveScene> = mapOf(
    SceneId.SATIN to LiveScene(
        ink(6, 58, -20, 15, 62, -10, 30, 66, 0, 46, 70, 14, 64, 66, 26, 92, 40, 14, 40, 66, -50),
        ink(56, 58, -10, 66, 60, -6, 73, 62, 0, 79, 62, 14, 85, 60, 24, 95, 36, 14, 74, 66, -46),
        LIGHT + """
float drape(vec2 p) {
  vec2 q = p + .35 * vec2(noise(p * 1.3 + 4.), noise(p * 1.1 + 19.));
  float s = q.x * .9 - q.y * .55, a = clouds(q * .9 + 7., 3);
  return .62 * sin(s * 3.1 + a * 5.2) + .2 * sin(s * 7.3 - a * 9. + q.y * 2.) + .05 * sin(s * 17. + a * 20.);
}
vec3 scene(vec2 uv, vec2 p) {
  float h = drape(p), e = .004;
  vec3 n = normalize(vec3(h - drape(p + vec2(e, 0)), h - drape(p + vec2(0, e)), e * 3.4)), s = shade(n, 34.);
  vec3 cloth = mix(C[2], C[3], smoothstep(-.6, .7, h)); cloth = mix(cloth, C[6], smoothstep(.45, .75, clouds(p * .8 + 31., 3)) * .75);
  vec3 c = mix(mix(C[0], C[1], D * .6), cloth, smoothstep(-.05, .8, s.x));
  c = mix(c, C[4], pow(max(s.x, 0.), 5.) * .45 + s.z * .12);
  return lay(c, C[5], s.y * .5);
}""",
    ),
    SceneId.RIBBONS to LiveScene(
        ink(5, 58, -16, 12, 60, -10, 26, 64, 0, 46, 72, 16, 60, 74, 46, 92, 40, 14, 38, 68, -50),
        ink(60, 56, -8, 74, 58, -6, 82, 60, 0, 72, 66, 14, 84, 66, 46, 97, 34, 14, 72, 64, -48),
        LIGHT + """
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(C[1], C[2], smoothstep(1., .1, uv.y + p.x * .3));
  for (int i = 0; i < 9; i++) {
    float f = float(i) / 8., x = p.x + .5;
    float mid = 1.02 - f * .95 + .17 * sin(x * (2.1 + f) + f * 5.1) + .07 * sin(x * 4.6 - f * 7.), wide = .055 + .06 * (.5 + .5 * sin(x * 2.7 + f * 9.));
    float d = (p.y - mid) / wide;
    c = dim(c, .5 * smoothstep(-2.6, -.8, d) * smoothstep(.4, -1., d)); // its shadow on what lies below
    float on = smoothstep(1.02, .98, abs(d));
    vec3 k = mix(mix(C[6], C[3], smoothstep(.1, .5, f)), C[4], smoothstep(.55, 1., f));
    float turn = sin(d * 1.3 + x * 3. + f * 4.);
    k = mix(k, mix(C[1], C[2], D), .5 * smoothstep(.2, -1., turn));
    k = lay(k, C[5], .4 * pow(max(turn, 0.), 7.) + .25 * smoothstep(.86, 1., d));
    c = mix(c, k, on * .93);
  }
  return c;
}""",
    ),
    SceneId.DUNES to LiveScene(
        ink(6, 56, -20, 16, 60, -8, 32, 60, 0, 50, 66, 14, 64, 74, 46, 93, 44, 40, 24, 60, -20),
        ink(66, 60, -10, 80, 62, 46, 88, 66, 46, 72, 62, 8, 82, 64, 14, 97, 40, 44, 56, 56, -8),
        LIGHT + """
float crest(float x, float f) { return .16 * sin(x * (1.7 + f * .4) + f * 4.7) + .05 * sin(x * 4.1 + f * 9.) + .1 * noise(vec2(x * 1.4 + f * 5., f)); }
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(mix(C[2], C[4], .35 + .3 * D), mix(C[0], C[1], D), smoothstep(.55, 1.02, p.y));
  vec2 sun = vec2(.2 * IN, .8); float m = length(p - sun);
  c = lay(c, C[4], .4 * exp(-m * 5.)); c = mix(c, C[5], smoothstep(.062, .058, m));
  for (int i = 0; i < 6; i++) {
    float f = float(i), k = f / 5., top = .66 - f * .125 + crest(p.x, f), deep = top - p.y;
    float slope = (crest(p.x + .01, f) - crest(p.x - .01, f)) * 50., lit = smoothstep(-1.1, .9, -slope * .8 + .25 - deep * 1.2);
    float rows = sin((deep * (150. - k * 70.) + p.x * 24. + 5. * noise(p * vec2(6., 13.) + f * 7.)) ) * .5 + .5;
    vec3 sand = mix(mix(C[6], C[2], (1. - k) * .7), mix(C[3], C[4], .15 + .6 * lit), lit);
    sand = dim(sand, .24 * rows * (.2 + k * .5) * smoothstep(.0, .06, deep));
    sand = lay(sand, C[5], .5 * smoothstep(.009, .0, abs(deep)) * lit);
    sand = mix(sand, mix(C[2], C[4], .3), (1. - k) * .45);
    c = mix(c, sand, smoothstep(-.0012, .0012, deep));
  }
  return c;
}""",
    ),
    SceneId.PETALS to LiveScene(
        ink(6, 58, -20, 14, 62, -10, 28, 66, -4, 46, 70, 10, 64, 72, 30, 92, 46, 30, 42, 70, 46),
        ink(56, 62, -8, 66, 64, -4, 74, 68, 0, 80, 68, 8, 86, 66, 20, 96, 40, 20, 80, 68, 46),
        LIGHT + """
vec3 scene(vec2 uv, vec2 p) {
  vec2 o = vec2(.16 * IN + .02, .36); p -= o;
  vec3 c = mix(C[0], C[2], D);
  float far = length(p);
  for (int ring = 0; ring < 7; ring++) { // from the outer petals to the heart, each lying on the one before
    float f = float(ring), size = 1.25 * pow(.7, f), many = ring < 3 ? 7. : 6.;
    for (int k = 0; k < 7; k++) {
      if (float(k) >= many) break;
      float a = (float(k) + f * .55 + .12 * hash(vec2(k, ring))) / many * 6.2832; vec2 dir = vec2(cos(a), sin(a)), q = vec2(dot(p, dir), dot(p, vec2(-dir.y, dir.x))) / size;
      if (q.x < -.05 || q.x > 1.06) continue;
      float wide = .5 * pow(max(q.x, 0.), .62) * sqrt(max(1. - pow(max(q.x, 0.), 3.2), 0.)), d = abs(q.y) - wide;
      c = dim(c, .42 * smoothstep(.1, -.02, d - .02)); // shadow
      float on = smoothstep(.004 / size, -.004 / size, d), rim = smoothstep(-.1, .0, d);
      vec3 k2 = mix(mix(C[1], C[2], .3 + D * .5), mix(C[3], C[4], f / 7.), smoothstep(.05, .95, q.x));
      k2 = mix(k2, C[6], .35 * smoothstep(.5, .0, q.x));
      k2 = dim(k2, .1 * (.5 + .5 * sin(q.y / (.12 + q.x) * 46.)) * smoothstep(.95, .2, q.x)); // its veins
      k2 = dim(k2, .2 * smoothstep(.0, -wide, q.y)); // turned from the light
      k2 = lay(k2, C[5], rim * smoothstep(.3, 1., q.x) * .42);
      c = mix(c, k2, on);
    }
  }
  float heart = smoothstep(.06, .0, far); return mix(c, C[6], heart * .8);
}""",
    ),
    SceneId.PAPER to LiveScene(
        ink(6, 58, -18, 14, 62, -10, 25, 64, 0, 40, 68, 14, 58, 72, 46, 90, 40, 14, 34, 66, -50),
        ink(62, 60, -10, 72, 62, -4, 80, 64, 0, 87, 62, 12, 84, 68, 46, 97, 34, 14, 76, 64, -48),
        LIGHT + """
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(C[3], C[4], D * .4);
  for (int i = 0; i < 8; i++) { // sheets cut in waves, the near ones deepest in colour
    float f = float(i), k = f / 7.;
    float s = p.y + p.x * (.55 - k * .25), cut = 1.18 - f * .165 + .085 * sin(p.x * (4.2 - k) + f * 2.3) + .04 * sin(p.x * 9. + f * 5.) + .06 * (noise(vec2(p.x * 2. + f * 9., f)) - .5);
    float d = s - cut;
    c = dim(c, .55 * smoothstep(.075, .0, d) * smoothstep(-.01, .0, d));
    vec3 sheet = k < .5 ? mix(C[3], C[2], k * 2.) : mix(C[2], C[1], k * 2. - 1.);
    if (i == 2) sheet = C[4]; if (i == 5) sheet = C[6];
    sheet *= 1. + .05 * (noise(p * 320.) - .5) + .04 * (noise(p * vec2(60., 420.)) - .5); // its fibres
    sheet = lay(sheet, C[5], .3 * smoothstep(-.005, -.001, d) + .1 * smoothstep(-.2, .0, d));
    c = mix(c, sheet, smoothstep(.0012, -.0012, d));
  }
  return c;
}""",
    ),
    SceneId.GLOW to LiveScene(
        ink(5, 60, -18, 14, 66, -10, 30, 72, 0, 50, 80, 16, 60, 80, 46, 88, 50, 40, 42, 76, -52),
        ink(66, 66, -8, 76, 68, -4, 82, 70, 0, 74, 74, 14, 82, 74, 46, 95, 50, 40, 76, 72, -50),
        """
float blob(vec2 p, vec2 at, vec2 r) { vec2 d = (p - at) / r; return exp(-dot(d, d)); }
vec3 scene(vec2 uv, vec2 p) {
  vec2 q = p + .16 * vec2(sin(p.y * 4.2 + 1.), cos(p.x * 5. + 2.)) + .1 * (vec2(clouds(p * 1.6, 3), clouds(p * 1.6 + 9., 3)) - .5);
  vec3 c = mix(C[0], C[1], uv.y); c = mix(c, C[1], D * .8);
  c = mix(c, C[6], blob(q, vec2(-.28, .84), vec2(.4, .3)) * .95);
  c = mix(c, C[3], blob(q, vec2(.3, .62), vec2(.36, .27)) * .95);
  c = mix(c, C[2], blob(q, vec2(-.2, .44), vec2(.4, .22)) * .9);
  c = mix(c, C[4], blob(q, vec2(-.16, .16), vec2(.32, .2)) * .95);
  c = mix(c, C[5], blob(q, vec2(.2, .3), vec2(.16, .1)) * .4);
  return c + (hash(gl_FragCoord.xy * .5) - .5) * .045; // grain, like a printed poster
}""",
    ),
    SceneId.FLUTES to LiveScene(
        ink(5, 58, -18, 13, 62, -10, 28, 68, 0, 48, 76, 14, 60, 78, 46, 92, 44, 30, 40, 72, -50),
        ink(64, 62, -8, 75, 64, -4, 82, 66, 0, 72, 70, 12, 82, 70, 46, 97, 40, 30, 76, 68, -50),
        """
vec3 behind(vec2 p) {
  vec2 q = p + .2 * vec2(sin(p.y * 3.1 + .6), sin(p.x * 4. + 2.));
  vec3 c = mix(C[0], C[1], smoothstep(.0, 1., p.y)); c = mix(c, C[1], D * .7);
  float a = q.y - .5 + q.x * .9; c = mix(c, C[3], exp(-pow(a * 4.6, 2.))); c = mix(c, C[4], exp(-pow((a + .17) * 8., 2.)) * .95);
  c = mix(c, C[6], exp(-pow((a - .3) * 5.4, 2.)) * .85); return lay(c, C[5], exp(-pow((a - .03) * 16., 2.)) * .45);
}
vec3 scene(vec2 uv, vec2 p) { // seen through tall ribbed glass
  float many = 17., x = fract(p.x * many) - .5; vec2 bent = vec2(p.x + x * .3, p.y + x * x * .05);
  vec3 c = behind(bent);
  c = mix(c, c * mix(.55, .84, D), smoothstep(.25, .5, x)); 
  return lay(c, C[5], .2 * smoothstep(-.34, -.46, x) + .07 * smoothstep(.2, .0, abs(x + .12)));
}""",
    ),
)
