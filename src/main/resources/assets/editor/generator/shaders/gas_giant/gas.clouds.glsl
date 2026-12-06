const float cl[6] = float[6](0.7227, 0.5762, 0.4727, 0.4131, 0.343, 0.3184);
const float ch[6] = float[6](0.0022, 0.0055, 0.0025, 0.005, 0.0035, 0.009);
const float cp[6] = float[6](0.12, 0.2, 0.1, 0.22, 0.14, 0.5);
const float cw[6] = float[6](0.011, 0.016, 0.012, 0.016, 0.014, 0.024);
float th = ({i1} - 0.5) * 6.2831853;
float sd = float({i3});
vec3 off = vec3(sd * 7.13, sd * 3.71, sd * 5.29);
int sd0 = int(sd) * 29 + 7;
float core = 0.0;
float halo = 0.0;
float g = {i1} * 40.0;
int c0 = int(floor(g));
for (int ci = 0; ci < 6; ci++) {
    if (abs({i0} - cl[ci]) > 0.04) continue;
    int s = sd0 + ci * 211;
    for (int dc = -2; dc <= 2; dc++) {
        int c = c0 + dc;
        int cwr = ((c % 40) + 40) % 40;
        if (hashCell(ivec3(cwr, 0, 0), s + 1) >= min(cp[ci] * {p0}, 1.0)) continue;
        float cx = float(c) + 0.5 + (hashCell(ivec3(cwr, 0, 0), s + 2) - 0.5) * 0.8;
        float cy = cl[ci] + (hashCell(ivec3(cwr, 0, 0), s + 3) - 0.5) * ch[ci] * 1.6;
        float sw = cw[ci] * 40.0 * {p1} * (0.55 + 0.9 * hashCell(ivec3(cwr, 0, 0), s + 4));
        float sh = ch[ci] * {p1} * (0.7 + 0.6 * hashCell(ivec3(cwr, 0, 0), s + 5));
        float dx = (g - cx) / sw;
        float dy = ({i0} - cy) / sh;
        float rg = (blFbm(vec3(cos(th) * 60.0 * {i2}, sin(th) * 60.0 * {i2}, {i0} * 900.0) + off, 2.0, 0.5, 2.0) - 0.5) / 0.087;
        float r2 = dx * dx + dy * dy + 0.3 * rg;
        if (r2 < 1.0) core = 1.0;
        if (r2 < 1.7) halo = 1.0;
    }
}
{o0} = core > 0.5 ? 1.0 : (halo > 0.5 ? 0.997 : 0.0);
float st = (blFbm(vec3(cos(th) * {p3} * {i2}, sin(th) * {p3} * {i2}, {i0} * {p4} + 9.0) + off, 2.0, 0.5, 2.0) - 0.5) / 0.087;
{o1} = {p2} * clamp(st, -1.5, 1.5);
