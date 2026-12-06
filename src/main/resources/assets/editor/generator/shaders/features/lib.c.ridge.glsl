vec3 sc; vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
{o0} = (1.0 - clamp((sk.x - {p2}) / max({p3} - {p2}, 0.0001), 0.0, 1.0)) * {p4} * {i2};
