vec3 tones[{p0.n}] = {p0.c};
uint h = hashInt(uint(int(floor({i0} * 1024.0))) + uint({p1}) * 2654435761u);
int bi = int(h % uint({p0.n}));
{o0} = vec4(tones[bi], 1.0);
{o1} = float(bi);
