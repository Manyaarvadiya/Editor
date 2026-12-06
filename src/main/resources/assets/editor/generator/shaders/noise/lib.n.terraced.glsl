vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
float n = clamp(blFbm4(np, nw, {p1}, {p2}, 2.0), 0.0, 1.0);
float qs = max({p3}, 1.0); float qf = n * qs; float qi = floor(qf); {o0} = (qi + smoothstep(0.5 - 0.5 * {p4}, 0.5 + 0.5 * {p4} + 0.00001, qf - qi)) / qs;
