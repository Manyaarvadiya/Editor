vec3 d = normalize({i0} + vec3(0.0000001));
float la = abs(d.y) + ({i2} - 0.5) * {p0};
float t = clamp(1.0 - la - max({i1} - 0.45, 0.0) * {p1}, 0.0, 1.0);
{o0} = t;
{o1} = 1.0 - smoothstep({p2} - 0.1, {p2} + 0.1, t);
{o3} = smoothstep({p3} - 0.1, {p3} + 0.1, t) * smoothstep(0.0, 0.2, 1.0 - la);
{o2} = clamp(1.0 - {o1} - {o3}, 0.0, 1.0);
