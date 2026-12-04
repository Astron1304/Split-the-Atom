#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;

uniform mat4 ProjMat;
uniform vec2 TargetSize;
uniform vec3 Center;
uniform float Scale;
uniform float Time;
uniform float Seed;
uniform float Intensity;
uniform vec3 CamForward;
uniform mat3 Frame;
uniform float PixelAngle;
uniform int Steps;
uniform float OuterRadius;
uniform int Vessel;
uniform vec3 VesselMin;
uniform vec3 VesselMax;
uniform float SurfaceY;
uniform int HasFluid;
uniform float ColumnLength;
uniform float PlumeHeight;
uniform int Detail;
uniform int Tracks;
uniform int Motes;
uniform int ColumnSteps;
uniform int PlumeSteps;
uniform int Octaves;
uniform float Radius;
uniform float Bevel;
uniform vec2 CoreSpan;
uniform vec3 LightOrigin;
uniform vec3 LightSize;
uniform float Ignition;

in vec3 vRel;

out vec4 fragColor;

const float PI = 3.14159265;
const float R_CORE = 1.7;
const vec3 STRETCH = vec3(1.0, 0.74, 1.0);
const int MAX_STEPS = 128;
const int TRACKS = 10;
const int MOTES = 80;
const int COLUMN_STEPS = 64;
const int PLUME_STEPS = 64;
const float TRACK_RUN = 0.3;
const float CAUSTIC_MEAN = 0.93;

const float CONE_ANGLE = 0.8517;
const float DISPERSION = 0.028;
const float SIN2_THETA_C = 0.434;

const vec3 K_CORE = vec3(0.16, 0.55, 1.90);
const vec3 K_HALO = vec3(0.06, 0.30, 1.35);
const vec3 K_VIOLET = vec3(0.38, 0.12, 1.30);
const vec3 K_CYAN = vec3(0.12, 0.85, 1.25);
const vec3 K_HOT = vec3(0.55, 1.00, 1.60);

const int MAX_RADIUS = 5;
const float ROD_SHEATH = 0.3;
const float ROD_HALO = 0.85;
const float REACTOR_GAIN = 0.8;
const float REACTOR_SPILL = 2.4;
const float REACTOR_HAZE = 0.1;
const float REACTOR_ACCENTS = 0.9;
const float ROD_GLOW_CAP = 1.0;
const float SCATTER_CAP = 0.4;
const float HAZE_CAP = 0.25;
const float SPILL_CAP = 0.6;
const float SURFACE_CAP = 0.4;
const float GLOW_CAP = 1.5;
const float FIELD_FALLOFF = 1.15;
const float CLOSE_DIM = 0.6;
const float CLOSE_RANGE = 6.0;

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float valueNoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash13(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash13(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash13(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash13(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash13(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash13(i + vec3(1.0, 1.0, 1.0));
    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),
               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    float norm = 0.0;
    for (int i = 0; i < 4; i++) {
        if (i >= Octaves) {
            break;
        }
        v += a * valueNoise(p);
        norm += a;
        p = p * 2.03 + vec3(3.1, 7.7, 1.9);
        a *= 0.5;
    }
    return v / norm;
}

vec3 unitVector(vec2 h) {
    float z = h.x * 2.0 - 1.0;
    float a = h.y * 2.0 * PI;
    float r = sqrt(max(0.0, 1.0 - z * z));
    return vec3(r * cos(a), z, r * sin(a));
}

vec2 ellipsoid(vec3 ro, vec3 rd, vec3 s, float r) {
    vec3 o = ro * s;
    vec3 d = rd * s;
    float a = dot(d, d);
    float b = dot(o, d);
    float c = dot(o, o) - r * r;
    float h = b * b - a * c;
    if (h < 0.0) {
        return vec2(1.0, -1.0);
    }
    h = sqrt(h);
    return vec2((-b - h) / a, (-b + h) / a);
}

float halo(vec3 ro, vec3 rd, vec3 s, float a, float R, float tMin, float tMax) {
    vec3 o = ro * s;
    vec3 d = rd * s;
    float A = dot(d, d);
    float B = dot(o, d);
    float C = dot(o, o);
    float h = B * B - A * (C - R * R);
    if (h <= 0.0) {
        return 0.0;
    }
    h = sqrt(h);
    float t0 = max((-B - h) / A, tMin);
    float t1 = min((-B + h) / A, tMax);
    if (t1 <= t0) {
        return 0.0;
    }
    float sA = sqrt(A);
    float m = B / A;
    float k = sqrt(max(a * a + C - B * m, 1e-6));
    float integral = (atan(sA * (t1 + m) / k) - atan(sA * (t0 + m) / k)) / (sA * k);
    return max(integral - (t1 - t0) / (a * a + R * R), 0.0);
}

float segmentGlow(vec3 ro, vec3 rd, vec3 a, vec3 b, float width, out float tRay, out float s) {
    vec3 ba = b - a;
    vec3 oa = ro - a;
    float baba = dot(ba, ba);
    float rdba = dot(rd, ba);
    float oard = dot(oa, rd);
    float oaba = dot(oa, ba);
    float denom = baba - rdba * rdba;
    s = denom > 1e-6 ? clamp((oaba - oard * rdba) / denom, 0.0, 1.0) : 0.0;
    tRay = max(s * rdba - oard, 0.0);
    vec3 diff = oa + rd * tRay - ba * s;
    float footprint = PixelAngle * tRay;
    float w2 = width * width + footprint * footprint;
    return exp(-dot(diff, diff) / w2) * width / sqrt(w2);
}

float pointGlow(vec3 ro, vec3 rd, vec3 p, float width, float tMin, float tMax) {
    vec3 op = p - ro;
    float t = dot(op, rd);
    if (t <= tMin || t > tMax) {
        return 0.0;
    }
    vec3 diff = op - rd * t;
    float footprint = PixelAngle * t;
    float w2 = width * width + footprint * footprint;
    float d2 = dot(diff, diff);
    float energy = width * width / w2;
    return (exp(-d2 / w2) + 0.1 * exp(-d2 / (w2 * 18.0))) * energy;
}

float coneShell(vec3 ro, vec3 rd, vec3 head, vec3 dir, float ang, float delta, float len, float tMin, float tMax,
        float phase) {
    float sa = sin(ang);
    float ca = cos(ang);
    float c2 = ca * ca;
    vec3 apex = head + dir * (delta / sa);
    vec3 ax = -dir;
    vec3 w0 = ro - apex;
    float dA = dot(rd, ax);
    float wA = dot(w0, ax);
    float qa = dA * dA - c2;
    float qb = 2.0 * (dA * wA - c2 * dot(rd, w0));
    float qc = wA * wA - c2 * dot(w0, w0);
    float disc = qb * qb - 4.0 * qa * qc;
    if (disc < 0.0 || abs(qa) < 1e-5) {
        return 0.0;
    }
    float sq = sqrt(disc);
    float uMax = len * SIN2_THETA_C * 1.4 + delta / sa;
    float sum = 0.0;
    for (int k = 0; k < 2; k++) {
        float t = (-qb + (k == 0 ? -sq : sq)) / (2.0 * qa);
        if (t <= tMin || t > tMax) {
            continue;
        }
        vec3 p = ro + rd * t;
        vec3 w = p - apex;
        float u = dot(w, ax);
        if (u <= 0.0 || u > uMax) {
            continue;
        }
        vec3 n = normalize(u * ax - c2 * w);
        float thickness = 1.0 / max(abs(dot(rd, n)), 0.22);
        float tail = 1.0 - smoothstep(uMax * 0.35, uMax, u);
        float tip = smoothstep(0.0, 0.06, u);
        float ripple = 0.62 + 0.38 * sin(u * 23.0 - Time * 9.0 + phase);
        float breakup = 0.55 + 0.9 * valueNoise(p * 3.1 + vec3(phase, Time * 0.4, 0.0));
        float edge = smoothstep(OuterRadius, OuterRadius * 0.6, length(p * STRETCH));
        float occlusion = smoothstep(0.0, 0.05, tMax - t);
        sum += thickness * tail * tip * ripple * breakup * edge * occlusion;
    }
    return sum * 0.035;
}

vec2 boxHit(vec3 ro, vec3 rd, vec3 bmin, vec3 bmax) {
    vec3 inv = 1.0 / (rd + vec3(equal(rd, vec3(0.0))) * 1e-7);
    vec3 ta = (bmin - ro) * inv;
    vec3 tb = (bmax - ro) * inv;
    vec3 tmin = min(ta, tb);
    vec3 tmax = max(ta, tb);
    return vec2(max(max(tmin.x, tmin.y), tmin.z), min(min(tmax.x, tmax.y), tmax.z));
}

float caustic(vec2 p, float t) {
    vec2 i = p;
    float c = 1.0;
    for (int n = 0; n < 5; n++) {
        float tn = t * (1.0 - 3.5 / float(n + 1));
        i = p + vec2(cos(tn - i.x) + sin(tn + i.y), sin(tn - i.y) + cos(tn + i.x));
        c += 1.0 / length(vec2(p.x / (sin(i.x + tn) / 0.005), p.y / (cos(i.y + tn) / 0.005)));
    }
    c /= 5.0;
    c = 1.17 - pow(c, 1.4);
    return clamp(pow(abs(c), 8.0), 0.0, 1.0);
}

float softCap(float x, float cap) {
    return cap * (1.0 - exp(-x / cap));
}

float columnLight(float y) {
    return exp(-abs(y) / ColumnLength);
}

float escapes(vec3 p) {
    vec3 d = p;
    vec2 hit = boxHit(vec3(0.0), d, VesselMin, VesselMax);
    float tExit = hit.y;
    if (tExit >= 1.0) {
        return 1.0;
    }
    vec3 exitPoint = d * tExit;
    return smoothstep(VesselMax.y - 0.04, VesselMax.y, exitPoint.y);
}

float openingMask(vec3 p, float spread) {
    vec2 c = (VesselMin.xz + VesselMax.xz) * 0.5;
    vec2 halfSize = (VesselMax.xz - VesselMin.xz) * 0.5;
    vec2 q = abs(p.xz - c) - halfSize;
    float outside = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
    return 1.0 - smoothstep(-0.25 * min(halfSize.x, halfSize.y), spread + 0.05, outside);
}

vec2 cellOf(vec2 xz) {
    return floor(xz + 0.5);
}

bool interiorCell(vec2 cell) {
    return max(abs(cell.x), abs(cell.y)) <= Radius + 0.01
        && abs(cell.x) + abs(cell.y) <= 2.0 * Radius - Bevel + 0.01;
}

float fluxAt(vec2 xz) {
    return texture(Sampler2, (xz + Radius + 0.5) / (2.0 * Radius + 1.0)).r;
}

vec4 cellData(vec2 cell) {
    return texelFetch(Sampler2, ivec2(cell + Radius), 0);
}

float fieldAt(vec3 p) {
    vec3 g = p - LightOrigin;
    if (any(lessThan(g, vec3(0.0))) || any(greaterThanEqual(g, LightSize))) {
        return 0.0;
    }
    float fy = g.y - 0.5;
    float y0 = clamp(floor(fy), 0.0, LightSize.y - 1.0);
    float y1 = min(y0 + 1.0, LightSize.y - 1.0);
    float t = clamp(fy - y0, 0.0, 1.0);
    float x = clamp(g.x, 0.5, LightSize.x - 0.5);
    float width = LightSize.x * LightSize.y;
    float v = g.z / LightSize.z;
    float a = texture(Sampler3, vec2((y0 * LightSize.x + x) / width, v)).r;
    float b = texture(Sampler3, vec2((y1 * LightSize.x + x) / width, v)).r;
    return pow(mix(a, b, t), FIELD_FALLOFF);
}

bool runningColumn(vec2 cell, out vec4 data) {
    data = vec4(0.0);
    if (!interiorCell(cell)) {
        return false;
    }
    data = cellData(cell);
    data.a = min(data.a, SurfaceY);
    return data.g > 0.0 && data.a > data.b;
}

float coreProfile(float y) {
    float below = max(CoreSpan.x - y, 0.0);
    float above = max(y - CoreSpan.y, 0.0);
    return exp(-below * 1.8 - above / ColumnLength);
}

bool onWaterFace(vec3 q, float eps) {
    if (q.y > SurfaceY + eps || q.y < VesselMin.y - eps) {
        return false;
    }
    vec2 cell = cellOf(q.xz);
    vec2 f = q.xz - cell;
    bool inside = interiorCell(cell);
    if (inside && abs(q.y - SurfaceY) < eps) {
        return true;
    }
    for (int k = 0; k < 4; k++) {
        vec2 dir = k == 0 ? vec2(1.0, 0.0) : k == 1 ? vec2(-1.0, 0.0) : k == 2 ? vec2(0.0, 1.0) : vec2(0.0, -1.0);
        if (0.5 - dot(f, dir) < eps && inside != interiorCell(cell + dir)) {
            return true;
        }
    }
    return false;
}

float stillShimmer(vec3 p) {
    vec3 q = p * 1.13 + vec3(17.3, 4.1, 9.7);
    float a = Detail > 0 ? fbm(p + Seed) : valueNoise(p + Seed);
    float b = Detail > 0 ? fbm(q + Seed) : valueNoise(q + Seed);
    return mix(a, b, 0.5 + 0.5 * sin(Time * 0.35 + Seed));
}

vec3 cherenkovColor(float light) {
    float t = 1.0 - exp(-light * 1.4);
    vec3 hue = mix(vec3(0.06, 0.16, 0.85), vec3(0.12, 0.48, 1.0), smoothstep(0.0, 0.45, t));
    hue = mix(hue, vec3(0.72, 0.94, 1.0), smoothstep(0.55, 1.0, t));
    return hue * light;
}

float ignitionSurge() {
    if (Ignition > 30.0) {
        return 0.0;
    }
    float t = max(Ignition, 0.0);
    return 7.0 * exp(-t / 0.12) + 1.6 * exp(-t / 1.1);
}

float ignitionFront(float distance) {
    if (Ignition > 30.0) {
        return 0.0;
    }
    float t = max(Ignition, 0.0);
    float radius = t * 9.0;
    float x = (distance - radius) / (0.5 + 0.25 * radius);
    return 3.5 * exp(-x * x) * exp(-t / 1.0);
}

float rodsLit() {
    return Ignition > 30.0 ? 1.0 : smoothstep(0.0, 0.35, Ignition);
}

vec3 coreCenter() {
    return vec3(0.0, (CoreSpan.x + CoreSpan.y) * 0.5, 0.0);
}

float reactorVolume(vec3 ro, vec3 rd, float tA, float tB, float ign, out vec3 accents) {
    accents = vec3(0.0);
    float surge = ignitionSurge();
    float lit = rodsLit();

    float dt = (tB - tA) / float(Steps);
    float scattered = 0.0;
    float front = 0.0;
    for (int i = 0; i < MAX_STEPS; i++) {
        if (i >= Steps) {
            break;
        }
        vec3 p = ro + rd * (tA + (float(i) + ign) * dt);
        if (!interiorCell(cellOf(p.xz))) {
            continue;
        }
        float light = fluxAt(p.xz) * coreProfile(p.y);
        front += ignitionFront(length(p - coreCenter())) * (0.35 + light) * dt;
        if (light < 1e-4) {
            continue;
        }
        scattered += light * (0.85 + 0.3 * stillShimmer(p * 0.8)) * dt;
    }
    float glow = softCap(scattered * 0.55, SCATTER_CAP) * (1.0 + surge) + front;

    float rods = 0.0;
    for (int dz = -MAX_RADIUS; dz <= MAX_RADIUS; dz++) {
        for (int dx = -MAX_RADIUS; dx <= MAX_RADIUS; dx++) {
            vec2 cell = vec2(float(dx), float(dz));
            vec4 c;
            if (!runningColumn(cell, c)) {
                continue;
            }
            vec3 a = vec3(cell.x, c.b, cell.y);
            vec3 b = vec3(cell.x, mix(c.b, c.a, lit), cell.y);
            float tRay;
            float s;
            float sheath = segmentGlow(ro, rd, a, b, ROD_SHEATH, tRay, s);
            float seen = smoothstep(-0.45, 0.0, tB - tRay) * step(tA - 0.6, tRay);
            float haloRay;
            float haloS;
            float halo = segmentGlow(ro, rd, a, b, ROD_HALO, haloRay, haloS);
            float haloSeen = smoothstep(-0.45, 0.0, tB - haloRay) * step(tA - 1.0, haloRay);
            float shimmer = 0.92 + 0.16 * stillShimmer(vec3(cell * 3.1, (c.b + s * (c.a - c.b)) * 2.3));
            rods += (sheath * 1.1 * seen + halo * 0.35 * haloSeen) * shimmer * c.g;
        }
    }
    glow += softCap(rods, ROD_GLOW_CAP) * (1.0 + surge);

    for (int i = 0; i < TRACKS; i++) {
        if (i >= Tracks) {
            break;
        }
        float fi = float(i);
        float period = 2.1 + 1.7 * hash11(fi * 7.13 + Seed);
        float cycle = Time / period + hash11(fi * 3.71 + Seed * 1.3);
        float epoch = floor(cycle);
        float f = fract(cycle);
        float env = smoothstep(0.0, 0.03, f) * pow(1.0 - smoothstep(TRACK_RUN * 0.5, 1.0, f), 1.6);
        if (env < 0.002) {
            continue;
        }
        vec2 cell = vec2(0.0);
        vec4 c = vec4(0.0);
        bool found = false;
        for (int tries = 0; tries < 6 && !found; tries++) {
            vec3 hc = hash33(vec3(fi * 13.0 + float(tries) * 5.1, epoch * 0.73 + Seed, 7.0));
            cell = floor(hc.xy * (2.0 * Radius + 1.0)) - Radius;
            found = runningColumn(cell, c);
        }
        if (!found) {
            continue;
        }
        vec3 h = hash33(vec3(fi * 17.0 + Seed, epoch, fi * 3.0 - Seed));
        vec3 h2 = hash33(vec3(epoch * 1.7, fi * 5.3 + Seed, 11.0));
        vec3 dir = unitVector(h.xy);
        vec3 start = vec3(cell.x + (h2.x - 0.5) * 0.45, mix(c.b, c.a, h2.y), cell.y + (h2.z - 0.5) * 0.45);
        float len = 0.5 + 0.9 * h.z;
        float g = clamp(f / TRACK_RUN, 0.0, 1.0);
        float travel = len * (1.0 - (1.0 - g) * (1.0 - g));
        vec3 head = start + dir * travel;
        float strength = min(c.g, 2.0) * (1.0 + 0.5 * surge);

        float streak = 1.0 - smoothstep(TRACK_RUN, TRACK_RUN + 0.2, f);
        if (streak > 0.0 && travel > 1e-3) {
            float tRay;
            float s;
            float line = segmentGlow(ro, rd, start, head, 0.011, tRay, s);
            float inside = step(tA, tRay) * smoothstep(0.0, 0.04, tB - tRay);
            accents += K_HOT * line * mix(0.12, 1.0, s * s) * streak * env * inside * 2.4 * strength;
            accents += K_HOT * pointGlow(ro, rd, head, 0.035, tA, tB) * streak * env * 1.6 * strength;
        }

        float delta = max(0.0, f - TRACK_RUN) * period * 0.85;
        accents += K_CYAN * coneShell(ro, rd, head, dir, CONE_ANGLE - DISPERSION, delta, travel, tA, tB, fi)
                * env * 0.85 * strength;
        accents += K_VIOLET * coneShell(ro, rd, head, dir, CONE_ANGLE + DISPERSION, delta, travel, tA, tB, fi + 1.7)
                * env * 0.7 * strength;
    }

    for (int j = 0; j < MOTES; j++) {
        if (j >= Motes) {
            break;
        }
        float fj = float(j);
        vec3 hj = hash33(vec3(fj, Seed, fj * 0.37 + 1.0));
        float cycle = Time * (0.12 + 0.22 * hj.x) / max(SurfaceY, 1.0) + hj.y;
        float ph = fract(cycle);
        vec2 cell = vec2(0.0);
        vec4 c = vec4(0.0);
        bool found = false;
        for (int tries = 0; tries < 3 && !found; tries++) {
            vec3 hb = hash33(vec3(fj * 1.31 + float(tries) * 9.7, floor(cycle), Seed + 4.0));
            cell = floor(hb.xy * (2.0 * Radius + 1.0)) - Radius;
            found = runningColumn(cell, c);
        }
        if (found) {
            vec3 pos = vec3(cell.x + (hj.z - 0.5) * 0.8, mix(c.b, SurfaceY, ph),
                    cell.y + (fract(hj.z * 7.3) - 0.5) * 0.8);
            pos.xz += 0.18 * vec2(sin(Time * (0.5 + hj.z) + fj), cos(Time * (0.43 + 0.6 * hj.x) + fj * 1.7));
            float life = sin(PI * ph);
            life *= life;
            float twinkle = 0.6 + 0.4 * sin(Time * (1.3 + 2.1 * hj.z) + fj * 2.3);
            accents += K_HOT * pointGlow(ro, rd, pos, 0.014, tA, tB) * life * fluxAt(pos.xz) * coreProfile(pos.y)
                    * twinkle * 2.2;
        }

        float sparkCycle = Time / (0.4 + 0.6 * hj.z) + hj.x * 3.0;
        float sf = fract(sparkCycle);
        float flash = smoothstep(0.0, 0.02, sf) * exp(-sf * 16.0);
        vec3 hs = hash33(vec3(fj * 2.7, floor(sparkCycle), Seed + 9.0));
        vec2 sparkCell = floor(hs.xy * (2.0 * Radius + 1.0)) - Radius;
        vec4 sc;
        if (flash > 0.01 && runningColumn(sparkCell, sc)) {
            float angle = hs.z * 2.0 * PI;
            float reach = 0.3 + 0.25 * fract(hs.z * 13.1);
            vec3 spark = vec3(sparkCell.x + cos(angle) * reach, mix(sc.b, sc.a, fract(hs.x * 7.7)),
                    sparkCell.y + sin(angle) * reach);
            glow += pointGlow(ro, rd, spark, 0.02, tA, tB) * flash * 3.0 * min(sc.g, 2.0);
        }
    }
    return glow;
}

void coreSample(vec3 p, out float body, out float filament, out float sigma) {
    vec3 q = p * STRETCH;
    float r2 = dot(q, q);
    float fade = smoothstep(R_CORE * R_CORE, R_CORE * R_CORE * 0.5, r2);
    float envelope = exp(-r2 * 1.15) * fade;
    float wide = exp(-r2 * 0.6) * fade;
    if (wide < 0.004) {
        body = 0.0;
        filament = 0.0;
        sigma = 0.0;
        return;
    }
    vec3 warp = vec3(0.0);
    if (Detail > 0) {
        vec3 w = p * 1.35 + vec3(Seed, Seed * 0.7 - Time * 0.21, -Seed);
        warp = vec3(valueNoise(w), valueNoise(w + vec3(5.2, 1.3, 8.1)), valueNoise(w + vec3(2.7, 9.4, 3.3))) - 0.5;
    }
    float cloud = fbm(p * 2.3 + warp * 1.3 + vec3(0.0, -Time * 0.42, Time * 0.03));
    cloud = smoothstep(0.22, 0.88, cloud);
    vec3 f = vec3(p.x * 3.0, p.y * 1.05 - Time * 0.55, p.z * 3.0) + warp * 1.7;
    float s1 = 1.0 - abs(valueNoise(f) * 2.0 - 1.0);
    float s2 = 1.0 - abs(valueNoise(f * vec3(1.6, 1.25, 1.6) + vec3(7.1, 3.0, 1.7)) * 2.0 - 1.0);
    s1 *= s1;
    s1 *= s1;
    s1 *= s1;
    s2 *= s2;
    s2 *= s2;
    body = envelope * (0.3 + 1.8 * cloud * cloud);
    filament = wide * s1 * s2 * (0.6 + 0.8 * cloud);
    sigma = 0.6 * envelope * cloud;
}

void main() {
    vec3 view = normalize(vRel);
    vec3 rd = Frame * view;
    vec3 ro = -Center / Scale;

    vec2 uv = gl_FragCoord.xy / TargetSize;
    float depth = texture(Sampler0, uv).r;
    bool hasScene = depth < 1.0;
    float tScene = 1e6;
    vec3 surface = vec3(0.0);
    if (hasScene) {
        float ndc = depth * 2.0 - 1.0;
        float viewZ = abs(ProjMat[3][2] / (ndc + ProjMat[2][2]));
        tScene = viewZ / max(dot(view, CamForward), 1e-3) / Scale;
        surface = rd * tScene;
    }

    bool vessel = Vessel >= 1;
    bool reactor = Vessel == 2;
    bool water = vessel && HasFluid == 1;
    bool underFluid = false;
    if (reactor && water && hasScene && onWaterFace(ro + surface, 0.03 + 0.003 * tScene)) {
        tScene = boxHit(ro, rd, VesselMin, vec3(VesselMax.x, SurfaceY, VesselMax.z)).y;
        surface = rd * tScene;
        underFluid = true;
    } else if (!reactor && water && hasScene && rd.y < -1e-4) {
        float tp = (SurfaceY - ro.y) / rd.y;
        vec3 sp = ro + rd * tp;
        vec2 slack = vec2(0.05);
        bool inOpening = all(greaterThan(sp.xz, VesselMin.xz - slack)) && all(lessThan(sp.xz, VesselMax.xz + slack));
        if (tp > 0.0 && inOpening && abs(tScene - tp) < 0.03 + 0.01 * tp) {
            tScene = boxHit(ro, rd, VesselMin, VesselMax).y;
            surface = rd * tScene;
            underFluid = true;
        }
    }

    vec3 dpx = dFdx(surface);
    vec3 dpy = dFdy(surface);

    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float flicker = reactor ? 1.0 + 0.02 * (valueNoise(vec3(Time * 0.2, Seed, 0.5)) - 0.5)
            : 1.0 + 0.06 * sin(Time * 1.73 + Seed) + 0.04 * sin(Time * 3.07 + Seed * 2.1)
            + 0.09 * (valueNoise(vec3(Time * 0.8, Seed, 0.5)) - 0.5);

    float tA;
    float tB;
    if (vessel) {
        vec3 top = VesselMax;
        if (water) {
            top.y = min(top.y, SurfaceY);
        }
        vec2 hit = boxHit(ro, rd, VesselMin, top);
        tA = max(hit.x, 0.0);
        tB = min(hit.y, tScene);
    } else {
        vec2 outer = ellipsoid(ro, rd, vec3(1.0), OuterRadius);
        tA = max(outer.x, 0.0);
        tB = min(outer.y, tScene);
    }

    vec3 E = vec3(0.0);
    float glow = 0.0;
    vec3 accents = vec3(0.0);
    float surge = reactor ? ignitionSurge() : 0.0;

    if (tB > tA && reactor) {
        glow += reactorVolume(ro, rd, tA, tB, ign, accents);
    } else if (tB > tA) {
        E += K_HALO * halo(ro, rd, vec3(1.0, 0.86, 1.0), 1.25, OuterRadius, tA, tB) * 0.30;
        E += K_CORE * halo(ro, rd, STRETCH, 0.32, OuterRadius, tA, tB) * 0.11;
        E += K_HOT * halo(ro, rd, STRETCH, 0.11, 1.4, tA, tB) * 0.024 * flicker;

        vec2 core = ellipsoid(ro, rd, STRETCH, R_CORE);
        float t0 = max(core.x, tA);
        float t1 = min(core.y, tB);
        if (t1 > t0) {
            float dt = (t1 - t0) / float(Steps);
            float transmittance = 1.0;
            float bodyLight = 0.0;
            float filamentLight = 0.0;
            for (int i = 0; i < MAX_STEPS; i++) {
                if (i >= Steps || transmittance < 0.005) {
                    break;
                }
                vec3 p = ro + rd * (t0 + (float(i) + ign) * dt);
                float body;
                float filament;
                float sigma;
                coreSample(p, body, filament, sigma);
                bodyLight += transmittance * body * dt;
                filamentLight += transmittance * filament * dt;
                transmittance *= exp(-sigma * dt);
            }
            E += K_CORE * bodyLight * 1.15;
            E += K_CYAN * filamentLight * 2.1 + K_HOT * filamentLight * 1.4;
        }

        if (vessel) {
            float dt = (tB - tA) / float(ColumnSteps);
            float column = 0.0;
            float shafts = 0.0;
            for (int i = 0; i < COLUMN_STEPS; i++) {
                if (i >= ColumnSteps) {
                    break;
                }
                vec3 p = ro + rd * (tA + (float(i) + ign) * dt);
                vec3 q = p * STRETCH;
                float near = 1.0 / (1.0 + dot(q.xz, q.xz) * 0.35);
                float light = columnLight(p.y) * (0.45 + 0.55 * near);
                float churn = 0.65 + 0.7 * fbm(vec3(p.x * 1.1, p.y * 0.55 - Time * 0.22, p.z * 1.1) + Seed);
                float ray = valueNoise(vec3(p.x * 2.6 + Seed, p.y * 0.18 - Time * 0.12, p.z * 2.6));
                ray = smoothstep(0.55, 0.95, ray) * near;
                column += light * churn * dt;
                shafts += light * ray * dt;
            }
            float strength = water ? 1.0 : 0.3;
            E += K_HALO * column * 0.5 * strength + K_CYAN * shafts * 0.8 * strength;
        }

        for (int k = 0; k < 3; k++) {
            if (Detail == 0) {
                break;
            }
            float ph = fract(Time / 3.4 + float(k) / 3.0 + Seed * 0.13);
            float radius = mix(0.35, 3.9, ph);
            float amp = smoothstep(0.0, 0.12, ph) * (1.0 - ph) * (1.0 - ph);
            vec2 hit = ellipsoid(ro, rd, STRETCH, radius);
            for (int j = 0; j < 2; j++) {
                float t = j == 0 ? hit.x : hit.y;
                if (hit.y < hit.x || t <= tA || t > tB) {
                    continue;
                }
                vec3 p = ro + rd * t;
                vec3 n = normalize(p * STRETCH * STRETCH);
                float thickness = 0.05 / max(abs(dot(rd, n)), 0.3);
                float patches = smoothstep(0.45, 0.8, valueNoise(p * 1.7 + vec3(float(k) * 7.0, -Time * 0.3, Seed)));
                E += K_CYAN * amp * thickness * patches * smoothstep(0.0, 0.05, tB - t) * 0.35;
            }
        }

        for (int i = 0; i < TRACKS; i++) {
            if (i >= Tracks) {
                break;
            }
            float fi = float(i);
            float period = 2.1 + 1.7 * hash11(fi * 7.13 + Seed);
            float cycle = Time / period + hash11(fi * 3.71 + Seed * 1.3);
            float epoch = floor(cycle);
            float f = fract(cycle);
            float env = smoothstep(0.0, 0.03, f) * pow(1.0 - smoothstep(TRACK_RUN * 0.5, 1.0, f), 1.6);
            if (env < 0.002) {
                continue;
            }
            vec3 h = hash33(vec3(fi * 17.0 + Seed, epoch, fi * 3.0 - Seed));
            vec3 h2 = hash33(vec3(epoch * 1.7, fi * 5.3 + Seed, 11.0));
            vec3 dir = unitVector(h.xy);
            vec3 start = unitVector(h2.xy) * pow(h2.z, 0.6) * 0.6 / STRETCH;
            float len = 1.3 + 1.6 * h.z;
            float g = clamp(f / TRACK_RUN, 0.0, 1.0);
            float travel = len * (1.0 - (1.0 - g) * (1.0 - g));
            vec3 head = start + dir * travel;

            float streak = 1.0 - smoothstep(TRACK_RUN, TRACK_RUN + 0.2, f);
            if (streak > 0.0 && travel > 1e-3) {
                float tRay;
                float s;
                float line = segmentGlow(ro, rd, start, head, 0.011, tRay, s);
                float inside = step(tA, tRay) * smoothstep(0.0, 0.04, tB - tRay);
                E += K_HOT * line * mix(0.12, 1.0, s * s) * streak * env * inside * 2.4;
                E += K_HOT * pointGlow(ro, rd, head, 0.035, tA, tB) * streak * env * 1.6;
            }

            float delta = max(0.0, f - TRACK_RUN) * period * 0.85;
            E += K_CYAN * coneShell(ro, rd, head, dir, CONE_ANGLE - DISPERSION, delta, travel, tA, tB, fi)
                    * env * 0.85;
            E += K_VIOLET * coneShell(ro, rd, head, dir, CONE_ANGLE + DISPERSION, delta, travel, tA, tB, fi + 1.7)
                    * env * 0.7;
        }

        float floorY = vessel ? VesselMin.y : -2.1;
        float ceilY = vessel ? (water ? SurfaceY : VesselMax.y) : 2.1;
        for (int j = 0; j < MOTES; j++) {
            if (j >= Motes) {
                break;
            }
            float fj = float(j);
            vec3 hj = hash33(vec3(fj, Seed, fj * 0.37 + 1.0));
            float cycle = Time * (0.12 + 0.22 * hj.x) / max(ceilY - floorY, 1.0) + hj.y;
            float ph = fract(cycle);
            vec3 hb = hash33(vec3(fj * 1.31, floor(cycle), Seed + 4.0));
            vec3 pos;
            if (vessel) {
                pos = vec3(mix(VesselMin.x, VesselMax.x, hb.x), mix(floorY, ceilY, ph), mix(VesselMin.z, VesselMax.z, hb.y));
            } else {
                vec3 base = unitVector(hb.xy) * pow(hb.z, 0.45);
                pos = vec3(base.x * 2.3, mix(floorY, ceilY, ph), base.z * 2.3);
            }
            pos.xz += 0.22 * vec2(sin(Time * (0.5 + hj.z) + fj), cos(Time * (0.43 + 0.6 * hj.x) + fj * 1.7));
            float life = sin(PI * ph);
            life *= life;
            vec3 lq = pos * STRETCH;
            float lit = vessel ? max(exp(-dot(lq, lq) * 0.3), columnLight(pos.y) * 0.5) : exp(-dot(lq, lq) * 0.3);
            float twinkle = 0.6 + 0.4 * sin(Time * (1.3 + 2.1 * hj.z) + fj * 2.3);
            E += K_HOT * pointGlow(ro, rd, pos, 0.014, tA, tB) * life * lit * twinkle * 2.2;
        }
    }

    float surfaceLight = 0.0;
    float topLight = exp(-max(SurfaceY - CoreSpan.y, 0.0) / ColumnLength);
    if (vessel) {
        float baseY = water ? SurfaceY : VesselMax.y;
        surfaceLight = reactor ? topLight : columnLight(baseY);
        if (water) {
            float t = (SurfaceY - ro.y) / rd.y;
            if (abs(rd.y) > 1e-4 && t > 0.0 && t < tScene) {
                vec3 p = ro + rd * t;
                float footprint = reactor ? (interiorCell(cellOf(p.xz)) ? fluxAt(p.xz) : 0.0)
                        : openingMask(p, 0.0) * step(VesselMin.x, p.x) * step(p.x, VesselMax.x)
                                * step(VesselMin.z, p.z) * step(p.z, VesselMax.z);
                if (footprint > 0.0) {
                    float flow = reactor ? 0.12 : 1.0;
                    float c = Detail > 0 ? caustic(p.xz * 2.2 + Seed, Time * 0.55 * flow) : CAUSTIC_MEAN;
                    float c2 = Detail > 1 ? caustic(p.xz * 3.7 - Seed * 0.5 + 3.1, Time * 0.4 * flow + 1.7)
                            : CAUSTIC_MEAN;
                    float grazing = 1.0 / max(abs(rd.y), 0.25);
                    if (reactor) {
                        glow += softCap((0.75 + 0.3 * c + 0.2 * c2) * surfaceLight * grazing * 0.3 * footprint,
                                SURFACE_CAP) * (1.0 + surge);
                    } else {
                        E += (K_CYAN * (0.35 + 1.6 * c + 0.9 * c2) + K_HALO * 0.8) * surfaceLight * grazing * 0.16;
                    }
                }
            }
        }

        if (reactor) {
            vec2 hit = boxHit(ro, rd, LightOrigin, LightOrigin + LightSize);
            float h0 = max(hit.x, 0.0);
            float h1 = min(hit.y, tScene);
            if (h1 > h0) {
                float dt = (h1 - h0) / float(PlumeSteps);
                float haze = 0.0;
                float hazeFront = 0.0;
                for (int i = 0; i < PLUME_STEPS; i++) {
                    if (i >= PlumeSteps) {
                        break;
                    }
                    vec3 p = ro + rd * (h0 + (float(i) + ign) * dt);
                    if (water && p.y < SurfaceY && p.y > VesselMin.y && interiorCell(cellOf(p.xz))) {
                        continue;
                    }
                    float light = fieldAt(p);
                    if (light < 1e-3) {
                        continue;
                    }
                    haze += light * (0.8 + 0.4 * stillShimmer(p * 0.6)) * dt;
                    hazeFront += light * ignitionFront(length(p - coreCenter())) * 6.0 * dt;
                }
                glow += softCap(haze * REACTOR_HAZE, HAZE_CAP) * (1.0 + 4.0 * surge) + hazeFront * REACTOR_HAZE;
            }
        }

        float plumeTop = VesselMax.y + PlumeHeight;
        float spreadMax = PlumeHeight * 0.45;
        vec3 pmin = vec3(VesselMin.x - spreadMax, baseY, VesselMin.z - spreadMax);
        vec3 pmax = vec3(VesselMax.x + spreadMax, plumeTop, VesselMax.z + spreadMax);
        vec2 hit = boxHit(ro, rd, pmin, pmax);
        float p0 = max(hit.x, 0.0);
        float p1 = min(hit.y, tScene);
        if (p1 > p0 && !reactor) {
            float dt = (p1 - p0) / float(PlumeSteps);
            float plume = 0.0;
            float wisps = 0.0;
            for (int i = 0; i < PLUME_STEPS; i++) {
                if (i >= PlumeSteps) {
                    break;
                }
                vec3 p = ro + rd * (p0 + (float(i) + ign) * dt);
                float above = max(p.y - VesselMax.y, 0.0);
                float rise = (p.y - baseY) / max(plumeTop - baseY, 1e-3);
                float mask = openingMask(p, above * 0.45);
                if (mask <= 0.0) {
                    continue;
                }
                float fade = exp(-rise * 2.4) * smoothstep(1.0, 0.65, rise);
                fade *= p.y < VesselMax.y ? 1.6 : 1.0;
                vec3 w = vec3(p.x * 0.9, p.y * 0.45 - Time * 0.35, p.z * 0.9) + Seed;
                float haze = Detail > 0 ? fbm(w + vec3(0.0, 0.0, fbm(w * 1.7) * 1.3)) : fbm(w);
                float streak = valueNoise(vec3(p.x * 3.2 + Seed, p.y * 0.25 - Time * 0.5, p.z * 3.2));
                plume += mask * fade * (0.35 + 0.9 * haze) * dt;
                wisps += mask * fade * smoothstep(0.6, 0.95, streak) * haze * dt;
            }
            E += (K_HALO * plume * 1.4 + K_CYAN * wisps * 2.2) * surfaceLight;
        }
    }

    if (reactor) {
        glow = softCap(glow, GLOW_CAP * (1.0 + surge));
        E = cherenkovColor(glow * Intensity * flicker * REACTOR_GAIN) + accents * Intensity * REACTOR_ACCENTS;
    } else {
        E *= Intensity * flicker;
    }

    if (hasScene && !(reactor && underFluid)) {
        vec3 n = cross(dpx, dpy);
        float len2 = dot(n, n);
        if (len2 > 1e-12) {
            n *= inversesqrt(len2);
            if (dot(n, rd) > 0.0) {
                n = -n;
            }
            vec3 p = ro + surface;
            vec3 q = p * STRETCH;
            float atten = max(1.0 / (dot(q, q) + 0.7) - 1.0 / (OuterRadius * OuterRadius + 0.7), 0.0);
            float lambert = max(dot(n, normalize(-p)), 0.0);
            float light = atten * lambert;
            if (vessel) {
                vec3 inset = vec3(0.06);
                bool inside = all(greaterThan(p, VesselMin - inset)) && all(lessThan(p, VesselMax + inset));
                if (reactor) {
                    inside = inside && interiorCell(cellOf(p.xz)) && p.y <= SurfaceY + 0.06;
                    light = 0.0;
                }
                if (inside) {
                    float shimmer = reactor ? 0.85 + 0.3 * (Detail > 0
                            ? caustic(p.xz * 1.6 + p.y * 0.7 + Seed, Time * 0.06) : CAUSTIC_MEAN)
                            : 0.7 + 0.6 * (Detail > 0 ? caustic(p.xz * 1.6 + p.y * 0.7 + Seed, Time * 0.45)
                                    : CAUSTIC_MEAN);
                    light += (reactor ? fluxAt(p.xz) * coreProfile(p.y) * (1.0 + surge) : columnLight(p.y))
                            * 0.65 * shimmer;
                } else if (reactor) {
                    vec3 toCore = normalize(vec3(0.0, (CoreSpan.x + CoreSpan.y) * 0.5, 0.0) - p);
                    float facing = 0.35 + 1.3 * max(dot(n, toCore), 0.0);
                    light = softCap(fieldAt(p + n * 0.45) * REACTOR_SPILL * facing, SPILL_CAP) * (1.0 + surge)
                            + fieldAt(p + n * 0.45) * ignitionFront(length(p - coreCenter())) * 4.0;
                } else {
                    light *= escapes(p);
                    float above = p.y - VesselMax.y;
                    float rimGlow = openingMask(p, max(above, 0.0) * 0.45 + 0.6)
                            * exp(-max(above, 0.0) / max(PlumeHeight * 0.5, 0.1)) * step(-0.1, above);
                    light += surfaceLight * rimGlow * 0.4;
                }
            }
            vec3 scene = underFluid ? vec3(0.09, 0.1, 0.12) : texture(Sampler1, uv).rgb;
            vec3 albedo = 0.3 + 0.7 * sqrt(scene);
            vec3 spill = reactor ? albedo * cherenkovColor(light * 1.7 * Intensity * flicker * REACTOR_GAIN)
                    : albedo * vec3(0.16, 0.5, 1.0) * light * 1.7 * Intensity * flicker;
            E += -log(1.0 - min(spill, vec3(0.95)));
        }
    }

    vec3 nearest = vessel ? clamp(ro, VesselMin, VesselMax) : vec3(0.0);
    float camDist = vessel ? length(ro - nearest) * Scale : max(length(ro) - R_CORE, 0.0) * Scale;
    E *= mix(CLOSE_DIM, 1.0, smoothstep(0.0, CLOSE_RANGE, camDist));

    if (max(E.r, max(E.g, E.b)) <= 0.0) {
        discard;
    }
    fragColor = vec4(E, 0.0);
}
