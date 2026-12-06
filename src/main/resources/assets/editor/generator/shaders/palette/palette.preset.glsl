float v = clamp({i0}, 0.0, 1.0);
vec3 tones[{p1.n}] = {p1.c};
float st[{p1.n}] = {p1.s};
vec3 c = tones[0];
for (int k = 0; k < {p1.n} - 1; k++) {
    if (v >= st[k]) c = mix(tones[k], tones[k + 1], clamp((v - st[k]) / max(st[k + 1] - st[k], 0.00001), 0.0, 1.0));
}
if (v >= st[{p1.n} - 1]) c = tones[{p1.n} - 1];
{o0} = vec4(c, 1.0);
