vec3 sc; vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, 1.0, sc);
float hv = fract(sin(dot(sc, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
float near = 1.0 - clamp(abs({i2} - {p2}) / max({p3}, 0.0001), 0.0, 1.0);
{o0} = {i2} + (hv - 0.5) * {p1} * near;
