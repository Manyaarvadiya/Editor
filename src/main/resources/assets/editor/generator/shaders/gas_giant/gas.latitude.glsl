vec3 d = {i0};
vec3 q = d / max(max(abs(d.x), abs(d.y)), max(abs(d.z), 0.000001));
float m = max(abs(q.x), abs(q.z));
float cap = step(0.9999, abs(q.y));
float u = 0.5 + 0.25 * q.y;
float polar = 0.75 + 0.25 * (1.0 - m);
{o0} = mix(u, q.y > 0.0 ? polar : 1.0 - polar, cap);
{o1} = atan(q.z, q.x) / 6.2831853 + 0.5;
{o2} = smoothstep(0.03, 0.35, m);
if (uMode == 1) {
    float dl = max(length(d), 0.000001);
    {o0} = asin(clamp(d.y / dl, -1.0, 1.0)) / 3.1415927 + 0.5;
    {o2} = smoothstep(0.03, 0.35, length(d.xz) / dl);
}
