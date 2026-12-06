vec3 q = {i0};
float[5] a = float[5](q.x * {p1}, q.y * {p1}, q.z * {p1}, 0.0, 0.0);
float[5] b = float[5](q.x * {p0}, q.y * {p0}, q.z * {p0}, 0.0, 0.0);
float m = smoothstep({p5} - 0.15, {p5} + 0.15, nzFractal(a, 3, 1, 1, 3, 2.0, 0.5, {p4}, 1.0));
float r = pow(nzFractal(b, 3, 1, 2, {p3}, 2.0, 0.5, {p4} + 7, 1.0), {p2});
{o0} = r * m;
{o1} = m;
