float f = clamp({i2}, 0.0, 1.0);
float a = {i0};
float b = {i1};
float r = mix(a, b, f);
if ({p1} == 1) r = a + b * f;
if ({p1} == 2) r = a * (1.0 - f) + a * b * f;
{o0} = r;
