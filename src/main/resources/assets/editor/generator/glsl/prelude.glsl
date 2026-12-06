uint hashInt(uint x) {
    x ^= x >> 16u;
    x *= 0x7feb352du;
    x ^= x >> 15u;
    x *= 0x846ca68bu;
    x ^= x >> 16u;
    return x;
}

float hashCell(ivec3 c, int seed) {
    uint h = hashInt(uint(c.x) + hashInt(uint(c.y) + hashInt(uint(c.z) + hashInt(uint(seed)))));
    return float(h >> 8) * (1.0 / 16777216.0);
}

vec3 cellPoint(ivec3 c, int seed) {
    return vec3(hashCell(c, seed), hashCell(c, seed + 1), hashCell(c, seed + 2));
}

float valueNoise(vec3 x, int seed) {
    ivec3 i = ivec3(floor(x));
    vec3 f = fract(x);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float a = mix(mix(hashCell(i, seed), hashCell(i + ivec3(1, 0, 0), seed), u.x),
            mix(hashCell(i + ivec3(0, 1, 0), seed), hashCell(i + ivec3(1, 1, 0), seed), u.x), u.y);
    float b = mix(mix(hashCell(i + ivec3(0, 0, 1), seed), hashCell(i + ivec3(1, 0, 1), seed), u.x),
            mix(hashCell(i + ivec3(0, 1, 1), seed), hashCell(i + ivec3(1, 1, 1), seed), u.x), u.y);
    return mix(a, b, u.z);
}

float valueNoiseQ(vec3 x, int seed) {
    ivec3 i = ivec3(floor(x));
    vec3 f = fract(x);
    vec3 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float a = mix(mix(hashCell(i, seed), hashCell(i + ivec3(1, 0, 0), seed), u.x),
            mix(hashCell(i + ivec3(0, 1, 0), seed), hashCell(i + ivec3(1, 1, 0), seed), u.x), u.y);
    float b = mix(mix(hashCell(i + ivec3(0, 0, 1), seed), hashCell(i + ivec3(1, 0, 1), seed), u.x),
            mix(hashCell(i + ivec3(0, 1, 1), seed), hashCell(i + ivec3(1, 1, 1), seed), u.x), u.y);
    return mix(a, b, u.z);
}

float fbmS(vec3 p, float f, int oct, float pers, int seed) {
    float s = 0.0;
    float t = 0.0;
    float a = 1.0;
    for (int o = 0; o < 8; o++) {
        if (o >= oct) break;
        s += valueNoise(p * f, seed + o * 131) * a;
        t += a;
        a *= pers;
        f *= 2.03;
    }
    return s / max(t, 0.000001) * 2.0 - 1.0;
}

float smoothUnit(float x) {
    float y = clamp(x, 0.0, 1.0);
    return y * y * (3.0 - 2.0 * y);
}

float fbmQ(vec3 p, int oct, int seed, float gain) {
    float s = 0.0;
    float t = 0.0;
    float a = 1.0;
    float l = 1.0;
    for (int o = 0; o < 8; o++) {
        if (o >= oct) break;
        s += a * (valueNoiseQ(p * l + vec3(float(o) * 17.3 + float(seed) * 0.013), seed + o) * 2.0 - 1.0);
        t += a;
        a *= gain;
        l *= 2.03;
    }
    return s / max(t, 0.000001);
}

float interpKnots(float x, float[13] k, float[13] v) {
    if (x <= k[0]) return v[0];
    for (int i = 0; i < 12; i++) {
        if (x <= k[i + 1]) return mix(v[i], v[i + 1], (x - k[i]) / max(k[i + 1] - k[i], 0.000001));
    }
    return v[12];
}

vec3 warpPos(vec3 p, float f, float amt, int seed) {
    return p + amt * vec3(fbmS(p, f, 3, 0.5, seed), fbmS(p, f, 3, 0.5, seed + 1), fbmS(p, f, 3, 0.5, seed + 2));
}

vec3 foldCube(vec3 q, vec3 n) {
    vec3 side = vec3(1.0) - abs(n);
    vec3 over = max(abs(q) - 1.0, 0.0) * side;
    float ex = over.x + over.y + over.z;
    vec3 held = mix(q, sign(q), step(1.0, abs(q)) * side);
    return held - n * ex;
}

ivec2 netPixel(vec3 q, int f) {
    vec3 a = abs(q);
    float s;
    float t;
    int row = 1;
    int col;
    if (a.z >= a.x && a.z >= a.y) {
        s = q.z > 0.0 ? q.x : -q.x;
        t = -q.y;
        col = q.z > 0.0 ? 1 : 3;
    } else if (a.x >= a.y) {
        s = q.x > 0.0 ? -q.z : q.z;
        t = -q.y;
        col = q.x > 0.0 ? 2 : 0;
    } else {
        s = q.x;
        t = q.y > 0.0 ? q.z : -q.z;
        row = 0;
        col = q.y > 0.0 ? 1 : 2;
    }
    ivec2 at = ivec2(floor((vec2(s, t) * 0.5 + 0.5) * float(f)));
    return ivec2(col * f, row * f) + clamp(at, ivec2(0), ivec2(f - 1));
}

float bubbleSum(vec3 q, float dens, float rmin, float rmax, float rag, int seed, out float top) {
    ivec3 base = ivec3(floor(q));
    float s = 0.0;
    top = 0.0;
    for (int n = 0; n < 27; n++) {
        ivec3 cell = base + ivec3(n % 3 - 1, (n / 3) % 3 - 1, n / 9 - 1);
        if (hashCell(cell, seed) >= dens) continue;
        vec3 ctr = vec3(cell) + vec3(hashCell(cell, seed + 1), hashCell(cell, seed + 2), hashCell(cell, seed + 3));
        float r = rmin + (rmax - rmin) * hashCell(cell, seed + 4);
        vec3 dv = q - ctr;
        float bm = 1.0 - 1.15 * abs(rag);
        if (bm > 0.05) {
            float rr = max(r, 0.0001);
            if (dot(dv, dv) * bm * bm >= rr * rr * 1.001) continue;
        }
        float ang = atan(dv.y, dv.x);
        float rough = rag * (0.55 * sin(hashCell(cell, seed + 6) * 40.0 + ang * 3.0) + 0.35 * sin(hashCell(cell, seed + 8) * 30.0 + ang * 5.0) + 0.25 * sin(hashCell(cell, seed + 9) * 20.0 + ang * 9.0));
        float d = length(dv) * (1.0 + rough) / max(r, 0.0001);
        float k = clamp(1.0 - d * d, 0.0, 1.0);
        k *= k;
        s += k;
        top = max(top, k);
    }
    return s;
}

float blGrad(int h, float x, float y, float z) {
    h = h & 15;
    float u = h < 8 ? x : y;
    float v = h < 4 ? y : ((h == 12 || h == 14) ? x : z);
    return (((h & 1) == 0) ? u : -u) + (((h & 2) == 0) ? v : -v);
}

float blPerlin(vec3 p) {
    vec3 fl = floor(p);
    ivec3 i = ivec3(fl);
    vec3 f = p - fl;
    vec3 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float v[8];
    for (int k = 0; k < 8; k++) {
        ivec3 o = ivec3(k & 1, (k >> 1) & 1, (k >> 2) & 1);
        int h = int(hashCell(i + o, 7) * 4095.0);
        v[k] = blGrad(h, f.x - float(o.x), f.y - float(o.y), f.z - float(o.z));
    }
    float x1 = mix(v[0], v[1], u.x);
    float x2 = mix(v[2], v[3], u.x);
    float x3 = mix(v[4], v[5], u.x);
    float x4 = mix(v[6], v[7], u.x);
    return mix(mix(x1, x2, u.y), mix(x3, x4, u.y), u.z) * 0.982;
}

float blFbm(vec3 p, float detail, float rough, float lac) {
    float sum = 0.0;
    float amp = 1.0;
    float mx = 0.0;
    float fd = floor(detail);
    for (int i = 0; i < 10; i++) {
        if (float(i) > fd) break;
        sum += amp * blPerlin(p);
        mx += amp;
        amp *= rough;
        p *= lac;
    }
    float rm = detail - fd;
    if (rm > 0.0) {
        float sum2 = sum + amp * blPerlin(p);
        float mx2 = mx + amp;
        return 0.5 * mix(sum / mx, sum2 / mx2, rm) + 0.5;
    }
    return 0.5 * sum / mx + 0.5;
}

float blGrad4(int h, float x, float y, float z, float w) {
    h = h & 31;
    float u = h < 24 ? x : y;
    float v = h < 16 ? y : z;
    float s = h < 8 ? z : w;
    return (((h & 1) == 0) ? u : -u) + (((h & 2) == 0) ? v : -v) + (((h & 4) == 0) ? s : -s);
}

float blPerlin4(vec3 p, float w) {
    vec3 fl = floor(p);
    ivec3 i = ivec3(fl);
    vec3 f = p - fl;
    float wf = floor(w);
    int iw = int(wf);
    float fw = w - wf;
    vec3 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float uw = fw * fw * fw * (fw * (fw * 6.0 - 15.0) + 10.0);
    float layer0 = 0.0;
    float layer1 = 0.0;
    for (int d = 0; d < 2; d++) {
        int sd = 7 + (iw + d) * 31;
        float v[8];
        for (int k = 0; k < 8; k++) {
            ivec3 o = ivec3(k & 1, (k >> 1) & 1, (k >> 2) & 1);
            int h = int(hashCell(i + o, sd) * 4095.0);
            v[k] = blGrad4(h, f.x - float(o.x), f.y - float(o.y), f.z - float(o.z), fw - float(d));
        }
        float x1 = mix(v[0], v[1], u.x);
        float x2 = mix(v[2], v[3], u.x);
        float x3 = mix(v[4], v[5], u.x);
        float x4 = mix(v[6], v[7], u.x);
        float r = mix(mix(x1, x2, u.y), mix(x3, x4, u.y), u.z);
        if (d == 0) layer0 = r; else layer1 = r;
    }
    return mix(layer0, layer1, uw) * 0.8344;
}

float blFbm4(vec3 p, float w, float detail, float rough, float lac) {
    float sum = 0.0;
    float amp = 1.0;
    float mx = 0.0;
    float fd = floor(detail);
    for (int i = 0; i < 10; i++) {
        if (float(i) > fd) break;
        sum += amp * blPerlin4(p, w);
        mx += amp;
        amp *= rough;
        p *= lac;
        w *= lac;
    }
    float rm = detail - fd;
    if (rm > 0.0) {
        float sum2 = sum + amp * blPerlin4(p, w);
        float mx2 = mx + amp;
        return 0.5 * mix(sum / mx, sum2 / mx2, rm) + 0.5;
    }
    return 0.5 * sum / mx + 0.5;
}

float blMix1(float a, float b, float f, int m) {
    f = clamp(f, 0.0, 1.0);
    float fm = 1.0 - f;
    float r = mix(a, b, f);
    if (m == 1) r = a + b * f;
    else if (m == 2) r = fm * a + f * a * b;
    else if (m == 3) r = a - b * f;
    else if (m == 4) r = 1.0 - (fm + f * (1.0 - b)) * (1.0 - a);
    else if (m == 5) r = b != 0.0 ? fm * a + f * a / b : a;
    else if (m == 6) r = fm * a + f * abs(a - b);
    else if (m == 7) r = fm * a + f * min(a, b);
    else if (m == 8) r = fm * a + f * max(a, b);
    else if (m == 9) r = a < 0.5 ? a * (fm + 2.0 * f * b) : 1.0 - (fm + 2.0 * f * (1.0 - b)) * (1.0 - a);
    else if (m == 10) r = fm * a + f * ((1.0 - a) * b * a + a * (1.0 - (1.0 - b) * (1.0 - a)));
    else if (m == 11) r = a + f * (2.0 * b - 1.0);
    else if (m == 12) {
        float t = 1.0 - f * b;
        r = a != 0.0 ? (t <= 0.0 ? 1.0 : min(a / t, 1.0)) : 0.0;
    } else if (m == 13) {
        float t = fm + f * b;
        r = t <= 0.0 ? 0.0 : clamp(1.0 - (1.0 - a) / t, 0.0, 1.0);
    }
    return r;
}

float blVoro4(vec3 p, float w, float rnd) {
    ivec3 base = ivec3(floor(p));
    float wf = floor(w);
    float fw = w - wf;
    int iw = int(wf);
    float best = 9.0;
    for (int l = 0; l < 3; l++) {
        int k = l == 0 ? 0 : (l == 1 ? -1 : 1);
        float gap = k < 0 ? max(fw + 1.0 - rnd, 0.0) : (k > 0 ? max(1.0 - fw, 0.0) : 0.0);
        if (gap * gap >= best) continue;
        int cw = iw + k;
        for (int n = 0; n < 27; n++) {
            int m = n == 0 ? 13 : (n < 14 ? n - 1 : n);
            ivec3 c = base + ivec3(m % 3 - 1, (m / 3) % 3 - 1, m / 9 - 1);
            vec3 lo = max(max(vec3(c) - p, p - vec3(c) - rnd), 0.0);
            float gw = max(max(float(cw) - w, w - float(cw) - rnd), 0.0);
            if (dot(lo, lo) + gw * gw > best + 1e-5) continue;
            vec3 ctr = vec3(c) + rnd * vec3(hashCell(c, 11 + cw * 17), hashCell(c, 12 + cw * 17), hashCell(c, 13 + cw * 17));
            float cwf = float(cw) + rnd * hashCell(c, 14 + cw * 17);
            vec3 dv = p - ctr;
            float dw = w - cwf;
            best = min(best, dot(dv, dv) + dw * dw);
        }
    }
    return sqrt(best);
}

vec2 blCell4(vec3 p, float w, float rnd) {
    ivec3 base = ivec3(floor(p));
    float wf = floor(w);
    float fw = w - wf;
    int w0 = int(wf);
    float best = 9.0;
    float id = 0.0;
    for (int l = 0; l < 3; l++) {
        int k = l == 0 ? 0 : (l == 1 ? -1 : 1);
        float gap = k < 0 ? max(fw + 1.0 - rnd, 0.0) : (k > 0 ? max(1.0 - fw, 0.0) : 0.0);
        if (gap * gap >= best) continue;
        int salt = (w0 + k) * 64;
        for (int n = 0; n < 27; n++) {
            int m = n == 0 ? 13 : (n < 14 ? n - 1 : n);
            ivec3 c = base + ivec3(m % 3 - 1, (m / 3) % 3 - 1, m / 9 - 1);
            vec3 lo = max(max(vec3(c) - p, p - vec3(c) - rnd), 0.0);
            float gw = max(max(float(w0 + k) - w, w - float(w0 + k) - rnd), 0.0);
            if (dot(lo, lo) + gw * gw > best + 1e-5) continue;
            vec3 ctr = vec3(c) + rnd * vec3(hashCell(c, salt + 11), hashCell(c, salt + 12), hashCell(c, salt + 13));
            float dw = fw - float(k) - rnd * hashCell(c, salt + 14);
            vec3 dv = p - ctr;
            float d2 = dot(dv, dv) + dw * dw;
            if (d2 < best) {
                best = d2;
                id = hashCell(c, salt + 15);
            }
        }
    }
    return vec2(sqrt(best), id);
}

vec2 blEdge4(vec3 p, float w, float rnd) {
    ivec3 base = ivec3(floor(p));
    float wf = floor(w);
    float fw = w - wf;
    int w0 = int(wf);
    float d1 = 9.0;
    float d2 = 9.0;
    float id = 0.0;
    for (int l = 0; l < 3; l++) {
        int k = l == 0 ? 0 : (l == 1 ? -1 : 1);
        int salt = (w0 + k) * 64;
        for (int n = 0; n < 27; n++) {
            int m = n == 0 ? 13 : (n < 14 ? n - 1 : n);
            ivec3 c = base + ivec3(m % 3 - 1, (m / 3) % 3 - 1, m / 9 - 1);
            vec3 lo = max(max(vec3(c) - p, p - vec3(c) - rnd), 0.0);
            float gw = max(max(float(w0 + k) - w, w - float(w0 + k) - rnd), 0.0);
            if (dot(lo, lo) + gw * gw > d2 + 1e-5) continue;
            vec3 ctr = vec3(c) + rnd * vec3(hashCell(c, salt + 11), hashCell(c, salt + 12), hashCell(c, salt + 13));
            float dw = fw - float(k) - rnd * hashCell(c, salt + 14);
            vec3 dv = p - ctr;
            float d = dot(dv, dv) + dw * dw;
            if (d < d1) {
                d2 = d1;
                d1 = d;
                id = hashCell(c, salt + 15);
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
    return vec2(sqrt(d2) - sqrt(d1), id);
}

vec4 blCentre4(vec3 p, float w, float rnd, out vec3 centre) {
    ivec3 base = ivec3(floor(p));
    float wf = floor(w);
    float fw = w - wf;
    int w0 = int(wf);
    float d1 = 9.0;
    float d2 = 9.0;
    float id = 0.0;
    vec3 best = p;
    for (int l = 0; l < 3; l++) {
        int k = l == 0 ? 0 : (l == 1 ? -1 : 1);
        int salt = (w0 + k) * 64;
        for (int n = 0; n < 27; n++) {
            int m = n == 0 ? 13 : (n < 14 ? n - 1 : n);
            ivec3 c = base + ivec3(m % 3 - 1, (m / 3) % 3 - 1, m / 9 - 1);
            vec3 lo = max(max(vec3(c) - p, p - vec3(c) - rnd), 0.0);
            float gw = max(max(float(w0 + k) - w, w - float(w0 + k) - rnd), 0.0);
            if (dot(lo, lo) + gw * gw > d2 + 1e-5) continue;
            vec3 ctr = vec3(c) + rnd * vec3(hashCell(c, salt + 11), hashCell(c, salt + 12), hashCell(c, salt + 13));
            float dw = fw - float(k) - rnd * hashCell(c, salt + 14);
            vec3 dv = p - ctr;
            float d = dot(dv, dv) + dw * dw;
            if (d < d1) {
                d2 = d1;
                d1 = d;
                id = hashCell(c, salt + 15);
                best = ctr;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
    centre = best;
    return vec4(sqrt(d2) - sqrt(d1), id, sqrt(d1), 0.0);
}

float blRamp(float x, int mode, int n, float pos[5], float val[5]) {
    n = clamp(n, 1, 5);
    x = clamp(x, 0.0, 1.0);
    if (x < pos[0]) return val[0];
    if (x >= pos[n - 1]) return val[n - 1];
    int idx = 0;
    for (int k = 1; k < 5; k++) {
        if (k < n && x >= pos[k]) idx = k;
    }
    if (mode == 4) return val[idx];
    float t = clamp((x - pos[idx]) / max(pos[idx + 1] - pos[idx], 0.000001), 0.0, 1.0);
    if (mode == 1) t = t * t * (3.0 - 2.0 * t);
    if (mode == 0 || mode == 1) return mix(val[idx], val[idx + 1], t);
    float a = val[max(idx - 1, 0)];
    float b = val[idx];
    float c = val[idx + 1];
    float d = val[min(idx + 2, n - 1)];
    float t2 = t * t;
    float t3 = t2 * t;
    return ((1.0 - t) * (1.0 - t) * (1.0 - t) / 6.0) * a + ((3.0 * t3 - 6.0 * t2 + 4.0) / 6.0) * b + ((-3.0 * t3 + 3.0 * t2 + 3.0 * t + 1.0) / 6.0) * c + (t3 / 6.0) * d;
}

float blLayer(float a, float b, float f, int mode) {
    f = clamp(f, 0.0, 1.0);
    if (mode == 3) return b;
    if (mode == 1) return a + b * f;
    if (mode == 2) return a * (1.0 - f) + a * b * f;
    return mix(a, b, f);
}

float blCrater(vec3 q, float w, float rnd, float density, float radius, float sizeVar, float depth, float rim, float rimW) {
    vec2 c = blCell4(q, w, rnd);
    if (c.y >= density) return 0.0;
    float u = c.y / max(density, 0.0001);
    float size = radius * (1.0 - sizeVar + 2.0 * sizeVar * u);
    float t = c.x / max(size, 0.0001);
    float bowl = 1.0 - smoothstep(0.5, 1.0, t);
    float e = (t - 1.0) / max(rimW, 0.001);
    return -depth * (0.6 + 0.4 * u) * bowl + rim * exp(-e * e);
}

float nzHash(int a, int b, int c, int d, int e, int seed) {
    uint h = hashInt(uint(seed) + 0x9e3779b9u);
    h = hashInt(h ^ uint(a));
    h = hashInt(h + uint(b) * 0x85ebca6bu);
    h = hashInt(h ^ (uint(c) * 0xc2b2ae35u));
    h = hashInt(h + uint(d) * 0x27d4eb2fu);
    h = hashInt(h ^ (uint(e) * 0x165667b1u));
    return float(h >> 8) * (1.0 / 16777216.0);
}

float nzCorner(int[5] c, int seed) {
    return nzHash(c[0], c[1], c[2], c[3], c[4], seed);
}

float nzValue(float[5] x, int n, int seed) {
    int ci[5];
    float f[5];
    for (int i = 0; i < 5; i++) {
        float fl = floor(x[i]);
        float t = x[i] - fl;
        ci[i] = int(fl);
        f[i] = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }
    float acc = 0.0;
    for (int k = 0; k < (1 << n); k++) {
        float w = 1.0;
        int c[5] = int[5](0, 0, 0, 0, 0);
        for (int i = 0; i < 5; i++) {
            int bit = i < n ? ((k >> i) & 1) : 0;
            c[i] = ci[i] + bit;
            if (i < n) w *= bit == 1 ? f[i] : 1.0 - f[i];
        }
        acc += w * nzCorner(c, seed);
    }
    return acc;
}

float nzGradient(float[5] x, int n, int seed) {
    int ci[5];
    float fr[5];
    float f[5];
    for (int i = 0; i < 5; i++) {
        float fl = floor(x[i]);
        fr[i] = x[i] - fl;
        ci[i] = int(fl);
        float t = fr[i];
        f[i] = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }
    float acc = 0.0;
    for (int k = 0; k < (1 << n); k++) {
        float w = 1.0;
        float dp = 0.0;
        int c[5] = int[5](0, 0, 0, 0, 0);
        for (int i = 0; i < 5; i++) {
            if (i >= n) break;
            int bit = (k >> i) & 1;
            c[i] = ci[i] + bit;
            w *= bit == 1 ? f[i] : 1.0 - f[i];
        }
        for (int i = 0; i < 5; i++) {
            if (i >= n) break;
            float g = nzHash(c[0], c[1], c[2], c[3], c[4], seed + 31 * (i + 1)) * 2.0 - 1.0;
            dp += g * (fr[i] - float((k >> i) & 1));
        }
        acc += w * dp;
    }
    return clamp(acc / (0.5 * sqrt(float(n))) * 0.5 + 0.5, 0.0, 1.0);
}

float nzWorley(float[5] x, int n, int seed, float jitter, int mode) {
    int ci[5];
    for (int i = 0; i < 5; i++) ci[i] = int(floor(x[i]));
    float d1 = 16.0;
    float d2 = 16.0;
    int total = 1;
    for (int i = 0; i < 5; i++) if (i < n) total *= 3;
    for (int k = 0; k < total; k++) {
        int c[5] = int[5](0, 0, 0, 0, 0);
        int r = k;
        float sq = 0.0;
        for (int i = 0; i < 5; i++) {
            if (i >= n) break;
            c[i] = ci[i] + (r % 3) - 1;
            r /= 3;
        }
        for (int i = 0; i < 5; i++) {
            if (i >= n) break;
            float pt = float(c[i]) + 0.5 + jitter * (nzHash(c[0], c[1], c[2], c[3], c[4], seed + 17 * (i + 1)) - 0.5);
            float dd = x[i] - pt;
            sq += dd * dd;
        }
        float d = sqrt(sq);
        if (d < d1) {
            d2 = d1;
            d1 = d;
        } else if (d < d2) {
            d2 = d;
        }
    }
    if (mode == 1) return clamp(d2, 0.0, 1.0);
    if (mode == 2) return clamp(d2 - d1, 0.0, 1.0);
    return clamp(d1, 0.0, 1.0);
}

float nzSimplex(float[5] x, int n, int seed) {
    float fn = float(n);
    float skew = (sqrt(fn + 1.0) - 1.0) / fn;
    float unskew = (1.0 - 1.0 / sqrt(fn + 1.0)) / fn;
    float sum = 0.0;
    for (int i = 0; i < 5; i++) if (i < n) sum += x[i];
    sum *= skew;
    int ci[5] = int[5](0, 0, 0, 0, 0);
    float tt = 0.0;
    for (int i = 0; i < 5; i++) {
        if (i >= n) break;
        ci[i] = int(floor(x[i] + sum));
        tt += float(ci[i]);
    }
    tt *= unskew;
    float d0[5] = float[5](0.0, 0.0, 0.0, 0.0, 0.0);
    for (int i = 0; i < 5; i++) {
        if (i >= n) break;
        d0[i] = x[i] - (float(ci[i]) - tt);
    }
    int ord[5] = int[5](0, 1, 2, 3, 4);
    for (int i = 1; i < 5; i++) {
        if (i >= n) break;
        int key = ord[i];
        int j = i - 1;
        while (j >= 0 && d0[ord[j]] < d0[key]) {
            ord[j + 1] = ord[j];
            j--;
        }
        ord[j + 1] = key;
    }
    float r2 = n <= 2 ? 0.5 : 0.6;
    float acc = 0.0;
    int c[5] = ci;
    float stepped[5] = float[5](0.0, 0.0, 0.0, 0.0, 0.0);
    for (int k = 0; k <= 5; k++) {
        if (k > n) break;
        if (k > 0) {
            int axis = ord[k - 1];
            c[axis] += 1;
            stepped[axis] = 1.0;
        }
        float dsq = 0.0;
        float d[5] = float[5](0.0, 0.0, 0.0, 0.0, 0.0);
        for (int i = 0; i < 5; i++) {
            if (i >= n) break;
            d[i] = d0[i] - stepped[i] + float(k) * unskew;
            dsq += d[i] * d[i];
        }
        float t = r2 - dsq;
        if (t <= 0.0) continue;
        float dp = 0.0;
        for (int i = 0; i < 5; i++) {
            if (i >= n) break;
            dp += (nzHash(c[0], c[1], c[2], c[3], c[4], seed + 53 * (i + 1)) * 2.0 - 1.0) * d[i];
        }
        t *= t;
        acc += t * t * dp;
    }
    float scale = n <= 2 ? 30.0 : 12.0;
    return clamp(acc * scale * 0.5 + 0.5, 0.0, 1.0);
}

vec3 stRgb2Hsv(vec3 c) {
    vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
    vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
    vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}

vec3 stHsv2Rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}

float nzBase(float[5] x, int n, int kind, int seed, float jitter) {
    if (kind == 0) return nzValue(x, n, seed);
    if (kind == 1) return nzGradient(x, n, seed);
    if (kind == 2) return nzSimplex(x, n, seed);
    return nzWorley(x, n, seed, jitter, kind - 3);
}

float nzFractal(float[5] x, int n, int kind, int mode, int oct, float lac, float gain, int seed, float jitter) {
    float sum = 0.0;
    float amp = 1.0;
    float tot = 0.0;
    float fq = 1.0;
    for (int o = 0; o < 10; o++) {
        if (o >= oct) break;
        float[5] q;
        for (int i = 0; i < 5; i++) q[i] = x[i] * fq + float(o) * 19.19;
        float v = nzBase(q, n, kind, seed + o * 131, jitter);
        if (mode == 2) v = 1.0 - abs(2.0 * v - 1.0);
        else if (mode == 3) v = abs(2.0 * v - 1.0);
        sum += v * amp;
        tot += amp;
        amp *= gain;
        fq *= lac;
        if (mode == 0) break;
    }
    return sum / max(tot, 0.000001);
}
