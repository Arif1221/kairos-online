vec3 scene(vec2 uv, vec2 p) { // sand from high above, late in the day: one side of every dune lies in the shade
  vec2 q = p + .16 * (vec2(clouds(p * 1.6 + 2., 3), clouds(p * 1.6 + 12., 3)) - .5);
  float s = q.y * 3.1 - q.x * .9 + .62 * sin(q.x * 2.3 + 1.) + .75 * clouds(q * 1.7 + 6., 3), id = floor(s), t = fract(s), crest = .66 + .1 * sin(q.x * 4. + id * 2.3);
  float up = clamp(t / crest, 0., 1.), down = clamp((t - crest) / (1. - crest), 0., 1.), shade = smoothstep(-.012, .012, t - crest);
  float ripple = sin((s * 34. + 7. * noise(q * vec2(5., 9.))) * 2.);
  vec3 sun = mix(C[2], C[4], pow(up, 1.5)); sun = mix(sun, C[3], .35 * noise(q * 4.)); sun *= 1. + .045 * ripple * smoothstep(0., .3, up) * (1. - .5 * D);
  sun = lay(sun, C[5], .2 * exp(-abs(t - crest) * 46.));
  vec3 dark = mix(mix(C[0], C[6], .55), C[2], pow(down, 1.6)); dark *= 1. + .02 * ripple;
  return mix(sun, dark, shade) * (.8 + .3 * smoothstep(1., -.6, p.x - p.y * .4));
}
