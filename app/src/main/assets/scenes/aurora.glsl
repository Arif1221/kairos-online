const float SHORE = .25;
float peaks(float x, float seed) { float v = 0., a = .5; for (int i = 0; i < 5; i++) { v += a * (1. - abs(noise(vec2(x, seed)) * 2. - 1.)); x = x * 2.1 + 3.7; a *= .46; } return v; }
vec3 sky(vec2 p) {
  vec3 c = mix(C[2], C[1], smoothstep(SHORE, .6, p.y)); c = mix(c, C[0], smoothstep(.5, 1., p.y));
  c = lay(c, C[5], stars(p * 46., .11, .72) + stars(p * 24. + 7., .07, .8));
  for (int i = 0; i < 3; i++) {
    float f = float(i), x = p.x * (1.1 + f * .25) + f * 2.7;
    float low = .47 + f * .085 + .075 * sin(x * 2.1 + T * .13 + f * 2.) + .22 * (clouds(vec2(x * 1.3, T * .05 + f * 7.), 3) - .45), d = p.y - low; if (d < -.03) continue;
    float ray = noise(vec2(x * 22. + 4. * noise(vec2(x * 3., T * .16)), T * .3 + f * 9.)) * .6 + noise(vec2(x * 60., T * .5 + f)) * .4;
    float high = .13 + .3 * noise(vec2(x * 2.6, T * .1 + f * 3.)) + L * .08;
    float a = smoothstep(-.03, .02, d) * exp(-max(d, 0.) / high * 1.9) * (.3 + .9 * ray) * (.25 + 1.1 * smoothstep(.2, .8, noise(vec2(x * 1.4, T * .07 + f * 5.))));
    c = lay(c, mix(C[4], C[3], smoothstep(.25, 1.1, d / high)), a * (.72 - f * .1 + K * .12));
  }
  return c;
}
float bank(float x) { return .02 + .1 * smoothstep(.45, 1.05, abs(x) / HALF) + .02 * noise(vec2(x * 7., 3.)) + .006 * noise(vec2(x * 40., 5.)); }
vec4 sheet(int n, vec2 uv, vec2 p) { // B: the mountains, which the water shows too. A: the trees close by
  vec4 c = vec4(0); vec3 green = mix(C[2], C[3], .4);
  if (n == 1) for (int i = 0; i < UPTO(3); i++) { // each row darker than the one behind it, with mist at its feet
    float f = float(i), top = SHORE + (.58 - f * .21) * pow(peaks(p.x * (1.5 + f * .7) + 4. + f * 9., 2. + f * 3.), 1.6) * (.35 + .8 * noise(vec2(p.x * 1.3 + f * 5., 9.))) - .02; if (p.y > top) continue;
    float h = top - p.y; vec2 k = crags(vec2(p.x * (6. + f * 3.) + h * 2. + f * 5., p.y * (7. + f * 3.) - p.x * 1.5)); float snow = smoothstep(.5, .62, k.x + .55 * (p.y - SHORE) + .1 * noise(p * 90.) - f * .07) * smoothstep(.1, .5, k.y);
    vec3 rock = mix(C[6], mix(C[1], C[2], .8), k.y * (.9 - f * .25)); rock = mix(rock, mix(green, C[5], .3 + .3 * k.y), snow * (.62 - f * .16));
    c = vec4(mix(rock, mix(C[2], C[3], .2), smoothstep(.11, 0., p.y - SHORE) * (.6 - f * .22)), 1.);
  } else { // stones and snow at the water
    float d = bank(p.x) - p.y; if (d > 0.) { vec2 k = crags(p * vec2(17., 30.)); float snow = smoothstep(.55, .7, k.x + .22 * exp(-d * 30.) + .12 * noise(p * 60.)); c = vec4(mix(mix(C[0] * mix(.6, 1., D), C[2], k.y * .55), mix(green, C[5], .22 + .2 * k.y), snow * (.25 + .5 * k.y) * exp(-d * 5.)), 1.); }
  }
  for (int i = 0; i < UPTO(n == 1 ? 3 : 18); i++) {
    float f = float(i), at, high, foot, seed;
    if (n == 1) { float id = floor(p.x * 95.) + f - 1.; seed = id; at = (id + .5 + .7 * (hash(vec2(id, 4.)) - .5)) / 95.; high = (.018 + .036 * hash(vec2(id, 6.))) * (.6 + .8 * noise(vec2(at * 3., 2.))); foot = SHORE - .001; }
    else { seed = f; float side = mod(f, 2.) * 2. - 1., k = floor(f / 2.), h = hash(vec2(f, 3.)); at = side * (HALF * 1.02 - k * .062 - h * .035); high = (.66 - k * .058) * (.72 + .45 * hash(vec2(f, 8.))); foot = bank(at) - .012; }
    vec2 k = fir((p - vec2(at, foot)) / high, seed * 3.7); if (k.x > 0.) c = vec4(mix(C[0] * mix(.45, .9, D), mix(green, C[5], .12 * k.y), k.y * k.y * (n == 1 ? .3 : .42)), 1.);
  }
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  float d = SHORE - p.y, ripple = noise(vec2(p.x * 9. / (d + .12), (1. / (d + .06)) * 3. + T * .5)) - .5;
  vec2 up = p; if (p.y <= SHORE) up = vec2(p.x + ripple * .05 * d, SHORE + d * 1.5 + ripple * .11 * (d + .04)); vec4 far = pick(B, vec2(up.x / (HALF * 2.) + .5, up.y)); vec3 c = vec3(0); if (far.a < .996) c = sky(up); c = over(c, far);
  if (p.y <= SHORE) c = mix(c, C[1], .12 + d * .7) + (1. - D) * C[4] * .16 * smoothstep(.016, 0., d) + (1. - D) * C[4] * .1 * smoothstep(.62, .9, noise(vec2(p.x * 26., d * 190. + T * .8))) * (1. - d * 3.);
  return over(c, pick(A, uv + vec2(.0011 * sin(T * .6 + p.x * 4.) * smoothstep(.1, .6, p.y), 0.)));
}
