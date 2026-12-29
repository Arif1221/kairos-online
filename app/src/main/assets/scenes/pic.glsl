// A drawn picture that moves, from Kairos Music for desktop (its picArt.ts). A: the picture, B: which way every part of it slides, and how much it shines.
// SLIDE and SWAY: how far, in parts of the picture; HUE: how much its hue turns; SHINE: how much its lights swell; RUSH: it comes towards you.
// Past an edge it goes on as in a mirror. The pictures come with their top first.
vec3 see(sampler2D s, vec2 at) { at = 1. - abs(1. - abs(at)); return texture(s, vec2(at.x, 1. - at.y)).rgb; }
vec3 turned(vec3 c, float a) { vec3 k = vec3(.57735); return c * cos(a) + cross(k, c) * sin(a) + k * dot(k, c) * (1. - cos(a)); }
// By day: brighter, but still itself.
vec3 dawn(vec3 c) { c = clamp(c, 0., 1.); float y = dot(c, vec3(.3, .59, .11)); return mix(clamp(mix(vec3(y), c, 1.18), 0., 1.) * (pow(y, .56) / max(y, .02)), vec3(1), .1 + .06 * y); }
// The album's colours, by how light a spot is, and its second one where the picture is warm. Light and shade stay as they are.
vec3 dyed(vec3 c) {
  float y = dot(c, vec3(.3, .59, .11));
  vec3 d = mix(mix(mix(mix(C[0], C[1], smoothstep(.02, .14, y)), C[2], smoothstep(.12, .3, y)), C[3], smoothstep(.28, .5, y)), C[4], smoothstep(.48, .72, y));
  d = mix(d, C[6], .85 * smoothstep(-.1, .35, c.r - c.b)); d *= y / max(dot(d, vec3(.3, .59, .11)), .01);
  return y + (d - y) * min(1., (1. - y) / max(max(d.r, max(d.g, d.b)) - y, .001));
}
const vec2 FAR_END = vec2(.4596, .5026); // of the tunnel
vec3 scene(vec2 uv, vec2 p) {
#ifndef RUSH
  // The pictures are wide. On an upright screen they lie on their side: all of one shows, not a narrow strip.
  if (S.y > S.x) { p = vec2(p.y - .5, p.x) * min(S.y / S.x, 16. / 9.) + vec2(0, .5); uv = whole(p); }
#endif
  vec2 at = uv + SWAY * vec2(sin(p.y * 3.3 + T * .42 + 1.4 * sin(p.x * 2.1 + T * .23)), 1.5 * cos(p.x * 2.9 - T * .37 + 1.2 * sin(p.y * 2.4 - T * .19)));
  vec3 way = see(B, at);
  // Two copies that slide and start over in turn, each while only the other shows.
#ifdef RUSH
  vec2 v = (FAR_END - at) * SLIDE; float f = T * .55, far = length(uv - FAR_END);
  float drift = noise(vec2(log(far + .02) * 3.2 - T * 1.5, atan(uv.y - FAR_END.y, uv.x - FAR_END.x) * 1.5 + 9.)) * smoothstep(.03, .22, far) + .5 * smoothstep(.22, .03, far) - .5;
#else
  vec2 v = (way.xy - .502) * SLIDE * 2.; float f = T * .1, drift = noise(p * 1.7 + vec2(T * .16, -T * .11) + 5.) - .5; // light that wanders over it
#endif
  float a = fract(f), b = fract(f + .5);
  vec3 c = mix(see(A, at - v * (a - .5)), see(A, at - v * (b - .5)), abs(a * 2. - 1.));
  if (C[5].g > 0.) c = dyed(c); // black: it shows its own
  c = turned(c, HUE * 2. * (noise(p * 1.2 + vec2(-T * .09, T * .12)) - .5)); c *= 1. + SHINE * drift * (.35 + 1.65 * way.b) + way.b * (L * .16 + K * .08);
  return D > 0. ? dawn(c) : clamp(c, 0., 1.);
}
