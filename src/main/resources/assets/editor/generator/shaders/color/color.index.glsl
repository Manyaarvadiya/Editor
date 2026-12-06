vec3 tones[{p0.n}] = {p0.c};
int bi = clamp(int(floor({i0} + 0.5)), 0, {p0.n} - 1);
{o0} = vec4(tones[bi], 1.0);
