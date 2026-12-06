vec3 q = {i0} * 2.0 - 1.0; if ({p0} < 0.5) q.x = abs(q.x); else if ({p0} < 1.5) q.y = abs(q.y); else q.z = abs(q.z);
{o0} = (q + 1.0) * 0.5;
