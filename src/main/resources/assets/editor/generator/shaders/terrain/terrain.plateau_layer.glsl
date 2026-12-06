{
    vec3 w = warpPos({i0}, {i5}, {i6}, ({p7} + int({i15})) + 5000);
    float m = fbmS(w, {i4}, 4, 0.5, ({p7} + int({i15})) + 5020);
    m += {i10} * fbmS(w, {i9}, 3, 0.55, ({p7} + int({i15})) + 5040);
    float keep = 1.0 - clamp({i3} * 1.5, 0.0, 1.0);
    float t = 0.0;
    float rim = 0.0;
    for (int k = 0; k < 6; k++) {
        if (k >= {p11}) break;
        float th = {i7} + float(k) * {i14};
        t += smoothstep(th - {i8}, th + {i8}, m);
        float ex = (m - th) / ({i8} * 1.3 + 0.0001);
        rim += exp(-ex * ex);
    }
    {o0} = {i1} + {i11} * t * keep;
    {o1} = {i2} + {i12} * t * keep + {i13} * rim * keep;
    {o2} = t * keep;
}
