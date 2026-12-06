float w = ({p0} + {i1} * 100.0) * {p1};
vec3 q = {i0} * {p1};
vec3 shift = vec3(blFbm4(q + vec3(17.1), w, {p2}, {p3}, 2.0),
        blFbm4(q + vec3(31.7), w, {p2}, {p3}, 2.0),
        blFbm4(q + vec3(53.3), w, {p2}, {p3}, 2.0));
{o0} = {i0} + {p4} * (shift - vec3(0.5)) * 2.0;
