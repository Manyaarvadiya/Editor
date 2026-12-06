float span = {i2} - {i1};
float t = abs(span) < 0.0000001 ? 0.0 : ({i0} - {i1}) / span;
float r = {i3} + t * ({i4} - {i3});
if ({p4} == 1) r = clamp(r, min({i3}, {i4}), max({i3}, {i4}));
{o0} = r;
