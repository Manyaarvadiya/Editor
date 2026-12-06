vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float n = nzFractal(x, 3, 1, 1, 3, 2.0, 0.5, {p4}, 1.0);
float lake = smoothstep({p1}, {p1} + 0.05, n) * step({p3}, {i1}) * (1.0 - smoothstep({p2} - 0.03, {p2}, {i1}));
{o0} = lake;
{o1} = mix({i1}, {p3} - 0.01, lake);
