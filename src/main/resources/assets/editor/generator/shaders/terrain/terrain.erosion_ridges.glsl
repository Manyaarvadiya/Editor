float[5] x = float[5]({i0}.x * {p0}, {i0}.y * {p0}, {i0}.z * {p0}, 0.0, 0.0);
float r = nzFractal(x, 3, 1, 2, {p1}, 2.0, 0.5, {p4}, 1.0);
float valley = pow(clamp(r, 0.0, 1.0), {p2});
float[5] y = float[5](x[0] * 2.3, x[1] * 2.3, x[2] * 2.3, 0.0, 0.0);
float wear = nzFractal(y, 3, 0, 1, 3, 2.0, 0.5, {p4} + 71, 1.0);
{o0} = {i1} + valley * (1.0 - {p3} * wear);
