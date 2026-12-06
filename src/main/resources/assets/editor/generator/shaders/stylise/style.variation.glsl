vec3 q = {i1} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
vec3 h = stRgb2Hsv({i0}.rgb);
h.x = fract(h.x + ({p1}) * (nzValue(x, 3, {p4}) - 0.5) * 2.0);
h.y = clamp(h.y + {p2} * (nzValue(x, 3, {p4} + 1) - 0.5) * 2.0, 0.0, 1.0);
h.z = clamp(h.z + {p3} * (nzValue(x, 3, {p4} + 2) - 0.5) * 2.0, 0.0, 1.0);
{o0} = vec4(stHsv2Rgb(h), {i0}.a);
