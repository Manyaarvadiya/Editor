float cuts[7] = float[7]({p1}, {p2}, {p3}, {p4}, {p5}, {p6}, {p7});
vec4 cols[8] = vec4[8]({p8}, {p9}, {p10}, {p11}, {p12}, {p13}, {p14}, {p15});
int n = clamp({p0}, 2, 8);
int k = 0;
for (int j = 0; j < 7; j++) {
    if (j < n - 1 && {i0} >= cuts[j]) k = j + 1;
}
{o0} = cols[k];
{o1} = float(k);
