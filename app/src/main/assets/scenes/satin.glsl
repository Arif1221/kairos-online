// Cloth that hangs from a corner: its folds spread out from there, and sway.
float drape(vec2 p) {
  vec2 q = p + .3 * (vec2(clouds(p * .9 + T * .03, 3), clouds(p * .9 + 9. - T * .025, 3)) - .5), d = q - vec2(1.25, 1.3);
  float a = atan(d.y, d.x) * 12. + .5 * sin(T * .11), r = length(d);
  return (.5 * sin(a + 1.6 * sin(r * 2.1 - T * .13)) + .22 * sin(a * 1.9 + r * 3.1 - T * .17) + .06 * sin(a * 4.3 - r * 5. + T * .2)) * (.3 + r) * .15;
}
vec3 scene(vec2 uv, vec2 p) {
  float h = drape(p), e = .004;
  vec3 n = normalize(vec3(h - drape(p + vec2(e, 0)), h - drape(p + vec2(0, e)), e * .8)), l = normalize(vec3(-.5, .55, .62));
  float lit = max(dot(n, l), 0.), face = max(dot(n, normalize(l + vec3(0, 0, 1))), 0.), shine = pow(face, 18.);
  vec3 cloth = mix(C[2], C[6], smoothstep(.3, .75, clouds(p * .7 + 5., 3)) * .7);
  vec3 c = mix(mix(C[0], C[1], .6), cloth, smoothstep(.0, .8, lit)); c = mix(c, C[3], smoothstep(.55, 1., lit) * .6); c *= 1. - D * .14 * smoothstep(.75, .1, lit);
  c = lay(c, C[4], pow(max(dot(n, normalize(vec3(.8, -.3, .35))), 0.), 4.) * .16);
  return lay(lay(c, C[5], shine * (.4 + L * .24 + K * .1)), vec3(1), pow(face, 90.) * .5);
}
