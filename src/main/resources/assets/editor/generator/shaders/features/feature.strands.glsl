vec3 p = {i0};
int sd = {p8} + int(floor({i1} + 0.5));
vec3 q = p * {i4};
vec3 w = {i3} * vec3(fbmQ(q, 3, sd, 0.5), fbmQ(q + vec3(7.1), 3, sd + 1, 0.5), fbmQ(q + vec3(14.2), 3, sd + 2, 0.5));
float fr = {i6} * 0.1 * fbmQ(p * {i7}, 2, sd + 4, 0.5);
float best = 1.0e9;
float freq = {i2};
for (int k = 0; k < 2; k++) {
    vec3 pw = (p + w) * freq;
    float e = 0.0015 * freq;
    float f0 = fbmQ(pw, {p7}, sd + 3 + k * 11, 0.5);
    float gx = fbmQ(pw + vec3(e, 0.0, 0.0), {p7}, sd + 3 + k * 11, 0.5) - f0;
    float gy = fbmQ(pw + vec3(0.0, e, 0.0), {p7}, sd + 3 + k * 11, 0.5) - f0;
    float gz = fbmQ(pw + vec3(0.0, 0.0, e), {p7}, sd + 3 + k * 11, 0.5) - f0;
    float g = max(length(vec3(gx, gy, gz)) / (0.0015), 0.0001);
    float d = abs(f0 + fr) / g;
    best = min(best, d * (k == 0 ? 1.0 : 1.2));
    freq *= {i8};
}
{o0} = 1.0 - smoothstep({i5} * 0.45, {i5} * 0.8, best);
{o1} = 1.0 - smoothstep({i5} * 0.9, {i5} * 1.7, best);
{o2} = 1.0 - smoothstep(0.0, {i5} * 6.0, best);
