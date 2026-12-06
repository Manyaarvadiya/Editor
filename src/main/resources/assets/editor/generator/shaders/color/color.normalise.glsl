float cnt = max(float({p0}), 2.0);
float bi = clamp(floor({i0} + 0.5), 0.0, cnt - 1.0);
{o0} = mix({p1}, {p2}, bi / (cnt - 1.0));
