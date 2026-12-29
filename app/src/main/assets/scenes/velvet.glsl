float pile(vec2 p) { // few, deep folds, falling from the left
  float a = clouds(p * .55 + vec2(T * .025, 5.), 3), s = p.x * 1.05 - p.y * .6 + a * 1.7;
  return .5 * sin(s * 4.6 - T * .1) + .22 * sin(s * 9.4 + a * 6. + T * .08);
}
vec3 scene(vec2 uv, vec2 p) {
  float h = pile(p), e = .006;
  vec3 n = normalize(vec3(h - pile(p + vec2(e, 0)), h - pile(p + vec2(0, e)), e * 2.7)), l = normalize(vec3(.6, .5, .6));
  float lit = max(dot(n, l), 0.), face = max(dot(n, normalize(l + vec3(0, 0, 1))), 0.), side = pow(1. - n.z, 1.6);
  vec3 cloth = mix(C[2], C[6], smoothstep(.35, .75, clouds(p * .5 + 20. + T * .015, 3)) * .75);
  vec3 c = mix(mix(C[0], C[1], .5), cloth, smoothstep(.05, .95, lit)); c *= 1. - D * .1 * smoothstep(.7, .1, lit);
  c = mix(c, C[4], side * lit * .7); // velvet shines where it turns away
  c = lay(c, C[3], pow(max(dot(n, normalize(vec3(-.8, -.2, .4))), 0.), 3.) * .22);
  return lay(lay(c, C[5], pow(face, 14.) * (.26 + L * .22 + K * .1)), vec3(1), pow(face, 80.) * .34);
}
