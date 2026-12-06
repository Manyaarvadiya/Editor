vec3 lin = clamp({i0}, 0.0, 1.0);
vec3 s = vec3(lin.x <= 0.0031308 ? 12.92 * lin.x : 1.055 * pow(lin.x, 1.0 / 2.4) - 0.055,
        lin.y <= 0.0031308 ? 12.92 * lin.y : 1.055 * pow(lin.y, 1.0 / 2.4) - 0.055,
        lin.z <= 0.0031308 ? 12.92 * lin.z : 1.055 * pow(lin.z, 1.0 / 2.4) - 0.055);
vec3 tones[{p0.n}] = {p0.c};
float best = 1.0e9;
int bi = 0;
for (int k = 0; k < {p0.n}; k++) {
    vec3 d = s - tones[k];
    float dd = dot(d, d);
    if (dd < best) {
        best = dd;
        bi = k;
    }
}
{o0} = vec4(tones[bi], 1.0);
{o1} = float(bi) * {p1};
