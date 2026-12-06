float s = clamp(length(vec2(dFdx({i0}), dFdy({i0}))) * {p0}, 0.0, 1.0);
{o0} = s;
{o1} = smoothstep({p1}, max({p2}, {p1} + 0.0001), s);
