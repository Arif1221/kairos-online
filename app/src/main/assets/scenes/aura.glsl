vec3 scene(vec2 uv, vec2 p) {
  vec2 q = p + .24 * vec2(sin(p.y * 3.4 + 1.), cos(p.x * 2.7)) + .2 * (vec2(clouds(p * 1.1, 2), clouds(p * 1.1 + 7., 2)) - .5);
  vec3 c = mix(C[1], C[0], smoothstep(.0, 1., p.y));
  c = mix(c, C[6], .9 * exp(-pow(length((q - vec2(.55, .78)) * vec2(1., 1.5)) * 1.9, 2.)));
  c = mix(c, C[2], .9 * exp(-pow(length((q - vec2(-.55, .7)) * vec2(1.1, 1.2)) * 2.1, 2.)));
  c = mix(c, C[3], .95 * exp(-pow(length((q - vec2(-.15, .22)) * vec2(.8, 1.5)) * 2.2, 2.)));
  c = mix(c, C[4], .85 * exp(-pow(length((q - vec2(.28, .3)) * vec2(1.1, 1.5)) * 2.9, 2.)));
  return mix(c, C[5], .5 * exp(-pow(length((q - vec2(.1, .26)) * vec2(1., 2.1)) * 4.6, 2.)));
}
