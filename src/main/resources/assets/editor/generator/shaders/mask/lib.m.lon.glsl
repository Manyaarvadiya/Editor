vec3 pd = normalize({i0} * 2.0 - 1.0 + vec3(0.00001));
float lon = degrees(atan(pd.z, pd.x));
float d = abs(mod(lon - {p0} + 180.0, 360.0) - 180.0);
{o1} = lon / 180.0;
{o0} = 1.0 - smoothstep({p1} * (1.0 - {p2}) * 0.5, {p1} * 0.5 + 0.00001, d);
