vec3 n = normalize({i0});
{o0} = atan(n.z, n.x) / 6.2831853 + 0.5;
{o1} = asin(clamp(n.y, -1.0, 1.0)) / 3.1415927 + 0.5;
