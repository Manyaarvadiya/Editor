vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
float n = clamp(blFbm4(np, nw, 4.0, 0.5, 2.0), 0.0, 1.0);
float g = 1.0 - smoothstep(0.0, {p1}, abs(n - 0.5));
{o0} = -g * {p2} * {i2};
