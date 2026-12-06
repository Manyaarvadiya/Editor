vec3 d = {i0};
float dl = max(length(d), 0.000001);
float la = asin(clamp(d.y / dl, -1.0, 1.0)) / 1.5707963;
float w = 0.5 + 0.5 * sin((la * 0.5 + {p2}) * 6.2831853 * float({p0}));
{o0} = smoothstep(0.5 - {p1}, 0.5 + {p1}, w);
