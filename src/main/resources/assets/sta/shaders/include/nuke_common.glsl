
uniform vec3 Burst;
uniform float Scale;
uniform float GroundQ;
uniform float SolidQ;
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
uniform float ShockR;

const float PI = 3.14159265;
const float G = 1.7;
const float BILLOW_TILE = 10.0;
const float MEDIUM_TILE = 4.2;
const float DETAIL_TILE = 1.9;
const float LOBE_TILE = 26.0;
const float RISE = 62.0 * G;
const float RISE_T = 36.0;
const float RISE_K = 1.05;
const float RING_A = 27.0;
const float RING_B = 52.0;
const float STEM_FLARE = 0.5;
const float VAPOR_R = 5.0;
const float CRATER_R = 8.8;
const float CRATER_DEPTH = 0.5;
#define CAP_PLAIN_OFFSET (hash31(Seed + 41.0) * 37.0)

struct Cloud {
    float ground;
    float solid;
    float craterR;
    float craterDepth;
    float bottom;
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
    float stemFront;
    float coreT;
    float fade;
    float rollA;
    float rollB;
    float rollBlend;
    vec3 rollOffA;
    vec3 rollOffB;
    vec2 lean;
    float stretch;
    float bound;
    float capBase;
    vec3 ringA;
    vec3 ringB;
    float ringHole;
    float ringFade;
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
    return 300.0 + 12000.0 * exp(-tau / 0.07) + 5200.0 * exp(-tau / 0.9) + 3000.0 * exp(-tau / 14.0)
            + 900.0 * exp(-tau / 40.0) + 500.0 * exp(-tau / 16.0);
}

vec3 blackbody(float kelvin) {
    vec3 lambda = vec3(0.610, 0.550, 0.465);
    vec3 b = 1.0 / (pow(lambda, vec3(5.0)) * (exp(14388.0 / (lambda * max(kelvin, 300.0))) - 1.0));
    return b / max(max(b.r, b.g), max(b.b, 1e-30));
}

vec3 fireColour(float kelvin) {
    return pow(blackbody(kelvin), vec3(0.72));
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
    c.solid = min(SolidQ, GroundQ);
    c.craterR = CRATER_R * sqrt(saturate(1.0 + c.solid / 7.0));
    c.craterDepth = c.craterR * CRATER_DEPTH;
    c.bottom = min(c.ground, min(c.solid - c.craterDepth, -VAPOR_R));
    float height = -GroundQ;
    float surface = 1.0 - smoothstep(4.0, 12.0, height);
    float dusty = 1.0 - smoothstep(10.0, 45.0, height);

    c.fireball = 7.0 * pow(1.0 - exp(-tau / 0.11), 0.42);
    c.fireballW = 1.0 - smoothstep(1.4, 7.5, tau);
    float rise = RISE * (1.0 - exp(-pow(max(tau - 2.6, 0.0) / RISE_T, RISE_K)));
    c.H = rise + surface * 1.2 * smoothstep(0.3, 3.0, tau);

    float spread = max(tau - 50.0, 0.0);
    c.Rm = mix(2.0, (3.0 + 13.5 * (1.0 - exp(-tau / 26.0))) * G, smoothstep(0.6, 7.0, tau)) + 0.14 * G * spread;
    c.rm = mix(c.fireball * 0.85, (4.3 + 2.2 * (1.0 - exp(-tau / 18.0))) * G, smoothstep(0.6, 7.0, tau))
            + 0.01 * G * spread;
    c.squash = 1.0 - 0.25 * smoothstep(4.0, 45.0, tau) - 0.3 * smoothstep(40.0, 120.0, tau);

    c.fade = 1.0 - smoothstep(70.0, 150.0, tau);
    c.capDensity = c.fade;
    c.coreT = coreTemperature(tau);

    float capBottom = c.H - c.rm * 0.75 * c.squash;
    c.capBase = c.H - c.rm * 0.45 * c.squash;
    c.stemTop = c.ground + (capBottom + c.rm * 0.9 - c.ground) * smoothstep(0.8, 7.5 + height * 0.15, tau);
    c.stemR = (0.55 + 2.9 * (1.0 - exp(-tau / 12.0))) * G * mix(0.55, 1.0, dusty) + 0.012 * G * spread;
    c.stemFade = 1.0 - smoothstep(55.0, 140.0, tau);
    c.stemDensity = smoothstep(1.5, 6.0, tau) * mix(0.25, 0.85, dusty) * c.stemFade;
    c.stemFront = c.ground + (c.stemTop - c.ground + 4.0) * smoothstep(1.0, 11.0, tau);

    c.surgeR = 16.0 * (1.0 - exp(-tau / 1.6)) + 12.0 * (1.0 - exp(-tau / 35.0));
    c.surgeTube = 0.8 + 2.6 * (1.0 - exp(-tau / 1.6)) + 2.2 * (1.0 - exp(-tau / 12.0)) + 0.015 * tau;
    c.surgeFade = 1.0 - smoothstep(60.0, 150.0, tau);
    c.surgeDensity = surface * smoothstep(0.15, 1.2, tau) * c.surgeFade * 0.65;

    c.wilsonR = 12.0 + 7.0 * smoothstep(0.1, 2.5, Seconds / Scale);
    c.wilsonDensity = smoothstep(0.3, 0.7, Seconds) * (1.0 - smoothstep(1.4, 3.0, Seconds)) * 0.09;

    const float PERIOD = 7.0;
    const float ROLL = 0.2;
    float pa = tau / PERIOD;
    float pb = pa + 0.5;
    c.rollA = ROLL * fract(pa) * PERIOD;
    c.rollB = ROLL * fract(pb) * PERIOD;
    c.rollBlend = abs(2.0 * fract(pa) - 1.0);
    c.rollOffA = hash31(floor(pa) + Seed) * 37.0;
    c.rollOffB = hash31(floor(pb) + Seed + 17.0) * 37.0;

    c.lean = Wind * smoothstep(15.0, 130.0, tau) * 0.3 * c.H;
    c.stretch = 0.45 * smoothstep(40.0, 150.0, tau);
    c.bound = max(c.fireball * 1.35, c.Rm + c.rm * 2.2) + 3.0;

    float capTop = c.H + c.rm * c.squash * 1.2 - c.ground;
    float capOuter = c.Rm + c.rm;
    float early = smoothstep(0.8, 5.0, tau);
    float formA = smoothstep(RING_A - 5.0, RING_A + 12.0, capTop) * early;
    float formB = smoothstep(RING_B - 5.0, RING_B + 12.0, capTop) * early;
    float lifeA = 1.0 - smoothstep(RING_A + 20.0, RING_A + 55.0, capTop);
    float lifeB = 1.0 - smoothstep(RING_B + 30.0, RING_B + 75.0, capTop);
    c.ringA = vec3(c.ground + RING_A, capOuter * mix(0.9, 1.12, formA) + 5.0 * formA + 0.04 * G * max(tau - 20.0, 0.0),
            formA * lifeA);
    c.ringB = vec3(c.ground + RING_B, capOuter * mix(0.9, 1.08, formB) + 4.0 * formB + 0.03 * G * max(tau - 30.0, 0.0),
            formB * lifeB);
    c.ringHole = capOuter * 0.85;
    c.ringFade = 1.0 - smoothstep(75.0, 150.0, tau);
    return c;
}

vec2 shear(float y, Cloud c) {
    float h = max(y - c.ground, 0.0) / max(c.H - c.ground, 1.0);
    return c.lean * h * h;
}

vec3 leaned(vec3 q, Cloud c) {
    q.xz -= shear(q.y, c);
    float along = dot(q.xz, Wind);
    if (along > 0.0 && c.stretch > 0.0) {
        float s = c.stretch * smoothstep(c.H - c.rm * 2.0, c.H, q.y);
        q.xz -= Wind * along * s / (1.0 + s);
    }
    return q;
}

float groundClip(vec3 q, Cloud c) {
    float d = c.ground - q.y;
    if (d <= 0.0) {
        return d;
    }
    d = min(d, length(q) - VAPOR_R);
    if (c.craterR > 0.0) {
        float rho = length(q.xz);
        float u = rho / c.craterR;
        d = min(d, u < 1.0 ? (c.solid - c.craterDepth * (1.0 - u * u) - q.y) * 0.7 : rho - c.craterR);
    }
    return d;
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
    float young = 1.0 - smoothstep(8.0, 40.0, Tau);
    float domeR = mix(c.Rm + c.rm * 0.25, c.Rm * 0.85, young);
    float dome = sdEllipsoid(d - vec3(0.0, c.rm * mix(0.38, 0.32, young) * c.squash, 0.0),
            vec3(domeR, c.rm * mix(0.9, 1.25, young) * c.squash, domeR));
    float cap = smin(torus, dome, c.rm * 0.45);
    float sphere = length(d) - c.fireball;
    return mix(cap, sphere, c.fireballW);
}

float stemFunnel(float y, Cloud c) {
    return smoothstep(c.capBase - c.rm * 1.8, c.capBase + c.rm * 0.15, y) * (1.0 - c.fireballW);
}

float stemRadius(float y, Cloud c) {
    float above = max(y - c.ground, 0.0);
    float h = saturate(above / max(c.stemTop - c.ground, 1.0));
    float flare = 1.0 + 1.9 * exp(-above / 2.6);
    float waist = (1.0 - 0.24 * sin(h * PI)) * (1.0 + 0.12 * sin(y * 0.31 + Seed) + 0.08 * sin(y * 0.73 + Seed * 2.0 - Tau * 0.2));
    return c.stemR * flare * waist * (1.0 + STEM_FLARE * stemFunnel(y, c));
}

float sdStem(vec3 p, Cloud c) {
    float side = length(p.xz) - stemRadius(p.y, c);
    float vertical = max(c.bottom - 0.5 - p.y, p.y - c.stemTop);
    return max(side, vertical);
}

float sdSurge(vec3 p, Cloud c) {
    float a = atan(p.z, p.x);
    float wobble = 1.0 + 0.09 * sin(a * 3.0 + Seed) + 0.06 * sin(a * 7.0 + Seed * 2.3) + 0.04 * sin(a * 13.0 + Seed * 0.7);
    vec2 t = vec2(length(p.xz) - c.surgeR * wobble, (p.y - c.ground - c.surgeTube * 0.3) / 0.55);
    float ring = (length(t) - c.surgeTube) * 0.55;
    float skirt = max(length(p.xz) - c.surgeR * wobble, p.y - c.ground - c.surgeTube * 0.55) * 0.55;
    return smin(ring, skirt, c.surgeTube * 0.4);
}

float sdWilson(vec3 p, Cloud c) {
    return abs(length(p) - c.wilsonR) - 2.6;
}

float ringLift(float rho, vec3 ring, Cloud c) {
    return ring.x + 4.0 * ring.z * exp(-max(rho - c.ringHole, 0.0) / 9.0);
}

float ringTube(vec3 ring) {
    return 2.8 + 3.6 * ring.z;
}

float ringBound(vec3 q, vec3 ring, Cloud c) {
    float rho = length(q.xz);
    float y = q.y - ringLift(rho, ring, c);
    float a = ringTube(ring);
    return max(max(abs(y) - a - 2.5, rho - ring.y - a * 2.0 - 3.0), c.ringHole * 0.8 - 3.0 - rho);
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
        d = min(d, sdWilson(p, c) - 1.0);
    }
    if (c.ringFade > 0.0) {
        if (c.ringA.z > 0.0) {
            d = min(d, ringBound(q, c.ringA, c));
        }
        if (c.ringB.z > 0.0) {
            d = min(d, ringBound(q, c.ringB, c));
        }
    }
    return max(d, groundClip(q, c) - 0.5);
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

float capFlat(vec3 p, vec2 tube, Cloud c) {
    float under = smoothstep(0.1, -0.8, tube.y / max(c.rm, 0.01));
    float axis = 1.0 - smoothstep(c.Rm * 0.35, c.Rm * 0.95, length(p.xz));
    return max(under, axis) * (1.0 - c.fireballW);
}

vec3 capWarp(vec3 p, Cloud c) {
    return (noiseAt(p * 0.35 + vec3(Seed * 0.37), BILLOW_TILE).rgb - 0.5) * 5.0 * (1.0 - c.fireballW);
}

float capMacro(vec3 p, Cloud c) {
    vec2 tube;
    float d = sdMain(p, c, tube);
    vec3 w = capWarp(p, c);
    vec3 qa = rollCoord(p, tube, c.rollA, c) + c.rollOffA + w;
    vec3 qb = rollCoord(p, tube, c.rollB, c) + c.rollOffB + w;
    vec3 qp = p * 0.9 - vec3(0.0, Tau * 0.35, 0.0) + CAP_PLAIN_OFFSET + w;
    float f = capFlat(p, tube, c);
    float rollLobes = mix(noiseAt(qa * 0.25 + 2.1, LOBE_TILE).g, noiseAt(qb * 0.25 + 2.1, LOBE_TILE).g, c.rollBlend);
    float rollBig = mix(noiseAt(qa, BILLOW_TILE).r, noiseAt(qb, BILLOW_TILE).r, c.rollBlend);
    float lobes = smoothstep(0.35, 0.85, mix(rollLobes, noiseAt(qp * 0.25 + 2.1, LOBE_TILE).g, f));
    float big = smoothstep(0.2, 0.8, mix(rollBig, noiseAt(qp, BILLOW_TILE).r, f));
    return d - (lobes * 0.55 + big * 0.27 - 0.5) * c.rm * 1.2;
}

vec3 capNormal(vec3 p, Cloud c) {
    const vec2 k = vec2(1.0, -1.0);
    float e = c.rm * 0.14;
    return normalize(k.xyy * capMacro(p + k.xyy * e, c) + k.yyx * capMacro(p + k.yyx * e, c)
            + k.yxy * capMacro(p + k.yxy * e, c) + k.xxx * capMacro(p + k.xxx * e, c));
}

struct Medium {
    float sigma;
    vec3 albedo;
    vec3 emission;
    float heat;
    float inner;
    vec3 normal;
    float capSigma;
    float ringSigma;
};

void addMedium(inout Medium m, float density, float sigma, vec3 albedo) {
    float s = density * sigma;
    m.albedo = (m.albedo * m.sigma + albedo * s) / max(m.sigma + s, 1e-6);
    m.sigma += s;
}

void addRing(inout Medium m, vec3 q, vec3 ring, Cloud c, float index, bool lite) {
    if (ringBound(q, ring, c) > 0.0) {
        return;
    }
    float rho = length(q.xz);
    float y = q.y - ringLift(rho, ring, c);
    float a = ringTube(ring);
    float ang = atan(q.z, q.x);
    vec3 rp = vec3(cos(ang) * rho, y * 2.0, sin(ang) * rho);
    vec4 n = noiseAt(rp * vec3(0.7, 1.0, 0.7) + vec3(Seed * 1.7 + index * 11.0, Tau * 0.05, 0.0), MEDIUM_TILE);
    vec4 big = noiseAt(rp * 0.35 + vec3(index * 23.0 + Seed, 0.0, Tau * 0.02), BILLOW_TILE);
    float wobble = (big.r - 0.5) * 7.0 + (n.r - 0.5) * 2.5;
    vec2 t = vec2(rho - ring.y - wobble, (y - (n.b - 0.5) * a * 0.5) / 0.62);
    float rim = (length(t) - a * (0.6 + 0.7 * big.g)) * 0.62;
    float rimBody = saturate(-rim / (a * 0.6) + (n.r - 0.5) * 0.9) * smoothstep(0.18, 0.5, big.b);
    float veilEdge = smoothstep(c.ringHole - 2.0 + (n.b - 0.5) * 8.0, c.ringHole + 5.0, rho)
            * (1.0 - smoothstep(ring.y - a * 0.5, ring.y + a * 0.5, rho));
    float streak = noiseAt(vec3(ang * ring.y * 0.12, y * 0.5, rho * 0.6) + vec3(index * 7.0 + Seed), MEDIUM_TILE).r;
    float veil = veilEdge * saturate(1.0 - abs(y + 0.4) / (1.8 + 1.4 * n.r)) * smoothstep(0.25, 0.65, big.r * 0.6 + streak * 0.4) * 1.3;
    if (!lite && rimBody > 0.0) {
        float fine = noiseAt(rp * 1.4 + vec3(index * 5.0), DETAIL_TILE).r;
        rimBody = saturate(remap(rimBody, (1.0 - fine) * 0.25, 1.0, 0.0, 1.0));
    }
    float body = max(rimBody, veil);
    float density = body * smoothstep(0.0, 0.5, ring.z) * c.ringFade * 0.32;
    if (density > 0.0) {
        addMedium(m, density, 1.3, mix(vec3(0.66, 0.62, 0.57), vec3(0.5, 0.44, 0.38), veil / max(body, 1e-3)));
        m.ringSigma += density * 1.3;
    }
}

Medium cloudMedium(vec3 q, Cloud c, bool lite, bool shading) {
    Medium m;
    m.sigma = 0.0;
    m.albedo = vec3(0.0);
    m.emission = vec3(0.0);
    m.heat = 0.0;
    m.inner = 0.0;
    m.normal = vec3(0.0);
    m.capSigma = 0.0;
    m.ringSigma = 0.0;
    float clip = groundClip(q, c);
    if (clip > 0.5) {
        return m;
    }
    vec3 p = leaned(q, c);
    float groundFade = smoothstep(0.3, -0.6, clip);
    float tau = Tau;

    if (c.capDensity > 0.0 && length(p - vec3(0.0, c.H, 0.0)) < c.bound + 1.0) {
        vec2 tube;
        float d = sdMain(p, c, tube);
        if (d < c.rm * 0.68 + 0.6) {
            vec3 boil = p * 1.3 + vec3(0.0, -tau * 2.2, 0.0) + vec3(Seed);
            vec3 warp = capWarp(p, c);
            float flat_ = capFlat(p, tube, c);
            vec3 plain = p * 0.9 - vec3(0.0, tau * 0.35, 0.0);
            vec3 qa = mix(rollCoord(p, tube, c.rollA, c) + c.rollOffA, boil, c.fireballW) + warp;
            vec3 qb = mix(rollCoord(p, tube, c.rollB, c) + c.rollOffB, boil * 1.07 + 9.1, c.fireballW) + warp;
            vec3 qp = plain + CAP_PLAIN_OFFSET + warp;
            if (flat_ > 0.001) {
                qp += (noiseAt(qp * 0.31 + vec3(1.7, Seed, 4.2), MEDIUM_TILE).rgb - 0.5) * 4.0;
            }
            float big = 0.0;
            vec4 medium = vec4(0.0);
            float lobes = 0.0;
            if (flat_ < 0.999) {
                big = mix(noiseAt(qa, BILLOW_TILE).r, noiseAt(qb, BILLOW_TILE).r, c.rollBlend);
                medium = mix(noiseAt(qa + 5.3, MEDIUM_TILE), noiseAt(qb + 5.3, MEDIUM_TILE), c.rollBlend);
                lobes = mix(noiseAt(qa * 0.25 + 2.1, LOBE_TILE).g, noiseAt(qb * 0.25 + 2.1, LOBE_TILE).g, c.rollBlend);
            }
            if (flat_ > 0.001) {
                big = mix(big, noiseAt(qp, BILLOW_TILE).r, flat_);
                medium = mix(medium, noiseAt(qp + 5.3, MEDIUM_TILE), flat_);
                lobes = mix(lobes, noiseAt(qp * 0.25 + 2.1, LOBE_TILE).g, flat_);
            }
            float billow = mix(big * 0.58 + medium.r * 0.3 + medium.g * 0.12,
                    smoothstep(0.35, 0.85, lobes) * 0.55 + smoothstep(0.2, 0.8, big) * 0.27 + medium.r * 0.12 + medium.g * 0.06,
                    1.0 - c.fireballW);
            float amp = mix(c.rm * 0.6, c.fireball * 0.22, c.fireballW);
            float crown = mix(1.0, 0.6, smoothstep(0.0, 1.0, tube.y / max(c.rm, 0.01)) * (1.0 - c.fireballW));
            float shaped = d - (billow - 0.5) * amp * 2.0 * crown;
            float body = saturate(-shaped / mix(c.rm * 0.13, c.fireball * 0.05 + 0.05, c.fireballW));
            if (!lite && body > 0.0) {
                vec4 fine = mix(noiseAt(qa * 1.0 + tau * 0.03, DETAIL_TILE), noiseAt(qb + tau * 0.03, DETAIL_TILE),
                        c.rollBlend);
                fine = mix(fine, noiseAt(qp + tau * 0.03, DETAIL_TILE), flat_);
                float detail = fine.g * 0.5 + fine.b * 0.32 + fine.a * 0.18;
                float erode = mix(mix(0.56, 0.3, 1.0 - c.fireballW), 1.08, 1.0 - c.fade);
                body = saturate(remap(body, (1.0 - detail) * erode, 1.0, 0.0, 1.0));
            } else if (lite) {
                body *= c.fade;
            }
            if (body > 0.0) {
                m.inner = max(m.inner, saturate(-shaped / (c.rm * 0.55)) * (1.0 - c.fireballW));
                float density = body * c.capDensity;
                if (shading && !lite && c.fireballW < 0.99) {
                    m.normal += capNormal(p, c) * density * (1.0 - c.fireballW);
                }
                float rel = length(p - vec3(0.0, c.H, 0.0)) / max(c.fireball, 0.01);
                float soot = smoothstep(0.3, 0.62, medium.b * 0.65 + big * 0.35);
                float fireballHeat = saturate(1.0 - 0.42 * rel * rel) * (0.45 + 1.1 * medium.b * medium.b)
                        * (0.65 + 0.7 * big) * mix(1.0, soot, smoothstep(0.02, 0.8, tau) * mix(0.7, 0.8, smoothstep(1.5, 5.0, tau)));
                float tubeDist = length(tube) / max(c.rm, 0.01);
                float gap = 1.0 - smoothstep(0.25, 0.7, big * 0.5 + medium.r * 0.3 + medium.g * 0.2);
                float capHeat = exp(-tubeDist * tubeDist * 0.6) * (0.1 + 4.0 * pow(gap, 2.0))
                        + 0.3 * exp(-tubeDist * tubeDist * 3.0) * smoothstep(0.35, 0.6, gap);
                float youth = 1.0 - smoothstep(4.0, 35.0, tau);
                float crust = smoothstep(0.38, 0.6, medium.b * 0.55 + big * 0.45) * smoothstep(2.0, 8.0, tau) * 0.8;
                float heat = saturate(mix(capHeat * (1.0 + 1.4 * youth) * (1.0 - crust), fireballHeat, c.fireballW));
                float kelvin = 300.0 + (c.coreT - 300.0) * pow(heat, 0.6);
                m.heat = max(m.heat, heat);

                vec3 albedo = mix(vec3(0.17, 0.1, 0.06), vec3(0.3, 0.2, 0.12), smoothstep(5.0, 20.0, tau));
                albedo = mix(albedo, vec3(0.6, 0.43, 0.29), smoothstep(16.0, 40.0, tau));
                albedo = mix(albedo, vec3(0.82, 0.76, 0.64), smoothstep(55.0, 120.0, tau));
                float under = smoothstep(0.2, -0.8, tube.y / max(c.rm, 0.01)) * (1.0 - c.fireballW);
                albedo = mix(albedo, albedo * vec3(0.62, 0.56, 0.5), under * 0.5);
                m.inner = max(m.inner, under * 0.6);
                albedo = mix(albedo, vec3(0.25, 0.2, 0.17), c.fireballW);
                float sigma = mix(2.4, 3.2, c.fireballW) * mix(1.0, 0.4, heat * smoothstep(1800.0, 4000.0, c.coreT));
                addMedium(m, density, sigma, albedo);
                m.capSigma += density * sigma;
                float fading = mix(exp(-max(tau - 7.0, 0.0) / 6.5), 1.0, c.fireballW);
                m.emission += fireColour(kelvin) * glow(kelvin) * density * sigma * fading;
                float ember = gap * gap * exp(-tubeDist * tubeDist * 0.5) * smoothstep(8.0, 18.0, tau)
                        * (1.0 - smoothstep(30.0, 80.0, tau)) * (1.0 - crust * 0.6);
                m.emission += vec3(1.0, 0.28, 0.06) * 0.009 * ember * density * sigma;
            }
        }
    }

    if (c.stemDensity > 0.0) {
        float d = sdStem(p, c);
        if (d < c.stemR * 0.9 + 0.5) {
            float ang = p.y * 0.025 + tau * 0.03;
            float spread = 1.0 / (1.0 + STEM_FLARE * stemFunnel(p.y, c));
            vec3 sp = vec3((cos(ang) * p.x - sin(ang) * p.z) * spread, p.y - tau * 1.6, (sin(ang) * p.x + cos(ang) * p.z) * spread);
            vec4 warp = noiseAt(sp * vec3(0.5, 0.2, 0.5) + 8.3, BILLOW_TILE);
            sp += (warp.rgb - 0.5) * vec3(3.0, 6.0, 3.0);
            vec4 n = noiseAt(sp * vec3(1.3, 0.3, 1.3) + vec3(Seed * 1.3), BILLOW_TILE);
            vec4 n2 = noiseAt(sp * vec3(1.6, 0.42, 1.6) + 3.7, MEDIUM_TILE);
            float shaped = d - (n.r * 0.55 + n2.r * 0.45 - 0.5) * c.stemR * 2.4;
            float body = saturate(-shaped / (c.stemR * 0.5 + 0.2));
            if (!lite && body > 0.0) {
                vec4 fine = noiseAt(sp * 1.3, DETAIL_TILE);
                body = saturate(remap(body, (1.0 - fine.g) * mix(0.5, 1.08, 1.0 - c.stemFade), 1.0, 0.0, 1.0));
            } else if (lite) {
                body *= c.stemFade;
            }
            float front = c.stemFront + (n.g - 0.5) * 7.0;
            float inflow = 0.0;
            float density = body * c.stemDensity * (0.75 + 0.5 * exp(-max(p.y - c.ground, 0.0) / 3.5))
                    * smoothstep(c.stemTop + (n2.r - 0.5) * c.rm * 1.5, c.stemTop - c.rm * 1.2, p.y)
                    * max(smoothstep(front, front - 5.0, p.y), inflow) * (0.6 + 0.8 * n2.g);
            if (density > 0.0) {
                vec2 capTube;
                density *= smoothstep(-c.rm * 0.65, -c.rm * 0.2, sdMain(p, c, capTube));
            }
            float high = smoothstep(c.ground, c.stemTop, p.y);
            float stemSigma = mix(2.6, 1.6, smoothstep(10.0, 30.0, tau));
            vec3 stemAlbedo = mix(vec3(0.34, 0.25, 0.17), vec3(0.6, 0.48, 0.36), high * smoothstep(20.0, 80.0, tau));
            float neck = smoothstep(c.capBase - c.rm * 2.4, c.capBase, p.y) * (1.0 - c.fireballW);
            stemAlbedo *= mix(vec3(1.0), vec3(0.62, 0.56, 0.5), neck * 0.4);
            m.inner = max(m.inner, neck * 0.25 * saturate(density * 4.0));
            addMedium(m, density, stemSigma, stemAlbedo);
            float feed = smoothstep(c.stemTop - c.rm * 3.2, c.stemTop - c.rm * 0.3, p.y)
                    * smoothstep(c.ground + 6.0, c.ground + 14.0, p.y) * (1.0 - smoothstep(5.0, 22.0, tau));
            if (shading && feed > 0.0) {
                float kelvin = 300.0 + (c.coreT - 300.0) * 0.62;
                m.emission += fireColour(kelvin) * glow(kelvin) * density * stemSigma * feed
                        * smoothstep(0.5, 0.8, noiseAt(vec3(p.x * 0.9, p.y * 0.45 - tau * 1.2, p.z * 0.9) + Seed, MEDIUM_TILE).r)
                        * 0.12;
            }
            m.capSigma += density * stemSigma * 0.5;
        }
    }

    if (c.surgeDensity > 0.0) {
        float d = sdSurge(p, c);
        if (d < c.surgeTube * 0.85 + 0.5) {
            float rho = length(p.xz);
            vec2 dir = p.xz / max(rho, 1e-4);
            vec3 sp = vec3(dir.x * (rho - tau * 0.25), p.y + tau * 0.15, dir.y * (rho - tau * 0.25));
            sp += (noiseAt(p * 0.3 + vec3(4.1 + Seed), BILLOW_TILE).rgb - 0.5) * 5.0;
            vec4 n = noiseAt(sp * 1.4 + vec3(Seed * 2.1), BILLOW_TILE);
            vec4 n2 = noiseAt(sp * 1.2 + 7.7, MEDIUM_TILE);
            float shaped = d - (n.r * 0.65 + n2.r * 0.35 - 0.5) * c.surgeTube * 2.8;
            float body = saturate(-shaped / (c.surgeTube * 0.8 + 0.3));
            if (!lite && body > 0.0) {
                vec4 fine = noiseAt(sp * 1.2, DETAIL_TILE);
                body = saturate(remap(body, (1.0 - fine.g) * mix(0.7, 1.08, 1.0 - c.surgeFade), 1.0, 0.0, 1.0));
            } else if (lite) {
                body *= c.surgeFade;
            }
            float lift = smoothstep(c.ground, c.ground + c.surgeTube * 1.6, p.y);
            addMedium(m, body * c.surgeDensity, 1.5,
                    mix(vec3(0.3, 0.22, 0.14), vec3(0.42, 0.35, 0.27), smoothstep(10.0, 60.0, tau)) * (0.7 + 0.5 * lift));
        }
    }

    if (c.wilsonDensity > 0.0) {
        float d = sdWilson(p, c);
        if (d < 1.0) {
            vec4 n = noiseAt(p * vec3(0.4, 0.7, 0.4) + vec3(Seed), MEDIUM_TILE);
            vec4 n2 = noiseAt(p * 0.6 + vec3(3.1), BILLOW_TILE);
            float body = saturate(-(d - (n.r - 0.5) * 2.5) / 2.2) * smoothstep(0.35, 0.75, n.g * 0.6 + n2.r * 0.4)
                    * smoothstep(c.ground, c.ground + 5.0, p.y);
            addMedium(m, body * c.wilsonDensity, 0.9, vec3(0.97));
            m.capSigma += body * c.wilsonDensity * 0.9;
        }
    }

    if (c.ringFade > 0.0) {
        if (c.ringA.z > 0.0) {
            addRing(m, q, c.ringA, c, 0.0, lite);
        }
        if (c.ringB.z > 0.0) {
            addRing(m, q, c.ringB, c, 1.0, lite);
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
            od += cloudMedium(s, c, true, false).sigma * step;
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
    pos.xz += shear(pos.y, c);
    return pos;
}
