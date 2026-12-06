vec3 s1; vec3 s2; vec3 s3; vec4 k1 = blCentre4({i0} * {p0}, {i1} * 100.0 * {p0}, 1.0, s1); vec4 k2 = blCentre4({i0} * {p0} * 2.3, {i1} * 100.0 + 5.0, 1.0, s2); vec4 k3 = blCentre4({i0} * {p0} * 5.1, {i1} * 100.0 + 9.0, 1.0, s3);
float web = 1.0 - smoothstep(0.0, {p2}, k1.x);
if ({p1} >= 2.0) web = max(web, (1.0 - smoothstep(0.0, {p2} * 0.8, k2.x)) * 0.7);
if ({p1} >= 3.0) web = max(web, (1.0 - smoothstep(0.0, {p2} * 0.6, k3.x)) * 0.5);
{o0} = web * {i2};
{o1} = -web * {p3} * {i2};
