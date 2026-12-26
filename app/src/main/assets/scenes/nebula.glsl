vec3 scene(vec2 uv, vec2 p) {
  p.y -= .5; float a = T * .006, ca = cos(a), sa = sin(a);
  vec2 q = mat2(ca, sa, -sa, ca) * p * 1.7 + vec2(4.2, 1.7);
  vec2 w = vec2(clouds(q + T * .012, 3), clouds(q + vec2(5.2, 1.3) - T * .009, 3));
  vec2 v = vec2(clouds(q + 2.6 * w + vec2(1.7, 9.2), 4), clouds(q + 2.6 * w + vec2(8.3, 2.8) + T * .01, 4));
  float gas = clouds(q + 2.2 * v, 5), band = exp(-pow(dot(p, vec2(-.42, .9)) * 1.9 + (w.x - .5) * 1.1, 2.));
  float body = smoothstep(.22, .92, gas) * (.14 + band * .9); body = min(body, .8);
  vec3 c = mix(C[0], C[1], .35 + band * .5);
  c = lay(c, mix(C[2], C[6], smoothstep(.35, .7, v.y)), body * .8);
  c = lay(c, mix(C[3], C[4], smoothstep(.35, .65, w.y)), pow(body, 2.4) * (.8 + L * .4));
  c = lay(c, C[5], pow(body, 6.) * .3);
  vec2 heart = p - vec2(.18, .02); c = lay(c, mix(C[4], C[5], .5), (.3 + L * .2) * exp(-dot(heart, heart) * 16.) * (.35 + gas)); // where stars are born
  float dust = smoothstep(.5, .72, clouds(q * 1.8 + 2.4 * w + 30., 4)) * band;
  c = mix(c, C[0], dust * .72 * (1. - D * .5));
  float s = stars(p * 60. + T * .02, .1, .62) * .7 + stars(p * 32. + 11. + T * .015, .075, .74) + stars(p * 90. + 31., .14, .5) * .4 * (.3 + band);
  c = lay(c, mix(mix(C[5], C[4], hash(floor(p * 32.)) * .5), vec3(1., .78, .58), step(.72, hash(floor(p * 60. + T * .02))) * .6), s * (1. - dust * .7));
  for (int i = 0; i < 6; i++) { // a few near ones with rays
    vec2 h = hash2(vec2(float(i) * 3.7, 8.)), d = p - (h - .5) * vec2(R.x / R.y, 1.) * .95;
    float r = length(d), on = .7 + .3 * sin(T * (.5 + h.x) + h.y * 40.) + K * .3;
    c = lay(c, C[5], on * (.0011 / (r + .0016) * smoothstep(.16, 0., r) + .35 * exp(-abs(d.x) * 420.) * exp(-abs(d.y) * 38.) + .35 * exp(-abs(d.y) * 420.) * exp(-abs(d.x) * 38.)));
  }
  return c;
}
