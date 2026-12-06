            vec3 d = {i0};
            float sdn = float({i1});
            int sdi = int(sdn) * 17 + 3;
            vec3 off = vec3(sdn * 7.13, sdn * 3.71, sdn * 5.29);
            vec3 q = d / max(max(abs(d.x), abs(d.y)), max(abs(d.z), 0.000001));
            float cap = step(0.9999, abs(q.y));
            float a = max(abs(q.x), abs(q.z));
            float b = min(abs(q.x), abs(q.z));
            float tr = b / max(a, 0.000001);
            float rk = max(1.0, min(mix(1.005, 1.07, {p10}), 0.985 / max(a, 0.000001)));
            float ne = 0.693147 / max(log(rk), 0.003);
            float m = a * pow(1.0 + pow(tr, ne), 1.0 / ne);
            float polar = 0.75 + 0.25 * (1.0 - m);
            float lat0 = mix(0.5 + 0.25 * q.y, q.y > 0.0 ? polar : 1.0 - polar, cap);
            float th = atan(q.z, q.x);
            float ring = max(mix(1.0, a, cap), 0.02);
            if (uMode == 1) {
                float dl = max(length(d), 0.000001);
                lat0 = asin(clamp(d.y / dl, -1.0, 1.0)) / 3.1415927 + 0.5;
                ring = max(length(d.xz) / dl, 0.02);
            }
            float neP = 0.693147 / max(log(mix(1.005, 1.07, {p10})), 0.003);
            float nc = mix(2.6, 9.0, smoothstep(0.1, 0.95, a));
            float mc = min(a * pow(1.0 + pow(tr, nc), 1.0 / nc), 1.0);
            float calmRing = 0.75 + 0.25 * (1.0 - mc);
            {o3} = (uMode != 1 && cap > 0.5) ? (q.y > 0.0 ? calmRing : 1.0 - calmRing) : lat0;
            {o2} = smoothstep(0.03, 0.35, a);
            if ((uSkip & 3) != 3) {
            float cp = cos(th);
            float sp = sin(th);
            float jn = (blFbm(vec3(cp * ring * 3.0, sp * ring * 3.0, lat0 * 12.0) + off, 2.0, 0.5, 2.0) - 0.5) / 0.087;
            float an = (blFbm(vec3(cp * ring * 1.2, sp * ring * 1.2, lat0 * 7.0 + 30.0) + off, 2.0, 0.5, 2.0) - 0.5) / 0.087;
            float md = clamp(1.0 + {p6} * an * 0.6, 0.2, 2.0);
            float aw = 0.0;
            float nr = 0.0;
            float nw = max(float({p1}), 1.0);
            for (int j = 0; j < 12; j++) {
                if (j >= {p1}) break;
                float tj = float(j) / max(nw - 1.0, 1.0);
                float f = floor(exp(mix(log({p2}), log({p3}), tj)) + 0.5);
                float h1 = hashCell(ivec3(j, 11, 0), sdi);
                float h2 = hashCell(ivec3(j, 13, 0), sdi + 1);
                float h3 = hashCell(ivec3(j, 17, 0), sdi + 2);
                float g = {p4} * (4.0 + 28.0 * h1) * (h2 > 0.5 ? 1.0 : -1.0);
                float lim = smoothstep(14.0, 44.0, 2048.0 * ring / f);
                float a0 = pow(f / 24.0, -0.65) * (0.6 + 0.8 * h3);
                float am = a0 * lim;
                aw += am * sin(f * th + 6.2831853 * (g * lat0 + 7.0 * h2 + h3) + {p5} * (0.5 + h3) * jn);
                nr += a0 * a0;
            }
            float l1 = lat0 + {p0} * mix(1.0, {p11}, cap) * md * aw / sqrt(0.5 * nr + 0.000001) * smoothstep(0.04, 0.3, ring);
            float sw = {p8} * 0.03;
            float zn = (blFbm(vec3(cp * ring * 1.5, sp * ring * 1.5, lat0 * 9.0 + 40.0) + off, 2.0, 0.5, 2.0) - 0.5) / 0.087;
            float mk = 0.2 + 0.8 * smoothstep(-1.0, 1.0, zn + (2.0 * {p9} - 1.0) * 1.5);
            float sf = smoothstep(0.22, 0.6, ring) * mk * {p7};
            float lt = l1;
            float t2 = th;
            for (int s = 0; s < 2; s++) {
                float ss = sw * (s == 0 ? 1.0 : 0.45);
                float rr = 0.326 * ring / ss;
                vec3 pp = vec3(cos(t2) * rr, sin(t2) * rr, lt / ss) + off + vec3(float(s) * 19.0);
                vec3 tg = vec3(-sin(t2), cos(t2), 0.0);
                float e = 0.2;
                float dz = blFbm(pp + vec3(0.0, 0.0, e), 2.0, 0.5, 2.0) - blFbm(pp - vec3(0.0, 0.0, e), 2.0, 0.5, 2.0);
                float da = blFbm(pp + tg * e, 2.0, 0.5, 2.0) - blFbm(pp - tg * e, 2.0, 0.5, 2.0);
                float am2 = sf * (s == 0 ? 1.0 : 0.5);
                lt += am2 * da / 0.06;
                t2 += am2 * (-dz / 0.06) * 6.2831853 / (2.048 * ring);
            }
            {o0} = clamp(lt, 0.0, 1.0);
            {o1} = t2 / 6.2831853 + 0.5;
}
