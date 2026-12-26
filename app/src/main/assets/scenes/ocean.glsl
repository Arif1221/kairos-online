bool box_(vec2 p, vec2 b) { return abs(p.x) < b.x && abs(p.y) < b.y; }
const float HOR = .5; const vec2 MOON = vec2(.36, .74), LAMP = vec2(-.463, HOR + .0745);
vec4 sheet(int n, vec2 uv, vec2 p) { // an island far out, with a lighthouse
  vec4 c = vec4(0); float x = p.x + .52, top = HOR + .05 * exp(-pow(x * 6., 2.)) * (.62 + .6 * noise(vec2(p.x * 22., 2.)) + .12 * noise(vec2(p.x * 90., 4.))) + .024 * exp(-pow((x + .15) * 9., 2.)) * (.6 + .6 * noise(vec2(p.x * 40., 7.))) - .002, d = top - p.y;
  vec2 q = p - vec2(LAMP.x, HOR + .036); float wide = mix(.0062, .0042, q.y / .034);
  if (abs(q.x) < wide && q.y > -.01 && q.y < .034) c = vec4(mix(mix(C[1], C[2], .5), C[5], smoothstep(-.7, .9, q.x / wide) * .8) * (.8 + .2 * step(.5, fract(q.y * 58.))), 1.);
  if (abs(q.x) < .0068 && abs(q.y - .0345) < .0011 || abs(q.x) < .0042 * smoothstep(.052, .044, q.y) && q.y > .0425) c = vec4(mix(C[1], C[3], .3), 1.);
  q.x += .019; if (box_(q - vec2(0., .001), vec2(.0085, .006)) || q.y > .006 && q.y < .013 && abs(q.x) < .011 * (.013 - q.y) / .007) c = vec4(mix(C[1], C[4], q.y > .006 ? .25 : .45 + 24. * q.x), 1.);
  if (box_(q - vec2(.002, .001), vec2(.0016, .0022))) c = vec4(1., .8, .46, 1.);
  if (d > 0.) { vec2 k = crags(vec2(p.x * 26., p.y * 44.)); float grass = smoothstep(.016, .002, d + .012 * noise(p * 70.)); c = vec4(mix(mix(C[0], C[3], k.y * .62), mix(C[1], C[4], .16 + .24 * k.y), grass) + (1. - D) * C[4] * .16 * smoothstep(.0035, .0, d) * noise(p * 160.), 1.); c.rgb = mix(c.rgb, mix(C[2], C[3], .6), .16 + .3 * smoothstep(.012, .0, p.y - HOR)); }
  return c * step(HOR - .001, p.y);
}
vec3 sky(vec2 p, float soft) {
  float y = clamp((p.y - HOR) / (1. - HOR), 0., 1.), d = length(p - MOON);
  vec3 c = mix(C[3], C[2], smoothstep(0., .3, y)); c = mix(c, C[1], smoothstep(.2, .65, y)); c = mix(c, C[0], smoothstep(.6, 1.1, y));
  c = lay(c, C[4], .5 * exp(-d * 5.) + .25 * exp(-d * 16.));
  c = lay(c, C[5], stars(p * 40., .09, .8) * smoothstep(.1, .4, d) * (1. - soft));
  float m = smoothstep(.066 + soft * .05, .062 - soft * .05, d);
  if (m > 0.) c = mix(c, C[5] * mix(moonface((p - MOON) / .064), 1., soft), m);
  vec2 q = vec2(p.x * 1.3 + T * .012, p.y * 5. - T * .003);
  float v = smoothstep(.42, .8, clouds(q + clouds(q * 1.7, 3) * .6, 5)) * smoothstep(1.02, .6, p.y);
  c = mix(c, mix(C[2], C[4], .25 + .75 * exp(-d * 3.4)), v * .72);
  c = over(c, pick(A, vec2(p.x / (HALF * 2.) + .5, p.y)));
  vec2 l = p - LAMP;
  float turn = pow(max(sin(T * .8), 0.), 24.);
  c = lay(c, vec3(1., .82, .5), (.0009 / (length(l) + .0012)) * (.35 + turn) + turn * .1 * exp(-abs(l.y) * 130.) * exp(-abs(l.x) * 3.));
  return c;
}
float swell(vec2 p) {
  float v = 0., a = .5; vec2 way = vec2(.8, .6);
  for (int i = 0; i < 5; i++) { float s = dot(p, way) + T * (.55 + float(i) * .22); v += a * (1. - abs(sin(s + noise(p * .7 + float(i) * 3.) * 2.4))); p = p * 1.75 + 5.; way = TURN * way; a *= .5; }
  return v;
}
vec3 scene(vec2 uv, vec2 p) {
  if (p.y > HOR) return sky(p, 0.);
  float d = HOR - p.y, far = .32 / (d + .012), e = .012 + far * .012;
  vec2 q = vec2(p.x * far * 9., far * 9. + 2.); q += (vec2(noise(q * .35 + T * .05), noise(q * .35 + 9.)) - .5) * 3.;
  float h = swell(q), gx = (swell(q + vec2(e, 0)) - h) / e, gy = (swell(q + vec2(0, e)) - h) / e, calm = .62 / (1. + far * .32);
  vec2 g = vec2(gx, gy) * calm;
  float skim = pow(1. - clamp(d * 1.7, 0., 1.), 3.);
  vec3 back = sky(vec2(p.x + g.x * .16, HOR + .02 + d * .8 + abs(g.y) * .13), 1.);
  vec3 c = mix(mix(C[6], C[1], h * .8), back, .2 + .62 * skim + .22 * clamp(g.y, 0., 1.));
  float path = exp(-pow((p.x - MOON.x) / (.05 + d * .42), 2.)), glint = smoothstep(.25, .95, h * (.62 + .6 * noise(q * vec2(5., 2.) + T)) + g.y * .22);
  c = lay(c, C[5], path * glint * (.5 + L * .4 + K * .15));
  c = lay(c, C[4], path * .12);
  c = lay(c, C[3], .16 * smoothstep(.72, 1., h) * (1. - skim)); // the crests
  c += (1. - D) * C[4] * .07 * (noise(q * vec2(9., 14.) + T * vec2(.6, 1.1)) - .5) * smoothstep(.03, .3, d); c = mix(c, C[3], exp(-d * 60.) * .55);
  return lay(c, vec3(1., .74, .42), .5 * exp(-d * 26.) * smoothstep(.012, 0., abs(p.x - LAMP.x + (noise(vec2(T, d * 90.)) - .5) * .02)));
}
