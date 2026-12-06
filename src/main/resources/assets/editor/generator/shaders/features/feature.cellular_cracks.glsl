vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float e = nzWorley(x, 3, {p3}, {p2}, 2);
{o0} = 1.0 - smoothstep(0.0, {p1}, e);
{o1} = nzWorley(x, 3, {p3}, {p2}, 0);
