vec3 q = {i1} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float n = nzFractal(x, 3, 1, 1, {p3}, 2.0, 0.5, {p4}, 1.0);
{o0} = vec4(mix({i0}.rgb, {i0}.rgb * {p2}.rgb * 2.0, n * {p1}), {i0}.a);
