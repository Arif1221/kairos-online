out vec4 o;
void main() { // painted once, so it can take its time
  vec3 c = vec3(0); for (int i = 0; i < 4; i++) c += look(place(gl_FragCoord.xy + vec2(i % 2, i / 2) * .5 - .25)) * .25;
  o = vec4(c * corners() + (hash(gl_FragCoord.xy) - .5) / 160., 1);
}
