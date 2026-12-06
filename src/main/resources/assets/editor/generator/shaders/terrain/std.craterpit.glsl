vec3 sc;
vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
float pb = 1.0 - smoothstep(0.0, 0.5, sk.x);
float rim = exp(-pow(max(sk.x - 0.5, 0.0) / max({p4}, 0.0001), 2.0)) * smoothstep(0.35, 0.5, sk.x);
{o1} = rim * {i2};
{o0} = (-pb * {p2} + rim * {p3}) * {i2};
