float steps = float({p0});
float t = floor(clamp({i0}, 0.0, 0.9999) * steps) / (steps - 1.0);
{o0} = mix({p1.a}, {p1.b}, t);
