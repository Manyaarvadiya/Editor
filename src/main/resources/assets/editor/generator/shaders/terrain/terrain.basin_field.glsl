vec3 w = warpPos({i0}, {i3}, {i4}, ({p9} + int({i9})) + 11);
float m = fbmS(w, {i1}, {p1}, {i2}, ({p9} + int({i9})));
vec3 wq = warpPos({i0}, 9.0, 0.07, ({p9} + int({i9})) + 60);
m += {i8} * fbmS(wq, {i7}, 3, 0.55, ({p9} + int({i9})) + 90);
float t = clamp((m - {i5}) / max({i6}, 0.000001), 0.0, 1.0);
{o0} = t * t * (3.0 - 2.0 * t);
{o1} = m;
