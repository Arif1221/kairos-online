// The street far behind the glass, out of focus.
vec3 street(vec2 p, float sharp) {
  vec3 c = mix(C[2], C[0], smoothstep(.1, .95, p.y)); c = lay(c, C[3], .34 * exp(-pow((p.y - .34) * 3.4, 2.)));
  for (int i = 0; i < 4; i++) {
    float f = float(i), many = 2.6 + f * 2.1; vec2 q = p * many + vec2(f * 13.1 + (i == 1 ? T * .07 : i == 3 ? -T * .1 : 0.), f * 5.3), id = floor(q), h = hash2(id + f * 31.);
    float high = (id.y + .5 - f * 5.3) / many, r = .2 + .2 * h.y;
    if (h.x < .4 + smoothstep(.36, .8, high) * .6 + smoothstep(.24, .1, high) * .5) continue;
    float d = length(fract(q) - (r + (1. - 2. * r) * hash2(id + 7.))), soft = mix(.09, .03, sharp);
    float disc = smoothstep(r, r - soft, d) * (.62 + .38 * smoothstep(r * .5, r, d)), kind = hash(id + 3.);
    vec3 lamp = kind < .42 ? vec3(1., .72, .36) : kind < .62 ? vec3(1., .42, .34) : kind < .82 ? C[4] : C[6];
    c = lay(c, lamp, disc * (.2 + .32 * h.x) * (.85 + .15 * sin(T * .7 + h.y * 50.)) * (1. + L * .35) * (1. - f * .1));
  }
  float low = smoothstep(.3, .0, p.y); // the wet street: every light drawn out downwards
  for (int i = 0; i < 2; i++) {
    float many = 9. + float(i) * 8., x = p.x * many + float(i) * 4.3, id = floor(x), h = hash(vec2(id, float(i) + 40.)); if (h < .45) continue;
    float line = smoothstep(.46, .1, abs(fract(x) - .5)) * low * (.55 + .45 * noise(vec2(id, p.y * 34. - T * .4)));
    c = lay(c, h < .7 ? vec3(1., .7, .36) : h < .85 ? C[4] : C[6], line * .26 * (1. + L * .4));
  }
  return c;
}
// Water on the glass: which way it bends the light (xy), and how much water there is (z).
vec3 beads(vec2 p, float many, float seed) {
  vec2 q = p * many, id = floor(q), h = hash2(id + seed), at = fract(q) - .5 - (h - .5) * .8;
  float life = fract(T * .03 * (.5 + h.x) + h.y), r = (.05 + .17 * h.x * h.x) * smoothstep(0., .1, life) * smoothstep(1., .75, life), d = length(at * vec2(1., .88));
  return hash(id + seed + 5.) < .58 ? vec3(0) : vec3(at / max(r, .01), 1.) * smoothstep(r, r * .72, d);
}
vec3 runner(vec2 p, float many, float seed) {
  float col = floor(p.x * many), h = hash(vec2(col, seed)), h2 = hash(vec2(col, seed + 9.));
  float x = (fract(p.x * many) - .5) - (h - .5) * .5 - .1 * sin(p.y * 17. + h * 30.) * h2;
  float go = T * (.035 + .05 * h2) + h * 9., turn = fract(go), y = 1.15 - 1.4 * (turn + .035 * sin(turn * 40.)), dy = (p.y - y) * many;
  if (h2 < .3) return vec3(0);
  float r = .13 + .09 * h, d = length(vec2(x, dy * (dy > 0. ? .62 : .95)));
  vec3 w = vec3(vec2(x, dy * .8) / r, 1.) * smoothstep(r, r * .75, d);
  float up = clamp(dy / (many * .55), 0., 1.), tr = r * .62 * (1. - up); // the trail breaks up into beads
  if (dy > 0. && up < 1.) {
    float cell = fract(p.y * many * 2.2) - .5, b = length(vec2(x, cell * .42)), rr = tr * (.55 + .6 * hash(vec2(col, floor(p.y * many * 2.2))));
    w += vec3(vec2(x, cell * .42) / max(rr, .01), 1.) * smoothstep(rr, rr * .6, b) * (1. - w.z);
    w.z = max(w.z, .35 * smoothstep(r * .8, 0., abs(x)) * (1. - up));
  }
  return w;
}
mat2 spin_(float a) { return mat2(cos(a), sin(a), -sin(a), cos(a)); }
vec4 sheet(int n, vec2 uv, vec2 p) { // breath on the glass: thousands of tiny drops, that stay; long smears where water ran before
  float run = noise(vec2(p.x * 16., p.y * .7)) * .6 + noise(vec2(p.x * 47., p.y * 1.3 + 4.)) * .4, damp = clouds(p * 2.3 + 6., 4), dry = smoothstep(.3, .42, run) * smoothstep(.72, .6, run);
  vec4 c = put(vec4(0), C[3], .1 * smoothstep(.35, .75, damp) + .05 * clouds(p * vec2(60., 9.), 3));
  for (int i = 0; i < UPTO(4); i++) {
    float f = float(i), many = 150. / exp2(f * .7); vec2 k = spin_(f * 1.3 + .5) * p * many + f * 7.3 + .9 * vec2(noise(p * 13.), noise(p * 13. + 5.)), id = floor(k), h = hash2(id + f * 13.); if (hash(id + 3.) > (.62 - f * .13) * (.2 + 1.2 * damp) * (.25 + .75 * dry)) continue;
    float r = .16 + .3 * h.x * h.y; vec2 at = (fract(k) - .5 - (h - .5) * (.9 - 2. * r)) / r * vec2(1., .9); float d = length(at); if (d > 1.) continue;
    c = put(c, mix(mix(C[0], C[2], .4), C[4], smoothstep(.2, -1., at.y) * .7 + .1 * h.y), smoothstep(1., .75, d) * .5); c = put(c, C[5], smoothstep(.34, .1, length(at - vec2(-.36, .42))) * .75);
  }
  return vec4(c.rgb / max(c.a, .001), c.a);
}
vec3 scene(vec2 uv, vec2 p) {
  vec3 w = runner(p, 7., 1.); if (w.z < .5) w += runner(p + 3.3, 11., 4.) * (1. - w.z); if (w.z < .5) w += beads(p, 15., 2.) * (1. - w.z); if (w.z < .5) w += beads(p + 1.7, 30., 8.) * (1. - w.z);
  float wet = clamp(w.z, 0., 1.); vec2 n = clamp(w.xy, -1., 1.);
  vec3 fog = mix(street(p, 0.), C[2], .22 + .1 * clouds(p * 3., 3));
  fog = over(fog, pick(A, uv)); vec3 c = mix(fog, street(p - n * .16, 1.) * (1.15 - .3 * dot(n, n)) + C[3] * .12 * (1. - D), wet);
  float glint = smoothstep(.45, .1, length(n - vec2(-.42, .5))) * step(.6, wet);
  return lay(c, C[5], glint * .5);
}
