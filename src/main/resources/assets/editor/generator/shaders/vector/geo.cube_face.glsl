vec3 a = abs({i0});
float m = max(a.x, max(a.y, a.z));
vec3 n = {i0} / max(m, 0.000001);
float f = a.x >= m ? ({i0}.x > 0.0 ? 0.0 : 1.0) : (a.y >= m ? ({i0}.y > 0.0 ? 2.0 : 3.0) : ({i0}.z > 0.0 ? 4.0 : 5.0));
{o0} = f;
{o1} = (a.x >= m ? n.z : (a.y >= m ? n.x : n.x)) * 0.5 + 0.5;
{o2} = (a.x >= m ? n.y : (a.y >= m ? n.z : n.y)) * 0.5 + 0.5;
