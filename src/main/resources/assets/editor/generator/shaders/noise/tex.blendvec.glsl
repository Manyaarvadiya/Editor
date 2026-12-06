float f = clamp({i2}, 0.0, 1.0);
vec3 a = {i0};
vec3 b = vec3({i1});
vec3 r = mix(a, b, f);
if ({p1} == 9) {
    float fm = 1.0 - f;
    vec3 lo = a * (fm + 2.0 * f * b);
    vec3 hi = vec3(1.0) - (fm + 2.0 * f * (vec3(1.0) - b)) * (vec3(1.0) - a);
    r = vec3(a.x < 0.5 ? lo.x : hi.x, a.y < 0.5 ? lo.y : hi.y, a.z < 0.5 ? lo.z : hi.z);
}
{o0} = r;
