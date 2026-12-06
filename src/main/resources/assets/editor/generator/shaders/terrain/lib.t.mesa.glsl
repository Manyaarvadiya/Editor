vec3 sc; vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, 1.0, sc);
float hv = fract(sin(dot(sc, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
float top = floor(hv * {p1}) / {p1};
{o0} = top * smoothstep(0.0, 0.05 + {p2} * 0.3, sk.x) * {i2};
