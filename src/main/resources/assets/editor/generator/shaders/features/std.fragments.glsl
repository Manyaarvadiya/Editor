vec3 sc;
vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
{o0} = fract(sin(dot(sc, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
{o1} = 1.0 - smoothstep(0.0, 0.08, sk.x);
{o2} = sk.x;
