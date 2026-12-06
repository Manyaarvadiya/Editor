vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float e = nzWorley(x, 3, {p3}, 0.9, 2);
float v = 1.0 - smoothstep(0.0, {p1}, e);
{o0} = {i1} - {p2} * v;
{o1} = v;
