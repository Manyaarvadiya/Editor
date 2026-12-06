vec3 q = {i0} * {p0};
ivec3 base = ivec3(floor(q));
float d1 = 8.0;
float d2 = 8.0;
vec3 id = vec3(0.0);
for (int a = -1; a <= 1; a++) {
    for (int b = -1; b <= 1; b++) {
        for (int c = -1; c <= 1; c++) {
            ivec3 at = base + ivec3(a, b, c);
            vec3 pt = vec3(at) + 0.5 + {p1} * (cellPoint(at, {p2}) - 0.5);
            float d = distance(q, pt);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                id = vec3(at);
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
}
float pid = hashCell(ivec3(id), {p2} + 7);
float land = step(pid, {p3});
float var = hashCell(ivec3(id), {p2} + 19);
{o0} = land > 0.5 ? 0.55 + 0.2 * var : 0.15 + 0.15 * var;
{o1} = 1.0 - smoothstep(0.0, {p4}, d2 - d1);
{o2} = pid;
