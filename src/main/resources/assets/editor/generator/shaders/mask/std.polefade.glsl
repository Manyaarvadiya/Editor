vec3 pd = normalize({i0} * 2.0 - 1.0 + vec3(0.00001));
float lat = abs(pd.y);
float pm = smoothstep({p0}, max({p1}, {p0} + 0.0001), lat);
{o1} = lat;
{o0} = {p2} == 0 ? 1.0 - pm : pm;
