vec4 blend;
if ({p0} == 0) blend = {i1};
else if ({p0} == 1) blend = {i0} + {i1};
else if ({p0} == 2) blend = {i0} * {i1};
else blend = 1.0 - (1.0 - {i0}) * (1.0 - {i1});
{o0} = mix({i0}, blend, clamp({i2}, 0.0, 1.0));
