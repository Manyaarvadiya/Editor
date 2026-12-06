vec3 pd = normalize({i0} * 2.0 - 1.0 + vec3(0.00001));
{o1} = pd.y;
{o0} = 1.0 - smoothstep({p1} * (1.0 - {p2}), {p1} + 0.00001, abs(pd.y - {p0}));
