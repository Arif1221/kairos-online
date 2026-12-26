#define DOOR vec2(HALF * .16, .64)
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(vec3(.74, .73, .74), vec3(.2, .25, .28), smoothstep(.62, 1.02, p.y)); c = mix(c, vec3(.4, .43, .46), .7 * smoothstep(.42, .7, clouds(p * vec2(1.5, 3.4) + 3., 5)) * smoothstep(.6, .85, p.y));
  for (int i = 0; i < 5; i++) { // ridges in the mist
    float f = float(i), v = 0., a = .5, x = p.x * (1.1 + f * .32) + f * 5.3; for (int k = 0; k < 6; k++) { v += a * (1. - abs(noise(vec2(x, f * 3.)) * 2. - 1.)); x = x * 2.05 + 3.1; a *= .47; }
    float top = .7 - f * .135 + .17 * (v - .45), d = top - p.y + (i > 3 ? .02 * noise(vec2(p.x * 95., 2.)) : 0.); vec3 near = mix(vec3(.55, .54, .56), vec3(.05, .06, .07), f / 4.); near *= .84 + .32 * clouds(vec2(p.x * 7. + d * 9., d * 11. + f), 4); c = mix(c, mix(near, vec3(.62, .61, .63), smoothstep(.0, .2, d) * (.55 - f * .11)), smoothstep(-.001, .0015, d));
    if (i == 1) { // it stands behind the third ridge
      vec2 q = p - DOOR; float r = length(q), in_ = smoothstep(.251, .249, r); vec2 w = q * 3.2 + 4.; float gas = clouds(w + 1.6 * clouds(w * 1.3, 3), 5); vec3 sky = mix(C[0], mix(C[2], C[6], gas), .45 + .5 * smoothstep(.2, -.25, q.y)); sky += C[3] * .75 * smoothstep(.42, .72, gas) + C[4] * .5 * exp(-pow((q.y + .2) * 6., 2.));
      sky += vec3(1.) * (stars(q * 60. + 9., .1, .55) + stars(q * 30., .08, .6)) * 1.3 + C[5] * smoothstep(.034, .032, length(q - vec2(.08, .1))) * smoothstep(.030, .036, length(q - vec2(.094, .108))); c = mix(c, sky, in_);
      float edge = r - .25; c = mix(c, vec3(.97), smoothstep(.0045, .001, abs(edge))); c = 1. - (1. - c) * (1. - rainbow(clamp(edge / .075, 0., 1.)) * (.55 + .4 * smoothstep(-.2, .2, dot(q, vec2(.7, .7))))) * (1. - .22 * C[4] * exp(-max(edge, 0.) * 9.) * (1. - in_));
    } else if (i > 1) c += C[4] * .16 * smoothstep(-.001, .0015, d) * exp(-length((p - DOOR + vec2(0., .2)) * vec2(1.6, 3.4)) * 1.9) * (1. - f * .14);
  }
  for (int i = 0; i < 9; i++) { if (i != 0 && i != 5) continue; // light broken by glass that was held before the lens
    float f = float(i); vec2 h = hash2(vec2(f, 12.)), at = vec2((fract(f * .618 + .1) * 2.2 - 1.1) * HALF, f < 5. ? .86 + .16 * h.y : .02 + .22 * h.y); if (f > 7.) at = vec2(sign(f - 7.5) * HALF * .98, .5 + .1 * h.y);
    vec2 q = spin(h.x * 2.4 - 1.2) * (p - at); q.y += q.x * q.x * (h.y - .3) * 1.6; float len = .11 + .16 * h.y, wide = .05 + .09 * h.x, fall = exp(-pow(q.x / len, 2.)) * smoothstep(1.4, .2, abs(q.y) / wide); vec3 col = rainbow(clamp(q.y / wide * .5 + .5, 0., 1.)); c = 1. - (1. - c) * (1. - clamp(col * fall * .72, 0., 1.)); c += vec3(1., .96, .9) * .7 * exp(-dot(q, q) / (.0002 + .0006 * h.x)) + mix(vec3(.4, .5, 1.), vec3(1., .62, .25), h.y) * .22 * exp(-length(q) * 9.);
  }
  return c;
}
