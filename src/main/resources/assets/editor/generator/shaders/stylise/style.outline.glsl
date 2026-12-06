float g = length(vec2(dFdx({i0}), dFdy({i0}))) * {p0};
{o0} = smoothstep({p1}, {p1} + {p2}, g);
