float k = {i1};
float cap = {p0};
float h0 = {i0};
float h1 = h0;
float h2 = h0;
if (uSrc0 >= 0) {
    ivec2 hc = ivec2(gl_FragCoord.xy);
    ivec2 hi = ivec2(uApron.zw);
    h1 = cvF(texelFetch(uIn0, min(hc + ivec2(1, 0), hi), 0), uSrc0);
    h2 = cvF(texelFetch(uIn0, max(hc - ivec2(0, 1), ivec2(0)), 0), uSrc0);
}
float gx = h1 - h0;
float gy = h2 - h0;
vec2 s = vec2(-gx, -gy) * k * (cap > 0.0 ? 1.0 : 64.0) * (0.00390625 / pstep);
if (cap > 0.0) {
    float m = length(s) + 0.000001;
    s *= cap * tanh(m / cap) / m;
    {o0} = vec3(s, sqrt(max(1.0 - dot(s, s), 0.000001)));
} else {
    {o0} = normalize(vec3(s, 1.0));
}
