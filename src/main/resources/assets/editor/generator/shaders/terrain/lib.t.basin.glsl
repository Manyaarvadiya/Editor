float n = clamp(blFbm4({i0} * {p0}, {i1} * 100.0, 3.0, 0.5, 2.0), 0.0, 1.0);
float m = 1.0 - smoothstep({p2}, max({p3}, {p2} + 0.0001), n);
{o1} = m * {i2};
{o0} = -m * {p1} * {i2};
