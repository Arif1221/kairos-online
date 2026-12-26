float ledge(float x) { return .56 + .02 * sin(x * 7.) - .05 * smoothstep(-.3, -.42, x) + .05 * smoothstep(.1, .7, x) + .008 * noise(vec2(x * 30., 2.)); }
float brink(float y) { float d = .56 - y; return -.4 + .62 * d + .5 * d * d + .05 * (noise(vec2(y * 7., 4.)) - .5) + .03 * (noise(vec2(y * 26., 8.)) - .5); } // where the rock falls away
vec4 sheet(int n, vec2 uv, vec2 p) {
  if (n == 1) { vec2 q = vec2(uv.x * HALF * 2., p.y); return cumulus(q * vec2(1., 1.05) + vec2(0., 5.), normalize(vec2(-.35, .9)), mix(.72, 1.55, smoothstep(.0, .62, p.y)), vec3(.36, .5, .86), vec3(.95, .97, 1.)); }
  vec4 c = vec4(0); vec2 sun = normalize(vec2(-.6, .8));
  float wall = p.x - (HALF * .62 + .16 * smoothstep(1., .5, p.y) * (noise(vec2(p.y * 5., 3.)) - .3) - .16 * smoothstep(.75, .45, p.y) + .03 * noise(vec2(p.y * 22., 6.)) + .1 * smoothstep(.7, 1.05, p.y)); // the mountain behind
  float d = ledge(p.x) - p.y, in_ = p.x - brink(p.y); vec3 stone = vec3(0);
  if (wall > 0. || in_ > 0. && d > 0.) { // layers that lean, cracks, and light on the edges
    vec2 k = crags(vec2(p.x * 13. + p.y * 4., p.y * 9. - p.x * 5.)); float layers = noise(vec2(p.x * 3., p.y * 46. - p.x * 20. + 5. * noise(p * 7.)));
    stone = mix(vec3(.05, .07, .14), vec3(.6, .6, .64), clamp(k.y * .85 + (layers - .5) * .35 + (k.x - .5) * .5, 0., 1.)) * (.86 + .28 * noise(p * 420.)); stone = mix(stone, vec3(.2, .27, .14), .55 * smoothstep(.52, .75, clouds(p * 17. + 3., 3)));
  }
  if (wall > 0.) c = vec4(stone * vec3(.62, .72, .95), 1.);
  vec2 t = p - vec2(-.31, .73); // the tree by the edge
  float stem = min(seg(p, vec2(-.285, .54), vec2(-.3, .64), .01, .007), min(seg(p, vec2(-.3, .64), vec2(-.35, .72), .006, .003), seg(p, vec2(-.3, .63), vec2(-.265, .72), .005, .003))); if (stem < 0.) c = vec4(mix(vec3(.1, .07, .06), vec3(.42, .32, .25), clamp(.5 - (p.x + .292) * 45. + .6 * (noise(p * vec2(420., 60.)) - .5), 0., 1.)), 1.);
  bool ground = in_ > 0. && d > 0.; float leafy = -1., many = 95.; vec3 dark = vec3(.02, .1, .09), light = vec3(.24, .56, .2);
  if (ground) leafy = clouds(p * vec2(14., 7.) + 2., 4) - .53 - d * .2, many = 90.; // moss on the rock
  else if (wall > 0.) leafy = clouds(p * vec2(6., 3.) + 4., 4) - .44 + .35 * smoothstep(.75, .5, p.y), many = 70., dark = vec3(.015, .07, .08), light = vec3(.12, .36, .2); // ivy
  else if (p.x < -.1) leafy = .083 - length(t * vec2(.85, 1.15)) + .06 * (noise(p * 24.) - .5) + .02 * noise(p * 60.), many = 165., dark = vec3(.02, .1, .05), light = vec3(.52, .8, .2); // the tree
  else leafy = .05 - length((p - vec2(.2, .585)) * vec2(.8, 1.)) + .03 * (noise(p * 30.) - .5), many = 165., dark = vec3(.015, .09, .06), light = vec3(.18, .5, .2); // a bush
  vec4 leaves = foliage(p, leafy, many, dark, light, sun); if (leaves.a > 0.) c = leaves;
  vec2 h = p - vec2(-.05, .565); // the house
  float body = box(h - vec2(0., .035), vec2(.1, .042)), roof = max(abs(h.y - .098 + .16 * abs(h.x - .03)) - .0055, abs(h.x - .0) - .135), gable = max(h.y - (.095 - .16 * abs(h.x - .03)), max(.07 - h.y, abs(h.x) - .1));
  if (min(body, gable) < 0.) c = vec4(mix(vec3(.66, .76, .98), vec3(.93, .96, 1.), smoothstep(.02, .035, h.x)) * (.78 + .22 * smoothstep(-.005, .05, h.y)) * (.97 + .06 * clouds(h * 260., 3)) * (1. - .16 * smoothstep(.22, .0, fract(h.y * 150.)) * step(h.y, .078)) * (1. - .25 * smoothstep(.062, .078, h.y)), 1.);
  if (roof < 0.) c = vec4(mix(vec3(.5, .58, .72), mix(vec3(.72, .42, .34), vec3(.93, .62, .48), smoothstep(.0, .2, fract(h.x * 150.))), step(0., h.y - .098 + .16 * abs(h.x - .03))), 1.);
  for (int i = 0; i < 4; i++) { vec2 q = h - (i < 3 ? vec2(-.074 + float(i) * .024, .042) : vec2(.055, .033)), b = i < 3 ? vec2(.008, .016) : vec2(.017, .029); if (box(q, b + .0022) < 0.) c = vec4(.3, .33, .42, 1.); if (abs(q.x) < b.x + .004 && abs(q.y + b.y + .0028) < .0011) c = vec4(.97, .97, 1., 1.); } // frames and sills
  if (h.x < -.1 && h.x > -.135 && abs(h.y - .068) < .003) c = vec4(.8, .88, 1., 1.); if (abs(h.x + .131) < .0018 && h.y > 0. && h.y < .07) c = vec4(.8, .88, 1., 1.);
  if (abs(h.x + .06) < .001 && h.y > .1 && h.y < .19) c = vec4(.3, .38, .6, 1.); if (abs(h.y - .182 - .12 * (h.x + .06)) < .001 && abs(h.x + .06) < .032) c = vec4(.3, .38, .6, 1.);
  if (in_ > 0. && d > -.03) {
    vec3 g = grass(p.x, d, .011, 7.), f = heads(p.x, d, .0085, 7., .42 - .25 * clouds(vec2(p.x * 6., d * 9.), 2)); float shade = smoothstep(-.03, .05, p.x - .42 + d * .62 + .04 * noise(p * 14.)) , turf = smoothstep(.04, -.02, .02 + d * .34 - in_ * .55 + .16 * (clouds(p * vec2(11., 8.), 4) - .5));
    if (d > 0.) c = vec4(stone * (.6 + .5 * smoothstep(.2, .0, d)), 1.);
    if (ground && leaves.a > 0.) c = leaves;
    if (turf > .5 && g.z > 0.) {
      vec3 green = mix(vec3(.04, .2, .08), vec3(.55, .86, .22), clamp(g.x * .7 + .35 * clouds(vec2(p.x * 9., d * 18.), 3) + .3 * exp(-d * 14.), 0., 1.)); if (f.z > 0.) green = mix(vec3(.6, .7, .95), vec3(.97, .98, 1.), f.x + .4);
      float path = abs(p.x - .05 - d * 1.05 - .05 * sin(d * 9.)) - .003 - d * .018 + .012 * (noise(p * 60.) - .5) * (.3 + d); green = mix(green, mix(vec3(.42, .32, .2), vec3(.84, .72, .5), .55 * noise(p * vec2(150., 260.)) + .45 * noise(p * 34.)), smoothstep(.004, -.004, path) * smoothstep(0., .03, d)); c = vec4(mix(green, green * vec3(.2, .34, .62), shade * .8), 1.);
    }
  }
  return c;
}
vec3 scene(vec2 uv, vec2 p) {
  vec3 c = mix(vec3(.42, .64, 1.), vec3(.1, .32, .9), smoothstep(.0, .9, p.y)); vec2 roll = vec2(clouds(p * 3.4 + T * .04, 2), clouds(p * 3.4 + 9. - T * .03, 2)) - .5;
  vec2 far = p - vec2(HALF * .2, .82); float r = length(far), disc = smoothstep(.1505, .1495, r); vec2 tilt = spin(-.42) * far; // another world, there by day too
  float lit = smoothstep(-.11, .13, dot(far, vec2(-.6, .75))), bands = 0., storm = 0.; if (r < .152) { vec2 z = tilt / .15; z.x = asin(clamp(z.x / sqrt(max(1. - z.y * z.y, .02)), -1., 1.)) + T * .01; float curl = clouds(z * vec2(2.2, 9.), 4); bands = clouds(vec2(z.x * .9 + curl * 1.6, z.y * 7. + curl * 1.5 + 4.), 4); storm = smoothstep(.16, .05, length((z - vec2(.34 + T * .01, -.34)) * vec2(1., 2.1)) + .04 * curl); }
  vec3 world = mix(c, mix(mix(mix(vec3(.56, .5, .66), vec3(.96, .8, .68), smoothstep(.34, .5, bands)), vec3(1., .96, .9), smoothstep(.5, .68, bands)), mix(C[4], vec3(1., .72, .56), .5), storm * .8) * (.62 + .45 * smoothstep(-.08, .13, dot(far, vec2(-.6, .75)))), .16 + .66 * lit); float ringR = length(tilt * vec2(1., 4.6)), ring = smoothstep(.2, .204, ringR) * smoothstep(.285, .28, ringR) * (.12 + .88 * noise(vec2(ringR * 120., 1.)) * (.6 + .4 * noise(vec2(ringR * 420., 4.)))) * smoothstep(.0015, .004, abs(ringR - .257));
  c = mix(c, vec3(.86, .92, 1.), ring * .5 * (1. - disc)); c = mix(c, world, disc); c = mix(c, vec3(.93, .96, 1.), ring * .62 * disc * step(tilt.y, 0.));
  c = over(c, pick(B, vec2(uv.x + T * .003, uv.y) + roll * .014)); float w = wind(p * 1.4);
  for (int i = 0; i < 4; i++) { // balloons, in the colours of the cover
    float f = float(i), big = .062 - f * .013; vec2 at = vec2(mod(T * (.006 - f * .001) + f * .53 + .35, HALF * 2.4) - HALF * 1.2, .6 + .1 * sin(f * 2.3 + 1.) + .012 * sin(T * .35 + f * 2.) - f * .03), q = (p - at) / big; if (dot(q, q) > 6.) continue;
    float k = max(-.35 - q.y, 0.), wide = q.y > -.35 ? sqrt(max(1. - q.y * q.y, 0.)) : .937 - .374 * k - .207 * k * k, bag = max(abs(q.x) - wide, -1.55 - q.y), e = .02 / (big * 14.), side = clamp(q.x / max(wide, .05), -1., 1.); if (q.y > .3) bag = length(q) - 1.;
    float gore = asin(side) * 6. + .8, strip = smoothstep(-.12, .12, sin(gore)), fold = abs(sin(gore)); // each strip of cloth bulges between its seams
    vec3 cloth = mix(C[3], mix(C[4], vec3(1., .97, .92), .7), strip) * (.34 + .78 * smoothstep(-1., .9, dot(vec2(side, q.y), vec2(-.62, .6)))) * (.78 + .22 * smoothstep(0., .5, fold)) + vec3(1., .95, .85) * .16 * pow(max(1. - length(q - vec2(-.42, .42)), 0.), 2.); cloth *= 1. - .35 * smoothstep(.03, .0, abs(q.y + 1.28)); // the hem
    c = mix(c, cloth, smoothstep(e, -e, bag)); vec2 o_ = q + vec2(0., 2.08); c = mix(c, mix(vec3(.2, .12, .07), vec3(.66, .45, .26), .5 * step(.5, fract(o_.x * 14. + .5 * floor(o_.y * 22.))) + .5 * smoothstep(.2, -.2, o_.x)) * (.7 + .5 * smoothstep(.1, .13, o_.y)), smoothstep(e, -e, box(o_, vec2(.19 + .1 * o_.y, .14)))); for (int j = 0; j < 4; j++) c = mix(c, vec3(.24, .2, .2), .75 * smoothstep(.028, .006, abs(q.x - (float(j) - 1.5) * mix(.115, .125, (q.y + 1.94) / .4))) * step(q.y, -1.54) * step(-1.95, q.y));
    c += vec3(1., .6, .2) * exp(-length(q + vec2(0., 1.3)) * 3.) * smoothstep(.5, 1., sin(T * .5 + f * 2.)) * .35 * smoothstep(e, -e, bag);
  }
  float leafy = smoothstep(.1, .05, length((p - vec2(-.31, .73)) * vec2(.85, 1.15))), lawn = smoothstep(.52, .4, p.y); vec4 land = pick(A, uv + vec2(w * (.007 * leafy + .004 * lawn), w * .002 * leafy)); land.rgb *= 1. + w * .3 * lawn; c = over(c, land);
  vec2 h = p - vec2(-.05, .565); float glass_ = 0.; for (int i = 0; i < 4; i++) { vec2 q = h - (i < 3 ? vec2(-.074 + float(i) * .024, .042) : vec2(.055, .033)); glass_ = max(glass_, smoothstep(.0012, -.0012, box(q, i < 3 ? vec2(.008, .016) : vec2(.017, .029))) * (i < 3 ? 1. : 1. - .7 * smoothstep(.0022, .0008, min(abs(q.x), abs(q.y - .006))))); }
  c = mix(c, vec3(1., .9, .42) * (.94 + .06 * sin(T * .9)), glass_); c += vec3(.9, .7, .25) * (.1 + L * .1) * exp(-length(h - vec2(0., .03)) * 18.);
  for (int i = 0; i < 3; i++) { // mist that streams over the slope
    float f = float(i); vec2 q = vec2(p.x * (1.5 + f * .4) - T * (.05 + f * .02) + f * 5., (p.y + .24 * p.x) * (3.6 + f) - T * .012); float low = smoothstep(.36 - f * .07, -.02, p.y - .1 * p.x - .02); if (low <= 0.) continue; float m = clouds(q + clouds(q * 1.6 + T * .03, 2), 4);
    c = mix(c, vec3(.88, .94, 1.), smoothstep(.55, 1.05, m + low * .42) * low * .92);
  }
  return c * (.96 + L * .06);
}
vec4 spot(float f, out vec4 v) { v = vec4(mod(T * .022 + f * .045 + .3 * hash(vec2(f, 1.)), HALF * 2.4) - HALF * 1.2, .8 + .035 * sin(f * 2.4) + .012 * sin(T * .4 + f), 0., 0.); return vec4(v.xy, vec2(.0135)); } // gulls
vec4 bit(float f, vec4 v, vec2 p) { vec2 q = (p - v.xy) / .013; float flap = .55 * sin(T * 4.6 + f * 1.7); return put(vec4(0), vec3(.95, .97, 1.) * (.96 + L * .06), smoothstep(.16, .04, abs(q.y - abs(q.x) * flap + .12 * q.x * q.x)) * step(abs(q.x), 1.)); }
