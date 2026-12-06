vec3 q = {i0} * {p1};
float w = ({p0} + {i1} * 100.0) * {p1};
if ({p5} != 0.0) {
    q += {p5} * vec3(blPerlin4(q + vec3(17.1), w), blPerlin4(q + vec3(31.7), w), blPerlin4(q + vec3(53.3), w));
}
float rawv = blFbm4(q, w, {p2}, {p3}, {p4});
float rp[5] = float[5]({p10}, {p11}, {p12}, 1.0, 1.0);
float rv[5] = float[5]({p13}, {p14}, {p15}, 1.0, 1.0);
float r = blRamp(rawv, {p8}, {p9}, rp, rv);
{o0} = blLayer({i2}, r, {i3}, {p6});
{o1} = r;
{o2} = rawv;
