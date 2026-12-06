vec3 p = {i0} * {i1};
vec3 o = {i2} * vec3(fbmQ(p, {p2}, {p4}, {i3}), fbmQ(p + vec3(7.1), {p2}, {p4} + 1, {i3}), fbmQ(p + vec3(14.2), {p2}, {p4} + 2, {i3}));
{o0} = o;
{o1} = {i0} + o;
