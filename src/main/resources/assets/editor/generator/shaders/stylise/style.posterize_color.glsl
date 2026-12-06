float n = float({p0}) - 1.0;
{o0} = vec4(floor(clamp({i0}.rgb, 0.0, 1.0) * n + 0.5) / n, {i0}.a);
