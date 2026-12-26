#define FALL 270.
#define WET .22
#define LIT vec3(.72, .84, .9)
#define TENT vec2(-.03, .17)
float floor_(float x) { return .235 + .012 * noise(vec2(x * 4., 1.)) + .004 * noise(vec2(x * 30., 2.)); }
vec4 sheet(int n, vec2 uv, vec2 p) { // B: the wood, row behind row in the mist. A: what's close by, and the tent
  vec4 c = vec4(0); float ground = floor_(p.x) - p.y; vec2 q = p - TENT; bool cloth = false;
  if (n == 0 && ground > 0.) { // needles, moss and wet earth
    vec2 g = vec2(p.x * 60. * (.5 + WET / (ground + .12) * .25), ground * 210.); float moss = smoothstep(.42, .66, clouds(vec2(p.x * 7., ground * 22.), 4)), bits_ = clouds(g, 4);
    c = vec4(mix(mix(vec3(.018, .022, .02), vec3(.13, .115, .085), bits_), mix(vec3(.02, .05, .025), vec3(.16, .27, .12), bits_ * bits_ * 1.5), moss) * (.65 + .7 * exp(-ground * 9.)), 1.);
    float pool = smoothstep(.6, .66, clouds(vec2(p.x * 4.5 + 9., ground * 15.), 3)) * smoothstep(.02, .05, ground); c.rgb = mix(c.rgb, mix(vec3(.16, .23, .24), vec3(.3, .4, .41), noise(vec2(p.x * 30., ground * 120.))), pool * .6);
    c.rgb += vec3(1., .52, .18) * .5 * exp(-length((p - vec2(TENT.x - .02, TENT.y - .02)) * vec2(3.4, 11.))) * (.35 + bits_); // the tent's light
  }
  for (int i = 0; i < UPTO(n == 1 ? 12 : 15); i++) {
    float f = float(i), at, high, foot, seed, row = 0.;
    if (n == 1) { row = floor(f / 3.); float many = 15. - row * 2.6, id = floor(p.x * many + row * 3.3) + mod(f, 3.) - 1.; seed = id + row * 40.; at = (id + .5 + .8 * (hash(vec2(id, row)) - .5) - row * 3.3) / many; high = (.42 + row * .13) * (.7 + .55 * hash(vec2(id, row + 7.))); foot = .235 - row * .004; }
    else { seed = f + 90.; float side = mod(f, 2.) * 2. - 1., k = floor(f / 2.), h = hash(vec2(f, 3.)); at = side * (HALF * 1.04 - k * .066 - h * .04); high = (1.02 - k * .085) * (.8 + .35 * hash(vec2(f, 8.))); foot = .24 - .05 * h - (7. - k) * .008; }
    vec2 t = fir((p - vec2(at, foot)) / high, seed * 3.7); if (t.x == 0.) continue;
    if (n == 1) c = vec4(mix(mix(vec3(.05, .085, .08), vec3(.14, .21, .17), t.y), vec3(.36, .45, .45), (.78 - row * .19) + .2 * smoothstep(.5, .22, p.y)), 1.);
    else { c = vec4(mix(vec3(.006, .014, .012), vec3(.13, .21, .12), t.y * t.y * (.5 + .5 * noise(p * 240.))), 1.); c.rgb += vec3(1., .5, .16) * .26 * t.y * exp(-length((p - TENT - vec2(0., .08)) * vec2(2.6, 3.6)) * 1.6); }
  }
  if (n == 1) return c;
  float up = q.y / .2, wide = .15 * (1. - up), sag = .006 * sin(up * 3.14); // the front: cloth over a pole, lit from inside
  float back = clamp((q.x - wide) / (.17 - .035 * up), 0., 1.); if (q.y > -.004 && up < 1. - .16 * back && q.x > wide - sag && back < 1.) { // its long side
    float fold = clouds(vec2(back * 9. + up * 2., up * 3.), 4), weave = .92 + .08 * noise(p * vec2(900., 900.)); c = vec4(mix(vec3(.2, .13, .06), vec3(.92, .5, .17), exp(-back * 2.1) * (.35 + .75 * fold)) * weave * (.55 + .5 * up), 1.); c.rgb += vec3(.2, .27, .28) * smoothstep(.55, .75, fold) * up * .6; }
  if (q.y > -.004 && up < 1. && abs(q.x) < wide - sag) {
    float x = q.x / max(wide, .001), fold = clouds(vec2(x * 5. + up * 2.5, up * 1.6 + 4.), 4), glow = exp(-length(vec2(q.x * 1.2, q.y - .05)) * 9.);
    c = vec4(mix(vec3(.55, .25, .08), vec3(1., .74, .36), clamp(glow * 1.25 + .5 * (fold - .5), 0., 1.)) * (.94 + .06 * noise(p * 800.)), 1.); c.rgb *= 1. - .45 * smoothstep(.022, .0, abs(abs(x) - .97) * .3); // seams at the edge
    float gap = abs(q.x - .004) - .036 * (1. - up * 1.12) * step(up, .88); if (gap < 0.) c = vec4(mix(vec3(1., .86, .56), vec3(.95, .6, .26), up * 1.1) * (.9 + .15 * noise(q * 60.)), 1.); // open, with a lamp in it
    c.rgb = mix(c.rgb, vec3(.34, .15, .06), .8 * smoothstep(.0022, .0006, abs(gap)));
  }
  if (seg(q, vec2(-.0, .198), vec2(-.23, -.014), .0008, .0008) < 0. || seg(q, vec2(.17, .168), vec2(.4, -.004), .0008, .0008) < 0.) c = vec4(.42, .4, .32, 1.); // its ropes
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  vec4 near = pick(A, uv + vec2(wind(p) * .0022 * smoothstep(.32, .8, p.y), 0.)); if (near.a > .998) { float lamp = .5 + .5 * noise(vec2(T * .9, 2.)); return near.rgb * (1. + (.1 * lamp + L * .08) * smoothstep(.12, .5, near.r - near.b)); }
  vec3 c = mix(vec3(.4, .49, .49), vec3(.2, .27, .29), smoothstep(.3, 1.05, p.y)) * (.8 + .4 * clouds(p * vec2(1.6, 3.) + vec2(T * .015, 0.), 4)); vec4 far = pick(B, (uv + vec2(wind(p * .7) * .0012, 0.))); c = over(c, far);
  float mist = clouds(vec2(p.x * 1.7 - T * .03, p.y * 5.) + .7 * clouds(p * 3. + T * .02, 2), 4); c = mix(c, vec3(.46, .55, .55), smoothstep(.34, .8, mist) * smoothstep(.85, .24, p.y) * .62);
  c += vec3(1., .55, .2) * (.2 + .06 * noise(vec2(T * .9, 2.)) + L * .06) * exp(-length((p - TENT - vec2(0., .08)) * vec2(1., 1.25)) * 6.); return over(c, near);
}
// Rain, near and far, and the rings it makes on the ground: the last RINGS of them.
vec4 spot(float f, out vec4 v) {
  vec2 h = hash2(vec2(f, 31.)); float far = hash(vec2(f, 8.));
  if (f >= FALL) { float life = T * (1.1 + h.x * .6) + h.y * 9., k = fract(life); vec2 at = hash2(vec2(f, floor(life))); float deep = at.y * at.y; v = vec4((at.x * 2. - 1.) * HALF, WET * (1. - deep) - .01, k, deep); return vec4(v.xy, vec2(.004 + .02 * deep) * vec2(1., .4)); }
  float life = T * (.95 + .75 * far) + h.y * 7.; v = vec4((hash(vec2(f, floor(life))) * 2. - 1.) * HALF, 1.08 - fract(life) * 1.25, far, 0.); return vec4(v.xy, .0007 + .0011 * far, .012 + .034 * far);
}
vec4 bit(float f, vec4 v, vec2 p) {
  if (f >= FALL) { vec2 q = (p - v.xy) / (vec2(.004 + .02 * v.w) * vec2(1., .4)); float d = abs(length(q) - v.z * .85); return put(vec4(0), LIT, smoothstep(.16, .02, d) * (1. - v.z) * .32); }
  vec2 q = (p - v.xy) / vec2(.0007 + .0011 * v.z, .012 + .034 * v.z); return put(vec4(0), LIT, smoothstep(1., .2, abs(q.x)) * smoothstep(1., -.8, q.y) * smoothstep(-1., -.9, q.y) * (.07 + .17 * v.z));
}
