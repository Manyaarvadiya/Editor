float w = ({p0} + {i1} * 100.0) * {p1};
float rawv = blVoro4({i0} * {p1}, w, {p2});
float rap[5] = float[5]({p10}, {p11}, {p12}, {p13}, {p14});
float rav[5] = float[5]({p15}, {p16}, {p17}, {p18}, {p19});
float ra = blRamp(rawv, {p8}, {p9}, rap, rav);
float cmb = ra;
if ({p3} > 0.0) {
    float wb = ({p0} + {i1} * 100.0) * {p3};
    float rawb = blVoro4({i0} * {p3}, wb, {p2});
float rbp[5] = float[5]({p21}, {p22}, 1.0, 1.0, 1.0);
float rbv[5] = float[5]({p23}, {p24}, 1.0, 1.0, 1.0);
float rb = blRamp(rawb, {p20}, 2, rbp, rbv);
    cmb = blLayer(ra, rb, {p5}, {p4});
}
{o0} = blLayer({i2}, cmb, {i3}, {p6});
{o1} = cmb;
{o2} = rawv;
