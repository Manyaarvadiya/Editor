vec3 q = {i0} * {p2};
float w = ({i1} * float({p0}) + {p1}) * {p2};
if ({p6} != 0.0) {
    q += {p6} * vec3(blPerlin4(q + vec3(17.1), w), blPerlin4(q + vec3(31.7), w), blPerlin4(q + vec3(53.3), w));
}
float v = blFbm4(q, w, {p3}, {p4}, {p5});
float vw = v + ({i2} - 0.5) * {p10};
float soft = max({p8}, 0.0);
{o0} = v;
{o1} = soft > 0.0 ? smoothstep({p7} - soft, {p7} + soft, vw) : (vw >= {p7} ? 1.0 : 0.0);
{o2} = clamp((vw - {p7}) / max({p9}, 0.0001), 0.0, 1.0);
