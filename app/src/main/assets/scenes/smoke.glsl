vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(C[1], C[0], smoothstep(.1, .95, length(p - vec2(.2, .5))));
  for (int k = 0; k < 3; k++) { // three veils that curl past each other
    float f = float(k); vec2 q = (p - vec2(0, .5)) * (1.5 + f * .35) + vec2(f * 2.1, f * 1.3);
    for (int i = 1; i < 6; i++) { float n = float(i); q.x += .52 / n * sin(n * 1.7 * q.y + f * 2. + .6 + T * (.05 + .012 * n)); q.y += .46 / n * cos(n * 1.45 * q.x + f * 3.1 - T * (.045 + .01 * n)); }
    float s = q.y * 1.15 + q.x * .35, body = exp(-pow(sin(s * 1.6 + f) * 1.9, 2.)), thread = .5 + .5 * sin(s * 24. + q.x * 5.);
    vec3 ink = mix(mix(C[3], C[6], smoothstep(-.8, .9, sin(q.x * 1.2 + f * 2.))), C[4], body * body * .55);
    ink = mix(ink, ink * ink * .82, D);
    c = lay(c, ink, body * (.22 + .2 * thread + L * .1) * (1. - f * .16) * (1. + D * .5));
    c = lay(c, mix(C[5], vec3(1), .4), .42 * pow(body, 7.) * pow(thread, 3.));
  }
  return c;
}
