vec3 np = {i0} * {p0}; float n = clamp(blFbm4(np, {i1} * 100.0, 5.0, 0.5, 2.0), 0.0, 1.0);
float m = 1.0 - smoothstep(0.0, {p1}, abs(n - 0.5));
{o1} = m * {i2};
{o0} = -m * {p2} * {i2};
