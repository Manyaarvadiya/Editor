vec3 n = normalize({i0});
float c = {p0} == 0 ? n.x : ({p0} == 1 ? n.y : n.z);
{o0} = abs(c);
