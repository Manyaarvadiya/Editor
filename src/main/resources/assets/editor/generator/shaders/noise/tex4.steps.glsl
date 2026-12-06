vec3 tones[{p0.n}] = {p0.c};
float cuts[{p0.n}] = {p0.s};
float v = clamp({i0}, 0.0, 1.0);
if ({p2} > 0.0) {
    float nd = 1.0;
    for (int k = 0; k < {p0.n} - 1; k++) nd = min(nd, abs(v - cuts[k]));
    float near = 1.0 - smoothstep(0.0, {p3}, nd);
    vec3 fq = {i1} * {p4};
    float fr = 0.65 * blFbm4(fq, 0.0, {p5}, 0.55, 2.0) + 0.35 * blFbm4(fq * 0.3 + vec3(7.3), 0.0, 3.0, 0.5, 2.0);
    v = clamp(v + near * (fr - 0.5) * 6.0 * {p2} - near * {i2} * {p2}, 0.0, 1.0);
}
int bi = {p0.n} - 1;
for (int k = {p0.n} - 2; k >= 0; k--) {
    if (v < cuts[k]) bi = k;
}
{o0} = vec4(tones[bi], 1.0);
{o1} = float(bi) * {p1};
