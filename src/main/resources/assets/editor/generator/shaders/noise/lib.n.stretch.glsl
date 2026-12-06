vec3 np = {i0} * {p0} * vec3({p3}, {p4}, {p5}); float nw = {i1} * 100.0;
float n = clamp(blFbm4(np, nw, {p1}, {p2}, 2.0), 0.0, 1.0);
{o0} = n;
