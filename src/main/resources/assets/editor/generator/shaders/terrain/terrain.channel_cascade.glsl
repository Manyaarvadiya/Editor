float tcur = {i1};
float hcur = {i2};
float ll = 0.0;
for (int it = 0; it < 6; it++) {
    if (it >= {p0}) break;
    float fit = float(it);
    float rF = {i3} * pow({i4}, fit);
    float rWf = rF * {i5};
    float rWa = {i6};
    float rW = {i7} * pow({i8}, fit);
    float rMf = {i9} * (1.0 + 0.35 * fit);
    float rMl = {i10} + {i11} * fit;
    int rSd = ({p14} + int({i16})) + 7 * it;
    float rTd = {i12};
    float rGr = {i13};
    float rBr = {i14};
    float rBf = rF * 1.8;
    float rLp = {i15};
    vec3 x0 = {i0};
                {
                    float e = 0.003;
                    int s = rSd + 3020;
                    vec3 wv = vec3(fbmS(x0, rWf, 3, 0.5, rSd + 3000), fbmS(x0, rWf, 3, 0.5, rSd + 3001), fbmS(x0, rWf, 3, 0.5, rSd + 3002)) * rWa;
                    vec3 q = x0 + wv / rF;
                    float c = fbmS(q, rF, 2, 0.4, s);
                    vec3 g = vec3(fbmS(q + vec3(e, 0.0, 0.0), rF, 2, 0.4, s) - c, fbmS(q + vec3(0.0, e, 0.0), rF, 2, 0.4, s) - c, fbmS(q + vec3(0.0, 0.0, e), rF, 2, 0.4, s) - c) / e;
                    float dpx = abs(c) / (length(g) + 0.000001) * 256.0;
                    float mask = clamp((fbmS(x0, rMf, 3, 0.5, rSd + 3077) - rMl) * 5.0, 0.0, 1.0);
                    float line = (1.0 - smoothstep(rW * 0.45, rW, dpx)) * mask;
                    float lx = (dpx - rW * 1.7) / (rW * 0.9 + 0.5);
                    float lip = exp(-lx * lx) * mask;
                    if (rBr > 0.0) {
                        int s2 = rSd + 3120;
                        vec3 q2 = x0 + wv * 0.8 / rBf;
                        float c2 = fbmS(q2, rBf, 2, 0.4, s2);
                        vec3 g2 = vec3(fbmS(q2 + vec3(e, 0.0, 0.0), rBf, 2, 0.4, s2) - c2, fbmS(q2 + vec3(0.0, e, 0.0), rBf, 2, 0.4, s2) - c2, fbmS(q2 + vec3(0.0, 0.0, e), rBf, 2, 0.4, s2) - c2) / e;
                        float d2 = abs(c2) / (length(g2) + 0.000001) * 256.0;
                        float mask2 = clamp((fbmS(x0, rMf * 1.7, 3, 0.5, rSd + 3155) - (rMl + 0.1)) * 5.0, 0.0, 1.0);
                        float twig = (1.0 - smoothstep(rW * 0.3, rW * 0.65, d2)) * mask2 * rBr;
                        line = max(line, twig);
                    }
                    tcur = tcur - rTd * line;
                    hcur = hcur - rGr * line + rLp * lip * (1.0 - line);
                    ll = max(ll, line);
                }

}
{o0} = tcur;
{o1} = hcur;
{o2} = ll;
