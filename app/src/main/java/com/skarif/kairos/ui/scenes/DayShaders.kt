package com.skarif.kairos.ui.scenes

import com.skarif.kairos.data.SceneId

/*
 * The live wallpapers by day, for the light theme: the same places with the sun up, not the night in pale colours.
 * In the colours of a real day, with a hint of the album's: a sea or a meadow all in pink did not look like daylight.
 * C: 0 the top of the sky, 1 its middle, 2 the horizon, 3 land or water, 4 sunlight, 5 almost white, 6 what stands darkest.
 */
private const val SKY = """
// Heaps of cloud: how much there is (x), and how lit it is (y).
vec2 heap(vec2 p, float cover) {
  vec2 q = p + vec2(T * .045, T * .006); float a = clouds(q, 5), b = clouds(q + vec2(.12, -.16), 4);
  return vec2(smoothstep(cover, cover + .16, a), clamp(.62 + (a - b) * 3.2, 0., 1.));
}
vec3 air(vec2 p, float low) { float y = clamp((p.y - low) / (1. - low), 0., 1.); return mix(mix(C[2], C[1], smoothstep(0., .42, y)), C[0], smoothstep(.35, 1., y)); }
vec3 sun(vec3 c, vec2 p, vec2 at, float r) {
  // No hard edge, that is what a moon has: it is too bright to look into, with soft rays that turn slowly.
  vec2 q = p - at; float d = length(q), a = atan(q.y, q.x), ray = .5 + .3 * sin(a * 7. + T * .05) + .2 * sin(a * 12. - T * .07 + 2.);
  c = mix(c, mix(C[4], C[5], .5), clamp(.62 * exp(-d * 4.) + .2 * ray * exp(-d * 3.6), 0., 1.));
  return mix(c, C[5], clamp(1.25 * exp(-pow(d / (r * 1.12), 3.)) + .5 * exp(-d * 11.) * (.75 + .5 * ray), 0., 1.));
}
// Shadows of clouds passing over the land: wide and slow, so they are seen to move under the blur too.
vec3 passing(vec3 c, vec2 p) { return c * mix(vec3(1), vec3(.78, .85, .94), smoothstep(.42, .62, clouds(p * vec2(1.2, 2.) + vec2(T * .07, 3.), 3))); }
vec3 cloud(vec3 c, vec2 k, float much) { return mix(c, mix(mix(C[1], C[2], .55), C[5], k.y), k.x * much); }
"""

/** The light theme's own picture of a scene; the others only change their colours. */
internal val DAY: Map<SceneId, LiveScene> = mapOf(
    SceneId.MEADOW to MEADOW_DAY,
    SceneId.AURORA to day(real(0x2F8BE0, 0x6DB8F0, 0xBFE2F5, 0x46A05C, 0xFFE7A8, 0xFFFFFF, 0x2B6E50), ink(60, 72, -8, 72, 74, -4, 87, 66, 4, 56, 48, 8, 82, 88, 46, 97, 40, 10, 38, 46, -6),
        """
const float SHORE = .3;
float peaks(float x, float seed) { float v = 0., a = .5; for (int i = 0; i < 5; i++) { v += a * (1. - abs(noise(vec2(x, seed)) * 2. - 1.)); x = x * 2.1 + 3.7; a *= .46; } return v; }
float fir(vec2 p, float at, float high, float seed) {
  float y = p.y / high; if (y < 0. || y > 1. || abs(p.x - at) > .36 * high) return 0.;
  float tier = fract(y * 7.), wide = (1. - y) * .25 * (.42 + .75 * (1. - tier)) + .006 + (noise(vec2(p.x * 90. + seed, p.y * 160.)) - .5) * .05 * (1. - y);
  return smoothstep(.012, -.008, abs(p.x - at + .004 * y * sin(T * 1.1 + seed)) / high - wide);
}
vec3 view(vec2 p) {
  vec2 at = vec2(-.24 * IN, .84); vec3 c = C[3];
  // Only what is seen is worked out, not what a nearer mountain covers.
  float tops[3]; for (int i = 0; i < 3; i++) { float f = float(i); tops[i] = p.y > .59 ? 0. : SHORE + (.46 - f * .15) * (peaks(p.x * (1.5 + f * .7) + 4. + f * 9., 2. + f * 3.) - .3); }
  if (p.y > max(tops[0], max(tops[1], tops[2])) - .0015) { c = sun(air(p, SHORE), p, at, .052); if (p.y > .4) c = cloud(c, heap(p * vec2(1.7, 3.4) + 2., .56), .85 * smoothstep(.4, .62, p.y)); }
  for (int i = 0; i < 3; i++) {
    if (p.y > tops[i] + .0015 || i == 0 && p.y < max(tops[1], tops[2]) - .0015 || i == 1 && p.y < tops[2] - .0015) continue;
    float f = float(i), s = 2. + f * 3., k = .46 - f * .15;
    float top = tops[i], on = smoothstep(top + .0015, top - .0015, p.y), deep = max(top - p.y, 0.);
    // Folds run down from the ridge to both sides; the side towards the sun is lit.
    float fold = peaks((p.x + deep * .55) * (3.2 + f) + 2., s + 1.) - peaks((p.x - deep * .75) * (3.6 + f) + 7., s + 2.);
    float lit = clamp(.5 + fold * 1.5 + (noise(p * vec2(60., 44.) + f * 9.) - .5) * .5, 0., 1.), high = (p.y - SHORE) / k;
    vec3 rock = mix(mix(C[3], C[6], .45), mix(C[3], C[4], .35), lit); rock = mix(rock, C[1], .62 - f * .27);
    if (i < 2) rock = mix(rock, mix(C[1], C[5], .35 + .65 * lit), smoothstep(.2, .3, high + (noise(p * vec2(26., 40.)) - .5) * .26 - deep * .3)); // snow up there
    rock = mix(rock, C[2], .5 * smoothstep(.1, 0., p.y - SHORE) * (1. - f * .35)); c = mix(c, passing(rock, p + f), on);
  }
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  float d = SHORE - p.y; vec3 c;
  if (d < 0.) c = view(p);
  else {
    float r = noise(vec2(p.x * 9. / (d + .12), 1. / (d + .06) * 3. + T * 1.1)) - .5;
    c = mix(view(vec2(p.x + r * .05 * d, SHORE + d * 1.6 + r * .1 * (d + .04))), mix(C[0], C[3], .35), .22 + d * .5);
    c = mix(c, C[5], .75 * smoothstep(.72, .9, noise(vec2(p.x * 30., d * 170. + T * 1.8))) * smoothstep(.34, .0, abs(p.x + .24 * IN)) * (1. - d * 2.));
    c = mix(c, C[5], .4 * smoothstep(.006, 0., d));
  }
  float side = R.x / R.y * .5, k = .35 + .65 * IN, grain = .1 * noise(p * 90.);
  for (int i = 0; i < 5; i++) {
    float f = float(i), h = hash(vec2(f, 3.)), l = -side + (f * .085 + h * .03) * k, hl = (.5 - f * .095 + h * .05) * k, r = side - (f * .075 + h * .04) * k, hr = (.42 - f * .075 + h * .06) * k;
    vec3 green = mix(C[6], C[3], .1 + f * .1);
    c = mix(c, mix(green, C[4], .3 * smoothstep(-.004, .03, p.x - l) + grain), fir(p, l, hl, f)); c = mix(c, mix(green, C[4], .22 * smoothstep(.01, .04, p.x - r) + grain), fir(p, r, hr, f + 9.));
  }
  return c;
}"""),
    SceneId.OCEAN to day(real(0x2A88E2, 0x68BCF1, 0xBCE6F2, 0x15A3BA, 0xFFE3A4, 0xFFFFFF, 0x17749B), ink(58, 76, -8, 72, 76, -4, 88, 66, 8, 54, 72, 6, 84, 90, 46, 98, 40, 14, 44, 62, -10),
        """
const float HOR = .46;
vec3 scene(vec2 uv, vec2 p) {
  vec2 at = vec2(.2 * IN, .8); vec3 c;
  if (p.y > HOR) {
    c = sun(air(p, HOR), p, at, .058);
    c = cloud(c, heap(p * vec2(1.6, 3.2) + 7., .54), .85 * smoothstep(.52, .66, p.y));
    vec2 bank = heap(p * vec2(3.4, 5.) + 21., .36 + (p.y - HOR) * 3.4); c = cloud(c, bank, .95); // heaped up far out
    float x = p.x + .32 * IN, land = HOR + .028 * exp(-pow(x * 7., 2.)) * (.7 + .6 * noise(vec2(p.x * 26., 2.)));
    c = mix(c, mix(C[3], C[1], .45), smoothstep(land + .0015, land - .0015, p.y));
  } else {
    float d = HOR - p.y, z = .05 / (d + .012); vec2 q = vec2(p.x * z * 14., z * 34. + T * .8);
    float wave = noise(q) * .6 + noise(q * vec2(2.3, 1.9) + 5. - T * .6) * .4, near = smoothstep(.02, .42, d);
    c = mix(mix(C[1], C[2], .25), C[3], smoothstep(0., .2, d)); c = mix(c, mix(C[2], C[1], .5), near * near * .3); c = passing(c, p); // shallow and pale at the beach
    c = mix(c, mix(C[3], C[6], .5), .4 * smoothstep(.52, .2, wave) * (1. - near * .5));
    c = mix(c, C[5], .3 * smoothstep(.62, .85, wave));
    c = mix(c, mix(C[4], C[5], .7), smoothstep(.6, .8, noise(q * vec2(1.6, 2.6) + T * .9)) * exp(-abs(p.x - at.x) * (9. - d * 10.)) * .95);
    for (int i = 0; i < 3; i++) { // breakers, and the sand
      float f = float(i), line = .07 + f * .066 + .012 * sin(p.x * 6. + f * 2.) + .026 * sin(T * .8 + f * 2.1) + .02 * noise(vec2(p.x * 7., f + T * .06)), k = line - p.y;
      c = mix(c, C[5], (.95 - f * .28) * smoothstep(-.002, .0015, k) * smoothstep(.02 + .02 * noise(vec2(p.x * 24., f * 7. + T * .3)), .0, k));
      if (i == 0) { vec3 sand = mix(mix(C[4], C[5], .45), C[4], .3 * noise(p * vec2(30., 60.)) + .15 * hash(floor(p * 400.))); c = mix(c, mix(sand * .93, sand, smoothstep(.02, .05, k)), smoothstep(.012, .02, k)); }
    }
  }
  vec2 b = (p - vec2(-.1 * IN + .12 * sin(T * .09), HOR - .02 + .0015 * sin(T * .9))) / .05; b.x += b.y * .03 * sin(T * .8); // a boat, sailing
  float hull = step(-.22, b.y) * step(b.y, .0) * step(abs(b.x), .62 + b.y * .7), main = step(.08, b.y) * step(0.03, b.x) * step(b.x, (1.75 - b.y) * .42), jib = step(.08, b.y) * step(b.x, -.03) * step(-b.x, (1.45 - b.y) * .36);
  c = mix(c, C[6], hull); c = mix(c, C[5], main); return mix(c, mix(C[4], C[5], .3), jib);
}"""),
    SceneId.NEBULA to day(real(0x2B7BD6, 0x6CA9EC, 0xFFB594, 0x9C8FE0, 0xFFC46B, 0xFFF3E0, 0x6A74CC), ink(56, 78, -10, 68, 78, -4, 86, 68, 6, 74, 70, 6, 84, 90, 46, 98, 40, 14, 62, 60, -14),
        """
vec3 scene(vec2 uv, vec2 p) { // high up, over a sea of cloud
  vec2 at = vec2(.16 * IN, .74); vec3 c = C[2];
  // From the nearest bank back to the first that fills this spot: what lies behind that one is not worked out.
  float tops[6]; int back = -1;
  for (int i = 5; i >= 0; i--) {
    float f = float(i), k = f / 5., x = p.x * (6.4 - f * .85) + f * 7.3 + T * (.05 + .05 * f); tops[i] = 0.;
    if (p.y > .64 - f * .115 + (.055 + .06 * k) * .92) continue;
    float heapy = 0., a = .5, s = x; for (int j = 0; j < 4; j++) { heapy += a * abs(sin(s + 2. * noise(vec2(s * .6, f + T * .06)))); s = s * 2.1 + 1.7; a *= .48; }
    tops[i] = .56 - f * .115 + (.055 + .06 * k) * heapy + .05 * noise(vec2(x * .35, f * 4.));
    if (tops[i] - p.y > .032) { back = i; break; }
  }
  if (back < 0) { c = sun(air(p, .3), p, at, .05); if (p.y > .62) c = cloud(c, heap(p * vec2(1.3, 5.5) + 3., .55), .5 * smoothstep(.62, .8, p.y)); }
  for (int i = max(back, 0); i < 6; i++) {
    if (tops[i] - p.y < -.024) continue;
    float f = float(i), k = f / 5., big = 6.4 - f * .85, x = p.x * big + f * 7.3 + T * (.05 + .05 * f);
    float deep = tops[i] - p.y;
    float puff = clouds(vec2(x, p.y * big * 1.3) * 1.5 + f * 3., 4), lit = clamp(1.05 - deep * (6.5 - 2.5 * k) + (puff - .5) * 1.5, 0., 1.);
    vec3 body = mix(mix(C[6], C[3], .35 + .3 * k), mix(C[2], C[5], .3), lit); body = mix(body, C[4], .5 * smoothstep(.03, .0, deep) * exp(-abs(p.x - at.x) * 2.4) + .12 * lit);
    c = mix(c, mix(body, C[2], .4 * (1. - k)), smoothstep(-.004 - .006 * k, .006 + .01 * k, deep + (puff - .5) * .03));
  }
  for (int i = 0; i < 5; i++) { // birds
    float f = float(i); vec2 b = (p - vec2(mod(T * .022 + .3, 1.2) - .6 + f * .034 * (mod(f, 2.) * 2. - 1.), .66 + f * .012)) / .014;
    float wing = abs(b.y - (.35 + .3 * sin(T * 4. + f * 2.)) * (abs(b.x) - .5 * b.x * b.x)); c = mix(c, C[6] * .7, smoothstep(.16, .06, wing) * step(abs(b.x), 1.));
  }
  return c;
}"""),
    SceneId.GLASS to day(real(0x55AEEA, 0x97D3EE, 0xCDEBBE, 0x55B263, 0xFFE084, 0xFFFFFF, 0x37875C), ink(62, 72, -8, 74, 72, -4, 88, 64, 6, 60, 62, 8, 82, 90, 46, 98, 40, 14, 50, 58, -8),
        """
// A garden behind the glass, out of focus, while the sun shines through the rain.
vec3 garden(vec2 p, float sharp) {
  vec3 c = mix(C[2], C[1], smoothstep(.42, .95, p.y)); c = mix(c, mix(C[4], C[5], .55), .85 * exp(-dot(p - vec2(-.12, .86), p - vec2(-.12, .86)) * 14.));
  float soft = mix(.12, .04, sharp), hedge = .4 + .08 * sin(p.x * 5. + 1.) + .05 * sin(p.x * 12.);
  c = mix(c, mix(C[3], C[1], .25), smoothstep(hedge + soft, hedge - soft, p.y)); c = mix(c, mix(C[6], C[3], .45), smoothstep(hedge - .12 + soft, hedge - .12 - soft, p.y) * .85); c = mix(c, mix(C[3], C[4], .4), smoothstep(.14 + soft, .14 - soft, p.y) * .7);
  for (int i = 0; i < 4; i++) {
    float f = float(i), many = 2.4 + f * 1.9; vec2 q = p * many + vec2(f * 13.1 + .5 * sin(T * .16 + f * 2.), f * 5.3), id = floor(q), h = hash2(id + f * 31.); float high = (id.y + .5 - f * 5.3) / many, r = .16 + .22 * h.y;
    if (h.x < .34 + smoothstep(.45, .7, high) * .5) continue;
    float d = length(fract(q) - (r + (1. - 2. * r) * hash2(id + 7.))), disc = smoothstep(r, r - mix(.1, .03, sharp), d), kind = hash(id + 3.);
    c = mix(c, kind < .45 ? C[4] : kind < .75 ? C[5] : mix(C[3], C[2], .5), disc * (.22 + .4 * h.x) * (.9 + .1 * sin(T * .7 + h.y * 50.)));
  }
  return c;
}
vec3 beads(vec2 p, float many, float seed) {
  vec2 q = p * many, id = floor(q), h = hash2(id + seed), at = fract(q) - .5 - (h - .5) * .8;
  float life = fract(T * .03 * (.5 + h.x) + h.y), r = (.06 + .2 * h.x * h.x) * smoothstep(0., .1, life) * smoothstep(1., .75, life), d = length(at * vec2(1., .88));
  return hash(id + seed + 5.) < .5 ? vec3(0) : vec3(at / max(r, .01), 1.) * smoothstep(r, r * .78, d);
}
vec3 runner(vec2 p, float many, float seed) {
  float col = floor(p.x * many), h = hash(vec2(col, seed)), h2 = hash(vec2(col, seed + 9.)); if (h2 < .35) return vec3(0);
  float x = (fract(p.x * many) - .5) - (h - .5) * .5 - .1 * sin(p.y * 17. + h * 30.) * h2, turn = fract(T * (.07 + .08 * h2) + h * 9.), y = 1.15 - 1.4 * (turn + .035 * sin(turn * 40.)), dy = (p.y - y) * many;
  float r = .13 + .09 * h, d = length(vec2(x, dy * (dy > 0. ? .62 : .95))); vec3 w = vec3(vec2(x, dy * .8) / r, 1.) * smoothstep(r, r * .8, d);
  float up = clamp(dy / (many * .5), 0., 1.); if (dy > 0. && up < 1.) w.z = max(w.z, .3 * smoothstep(r * .7, 0., abs(x)) * (1. - up));
  return w;
}
vec3 scene(vec2 uv, vec2 p) {
  vec3 w = runner(p, 7., 1.); if (w.z < .5) w += runner(p + 3.3, 11., 4.) * (1. - w.z); if (w.z < .5) w += beads(p, 13., 2.) * (1. - w.z); if (w.z < .5) w += beads(p + 1.7, 27., 8.) * (1. - w.z);
  float wet = clamp(w.z, 0., 1.); vec2 n = clamp(w.xy, -1., 1.); vec3 c = garden(p, 0.), drop = garden(p - n * .3, 1.);
  drop = mix(drop, C[6], .32 * smoothstep(.55, 1., length(n)) * smoothstep(-.6, .5, n.y)); drop = mix(drop, C[5], .55 * smoothstep(.2, .9, -n.y) * smoothstep(1., .5, length(n)));
  c = mix(c, drop, wet); return mix(c, C[5], smoothstep(.4, .15, length(n - vec2(-.36, .46))) * step(.6, wet));
}"""),
    SceneId.SNOW to day(real(0x2E86DC, 0x74B6EE, 0xF6D9A8, 0x9CC760, 0xF5B443, 0xFFF6E4, 0xC4562B), ink(60, 74, -8, 73, 72, -4, 88, 62, 6, 62, 60, 0, 84, 90, 46, 98, 36, 10, 36, 46, -6),
        """
float hill(float x, float f) { return noise(vec2(x * 1.4 + f * 7., f * 3.)) * .7 + noise(vec2(x * 3.7 + f * 11., 5.)) * .3; }
vec3 firs(vec3 c, vec2 p, float f, float many, float tall, float base, float rise) {
  if (p.y < base - .012 || p.y > base + rise + 1.15 * tall) return c;
  for (int j = -1; j <= 1; j++) {
    float id = floor(p.x * many) + float(j), h = hash(vec2(id, f)), h2 = hash(vec2(id, f + 4.)), at = (id + .5 + (h2 - .5) * .7) / many;
    if (h < .4 || abs(at + .05) < f * .3 * IN || abs(p.x - at) > .45 * tall) continue;
    float high = tall * (.5 + .65 * h2), foot = base + rise * hill(at, f) - .012, y = (p.y - foot) / high, x = (p.x - at) / high;
    if (y < 0. || y > 1.) continue;
    float tier = fract(y * (5. + 3. * h)), wide = (1. - y) * .27 * (.5 + .7 * (1. - tier)) + .004 + (noise(p * many * 12.) - .5) * .07 * (1. - y), d = abs(x) - wide;
    float lit = smoothstep(-.1, -.02, d) * smoothstep(.95, .3, tier) + .5 * smoothstep(.0, .1, -x) * smoothstep(.5, .2, tier);
    vec3 leaves = h2 < .35 ? C[6] : h2 < .7 ? mix(C[4], C[6], .4) : mix(C[3], C[0], .22); // red, amber, and a fir that stays green
    c = mix(c, mix(leaves * .92, mix(leaves, C[4], .45), clamp(lit, 0., 1.)), smoothstep(.014, -.008, d));
  }
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  // Only what is seen is worked out: whatever a nearer hill covers is left alone. It lagged when all of it was.
  float tops[3]; for (int i = 0; i < 3; i++) { float f = float(i); tops[i] = p.y > .63 ? 0. : .33 - f * .15 + (.13 + f * .02) * hill(p.x, f); }
  vec2 at = vec2(.24 * IN, .77); vec3 c = C[3];
  if (p.y > max(tops[0], max(tops[1], tops[2])) - .002) {
  c = sun(air(p, .4), p, at, .05);
  if (p.y > .52) c = cloud(c, heap(p * vec2(1.4, 4.2) + 11., .55), .75 * smoothstep(.52, .68, p.y));
  if (p.y < .63) for (int i = 0; i < 2; i++) {
    float f = float(i), v = 0., a = .5, x = p.x * (1.5 + f) + 3. + f * 7.; for (int k = 0; k < 5; k++) { v += a * (1. - abs(noise(vec2(x, f * 5. + 2.)) * 2. - 1.)); x = x * 2.1 + 3.7; a *= .46; }
    float top = .4 + (.22 - f * .07) * v * (.5 + .6 * noise(vec2(p.x * 1.6 + f * 3., 4.))), lit = smoothstep(.35, .65, noise(vec2(p.x * 26. + p.y * 30., p.y * 9. + f * 4.)));
    c = mix(c, mix(mix(C[1], C[0], .45), mix(C[1], C[2], .45), lit * .8 + .1), smoothstep(top + .002, top - .002, p.y) * (.75 + f * .15));
  }
  }
  if (p.y < .63) for (int i = 0; i < 3; i++) {
    if (i == 0 && p.y < max(tops[1], tops[2]) - .002 || i == 1 && p.y < tops[2] - .002) continue;
    float f = float(i), base = .33 - f * .15, rise = .13 + f * .02, top = tops[i], deep = top - p.y, near = f * .5;
    c = firs(c, p, f, 15. - f * 5.2, .13 + f * .1, base, rise);
    float slope = (hill(p.x + .02, f) - hill(p.x - .02, f)) * 9., lit = clamp(.75 - slope * .8 - deep * 1.6 + (noise(vec2(p.x * 5. + f * 9., p.y * 16.)) - .5) * .5, 0., 1.);
    vec3 grass = mix(mix(C[3], C[0], .3), mix(C[3], C[4], .3 + .25 * f * .5), lit); grass = mix(grass, C[1], .3 - f * .15); // a meadow, cooler where the sun does not reach
    float bars = noise(vec2((p.x + deep * 1.9) * (22. - f * 7.), f * 5.)); grass = mix(grass, mix(C[3], C[0], .35), .45 * smoothstep(.56, .7, bars) * smoothstep(.0, .03, deep) * smoothstep(.24, .05, deep)); // long shadows of the trees
    c = mix(c, passing(grass, p + f), smoothstep(top + .002, top - .002, p.y));
    if (i == 1) {
      vec2 q = (p - vec2(-.42 * IN, base + rise * hill(-.42 * IN, f) - .008)) / .088;
      float wall = step(abs(q.x), .62) * step(-.1, q.y) * step(q.y, .56), roof = step(abs(q.x), .86 * (1.12 - q.y) / .6) * step(.5, q.y), chimney = step(abs(q.x - .36), .09) * step(.6, q.y) * step(q.y, 1.2);
      c = mix(c, mix(C[4] * .82, C[6], .35 * step(.5, fract(q.y * 6.)) * .5 + .25 * step(q.x, 0.)), max(wall, chimney)); c = mix(c, mix(C[6], C[6] * .8, step(q.x, 0.)), max(roof, step(abs(q.x - .36), .12) * step(1.16, q.y) * step(q.y, 1.25)));
      c = mix(c, mix(C[0], C[5], .3), step(abs(abs(q.x) - .3), .13) * step(abs(q.y - .26), .13) * (1. - .8 * step(abs(abs(q.x) - .3), .015)));
      float up = q.y - 1.25, drift = .36 + up * .22 + .22 * up * (noise(vec2(up * 1.1 - T * .7, 3.)) - .4);
      c = mix(c, C[5], step(0., up) * smoothstep(3., 0., up) * smoothstep(.1 + up * .13, 0., abs(q.x - drift)) * .6);
    }
  }
  for (int i = 0; i < 3; i++) { // leaves coming down
    float f = float(i), many = 15. - f * 4.; vec2 q = p * many + vec2(.5 * sin(T * .5 + p.y * 5. + f * 2.) + f * 3., T * (.5 + .25 * f)), id = floor(q), h = hash2(id + f * 17.);
    vec2 l = fract(q) - .25 - .5 * h; float turn = T * (1. + h.x) + h.y * 6.; l = vec2(l.x * cos(turn) - l.y * sin(turn), l.x * sin(turn) + l.y * cos(turn));
    c = mix(c, h.y < .5 ? C[4] : C[6], step(.45, h.x) * smoothstep(1., .75, length(l / vec2(.1, .045 + .025 * abs(sin(turn * 1.3))))));
  }
  return c;
}"""),
)

/** How much of the album is in a real day's colours; more of it turns a blue sky grey. */
internal const val ALBUM_HINT = 0.1f

private fun real(vararg rgb: Int) = rgb.map { it or (0xFF shl 24) }
private fun day(real: List<Int>, inks: List<Triple<Float, Float, Float>>, code: String) = LiveScene(inks, inks, SKY + code, real)
