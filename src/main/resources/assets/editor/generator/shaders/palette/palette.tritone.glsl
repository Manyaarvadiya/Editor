float v = clamp({i0}, 0.0, 1.0);
vec3 c = v < {p3} ? mix({p0}.rgb, {p1}.rgb, v / max({p3}, 0.0001)) : mix({p1}.rgb, {p2}.rgb, (v - {p3}) / max(1.0 - {p3}, 0.0001));
{o0} = vec4(c, 1.0);
