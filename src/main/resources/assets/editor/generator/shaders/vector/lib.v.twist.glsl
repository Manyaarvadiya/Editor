vec3 q = {i0} * 2.0 - 1.0; float a = q.y * {p0}; float c = cos(a); float s = sin(a);
{o0} = (vec3(q.x * c + q.z * s, q.y, -q.x * s + q.z * c) + 1.0) * 0.5;
