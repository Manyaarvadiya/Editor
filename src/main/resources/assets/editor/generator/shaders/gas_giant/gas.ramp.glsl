float steps = float({p0});
float t = floor(clamp({i0}, 0.0, 0.9999) * steps) / max(steps - 1.0, 1.0);
vec3 c = mix({p1}.rgb, {p2}.rgb, smoothstep(0.0, 0.25, t));
c = mix(c, {p3}.rgb, smoothstep(0.25, 0.5, t));
c = mix(c, {p4}.rgb, smoothstep(0.5, 0.75, t));
c = mix(c, {p5}.rgb, smoothstep(0.75, 1.0, t));
{o0} = vec4(c, 1.0);
