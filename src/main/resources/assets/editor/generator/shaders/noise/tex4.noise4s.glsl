vec3 p = {i0} * {i3};
float w = ({i1} * float({p0}) + {i2}) * {i3};
if ({i7} != 0.0) {
    p += {i7} * vec3(blPerlin4(p + vec3(17.1), w), blPerlin4(p + vec3(31.7), w), blPerlin4(p + vec3(53.3), w));
}
{o0} = blFbm4(p, w, {i4}, {i5}, {i6});
