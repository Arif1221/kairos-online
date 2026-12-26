vec3 scene(vec2 uv, vec2 p) {
  vec2 heart = p - vec2(.42, .16); float far = length(heart);
  vec3 c = mix(C[1], C[0], smoothstep(0., 1.1, far));
  for (int ring = 0; ring < 3; ring++) for (int i = 0; i < 13; i++) { // the petals, the outer ones first
    float f = float(i), k = float(ring), a = f * .4833 + k * .27, len = 1.25 - k * .36, wide = .235 - k * .05;
    vec2 q = vec2(dot(heart, vec2(cos(a), sin(a))), dot(heart, vec2(-sin(a), cos(a)))) / len;
    if (q.x < 0. || q.x > 1.) continue;
    q.y += .09 * sin(q.x * 2.6) * (hash(vec2(f, k)) - .35);
    float w = wide * pow(sin(3.1416 * pow(q.x, .72)), .75), side = q.y / max(w, .001), d = (w - abs(q.y)) * len;
    if (d < -.05) continue;
    float on = smoothstep(-.0012, .0012, d);
    c *= 1. - (.32 - .18 * D) * exp(-max(-d, 0.) * 40.) * (1. - on) * smoothstep(0., .15, q.x) * smoothstep(1., .85, q.x);
    vec3 petal = mix(mix(C[1], C[2], k * .4), mix(C[3], C[6], hash(vec2(f, k + 5.)) * .7), smoothstep(-.7, 1., side) * smoothstep(.0, .75, q.x));
    petal = mix(petal, C[4], .5 * smoothstep(.45, 1., q.x) * smoothstep(-.2, 1., side));
    petal *= 1. + .05 * (noise(vec2(side * 16., q.x * 2.5 + f)) - .5);
    petal = lay(petal, C[5], .22 * exp(-max(d, 0.) * 130.) * smoothstep(.1, .8, q.x));
    c = mix(c, petal, on * .93);
  }
  return lay(c, C[4], .3 * exp(-far * 9.));
}
