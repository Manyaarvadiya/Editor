float tt = {i0} * {i1};
float tf = floor(tt);
float ta = smoothstep(0.5 - {i2} * 0.5, 0.5 + {i2} * 0.5, tt - tf);
{o0} = mix({i0}, (tf + ta) / {i1}, clamp({i3}, 0.0, 1.0));
