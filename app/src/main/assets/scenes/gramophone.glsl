float crest(float x) { return .3 + .17 * exp(-pow((x - .04) * 2.3, 2.)) + .012 * sin(x * 9. + 1.) + .02 * noise(vec2(x * 7., 3.)); }
float fore(float x) { return .13 + .22 * smoothstep(.1, .95, x) + .2 * smoothstep(-.15, -.95, x) + .02 * noise(vec2(x * 6., 8.)); }
vec4 lawn(float x, float d, float size, float grow, vec3 dark, vec3 light, float few, float seed) {
  vec3 g = grass(x + seed, d, size, grow), f = heads(x + seed, d, size * 1.25, grow, few); if (g.z + f.z == 0.) return vec4(0);
  float patch_ = clouds(vec2(x * 3. + seed, d * 7.), 4), sun = smoothstep(.28, .66, patch_) * .75 + .5 * exp(-d * 16.);
  vec3 c = mix(dark, light, clamp(g.x * (.45 + sun) + (g.y - .5) * .22, 0., 1.));
  c = mix(c, vec3(.78, .72, .36), step(.88, g.y) * g.x * .7);
  if (f.z > 0.) c = mix(mix(vec3(.72, .22, .5), vec3(.98, .66, .82), f.x + .3 * f.y), vec3(.95, .9, .96), step(.8, f.y)) * (.62 + .5 * sun);
  return vec4(c, 1.);
}
vec4 sheet(int n, vec2 uv, vec2 p) {
  if (n == 1) { vec2 q = vec2(uv.x * HALF * 2., p.y); return cumulus(q * vec2(1., 1.25), normalize(vec2(-.5, .8)), mix(.93, 1.3, smoothstep(.3, .95, p.y)), vec3(.44, .55, .74), vec3(1., .98, .95)); }
  vec4 c = vec4(0); float d = crest(p.x) - p.y;
  vec2 q = (p - vec2(.03, crest(.03) - .012)) / .2; if (abs(q.x) < .7 && q.y < 1.2) { c = sitter(q, vec3(.93, .92, .9) * mix(.16, 1., step(.5, fract(q.y * 17.))), vec3(.17, .18, .22), vec3(.52, .34, .26), 0.); }
  q = (p - vec2(.24, crest(.24) - .012)) / .2; // a gramophone with a flower for a horn
  if (abs(q.x) < .8 && q.y < 1.3 && q.y > -.1) {
    float e = .008; vec3 brass = vec3(.86, .6, .22); vec2 from = vec2(.12, .34), axis = normalize(vec2(-.72, .6)), v = q - from; v = vec2(dot(v, axis), dot(v, vec2(axis.y, -axis.x))); float t = clamp(v.x / .62, 0., 1.), wide = .022 + .31 * pow(t, 2.4);
    PUT(box(q - vec2(.02, .11), vec2(.2, .1)) - .012, vec3(.4, .19, .1) * (.7 + .5 * smoothstep(.0, .22, q.y) + .25 * (noise(q * vec2(9., 90.)) - .5))) PUT(box(q - vec2(.02, .235), vec2(.23, .014)), vec3(.62, .34, .18)) PUT(box(q - vec2(.02, .262), vec2(.17, .009)), vec3(.05, .05, .06))
    PUT(seg(q, vec2(.17, .25), vec2(.21, .33), .016, .016), brass) PUT(seg(q, vec2(.21, .33), from, .018, .02), brass)
    if (v.x > 0. && v.x < .62) PUT(abs(v.y) - wide, mix(vec3(.42, .14, .3), vec3(1., .62, .74), smoothstep(-.9, .9, v.y / wide)) * (.86 + .14 * step(.5, fract(v.y / wide * 3.5))))
    vec2 m = vec2((v.x - .62) * 2.7, v.y); float a = atan(m.y, m.x), lip = length(m) - .3 - .035 * abs(cos(a * 4.)); PUT(lip, mix(vec3(1., .7, .82), vec3(.9, .4, .6), smoothstep(-.02, -.16, lip))) PUT(length(m) - .19, mix(vec3(.2, .04, .12), vec3(.8, .3, .5), smoothstep(.05, .2, length(m))))
  }
  vec4 far = lawn(p.x, d, .02, 4., vec3(.05, .11, .04), vec3(.5, .62, .2), .68, 0.); if (far.a > 0.) c = vec4(far.rgb * (1. - .55 * smoothstep(.02, .22, d) * smoothstep(-.1, .5, p.x + d)), 1.);
  vec4 near = lawn(p.x, fore(p.x) - p.y, .05, 3., vec3(.02, .06, .03), vec3(.3, .44, .12), .62, 7.); return near.a > 0. ? near : c;
}
vec3 scene(vec2 uv, vec2 p) {
  float low = min(crest(p.x), .5) - p.y, still_ = smoothstep(.07, .12, length((p - vec2(.05, crest(.04) + .08)) * vec2(1., .8))), w = wind(p);
  vec4 land = pick(A, uv + vec2(w * .009 * still_ * smoothstep(-.03, .12, low), 0.)); vec3 c = vec3(0);
  if (land.a < .995) {
    c = mix(vec3(.58, .76, .93), vec3(.1, .3, .64), smoothstep(.28, 1.05, p.y)); vec2 roll = vec2(clouds(p * 3. + T * .03, 2), clouds(p * 3. + 9. - T * .025, 2)) - .5;
    c = over(c, pick(B, vec2(uv.x + T * .0035, uv.y) + roll * .012));
  }
  if (land.a > 0.) land.rgb *= 1. + (smoothstep(.35, .7, clouds(vec2(p.x * 1.1 + T * .045, p.y * 2.), 2)) - .55) * .5 + w * .22; // shadows of clouds, and wind that turns the blades to the light
  c = over(c, land);
  return c * (.96 + L * .06);
}
vec4 spot(float f, out vec4 v) {
  if (f < 13.) { // flowers right before your eyes
    vec2 h = hash2(vec2(f, 2.)), h2 = hash2(vec2(f, 5.)); float r = .022 + .05 * h.y * h.y;
    vec2 at = vec2((fract(f * .381 + h.x * .2) * 2.3 - 1.15) * HALF, .02 + .32 * h2.x * smoothstep(.0, .8, abs(fract(f * .381 + h.x * .2) - .5) * 2.)); at.x += .016 * sin(T * .9 + f * 2.) + .02 * wind(at * 2.); at.y += .005 * sin(T * 1.3 + f);
    v = vec4(at, r, 0.); float top = at.y + r * 1.4; return vec4(at.x, top * .5 - .01, r * 1.4, top * .5 + .01);
  }
  f -= 13.; float life = T * (.05 + .02 * hash(vec2(f, 1.))) + f * .37, k = fract(life), high = hash(vec2(f, floor(life))); // what it plays: petals, more of them when it's loud
  v = vec4(vec2(.175 - (HALF + .3) * k * (.75 + .4 * high), crest(.24) + .135 + (.02 + .42 * high) * sqrt(k) * (1. - .45 * k) + .035 * sin(k * 11. + f * 2.) * smoothstep(0., .3, k)), k, high);
  return vec4(v.xy, vec2(f > 13. + L * 14. ? 0. : .013));
}
vec4 bit(float f, vec4 v, vec2 p) {
  vec4 b = vec4(0); vec2 q = p - v.xy;
  if (f < 13.) {
    vec2 h = hash2(vec2(f, 2.)), h2 = hash2(vec2(f, 5.)); float r = v.z; b = put(b, vec3(.16, .3, .1), smoothstep(.007, .0, abs(q.x + .02 * q.y)) * step(q.y, 0.) * .35);
    q = spin(h.x * .8 - .4) * q; q.y *= 1.35; float a = cosmos(q / r, h2.y * 6., .34); vec3 pink = mix(mix(vec3(.86, .3, .56), vec3(1., .7, .84), h2.y), C[4], .25);
    b = put(b, mix(pink * .8, pink, smoothstep(-r, r, q.y)), a * .86); b = put(b, vec3(.98, .8, .32), smoothstep(r * .4, 0., length(q)) * .75);
  } else {
    f -= 13.; q = spin(T * .9 + f) * q; q.x *= 1.9 + sin(T * 1.7 + f);
    b = put(b, mix(vec3(1., .74, .86), C[4], .5 * step(.6, v.w)), smoothstep(.0105, .006, length(q)) * smoothstep(0., .05, v.z) * smoothstep(1., .9, v.z) * .95);
  }
  return b * vec4(vec3(.96 + L * .06), 1.);
}
