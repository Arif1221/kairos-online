precision highp float; precision highp int;
// From Kairos Music for desktop (its liveArt.ts), where the scenes are as wide as a screen. A phone looks at a part of them.
// R: the size of the whole scene, S: of the picture, V: the middle of what is seen of it and half its size, T: seconds,
// L and K: how loud, and the beat, D: 1 in the light theme, C: the scene's colours, dark to light, A and B: its sheets.
uniform vec2 R, S; uniform vec4 V; uniform float T, L, K, D, M; uniform vec3 C[7];
uniform sampler2D A, B;
#define HALF (R.x / R.y * .5)
vec2 place(vec2 dot_) { return V.xy + (dot_ / S - .5) * 2. * V.zw; }
vec2 whole(vec2 p) { return vec2(p.x / (HALF * 2.) + .5, p.y); }
// A sheet is as wide as the scene, and as high as what is seen of it.
vec4 pick(sampler2D s, vec2 uv) { return texture(s, vec2(uv.x, (uv.y - V.y) / (2. * V.w) + .5)); }
// A loop whose length the driver can't know ahead isn't written out in full by it: that alone took seconds.
#define UPTO(n) (R.x > 0. ? n : 0)
float hash(vec2 p) { vec3 q = fract(vec3(p.xyx) * .1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
vec2 hash2(vec2 p) { return vec2(hash(p), hash(p + 71.7)); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p); f = f * f * f * (f * (f * 6. - 15.) + 10.);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + 1.), f.x), f.y);
}
const mat2 TURN = mat2(.8, .6, -.6, .8);
float clouds(vec2 p, int n) { float v = 0., a = .5; for (int i = 0; i < UPTO(n); i++) { v += a * noise(p); p = TURN * p * 2.03 + 17.; a *= .5; } return v; }
// Light on dark adds up; on the pale paper of the light theme it has to tint instead.
vec3 lay(vec3 under, vec3 c, float a) { return mix(under + c * a, mix(under, c, clamp(a, 0., 1.)), D); }
vec3 over(vec3 c, vec4 top) { return c * (1. - top.a) + top.rgb; }
vec4 put(vec4 b, vec3 c, float a) { return b * (1. - a) + vec4(c, 1.) * a; }
float stars(vec2 p, float size, float few) {
  vec2 i = floor(p), f = fract(p) - .5, h = hash2(i);
  if (h.x < few) return 0.;
  float d = length(f - (h - .5) * vec2(0., .6) - vec2(hash(i + 9.) - .5, 0.) * .6);
  return smoothstep(size, 0., d) * (.45 + .55 * sin(T * (.6 + h.y * 2.) + h.y * 60.)) * (.4 + .6 * h.y);
}
// The moon's face, q from its middle to its edge at 1: dark seas, craters, and a rim that falls away.
float moonface(vec2 q) {
  float v = .98 - .36 * smoothstep(.4, .66, clouds(q * 1.5 + 5.3, 4)) + .1 * (noise(q * 26.) - .5);
  for (int i = 0; i < UPTO(3); i++) {
    vec2 k = q * (2.6 + 2.9 * float(i)) + float(i) * 7., id = floor(k), h = hash2(id); float r = .1 + .24 * h.x * h.y, d = length(fract(k) - .5 - (h - .5) * .4) / r;
    if (h.y > .35) v += .07 * smoothstep(.35, 0., abs(d - 1.)) - .09 * smoothstep(1., .3, d);
  }
  return mix(v * (.68 + .34 * sqrt(max(1. - dot(q, q), 0.))), 1., .72 * D);
}
// These are for sheets: too dear for every frame. Mountain sides and rocks, x: how high, y: how much light they get from the right.
vec2 crags(vec2 q) {
  q += .22 * vec2(noise(q * 2.3), noise(q * 2.3 + 9.)); vec2 v = vec2(0);
  for (int k = 0; k < UPTO(2); k++) { vec2 z = q + float(k) * vec2(.07, .06); float a = .5; for (int i = 0; i < UPTO(6); i++) { v[k] += a * (1. - abs(noise(z) * 2. - 1.)); z = TURN * z * 2.1 + 3.7; a *= .5; } }
  return vec2(v.x, clamp((v.x - v.y) * 4.5 + .45, 0., 1.));
}
// A fir with its branches and needles, q from its foot and 1 high. x: is it there, y: how high on its branch, which is where light and snow lie.
vec2 fir(vec2 q, float seed) {
  float x = abs(q.x); if (q.y < 0. || q.y > 1. || x > .3) return vec2(0);
  vec2 v = vec2(step(x, .003 + .011 * (1. - q.y)), .1); float side = step(0., q.x), first = floor((1. - q.y) * 19.);
  for (int j = -5; j < UPTO(2); j++) {
    float k = first + float(j), h = hash(vec2(k * 2. + side, seed)), from = 1. - (k + .2 + .6 * h) / 19., len = (.012 + (1. - from) * .27) * (.6 + .55 * h), u = x / len; if (k < 0. || from < .05 || u > 1.) continue;
    float d = q.y - from + x * (.5 + .3 * h) - .16 * x * u, up = .009 * (.3 + noise(vec2(x * 230., k + seed))), low = (.012 + .036 * (1. - u)) * (.35 + noise(vec2(x * 150. + d * 60., k * 5. + seed)));
    if (d < up && d > -low) v = vec2(1., smoothstep(-low, up, d) * (.55 + .45 * u));
  }
  return v;
}
