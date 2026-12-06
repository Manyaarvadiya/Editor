float ang = atan({i0}.z, {i0}.x) / 6.2831853;
float r = length({i0}.xz);
{o0} = fract(float({p0}) * ang + {p1} * log(r + 0.001));
