vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float d = nzWorley(x, 3, {p2}, 1.0, 0);
{o0} = fract(d * float({p1}));
float[5] f = float[5](floor(q.x), floor(q.y), floor(q.z), 0.0, 0.0);
{o1} = nzValue(f, 3, {p2} + 11);
