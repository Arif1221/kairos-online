float pool(vec2 p) {
  vec2 q = p * 1.05;
  for (int i = 1; i < 5; i++) { float n = float(i); q += vec2(.55 / n * sin(n * 1.6 * q.y + T * .07 + n), .5 / n * cos(n * 1.4 * q.x - T * .06 + n * 2.)); }
  return .5 * sin(q.x * 1.5 + q.y) + .3 * sin(q.y * 2.2 - q.x * .7);
}
vec3 scene(vec2 uv, vec2 p) {
  float h = pool(p), e = .006;
  vec3 n = normalize(vec3(h - pool(p + vec2(e, 0)), h - pool(p + vec2(0, e)), e * 2.));
  float sky = .5 + .5 * sin(n.y * 3.8 + n.x * 2. + h * 1.4); // what it mirrors: bands of light and dark
  vec3 c = mix(mix(C[0], C[1], .5), mix(C[2], C[6], smoothstep(-.6, .7, n.x)), smoothstep(.1, .75, sky));
  c = mix(c, C[3], smoothstep(.62, .95, sky) * .75); c = mix(c, C[4], pow(1. - n.z, 3.) * .5);
  float a = max(dot(n, normalize(vec3(-.45, .6, .9))), 0.), b = max(dot(n, normalize(vec3(.7, -.35, .8))), 0.);
  c = lay(c, C[5], pow(a, 16.) * (.26 + L * .16) + pow(b, 24.) * .1);
  return lay(c, vec3(1), pow(a, 90.) * (.42 + K * .1));
}
