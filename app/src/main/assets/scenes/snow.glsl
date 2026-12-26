float hill(float x, float f) { return noise(vec2(x * 1.4 + f * 7., f * 3.)) * .7 + noise(vec2(x * 3.7 + f * 11., 5.)) * .3; }
vec3 cold(vec3 c) { return mix(c, dot(c, vec3(.3, .6, .1)) * vec3(.7, .96, 1.36), .72); } // whatever the cover's colour is
vec2 hut(vec2 p) { return (p - vec2(-.42, .172 + .15 * hill(-.42, 1.))) / .088; }
vec4 sheet(int n, vec2 uv, vec2 p) {
  vec4 c = vec4(0);
  for (int i = 0; i < UPTO(2); i++) { // mountains a long way off
    float f = float(i), v = 0., a = .5, x = p.x * (1.5 + f) + 3. + f * 7.; for (int k = 0; k < UPTO(6); k++) { v += a * (1. - abs(noise(vec2(x, f * 5. + 2.)) * 2. - 1.)); x = x * 2.1 + 3.7; a *= .46; }
    float top = .4 + (.4 - f * .13) * pow(v, 1.7) * (.45 + .7 * noise(vec2(p.x * 1.6 + f * 3., 4.))), h = top - p.y; if (h < 0.) continue;
    vec2 k = crags(vec2(p.x * (8. + f * 4.) + h * 3. + f * 3., p.y * (10. + f * 4.) - p.x * 2.)); vec3 side = mix(mix(C[1], C[2], .5), mix(C[2], C[4], .75), smoothstep(.45, .6, k.x + .05 * k.y) * (.15 + .85 * k.y));
    c = put(c, mix(side, C[2], smoothstep(0., .2, h) * .75), .7 + f * .2);
  }
  for (int i = 0; i < UPTO(3); i++) {
    float f = float(i), base = .33 - f * .15, rise = .13 + f * .02, top = base + rise * hill(p.x, f), near = f * .5, many = 17. - f * 5.4;
    for (int j = -2; j <= UPTO(2); j++) { // firs, and the snow on their branches
      float id = floor(p.x * many) + float(j), h = hash(vec2(id, f)), h2 = hash(vec2(id, f + 4.)), at = (id + .5 + (h2 - .5) * .7) / many; if (h < .4 || abs(at + .05) < f * .31) continue; // the near ones stand at the sides, and leave the middle open
      vec2 q = (p - vec2(at, base + rise * hill(at, f) - .012)) / ((.14 + f * .13) * (.5 + .65 * h2)), t = fir(q, id * 3.1 + f); if (t.x == 0.) continue;
      float snow = smoothstep(.42, .72, t.y + .3 * (noise(q * 34. + id) - .5)); c = put(c, mix(mix(C[2], C[3], .4 + near * .6) * (.6 + .5 * t.y), mix(C[4], C[5], .15 + near * .3 + .5 * smoothstep(-.12, .16, q.x)), snow * .9), 1.);
    }
    float deep = top - p.y; if (deep > 0.) {
      float far = 1. / (1. + deep * (5. + f * 3.)); vec2 g = vec2(p.x * (7. - f) * (.5 + far), deep * 26. * far) + f * 9.; // drifts, lit from where the moon is
      float drift = clouds(g, 4) - clouds(g - vec2(.16, -.1), 4), rib = noise(vec2(p.x * 21. + 5. * noise(g * .7), deep * 210. * far)) - .5;
      vec3 snow = mix(C[5], C[4], clamp(.3 + deep * 2.6 - drift * 2.6 - rib * .28 - near * .1, 0., 1.)); snow = mix(snow, C[6], clamp(deep * 2. - .1 - drift * 3.4 + .1 * rib, 0., .7)); // blue shadows in the hollows
      float path = -.42 + .3 * deep + .5 * deep * deep + (i == 2 ? .33 : 0.) + .02 * sin(deep * 40.), w = .010 + deep * .045, foot = length(vec2((abs(p.x - path) - w * .45) / w * 2.2, (fract(deep * 62. * far + step(path, p.x) * .5) - .5) * 1.9));
      if (i > 0) snow = mix(snow, C[6], .62 * smoothstep(1., .45, foot)); // someone walked home
      snow *= 1. + (hash(floor(p * R.y * .7)) - .5) * .09;
      c = put(c, mix(snow, C[2], .4 - near * .4), 1.); c = put(c, C[5], .55 * smoothstep(.004, 0., deep) * (.4 + near * .6));
    }
    if (i == 1) {
      vec2 q = hut(p); float grain = .75 + .3 * noise(vec2(q.x * 5., floor(q.y * 14.) * 3.)) + .25 * noise(q * vec2(9., 70.)) - .35 * smoothstep(.2, .0, fract(q.y * 14.)); grain = mix(grain, 1., .8 * D);
      if (abs(q.x) < .62 && q.y > -.1 && q.y < .56) c = vec4(mix(C[3], C[2], .3 + .3 * smoothstep(-.6, .6, q.x)) * grain, 1.);
      if (abs(q.x - .36) < .09 && q.y > .6 && q.y < 1.2) c = vec4(mix(C[3], C[2], .5) * (.7 + .5 * step(.15, fract(q.y * 13.)) * hash(floor(vec2(q.x * 16. + .5 * floor(q.y * 13.), q.y * 13.)))), 1.);
      float eave = .06 * noise(vec2(q.x * 9., 1.)) + .05 * pow(noise(vec2(q.x * 34., 6.)), 3.); // snow on the roof, and icicles
      if (abs(q.x) < .86 * (1.12 - q.y) / .6 && q.y > .5 - eave || abs(q.x - .36) < .12 && q.y > 1.16 && q.y < 1.26) c = vec4(mix(C[4], C[5], clamp(.35 + .5 * q.x + .8 * (q.y - .5) + .3 * noise(q * 12.), 0., 1.)), 1.);
    }
  }
  return vec4(cold(c.rgb / max(c.a, .001)), c.a);
}
vec3 scene(vec2 uv, vec2 p) {
  vec2 moon = vec2(.4, .8), q = hut(p); vec4 land = pick(A, uv); vec3 c = vec3(0);
  if (land.a < .996) {
    float m = length(p - moon); c = mix(C[2], C[1], smoothstep(.3, .66, p.y)); c = mix(c, C[0], smoothstep(.55, 1.05, p.y));
    c = lay(c, C[4], .55 * exp(-m * 5.5)); if (m < .05) c = mix(c, C[5] * moonface((p - moon) / .049), smoothstep(.05, .047, m));
    c = mix(c, C[4], .3 * smoothstep(.45, .85, clouds(vec2(p.x * 1.1 + T * .008, p.y * 3.2), 4)) * smoothstep(1., .5, p.y)); c = cold(c);
  }
  c = over(c, land); vec2 spark = floor(p * 260.);
  if (p.y < .4 && hash(spark) > .985) c = lay(c, vec3(1), pow(max(sin(T * 1.3 + hash(spark + 3.) * 60.), 0.), 6.) * .7 * smoothstep(.35, .7, mix(land.g, 1. - land.g, D)));
  float up = q.y - 1.25; if (up > 0. && up < 3.4 && abs(q.x) < 3.) { float drift = .36 + up * .22 + .22 * up * (noise(vec2(up * 1.1 - T * .35, 3.)) - .4), thick = .1 + up * .13; c = mix(c, cold(C[4]), smoothstep(3.4, 0., up) * smoothstep(thick, 0., abs(q.x - drift)) * (.3 + .4 * noise(vec2(q.x * 3., up * 2. - T * .6)))); }
  float hut = step(abs(abs(q.x) - .3), .13) * step(abs(q.y - .26), .13) * (1. - .75 * step(abs(abs(q.x) - .3), .015)) * (1. - .75 * step(abs(q.y - .26), .015));
  c = mix(c, vec3(1., .76, .38) * (.8 + .3 * noise(q * 7.)), hut);
  c = lay(c, vec3(1., .62, .28), (.5 + L * .25) * exp(-length((q - vec2(0, .1)) * vec2(.8, 1.1)) * 1.5) * (1. - hut));
  return c;
}
vec4 spot(float n, out vec4 v) { // the snow, from far and small to near and soft: four layers of 56 x 17 places for a flake. Few have one: words lie over it
  float f = floor(n / 952.), many = 15. - f * 2.9; n = mod(n, 952.);
  vec2 go = vec2(T * .1 + sin(T * .21 + f) * .3 + f * 9., T * (.42 + f * .05)), id = floor(vec2(-.5 * R.x / R.y * many, 0.) + go) + vec2(mod(n, 56.), floor(n / 56.)), h = hash2(id + f * 17.);
  float r = (.03 + .04 * h.y) * (1. + f * .2);
  v = vec4((id + .5 + (h - .5) * .5 + .1 * vec2(sin(T * (.7 + h.x) + h.y * 40.), 0) - go) / many, r / many, (.25 + .35 * h.y) * (1. + K * .25)); return vec4(v.xy, vec2(h.x < .7 ? 0. : v.z));
}
vec4 bit(float n, vec4 v, vec2 p) { return vec4(smoothstep(1., .4 - floor(n / 952.) * .1, length(p - v.xy) / v.z) * v.w * vec4(1., 1., 1., D)); }
