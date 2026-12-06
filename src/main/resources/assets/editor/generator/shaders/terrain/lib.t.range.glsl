vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
float r = 1.0 - abs(2.0 * clamp(blFbm4(np, nw, 6.0, 0.5, 2.0), 0.0, 1.0) - 1.0);
float m = smoothstep({p2}, max({p3}, {p2} + 0.0001), clamp(blFbm4(np * 0.3, nw + 2.0, 3.0, 0.5, 2.0), 0.0, 1.0));
{o0} = r * m * {p1} * {i2};
