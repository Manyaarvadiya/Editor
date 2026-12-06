vec3 base = warpPos({i0}, {i4}, {i5} * 0.25 / {i3}, ({p6} + int({i11})) + 3000);
vec3 x = base * {i3};
ivec3 cb = ivec3(floor(x));
float d1 = 8.0;
float d2 = 8.0;
ivec3 c1 = cb;
ivec3 c2 = cb;
for (int k = -1; k <= 1; k++) {
    for (int j = -1; j <= 1; j++) {
        for (int h = -1; h <= 1; h++) {
            ivec3 c = cb + ivec3(h, j, k);
            float d = length(x - (vec3(c) + cellPoint(c, ({p6} + int({i11})) + 3020)));
            if (d < d1) {
                d2 = d1;
                c2 = c1;
                d1 = d;
                c1 = c;
            } else if (d < d2) {
                d2 = d;
                c2 = c;
            }
        }
    }
}
float dpx = (d2 - d1) * 128.0 / {i3};
float keep = step(0.4, fract((hashCell(c1, ({p6} + int({i11})) + 3040) + hashCell(c2, ({p6} + int({i11})) + 3040)) * 3.7));
float taper = 0.35 + 0.65 * valueNoise({i0} * {i3} * 0.7, ({p6} + int({i11})) + 3030);
float w = {i6} * taper;
float line = (1.0 - smoothstep(w * 0.4, w, dpx)) * keep;
float mask = clamp((fbmS({i0}, {i7}, 3, 0.5, ({p6} + int({i11})) + 3077) - {i8}) * 5.0, 0.0, 1.0);
line *= mask;
{o0} = {i1} - {i9} * line;
{o1} = {i2} - {i10} * line;
{o2} = line;
