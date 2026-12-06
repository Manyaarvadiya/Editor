float rad = length({i0});
{o0} = rad;
{o1} = atan({i0}.z, {i0}.x);
{o2} = acos(clamp({i0}.y / max(rad, 0.000001), -1.0, 1.0));
