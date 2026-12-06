vec3 q = {i0} * {p0};
float[5] x = float[5](q.x, q.y, q.z, 0.0, 0.0);
float n = nzFractal(x, 3, 1, 1, {p3}, 2.0, 0.5, {p5}, 1.0);
float band = 0.5 + 0.5 * cos(normalize({i0}).y * 18.0);
n = mix(n, n * (0.5 + band), {p4});
{o0} = smoothstep(1.0 - {p1} - {p2}, 1.0 - {p1} + {p2}, n);
