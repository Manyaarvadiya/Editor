vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
float n = clamp(blFbm4(np, nw, {p1}, {p2}, 2.0), 0.0, 1.0);
{o0} = smoothstep({p3}, max({p4}, {p3} + 0.0001), n);
