float base = clamp({i0} + ({i1} - 0.5) * {p1}, 0.0, 1.0);
float sea = 1.0 - {p0};
float v = clamp((base - sea) / max(1.0 - sea, 0.0001) * 0.5 + 0.5, 0.0, 1.0);
{o0} = pow(v, {p3});
{o1} = 1.0 - smoothstep(0.0, {p2}, abs(base - sea));
