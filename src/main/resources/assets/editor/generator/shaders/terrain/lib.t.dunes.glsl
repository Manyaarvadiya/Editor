vec3 np = {i0} * {p0}; float nw = {i1} * 100.0;
float n = clamp(blFbm4(np * 0.5, nw, 3.0, 0.5, 2.0), 0.0, 1.0);
float w = 0.5 + 0.5 * sin(np.x / max({p0}, 0.001) * {p1} + n * 12.0);
{o0} = pow(w, {p2}) * {i2};
