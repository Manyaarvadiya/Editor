vec3 q = {i0} * 2.0 - 1.0; float c = cos(radians({p0})); float s = sin(radians({p0}));
vec3 r;
if (int({p1}) == 0) r = vec3(q.x, q.y * c - q.z * s, q.y * s + q.z * c);
else if (int({p1}) == 1) r = vec3(q.x * c + q.z * s, q.y, -q.x * s + q.z * c);
else r = vec3(q.x * c - q.y * s, q.x * s + q.y * c, q.z);
{o0} = (r + 1.0) * 0.5;
