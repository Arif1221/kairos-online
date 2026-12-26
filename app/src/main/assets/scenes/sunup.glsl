vec3 scene(vec2 uv, vec2 p) {
  vec2 sun = vec2(-HALF * .3, .66); float r = length(p - sun); vec3 c = mix(vec3(.86, .8, .78), vec3(.24, .42, .66), smoothstep(.45, 1.05, p.y)); c += vec3(1., .82, .55) * (.32 * exp(-r * 5.) + .5 * exp(-r * 22.) + smoothstep(.04, .026, r));
  for (int i = 0; i < 3; i++) { float f = float(i), v = 0., a = .5, x = p.x * (.8 + f * .35) + 2. + f * 4.; for (int k = 0; k < 6; k++) { v += a * (1. - abs(noise(vec2(x, f * 7. + 1.)) * 2. - 1.)); x = x * 2.1 + 3.7; a *= .45; } float top = .5 - f * .06 + (.3 - f * .07) * (v - .38) + .12 * smoothstep(.0, 1., p.x) * (1. - f * .3), d = top - p.y; vec3 rock = mix(vec3(.4, .46, .58), vec3(.1, .16, .19), f / 2.); rock *= .85 + .3 * clouds(vec2(p.x * 9. + d * 6., d * 12.), 4); c = mix(c, mix(rock, vec3(.92, .72, .56), (.25 + .55 * exp(-r * 2.6)) * smoothstep(.0, .22, d + .06 - f * .02)), smoothstep(-.001, .0015, d)); }
  for (int i = 0; i < 15; i++) { // paper cranes on their way to the sun
    float f = float(i), k = (f + .6) / 15.; vec2 h = hash2(vec2(f, 61.)), at = mix(vec2(.14, .47), vec2(HALF * .8, .86), pow(k, .8)) + vec2(-.3 * sin(k * 5.2), .06 * sin(k * 9.)) * k + (h - .5) * .05, q = spin(-.25 + .5 * (h.x - .5)) * (p - at) / (.015 + .062 * k * k); if (dot(q, q) > 2.4) continue;
    float up = .5 + .5 * h.y; vec3 paper = mix(vec3(1., .97, .92), mix(C[4], vec3(1.), .35), step(.5, hash(vec2(f, 7.)))); float e = .03;
    #define FOLD(d, shade) c = mix(c, paper * shade, smoothstep(e, -e, d));
    FOLD(tri(q, vec2(-.12, .05), vec2(.3, .0), vec2(.34, .3 + .75 * up)), .74) FOLD(tri(q, vec2(-.2, .06), vec2(-1., .32), vec2(-.1, -.12)), .82) FOLD(tri(q, vec2(.2, .06), vec2(.85, .42), vec2(.15, -.12)), .9) FOLD(tri(q, vec2(-.3, .08), vec2(.32, .08), vec2(.02, -.26)), .7) FOLD(tri(q, vec2(-.22, .04), vec2(.26, .06), vec2(-.05, .35 + .8 * up)), 1.)
  }
  float low = .36 + .03 * sin(p.x * 2.2 + 1.) - p.y;
  vec2 who = (p - vec2(.1, .235)) / .24; float dress = stander(who, .17), hair = min(length((who - vec2(0., .895)) * vec2(1.05, .95)) - .088, box(who - vec2(0., .8), vec2(.045, .08)) - .025), body = min(dress, hair);
  if (low > -.02) { // the meadow, drawn out by movement: many looks along the way to the sun
    vec3 sum = vec3(0); float n = 0.; vec2 way = (p - vec2(.1, .42)); for (int i = 0; i < 9; i++) { vec2 q = p - way * (float(i) + hash(p * 900.) - .5) * .009 * smoothstep(.05, .7, length(way)); float d = .36 + .03 * sin(q.x * 2.2 + 1.) - q.y; vec3 g = grass(q.x, d, .02, 6.), f = heads(q.x, d, .024, 6., .3); if (g.z + f.z == 0.) continue;
      vec3 k = mix(vec3(.05, .08, .03), vec3(.6, .54, .2), g.x * (.4 + .7 * exp(-abs(q.x - sun.x) * 1.6))); if (f.z > 0.) k = mix(vec3(.55, .2, .42), vec3(1., .72, .84), f.x + .35 * f.y) * (.6 + .55 * exp(-abs(q.x - sun.x) * 1.3)); sum += k; n += 1.; }
    c = mix(c, sum / max(n, 1.), n / 9.);
  }
  float on = smoothstep(.012, -.012, body) * smoothstep(.02, .16, who.y + .1 * noise(p * 60.)); vec3 cloth = mix(vec3(.1, .08, .08), vec3(.95, .66, .42), smoothstep(-.035, .008, body) * smoothstep(.1, -.12, who.x)); c = mix(c, hair < 0. ? cloth * vec3(.75, .55, .45) : cloth, on);
  for (int i = 0; i < 16; i++) { // flowers close by, blurred
    float f = float(i); vec2 h = hash2(vec2(f, 41.)); float side = fract(f * .618) * 2. - 1.; vec2 at = vec2(side * HALF * 1.08, .01 + .3 * h.y * smoothstep(.05, .8, abs(side))), q = p - at, way = normalize(at - vec2(.1, .42)); q -= way * dot(q, way) * .42; float big = .035 + .06 * h.x * h.x; q.y *= 1.25; float a = cosmos(q / big, h.y * 7., .42); vec3 pink = mix(vec3(.74, .28, .56), vec3(1., .7, .82), smoothstep(-big, big, q.y) * .7 + .3 * h.x); c = mix(c, pink, a * .78); c = mix(c, vec3(1., .82, .4), .55 * smoothstep(big * .4, 0., length(q)));
  }
  float flare = dot(p - sun, normalize(vec2(.62, -.42))), off = dot(p - sun, normalize(vec2(.42, .62))); c += rainbow(clamp(off / .05 + .5, 0., 1.)) * .22 * smoothstep(.15, .5, flare) * smoothstep(1.3, .6, flare); return c + vec3(1., .7, .4) * .12 * exp(-r * 1.8);
}
