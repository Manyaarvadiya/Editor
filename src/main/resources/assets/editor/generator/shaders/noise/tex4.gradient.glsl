float s1p[5] = float[5]({p1}, {p2}, 1.0, 1.0, 1.0);
float s1v[5] = float[5]({p3}, {p4}, 1.0, 1.0, 1.0);
float s1 = blRamp({i0}, {p0}, 2, s1p, s1v);
float s2p[5] = float[5]({p7}, {p8}, {p9}, {p10}, {p11});
float s2v[5] = float[5]({p12}, {p13}, {p14}, {p15}, {p16});
float s2 = blRamp(s1, {p5}, {p6}, s2p, s2v);
float cpos[3] = float[3]({p19}, {p20}, {p21});
vec3 col[3] = vec3[3]({p22}.rgb, {p23}.rgb, {p24}.rgb);
int n = clamp({p18}, 2, 3);
float x = clamp(s2, 0.0, 1.0);
vec3 r = col[0];
if (x >= cpos[n - 1]) {
    r = col[n - 1];
} else if (x > cpos[0]) {
    int k = 0;
    if (n > 2 && x >= cpos[1]) k = 1;
    float t = clamp((x - cpos[k]) / max(cpos[k + 1] - cpos[k], 0.000001), 0.0, 1.0);
    r = {p17} == 1 ? col[k] : mix(col[k], col[k + 1], t);
}
{o0} = r;
