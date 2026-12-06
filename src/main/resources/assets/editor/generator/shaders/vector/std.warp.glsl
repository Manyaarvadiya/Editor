vec3 sc;
vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, 1.0, sc);
vec3 hv = fract(sin(vec3(dot(sc, vec3(12.9898, 78.233, 37.719)), dot(sc, vec3(39.346, 11.135, 83.155)), dot(sc, vec3(73.156, 52.235, 9.151)))) * 43758.5453) - 0.5;
{o0} = {i0} + hv * {p1};
