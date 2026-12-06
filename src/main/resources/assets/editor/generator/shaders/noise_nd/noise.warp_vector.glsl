vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
{o0} = {i0} + {p1} * (vec3(nzFractal(x, 3, 1, 1, {p2}, 2.0, 0.5, {p3} + 1, 1.0), nzFractal(x, 3, 1, 1, {p2}, 2.0, 0.5, {p3} + 2, 1.0), nzFractal(x, 3, 1, 1, {p2}, 2.0, 0.5, {p3} + 3, 1.0)) - 0.5);
