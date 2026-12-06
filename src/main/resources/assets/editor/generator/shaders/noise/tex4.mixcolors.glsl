float mp[5] = float[5]({p1}, {p2}, 1.0, 1.0, 1.0);
float mv[5] = float[5]({p3}, {p4}, 1.0, 1.0, 1.0);
float m = blRamp({i3}, {p0}, 2, mp, mv);
vec3 ab = mix({i0}, {i1}, clamp(m, 0.0, 1.0));
{o0} = mix(ab, {i2}, clamp({i4}, 0.0, 1.0));
