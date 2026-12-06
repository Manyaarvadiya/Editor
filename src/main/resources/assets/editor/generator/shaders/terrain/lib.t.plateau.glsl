float s = smoothstep({p0} - {p1}, {p0} + {p1} + 0.00001, {i0});
{o0} = mix({i0}, mix(min({i0}, {p0}), {p0} + 0.0, s), {p2});
