vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
float n = clamp(blFbm4(np, nw, {p1}, {p2}, 2.0), 0.0, 1.0);
{o0} = smoothstep(1.0 - {p3} - {p4}, 1.0 - {p3} + {p4} + 0.00001, n);
