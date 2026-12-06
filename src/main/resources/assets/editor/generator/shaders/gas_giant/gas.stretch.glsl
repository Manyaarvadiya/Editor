vec3 sv = vec3({p0}, {p1}, {p2});
float w = smoothstep(0.85, 1.0, abs(({i0}.y - 0.5) * 2.0));
{o0} = {i0} * mix(sv, vec3(0.5, sv.y, 0.5), w);
