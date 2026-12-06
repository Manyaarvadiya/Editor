vec3 c = mix({p0}.rgb, {p1}.rgb, smoothstep(0.0, 1.0, clamp({i0}, 0.0, 1.0)));
{o0} = vec4(mix(c, {p2}.rgb, clamp({i1}, 0.0, 1.0) * {p3}), 1.0);
