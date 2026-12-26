#define MAIN 6.2831853
float ink(float d) { return smoothstep(.0009, -.0009, d); }
float seg(vec2 p, vec2 a, vec2 b, float r, float s) { vec2 q = p - a, d = b - a; float h = clamp(dot(q, d) / dot(d, d), 0., 1.); return length(q - d * h) - mix(r, s, h); }
float box(vec2 p, vec2 b) { vec2 d = abs(p) - b; return length(max(d, 0.)) + min(max(d.x, d.y), 0.); }
mat2 spin(float a) { return mat2(cos(a), sin(a), -sin(a), cos(a)); }
float puff(vec2 p) {
  vec2 i = floor(p), f = fract(p); float d = 1.;
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { vec2 g = vec2(x, y), at = g + hash2(i + g) - f; d = min(d, dot(at, at)); }
  return 1. - sqrt(d);
}
float billow(vec2 p, int n) { float v = 0., a = .5; for (int i = 0; i < UPTO(n); i++) { v += a * puff(p); p = TURN * p * 2.07 + 11.; a *= .5; } return v; }
// Heaped clouds, bright where the sun gets in. few: how much sky is left open. The sheet joins up at its left and right ends, so it can drift for ever.
float mass(vec2 q) { return clouds(q * 1.5, 3) * 1.25 + billow(q * 3.4 + .25 * noise(q * 9.), 6) * .95; }
// Everything here and in foliage() is called from one place only: the driver copies the code out for every call, and that took it up to 20 seconds.
float heap(vec2 q) { float wide = HALF * 2., s = smoothstep(.72, 1., q.x / wide), v = 0.; for (int i = 0; i < UPTO(2); i++) { float part = i == 0 ? 1. - s : s; if (part > 0.) v += part * mass(q + 31. - vec2(wide * float(i), 0.)); } return v; }
vec4 cumulus(vec2 q, vec2 sun, float few, vec3 shade, vec3 lit) {
  float f = 0., in_ = 0.; for (int i = 0; i < UPTO(7); i++) { float v = heap(q + sun * float(i) * .028) - few; if (i == 0) { f = v; if (f < 0.) break; } else in_ += clamp(v, 0., .5); }
  if (f < 0.) return vec4(0);
  float light = exp(-in_ * 1.3), rim = smoothstep(.12, .0, f);
  return vec4(mix(shade, lit, clamp(light * 1.35 + rim * .3, 0., 1.)), smoothstep(0., .055, f));
}
// Grass on a slope, d below its crest: how far up its blade (x), which blade (y), is there any (z). Blades get bigger towards you by `grow`.
vec3 grass(float x, float d, float size, float grow) {
  vec3 g = vec3(0., 0., step(0., d)); float step_ = grow * .3 * size, first = max(floor(log(1. + grow * max(d, 0.)) / step_), 0.);
  for (int i = 0; i < UPTO(8); i++) {
    float row = first + float(i), at = (exp(row * step_) - 1.) / grow, big = size * (1. + grow * at), wide = big * .2, col = floor(x / wide + hash(vec2(row, 3.)) * 7.);
    for (int j = -1; j <= UPTO(1); j++) {
      float id = col + float(j), h = hash(vec2(id, row)), y = (at - d) / (big * (.45 + .95 * h)); if (y < 0. || y > 1.) continue;
      float lean = (hash(vec2(id, row + 40.)) - .5) * 3.4 + .5, mid = (id + .5 - hash(vec2(row, 3.)) * 7.) * wide;
      if (abs(x - mid - lean * wide * y * y) < wide * .42 * (1. - y * .9)) g = vec3(y, h, 1.);
    }
  }
  return g;
}
// Flower heads in that grass: how round (x), which one (y), is there one (z).
vec3 heads(float x, float d, float size, float grow, float few) {
  vec3 g = vec3(0); float step_ = grow * .9 * size, first = max(floor(log(1. + grow * max(d - size, 0.)) / step_), 0.);
  for (int i = 0; i < UPTO(5); i++) {
    float row = first + float(i), at = (exp(row * step_) - 1.) / grow, big = size * (1. + grow * at), col = floor(x / big + hash(vec2(row, 13.)) * 5.);
    for (int j = -1; j <= UPTO(1); j++) {
      float id = col + float(j); vec2 h = hash2(vec2(id, row + 70.)); if (hash(vec2(id, row + 20.)) < few) continue;
      vec2 q = vec2(x - (id + .2 + .6 * h.x - hash(vec2(row, 13.)) * 5.) * big, at - d - big * (.6 + .5 * h.y)) / (big * (.2 + .16 * h.x)); q.y *= 1.5;
      float r = length(q), petals = .62 + .38 * pow(abs(cos(atan(q.y, q.x) * 2.5 + h.y * 9.)), .55);
      if (r < petals) g = vec3(1. - r, h.x, 1.);
    }
  }
  return g;
}
// Leaves over each other, from the dark ones inside to the ones the sun is on. body: above 0 inside the crown.
vec4 foliage(vec2 p, float body, float many, vec3 dark, vec3 light, vec2 sun) {
  vec4 c = vec4(0); if (body < -.08) return c;
  float lump = many * .13, lit = 0.; for (int i = 0; i < UPTO(2); i++) lit += (i == 0 ? 1.7 : -1.7) * billow(p * lump + sun * .32 * float(i), 3); lit = clamp(lit + .47, 0., 1.);
  for (int k = 0; k < UPTO(7); k++) {
    float f = float(k); vec2 q = spin(f * 1.3) * p * many * (1. + f * .06) + f * 7.7, i = floor(q), u = fract(q);
    float full = smoothstep(-.06, .07, body - f * .004) * (1. - f * .05);
    for (int y = -1; y <= UPTO(1); y++) for (int x = -1; x <= UPTO(1); x++) {
      vec2 g = vec2(x, y), h = hash2(i + g + f * 3.); if (hash(i + g + f * 9. + 5.) > full) continue;
      vec2 l = spin(h.x * MAIN) * (u - g - .2 - .6 * h); l.x *= .62; float w = .3 * (1. - l.x * l.x * 7.); if (abs(l.x) > .38 || abs(l.y) > w) continue;
      float on = lit * (.35 + f * .13) + (h.y - .5) * .3 + (l.y > 0. ? .05 : -.05);
      c = vec4(mix(dark, light, clamp(on, 0., 1.)), 1.);
    }
  }
  return c;
}
// Someone on a chair, seen from the side, as high as 1. With a book, or just looking.
vec4 sitter(vec2 q, vec3 shirt, vec3 legs, vec3 skin, float book) {
  vec4 c = vec4(0); float e = .012;
  #define PUT(d, col) { float on = smoothstep(e, -e, d); c = vec4(mix(c.rgb, col, c.a > 0. ? on : 1.), max(c.a, on)); }
  float chair = min(min(seg(q, vec2(-.2, 0.), vec2(-.17, .4), .012, .012), seg(q, vec2(.2, 0.), vec2(.17, .4), .012, .012)), min(seg(q, vec2(-.19, .4), vec2(.2, .4), .018, .018), min(seg(q, vec2(-.17, .4), vec2(-.25, .84), .013, .013), seg(q, vec2(-.19, .16), vec2(.19, .16), .008, .008))));
  vec3 wood = vec3(.2, .13, .09);
  PUT(chair, wood) PUT(seg(q, vec2(-.23, .74), vec2(-.21, .6), .02, .02), wood)
  PUT(min(seg(q, vec2(.24, .46), vec2(.36, .06), .06, .045), seg(q, vec2(.36, .04), vec2(.46, .02), .035, .022)), legs * .62)
  PUT(min(min(seg(q, vec2(-.08, .47), vec2(.27, .5), .085, .07), seg(q, vec2(.27, .49), vec2(.3, .07), .068, .05)), seg(q, vec2(.3, .035), vec2(.41, .02), .035, .024)), legs)
  float body = seg(q, vec2(-.08, .5), vec2(-.05 + book * .03, .78), .105, .085); vec3 cloth = shirt * (.72 + .4 * smoothstep(-.12, .1, q.x + (q.y - .6) * .3));
  PUT(body, cloth)
  PUT(seg(q, vec2(-.045 + book * .03, .83), vec2(-.03 + book * .06, .92), .036, .034), skin * .8)
  vec2 head = q - vec2(-.015 + book * .07, .975); head = spin(-book * .4) * head;
  PUT(min(length(head * vec2(1.06, .92)) - .068, seg(head, vec2(.05, -.01), vec2(.078, -.018), .012, .006)), skin)
  PUT(max(min(length((head - vec2(-.02, .018)) * vec2(.98, 1.)) - .073, length(head - vec2(.022, .05)) - .045), -(length(head - vec2(.075, -.035)) - .072)), vec3(.06, .045, .05))
  if (book > .5) { PUT(box(spin(-.5) * (q - vec2(.31, .68)), vec2(.085, .012)), vec3(.9, .86, .76)) PUT(box(spin(.75) * (q - vec2(.34, .72)), vec2(.085, .012)), vec3(.42, .3, .2)) }
  PUT(min(seg(q, vec2(-.05 + book * .02, .76), vec2(.05 + book * .05, .56), .042, .034), 9.), shirt * .86)
  PUT(seg(q, vec2(.05 + book * .05, .56), vec2(.22 + book * .06, .55 + book * .1), .032, .024), book > .5 ? shirt * .95 : skin)
  return c;
}
// A flower close by, out of focus: how much of it there is. soft: how far out.
float cosmos(vec2 q, float turn, float soft) { float r = length(q), a = atan(q.y, q.x) + turn; return smoothstep(1. + soft, 1. - soft, r / (.78 + .22 * abs(cos(a * 4.)))); }
float tri(vec2 p, vec2 a, vec2 b, vec2 c) { // less than 0 inside
  vec2 e = b - a, f = c - b, g = a - c; float way = sign(e.x * f.y - e.y * f.x);
  return -min(min(way * (e.x * (p.y - a.y) - e.y * (p.x - a.x)) / length(e), way * (f.x * (p.y - b.y) - f.y * (p.x - b.x)) / length(f)), way * (g.x * (p.y - c.y) - g.y * (p.x - c.x)) / length(g));
}
float wind(vec2 p) { return noise(vec2(p.x * 2.6 - T * .7, p.y * 3. + T * .1)) - .5; }
vec3 rainbow(float x) { vec3 c = exp(-pow((vec3(x) - vec3(.3, .5, .72)) * vec3(4.2, 4.6, 4.4), vec3(2.))); return mix(c, vec3(dot(c, vec3(.33))), .18) * smoothstep(0., .25, x) * smoothstep(1., .75, x); }
// Someone standing with their back to us, as high as 1: how far away their outline is. hem: how wide the coat falls.
float stander(vec2 q, float hem) {
  float coat = max(abs(q.x) - mix(hem, .082, smoothstep(0., .62, q.y)) - .008 * sin(q.x * 60.) * smoothstep(.4, 0., q.y), max(-q.y, q.y - .76)), arms = min(seg(vec2(abs(q.x), q.y), vec2(.092, .73), vec2(.118, .4), .04, .03), seg(q, vec2(-.08, .745), vec2(.08, .745), .05, .05));
  return min(min(coat, arms), min(seg(q, vec2(0., .78), vec2(0., .86), .042, .036), length((q - vec2(0., .895)) * vec2(1.1, .95)) - .082));
}
