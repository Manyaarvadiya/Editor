vec3 d = normalize({i0} + vec3(0.0000001));
float lo = radians({p0});
float la = radians({p1});
vec3 c = vec3(cos(la) * cos(lo), sin(la), cos(la) * sin(lo));
float ang = acos(clamp(dot(d, c), -1.0, 1.0));
{o0} = 1.0 - smoothstep({p2}, {p2} + {p3}, ang);
{o1} = ang;
