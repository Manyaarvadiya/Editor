vec3 sc; vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
float cr = (1.0 - smoothstep(0.0, {p2}, sk.x)) * {i2};
{o1} = cr;
{o0} = ({p3} * smoothstep(0.0, 0.4, sk.x) - cr) * {i2};
