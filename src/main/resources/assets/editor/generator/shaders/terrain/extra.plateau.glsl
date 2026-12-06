float over = smoothstep({p0} - {p2}, {p0} + {p2}, {i0});
{o0} = mix({i0}, mix({i0}, {p0}, 1.0), over * {p1});
