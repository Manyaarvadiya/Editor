vec3 wq = warpPos({i0}, {i7}, {i8}, ({p9} + int({i17})) + 60);
vec3 wp = warpPos({i0}, {i11} * 1.7, {i13}, ({p9} + int({i17})) + 80);
float blotch = fbmS(wp, {i11}, 3, 0.5, ({p9} + int({i17})) + 71) * {i12};
float broad = fbmS({i0}, 3.2, 4, 0.5, ({p9} + int({i17})) + 31) * {i4};
float detail = fbmS(wq, {i5}, 3, 0.55, ({p9} + int({i17})) + 47) * {i6};
float mott = fbmS(wq, {i9}, 2, 0.5, ({p9} + int({i17})) + 61) * {i10};
float speck = fbmS(wq, {i15}, 3, 0.55, ({p9} + int({i17})) + 97) * {i16} * (1.0 - clamp({i1} * 1.5, 0.0, 1.0));
{o0} = {i2} + broad + detail + blotch * (1.0 - {i14} * {i1}) - {i3} * {i1} + mott * clamp(1.6 * {i1}, 0.0, 1.0) + speck;
