vec3 sc;
vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
{o0} = (1.0 - smoothstep(0.0, {p2}, sk.x)) * {i2};
