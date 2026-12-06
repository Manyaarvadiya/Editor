float d = {i0} - {p0};
float shelf = d < 0.0 ? 1.0 - smoothstep(0.0, {p1}, -d) : 0.0;
float deep = {p0} - {p2} + (d + {p1}) * 0.3;
{o0} = d < 0.0 ? mix(deep, {p0} - {p2} * (-d / {p1}), shelf) : {i0};
{o1} = shelf;
