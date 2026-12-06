float cvF(vec4 t, int s) { return s == 3 ? dot(t.rgb, vec3(0.2126, 0.7152, 0.0722)) : t.x; }
vec2 cvV2(vec4 t, int s) { return s == 0 ? vec2(t.x) : t.xy; }
vec3 cvV3(vec4 t, int s) { return s == 0 ? vec3(t.x) : t.xyz; }
vec4 cvC(vec4 t, int s) { return s == 0 ? vec4(vec3(t.x), 1.0) : (s == 2 ? vec4(t.xyz, 1.0) : t); }
