float hw = {i2} * 0.5;
float edge = max({i3} * 0.5, 0.00001);
{o0} = 1.0 - smoothstep(hw - edge, hw + edge, abs({i0} - {i1}));
