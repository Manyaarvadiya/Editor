vec3 sc; vec4 sk = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, {p1}, sc);
float hv = fract(sin(dot(sc, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
{o0} = mix(hv, hv * smoothstep(0.0, 0.3, sk.x), {p2});
