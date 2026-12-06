vec3 tones[{p0.n}] = {p0.c};
float cuts[{p0.n}] = {p0.s};
float v = clamp({i0}, 0.0, 1.0);
vec3 c = tones[{p0.n} - 1];
for (int k = {p0.n} - 2; k >= 0; k--) {
    if (v < cuts[k]) c = tones[k];
}
{o0} = vec4(c, 1.0);
