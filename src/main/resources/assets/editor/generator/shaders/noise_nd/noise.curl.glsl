vec3 q = {i1} * {i0};
float e = 0.02;
vec3 c = vec3(0.0);
for (int a = 0; a < 3; a++) {
    vec3 d = vec3(a == 0 ? e : 0.0, a == 1 ? e : 0.0, a == 2 ? e : 0.0);
    vec3 pa = q + d;
    vec3 pb = q - d;
    float[5] xa = float[5](pa.x, pa.y, pa.z, 0.0, 0.0);
    float[5] xb = float[5](pb.x, pb.y, pb.z, 0.0, 0.0);
    vec3 va = vec3(nzFractal(xa, 3, 1, {p0}, {p1}, 2.0, 0.5, {p2} + 1, 1.0), nzFractal(xa, 3, 1, {p0}, {p1}, 2.0, 0.5, {p2} + 2, 1.0), nzFractal(xa, 3, 1, {p0}, {p1}, 2.0, 0.5, {p2} + 3, 1.0));
    vec3 vb = vec3(nzFractal(xb, 3, 1, {p0}, {p1}, 2.0, 0.5, {p2} + 1, 1.0), nzFractal(xb, 3, 1, {p0}, {p1}, 2.0, 0.5, {p2} + 2, 1.0), nzFractal(xb, 3, 1, {p0}, {p1}, 2.0, 0.5, {p2} + 3, 1.0));
    vec3 g = (va - vb) / (2.0 * e);
    if (a == 0) { c.y += g.z; c.z -= g.y; }
    if (a == 1) { c.x -= g.z; c.z += g.x; }
    if (a == 2) { c.x += g.y; c.y -= g.x; }
}
{o0} = c;
