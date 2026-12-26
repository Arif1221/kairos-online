package com.skarif.kairos.ui.scenes

import com.skarif.kairos.R

/**
 * A photo that moves: flowers and grass in the wind, clouds that drift, a sun that breathes. And what no other scene has: a stave in the wind with flowers
 * for notes, and fireflies in the evening. Each file holds the photo in its left
 * two thirds; right of it the sky alone, and under that a map. As it was taken in Zen, an evening in the dark theme; [MEADOW_DAY] is a sunny print of it.
 */
// Lazy: [LIVE] and [DAY] name these while their own files load, and made at once one of them would still be empty then.
internal val MEADOW by lazy { meadow(R.drawable.scene_meadow) }
internal val MEADOW_DAY by lazy { meadow(R.drawable.scene_meadow_day) }

private fun meadow(photo: Int) = LiveScene(
    // Only for a phone whose chip can't draw it: a wash from sky to grass.
    ink(34, 60, 0, 48, 55, 0, 60, 50, 40, 16, 40, 0, 60, 50, 40, 90, 20, 0, 40, 50, 0),
    ink(70, 70, 0, 80, 60, 0, 88, 50, 40, 74, 50, 0, 80, 50, 40, 97, 20, 0, 70, 50, 0),
    """
uniform highp sampler2D P; // the picture | the sky alone over a map: red in front of the sky, green how far it sways, blue petals
const vec2 WIND = vec2(.82, -.36);
vec3 whole(vec2 q) { q = clamp(q, .003, .997); return texture(P, vec2(q.x / 1.5, q.y)).rgb; }
vec3 air(vec2 q) { q = clamp(q, .006, .994); return texture(P, vec2((2. + q.x) / 3., q.y * .5)).rgb; }
vec3 map(vec2 q) { q = clamp(q, .006, .994); return texture(P, vec2((2. + q.x) / 3., .5 + q.y * .5)).rgb; }
vec3 drift(vec2 q, float at) { // moves on, and starts again unseen while the other half of it shows
  float k = fract(at); return air(q - vec2(.12, -.035) * (k - .5)) * (1. - abs(2. * k - 1.));
}
// The wind carries the music: a stave of five fine threads crosses the sky, and flowers from the hill are its notes.
float airway(float x) { return mix(.375 - .07 * x, .345 - .19 * x, A) + // in Zen it keeps clear of the clock
  .030 * sin(x * 6.3 - T * .45) + .012 * sin(x * 13. - T * .8 + 1.); }
float gap(float x) { return .0135 * (1. + .28 * sin(x * 4. - T * .33)); }
vec3 stave(vec3 c, vec2 q) {
  float mid = airway(q.x), wide = gap(q.x), v = (q.y - mid) / wide; if (abs(v) > 8.) return c;
  float there = smoothstep(.22, .55, noise(vec2(q.x * 2.1 - T * .22, 3.))), thread = abs(fract(v) - .5); thread = abs(.5 - thread) * wide; // to the nearest of the five
  float steep = (airway(q.x + .01) - airway(q.x)) / .005625, soft = 1. / R.y; thread /= sqrt(1. + steep * steep);
  float lines = smoothstep(2.6, 2.4, abs(v)) * (smoothstep(.0007 + soft, max(.0007 - soft, 0.), thread) * .75 + smoothstep(.006, .0, thread) * .16);
  c = mix(c, vec3(1., .97, .88), lines * (.35 + .65 * there) * (.8 + .2 * L));
  for (int i = -1; i <= 1; i++) {
    float u = q.x * 4.2 - T * .16, id = floor(u) + float(i), h = hash(vec2(id, 5.)), h2 = hash(vec2(id, 9.)); if (h2 < .18) continue; // a rest
    float x = (id + .5 + (h - .5) * .4 + T * .16) / 4.2, on = floor(h * 4.99) - 2.; vec2 e = (q - vec2(x, airway(x) + on * gap(x) - .006 * K * h2)) * vec2(.5625, 1.);
    float tilt = .22 * sin(T * .9 + id * 2.); e = mat2(cos(tilt), sin(tilt), -sin(tilt), cos(tilt)) * e;
    vec2 s = e - vec2(.0125, -.058); float stem = smoothstep(.0021, .0009, abs(e.x - .0125)) * step(-.058, e.y) * step(e.y, .0); // the stalk goes up, as on a note
    float flag = smoothstep(1., .75, length(vec2(s.x - .011 - s.y * .25, s.y - .010 - s.x * .55) / vec2(.0125, .0048)));
    c = mix(c, mix(vec3(.30, .50, .27), vec3(.66, .80, .42), clamp(-e.y * 14. + flag * (.3 - s.x * 14.), 0., 1.)), max(stem, flag) * .92);
    float d = length(e), a = atan(e.y, e.x) + T * .3 * (h - .5), petal = .0165 * (.70 + .30 * abs(cos(a * 4.5 + h * 6.))); // nine petals
    vec3 bloom = h2 < .62 ? mix(vec3(.25, .34, .90), vec3(.58, .67, 1.), smoothstep(.003, .015, d)) : mix(vec3(.80, .86, .96), vec3(1.), smoothstep(.003, .015, d));
    c = mix(c, bloom, smoothstep(petal + .0012, petal - .0012, d)); c = mix(c, vec3(1., .80, .30), smoothstep(.0056, .0040, d));
  }
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  float wide = R.x / R.y / .5625;
  vec2 q = vec2(.48, .5) + (uv - .5) * min(vec2(wide, 1. / wide), 1.) * .93; q.y = 1. - q.y;
  vec2 hand = .007 * vec2(sin(T * .31), .6 * sin(T * .43 + 1.)); // held in a hand
  // wind comes in gusts that run up the hill
  float along = dot(q, vec2(.8, -1.)), gust = smoothstep(.2, .8, noise(vec2(along * 1.6 - T * .42, T * .07))), way = noise(q * vec2(5., 8.)) * 5.;
  float bend = map(q + hand).g, near = .55 + q.y * .8;
  vec2 g = q + hand * (.4 + near);
  g -= WIND * bend * near * (.018 * gust + (.009 + .014 * gust) * sin(T * 1.9 - along * 7. + way));
  g += vec2(.36, .46) * bend * .010 * sin(T * 1.3 + way * 1.7);
  g -= WIND * (1. - bend) * (.0024 + .0042 * gust) * sin(T * 3.1 - along * 24. + noise(q * vec2(34., 20.)) * 6.) * smoothstep(.3, .5, q.y);
  vec3 m = map(g), hill = whole(g);
  hill *= mix(.88 + .34 * gust * (.4 + m.b), .93 + .13 * gust, D); // light runs over the hill with it
  // sky
  vec2 s = q + hand * .4; s += .016 * (vec2(noise(s * 6. + T * .16), noise(s * 6. + 30. - T * .13)) - .5) * smoothstep(.62, .3, s.y);
  float at = T / 11.; vec3 sky = drift(s, at) + drift(s, at + .5);
  vec3 dust = max(whole(q) - air(q) - .03, 0.) * smoothstep(.55, .4, q.y); // the scratches of the film come and go
  sky += dust * (.25 + 1.3 * smoothstep(.35, .7, noise(q * vec2(6., 9.) + floor(T * 3.) * 7.3)));
  bool dusk = A > .5 && D < .5; if (!dusk) sky = stave(sky, q + hand * .55);
  vec3 c = mix(sky, hill * (1. + .22 * K * m.b), m.r);
  // the sun breathes, a little with the music, and its rays turn
  vec2 d = (q - vec2(-.02, .47)) * vec2(.5625, 1.); float far = length(d), turn = atan(d.y, d.x);
  float rays = noise(vec2(turn * 5. + T * .09, T * .12)) * noise(vec2(turn * 11. - T * .07, 4.));
  c += vec3(1., .74, .46) * (exp(-far * 5.) * (.1 + .07 * sin(T * .6) + L * .16 + K * .08) + rays * exp(-far * 2.4) * .42) * (1. - D * .65);
  // petals in the wind
  for (int i = 0; i < 3; i++) {
    float f = float(i), many = 6.5 - f * 1.6; vec2 x = q * vec2(.5625, 1.) * many + f * 9.; x -= vec2(.75, -.3) * T * (.5 + .12 * f) + .1 * sin(T * .7 + x.yx * 3. + f);
    vec2 id = floor(x), h = hash2(id + f * 31.), l = fract(x) - .22 - .56 * h; float a = h.y * 6. + T * (.8 + h.x); vec2 r = vec2(l.x * .87 - l.y * .5, l.x * .5 + l.y * .87);
    r.y += r.x * r.x * 5. * cos(a); float along = clamp(r.x / .066, -1., 1.); // curled, broad at one end, and it turns over
    float leaf = smoothstep(1., .55, length(r / vec2(.066, (.010 + .020 * abs(sin(a))) * (1. + .45 * along)))) * step(.7, h.x);
    c = mix(c, (h.y < .5 ? mix(vec3(.24, .33, .86), vec3(.62, .70, 1.), .5 + .5 * along) : mix(vec3(.70, .76, .92), vec3(1., .98, .94), .5 + .5 * along)) * (.82 + .18 * sin(a)), leaf * (.85 - .16 * f));
  }
  // bright dust in the sunlight
  vec2 x = q * vec2(.5625, 1.) * 17. - vec2(T * .32, -T * .16); vec2 h = hash2(floor(x));
  c += vec3(1., .86, .62) * step(.8, h.x) * smoothstep(.1, .0, length(fract(x) - .25 - .5 * h.yx)) * (.5 + .5 * sin(T * 1.7 + h.y * 40.)) * exp(-far * 1.6) * .8;
  // an evening in the dark theme: light words lie on it. By day it is another print of the photo.
  if (dusk) { float l = dot(c, vec3(.3, .59, .11)); c *= mix(.82, .42, smoothstep(.28, .95, l)) * mix(vec3(1.), vec3(.98, .80, 1.14), smoothstep(.3, .8, l) * (1. - m.r * .6)); c = max(mix(vec3(dot(c, vec3(.3, .59, .11))), c, 1.45), 0.); }
  if (dusk) c = mix(c, stave(c, q + hand * .55) * .94, 1. - m.r); // lit by themselves
  if (dusk) for (int i = 0; i < 2; i++) { // and then the fireflies come up out of the grass
    float f = float(i); vec2 y = q * vec2(.5625, 1.) * (7. - f * 2.4) + vec2(.35 * sin(T * .23 + f * 2. + q.y * 5.), T * (.10 + .04 * f)), b = hash2(floor(y) + f * 13.);
    float glow = length(fract(y) - .3 - .4 * b), lamp = smoothstep(.1, .9, sin(T * (.7 + b.x) + b.y * 40.)) * step(.42, b.x) * smoothstep(.40, .56, q.y);
    c += vec3(1., .84, .34) * lamp * (smoothstep(.045, .012, glow) * .85 + exp(-glow * 13.) * .42);
  }
  return clamp(c, 0., 1.);
}
""",
    picture = photo,
)
