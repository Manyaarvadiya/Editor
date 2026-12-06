vec3 q = floor({i1} * {p0});
{o0} = step(nzHash(int(q.x), int(q.y), int(q.z), 0, 0, {p1}), clamp({i0}, 0.0, 1.0));
