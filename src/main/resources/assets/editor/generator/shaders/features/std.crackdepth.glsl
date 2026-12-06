vec3 sc;
vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
float pr = 1.0 - clamp((sk.x - {p2}) / max({p3} - {p2}, 0.0001), 0.0, 1.0);
{o1} = pr * {i2};
{o0} = -{o1} * {p4};
