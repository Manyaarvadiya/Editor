vec3 q = {i0} * {p0}; q.y *= 1.0 / max({p1}, 1.0);
vec3 sc; vec4 sk = blCentre4(q, {i1} * 100.0 * {p0}, 1.0, sc);
{o0} = (1.0 - smoothstep(0.0, {p2}, sk.x)) * {i2};
