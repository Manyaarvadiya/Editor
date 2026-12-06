float cw = {i1} * 100.0 * {p0};
vec3 cctr;
vec4 cc = blCentre4({i0} * {p0}, cw, {p1}, cctr);
float prof = 1.0 - clamp((cc.x - {p2}) / max({p3} - {p2}, 0.0001), 0.0, 1.0);
float sgn = {p4} == 1 ? -1.0 : 1.0;
{o0} = prof * {i2} * {i3} * sgn;
{o1} = prof * {i2};
{o2} = prof;
