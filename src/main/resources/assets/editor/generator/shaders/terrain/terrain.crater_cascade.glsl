float tcur = {i1};
float hcur = {i2};
for (int it = 0; it < 10; it++) {
    if (it >= {p0}) break;
    float fit = float(it);
    float kSc = {i4} * pow({i5}, fit);
    float kDn = clamp({i6} * pow({i7}, fit), 0.0, 1.0);
    float kMn = {i8};
    float kMx = {i9};
    float kRc = {i10};
    float kDt = {i11};
    float kRg = {i12};
    float kRl = {i13} * pow({i14}, fit);
    float kPt = 0.0;
    float kWb = {i15};
    float kJt = {i16};
    int kSd = ({p14} + int({i17})) + 100 * (it + 1);
    vec3 x0 = {i0};
    float zoneK = {i3};
                vec3 x = x0 * kSc;
                if (kWb > 0.0) {
                    vec3 q = x * 2.7;
                    x += kWb * 2.0 * (vec3(valueNoise(q, kSd + 50), valueNoise(q, kSd + 51), valueNoise(q, kSd + 52)) - 0.5);
                }
                ivec3 base = ivec3(floor(x));
                float cov = 0.0;
                float ringAcc = 0.0;
                float hAcc = 0.0;
                for (int a = -1; a <= 1; a++) {
                    for (int b = -1; b <= 1; b++) {
                        for (int c = -1; c <= 1; c++) {
                            ivec3 at = base + ivec3(a, b, c);
                            if (hashCell(at, kSd + 13) >= kDn) continue;
                            vec3 pt = vec3(at) + cellPoint(at, kSd);
                            float d1 = distance(x, pt);
                            float sz = hashCell(at, kSd + 4);
                            float rad = mix(kMn, kMx, sz * sz);
                            float rh = hashCell(at, kSd + 5);
                            float dp = hashCell(at, kSd + 6);
                            float rPx = rad / kSc * 256.0;
                            float dPx = d1 / kSc * 256.0;
                            float ringed = rh < kRc ? 1.0 : 0.0;
                            float inside = 1.0 - smoothstep(rad - min(1.2 * kSc / 256.0, rad * 0.5), rad, d1);
                            float jit = 1.0 - kJt * (1.0 - dp);
                            cov = max(cov, inside * jit);
                            ringAcc = max(ringAcc, ringed * exp(-(((dPx - rPx - 1.1) / 1.1) * ((dPx - rPx - 1.1) / 1.1))));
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
                tcur = tcur + zoneK * (-kDt * cov + kRg * ringAcc);
                hcur = hcur + kRl * hAcc;

}
{o0} = tcur;
{o1} = hcur;
