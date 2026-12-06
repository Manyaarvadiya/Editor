vec3 q = {i0} * {p0};
vec3 d = vec3(cos({p1}), 0.0, sin({p1}));
float across = dot(q, cross(vec3(0.0, 1.0, 0.0), d));
float[5] w = float[5](q.x * 0.5, q.y * 0.5, q.z * 0.5, 0.0, 0.0);
float wp = nzFractal(w, 3, 1, 1, 3, 2.0, 0.5, {p4}, 1.0) - 0.5;
float saw = fract(across / {p2} + {p3} * wp * 3.0);
{o0} = pow(saw, 0.7) * (1.0 - saw) * 2.0;
