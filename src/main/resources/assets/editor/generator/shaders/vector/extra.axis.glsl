vec3 d = normalize({i0} + vec3(0.0000001));
float tl = radians({p1});
vec3 ax = {p0} == 0 ? vec3(cos(tl), sin(tl), 0.0) : {p0} == 1 ? vec3(sin(tl), cos(tl), 0.0) : vec3(0.0, sin(tl), cos(tl));
float v = dot(d, ax);
if ({p3} == 1) v = abs(v);
else v = v * 0.5 + 0.5;
{o0} = pow(clamp(v, 0.0, 1.0), {p2});
