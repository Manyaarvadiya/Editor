{
    vec3 x = {i0} * {p0};
    ivec3 base = ivec3(floor(x));
    float best = 9.0;
    vec3 bp = vec3(0.0);
    float rad = 0.2;
    for (int a = -1; a <= 1; a++) {
        for (int b = -1; b <= 1; b++) {
            for (int c = -1; c <= 1; c++) {
                ivec3 at = base + ivec3(a, b, c);
                if (hashCell(at, {p4} + 13) >= {p3}) continue;
                vec3 pt = vec3(at) + cellPoint(at, {p4});
                float d = distance(x, pt);
                if (d < best) {
                    best = d;
                    bp = pt;
                    rad = mix({p1}, {p2}, hashCell(at, {p4} + 4));
                }
            }
        }
    }
    float r = best / rad;
    vec3 dir = normalize(x - bp + vec3(0.00001));
    float rays = smoothstep(0.35, 0.75, valueNoise(dir * 5.0 + bp * 3.0, {p4} + 9));
    float outside = smoothstep(0.9, 1.1, r);
    float fall = max(r - 1.0, 0.0) / (1.4 + 2.2 * rays);
    float halo = outside * exp(-fall * fall) * (0.4 + 0.6 * rays);
    float rimB = exp(-pow((r - 1.0) / 0.18, 2.0));
    float floorB = (1.0 - outside) * 0.35;
    {o0} = {i1} + {p5} * (halo + 0.6 * rimB + floorB);
    float hollow = -(1.0 - min(r * r, 1.0)) * (1.0 - outside);
    {o1} = {i2} + {p6} * (hollow * 1.2 + rimB * 0.8);
}
