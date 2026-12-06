float nw = {i1} * 100.0;
float a = clamp(blFbm4({i0} * {p0}, nw, 3.0, 0.5, 2.0), 0.0, 1.0);
float b = clamp(blFbm4({i0} * {p1}, nw + 3.0, 2.0, 0.5, 2.0), 0.0, 1.0);
{o0} = mix(a, b, {p2});
