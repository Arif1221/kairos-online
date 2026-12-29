float swag(vec2 p) { // cloth hung from both sides: its folds sag between, closer at the ends
  vec2 q = p + .22 * (vec2(clouds(p * .8 + T * .025, 3), clouds(p * .8 + 13. - T * .02, 3)) - .5);
  float x = q.x + .12, s = q.y - .55 * x * x + .1 * x, wide = 1. + .55 * x * x;
  return (.5 * sin(s * 8.5 * wide + .5 * sin(x * 2. + T * .1)) + .2 * sin(s * 17. * wide + x * 2.6 - T * .13)) * .13;
}
vec3 scene(vec2 uv, vec2 p) {
  float h = swag(p), e = .004;
  vec3 n = normalize(vec3(h - swag(p + vec2(e, 0)), h - swag(p + vec2(0, e)), e * .85)), l = normalize(vec3(-.35, .65, .62));
  float lit = max(dot(n, l), 0.), face = max(dot(n, normalize(l + vec3(0, 0, 1))), 0.);
  vec3 cloth = mix(C[2], C[6], smoothstep(.3, .75, clouds(p * .6 + 31., 3)) * .7);
  vec3 c = mix(mix(C[0], C[1], .6), cloth, smoothstep(.0, .85, lit)); c = mix(c, C[3], smoothstep(.55, 1., lit) * .55); c *= 1. - D * .12 * smoothstep(.75, .1, lit);
  c = lay(c, C[4], pow(max(dot(n, normalize(vec3(.6, -.6, .4))), 0.), 4.) * .16);
  float glow = .35 + .65 * smoothstep(.25, .7, clouds(p * .9 + 50. + T * .03, 2)); // the light doesn't reach every fold alike
  return lay(lay(c, C[5], pow(face, 18.) * glow * (.42 + L * .24 + K * .1)), vec3(1), pow(face, 90.) * glow * .5);
}
