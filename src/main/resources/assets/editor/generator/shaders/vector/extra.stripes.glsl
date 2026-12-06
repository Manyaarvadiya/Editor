vec3 d = normalize({i0} + vec3(0.0000001));
float a = {p0} == 0 ? d.x : {p0} == 1 ? d.y : d.z;
float w = sin((a + ({i1} - 0.5) * {p2}) * {p1} * 3.14159265) * 0.5 + 0.5;
float k = mix(0.5, 0.02, {p3});
{o0} = smoothstep(0.5 - k, 0.5 + k, w);
