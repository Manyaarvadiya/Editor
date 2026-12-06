float w = ({p0} + {i1} * 100.0) * {p1};
vec2 edge = blEdge4({i0} * {p1}, w, {p2});
float gap = edge.x;
float line = 1.0 - smoothstep({p3}, {p3} + {p4}, gap);
{o0} = 1.0 - line;
{o1} = line;
{o2} = gap;
{o3} = edge.y;
