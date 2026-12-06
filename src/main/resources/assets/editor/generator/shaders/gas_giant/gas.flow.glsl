vec3 d = {i0};
vec3 a = abs(d);
vec3 rx = vec3(1.0, 0.0, 0.0);
vec3 dn = vec3(0.0, -1.0, 0.0);
if (a.y >= max(a.x, a.z)) {
    dn = vec3(0.0, 0.0, d.y > 0.0 ? 1.0 : -1.0);
    rx = vec3(d.y > 0.0 ? -1.0 : 1.0, 0.0, 0.0);
} else if (a.x >= a.z) {
    rx = vec3(0.0, 0.0, d.x < 0.0 ? 1.0 : -1.0);
} else {
    rx = vec3(d.z > 0.0 ? 1.0 : -1.0, 0.0, 0.0);
}
vec2 h = vec2(d.z, -d.x);
vec3 tg = vec3(h.x, 0.0, h.y) / max(length(h), 0.0001);
if (a.y >= max(a.x, a.z)) {
    vec2 qc = d.xz / max(a.y, 0.0001);
    float mv[4];
    for (int k = 0; k < 4; k++) {
        vec2 e = vec2(k == 0 ? 1.0 : (k == 1 ? -1.0 : 0.0), k == 2 ? 1.0 : (k == 3 ? -1.0 : 0.0)) * 0.004;
        vec2 pq = abs(qc + e);
        float ca = max(max(pq.x, pq.y), 0.00001);
        float cb = min(pq.x, pq.y);
        float nn = mix(2.6, 9.0, smoothstep(0.1, 0.95, ca));
        mv[k] = ca * pow(1.0 + pow(cb / ca, nn), 1.0 / nn);
    }
    vec2 gm = vec2(mv[0] - mv[1], mv[2] - mv[3]);
    vec2 tr2 = normalize(vec2(gm.y, -gm.x) + vec2(0.00001));
    vec2 tcirc = normalize(vec2(qc.y, -qc.x) + vec2(0.00001));
    float ew = 0.0;
    vec2 tc = normalize(mix(tr2, tcirc, ew) + vec2(0.00001));
    tg = vec3(tc.x, 0.0, tc.y);
}
float spd = {i1};
float vx = dot(tg, rx);
float vy = dot(tg, dn);
if (uMode == 1) {
    vx = -1.0;
    vy = 0.0;
}
{o0} = vec3(2.0 * spd * vx, 2.0 * spd * vy, -1.0);
