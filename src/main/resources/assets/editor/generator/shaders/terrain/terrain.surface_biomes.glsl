float t = {i0};
bool isMare = {i1} > {p0};
bool rim = !isMare && {i1} > {p1};
int fam = 0;
float lo = {p11};
float hi = {p12};
if (isMare) {
    fam = {i2} > {p2} ? 3 : 2;
    if ({i4} > {p4}) fam = 4;
    if ({i5} > {p5}) fam = 6;
    lo = {p9};
    hi = {p10};
} else {
    fam = ({i2} > {p3} || rim) ? 1 : 0;
    if ({i4} > {p4} + 0.03) fam = 4;
    if (t < {p13} && {i1} < 0.02) {
        fam = 7;
        lo = 0.5;
        hi = 4.5;
    }
}
if ({i6} > {p6} && fam != 7) {
    fam = 5;
    lo = isMare ? {p9} + 1.0 : {p11};
    hi = isMare ? {p10} + 1.2 : {p12} + 0.3;
}
float u = clamp((t - lo) / max(hi - lo, 0.0001), 0.0, 0.9999) * 8.0;
float stepF = floor(u);
if ({i3} < {p7}) stepF += 1.0;
if ({i3} > {p8}) stepF -= 1.0;
stepF = clamp(stepF, 0.0, 7.0);
float tone = float(fam) * 8.0 + stepF;
if ({i7} > 0.18) tone = 45.0;
if ({i7} > 0.5) tone = 47.0;
{o0} = tone;
{o1} = float(fam);
{o2} = stepF;
