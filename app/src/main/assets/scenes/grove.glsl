float ground(float x) { return .2 + .035 * sin(x * 3. + 2.) + .05 * noise(vec2(x * 3., 1.)); }
#define TRUNK (HALF * .34)
float bole(vec2 p) { // the great tree
  vec2 q = p - vec2(TRUNK, .16); float bark = (noise(vec2(q.x * 40. + q.y * 6., q.y * 9.)) - .5) * .014;
  float d = abs(q.x + .03 * sin(q.y * 5.) - .03 * q.y) - (.062 + .13 * exp(-q.y * 11.) + .05 * smoothstep(.3, .75, q.y)) + bark; d = max(d, q.y - .66);
  vec2 k = vec2(TRUNK, .66);
  d = min(d, seg(p, k + vec2(-.01, .02), k + vec2(-.2, .13), .05, .03) + bark); d = min(d, seg(p, k + vec2(-.2, .13), k + vec2(-.46, .1), .03, .015) + bark); d = min(d, seg(p, k + vec2(-.46, .1), k + vec2(-.8, .17), .015, .004) + bark);
  d = min(d, seg(p, k + vec2(-.3, .12), k + vec2(-.52, .27), .014, .004) + bark); d = min(d, seg(p, k + vec2(-.42, .1), k + vec2(-.6, .02), .009, .002) + bark);
  d = min(d, seg(p, k + vec2(.03, .0), k + vec2(.2, .16), .05, .028) + bark); d = min(d, seg(p, k + vec2(.2, .16), k + vec2(.5, .14), .028, .01) + bark); d = min(d, seg(p, k + vec2(.3, .15), k + vec2(.46, .02), .013, .003) + bark);
  d = min(d, seg(p, k, k + vec2(-.06, .4), .05, .04) + bark); return min(d, seg(p, k + vec2(.04, 0.), k + vec2(.1, .4), .04, .03) + bark);
}
vec4 sheet(int n, vec2 uv, vec2 p) {
  vec4 c = vec4(0); vec2 sun = vec2(-.12, .97), to = normalize(sun - p); float near = exp(-length(p - sun) * 2.1);
  float t = bole(p); if (t < .002) { float e = .008; float side = clamp((bole(p + vec2(-e, e * .6)) - t) / e, -1., 1.); vec3 bark = mix(vec3(.022, .035, .03), vec3(.3, .23, .11), smoothstep(-.2, 1., side) * (.18 + near)) * (.6 + .7 * noise(vec2(p.x * 120., p.y * 22.))); c = vec4(bark, ink(t)); }
  float roof = p.y - (.76 - .1 * smoothstep(.1, 1., abs(p.x - TRUNK * .6)) + .2 * (noise(vec2(p.x * 3.4, 4.)) - .5)) + .28 * (clouds(p * 5., 3) - .46);
  float open_ = smoothstep(.05, .3, length((p - sun) * vec2(.8, 1.)));
  float d = ground(p.x) - p.y; vec3 g = grass(p.x, d, .034, 5.);
  if (g.z > 0.) c = vec4(mix(vec3(.012, .03, .022), mix(vec3(.2, .28, .1), vec3(.62, .56, .22), exp(-abs(p.x + .12) * 3.)), g.x * (.35 + .5 * noise(p * vec2(7., 16.)))), 1.);
  for (int i = -1; i < UPTO(10); i++) { // the crown of the tree, then red bushes, the far ones first
    if (i < 0 ? p.y < .45 : p.y > .5) continue; float f = float(max(i, 0)); vec2 h = hash2(vec2(f, 31.)); float x = (fract(f * .618 + .13) * 2.2 - 1.1) * HALF, y = ground(x) + .005 - f * .022, r = .035 + .009 * f + .03 * h.x; if (abs(x + .1) < .17 && f > 3.) x += .3 * sign(x + .1);
    vec2 q = p - vec2(x, y); float body = r * .8 - length(q * vec2(.72, 1.)) + .05 * (noise(p * 24. + f) - .5);
    bool crown = i < 0; vec4 b = foliage(p + f * .37, crown ? roof * 1.1 - (1. - open_) * .1 : body * 1.6 - .02, crown ? 68. : 92. - f * 4.5, crown ? vec3(.02, .035, .024) : vec3(.07, .014, .02), crown ? mix(vec3(.24, .16, .055), vec3(1., .7, .26), near * 1.7) : mix(vec3(.72, .1, .08), vec3(1., .34, .2), h.y * exp(-abs(x) * 1.2)), to); if (b.a > 0.) c = b;
  }
  vec2 q = (p - vec2(-.1, .125)) / .235; // a stag, made of light
  if (abs(q.x) < .8 && q.y < 1.5 && q.y > -.05) {
    float w = min(seg(q, vec2(-.17, .52), vec2(.17, .53), .115, .105), min(seg(q, vec2(-.2, .56), vec2(-.31, .82), .08, .048), seg(q, vec2(-.31, .85), vec2(-.44, .79), .046, .024)));
    w = min(w, min(seg(q, vec2(-.21, .46), vec2(-.23, .24), .045, .022), min(seg(q, vec2(-.23, .24), vec2(-.215, .02), .02, .017), min(seg(q, vec2(-.13, .46), vec2(-.1, .25), .045, .022), seg(q, vec2(-.1, .25), vec2(-.14, .02), .019, .016)))));
    w = min(w, min(seg(q, vec2(.2, .5), vec2(.26, .28), .075, .024), min(seg(q, vec2(.26, .28), vec2(.225, .02), .021, .017), min(seg(q, vec2(.15, .48), vec2(.18, .26), .06, .022), seg(q, vec2(.18, .26), vec2(.14, .02), .019, .016)))));
    w = min(w, min(seg(q, vec2(.265, .58), vec2(.32, .5), .03, .014), seg(q, vec2(-.285, .88), vec2(-.2, .9), .022, .006)));
    for (int i = 0; i < 2; i++) { vec2 k = q - vec2(-.31 + float(i) * .03, .89); k.x -= .02 * float(i); float far = 1. - .1 * float(i); k /= far; w = min(w, min(min(seg(k, vec2(0), vec2(.1, .14), .013, .012), seg(k, vec2(.1, .14), vec2(.12, .3), .012, .01)), min(min(seg(k, vec2(.12, .3), vec2(.04, .46), .01, .004), seg(k, vec2(.03, .05), vec2(-.09, .12), .01, .004)), min(seg(k, vec2(.1, .14), vec2(-.02, .24), .01, .004), seg(k, vec2(.12, .27), vec2(.21, .38), .01, .004))))); }
    float on = smoothstep(.01, -.01, w) * smoothstep(-.02, .1, q.y + .1 * (noise(p * 70.) - .5)); vec3 light = mix(vec3(1., .97, .8), vec3(.72, .66, .42), smoothstep(-.0, -.07, w)) * (.82 + .3 * smoothstep(.2, .9, q.y) + .2 * (noise(q * 14.) - .5)); c = vec4(mix(c.rgb, light, c.a > 0. ? on : 1.), max(c.a, on));
  }
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  vec2 sun = vec2(-.12, .97), v = p - sun; float far = length(v), a = atan(v.x, -v.y);
  vec3 c = mix(vec3(.05, .1, .09), vec3(.32, .4, .32), exp(-far * 1.5)); c += vec3(.95, .7, .32) * exp(-far * 5.5) * .9;
  for (int i = 0; i < 3; i++) { float f = float(i), x = p.x * (4.2 - f * .9) + f * 3.7 + .1 * sin(p.y * 4. + f), id = floor(x), h = hash(vec2(id, f + 3.)); c = mix(c, c * (.72 - f * .13), smoothstep(.02, -.01, abs(fract(x) - .3 - h * .4) - (.03 + .05 * h) * (1. + .7 * exp(-max(p.y - .2, 0.) * 9.))) * step(.3, h)); } // more trees, deep in the mist
  float fog = clouds(p * 2.6 + vec2(T * .03, -T * .012), 4); c = mix(c, vec3(.5, .56, .44), smoothstep(.35, .8, fog) * .42 * exp(-far * .9));
  float beams = smoothstep(.36, .8, noise(vec2(a * 9. + T * .02, T * .05)) * .62 + noise(vec2(a * 23. - T * .03, 5. + T * .07)) * .38) * smoothstep(1.35, .1, far) * smoothstep(1.5, .3, abs(a));
  c += vec3(.62, .6, .4) * beams * .42;
  float w = wind(p); vec4 land = pick(A, uv + vec2(w, w * .4) * .006 * (smoothstep(.62, .8, p.y) + smoothstep(.3, .15, p.y) * smoothstep(.12, .2, abs(p.x + .1))));
  land.rgb *= 1. + smoothstep(.55, .85, noise(p * 30. + T * vec2(.3, .5))) * .35;
  c = over(c, land);
  c += vec3(.62, .55, .32) * beams * (.24 + L * .16 + K * .05) * (.6 + .6 * fog); c += vec3(.5, .36, .14) * exp(-far * 3.4) * .55;
  c = mix(c, vec3(.36, .42, .34), .3 * smoothstep(.34, .12, p.y) * smoothstep(.04, .2, p.y) * smoothstep(.3, .75, clouds(vec2(p.x * 2. - T * .04, p.y * 6.), 3)));
  vec2 deer = (p - vec2(-.12, .27)) * vec2(1., .8); c += vec3(1., .86, .5) * (.2 + L * .22 + K * .08) * exp(-length(deer) * 9.);
  for (int i = 0; i < 7; i++) { // lanterns on strings; the music turns them up
    float f = float(i); vec2 h = hash2(vec2(f, 55.)); float x = (fract(f * .381 + .06) * 1.9 - .95) * HALF, y = .5 + .17 * h.x; if (abs(x - TRUNK) < .1) x -= .2; x += (.8 - y) * .09 * sin(T * (.5 + .2 * h.y) + f * 2.); vec2 q = p - vec2(x, y); float r = .015 + .008 * h.y;
    c = mix(c, vec3(.05, .05, .03), smoothstep(.0016, .0004, abs(q.x - q.y * .05)) * step(r, q.y) * step(p.y, .84) * .8); float on = .62 + .2 * sin(T * .8 + f * 2.4) + L * .5 + K * .25; vec3 warm = mix(vec3(1., .66, .24), C[4], .4 * step(.55, h.y));
    c += warm * on * .34 * exp(-length(q) * 17.); c = mix(c, mix(warm, vec3(1., .95, .75), smoothstep(r, 0., length(q))) * min(on + .25, 1.15), smoothstep(.0015, -.0015, box(q, vec2(r * .5, r * .75)) - r * .4)); c = mix(c, vec3(.1, .06, .03), smoothstep(.001, -.001, box(q - vec2(0., r * 1.15), vec2(r * .55, r * .12))));
  }
  float mote = stars(p * 26. + vec2(T * .05, T * .09), .07, .74); return c + vec3(1., .85, .5) * mote * beams * .8;
}
vec4 spot(float f, out vec4 v) { // leaves coming down
  vec2 h = hash2(vec2(f, 77.)); float life = T * (.035 + .03 * h.x) + h.y, k = floor(life);
  v = vec4((hash(vec2(f, k)) * 2. - 1.) * HALF + .06 * sin(T * .7 + f * 4.) + fract(life) * .12, 1.05 - fract(life) * 1.0, h); return vec4(v.xy, vec2(.035));
}
vec4 bit(float f, vec4 v, vec2 p) {
  float big = .006 + .011 * v.w * v.w; vec2 q = spin(T * (.5 + v.z) + f * 3.) * (p - v.xy); q.y *= 1.6 + 1.3 * sin(T * 1.6 + f * 2.);
  return put(vec4(0), mix(vec3(.5, .06, .03), vec3(1., .42, .14), v.z * .5 + .3 * exp(-length(p - vec2(-.12, .97)) * 1.2)), smoothstep(big, big * .55, length(q) + .25 * abs(q.x)) * .95);
}
