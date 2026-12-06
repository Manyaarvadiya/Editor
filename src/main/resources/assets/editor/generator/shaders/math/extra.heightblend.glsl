float m = clamp({i2} + ({i1} - {i0}) * 0.5 * {p0} * 0.25, 0.0, 1.0);
{o0} = mix({i0}, {i1}, smoothstep(0.5 - 0.5 / max({p0}, 1.0), 0.5 + 0.5 / max({p0}, 1.0), m));
