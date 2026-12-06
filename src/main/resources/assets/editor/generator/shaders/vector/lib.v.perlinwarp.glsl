float nw = {i1} * 100.0; vec3 q = {i0} * {p0};
vec3 w = vec3(blPerlin4(q, nw), blPerlin4(q + vec3(5.2, 1.3, 9.1), nw), blPerlin4(q + vec3(2.7, 8.4, 3.3), nw));
{o0} = {i0} + w * {p1};
