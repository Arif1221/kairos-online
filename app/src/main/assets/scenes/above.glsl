const float FAR = .43;
// The room: two sliding doors pushed open, a beam above, mats and a rug on the floor. z: how much sun could fall there.
vec4 sheet(int n, vec2 uv, vec2 p) {
  float l = -HALF * .62, r = HALF * .66, a = 0.; vec3 c = vec3(0);
  float floor_ = .19 - .035 * p.x * .5, beam = .9 + .05 * p.x;
  if (p.y < floor_) { // mats
    float deep = .22 / (floor_ - p.y + .2); vec2 q = vec2(p.x * deep, deep) * 2.2; float straw = .74 + .3 * noise(vec2(q.x * 190., q.y * 9.)) * (.6 + .4 * sin(q.y * 420.)), band = min(abs(fract(q.x * .62 + .28) - .5), 1.);
    c = mix(vec3(.17, .2, .09), vec3(.26, .29, .12), noise(q * 3.)) * straw; c = mix(c, vec3(.045, .04, .03), smoothstep(.022, .016, band));
    vec2 k = spin(.13) * (q - vec2(-1.25, .86)); if (k.x < .55 && k.y < 1.) { vec2 t = abs(fract(k * vec2(3.4, 6.8)) - .5); float pat = step(.24, t.x + t.y) * step(t.x + t.y, .34) + step(t.x + t.y, .09), fringe = step(.49, k.x); c = mix(mix(vec3(.3, .035, .05), vec3(.52, .3, .16), pat * .75), vec3(.08, .05, .1), step(.42, k.x) * step(k.x, .46)) * (.7 + .5 * noise(k * vec2(60., 90.))); c = mix(c, vec3(.4, .32, .2), fringe); }
    c = mix(c, vec3(.11, .06, .04), smoothstep(.028, .024, floor_ - p.y)); a = 1.;
  }
  for (int s = 0; s < 2; s++) { // the doors, in perspective: nearer means bigger
    float sgn = s == 0 ? -1. : 1., edge = s == 0 ? l : r, away = (p.x - edge) * sgn; if (away < 0.) continue;
    float t = away / (HALF - abs(edge) + .02), lo = floor_ - .13 * t - .01, hi = mix(.8, 1.08, t), y = (p.y - lo) / (hi - lo); if (y < 0. || y > 1.) continue;
    float x = t * (1.35 - .35 * t); vec2 cell = vec2(x * 3., (y - .27) / .73 * 7.); float bar = min(min(fract(cell.x), 1. - fract(cell.x)) / 3., min(fract(cell.y), 1. - fract(cell.y)) / 10.);
    vec3 wood = vec3(.12, .062, .04) * (.75 + .5 * noise(vec2(x * 50., y * 6.))), paper = mix(vec3(.2, .3, .52), vec3(.52, .62, .8), smoothstep(.1, 1., y) * (s == 1 ? 1. : .55)) * (.92 + .1 * noise(p * 70.));
    c = y < .27 ? wood * (.8 + .5 * step(.08, fract(x * 9.))) : mix(wood, paper, smoothstep(.007, .012, bar)); float frame = min(min(x, y), 1. - y); c = mix(wood * 1.7, c, smoothstep(.028, .036, min(frame, abs(y - .27) + .012))); a = 1.;
  }
  if (p.y > beam) { float k = p.y - beam; c = vec3(.085, .05, .036) * (.7 + .7 * noise(vec2(p.x * 5., p.y * 90.))) * (1. + 1.6 * smoothstep(.012, .0, k)); if (k > .055) c *= .45; a = 1.; }
  return vec4(c, a);
}
// A whale from the side, its head at -1 and its tail at 1: the colour, and how much of it there is.
vec4 whale(vec2 q) {
  if (abs(q.x) > 1.25 || abs(q.y) > .7) return vec4(0);
  float beat = sin(T * .7), t = clamp((q.x + 1.) * .5, 0., 1.); q.y -= (.12 * beat - .05) * t * t * 2. + .04 * sin(q.x * 2. + T * .7) - .1 * t; float back = .245 * pow(max(sin(3.1416 * pow(t, .5)), 0.), .75) + .022 * smoothstep(1., .8, t), belly = -.27 * pow(max(sin(3.1416 * pow(t, .42)), 0.), .85) - .02 * smoothstep(1., .8, t);
  float d = max(max(q.y - back, belly - q.y), abs(q.x) - 1.); d = min(d, seg(q, vec2(.28, .2), vec2(.42, .27), .03, .008)); vec2 k = q - vec2(.96, .0); k.y -= .16 * beat * k.x; d = min(d, min(seg(k, vec2(0.), vec2(.2, .17 + .05 * beat), .035, .012), seg(k, vec2(0.), vec2(.24, -.03 + .06 * beat), .035, .012)));
  float e = .012; float on = smoothstep(e, -e, d), under = smoothstep(.02, -.1, q.y + .06 + .1 * smoothstep(.0, -1., q.x)); vec3 c = mix(vec3(.09, .19, .36), vec3(.4, .58, .8), smoothstep(.02, .24, q.y) * .75 + .15 * noise(q * 14.));
  c = mix(c, mix(vec3(.6, .72, .86), vec3(.36, .48, .66), smoothstep(.36, .5, abs(fract(q.y * 21. + q.x * 1.4) - .5))), under * smoothstep(.45, -.1, q.x)); c = mix(c, vec3(.02, .04, .08), smoothstep(.02, .012, length(q - vec2(-.62, .0)))); c += vec3(.5, .6, .7) * smoothstep(.035, .0, abs(d)) * step(0., q.y) * .5;
  float fin = seg(q, vec2(-.32, -.12), vec2(-.02 + .06 * beat, -.42 - .05 * beat), .07, .02); c = mix(c, vec3(.13, .25, .44), smoothstep(e, -e, fin)); return vec4(c, max(on, smoothstep(e, -e, fin)));
}
float drift(vec2 q) { return clouds(q * .5, 2) * 1.1 + billow(q * 1.1, 3) * .8; }
vec3 scene(vec2 uv, vec2 p) {
  vec4 room = pick(A, uv); vec3 c = vec3(0); vec2 sun = vec2(-HALF * .27, .72);
  if (room.a < .99) {
    float up = p.y - FAR;
    if (up > 0.) {
      c = mix(vec3(.5, .8, 1.), vec3(.05, .26, .78), smoothstep(0., .24, up)); c = mix(c, vec3(.01, .06, .34), smoothstep(.15, .6, up));
      float deep = .3 / (up + .1); vec2 q = vec2(p.x * deep * 1.5, deep * 2.) + vec2(3. + T * .008, T * .016); float w = clouds(q * .9, 3), f = clouds(q * 1.5 + w * 1.6, 5), g = clouds(q * 1.5 + w * 1.6 + (sun - p) * .3, 4);
      float body = smoothstep(.44, .7, f) * smoothstep(0., .06, up), near = exp(-length(p - sun) * 3.4); c = mix(c, mix(vec3(.2, .36, .66), vec3(1.), clamp((f - g) * -3.2 + .42 + near * .8, 0., 1.)), body * .92);
    } else { // the clouds from above
      c = mix(vec3(.05, .19, .3), vec3(.14, .4, .62), smoothstep(-.3, 0., up));
      vec3 heaps = vec3(0); float open_ = 1.;
      for (int i = 8; i >= 0; i--) { // slices through them, the high ones first, until nothing shows through any more
        float f = float(i), deep = (.62 - f * .026) / (.014 - up); vec2 q = vec2(p.x * deep, deep + T * .07) * 1.15; float k = drift(q) - .74 - f * .045; if (k < 0.) continue;
        float on = smoothstep(0., .05, k); heaps += open_ * on * mix(vec3(.3, .46, .74), vec3(1., 1., 1.), clamp(f / 8. * .85 + k * .5 + .12, 0., 1.)); open_ *= 1. - on; if (open_ < .004) break;
      }
      c = c * open_ + heaps;
      c = mix(vec3(.62, .88, 1.), c, smoothstep(0., .1, -up));
    }
    vec2 v = p - sun; float r = length(v), a = atan(v.y, v.x); c += vec3(.9, .96, 1.) * (smoothstep(.045, .03, r) + .55 * exp(-r * 9.) + .5 * exp(-r * (15. + 9. * sin(a * 16.) * sin(a * 7. + T * .1))) + exp(-abs(up) * 34.) * .3 * exp(-abs(v.x) * 2.));
    for (int i = 0; i < 2; i++) { // a whale and its calf
      float f = float(i), big = i == 0 ? .2 : .085, go = fract(T * .0085 + .56 - f * .035), dive = sin(go * 12.6 + f * 1.3); vec2 at = vec2((1.25 - go * 2.5) * HALF * .95 + f * .12, .5 + .07 * dive - f * .035), q = spin(.22 * cos(go * 12.6 + f * 1.3)) * ((p - at) / big); vec4 w = whale(q);
      float foam = smoothstep(.0, .1, p.y - .37 - f * .015 - .07 * clouds(vec2(p.x * 7. + T * .05, p.y * 5. + f), 3) + .03); c = mix(c, mix(vec3(.62, .84, 1.), w.rgb, .4 + .48 * foam), w.a * foam);
    }
  }
  float leaf = smoothstep(.42, .6, clouds(p * vec2(4.5, 8.) + vec2(sin(T * .35) * .14, T * .02), 3)), patch_ = leaf * smoothstep(.2, .02, p.y) * smoothstep(HALF * 1.1, 0., abs(p.x - .16 - (.2 - p.y) * 1.3)); // sun through leaves, on the floor
  room.rgb *= 1. + vec3(3.4, 3., 1.5) * patch_; room.rgb += vec3(.1, .17, .3) * .32 * room.a * smoothstep(HALF * .35, HALF * .7, abs(p.x)) * smoothstep(1., .4, p.y); c = over(c, room);
  vec2 k = p - vec2(-HALF * .6, .9); float swing = .035 * sin(T * .8) + .014 * sin(T * 1.9); k.x -= swing * -k.y * 1.6; // a wind chime
  c = mix(c, vec3(.05, .035, .03), ink(min(seg(k, vec2(0), vec2(0., -.1), .0012, .0012), box(k + vec2(0., .1), vec2(.03, .003))))); for (int i = 0; i < 5; i++) { float f = float(i) - 2., x = f * .0125 + .003 * sin(T * 1.7 + f * 2.); float d = seg(k, vec2(x, -.105), vec2(x, -.2 - .02 * cos(f * 1.3)), .0028, .0028); c = mix(c, mix(vec3(.24, .26, .32), vec3(.9, .95, 1.), smoothstep(.002, -.001, abs(k.x - x + .001))), ink(d)); }
  c += vec3(1., .95, .8) * stars(p * 24. + vec2(T * .06, -T * .03), .05, .8) * .35 * smoothstep(.55, .1, p.y); return c * (.96 + L * .07);
}
