float ph = {i0} * {p0} * 6.2831853 + {p1};
if ({p2} == 0) {o0} = 0.5 + 0.5 * sin(ph);
else if ({p2} == 1) {o0} = 0.5 + 0.5 * cos(ph);
else {o0} = abs(fract(ph / 6.2831853) * 2.0 - 1.0);