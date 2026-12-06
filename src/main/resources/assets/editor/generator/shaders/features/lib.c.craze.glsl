vec3 s1; vec3 s2; vec4 k1 = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, 1.0, s1); vec4 k2 = blCentre4({i0} * {p1}, {i1} * 100.0 * {p1} + 7.0, 1.0, s2);
{o0} = max(1.0 - smoothstep(0.0, {p2}, k1.x), (1.0 - smoothstep(0.0, {p2} * 0.7, k2.x)) * 0.6) * {i2};
