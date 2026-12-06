vec3 nrm = normalize({i0});
float lat = abs(nrm.y);
vec3 q = {i0} * {p5};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float base = mix({p0}, {p1}, pow(lat, 1.3));
float t = base - {p2} * max({i1} - {p3}, 0.0) + {p4} * (nzFractal(x, 3, 1, 1, 4, 2.0, 0.5, {p6}, 1.0) - 0.5) * 2.0;
{o0} = clamp(t, 0.0, 1.0);
