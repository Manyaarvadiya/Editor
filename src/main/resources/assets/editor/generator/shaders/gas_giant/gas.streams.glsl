vec3 d = normalize({i0});
float sdn = float({i1});
float lat = asin(clamp(d.y, -1.0, 1.0));
float lon = atan(d.z, d.x);
float lt = lat * 2.0;
float ph1 = fract(sin(sdn * 12.9898 + 1.7) * 43758.5453) * 6.2831853;
float ph2 = fract(sin(sdn * 78.233 + 4.1) * 43758.5453) * 6.2831853;
float jn = float({p0});
float zon = sin(jn * lt + ph1) + {p2} * (0.55 * sin(jn * 1.7 * lt + ph2) + 0.3 * sin(jn * 2.9 * lt + ph1 * 0.7));
zon *= pow(max(cos(lat), 0.0), 0.5);
float ve = zon / (1.0 + {p2} * 0.85);
float vn = 0.0;
float pol = smoothstep(1.05, 1.5, abs(lat));
ve += pol * {p7} * (lat > 0.0 ? 1.0 : -1.0) * 0.8;
for (int k = 0; k < 32; k++) {
    if (k >= {p3}) break;
    float fk = float(k);
    vec2 c = vec2(fk * 3.17 + sdn * 1.31, fk * 5.71 + sdn * 2.77);
    float h1 = fract(sin(dot(c, vec2(12.9898, 78.233))) * 43758.5453);
    float h2 = fract(sin(dot(c + 9.1, vec2(12.9898, 78.233))) * 43758.5453);
    float h3 = fract(sin(dot(c + 27.4, vec2(12.9898, 78.233))) * 43758.5453);
    float h4 = fract(sin(dot(c + 61.9, vec2(12.9898, 78.233))) * 43758.5453);
    float la0 = (h1 * 2.0 - 1.0) * 1.15;
    float lo0 = (h2 * 2.0 - 1.0) * 3.1415927;
    float rad = {p4} * (0.55 + h3);
    float sg = h4 > 0.5 ? 1.0 : -1.0;
    float amp = 1.0;
    if (k == 0) {
        la0 = -0.38;
        rad = {p4} * 2.4;
        sg = 1.0;
        amp = {p6};
    }
    float dl = lon - lo0;
    dl = dl - 6.2831853 * floor((dl + 3.1415927) / 6.2831853);
    float rx = dl * cos(la0) / (rad * 1.5);
    float ry = (lat - la0) / rad;
    float r2 = rx * rx + ry * ry;
    float w = exp(-r2 * 1.6) * sg * amp * {p5};
    ve += -ry * w;
    vn += rx * w;
}
float sp = {p1};
float vx;
float vy;
if (uMode == 1) {
    vx = -ve * sp;
    vy = -vn * sp;
} else {
    vec3 a = abs(d);
    vec3 ev = normalize(vec3(d.z, 0.0, -d.x) + vec3(0.00001, 0.0, 0.0));
    vec3 nv = normalize(vec3(0.0, 1.0, 0.0) - d * d.y + vec3(0.0, 0.0001, 0.0));
    float cg = 1.0;
    if (a.y >= max(a.x, a.z)) {
        vec2 qq = d.xz / max(a.y, 0.000001);
        vec2 g = vec2(sign(qq.x) * pow(abs(qq.x), 5.0), sign(qq.y) * pow(abs(qq.y), 5.0));
        vec2 tq = normalize(vec2(g.y, -g.x) + vec2(0.00001));
        ev = vec3(tq.x, 0.0, tq.y);
        cg = smoothstep(0.02, 0.3, max(abs(qq.x), abs(qq.y))) * 0.85;
    }
    vec3 vel = (ev * ve + nv * vn) * sp * cg;
    vx = dot(vel, pdx);
    vy = dot(vel, pdy);
}
{o0} = vec3(2.0 * vx, 2.0 * vy, -1.0);
