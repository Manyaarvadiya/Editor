float span = {p1} - {p0};
float t = clamp(({i0} - {p0}) / (abs(span) < 0.000001 ? 1.0 : span), 0.0, 1.0);
{o0} = t * t * (3.0 - 2.0 * t);
