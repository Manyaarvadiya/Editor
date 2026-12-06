{
    vec3 sp = {i0} * {i2};
    ivec3 c0 = ivec3(floor(sp));
    float sv = 0.0;
    float st = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                ivec3 c = c0 + ivec3(x, y, z);
                ivec3 cc = ivec3(floor(vec3(c) / max({i5}, 1.0)));
                float gate = hashCell(cc, (int({p5}) + int({i7})) + 7) < {i6} ? 1.0 : 0.0;
                if (hashCell(c, (int({p5}) + int({i7}))) < {i4} * gate) {
                    vec3 ctr = vec3(c) + 0.15 + 0.7 * cellPoint(c, (int({p5}) + int({i7})) + 3);
                    float sd = 1.0 - smoothstep({i3} * 0.5, {i3}, length(sp - ctr));
                    if (sd > sv) {
                        sv = sd;
                        st = hashCell(c, (int({p5}) + int({i7})) + 11);
                    }
                }
            }
        }
    }
    {o0} = sv * clamp({i1}, 0.0, 1.0);
    {o1} = st;
}
