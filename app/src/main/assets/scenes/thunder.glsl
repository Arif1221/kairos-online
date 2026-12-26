#define FALL 160.
#define WET .16
#define LIT vec3(.66, .76, .92)
const float EDGE = .27;
vec4 sheet(int n, vec2 uv, vec2 p) { // B: a tower of cloud. A: the country under it
  if (n == 1) { // one heavy ceiling: its folds get flatter and closer together towards the horizon
    float far = 1. / (p.y - EDGE + .16); vec2 q = vec2(p.x * far * .62, far * 1.15); q += .55 * (vec2(clouds(q * 1.1 + 3., 4), clouds(q * 1.1 + 17., 4)) - .5);
    float a = clouds(q * 1.7, 6), b = clouds(q * 1.7 + vec2(.05, .16), 6), fold = clamp(.5 + (a - b) * 3.4, 0., 1.);
    vec3 c = mix(vec3(.05, .065, .11), vec3(.42, .45, .56), clamp(fold * .75 + (a - .5) * 1.1, 0., 1.)); c = mix(c, vec3(.8, .58, .44), .5 * fold * smoothstep(EDGE + .3, EDGE + .06, p.y));
    return vec4(c, smoothstep(EDGE + .05, EDGE + .24, p.y + .16 * (a - .5))); }
  vec4 c = vec4(0);
  for (int i = 0; i < UPTO(2); i++) { float f = float(i), top = EDGE + (.06 - f * .035) * noise(vec2(p.x * (2.2 + f * 2.) + f * 7. + 2., 3.)) + .012 * clouds(vec2(p.x * 26., f), 3) - .012; if (p.y < top) { vec2 k = crags(p * vec2(9., 22.) + f * 4.); c = vec4(mix(vec3(.07, .09, .13), vec3(.15, .18, .23), k.y * (1. - f * .4)) * (1. - f * .38), 1.); } }
  float d = EDGE - .018 + .02 * sin(p.x * 2.1 + .6) - p.y; vec3 g = grass(p.x, d, .015, 8.);
  if (d > -.02 && g.z > 0.) { c = vec4(mix(vec3(.02, .03, .03), vec3(.32, .35, .23), g.x * (.4 + .8 * exp(-d * 8.) + .4 * clouds(vec2(p.x * 5., d * 18.), 3))) + .05 * (g.y - .5) * g.x, 1.);
    float lane = abs(p.x - .16 + d * .9 + .09 * sin(d * 11.)) - .004 - d * .13; if (lane < .012 * (noise(p * 50.) - .3)) { float rut = smoothstep(1., .0, abs(abs(lane / (.004 + d * .13) + 1.) - .5) * 3.4); c = vec4(mix(mix(vec3(.07, .06, .055), vec3(.24, .2, .17), clouds(p * vec2(60., 130.), 4)), mix(vec3(.3, .33, .4), vec3(.62, .5, .42), exp(-d * 14.)), rut * smoothstep(.3, .75, clouds(vec2(p.x * 8., d * 26.), 3)) * .6), 1.); } }
  for (int i = 0; i < UPTO(7); i++) { float f = float(i), at = i < 4 ? -.62 + f * .052 : .5 + (f - 4.) * .085, high = (.15 + .1 * hash(vec2(f, 5.))) * (i < 4 ? .8 : 1.); vec2 t = fir((p - vec2(at, EDGE - .035)) / high, f * 5.3); if (t.x > 0.) c = vec4(mix(vec3(.01, .014, .018), vec3(.1, .13, .14), t.y * t.y), 1.); }
  vec2 q = (p - vec2(-.33, EDGE - .035)) / .11; // a farmhouse, someone's up
  float gable = max(abs(q.x + .42) - .4, max(-q.y, q.y - 1.05 + abs(q.x + .42) * 1.1)), side = box(q - vec2(.45, .3), vec2(.48, .3)), roof = max(max(.56 - q.y, q.y - 1.05), max(-.42 + (1.05 - q.y) * .9 - q.x, q.x - .98));
  float board = .8 + .25 * step(.14, fract(q.y * 15.)) - .25 * noise(vec2(q.x * 4., floor(q.y * 15.))); if (side < 0.) c = vec4(vec3(.2, .19, .2) * board, 1.); if (gable < 0.) c = vec4(vec3(.36, .33, .32) * board, 1.);
  if (roof < 0.) c = vec4(vec3(.15, .14, .17) * (.7 + .5 * hash(floor(vec2(q.x * 15. + .5 * mod(floor(q.y * 22.), 2.), q.y * 22.)))), 1.); if (box(q - vec2(.6, 1.12), vec2(.07, .17)) < 0.) c = vec4(.09, .08, .09, 1.);
  if (q.y > .5 && q.y < 1.1 && abs(q.y - 1.08 + abs(q.x + .42) * 1.1) < .035) c = vec4(.5, .45, .42, 1.);
  float post = abs(fract(p.x * 13.) - .5) / 13.; if (p.y < EDGE - .02 && p.y > EDGE - .075 && abs(p.x - .13) > .07 && abs(p.x + .33) > .13) if (post < .0018 || abs(p.y - EDGE + .036) < .0013 || abs(p.y - EDGE + .053) < .0013) c = vec4(vec3(.24, .22, .21) * (.6 + .7 * noise(p * vec2(200., 60.))), 1.); // a fence
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  vec4 land = pick(A, uv + vec2(wind(p) * .0035 * smoothstep(EDGE, .1, p.y), 0.)); vec2 roll = vec2(clouds(p * 3. + T * .03, 2), clouds(p * 3. + 9. - T * .02, 2)) - .5; vec3 c = vec3(0); float all = 0., veil = 0.;
  c = mix(vec3(.74, .55, .42), vec3(.33, .36, .47), smoothstep(EDGE - .02, EDGE + .17, p.y)); c = mix(c, vec3(.1, .13, .22), smoothstep(.36, .9, p.y)); c *= .82 + .36 * clouds(vec2(p.x * 1.3 + T * .01, p.y * 9.), 4);
  vec4 cloud = pick(B, vec2(uv.x * .92 + .04 + .03 * sin(T * .025), uv.y) + roll * .01); float thick = cloud.a * (.35 + 1.7 * cloud.b); c = over(c, cloud);
  for (int i = 0; i < 3; i++) { // far away, soft, and never often: light from inside the clouds
    float f = float(i), pause = 11. + f * 5., life = T / pause + f * .37, id = floor(life), u = fract(life) * pause; vec2 h = hash2(vec2(id, f + 3.)), at = vec2((h.x * .95 - .1) * HALF, .5 + .22 * h.y); // over the hills, not the house
    float on = smoothstep(0., .12, u) * exp(-u * 1.7) * (.8 + .2 * sin(u * 23.)); all += on; if (on < .004) continue;
    c += vec3(.62, .68, 1.) * on * thick * 1.5 * exp(-length((p - at) * vec2(1., 1.5)) * 4.2);
    if (h.y > .45 && p.y > EDGE - .01 && p.y < at.y) { float x = p.x - at.x - .12 * (clouds(vec2(p.y * 7., id * 3. + f), 4) - .45) - .03 * (noise(vec2(p.y * 60., id)) - .5); c += vec3(.8, .84, 1.) * on * exp(-u * 3.) * (smoothstep(.0022, .0, abs(x)) + .12 * exp(-abs(x) * 60.)); }
  }
  veil = noise(vec2(p.x * 2.1 - T * .02 + .25 * p.y, 5.)); c = mix(c, vec3(.25, .28, .36) * (1. + all * .5), smoothstep(.45, .8, veil) * smoothstep(.62, .3, p.y) * (.55 + .3 * noise(vec2(p.x * 60. + p.y * 12., T * .3)))); // rain over the hills
  c = over(c, vec4(land.rgb * (1. + all * 1.1), land.a));
  vec2 q = (p - vec2(-.33, EDGE - .035)) / .11; float pane = 0.; for (int i = 0; i < 3; i++) { vec2 z = q - (i == 0 ? vec2(-.42, .3) : i == 1 ? vec2(.2, .3) : vec2(.66, .3)); pane = max(pane, step(max(abs(z.x) - .1, abs(z.y) - .13), 0.) * (1. - .7 * step(min(abs(z.x), abs(z.y)), .012))); }
  c = mix(c, vec3(1., .72, .34), pane); return c + vec3(1., .6, .24) * (.16 + L * .05) * exp(-length((q - vec2(.1, .25)) * vec2(.8, 1.2)) * 1.7);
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
