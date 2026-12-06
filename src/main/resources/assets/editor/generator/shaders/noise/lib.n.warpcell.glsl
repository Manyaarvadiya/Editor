vec3 wp = {i0} * {p0}; float nw = {i1} * 100.0;
wp += (vec3(blPerlin4(wp * 0.6, nw), blPerlin4(wp * 0.6 + 4.1, nw), blPerlin4(wp * 0.6 + 8.3, nw)) - 0.5) * {p1} * 4.0;
{o0} = clamp(blVoro4(wp, nw, 1.0), 0.0, 1.0);
