float cl[4] = float[4]({p0}, {p1}, {p2}, {p3});
int sd0 = int({i2});
float o = 0.0;
for (int ci = 0; ci < 4; ci++) {
    if (cl[ci] < 0.0) continue;
    int s = sd0 * 13 + ci * 101;
    float cols = max(floor({p5} * (0.75 + 0.5 * hashCell(ivec3(ci, 12, 0), s + 9)) + 0.5), 3.0);
    float amp = {p8} * ((ci + 1 == {p4}) ? -0.95 : 1.0);
    float hw = {p7};
    float hh = {p7} * 0.07;
    int n = int(cols);
    float g = {i1} * cols;
    int c0 = int(floor(g));
    for (int dc = -1; dc <= 1; dc++) {
        int c = c0 + dc;
        int cw = ((c % n) + n) % n;
        if (hashCell(ivec3(cw, 0, 0), s + 1) >= {p6}) continue;
        float cx = float(c) + 0.5 + (hashCell(ivec3(cw, 0, 0), s + 2) - 0.5) * 0.9;
        float cy = cl[ci] + (hashCell(ivec3(cw, 0, 0), s + 3) - 0.5) * 0.008;
        float sw = hw * (0.6 + 0.8 * hashCell(ivec3(cw, 0, 0), s + 4));
        float sh = hh * (0.7 + 0.6 * hashCell(ivec3(cw, 0, 0), s + 5));
        float dx = (g - cx) / sw;
        float dy = ({i0} - cy) / sh;
        float r2 = dx * dx + dy * dy;
        if (r2 >= 4.0) continue;
        o += amp * (1.0 - 2.5 * r2) * exp(-1.1 * r2) * (1.0 - smoothstep(2.4, 4.0, r2));
    }
}
{o0} = o;
