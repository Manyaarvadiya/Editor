vec3 q = {i0} * {p1};
float w = ({p0} + {i1} * 100.0) * {p1};
if ({p5} != 0.0) {
    q += {p5} * vec3(blPerlin4(q + vec3(17.1), w), blPerlin4(q + vec3(31.7), w), blPerlin4(q + vec3(53.3), w));
}
float rawv = blFbm4(q, w, {p2}, {p3}, {p4});
float f = clamp({p6}, 0.0, 1.0);
vec3 a = {i2};
vec3 b = vec3(rawv);
vec3 r = mix(a, b, f);
if ({p7} == 9) {
    float fm = 1.0 - f;
    vec3 lo = a * (fm + 2.0 * f * b);
    vec3 hi = vec3(1.0) - (fm + 2.0 * f * (vec3(1.0) - b)) * (vec3(1.0) - a);
    r = vec3(a.x < 0.5 ? lo.x : hi.x, a.y < 0.5 ? lo.y : hi.y, a.z < 0.5 ? lo.z : hi.z);
}
{o0} = r;
