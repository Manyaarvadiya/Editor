float k = {i3};
float cap = {p0};
float h0 = {i0};
float gx = {i1} - h0;
float gy = {i2} - h0;
vec2 s = vec2(-gx, -gy) * k * (cap > 0.0 ? 1.0 : 64.0) * (0.00390625 / pstep);
if (cap > 0.0) {
    float m = length(s) + 0.000001;
    s *= cap * tanh(m / cap) / m;
    {o0} = vec3(s, sqrt(max(1.0 - dot(s, s), 0.000001)));
} else {
    {o0} = normalize(vec3(s, 1.0));
}
