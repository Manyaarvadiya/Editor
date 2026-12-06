float sum = 0.0;
float amp = 1.0;
float total = 0.0;
float freq = {i0};
for (int o = 0; o < 12; o++) {
    if (o >= {p1}) break;
    vec3 q = {i1} * freq;
    float n = {p5} == 1 ? valueNoiseQ(q, {p3} + o * 131) : valueNoise(q, {p3} + o * 131);
    if ({p0} == 1) n = 1.0 - abs(2.0 * n - 1.0);
    else if ({p0} == 2) n = abs(2.0 * n - 1.0);
    sum += n * amp;
    total += amp;
    amp *= {p2};
    freq *= {p4};
}
float val = sum / max(total, 0.000001);
{o0} = {p0} == 3 ? val * 2.0 - 1.0 : val;
