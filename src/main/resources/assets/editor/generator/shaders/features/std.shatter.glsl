vec3 sc;
vec4 sk = blCentre4({i0} * {p2}, {i1} * 100.0 * {p2}, 1.0, sc);
float cid = fract(sin(dot(sc, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
float near = 1.0 - clamp(abs({i2} - {p0}) / max({p1}, 0.0001), 0.0, 1.0);
{o1} = near;
{o0} = {i2} + (cid - 0.5) * 2.0 * {p3} * near;
