vec3 q = {i0} * {p0};
float[5] a = float[5](q.x, q.y, q.z, 0.0, 0.0);
float[5] b = float[5](q.x + 5.2, q.y + 1.3, q.z + 9.1, 0.0, 0.0);
float[5] c = float[5](q.x + 2.7, q.y + 8.3, q.z + 3.9, 0.0, 0.0);
vec3 w = vec3(nzFractal(a, 3, 1, 1, 3, 2.0, 0.5, {p3}, 1.0), nzFractal(b, 3, 1, 1, 3, 2.0, 0.5, {p3} + 1, 1.0), nzFractal(c, 3, 1, 1, 3, 2.0, 0.5, {p3} + 2, 1.0)) - 0.5;
vec3 r = q + {p1} * 2.0 * w;
float[5] x = float[5](r.x, r.y, r.z, 0.0, 0.0);
{o0} = nzFractal(x, 3, 1, 1, {p2}, 2.0, 0.5, {p3} + 9, 1.0);
