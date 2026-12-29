vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(C[1], C[0], smoothstep(-.1, .9, p.y)); c = lay(c, C[2], .28 * exp(-pow((p.y - .3) * 2.2, 2.)));
  for (int i = 0; i < 3; i++) { // curtains of light, from the farthest to the nearest
    float f = float(i), x = p.x * (.9 + f * .12) + .16 * sin(p.y * 2.1 + f * 2. + T * .07) + f * 1.7;
    float foot = .52 - f * .2 + .15 * sin(x * 1.7 + T * .06 + f) + .07 * sin(x * 3.9 - T * .08 + f * 2.), h = p.y - foot, tall = 2.7 - f * .35 + .7 * sin(x * 2.3 - T * .05);
    float rays = .3 + .7 * smoothstep(.25, .7, clouds(vec2(x * 9. + .5 * sin(x * 3.), p.y * .35 + f * 5. + T * .05), 3)), wide = smoothstep(.15, .7, clouds(vec2(x * 1.5 + T * .03, f * 9.), 2));
    float on = smoothstep(-.05, .035, h) * exp(-max(h, 0.) * tall) * (.35 + .65 * wide) * rays;
    vec3 hue = mix(mix(mix(C[3], C[4], .4 * wide), C[5], D * .62), mix(C[6], C[5], D * .3), smoothstep(.04, .5, h + .12 * sin(x * 2. + f)));
    c = lay(c, hue, on * (1. + L * .2 + D * .35) * (1. - f * .1));
    c = lay(c, C[5], (.55 + D * .35) * exp(-pow((h - .02) * 20., 2.)) * wide * rays * (.8 + K * .3)); // the bright hem
  }
  return c;
}
