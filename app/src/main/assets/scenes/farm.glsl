const float SKYLINE = .3;
#define HUT vec2(-.12, .262)
#define MILL vec2(.4, .62)
vec4 sheet(int n, vec2 uv, vec2 p) {
  vec4 c = vec4(0); float top = SKYLINE + .008 * noise(vec2(p.x * 5., 2.)), d = top - p.y;
  float woods = SKYLINE + .012 + .03 * noise(vec2(p.x * 8., 7.)) * smoothstep(.1, .7, abs(p.x)) + .008 * noise(vec2(p.x * 90., 3.)); if (p.y < woods) c = vec4(.2, .055, .04, 1.);
  vec2 m = p - vec2(MILL.x, SKYLINE - .02); float up = m.y / (MILL.y - SKYLINE + .02); // the mill's tower
  if (up > 0. && up < 1.) { float wide = mix(.062, .012, up), t = abs(abs(m.x) - wide) - .0022; float rung = fract(up * 6.), z = abs(abs(m.x) - wide * abs(rung * 2. - 1.)) - .0012; t = min(t, min(z, abs(rung - .5) * .055 - .001 + step(wide, abs(m.x)))); t = min(t, abs(m.x) - .0012); float on = ink(t); if (on > 0.) c = vec4(mix(c.rgb, vec3(.09, .03, .025), c.a > 0. ? on : 1.), max(c.a, on)); }
  vec3 g = grass(p.x, d, .013, 9.); if (g.z > 0.) c = vec4(mix(vec3(.045, .02, .018), vec3(.4, .16, .06), g.x * (.3 + .55 * exp(-d * 9.) + .35 * clouds(vec2(p.x * 4., d * 14.), 3)) + (g.y - .5) * .12) + vec3(.62, .25, .06) * smoothstep(.55, 1., g.x) * (.12 + .7 * exp(-d * 11.)) * g.y, 1.);
  vec2 q = (p - HUT) / .3; // the house: a gable towards us, its long side to the right
  float side = box(q - vec2(.44, .27), vec2(.3, .27)), front = max(max(abs(q.x + .17) - .31, -q.y), q.y - .54), gable = max(dot(vec2(abs(q.x + .17), q.y - 1.02), normalize(vec2(.5, .36))), .5 - q.y);
  float sag = .03 * sin((q.x - .1) * 3.4), roof = max(max(q.y - (1.02 - sag - .07 * smoothstep(-.17, .8, q.x)), .5 - q.y), max(-(q.x + .17 - (1.02 - q.y) * .72 * .98), q.x - (.8 + (1. - q.y) * .06)));
  float plank = .82 + .18 * step(.12, fract(q.y * 17.)) + .22 * (noise(vec2(q.x * 7., floor(q.y * 17.) * 3.1)) - .5) + .1 * noise(q * vec2(60., 8.)) - .2 * smoothstep(.55, .8, clouds(q * vec2(5., 34.), 4)) - .3 * smoothstep(.035, .0, length(fract(q * vec2(3.1, 17.)) - .5) * .3) * step(.7, hash(floor(q * vec2(3.1, 17.))));
  if (side < 0.) c = vec4(vec3(.3, .115, .06) * plank * (.55 + .6 * q.x), 1.);
  if (min(front, gable) < 0.) c = vec4(vec3(.16, .062, .045) * plank, 1.);
  if (roof < 0.) c = vec4(mix(vec3(.13, .05, .045), vec3(.62, .25, .1), smoothstep(.55, 1.02, q.y) * .8) * (.62 + .34 * smoothstep(.0, .5, fract(q.y * 26.)) * smoothstep(.0, .1, fract(q.x * 20. + .5 * mod(floor(q.y * 26.), 2.))) + .5 * (hash(floor(vec2(q.x * 20. + .5 * mod(floor(q.y * 26.), 2.), q.y * 26.))) - .4) + .2 * (noise(q * 60.) - .5)), 1.);
  float eave = abs(dot(vec2(abs(q.x + .17), q.y - 1.04), normalize(vec2(.5, .36)))) - .016; if (eave < 0. && q.y > .47 && q.y < 1.06 && abs(q.x + .17) < .42) c = vec4(.5, .2, .09, 1.);
  float porch = seg(q, vec2(-.56, .36), vec2(.12, .43), .022, .022); if (porch < 0.) c = vec4(.42, .17, .08, 1.); for (int i = 0; i < 4; i++) if (abs(q.x + .54 - float(i) * .19) < .011 && q.y < .38 && q.y > -.01) c = vec4(.1, .04, .03, 1.);
  float pipe = min(seg(q, vec2(.52, .9), vec2(.52, 1.16), .022, .022), min(seg(q, vec2(.52, 1.16), vec2(.6, 1.2), .022, .022), seg(q, vec2(.6, 1.2), vec2(.6, 1.28), .022, .03))); if (pipe < 0.) c = vec4(.1, .045, .04, 1.);
  vec2 k = (p - vec2(.17, .205)) / .115; k.x = -k.x; // an old lorry
  float lorry = min(min(box(k - vec2(.0, .42), vec2(.26, .2)), box(k - vec2(-.06, .74), vec2(.17, .14))), min(box(k - vec2(.62, .36), vec2(.36, .16)), box(k - vec2(-.34, .36), vec2(.12, .13)) - .02)); if (lorry < 0.) c = vec4(mix(vec3(.17, .07, .045), vec3(.72, .33, .13), .25 * step(.55, k.y) + smoothstep(.022, .0, -lorry) * smoothstep(.2, .5, k.y) + .3 * smoothstep(.2, .55, k.y) * step(.3, k.x)), 1.);
  if (box(k - vec2(-.06, .75), vec2(.12, .085)) < 0.) c = vec4(.75, .33, .1, 1.);
  float wheel = min(length(k - vec2(-.24, .14)), length(k - vec2(.72, .14))); if (wheel < .16) c = vec4(vec3(.03, .018, .016) + .1 * step(wheel, .06), 1.);
  return c;
}
vec3 sky(vec2 p) {
  float y = max(p.y - SKYLINE, 0.), deep = .34 / (y + .13); vec2 q = vec2(p.x * deep, deep * 1.7) * 1.55 + vec2(T * .012, T * .02);
  float w = clouds(q * .8, 3), f = clouds(q * vec2(1.3, 1.9) + w * 1.1, 3) * .62 + billow(q * vec2(2.4, 3.1) + w, 4) * .5, under = clouds(q * vec2(1.3, 1.9) + w * 1.1 + vec2(0., .2), 3) * .62 + billow(q * vec2(2.4, 3.1) + w + vec2(0., .3), 3) * .5;
  vec3 c = mix(vec3(1., .72, .2), vec3(.98, .42, .1), smoothstep(0., .22, y)); c = mix(c, vec3(.62, .3, .26), smoothstep(.2, .55, y)); c = mix(c, vec3(.3, .16, .2), smoothstep(.45, .75, y));
  float body = smoothstep(.4, .6, f), glow = clamp((under - f) * 2.8 + .5, 0., 1.);
  vec3 cloud = mix(vec3(.34, .07, .06), mix(vec3(1., .5, .1), vec3(1., .8, .3), exp(-y * 5.)), glow * smoothstep(.75, .05, y)); return mix(c, cloud, body * .88) + vec3(.5, .24, .04) * exp(-y * 13.);
}
vec3 scene(vec2 uv, vec2 p) {
  float w = wind(p); vec4 land = pick(A, uv + vec2(w * .005 * smoothstep(.24, .16, p.y), 0.)); vec3 c = vec3(0); if (land.a < .995) c = sky(p); vec2 h = (p - HUT) / .3;
  float rise = h.y - 1.28, thick = .035 + rise * .11, drift = .6 + rise * .34 + .16 * rise * (noise(vec2(rise * 1.6 - T * .35, 1.)) - .3); // smoke
  c = mix(c, vec3(.34, .15, .12), step(0., rise) * smoothstep(1.4, 0., rise) * smoothstep(thick, 0., abs(h.x - drift)) * (.3 + .5 * noise(vec2(h.x * 5., rise * 4. - T * .7))));
  c = over(c, land);
  float lamp = .88 + .12 * noise(vec2(T * 1.6, 1.)) + L * .12, panes = 0.; // the windows
  for (int i = 0; i < 6; i++) { vec2 at = i == 0 ? vec2(-.17, .77) : i == 1 ? vec2(-.17, .545) : i == 2 ? vec2(-.38, .19) : i == 3 ? vec2(-.17, .2) : i == 4 ? vec2(.03, .19) : vec2(.44, .28), s = i < 2 ? vec2(.038, .062) : i == 5 ? vec2(.05, .065) : vec2(.047, .085), q = h - at; float on = smoothstep(.004, -.004, box(q, s)); on *= 1. - .85 * smoothstep(.007, .003, min(abs(q.x), abs(q.y))); panes = max(panes, on); c += vec3(1., .5, .12) * .16 * lamp * exp(-length(q) * 9.); }
  c = mix(c, mix(vec3(1., .62, .16), vec3(1., .9, .5), noise(h * 9.)) * lamp, panes);
  for (int i = 0; i < 2; i++) { vec2 q = p - vec2(.052 + float(i) * .022, .244); float r = length(q * vec2(1., 1.2)); c += vec3(1., .82, .5) * (.0016 / (r + .0016) * smoothstep(.1, 0., r) + .22 * exp(-r * 22.)) * (.85 + .15 * lamp); }
  c += vec3(.95, .42, .1) * .34 * lamp * exp(-pow((p.y - .222) * 38., 2.)) * exp(-pow((p.x - .1) * 5.4, 2.)) * (.6 + .5 * noise(p * vec2(90., 40.))); // light on the grass
  return c;
}
vec4 spot(float f, out vec4 v) {
  if (f < 1.) { v = vec4(MILL, 0., 0.); return vec4(MILL, vec2(.2)); }
  f -= 1.; float life = T * (.03 + .03 * hash(vec2(f, 4.))) + f * .29; v = vec4((hash(vec2(f, floor(life))) * 2. - 1.) * HALF + .05 * sin(T * .5 + f), .02 + fract(life) * .55, fract(life), 0.); return vec4(v.xy, vec2(.006));
}
vec4 bit(float f, vec4 v, vec2 p) {
  vec2 m = p - v.xy; float r = length(m); vec4 b = vec4(0);
  if (f > .5) return vec4(vec3(1., .6, .22) * smoothstep(.005, 0., r) * .8 * sin(v.z * 3.14), 0.); // sparks
  float a = atan(m.y, m.x) + T * .55, k = 8., s = (fract(a / MAIN * k) - .5) * MAIN / k * r; // the mill's vanes
  float vane = max(abs(s + .004) - (.004 + .1 * r), max(.094 - r, r - .185)), arm = max(abs(s) - .002, r - .18); b = put(b, (vec3(.11, .035, .03) + vec3(.2, .06, .01) * step(0., s)) * (.7 + .6 * noise(vec2(s * 700., r * 34. + floor(a / MAIN * k) * 9.))), ink(min(vane, arm)));
  float shine = pow(abs(cos(atan(m.y, m.x) - .7)), 14.), groove = .5 + .5 * sin(r * 1500.); b = put(b, vec3(.045, .02, .022) + vec3(.03, .014, .01) * groove + vec3(.75, .36, .14) * shine * (.35 + .4 * groove) * (1. + K * .4), ink(r - .084)); // a record in the middle
  vec3 label = mix(C[3], C[4], step(.0, sin(a * 2.)) * .45) * 1.05; b = put(b, label, ink(r - .03)); b = put(b, vec3(.06, .02, .02), ink(abs(r - .02) - .0008) + ink(r - .004)); return b + vec4(C[4] * .1 * exp(-r * 16.) * (L + K * .5), 0.);
}
