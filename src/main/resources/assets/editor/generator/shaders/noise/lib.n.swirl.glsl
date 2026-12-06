vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
vec3 wq = np * 0.7; vec3 wv = vec3(blPerlin4(wq, nw), blPerlin4(wq + vec3(5.2, 1.3, 9.1), nw), blPerlin4(wq + vec3(2.7, 8.4, 3.3), nw));
np += wv * {p3};
float n = clamp(blFbm4(np, nw, {p1}, {p2}, 2.0), 0.0, 1.0);
{o0} = n;
