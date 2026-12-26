vec3 scene(vec2 uv, vec2 p) {
  vec2 q = TURN * p * 1.3 + 3.; vec2 w = vec2(clouds(q, 5), clouds(q + 5.2, 5)) - .5; vec2 v = q + 1.5 * w;
  float a = clouds(v * 1.1, 6), b = clouds(v * 1.7 + 9., 5), s = dot(v, vec2(.75, 1.)) * 1.7 + b * 1.5;
  vec3 c = mix(C[0], C[2], smoothstep(.3, .72, a)); c = mix(c, C[6], smoothstep(.45, .72, b) * .6);
  c *= mix(.72, .9, D) + mix(.5, .12, D) * pow(.5 + .5 * sin(s * 5.), 2.); // layers in the stone
  c = lay(c, C[3], .16 * smoothstep(.5, .75, clouds(v * 5., 4)));
  float glow = .5 + .5 * sin(dot(p, vec2(5., 8.)) + b * 14.); // the metal catches the light in places
  vec2 u = q + 1.2 * (vec2(clouds(q, 2), clouds(q + 5.2, 2)) - .5); float r = dot(u, vec2(.9, .8)) * 1.5 + clouds(u * 1.4 + 9., 3) * 1.3 + .02 * noise(q * 22.);
  for (int i = 0; i < 2; i++) {
    float f = float(i), run = r * (.6 + f * .9) + f * .37, line = abs(fract(run) - .5) / max(fwidth(run) * R.y, .3), wide = .011 * pow(noise(q * 2.1 + 20. + f * 9.), 2.5) + .0009;
    float there = smoothstep(.32, .6, noise(q * 1.5 + 40. + f * 13.));
    c *= 1. - .3 * exp(-line * 40.) * there * (1. - D * .6);
    c = mix(c, mix(C[4] * (1. - D * .3), C[5], glow), smoothstep(wide + .002, wide, line) * there * (1. - f * .35));
  }
  return c;
}
