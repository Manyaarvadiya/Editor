{o0} = smoothstep({p0} - {p1} * 0.25, {p0} + {p1} * 0.25, {i0});
{o1} = clamp(({p0} - {i0}) / max({p0}, 0.0001), 0.0, 1.0);
{o2} = 1.0 - smoothstep(0.0, {p1}, abs({i0} - {p0}));
