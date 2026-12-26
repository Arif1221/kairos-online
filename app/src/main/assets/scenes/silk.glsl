float fold(vec2 p) {
  float a = clouds(p * .7 + vec2(T * .035, 3.), 3), b = clouds(p * .9 + vec2(9., -T * .03), 3), s = p.x * .55 + p.y * 1.15 + a * 2.1;
  return .5 * sin(s * 2.6 + T * .12) + .24 * sin(s * 6.1 + b * 6. - T * .1) + .07 * sin(s * 14. + a * 12. + T * .16) + .012 * sin(s * 47. + b * 30.);
}
vec3 scene(vec2 uv, vec2 p) {
  p *= 1.25;
  float h = fold(p), e = .006;
  vec3 n = normalize(vec3(h - fold(p + vec2(e, 0)), h - fold(p + vec2(0, e)), e * 2.6)), l = normalize(vec3(-.55, .6, .58));
  float lit = max(dot(n, l), 0.), shine = pow(max(dot(n, normalize(l + vec3(0, 0, 1))), 0.), 26.), edge = pow(1. - n.z, 2.);
  float where = clouds(p * .5 + T * .02, 3);
  vec3 cloth = mix(C[2], C[3], smoothstep(.3, .7, where));
  cloth = mix(cloth, C[6], smoothstep(.45, .8, clouds(p * .45 + 40. - T * .015, 3)) * .8);
  vec3 c = mix(C[0], cloth, smoothstep(0., .9, lit) * (.75 + .25 * h));
  c = mix(c, C[4], edge * .35 * lit);
  float back = max(dot(n, normalize(vec3(.7, -.45, .4))), 0.); // a cool light from the other side finds the folds the first one leaves dark
  c = lay(c, C[6], pow(back, 3.) * .3);
  c *= 1. + (.022 * sin(dot(p, vec2(620., 300.))) + .05 * noise(p * 240.)) * lit * (1. - D * .6); // the weave
  return lay(c, C[5], shine * (.42 + L * .3 + K * .12));
}
