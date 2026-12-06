vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float m = nzFractal(x, 3, 1, 1, {p3}, 2.0, 0.5, {p4}, 1.0);
m += {p2} * exp(-abs({i1} - {p1}) * 8.0);
m *= mix(0.55, 1.0, clamp({i2}, 0.0, 1.0));
{o0} = clamp(m, 0.0, 1.0);
