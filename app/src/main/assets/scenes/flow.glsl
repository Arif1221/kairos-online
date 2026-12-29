float sweep(vec2 p) { // long folds in an S, each lapping over the next: they rise slowly and drop at once
  float a = clouds(p * .6 + vec2(T * .02, 40.), 3), u = (p.y * 1.15 - p.x * .5 + .3 * sin(p.x * 1.7 + .9 + T * .05) + a * .55) * 11. - T * .08;
  return (.5 * sin(u + .85 * sin(u)) + .16 * sin(u * .47 + 2. - T * .05) + .1 * sin(u * 2.1 + p.x * 2.2 + T * .08)) * (.06 + .12 * smoothstep(.25, .7, clouds(p * .8 + 80., 2)));
}
vec3 scene(vec2 uv, vec2 p) {
  float h = sweep(p), e = .004;
  vec3 n = normalize(vec3(h - sweep(p + vec2(e, 0)), h - sweep(p + vec2(0, e)), e * .8)), l = normalize(vec3(-.4, .62, .66));
  float lit = max(dot(n, l), 0.), face = max(dot(n, normalize(l + vec3(0, 0, 1))), 0.);
  vec3 cloth = mix(C[2], C[6], smoothstep(-.7, .9, p.x + .6 * sin(p.y * 2.4 + T * .04)) * .85);
  vec3 c = mix(mix(C[0], C[1], .55), cloth, smoothstep(.0, .85, lit)); c = mix(c, C[3], smoothstep(.55, 1., lit) * .55); c *= 1. - D * .12 * smoothstep(.75, .1, lit);
  c = lay(c, C[4], pow(max(dot(n, normalize(vec3(.5, -.65, .4))), 0.), 4.) * .2);
  float glow = .3 + .7 * smoothstep(.25, .7, clouds(p * .9 + 90. + T * .03, 2));
  return lay(lay(c, C[5], pow(face, 22.) * glow * (.46 + L * .24 + K * .1)), vec3(1), pow(face, 110.) * glow * .6);
}
