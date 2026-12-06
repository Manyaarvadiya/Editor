float v = clamp({i0}, 0.0, 1.0);
v = pow(v, log(clamp({p0}, 0.001, 0.999)) / log(0.5));
float k = log(1.0 - clamp({p1}, 0.001, 0.999)) / log(0.5);
float lo = 0.5 * pow(2.0 * v, k);
float hi = 1.0 - 0.5 * pow(2.0 - 2.0 * v, k);
{o0} = v < 0.5 ? lo : hi;
