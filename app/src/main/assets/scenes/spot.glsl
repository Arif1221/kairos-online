// Small things that move (petals, rain, seeds), a square for each.
flat out vec4 E; flat out float I;
void main() { I = float(gl_InstanceID); vec4 s = spot(I, E); vec2 p = s.xy + (vec2(gl_VertexID % 2, gl_VertexID / 2) * 2. - 1.) * s.zw; gl_Position = vec4((p - V.xy) / V.zw, 0, 1); }
