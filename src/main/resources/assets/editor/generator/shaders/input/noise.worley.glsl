vec3 x = {i1} * {i0};
ivec3 base = ivec3(floor(x));
float d1 = 8.0;
float d2 = 8.0;
float cell = 0.0;
vec3 id = vec3(0.0);
vec3 away = vec3(0.0);
for (int a = -1; a <= 1; a++) {
    for (int b = -1; b <= 1; b++) {
        for (int c = -1; c <= 1; c++) {
            ivec3 at = base + ivec3(a, b, c);
            if (hashCell(at, {p0} + 13) >= {p2}) continue;
            vec3 pt = vec3(at) + 0.5 + {p1} * (cellPoint(at, {p0}) - 0.5);
            float d = distance(x, pt);
            if (d < d1) {
                d2 = d1;
                d1 = d;
                cell = hashCell(at, {p0} + 7);
                id = vec3(at);
                away = x - pt;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
}
{o0} = d1;
{o1} = d2;
{o2} = cell;
{o3} = id;
{o4} = away;
