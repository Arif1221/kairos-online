float twist(vec2 p) { // satin turned round a point, low on the right
  vec2 q = p + .2 * (vec2(clouds(p * .8 + T * .025, 3), clouds(p * .8 + 21. - T * .02, 3)) - .5), d = q - vec2(.62, .16);
  float r = length(d) + .12, a = atan(d.y, d.x) * 3. + 5.2 * log(r) + T * .05;
  return (.5 * sin(a) + .2 * sin(a * 2. + r * 2.4 - T * .09) + .05 * sin(a * 4. - r * 5.)) * r * .34;
}
vec3 scene(vec2 uv, vec2 p) {
  float h = twist(p), e = .004;
  vec3 n = normalize(vec3(h - twist(p + vec2(e, 0)), h - twist(p + vec2(0, e)), e * .95)), l = normalize(vec3(-.5, .6, .62));
  float lit = max(dot(n, l), 0.), face = max(dot(n, normalize(l + vec3(0, 0, 1))), 0.);
  vec3 cloth = mix(C[2], C[6], smoothstep(.3, .75, clouds(p * .6 + 61., 3)) * .75);
  vec3 c = mix(mix(C[0], C[1], .6), cloth, smoothstep(.0, .85, lit)); c = mix(c, C[3], smoothstep(.55, 1., lit) * .55); c *= 1. - D * .12 * smoothstep(.75, .1, lit);
  c = lay(c, C[4], pow(max(dot(n, normalize(vec3(.7, -.5, .4))), 0.), 4.) * .18);
  float glow = .3 + .7 * smoothstep(.25, .7, clouds(p * .9 + 70. - T * .03, 2));
  return lay(lay(c, C[5], pow(face, 18.) * glow * (.42 + L * .24 + K * .1)), vec3(1), pow(face, 90.) * glow * .5);
}
