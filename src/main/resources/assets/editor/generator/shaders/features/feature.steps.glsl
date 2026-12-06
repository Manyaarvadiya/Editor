float idx = min(floor(max({i0}, 0.0)), float({p0}) - 1.0);
float soft = 0.0;
for (int k = 0; k < 15; k++) {
    if (k >= {p0} - 1) break;
    soft += smoothstep(float(k + 1) - {i1}, float(k + 1) + {i1}, {i0});
}
{o0} = idx;
{o1} = soft;
{o2} = (idx + 0.5) / float({p0});
