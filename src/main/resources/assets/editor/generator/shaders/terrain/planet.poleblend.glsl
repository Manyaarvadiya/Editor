vec3 d = {i0};
float dl = max(length(d), 0.000001);
float al = abs(asin(clamp(d.y / dl, -1.0, 1.0))) / 1.5707963;
float t = smoothstep({p0}, max({p1}, {p0} + 0.0001), al);
{o0} = mix({i1}, {i2}, t);
