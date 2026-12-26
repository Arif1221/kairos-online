// What doesn't move is painted once: N is which of the two sheets.
uniform int N; out vec4 o;
void main() {
  vec4 all = vec4(0);
  for (int i = 0; i < 4; i++) {
    vec2 at = (gl_FragCoord.xy + vec2(i % 2, i / 2) * .5 - .25) / S, uv = vec2(at.x, V.y + (at.y - .5) * 2. * V.w); vec4 c = sheet(N, uv, vec2((uv.x - .5) * HALF * 2., uv.y));
    all += vec4(clamp(c.rgb, 0., 1.) * c.a, c.a) * .25;
  }
  o = all;
}
