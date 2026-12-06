vec3 sc; vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, 1.0, sc);
float hv = fract(sin(dot(sc, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
{o0} = floor(hv * {p1}) / max({p1} - 1.0, 1.0);
{o1} = (1.0 - smoothstep(0.0, {p2}, sk.x)) * {i2};
