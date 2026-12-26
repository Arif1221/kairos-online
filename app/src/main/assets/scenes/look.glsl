// What every picture goes through. M: how much of the album is in a scene with colours of its own.
float grey(vec3 c) { return dot(c, vec3(.3, .59, .11)); }
// Daylight with body: fuller colours, and pale tones a shade deeper, or the page looks bleached; no shadow so deep that dark words are lost in it.
vec3 sunlit(vec3 c) {
#ifdef PLACE
  c = pow(clamp(c, 0., 1.), vec3(.66));
#endif
  float l = grey(c); return pow(clamp(mix(vec3(l), c, 1.35), 0., 1.), vec3(1.12)) * (1. - .1 * smoothstep(.6, .84, l) * smoothstep(1., .88, l)) * (1. + .25 * smoothstep(.52, .3, l));
}
vec3 look(vec2 p) {
  vec3 c = scene(whole(p), p); if (M > 0.) c = mix(c, grey(c) * C[3] / max(grey(C[3]), .05), M);
#ifdef PLACE
  if (D < .5 && M > 0.) c /= 1. + .8 * grey(max(c, 0.)); // behind white words a bright place turns to evening
#endif
  return D > .5 ? sunlit(c) : c;
}
float corners() { vec2 v = gl_FragCoord.xy / S - .5; return 1. - (1. - D) * .3 * smoothstep(.12, .56, dot(v, v)); } // a little darker
