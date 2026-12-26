vec3 far(vec2 p) { // the lights behind the glass
  vec3 c = mix(C[1], C[0], smoothstep(.1, 1., p.y));
  vec2 a = p - vec2(-.38, .3), b = p - vec2(.42, .72), d = p - vec2(.12, .02);
  c = lay(c, C[6], .85 * exp(-dot(b, b) * 6.)); c = lay(c, C[3], .8 * exp(-dot(d, d) * 5.)); c = mix(c, C[4], .95 * smoothstep(.36, .16, length(a)));
  return mix(c, C[5], .55 * smoothstep(.3, .0, length(a - vec2(-.04, .06))));
}
vec3 scene(vec2 uv, vec2 p) {
  float many = 17., x = p.x * many, u = fract(x) - .5; // round rods of glass, side by side
  float bend = u * abs(u) * 2.; vec3 c = far(vec2((floor(x) + .5) / many - bend * .62, p.y + .02 * u));
  c *= 1. - (.6 - .35 * D) * pow(abs(u) * 2., 5.);
  return lay(c, C[5], .1 * smoothstep(.09, .0, abs(u + .27)) + .035 * smoothstep(.05, 0., abs(u - .33)));
}
