float th = ({i1} - 0.5) * 6.2831853;
float sd = float({i3});
vec3 off = vec3(sd * 7.13, sd * 3.71, sd * 5.29);
float cw = cos(th) * {i2};
float sw = sin(th) * {i2};
float w1 = (blFbm(vec3({p1} * cw, {p1} * sw, {p2} * {i0} + 17.0) + off, 2.0, 0.4, 2.0) - 0.5) / 0.087;
float w2 = (blFbm(vec3({p1} * 3.0 * cw, {p1} * 3.0 * sw, {p2} * 2.5 * {i0} + 70.0) + off, 1.5, 0.4, 2.0) - 0.5) / 0.087;
{o0} = {i0} + {p0} * (0.9 * w1 + 0.3 * w2);
