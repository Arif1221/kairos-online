flat in vec4 E; flat in float I; out vec4 o;
void main() { vec4 b = bit(I, E, place(gl_FragCoord.xy)); if (D > .5 && b.a > .001) b.rgb = sunlit(b.rgb / b.a) * b.a; o = vec4(b.rgb * corners(), b.a); }
