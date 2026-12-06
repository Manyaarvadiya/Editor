vec3 p = {i0} * {i2};
float w = {i1} * {i2};
if ({i6} != 0.0) {
    p += {i6} * vec3(blPerlin4(p + vec3(17.1), w), blPerlin4(p + vec3(31.7), w), blPerlin4(p + vec3(53.3), w));
}
{o0} = blFbm4(p, w, {i3}, {i4}, {i5});
