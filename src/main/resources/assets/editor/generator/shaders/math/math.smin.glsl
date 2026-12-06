float k = max({p0}, 0.00001);
float h = clamp(0.5 + 0.5 * ({i1} - {i0}) / k, 0.0, 1.0);
{o0} = mix({i1}, {i0}, h) - k * h * (1.0 - h);
