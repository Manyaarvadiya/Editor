float held = clamp({i1}, 0.0, float({p2}) - 1.0);
float soft = 0.0;
for (int k = 0; k < 15; k++) {
    if (k >= {p2} - 1) break;
    soft += smoothstep(float(k) + 0.5 - {i3}, float(k) + 0.5 + {i3}, held);
}
{o0} = {i0} + {i2} * soft;
