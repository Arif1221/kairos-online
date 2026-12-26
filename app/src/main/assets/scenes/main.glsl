out vec4 o;
void main() { o = vec4(look(place(gl_FragCoord.xy)) * corners() + (hash(gl_FragCoord.xy) - .5) / 160., 1); } // the grain hides the steps in soft colours
