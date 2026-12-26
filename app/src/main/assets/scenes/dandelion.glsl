#define HEAD_ vec2(HALF * .3, .56)
vec3 soft(vec2 p) { // a night far out of focus, lit by the clock itself
  float r = length(p - HEAD_); vec3 c = mix(vec3(.03, .05, .13), vec3(.012, .016, .05), p.y); c = mix(c, vec3(.11, .1, .27), .75 * smoothstep(.4, .8, clouds(p * 2.1 + 3., 4)) * smoothstep(-.1, .5, p.y)); c += vec3(.2, .27, .42) * exp(-r * 3.4);
  for (int i = 0; i < 40; i++) { float f = float(i); vec2 h = hash2(vec2(f, 3.)), at = vec2((h.x * 2.2 - 1.1) * HALF, h.y * h.y * .42 - .03); float near = exp(-length(at - HEAD_) * 1.7), k = .012 + .042 * hash(vec2(f, 9.)), d = length(p - at); float disc = smoothstep(k, k * .84, d) * (.55 + .45 * smoothstep(k * .4, k, d)); c += mix(vec3(.12, .32, .34), vec3(.75, .8, 1.), near) * disc * (.06 + .3 * near); }
  for (int k = 0; k < 3; k++) { float f = float(k), d = .12 + .04 * noise(vec2(p.x * 5. + f * 4., f)) - f * .045 - p.y; vec3 g = grass(p.x + f * 3., d, .06 + f * .035, 2.); if (g.z > 0.) c = mix(vec3(.008, .02, .035), vec3(.2, .33, .38) * (.5 + 1.7 * exp(-abs(p.x - HEAD_.x) * 2.4)) * (.6 + .8 * g.y), g.x * (.35 + .65 * g.x) * (.85 - f * .2)); }
  return c;
}
vec4 sheet(int n, vec2 uv, vec2 p) {
  if (n == 1) return vec4(soft(p), 1.);
  vec2 q = p - vec2(HALF * .3, .56); float r = length(q), a = atan(q.y, q.x); vec4 c = vec4(0);
  float stem = abs(q.x + .1 * q.y * q.y - .02 * q.y) - .0085; if (q.y < 0. && stem < 0.) c = vec4(mix(vec3(.08, .14, .16), vec3(.5, .62, .6), smoothstep(-.008, .008, q.x)) * (.35 + .75 * exp(q.y * 3.)), 1.);
  float glow = 0., thread = 0.; // the clock: rings of little umbrellas, each on its thread
  for (int k = 0; k < 6; k++) { float f = float(k), many = 15. + f * 6., out_ = .068 + f * .0245, u = a / MAIN * many + f * .37, id = floor(u); vec2 h = hash2(vec2(id, f)); if (f > 3. && h.x < .2 && a > .1 && a < 1.7) continue; // some have flown already
    float ang = (id + .5 + (h.x - .5) * .5 - f * .37) / many * MAIN, len = out_ * (.94 + .12 * h.y); vec2 dir = vec2(cos(ang), sin(ang)), v = vec2(dot(q, dir), dot(q, vec2(-dir.y, dir.x)));
    if (v.x > .018 && v.x < len) thread += .5 * smoothstep(.0014, .0004, abs(v.y)); vec2 t = v - vec2(len, 0.); float tr = length(t), ta = atan(t.y, t.x); if (tr < .036) thread += (.35 + .65 * step(0., t.x)) * smoothstep(.36, .1, abs(fract(ta * 2.9) - .5)) * smoothstep(.036, .024, tr) * smoothstep(0., .005, tr) * .85; }
  thread = min(thread, 1.); float ball = smoothstep(.225, .1, r); float seas = clouds(q * 11. + 4., 4); vec3 white = mix(vec3(.6, .68, .9), vec3(1., .98, .9), smoothstep(.2, .02, r) * .7 + .3 * seas); white *= .8 + .4 * smoothstep(.35, .6, seas); float all = max(thread * .92, ball * (.3 + .25 * smoothstep(.35, .62, seas))); c = vec4(mix(c.rgb, white, c.a > 0. ? all : 1.), max(c.a, all));
  float core = length(q * vec2(1., 1.15)) - .021; if (core < 0.) c = vec4(mix(vec3(.2, .15, .06), vec3(.62, .5, .26), noise(q * 260.)), 1.); return c;
}
vec3 scene(vec2 uv, vec2 p) {
  vec2 calm = vec2(sin(T * .21), cos(T * .17)) * .006; vec3 c = pick(B, (uv + calm + vec2(wind(p * .6), 0.) * .02 * smoothstep(.0, .3, p.y))).rgb; c += vec3(.8, .88, 1.) * (stars(p * 34. + 3., .075, .8) + .7 * stars(p * 58., .1, .8)) * smoothstep(.2, .5, p.y) * .8;
  float ringy = length(p - HEAD_); c += vec3(.62, .72, 1.) * (.16 + L * .2 + K * .1) * exp(-ringy * 4.6); c += rainbow(clamp((ringy - .37 - L * .02) / .09, 0., 1.)) * (.11 + L * .1 + K * .05); // a halo, as around the moon
  float sway = .035 * sin(T * .55) + .018 * sin(T * 1.27 + 1.); vec2 foot = vec2(HALF * .3, -.5), q = spin(sway) * (p - foot) + foot; vec2 at = vec2(q.x / (HALF * 2.) + .5, q.y);
  if (at.x > 0. && at.x < 1. && at.y > 0. && at.y < 1.) c = over(c, pick(A, at));
  return c;
}
vec4 spot(float f, out vec4 v) { // seeds that let go, and turn into stars
  vec2 h = hash2(vec2(f, 21.)); float life = T * (.028 + .018 * h.x) + h.y, k = fract(life), big = .55 + 1.3 * h.x * h.x; vec2 from = HEAD_ + vec2(.12, .1) * (h - .2);
  v = vec4(from + vec2(-1.5 * HALF * k * (.7 + .6 * h.y), .42 * k * (h.x - .1) + .05 * sin(k * 9. + f * 3.)), k, big); return vec4(v.xy, vec2(.06 * big));
}
vec4 bit(float f, vec4 v, vec2 p) {
  float k = v.z, big = v.w; vec2 w = (p - v.xy) / big, s = spin(.45 * sin(T * .7 + f) - .5) * w; float r = length(s); if (r > .06) return vec4(0);
  float blur_ = .0012 + .0035 * abs(big - 1.), a = atan(s.y, s.x), on = smoothstep(blur_, 0., abs(s.x) - .0004) * step(-.04, s.y) * step(s.y, 0.) * .6 + step(0., s.y) * smoothstep(.36, .05, abs(fract(a * 3.2) - .5)) * smoothstep(.03, .018, r) * .8 + smoothstep(.0045, .002, length((s + vec2(0., .04)) * vec2(1.5, .6))) * .7;
  float star = smoothstep(.45, .85, k); vec4 b = put(vec4(0), vec3(1., .98, .9), clamp(on, 0., 1.) * smoothstep(0., .08, k) * (1. - star) * .9);
  return b + vec4(mix(vec3(1., .95, .8), C[4], .35) * star * smoothstep(1., .92, k) * (.7 + .3 * sin(T * 2. + f * 3.)) * (.0016 / (r + .0018) * smoothstep(.05, 0., r) + .5 * (exp(-abs(w.x) * 900. - abs(w.y) * 90.) + exp(-abs(w.y) * 900. - abs(w.x) * 90.))), 0.);
}
