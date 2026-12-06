float pos[5] = float[5]({p2}, {p3}, {p4}, {p5}, {p6});
float val[5] = float[5]({p7}, {p8}, {p9}, {p10}, {p11});
int n = clamp({p1}, 1, 5);
float x = clamp({i0}, 0.0, 1.0);
float r = val[0];
if (x < pos[0]) {
    r = val[0];
} else if (x >= pos[n - 1]) {
    r = val[n - 1];
} else {
    int idx = 0;
    for (int k = 1; k < 5; k++) {
        if (k < n && x >= pos[k]) idx = k;
    }
    if ({p0} == 4) {
        r = val[idx];
    } else {
        float t = clamp((x - pos[idx]) / max(pos[idx + 1] - pos[idx], 0.000001), 0.0, 1.0);
        if ({p0} == 1) t = t * t * (3.0 - 2.0 * t);
        if ({p0} == 0 || {p0} == 1) {
            r = mix(val[idx], val[idx + 1], t);
        } else {
            float a = val[max(idx - 1, 0)];
            float b = val[idx];
            float c = val[idx + 1];
            float d = val[min(idx + 2, n - 1)];
            float t2 = t * t;
            float t3 = t2 * t;
            r = ((1.0 - t) * (1.0 - t) * (1.0 - t) / 6.0) * a + ((3.0 * t3 - 6.0 * t2 + 4.0) / 6.0) * b + ((-3.0 * t3 + 3.0 * t2 + 3.0 * t + 1.0) / 6.0) * c + (t3 / 6.0) * d;
        }
    }
}
{o0} = r;
