float down(float x) { return .19 + .12 * smoothstep(-1., 1., x) + .012 * sin(x * 4.); }
vec4 sheet(int n, vec2 uv, vec2 p) {
  vec4 c = vec4(0); vec2 at = vec2(-.06, down(-.06) - .006), q = (p - at) / .25; if (abs(q.x) < .7 && q.y < 1.2) c = sitter(q, mix(vec3(.24, .27, .15), vec3(.7, .66, .4), step(.55, fract(q.x * 22. + q.y * 5.))), vec3(.07, .07, .08), vec3(.7, .45, .3), 1.);
  float d = down(p.x) - p.y; vec3 g = grass(p.x, d, .008, 14.); if (g.z == 0.) return c;
  float roll = clouds(vec2(p.x * 2.2, d * 6. + p.x), 3); vec3 grassy = mix(vec3(.13, .1, .02), vec3(.78, .56, .16), clamp(g.x * .55 + roll * .65 + .35 * exp(-d * 20.) - d * .8, 0., 1.)); grassy = mix(grassy, vec3(.3, .36, .1), .35 * noise(p * vec2(5., 9.)));
  float fall = smoothstep(.075, .0, abs(d - .012 - (p.x + .06) * .04) * (1.6 + 2. * step(d, .012))) * smoothstep(-.12, -.02, p.x) * smoothstep(.32, .05, p.x); return vec4(grassy * (1. - .72 * fall), 1.);
}
// The ribbon's threads at s across it (-1 to 1): their colour, and how much of them there is.
vec4 threads(float x, float s, float tilt) {
  float run = x * .7 - T * .05, fold = s + .22 * sin(x * 2.1 + s * 2.2 + T * .08), silk = 0., hue = 0.;
  for (int i = 0; i < 4; i++) { float k = float(i), n = noise(vec2(fold * (6. * pow(2.7, k)) + k * 7., run * (.5 + k * .3) + k * 3.)); silk += n * pow(.8, k); if (i < 2) hue += n * (.62 - k * .2); }
  silk /= 2.95; hue = fract(hue * 1.25 + fold * .32 + T * .008);
  vec3 a = vec3(1., .82, .26), b = vec3(1., .56, .38), d = vec3(.93, .6, .82), e = vec3(.6, .54, .86), g = vec3(.98, .92, .68), m = vec3(.46, .74, .74); a = mix(a, C[4], .4); e = mix(e, C[6], .4); b = mix(b, C[3], .3);
  float z = hue * 6.; vec3 col = mix(a, b, smoothstep(0., 1., z)); col = mix(col, d, smoothstep(1., 2., z)); col = mix(col, e, smoothstep(2., 3., z)); col = mix(col, m, smoothstep(3., 4., z)); col = mix(col, g, smoothstep(4., 5., z)); col = mix(col, a, smoothstep(5., 6., z));
  col *= .7 + .62 * silk + .12 * tilt; col += .2 * smoothstep(.62, .85, silk) * (1. + K * .5); return vec4(col, smoothstep(1.02, .82 - .3 * silk, abs(s)) * (.72 + .28 * smoothstep(.25, .55, silk)));
}
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(vec3(.46, .66, .68), vec3(.1, .32, .42), smoothstep(.25, 1., p.y));
  vec2 q = vec2(p.x * 1.1 - T * .01, p.y * 3.4 - p.x * .7); float f = clouds(q * 1.7 + 1.6 * clouds(q * 1.3 + 4., 3), 5); c = mix(c, mix(vec3(.86, .6, .46), vec3(1., .9, .74), smoothstep(.5, .8, f)), smoothstep(.52, .84, f) * smoothstep(.55, .85, p.y) * .85);
  float x = p.x, mid = .5 + .15 * sin(x * 3. + 2.6 + T * .06) + .05 * sin(x * 5.4 - T * .09) + .1 * x + L * .012, wide = .2 + .05 * sin(x * 2.3 + T * .07), tilt = cos(x * 3. + 2.6 + T * .06) * .45;
  float s = (p.y - mid) / wide; s += .07 * sin(x * 7. + s * 3. - T * .16); // where we are across the ribbon, -1 to 1
  if (abs(s) < 1.25) { vec4 k = threads(x, s, tilt); c = mix(c, k.rgb, k.a); }
  vec2 book = vec2(.028, down(-.06) + .172); float out_ = x - book.x; // the story leaves the book, and joins it
  c += vec3(1., .85, .5) * .3 * exp(-length(p - book) * 26.) * (1. + L * .6);
  if (out_ > 0.) {
    float t = smoothstep(0., .62, out_), y = mix(book.y + out_ * .25 + .05 * sin(out_ * 9. - T * .5) * smoothstep(0., .2, out_), mid - wide * .25, t * t), thin = .005 + .115 * pow(t, 1.35); float s2 = (p.y - y) / thin; if (abs(s2) < 1.25) { vec4 k = threads(x + .7, s2 * .9 + .3, .2); k.a *= smoothstep(1., .7, abs(s2)) * smoothstep(0., .015, out_) * smoothstep(1., .75, t); c = mix(c, k.rgb * 1.08, k.a); }
  }
  float still_ = smoothstep(.1, .18, abs(p.x + .02)), w = wind(p); vec4 land = pick(A, uv + vec2(w * .004 * still_ * smoothstep(.3, .1, p.y), 0.)); land.rgb *= 1. + w * .25 * smoothstep(.02, -.02, p.y - down(p.x));
  c = over(c, land); return c + vec3(1., .82, .5) * .05 * exp(-abs(p.y - down(p.x)) * 16.);
}
vec4 spot(float f, out vec4 v) { float k = fract(T * (.06 + .04 * hash(vec2(f, 2.))) + f * .31); v = vec4(vec2(.028, down(-.06) + .172) + vec2(k * .55, .17 * k * (hash(vec2(f, 6.)) * 1.7 - .35) + .02 * sin(k * 12. + f)), k, 0.); return vec4(v.xy, vec2(.012)); } // and some of its pages
vec4 bit(float f, vec4 v, vec2 p) { float k = v.z; vec2 q = spin(T * .8 + f) * (p - v.xy); return put(vec4(0), mix(vec3(1., .97, .86), C[4], .4 * step(.6, hash(vec2(f, 8.)))), smoothstep(.0012, -.0012, box(q, vec2(.0052, .0035) * (.6 + k))) * smoothstep(0., .06, k) * smoothstep(1., .8, k)); }
