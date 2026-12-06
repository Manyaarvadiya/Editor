vec3 pd = normalize({i0} * 2.0 - 1.0 + vec3(0.00001));
float n = clamp(blFbm4({i0} * 5.0, {i1} * 100.0, 4.0, 0.5, 2.0), 0.0, 1.0) - 0.5;
{o0} = smoothstep({p0} - {p2}, {p0} + {p2} + 0.00001, abs(pd.y) + n * {p1});
