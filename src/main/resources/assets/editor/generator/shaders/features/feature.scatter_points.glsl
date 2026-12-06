vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float d = nzWorley(x, 3, {p3}, 1.0, 0);
float on = step(nzValue(x, 3, {p3} + 5), {p2});
{o0} = (1.0 - smoothstep({p1} * 0.6, {p1}, d)) * on;
{o1} = d;
