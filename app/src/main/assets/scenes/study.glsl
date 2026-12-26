#define PANE vec4(-.42, .38, .4, .97)
#define LAMP vec2(.5, .6)
float inside(vec2 p) { return min(min(p.x - PANE.x, PANE.z - p.x), min(p.y - PANE.y, PANE.w - p.y)); }
vec3 wood(vec2 p, float run) { float g = clouds(vec2(p.x * run, p.y * 26.) + 1.4 * noise(p * vec2(3., 9.)), 5); return mix(vec3(.13, .062, .03), vec3(.5, .28, .14), g) * (.86 + .28 * noise(vec2(p.x * run * 5., p.y * 230.))); }
vec4 sheet(int n, vec2 uv, vec2 p) { // B: the evening outside, out of focus. A: the room, with a hole where the glass is
  if (n == 1) {
    vec3 c = mix(vec3(.38, .4, .5), vec3(.13, .19, .32), smoothstep(.5, .95, p.y)) * (.8 + .4 * clouds(p * vec2(2., 5.), 4));
    for (int i = 0; i < UPTO(3); i++) { float f = float(i), top = .72 - f * .075 + .09 * clouds(vec2(p.x * (3. + f * 2.) + f * 9., 2.), 3) - .04; c = mix(c, mix(vec3(.2, .27, .36), vec3(.05, .09, .11), f / 2.), smoothstep(.012, -.012, p.y - top)); }
    for (int i = 0; i < UPTO(26); i++) { vec2 h = hash2(vec2(float(i), 12.)); float r = .009 + .017 * hash(vec2(float(i), 4.)), d = length(p - vec2(mix(-.42, .42, h.x), .44 + .19 * h.y)); c += mix(vec3(1., .62, .26), vec3(1., .86, .6), h.y) * (smoothstep(r, r * .8, d) * (.2 + .16 * smoothstep(.5, 1., d / r))); }
    return vec4(c, 1.);
  }
  vec4 c = vec4(mix(vec3(.21, .17, .145), vec3(.27, .225, .19), clouds(p * vec2(9., 7.), 4)), 1.); float in_ = inside(p), glow = exp(-length((p - LAMP) * vec2(1., 1.1)) * 2.3); vec2 bar = abs(vec2(p.x + .01, p.y - .72));
  if (in_ > 0.) { c = vec4(0); if (min(bar.x, bar.y) < .0085) c = vec4(vec3(.42, .3, .2) * (.7 + .5 * smoothstep(.008, .0, min(bar.x, bar.y))), 1.);
    else { vec2 g = p * 34., id = floor(g), h = hash2(id), at = fract(g) - .5 - (h - .5) * .6; float r = .05 + .17 * h.y * h.y, d = length(at * vec2(1., .82)); if (h.x > .5 && d < r) c = put(vec4(0), mix(vec3(.2, .26, .34), vec3(.86, .9, .95), smoothstep(-.6, .7, dot(at, vec2(-.4, -.8)) / r)), .5 * smoothstep(r, r * .6, d)); } } // beads of rain
  else if (in_ > -.03) c = vec4(wood(p.yx, 3.) * (.95 + .4 * smoothstep(-.03, 0., in_)), 1.);
  if (p.y < .4 && p.y > .352 && abs(p.x + .01) < .47) c = vec4(wood(p, 3.) * mix(.6, 1.5, smoothstep(.368, .376, p.y)), 1.); // the sill
  for (int k = 0; k < 2; k++) { // curtains
    float s = k == 0 ? -1. : 1., edge = s * (p.x + .01) - .34 - .05 * smoothstep(1., .42, p.y) * (1. + .3 * sin(p.y * 5.)), out_ = s * (p.x + .01) - .52; if (edge > 0. && out_ < 0. && p.y > .3) { float fold = .5 + .5 * sin(edge * 170. + 1.5 * noise(vec2(p.y * 3., s))); c = vec4(mix(vec3(.1, .13, .13), vec3(.36, .42, .37), fold) * (.92 + .1 * noise(p * 500.)), 1.); } }
  if (p.x < -.55 || (p.x > .66 && p.y > .5)) { // shelves of books
    float side = p.x < 0. ? 0. : 1., high = .19, row = floor((p.y - .27) / high), y = fract((p.y - .27) / high) * high, x = p.x * 34.; c = vec4(vec3(.045, .03, .022), 1.);
    float id = floor(x), h = hash(vec2(id, row + side * 9.)), tall = .1 + .06 * hash(vec2(id, row + 3.)), wide = fract(x); if (h < .07) tall = .05;
    if (y < tall + .02 && y > .02) { vec3 dye = h < .2 ? vec3(.42, .12, .09) : h < .4 ? vec3(.1, .2, .24) : h < .55 ? vec3(.5, .36, .16) : h < .7 ? vec3(.13, .22, .13) : h < .85 ? vec3(.55, .48, .38) : vec3(.2, .11, .2);
      float up = (y - .02) / tall; c.rgb = dye * (.35 + .9 * sin(clamp(wide, .02, .98) * 3.14)) * (.85 + .25 * noise(p * vec2(300., 90.))); if (abs(up - .84) < .02 || abs(up - .16) < .016) c.rgb = mix(c.rgb, vec3(.8, .62, .3), .55); if (abs(up - .55) < .15 && abs(wide - .5) < .14 && h > .3) c.rgb = mix(c.rgb, vec3(.85, .7, .45), .4 * step(.45, noise(vec2(id, up * 60.)))); }
    if (y < .02) c = vec4(wood(p, 3.) * mix(.6, 1.25, smoothstep(.012, .018, y)), 1.); }
  if (abs(p.x + .555) < .009 || (abs(p.x - .665) < .009 && p.y > .5) || (p.x > .66 && abs(p.y - .5) < .009)) c = vec4(wood(p.yx, 3.) * 1.1, 1.);
  vec2 q = p - vec2(-.3, .376); // a plant on the sill
  if (q.y < .13) for (int i = 0; i < UPTO(13); i++) { float f = float(i), a = (f / 12. - .5) * 2.6, l = .1 + .06 * hash(vec2(f, 2.)); vec2 r = q - vec2(0., .05), d = vec2(sin(a), cos(a)); float t = clamp(dot(r, d) / l, 0., 1.); r.y += .05 * t * t * abs(sin(a)); float across = abs(dot(r, vec2(d.y, -d.x))), w = .013 * sin(3.14 * pow(clamp(dot(r, d) / l, 0., 1.), .7)); if (across < w) c = vec4(mix(vec3(.04, .1, .05), vec3(.27, .42, .2), t * .8 + .2 * step(.0015, across)), 1.); }
  if (q.y > 0. && q.y < .058 && abs(q.x) < .027 + q.y * .22) c = vec4(vec3(.62, .33, .2) * (1.05 - .6 * smoothstep(-.03, .04, -q.x)) * (q.y > .046 ? 1.15 : .9), 1.);
  if (p.y < .27) { // the desk
    float deep = p.y / .27; vec2 g = vec2(p.x / (1.25 - .45 * deep), deep * .4); c = vec4(wood(g, 2.2) * (.8 + .25 * deep), 1.); c.rgb *= 1. - .55 * smoothstep(.02, .0, .27 - p.y);
    c.rgb *= 1. - .45 * exp(-length((p - vec2(.7, .1)) * vec2(4., 14.)) * 1.3) - .45 * exp(-length((p - vec2(-.37, .115)) * vec2(9., 24.)) * 1.2) - .4 * exp(-pow(length((p - vec2(-.0, .075)) * vec2(3.4, 13.)), 4.));
  }
  q = (p - vec2(0., .125)); float w = .285 - q.y * .55, x = q.x / w, bow = .013 * sin(min(abs(x), 1.) * 3.14) - .004; // an open book
  if (abs(x) < 1.03 && q.y > -.068 && q.y < .072) c = vec4(.2, .07, .05, 1.);
  if (abs(x) < 1. && q.y - bow > -.062 && q.y - bow < .066) {
    float y = (q.y - bow + .062) / .128, line = pow(y, .86) * 15.; c = vec4(vec3(.93, .87, .74) * (.7 + .3 * smoothstep(0., .22, abs(x))) * (.95 + .07 * noise(p * 300.)), 1.); if (y < .05) c.rgb *= .8 + .2 * step(.5, fract(y * 60.));
    float in2 = min(abs(x) - .12, .9 - abs(x)); if (in2 > 0. && y > .13 && y < .9 && fract(line) < .36 && noise(vec2(x * 46., floor(line) * 7.)) > .3 && !(x > 0. && y < .3)) c.rgb = mix(c.rgb, vec3(.2, .16, .15), .62); }
  if (seg(p, vec2(.15, .105), vec2(.3, .152), .0042, .0042) < 0.) c = vec4(mix(vec3(.85, .55, .14), vec3(.55, .3, .07), step(0., (p.y - .105) - (p.x - .15) * .313)), 1.); if (seg(p, vec2(.138, .101), vec2(.15, .105), .0006, .004) < 0.) c = vec4(.75, .58, .4, 1.); // a pencil
  for (int i = 0; i < 4; i++) { float f = float(i), y0 = .1 + f * .036, m = .7 + .02 * sin(f * 4.), hw = .125 - f * .008; vec2 r = p - vec2(m, y0 + .018); if (box(r, vec2(hw, .0175)) < 0.) { vec3 dye = i == 0 ? vec3(.12, .2, .26) : i == 1 ? vec3(.46, .15, .1) : i == 2 ? vec3(.2, .27, .16) : vec3(.55, .4, .2); c = vec4(dye * (.75 + .5 * smoothstep(-.018, .014, r.y)) * (.88 + .2 * noise(p * vec2(80., 400.))), 1.); if (abs(abs(r.x) - hw * .74) < .003) c.rgb = mix(c.rgb, vec3(.85, .68, .36), .7); } } // and more of them
  q = p - vec2(-.37, .115); float rim = length(q * vec2(1., 3.4) - vec2(0., .1 * 3.4)); if (abs(length((q - vec2(-.06, .055)) * vec2(1., .9)) - .026) < .0065) c = vec4(vec3(.24, .33, .36), 1.); // a mug
  if (abs(q.x) < .054 - .006 * smoothstep(.03, 0., q.y) && q.y > -.012 * sqrt(max(0., 1. - q.x * q.x / .003)) && q.y < .1) c = vec4(mix(vec3(.11, .17, .2), vec3(.46, .57, .58), smoothstep(-.05, .05, q.x) * (.8 + .2 * noise(p * 90.))), 1.);
  if (rim < .054) c = vec4(rim < .047 ? vec3(.17, .08, .035) + .16 * smoothstep(.03, .0, length(q - vec2(.015, .1))) : vec3(.56, .65, .66), 1.);
  q = p - LAMP; if (length((p - vec2(.52, .2)) * vec2(1., 3.2)) < .062) c = vec4(vec3(.36, .25, .1) * (.7 + smoothstep(.17, .22, p.y)), 1.); if (abs(p.x - .52) < .0065 && p.y > .2 && p.y < .63) c = vec4(vec3(.72, .52, .22) * (.55 + .7 * smoothstep(.007, 0., abs(p.x - .518))), 1.);
  q.x -= .02; float shade = .1 - q.y * .55; if (abs(q.y) < .068 && abs(q.x) < shade) { float s = q.x / shade; c = vec4(mix(vec3(.95, .6, .26), vec3(1., .86, .56), exp(-length(vec2(s, (q.y + .02) * 11.)) * 1.2)) * (.9 + .1 * noise(vec2(asin(clamp(s, -1., 1.)) * 34., 2.))), 1.); if (abs(abs(q.y) - .064) < .004) c.rgb *= .72; return c; }
  if (c.a > .9) { float pool = exp(-length((p - vec2(.4, .13)) * vec2(1.5, 2.6)) * 1.5) * smoothstep(.29, .24, p.y); c.rgb *= vec3(.42, .42, .5) + vec3(1.35, .95, .56) * (glow * .95 + pool * .85); }
  return c;
}
vec4 spot(float f, out vec4 v) { // rain past the window, and drops that run down it
  vec2 h = hash2(vec2(f, 31.)); if (f >= 70.) { float life = T * (.03 + .03 * h.x) + h.y, y = fract(life); y += .03 * sin(y * 40.); v = vec4(mix(PANE.x, PANE.z, hash(vec2(f, floor(life)))), mix(PANE.w, PANE.y, y), 1., 0.); return vec4(v.xy, .0045, .02); }
  float life = T * (1.1 + .7 * h.x) + h.y * 7.; v = vec4(mix(PANE.x, PANE.z, hash(vec2(f, floor(life)))), mix(PANE.w, PANE.y, fract(life)), 0., h.x); return vec4(v.xy, .001, .016 + .02 * h.x);
}
vec4 bit(float f, vec4 v, vec2 p) {
  float on = step(0., inside(p)) * step(.0085, min(abs(p.x + .01), abs(p.y - .72))) * step(abs(p.x + .01), .34); if (on == 0.) return vec4(0);
  if (v.z > .5) { vec2 q = (p - v.xy) / vec2(.0045, .02); float head = length((p - v.xy + vec2(0., .013)) / vec2(.0042, .006)); return put(put(vec4(0), vec3(.75, .82, .9), .13 * smoothstep(1., .2, abs(q.x) * 1.7) * step(-.6, q.y) * smoothstep(1., -.5, q.y)), vec3(.85, .9, .95), .55 * smoothstep(1., .6, head)); }
  vec2 q = (p - v.xy) / vec2(.001, .016 + .02 * v.w); return put(vec4(0), vec3(.74, .82, .92), smoothstep(1., .2, abs(q.x)) * smoothstep(1., .3, abs(q.y)) * .2);
}
vec3 scene(vec2 uv, vec2 p) {
  vec4 room = pick(A, uv); vec3 c = pick(B, uv).rgb * (.94 + .08 * noise(vec2(T * .15, 3.))); c = over(c, room);
  vec2 s = p - vec2(-.37, .225); float up = s.y / .2, sway = (noise(vec2(up * 2.6 - T * .35, 4.)) - .5) * .07 * up, puff = noise(vec2((s.x - sway) * 34., up * 3. - T * .55)); c += vec3(.75, .72, .7) * .17 * puff * smoothstep(.0, .12, up) * smoothstep(1., .25, up) * smoothstep(.034 + .02 * up, 0., abs(s.x - sway));
  return c + vec3(1., .62, .27) * (.17 + .02 * noise(vec2(T * .8, 1.)) + L * .06) * exp(-length((p - LAMP) * vec2(1., 1.15)) * 4.2);
}
