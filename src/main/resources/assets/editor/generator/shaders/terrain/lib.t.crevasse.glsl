vec3 sc; vec4 sk = blCentre4({i0} * {p0} * vec3(1.0, 0.4, 1.0), {i1} * 100.0, 0.8, sc);
float m = 1.0 - smoothstep(0.0, {p1}, sk.x);
{o1} = m * {i2};
{o0} = -m * {p2} * {i2};
