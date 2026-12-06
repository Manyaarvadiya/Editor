{
    float e = 0.003;
    int s = ({p7} + int({i13})) + 4020;
    vec3 wv = vec3(fbmS({i0}, {i4}, 3, 0.5, ({p7} + int({i13})) + 4000), fbmS({i0}, {i4}, 3, 0.5, ({p7} + int({i13})) + 4001), fbmS({i0}, {i4}, 3, 0.5, ({p7} + int({i13})) + 4002)) * {i5};
    vec3 q = {i0} + wv / {i3};
    float c = fbmS(q, {i3}, 2, 0.4, s);
    vec3 g = vec3(fbmS(q + vec3(e, 0.0, 0.0), {i3}, 2, 0.4, s) - c, fbmS(q + vec3(0.0, e, 0.0), {i3}, 2, 0.4, s) - c, fbmS(q + vec3(0.0, 0.0, e), {i3}, 2, 0.4, s) - c) / e;
    float dpx = abs(c) / (length(g) + 0.000001) * 256.0;
    float mask = clamp((fbmS({i0}, {i8}, 3, 0.5, ({p7} + int({i13})) + 4077) - {i9}) * 4.0, 0.0, 1.0);
    float w = {i6} * mix(0.25, 1.0, mask);
    float soft = {i7};
    float floorV = (1.0 - smoothstep(w - soft, w + soft, dpx)) * smoothstep(0.02, 0.25, mask);
    float rx = (dpx - w - soft) / (soft + 1.5);
    float rim = exp(-rx * rx) * smoothstep(0.02, 0.25, mask) * (1.0 - floorV);
    {o0} = {i1} - {i10} * floorV;
    {o1} = {i2} - {i11} * floorV + {i12} * rim;
    {o2} = floorV;
}
