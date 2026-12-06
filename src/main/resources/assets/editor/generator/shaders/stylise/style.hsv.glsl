vec3 h = stRgb2Hsv({i0}.rgb);
h.x = fract(h.x + {p0});
h.y = clamp(h.y * {p1}, 0.0, 1.0);
h.z = h.z * {p2};
{o0} = vec4(mix({i0}.rgb, stHsv2Rgb(h), clamp({i1}, 0.0, 1.0)), {i0}.a);
