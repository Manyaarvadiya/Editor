vec3 f = fract({i1} * {p0}) - 0.5;
float r = sqrt(clamp({i0}, 0.0, 1.0)) * 0.6;
{o0} = 1.0 - smoothstep(r - {p1}, r + {p1}, length(f));
