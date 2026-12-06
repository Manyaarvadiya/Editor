vec3 q = {i0} * {i1};
float t0;
float t1;
float t2;
float c0 = bubbleSum(q, {i2}, {i3}, {i4}, {i5}, {p10}, t0);
float c1 = bubbleSum(q * {i6}, {i2}, {i3}, {i4}, {i5}, {p10} + 7, t1);
float c2 = bubbleSum(q * {i6} * {i6}, {i2}, {i3}, {i4}, {i5}, {p10} + 14, t2);
{o0} = clamp(({i7} * c0 + {i8} * c1 + {i9} * c2) / max({i10}, 0.000001), 0.0, 1.0);
{o1} = 1.0 - clamp(c2, 0.0, 1.0);
