
uniform vec3 Burst;
uniform float Scale;
uniform float GroundQ;
uniform float Tau;
uniform float Seconds;
uniform float Seed;
uniform vec3 LightDir;
uniform vec3 LightColor;
uniform vec3 SkyColor;
uniform vec2 Wind;
uniform sampler3D NoiseVol;
uniform sampler3D LightVol;
uniform vec3 GridMin;
uniform vec3 GridMax;

const float PI = 3.14159265;
const float G = 1.7;
const float BILLOW_TILE = 10.0;
const float MEDIUM_TILE = 4.2;
const float DETAIL_TILE = 1.9;

struct Cloud {
    float ground;
    float fireball;
    float fireballW;
    float H;
    float Rm;
    float rm;
    float squash;
    float capDensity;
    float stemTop;
    float stemR;
    float stemDensity;
    float stemFade;
    float surgeR;
    float surgeTube;
    float surgeDensity;
    float surgeFade;
    float wilsonR;
    float wilsonDensity;
    vec4 sheetY;
    vec4 sheetR;
    vec4 sheetT;
    vec4 sheetDensity;
    float coreT;
    float fade;
    float rollA;
    float rollB;
    float rollBlend;
    vec3 rollOffA;
    vec3 rollOffB;
    vec2 lean;
    float bound;
};

float saturate(float x) {
    return clamp(x, 0.0, 1.0);
}

float remap(float v, float lo, float hi, float toLo, float toHi) {
    return toLo + (v - lo) / (hi - lo) * (toHi - toLo);
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

vec3 hash31(float p) {
    vec3 p3 = fract(vec3(p) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xxy + p3.yzz) * p3.zyx);
}

float smin(float a, float b, float k) {
    float h = saturate(0.5 + 0.5 * (b - a) / k);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float coreTemperature(float tau) {
    return 300.0 + 12000.0 * exp(-tau / 0.07) + 5200.0 * exp(-tau / 0.9) + 2600.0 * exp(-tau / 9.0)
            + 700.0 * exp(-tau / 28.0);
}

vec3 blackbody(float kelvin) {
    vec3 lambda = vec3(0.610, 0.550, 0.465);
    vec3 b = 1.0 / (pow(lambda, vec3(5.0)) * (exp(14388.0 / (lambda * max(kelvin, 300.0))) - 1.0));
    return b / max(max(b.r, b.g), max(b.b, 1e-30));
}

float glow(float kelvin) {
    if (kelvin < 700.0) {
        return 0.0;
    }
    return pow(kelvin / 6000.0, 3.2) * (1.0 - exp(-(kelvin - 700.0) / 150.0));
}

Cloud cloudAt(float tau) {
    Cloud c;
    c.ground = GroundQ;
    float height = -GroundQ;
    float surface = 1.0 - smoothstep(4.0, 12.0, height);
    float dusty = 1.0 - smoothstep(10.0, 45.0, height);

    c.fireball = 7.0 * pow(1.0 - exp(-tau / 0.11), 0.42);
    c.fireballW = 1.0 - smoothstep(0.9, 6.0, tau);
    float rise = 25.0 * G * (1.0 - exp(-pow(tau / 16.0, 1.4)));
    c.H = rise + surface * 1.2 * smoothstep(0.3, 3.0, tau);

    float spread = max(tau - 34.0, 0.0);
    c.Rm = mix(2.0, (3.0 + 6.8 * (1.0 - exp(-tau / 13.0))) * G, smoothstep(0.6, 6.0, tau)) + 0.08 * G * spread;
    c.rm = mix(c.fireball * 0.85, (4.3 + 2.7 * (1.0 - exp(-tau / 11.0))) * G, smoothstep(0.6, 6.0, tau))
            + 0.015 * G * spread;
    c.squash = 1.0 - 0.18 * smoothstep(4.0, 30.0, tau) - 0.25 * smoothstep(30.0, 150.0, tau);

    c.fade = 1.0 - smoothstep(70.0, 150.0, tau);
    c.capDensity = c.fade;
    c.coreT = coreTemperature(tau);

    float capBottom = c.H - c.rm * 0.75 * c.squash;
    c.stemTop = c.ground + (capBottom + c.rm * 0.5 - c.ground) * smoothstep(0.8, 7.5 + height * 0.15, tau);
    c.stemR = (0.55 + 2.3 * (1.0 - exp(-tau / 9.0))) * G * mix(0.55, 1.0, dusty) + 0.012 * G * spread;
    c.stemFade = 1.0 - smoothstep(55.0, 140.0, tau);
    c.stemDensity = smoothstep(0.8, 3.0, tau) * mix(0.25, 0.85, dusty) * c.stemFade;

    c.surgeR = 15.0 * (1.0 - exp(-tau / 2.2)) + 9.0 * (1.0 - exp(-tau / 30.0));
    c.surgeTube = 0.6 + 3.4 * (1.0 - exp(-tau / 6.0)) + 0.01 * tau;
    c.surgeFade = 1.0 - smoothstep(30.0, 110.0, tau);
    c.surgeDensity = surface * smoothstep(0.15, 1.2, tau) * c.surgeFade * 0.5;

    c.wilsonR = 13.0 + 6.0 * smoothstep(0.1, 2.5, Seconds / Scale);
    c.wilsonDensity = smoothstep(0.15, 0.45, Seconds) * (1.0 - smoothstep(0.9, 2.6, Seconds)) * 0.22;

    const float PERIOD = 7.0;
    const float ROLL = 0.2;
    float pa = tau / PERIOD;
    float pb = pa + 0.5;
    c.rollA = ROLL * fract(pa) * PERIOD;
    c.rollB = ROLL * fract(pb) * PERIOD;
    c.rollBlend = abs(2.0 * fract(pa) - 1.0);
    c.rollOffA = hash31(floor(pa) + Seed) * 37.0;
    c.rollOffB = hash31(floor(pb) + Seed + 17.0) * 37.0;

    const float RISE = 25.0 * G;
    float capReach = height + 0.85 * 7.0 * G;
    for (int k = 0; k < 4; k++) {
        float altitude = (0.42 + 0.235 * float(k)) * RISE;
        float need = altitude - capReach;
        float formed = 1e4;
        if (need <= 0.0) {
            formed = 1.5;
        } else if (need < RISE * 0.995) {
            formed = 16.0 * pow(-log(1.0 - need / RISE), 1.0 / 1.4);
        }
        float age = tau - formed;
        c.sheetY[k] = c.ground + altitude;
        c.sheetR[k] = min((c.Rm + c.rm) * (1.15 + 0.2 * float(k)) * (1.0 + 0.006 * max(age, 0.0)), 52.0);
        c.sheetT[k] = 0.4 + 0.12 * float(k);
        c.sheetDensity[k] = smoothstep(-1.5, 2.5, age) * (1.0 - smoothstep(12.0, 38.0, age)) * c.fade
                * mix(0.2, 0.36, dusty);
    }

    c.lean = Wind * smoothstep(10.0, 160.0, tau) * 0.02;
    c.bound = max(c.fireball * 1.35, c.Rm + c.rm * 2.0) + 2.0;
    return c;
}

vec3 leaned(vec3 q, Cloud c) {
    q.xz -= c.lean * max(q.y - c.ground, 0.0);
    return q;
}

float sdEllipsoid(vec3 p, vec3 r) {
    float k0 = length(p / r);
    float k1 = length(p / (r * r));
    return k0 * (k0 - 1.0) / max(k1, 1e-5);
}

float sdMain(vec3 p, Cloud c, out vec2 tube) {
    vec3 d = p - vec3(0.0, c.H, 0.0);
    float rho = length(d.xz);
    tube = vec2(rho - c.Rm, d.y / c.squash);
    float torus = (length(tube) - c.rm) * c.squash;
    float dome = sdEllipsoid(d - vec3(0.0, c.rm * 0.12 * c.squash, 0.0),
            vec3(c.Rm + c.rm * 0.25, c.rm * 1.0 * c.squash, c.Rm + c.rm * 0.25));
    float cap = smin(torus, dome, c.rm * 0.4);
    float sphere = length(d) - c.fireball;
    return mix(cap, sphere, c.fireballW);
}

float stemRadius(float y, Cloud c) {
    float above = max(y - c.ground, 0.0);
    float flare = 1.0 + 1.5 * exp(-above / 2.2);
    float inflow = 1.0 + 0.6 * smoothstep(c.H - c.rm * 2.4, c.H - c.rm * 0.6, y);
    return c.stemR * flare * inflow;
}

float sdStem(vec3 p, Cloud c) {
    float side = length(p.xz) - stemRadius(p.y, c);
    float vertical = max(c.ground - 0.5 - p.y, p.y - c.stemTop);
    return max(side, vertical);
}

float sdSurge(vec3 p, Cloud c) {
    float a = atan(p.z, p.x);
    float wobble = 1.0 + 0.09 * sin(a * 3.0 + Seed) + 0.06 * sin(a * 7.0 + Seed * 2.3) + 0.04 * sin(a * 13.0 + Seed * 0.7);
    vec2 t = vec2(length(p.xz) - c.surgeR * wobble, (p.y - c.ground - c.surgeTube * 0.3) / 0.55);
    return (length(t) - c.surgeTube) * 0.55;
}

float sdSheet(vec3 p, Cloud c, int k, float ragged) {
    float r = c.sheetR[k] * (0.72 + 0.4 * ragged);
    return sdEllipsoid(p - vec3(0.0, c.sheetY[k], 0.0), vec3(r, c.sheetT[k], r));
}

float sdWilson(vec3 p, Cloud c) {
    return abs(length(p - vec3(0.0, c.ground * 0.0, 0.0)) - c.wilsonR) - 1.1;
}

float cloudBound(vec3 q, Cloud c) {
    vec3 p = leaned(q, c);
    float d = 1e5;
    if (c.capDensity > 0.0) {
        d = length(p - vec3(0.0, c.H, 0.0)) - c.bound;
        if (d < 2.0) {
            vec2 tube;
            d = sdMain(p, c, tube) - c.rm * 0.68 - 0.6;
        }
    }
    if (c.stemDensity > 0.0) {
        d = min(d, sdStem(p, c) - c.stemR * 0.9 - 0.5);
    }
    if (c.surgeDensity > 0.0) {
        d = min(d, sdSurge(p, c) - c.surgeTube * 0.85 - 0.5);
    }
    if (c.wilsonDensity > 0.0) {
        d = min(d, sdWilson(p, c) - 0.8);
    }
    for (int k = 0; k < 4; k++) {
        if (c.sheetDensity[k] > 0.0) {
            d = min(d, sdSheet(p, c, k, 1.0) - c.sheetT[k] - 0.6);
        }
    }
    return max(d, c.ground - 0.5 - q.y);
}

vec4 noiseAt(vec3 p, float tile) {
    return texture(NoiseVol, p / tile);
}

vec3 rollCoord(vec3 p, vec2 tube, float angle, Cloud c) {
    float s = sin(angle);
    float co = cos(angle);
    vec2 r = vec2(co * tube.x - s * tube.y, s * tube.x + co * tube.y);
    vec2 dir = p.xz / max(length(p.xz), 1e-4);
    float around = (c.Rm + c.rm * 1.4 + r.x) * (c.Rm + c.rm * 0.6) / (c.Rm + c.rm * 1.4);
    return vec3(dir.x * around, r.y * 1.15, dir.y * around);
}

struct Medium {
    float sigma;
    vec3 albedo;
    vec3 emission;
    float heat;
};

void addMedium(inout Medium m, float density, float sigma, vec3 albedo) {
    float s = density * sigma;
    m.albedo = (m.albedo * m.sigma + albedo * s) / max(m.sigma + s, 1e-6);
    m.sigma += s;
}

Medium cloudMedium(vec3 q, Cloud c, bool lite) {
    Medium m;
    m.sigma = 0.0;
    m.albedo = vec3(0.0);
    m.emission = vec3(0.0);
    m.heat = 0.0;
    if (q.y < c.ground - 0.5) {
        return m;
    }
    vec3 p = leaned(q, c);
    float groundFade = smoothstep(c.ground - 0.3, c.ground + 0.6, q.y);
    float tau = Tau;

    if (c.capDensity > 0.0 && length(p - vec3(0.0, c.H, 0.0)) < c.bound + 1.0) {
        vec2 tube;
        float d = sdMain(p, c, tube);
        if (d < c.rm * 0.68 + 0.6) {
            vec3 boil = p * 1.3 + vec3(0.0, -tau * 2.2, 0.0) + vec3(Seed);
            vec3 qa = mix(rollCoord(p, tube, c.rollA, c) + c.rollOffA, boil, c.fireballW);
            vec3 qb = mix(rollCoord(p, tube, c.rollB, c) + c.rollOffB, boil * 1.07 + 9.1, c.fireballW);
            float big = mix(noiseAt(qa, BILLOW_TILE).r, noiseAt(qb, BILLOW_TILE).r, c.rollBlend);
            vec4 medium = mix(noiseAt(qa + 5.3, MEDIUM_TILE), noiseAt(qb + 5.3, MEDIUM_TILE), c.rollBlend);
            float axial = (1.0 - smoothstep(c.Rm * 0.2, c.Rm * 0.65, length(p.xz))) * (1.0 - c.fireballW);
            if (axial > 0.0) {
                vec3 rising = p + vec3(0.0, -tau * 0.35, 0.0) + c.rollOffA;
                big = mix(big, noiseAt(rising, BILLOW_TILE).r, axial);
                medium = mix(medium, noiseAt(rising + 5.3, MEDIUM_TILE), axial);
            }
            float billow = big * 0.58 + medium.r * 0.3 + medium.g * 0.12;
            float amp = mix(c.rm * 0.62, c.fireball * 0.16, c.fireballW);
            float shaped = d - (billow - 0.5) * amp * 2.0;
            float body = saturate(-shaped / mix(c.rm * 0.13, c.fireball * 0.05 + 0.05, c.fireballW));
            if (!lite && body > 0.0) {
                vec4 fine = mix(noiseAt(qa * 1.0 + tau * 0.03, DETAIL_TILE), noiseAt(qb + tau * 0.03, DETAIL_TILE),
                        c.rollBlend);
                float detail = fine.g * 0.5 + fine.b * 0.32 + fine.a * 0.18;
                float erode = mix(0.56, 1.08, 1.0 - c.fade);
                body = saturate(remap(body, (1.0 - detail) * erode, 1.0, 0.0, 1.0));
            } else if (lite) {
                body *= c.fade;
            }
            if (body > 0.0) {
                float density = body * c.capDensity;
                float rel = length(p - vec3(0.0, c.H, 0.0)) / max(c.fireball, 0.01);
                float fireballHeat = saturate(1.0 - 0.2 * rel * rel) * (0.62 + 0.75 * medium.b * medium.b)
                        * (0.8 + 0.4 * big);
                float tubeDist = length(tube) / max(c.rm, 0.01);
                float gap = 1.0 - billow;
                float capHeat = exp(-tubeDist * tubeDist * 0.7) * (0.18 + 2.2 * gap * gap * gap)
                        + 0.3 * exp(-tubeDist * tubeDist * 3.0);
                float youth = 1.0 - smoothstep(3.0, 22.0, tau);
                float heat = saturate(mix(capHeat * (1.0 + 1.4 * youth), fireballHeat, c.fireballW));
                float kelvin = 300.0 + (c.coreT - 300.0) * heat;
                m.heat = max(m.heat, heat);

                vec3 albedo = mix(vec3(0.16, 0.08, 0.04), vec3(0.6, 0.45, 0.32), smoothstep(6.0, 30.0, tau));
                albedo = mix(albedo, vec3(0.8, 0.77, 0.74), smoothstep(25.0, 90.0, tau));
                float under = smoothstep(0.2, -0.8, tube.y / max(c.rm, 0.01)) * (1.0 - c.fireballW);
                albedo = mix(albedo, vec3(0.42, 0.33, 0.25), under * 0.6);
                albedo = mix(albedo, vec3(0.25, 0.2, 0.17), c.fireballW);
                float sigma = mix(2.4, 3.2, c.fireballW) * mix(1.0, 0.4, heat * smoothstep(1800.0, 4000.0, c.coreT));
                addMedium(m, density, sigma, albedo);
                m.emission += blackbody(kelvin) * glow(kelvin) * density * sigma;
            }
        }
    }

    if (c.stemDensity > 0.0) {
        float d = sdStem(p, c);
        if (d < c.stemR * 0.9 + 0.5) {
            float ang = p.y * 0.12 + tau * 0.05;
            vec3 sp = vec3(cos(ang) * p.x - sin(ang) * p.z, p.y - tau * 1.1, sin(ang) * p.x + cos(ang) * p.z);
            vec4 n = noiseAt(sp * vec3(1.6, 0.45, 1.6) + vec3(Seed * 1.3), BILLOW_TILE);
            vec4 n2 = noiseAt(sp * vec3(1.6, 0.5, 1.6) + 3.7, MEDIUM_TILE);
            float shaped = d - (n.r * 0.6 + n2.r * 0.4 - 0.5) * c.stemR * 1.8;
            float body = saturate(-shaped / (c.stemR * 0.5 + 0.2));
            if (!lite && body > 0.0) {
                vec4 fine = noiseAt(sp * 1.3, DETAIL_TILE);
                body = saturate(remap(body, (1.0 - fine.g) * mix(0.5, 1.08, 1.0 - c.stemFade), 1.0, 0.0, 1.0));
            } else if (lite) {
                body *= c.stemFade;
            }
            float density = body * c.stemDensity * (0.75 + 0.5 * exp(-max(p.y - c.ground, 0.0) / 3.5))
                    * smoothstep(c.stemTop, c.stemTop - c.rm * 0.9, p.y);
            addMedium(m, density, 1.6, vec3(0.34, 0.26, 0.18));
        }
    }

    if (c.surgeDensity > 0.0) {
        float d = sdSurge(p, c);
        if (d < c.surgeTube * 0.85 + 0.5) {
            float rho = length(p.xz);
            vec2 dir = p.xz / max(rho, 1e-4);
            vec3 sp = vec3(dir.x * (rho - tau * 0.25), p.y + tau * 0.15, dir.y * (rho - tau * 0.25));
            vec4 n = noiseAt(sp * 1.4 + vec3(Seed * 2.1), BILLOW_TILE);
            vec4 n2 = noiseAt(sp * 1.2 + 7.7, MEDIUM_TILE);
            float shaped = d - (n.r * 0.65 + n2.r * 0.35 - 0.5) * c.surgeTube * 2.2;
            float body = saturate(-shaped / (c.surgeTube * 0.45 + 0.2));
            if (!lite && body > 0.0) {
                vec4 fine = noiseAt(sp * 1.2, DETAIL_TILE);
                body = saturate(remap(body, (1.0 - fine.g) * mix(0.7, 1.08, 1.0 - c.surgeFade), 1.0, 0.0, 1.0));
            } else if (lite) {
                body *= c.surgeFade;
            }
            addMedium(m, body * c.surgeDensity, 1.5, vec3(0.24, 0.18, 0.12));
        }
    }

    if (c.wilsonDensity > 0.0) {
        float d = sdWilson(p, c);
        if (d < 1.0) {
            vec4 n = noiseAt(p * vec3(1.0, 2.2, 1.0) + vec3(Seed), MEDIUM_TILE);
            vec4 n2 = noiseAt(p * 0.6 + vec3(3.1), BILLOW_TILE);
            float body = saturate(-(d - (n.r - 0.5) * 2.0) / 0.5) * smoothstep(0.45, 0.8, n.g * 0.6 + n2.r * 0.4)
                    * (1.0 - smoothstep(c.ground + 4.0, c.ground + 16.0, p.y) * 0.6);
            addMedium(m, body * c.wilsonDensity, 0.9, vec3(0.97));
        }
    }

    for (int k = 0; k < 4; k++) {
        if (c.sheetDensity[k] <= 0.0) {
            continue;
        }
        float t = c.sheetT[k];
        if (sdSheet(p, c, k, 1.0) < t + 0.6) {
            vec3 sp = p + vec3(float(k) * 13.1 + Seed, 0.0, float(k) * 7.7);
            vec4 broad = noiseAt(vec3(sp.x, float(k) * 9.0, sp.z) * 0.32, BILLOW_TILE);
            vec4 streaks = noiseAt(sp * vec3(0.45, 3.4, 0.45), MEDIUM_TILE);
            float d = sdSheet(p, c, k, broad.r);
            float edge = d - (streaks.r - 0.5) * t * 0.9;
            float body = smoothstep(0.0, t * 1.4, -edge) * smoothstep(0.3, 0.7, streaks.g * 0.5 + broad.g * 0.5);
            body *= smoothstep(c.Rm + c.rm * 0.55, c.Rm + c.rm * 1.5, length(p.xz));
            addMedium(m, body * c.sheetDensity[k], 0.9, vec3(0.97));
        }
    }

    m.sigma *= groundFade;
    m.emission *= groundFade;
    return m;
}

float opticalDepth(vec3 q, vec3 dir, Cloud c, int steps, float first, float growth, float maxDist) {
    float od = 0.0;
    float t = 0.0;
    float dt = first;
    for (int i = 0; i < 12; i++) {
        if (i >= steps || t > maxDist) {
            break;
        }
        float step = min(dt, maxDist - t);
        vec3 s = q + dir * (t + step * 0.5);
        float b = cloudBound(s, c);
        if (b < step) {
            od += cloudMedium(s, c, true).sigma * step;
        }
        t += step;
        dt *= growth;
    }
    return od;
}

vec3 bakedDepth(vec3 q) {
    return texture(LightVol, (q - GridMin) / (GridMax - GridMin)).rgb;
}

float sunDepth(vec3 q) {
    vec3 inv = 1.0 / LightDir;
    vec3 t0 = (GridMin - q) * inv;
    vec3 t1 = (GridMax - q) * inv;
    vec3 tmin = min(t0, t1);
    vec3 tmax = max(t0, t1);
    float enter = max(max(max(tmin.x, tmin.y), tmin.z), 0.0);
    float exit = min(min(tmax.x, tmax.y), tmax.z);
    if (exit <= enter) {
        return 0.0;
    }
    return bakedDepth(q + LightDir * (enter + 1e-3)).r;
}

vec3 coreLightPos(vec3 q, Cloud c) {
    vec3 p = leaned(q, c);
    vec2 dir = p.xz / max(length(p.xz), 1e-4);
    vec3 ring = vec3(dir.x * c.Rm * 0.85, c.H, dir.y * c.Rm * 0.85);
    vec3 pos = mix(ring, vec3(0.0, c.H, 0.0), c.fireballW);
    pos.xz += c.lean * max(pos.y - c.ground, 0.0);
    return pos;
}
