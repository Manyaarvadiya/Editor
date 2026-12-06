float s = float(max({p0} - 1, 1));
float q = floor(clamp({i0}, 0.0, 1.0) * s + 0.5) / s;
{o0} = mix(q, {i0}, clamp({p1}, 0.0, 1.0));
