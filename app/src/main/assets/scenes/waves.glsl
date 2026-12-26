vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(C[1], C[0], uv.y);
  for (int i = 0; i < 9; i++) { // sheets, one before the other, each with its shadow on the one behind
    float f = float(i), top = 1.02 - f * .125 + .13 * sin(p.x * (1.5 + f * .11) + f * .75) + .045 * sin(p.x * 3.3 - f * 1.3);
    float d = (top - p.y) / sqrt(1. + pow(.2 * cos(p.x * 1.6 + f * .75), 2.));
    c *= 1. - (.55 - .3 * D) * exp(-max(-d, 0.) * 13.);
    vec3 lit = mix(mix(C[4], C[3], smoothstep(0., 5., f)), C[6], smoothstep(-.9, .9, p.x * .9 + sin(f * 1.1) * .7) * .75);
    vec3 sheet = mix(lit, mix(C[1], C[0], f / 12.), smoothstep(-.02, .3, d));
    sheet = lay(sheet, C[5], .3 * exp(-max(d, 0.) * 210.) * (.35 + .65 * smoothstep(.9, -.6, p.x)));
    c = mix(c, sheet, smoothstep(-.001, .001, d));
  }
  return c;
}
