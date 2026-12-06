float a = {i0}.y * {p0};
float c = cos(a);
float s = sin(a);
{o0} = vec3(c * {i0}.x - s * {i0}.z, {i0}.y, s * {i0}.x + c * {i0}.z);
