float dp = clamp({i0} + ({i1} - 0.5) * {p0}, 0.0, 1.0);
int zn = int(floor({i5} + 0.5));
bool frozen = zn == 0;
bool hot = zn == 4;
int tone = {p9};
if (dp >= {p1}) tone = {p10};
if (dp >= {p2}) tone = {p11};
if (dp >= {p3}) tone = {p12};
if (dp >= {p4}) tone = {p13};
if (dp >= {p5}) tone = {p14};
if (dp < {p1}) {
    if (frozen) tone = {p17};
    if (hot) tone = {p18};
}
if (dp >= {p6}) tone = frozen ? {p20} : (hot ? {p16} : {p15});
if ({i2} > 0.5) tone = frozen ? {p20} : {p19};
if ({i3} > 0.5) {
    float ld = {i4};
    if (frozen) tone = ld < {p7} ? {p21} : {p20};
    else if (hot) tone = ld < {p7} ? {p16} : (ld < {p8} ? {p23} : {p24});
    else tone = ld < {p7} ? {p22} : (ld < {p8} ? {p23} : {p24});
}
{o0} = float(tone);
