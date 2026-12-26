vec3 scene(vec2 uv, vec2 p) {
  const float far = .47; float up = p.y - far; vec3 c;
  if (up > 0.) { // clouds that all run towards one point
    c = mix(vec3(1., .8, .36), vec3(.98, .56, .3), smoothstep(0., .22, up)); c = mix(c, vec3(.5, .3, .56), smoothstep(.2, .6, up)); float deep = .25 / (up + .07); vec2 q = vec2(p.x * deep * 1.7, deep * 1.5) + 7.; float w = clouds(q * 1.2, 3), f = clouds(q * vec2(1.7, 1.) + w * 1.5, 6), g = clouds(q * vec2(1.7, 1.) + w * 1.5 + vec2(0., .2), 5), body = smoothstep(.33, .56, f);
    c = mix(c, mix(mix(vec3(.5, .24, .34), vec3(.32, .2, .44), smoothstep(.1, .5, up)), mix(vec3(1., .86, .42), vec3(1., .6, .28), smoothstep(.05, .5, up)), clamp((g - f) * 4. + .42, 0., 1.)), body * .9); c += vec3(.4, .26, .06) * exp(-up * 11.);
    float hill = far + .03 * noise(vec2(p.x * 3., 1.)) * smoothstep(.0, .8, abs(p.x)) + .006 * noise(vec2(p.x * 60., 4.)); if (p.y < hill + .004) c = mix(vec3(.42, .24, .3), c, .25);
  } else {
    float d = -up; vec3 g = grass(p.x, d, .012, 13.), f = heads(p.x, d, .015, 11., .0), f2 = heads(p.x + 5., d + .004, .014, 11., .0); c = mix(vec3(.09, .11, .02), vec3(.42, .42, .08), g.x * .8 + .1); vec3 far_ = vec3(.93, .64, .12); float sun = .72 + .4 * noise(vec2(p.x * 3., d * 14.));
    if (f2.z > 0.) c = mix(vec3(.7, .42, .03), vec3(1., .76, .16), f2.x + .3 * f2.y) * sun; if (f.z > 0.) c = mix(vec3(.8, .5, .03), vec3(1., .86, .28), f.x * 1.2 + .3 * f.y) * sun; c = mix(far_, c, smoothstep(0., .09, d)); c *= 1. - .35 * smoothstep(.2, .5, d);
  }
  float x = p.x / HALF, sag = .055 * (x + .12) * (x + .12) + .035 * x; // five wires, and a tune of birds on them
  for (int i = 0; i < 5; i++) { float line = abs(p.y - (.665 + float(i) * .038 + sag)) - .0011; c = mix(c, vec3(.16, .07, .12), smoothstep(.0009, -.0006, line) * .9); }
  for (int i = 0; i < 13; i++) {
    float f = float(i), at = -.86 + f * .142 + .03 * hash(vec2(f, 4.)), on = floor(hash(vec2(f, 19.)) * 4.99), high = .665 + on * .038 + .055 * (at + .12) * (at + .12) + .035 * at, way = hash(vec2(f, 6.)) < .5 ? 1. : -1.; vec2 q = (p - vec2(at * HALF, high)) / .036; q.x *= way; if (dot(q, q) > 3.) continue;
    float d = min(min(length(spin(-.62) * (q - vec2(0., .42)) * vec2(.72, 1.25)) - .36, length(q - vec2(.25, .8)) - .21), min(tri(q, vec2(.42, .85), vec2(.42, .72), vec2(.64, .76)), seg(q, vec2(-.2, .22), vec2(-.52, -.32), .09, .05))); d = min(d, seg(q, vec2(.04, .15), vec2(.04, -.02), .025, .025)); c = mix(c, mix(vec3(.13, .055, .1), vec3(.85, .4, .25), smoothstep(-.09, .0, d) * smoothstep(.75, .1, q.y)), smoothstep(.03, -.03, d));
  }
  float pole = abs(p.x + HALF * .9) - .011; if (p.y < .9 && p.y > .3) { c = mix(c, vec3(.17, .075, .11), smoothstep(.001, -.001, pole)); for (int i = 0; i < 5; i++) c = mix(c, vec3(.17, .075, .11), smoothstep(.001, -.001, box(p - vec2(-HALF * .9, .66 + float(i) * .038), vec2(.026, .0035)))); }
  for (int i = 0; i < 2; i++) { float y = p.y - (i == 0 ? .25 : .07) - .012 * p.x; float d = abs(y) - .034; c = mix(c, c * .45, smoothstep(.035, 0., d) * step(y, 0.) * .7); if (d < 0.) c = mix(mix(vec3(.58, .42, .42), vec3(.96, .84, .74), smoothstep(-.03, .034, y)), vec3(.42, .3, .32), .55 * smoothstep(.62, .8, noise(vec2(p.x * 9., p.y * 190.)))) * (.86 + .16 * noise(vec2(p.x * 30., y * 200.))); } // a white fence
  float post = abs(p.x - HALF * .62) - .032; if (post < 0. && p.y < .335) c = mix(vec3(.5, .36, .38), vec3(1., .86, .74), smoothstep(.032, -.03, p.x - HALF * .62)) * (.86 + .2 * noise(vec2(p.x * 200., p.y * 11.)));
  return c;
}
