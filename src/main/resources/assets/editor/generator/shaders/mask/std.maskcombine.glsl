float mc = {i0} * {i1};
if ({p0} == 1) mc = clamp({i0} + {i1}, 0.0, 1.0);
else if ({p0} == 2) mc = max({i0}, {i1});
else if ({p0} == 3) mc = min({i0}, {i1});
else if ({p0} == 4) mc = clamp({i0} - {i1}, 0.0, 1.0);
{o0} = {p1} == 1 ? 1.0 - mc : mc;
