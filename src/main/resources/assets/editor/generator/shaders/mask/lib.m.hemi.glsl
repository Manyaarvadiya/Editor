vec3 pd = {i0} * 2.0 - 1.0;
float a = {p0} < 0.5 ? pd.x : ({p0} < 1.5 ? pd.y : pd.z);
float n = clamp(blFbm4({i0} * 4.0, {i1} * 100.0, 3.0, 0.5, 2.0), 0.0, 1.0) - 0.5;
{o0} = smoothstep(-{p2}, {p2} + 0.00001, a + n * {p1});
