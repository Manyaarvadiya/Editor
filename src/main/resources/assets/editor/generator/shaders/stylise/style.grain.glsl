vec3 q = floor({i1} * {p1});
float g = nzHash(int(q.x), int(q.y), int(q.z), 0, 0, {p2}) - 0.5;
{o0} = vec4(clamp({i0}.rgb + g * {p0}, 0.0, 1.0), {i0}.a);
