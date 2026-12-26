#define POST (HALF * .3)
const float SILL = .27;
#define CUP vec2(-HALF * .2, .16)
vec4 sheet(int n, vec2 uv, vec2 p) {
  vec4 c = vec4(0); float grain = noise(vec2(p.x * 160., p.y * 7.)), grainH = noise(vec2(p.x * 7., p.y * 190.));
  float post = abs(p.x - POST) - .042, side = HALF * .93 - abs(p.x), top = .95 - p.y; // the window's frame
  if (post < 0. || side < 0.) { float x = post < 0. ? post : side; c = vec4(vec3(.17, .066, .04) * (.55 + .6 * grain) * (1. + 1.4 * smoothstep(-.007, -.002, x) * step(x, 0.)) * (1. - .55 * smoothstep(-.012, -.018, x) * smoothstep(-.03, -.022, x)), 1.); }
  if (top < 0.) c = vec4(vec3(.13, .05, .033) * (.6 + .5 * grainH), 1.);
  if (p.y < SILL + .045) { float k = SILL + .045 - p.y; c = vec4(vec3(.2, .08, .045) * (.6 + .6 * grainH) * (1. + 1.7 * smoothstep(.006, .0, k)) * (1. - .6 * smoothstep(.014, .03, k)), 1.); }
  if (p.y < SILL) { float deep = .2 / (SILL - p.y + .1); vec3 wood = mix(vec3(.13, .042, .022), vec3(.34, .125, .05), clouds(vec2(p.x * deep * 2.2, deep * 34.), 4)); c = vec4(wood * (.55 + .5 * smoothstep(SILL, 0., p.y)) * (1. + .9 * smoothstep(.008, .0, SILL - p.y)), 1.); }
  vec2 cat = (p - vec2(HALF * .62, SILL - .035)) / .24; // a cat that looks out
  { float w = min(length((cat - vec2(0., .2)) * vec2(.92, 1.)) - .23, seg(cat, vec2(0., .24), vec2(.01, .6), .2, .105)); w = min(w, length((cat - vec2(.02, .74)) * vec2(.86, 1.06)) - .13); vec2 k = vec2(abs(cat.x - .02), cat.y); w = min(w, tri(k, vec2(.03, .82), vec2(.147, .74), vec2(.122, .945))); w = max(w, -.03 - cat.y);
    float on = smoothstep(.008, -.008, w); vec3 fur = vec3(.028, .018, .026) + mix(vec3(.5, .13, .07), vec3(.22, .16, .4), smoothstep(-.15, .15, -cat.x)) * smoothstep(-.035, .004, w) * smoothstep(.1, .5, cat.y); c = vec4(mix(c.rgb, fur, c.a > 0. ? on : 1.), max(c.a, on)); }
  vec2 q = (p - CUP) / .17; float shade = length((q - vec2(.06, -.13)) * vec2(.62, 2.1)); if (p.y < SILL) c.rgb *= 1. - .62 * smoothstep(.62, .3, shade); // the cup and its saucer
  float dish = length((q - vec2(0., -.02)) * vec2(1., 3.3)) - .66, lip = length((q - vec2(0., .02)) * vec2(1., 3.3)) - .62; if (dish < 0.) c = vec4(vec3(.62, .52, .5) * (.55 + .35 * smoothstep(.6, -.6, q.x)), 1.);
  if (lip < 0.) c = vec4(mix(vec3(.93, .84, .78), vec3(.55, .42, .42), smoothstep(-.5, .6, q.x + .2 * q.y)) * (1. - .45 * smoothstep(-.12, -.3, lip) * smoothstep(-.4, .3, q.x)), 1.);
  vec2 k = q - vec2(.44, .37); float ear = abs(length(k * vec2(1., .92)) - .15) - .034; if (ear < 0. && q.x > .3) c = vec4(mix(vec3(.9, .8, .75), vec3(.42, .3, .32), smoothstep(-.02, .034, abs(length(k * vec2(1., .92)) - .15)) * .6 + .3 * smoothstep(.1, -.2, k.y)), 1.);
  float y = clamp((q.y - .02) / .6, 0., 1.), w = .24 + .2 * pow(y, .55), bowl = max(abs(q.x) - w, max(.62 - q.y > 0. ? -1. : length(q * vec2(1., 3.6) - vec2(0., 2.23)) - w, -(q.y - .02 + .05 * (1. - q.x * q.x * 12.)))); if (bowl < 0. && q.y > -.03 && q.y < .75) { float x = q.x / w; c = vec4(mix(vec3(.98, .9, .84), vec3(.36, .25, .3), smoothstep(-.5, 1.05, x)) * (.82 + .18 * y) + vec3(.35, .08, .06) * pow(max(x, 0.), 5.), 1.); }
  float rim = length((q - vec2(0., .62)) * vec2(1., 3.6)); if (rim < .445) c = vec4(mix(vec3(1., .94, .88), vec3(.62, .48, .46), smoothstep(-.4, .5, q.x)), 1.); if (rim < .4) c = vec4(mix(vec3(.6, .5, .47), vec3(.8, .7, .64), smoothstep(-.4, .4, q.x)), 1.); if (length((q - vec2(0., .605)) * vec2(1., 3.8)) < .375) c = vec4(mix(vec3(.09, .03, .018), vec3(.36, .15, .06), smoothstep(.2, .4, rim) * smoothstep(.4, -.3, q.x)), 1.);
  return c;
}
float tube(float d) { return .0024 / (abs(d) + .0024) * smoothstep(.09, 0., abs(d)) ; }
vec3 street(vec2 p) {
  vec3 c = mix(vec3(.06, .035, .09), vec3(.015, .02, .06), smoothstep(.3, .95, p.y));
  for (int i = 0; i < 3; i++) { // houses across the street, their windows out of focus
    float f = float(i); vec2 q = vec2(p.x * (3.2 - f * .5) + f * 3.3, p.y); float id = floor(q.x), high = .62 + .36 * hash(vec2(id, f)) - f * .1; if (p.y > high) continue; c = mix(c, vec3(.035, .024, .055) * (1. + f * .4), .75); vec2 g = vec2(fract(q.x) * 5., p.y * 17.), at = floor(g); float on = step(.66, hash(at + id * 9. + f * 5.)) * step(.5, at.x) * step(at.x, 3.5); vec2 u = (fract(g) - .5) / vec2(5. * 1.05, 17. / (3.2 - f * .5) * 1.05); float r = length(u) * 15.; c += on * mix(vec3(1., .6, .24), vec3(.3, .5, .95), step(.8, hash(at + id + 2.))) * smoothstep(.46, .34, r) * .2;
    vec2 v = p * (5. + f * 2.4) + f * 7.3, cell = floor(v), h = hash2(cell + f); if (h.x > .72 && p.y < .68) c += (h.y < .4 ? vec3(1., .5, .2) : h.y < .7 ? C[3] : C[6]) * smoothstep(.3, .24, length(fract(v) - .5)) * (.16 + .06 * sin(T * .6 + h.y * 40.));
  }
  float buzz = .9 + .1 * sin(T * 31.) * step(.93, noise(vec2(T * 1.4, 2.))) + L * .25;
  vec2 q = p - vec2(HALF * .64, .74); float s = min(abs(box(q, vec2(.13, .052)) - .018), 9.); vec3 red = mix(vec3(1., .22, .1), C[3], .35), blue = mix(vec3(.15, .55, 1.), C[6], .35); // a sign with a record on it
  float disc = min(abs(length(q + vec2(.075, 0.)) - .038), abs(length(q + vec2(.075, 0.)) - .012)), wave = 9.; for (int i = 0; i < 6; i++) wave = min(wave, seg(q, vec2(-.012 + float(i) * .024, -.016 - .014 * sin(float(i) * 1.9 + 1. + T * 1.6)), vec2(-.012 + float(i) * .024, .016 + .014 * sin(float(i) * 1.9 + 1. + T * 1.6)), .0025, .0025));
  c += (red * tube(s) * 1.5 + vec3(1., .7, .3) * tube(disc) * 1.2 + blue * tube(wave)) * buzz + red * .22 * exp(-length(q * vec2(.7, 1.2)) * 7.) * buzz;
  q = p - vec2(-HALF * .52, .7); float cup = min(abs(box(q + vec2(.01, 0.), vec2(.034, .028)) - .008), abs(length(q - vec2(.045, .0)) - .017) + step(q.x, .036)), up = 9.; for (int i = 0; i < 3; i++) { float x = q.x + .034 - float(i) * .023 - .005 * sin(q.y * 95. - T * 2.4); up = min(up, length(vec2(x, max(abs(q.y - .075) - .018, 0.)))); }
  c += (blue * tube(cup) * 1.5 + mix(blue, vec3(1.), .5) * tube(up) * .8) * (.92 + .08 * sin(T * 1.1)) + blue * .16 * exp(-length(q) * 9.);
  for (int i = 0; i < 2; i++) { float f = float(i), go = f < .5 ? 1. : -1., x = fract(T * (.055 + f * .02) + f * .43) * 3.4 - 1.7; vec2 at = vec2(x * go * HALF, .36 + f * .02), k = p - at; for (int j = 0; j < 2; j++) { float r = length(k - vec2(float(j) * .05, 0.)); c += (f < .5 ? vec3(1., .88, .66) : vec3(1., .14, .08)) * (smoothstep(.034, .016, r) * .5 + .2 * exp(-r * 13.)); } } // cars go by
  for (int i = 0; i < 4; i++) { // carp, as if the rain were a river
    float f = float(i), go = mod(f, 2.) < .5 ? 1. : -1., big = .1 - f * .014, k = fract(T * (.016 + f * .004) + f * .27 + .1); vec2 at = vec2((k * 2.6 - 1.3) * HALF * go, .52 + .09 * sin(f * 2.6) + .035 * sin(T * .4 + f * 2.)), v = (p - at) / big; v.x *= go; if (abs(v.x) > 1.5 || abs(v.y) > .8) continue; // v.x: 1 at the nose
    v.y -= .1 * sin(v.x * 3. + T * 2.6 + f) * smoothstep(1., -1.2, v.x); float t = clamp((1. - v.x) * .5, 0., 1.), body = abs(v.y) - .23 * pow(max(sin(3.1416 * pow(t, .6)), 0.), .8) - .02; body = max(body, abs(v.x) - 1.); vec2 u = v + vec2(.9, 0.); float tail = max(max(abs(u.y) - .05 + u.x * .62, u.x), -.55 - u.x + .3 * abs(u.y)), fin = min(tri(v, vec2(.3, .14), vec2(-.3, .14), vec2(-.25, .4)), tri(v, vec2(.35, -.12), vec2(.05, -.14), vec2(.0, -.4)));
    vec3 tint = mod(f, 2.) < .5 ? mix(vec3(1., .42, .14), C[3], .3) : mix(vec3(.4, .7, 1.), C[6], .3); float patch_ = smoothstep(.45, .55, noise(v * 2.6 + f * 7.)), scale = .92 + .08 * sin(v.x * 40.) * sin(v.y * 40.), on = smoothstep(.04, -.04, body), veil = max(smoothstep(.05, -.05, tail), smoothstep(.04, -.04, fin)) * (.45 + .3 * sin(u.y * 40.));
    c = mix(c, mix(vec3(1., .93, .86), tint, patch_) * scale * (.72 + L * .3), on * .85); c += tint * veil * .6 * (1. - on) + tint * .15 * exp(-max(body, 0.) * 5.) * (1. + K * .6);
  }
  float wet = smoothstep(.42, .3, p.y); return c + wet * (red * .16 * exp(-pow((p.x - HALF * .64) * 6., 2.)) + blue * .14 * exp(-pow((p.x + HALF * .52) * 7., 2.))) * (.5 + noise(vec2(p.x * 24., p.y * 60. - T * .5)));
}
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = vec3(0); vec4 room = pick(A, uv);
  if (room.a < .99) {
    vec2 bend = vec2(0); float glint = 0.; for (int i = 0; i < 2; i++) { float f = float(i), many = 13. + f * 11.; vec2 q = vec2(p.x * many, p.y * many * .55 + T * (.05 + .22 * hash(vec2(floor(p.x * many), f)))), id = floor(q), h = hash2(id + f * 9.); if (h.x < .45) continue; vec2 k = (fract(q) - .5 - (h - .5) * .5) * vec2(1., 1.8); float r = .1 + .13 * h.y, d = length(k), on = smoothstep(r, r * .6, d); bend += k / r * on; glint += on * smoothstep(.5, .1, length(k / r - vec2(-.35, .45))); }
    c = street(p - bend * .07) + vec3(.7, .75, .9) * glint * .16;
  }
  float buzz = .9 + L * .25; c = over(c, room);
  if (p.y < SILL + .04) { float d = SILL - p.y; vec3 back = mix(vec3(1., .22, .1), C[3], .35) * exp(-pow((p.x - HALF * .64) * 3.4, 2.)) + mix(vec3(.15, .55, 1.), C[6], .35) * exp(-pow((p.x + HALF * .52) * 4.4, 2.)) * .8; vec2 q = (p - CUP) / .17; float cup = smoothstep(.6, .75, length((q - vec2(0., .1)) * vec2(1., 1.4))) * smoothstep(.052, .066, length((p - vec2(HALF * .62, SILL + .014)) * vec2(.92, 1.))); c += back * .24 * buzz * cup * smoothstep(.3, .0, d) * (.35 + .9 * noise(vec2(p.x * 9., d * 70.))); }
  c += vec3(1., .55, .22) * .05 * smoothstep(1.1, 0., length(p - vec2(-HALF * .5, .05))); // the lamp inside
  vec2 u = p - vec2(HALF * .62 + .05, SILL - .03); float along = clamp(u.x / .13, 0., 1.), curl = sin(T * .9) * .6 + .4 * sin(T * .37), tail = abs(u.y - .006 - .05 * along * along * curl - .012 * sin(along * 5. + T * .9)) - .0085 * (1. - .35 * along); // its tail
  c = mix(c, vec3(.035, .02, .03) + vec3(.2, .05, .04) * smoothstep(-.004, .001, tail), smoothstep(.0015, -.0015, tail) * step(0., u.x) * step(u.x, .13));
  vec2 q = p - CUP - vec2(0., .11); // steam
  if (q.y > 0. && q.y < .46) { float up = q.y / .46, a = 0.; for (int i = 0; i < 2; i++) { float f = float(i), x = q.x - .022 * (f * 2. - 1.) - .07 * up * (noise(vec2(up * 2.6 - T * .3, f * 5. + 1.)) * 2. - 1.) - .02 * up * sin(up * 9. - T * .9 + f * 2.); a += smoothstep(.014 + .055 * up, 0., abs(x)) * (.4 + .7 * noise(vec2(q.x * 26., up * 6. - T * .75 + f * 3.))); } c += vec3(.86, .76, .82) * a * .3 * smoothstep(0., .12, up) * pow(1. - up, 1.3); }
  return c;
}
