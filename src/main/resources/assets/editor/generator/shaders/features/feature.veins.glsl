vec3 q = {i0} * {p0};
float[5] w = float[5](q.x * 0.7, q.y * 0.7, q.z * 0.7, 0.0, 0.0);
vec3 o = vec3(nzFractal(w, 3, 1, 1, 3, 2.0, 0.5, {p4} + 3, 1.0)) - 0.5;
q += {p2} * 3.0 * o;
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float n = nzFractal(x, 3, 1, 1, {p3}, 2.0, 0.5, {p4}, 1.0);
{o0} = 1.0 - smoothstep(0.0, {p1}, abs(n - 0.5));
