vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float r = nzFractal(x, 3, 1, 2, {p2}, 2.0, 0.5, {p3}, 1.0);
{o0} = r * clamp({i1}, 0.0, 1.0) * {p1};
