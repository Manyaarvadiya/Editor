float v = clamp({i0}, 0.0, 1.0);
{o0} = vec4(stHsv2Rgb(vec3(mix({p0}, {p1}, v), {p2}, {p3})), 1.0);
