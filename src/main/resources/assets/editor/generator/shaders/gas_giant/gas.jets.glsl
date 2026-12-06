float sd = float({i1});
float l = clamp({i0}, 0.0, 1.0);
const float fr[7] = float[7](1.0, 2.0, 3.0, 5.0, 8.0, 13.0, 21.0);
const float wt[7] = float[7](0.5, 0.6, 0.9, 1.0, 0.45, 0.2, 0.08);
float s = 0.225 * (blFbm(vec3(l * {p0} * 0.35 + sd, 3.3, 1.1), 3.0, 0.5, 2.0) - 0.5) / 0.087;
for (int k = 0; k < 7; k++) {
    float ph = 6.2831853 * hashCell(ivec3(k, 7, 0), int(sd) * 13 + 5);
    s += wt[k] * sin(6.2831853 * (fr[k] * {p0} / 9.0 * l) + ph);
}
float v = smoothstep(-2.3, 2.3, s / 1.17 * {p1});
{o0} = v;
{o1} = (v - 0.5) * {p2};
{o2} = smoothstep(0.6, 0.85, v);
