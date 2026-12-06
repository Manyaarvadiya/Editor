float cap = {p0};
float k = {i1} * (cap > 0.0 ? 1.0 : 64.0);
vec2 s = vec2(-dFdx({i0}) * k, dFdy({i0}) * k);
if (cap > 0.0) {
    float m = length(s) + 0.000001;
    s *= cap * tanh(m / cap) / m;
    {o0} = vec3(s, sqrt(max(1.0 - dot(s, s), 0.000001)));
} else {
    {o0} = normalize(vec3(s, 1.0));
}
