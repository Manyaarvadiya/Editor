float lo = radians({p0});
float la = radians({p1});
vec3 c = vec3(cos(la) * cos(lo), sin(la), cos(la) * sin(lo));
{o0} = acos(clamp(dot(normalize({i0}), c), -1.0, 1.0)) / 3.1415927;
