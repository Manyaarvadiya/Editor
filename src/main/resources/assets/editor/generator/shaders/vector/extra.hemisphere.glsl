vec3 d = normalize({i0} + vec3(0.0000001));
{o0} = smoothstep(-{p0}, {p0}, d.y);
{o1} = smoothstep(-{p0}, {p0}, d.x);
{o2} = smoothstep(-{p0}, {p0}, d.z);
