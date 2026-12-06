vec3 p = {i0} * {i1};
float u0 = 1.0 - abs(valueNoiseQ(p, {p5}) * 2.0 - 1.0);
float sig = u0 * u0;
float val = sig;
float amp = 1.0;
float tot = 1.0;
for (int i = 1; i < 8; i++) {
    if (i >= {p1}) break;
    p = p * {i4} + vec3(11.7);
    float w = clamp(sig * {i2}, 0.0, 1.0);
    float u = 1.0 - abs(valueNoiseQ(p, {p5} + i) * 2.0 - 1.0);
    sig = u * u * w;
    amp *= {i3};
    val += sig * amp;
    tot += amp;
}
{o0} = val / tot;
