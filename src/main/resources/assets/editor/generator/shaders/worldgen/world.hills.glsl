vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float n = nzFractal(x, 3, 1, 1, {p2}, 2.0, 0.5, {p4}, 1.0);
n = mix(n, n * n * (3.0 - 2.0 * n), {p3});
{o0} = n * {p1};
