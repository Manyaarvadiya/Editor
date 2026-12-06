vec3 q = {i0} * {p2};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float s = ({i1} + {p1} * (nzFractal(x, 3, 1, 1, 3, 2.0, 0.5, {p3}, 1.0) - 0.5)) * {p0};
{o0} = fract(s);
{o1} = nzHash(int(floor(s)), 0, 0, 0, 0, {p3});
