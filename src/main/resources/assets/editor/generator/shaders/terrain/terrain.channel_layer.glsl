{
    float e = 0.003;
    int s = ({p6} + int({i14})) + 3020;
    vec3 wv = vec3(fbmS({i0}, {i4}, 3, 0.5, ({p6} + int({i14})) + 3000), fbmS({i0}, {i4}, 3, 0.5, ({p6} + int({i14})) + 3001), fbmS({i0}, {i4}, 3, 0.5, ({p6} + int({i14})) + 3002)) * {i5};
    vec3 q = {i0} + wv / {i3};
    float c = fbmS(q, {i3}, 2, 0.4, s);
    vec3 g = vec3(fbmS(q + vec3(e, 0.0, 0.0), {i3}, 2, 0.4, s) - c, fbmS(q + vec3(0.0, e, 0.0), {i3}, 2, 0.4, s) - c, fbmS(q + vec3(0.0, 0.0, e), {i3}, 2, 0.4, s) - c) / e;
    float dpx = abs(c) / (length(g) + 0.000001) * 256.0;
    float mask = clamp((fbmS({i0}, {i7}, 3, 0.5, ({p6} + int({i14})) + 3077) - {i8}) * 5.0, 0.0, 1.0);
    float line = (1.0 - smoothstep({i6} * 0.45, {i6}, dpx)) * mask;
    float lx = (dpx - {i6} * 1.7) / ({i6} * 0.9 + 0.5);
    float lip = exp(-lx * lx) * mask;
    if ({i11} > 0.0) {
        int s2 = ({p6} + int({i14})) + 3120;
        vec3 q2 = {i0} + wv * 0.8 / {i12};
        float c2 = fbmS(q2, {i12}, 2, 0.4, s2);
        vec3 g2 = vec3(fbmS(q2 + vec3(e, 0.0, 0.0), {i12}, 2, 0.4, s2) - c2, fbmS(q2 + vec3(0.0, e, 0.0), {i12}, 2, 0.4, s2) - c2, fbmS(q2 + vec3(0.0, 0.0, e), {i12}, 2, 0.4, s2) - c2) / e;
        float d2 = abs(c2) / (length(g2) + 0.000001) * 256.0;
        float mask2 = clamp((fbmS({i0}, {i7} * 1.7, 3, 0.5, ({p6} + int({i14})) + 3155) - ({i8} + 0.1)) * 5.0, 0.0, 1.0);
        float twig = (1.0 - smoothstep({i6} * 0.3, {i6} * 0.65, d2)) * mask2 * {i11};
        line = max(line, twig);
    }
    {o0} = {i1} - {i9} * line;
    {o1} = {i2} - {i10} * line + {i13} * lip * (1.0 - line);
    {o2} = line;
}
