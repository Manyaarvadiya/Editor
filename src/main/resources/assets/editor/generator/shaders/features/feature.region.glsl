float f = {i0};
float sp = {i3};
{o0} = smoothUnit((f + {i1} * sp * {i4} - {i2}) / ({i5} * sp));
{o1} = smoothUnit((f - {i2}) / ({i6} * sp));
{o2} = clamp((f - {i2}) / ({i7} * sp), 0.0, 1.0);
{o3} = clamp((f - {i2}) / ({i8} * sp) - {i9}, 0.0, 1.0) * {i10};
float k = (f - ({i2} - {i11} * sp)) / ({i12} * sp);
{o4} = exp(-k * k);
