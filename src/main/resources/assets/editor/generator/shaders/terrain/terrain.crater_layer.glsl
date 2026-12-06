vec3 x = {i0} * {i4};
if ({i13} > 0.0) {
    vec3 q = x * 2.7;
    x += {i13} * 2.0 * (vec3(valueNoise(q, ({p5} + int({i15})) + 50), valueNoise(q, ({p5} + int({i15})) + 51), valueNoise(q, ({p5} + int({i15})) + 52)) - 0.5);
}
ivec3 base = ivec3(floor(x));
float cov = 0.0;
float ringAcc = 0.0;
float pitAcc = 0.0;
float hAcc = 0.0;
for (int a = -1; a <= 1; a++) {
    for (int b = -1; b <= 1; b++) {
        for (int c = -1; c <= 1; c++) {
            ivec3 at = base + ivec3(a, b, c);
            if (hashCell(at, ({p5} + int({i15})) + 13) >= {i7}) continue;
            vec3 pt = vec3(at) + cellPoint(at, ({p5} + int({i15})));
            float d1 = distance(x, pt);
            float sz = hashCell(at, ({p5} + int({i15})) + 4);
            float rad = mix({i5}, {i6}, sz * sz);
            float rh = hashCell(at, ({p5} + int({i15})) + 5);
            float dp = hashCell(at, ({p5} + int({i15})) + 6);
            float rPx = rad / {i4} * 256.0;
            float dPx = d1 / {i4} * 256.0;
            float ringed = rh < {i8} ? 1.0 : 0.0;
            float inside = 1.0 - smoothstep(rad - min(1.2 * {i4} / 256.0, rad * 0.5), rad, d1);
            float jit = 1.0 - {i14} * (1.0 - dp);
            cov = max(cov, inside * jit);
            ringAcc = max(ringAcc, ringed * exp(-(((dPx - rPx - 1.1) / 1.1) * ((dPx - rPx - 1.1) / 1.1))));
            pitAcc = max(pitAcc, step(3.0, rPx) * (1.0 - smoothstep(max(0.3 * rPx, 1.0) - 0.7, max(0.3 * rPx, 1.0), dPx)));
            float depth = sqrt(rPx) * mix(0.7, 1.3, dp) * 0.75;
            float fr = clamp(d1 / rad, 0.0, 1.0);
            float fade = smoothstep(0.0, 1.0, (rPx - dPx) / max(0.18 * rPx, 1.5));
            float hollow = -depth * fade * (1.0 - 0.25 * fr * fr);
            float rx = (dPx - rPx - 0.6) / (1.0 + 0.05 * rPx);
            float rim = (0.30 + 0.55 * ringed) * depth * exp(-rx * rx);
            float reach = 1.0 - smoothstep(rPx + 4.0, rPx + 6.0, dPx);
            hAcc += (hollow + rim) * reach;
        }
    }
}
{o0} = {i1} + {i3} * (-{i9} * cov + {i10} * ringAcc - {i12} * pitAcc);
{o1} = {i2} + {i11} * hAcc;
