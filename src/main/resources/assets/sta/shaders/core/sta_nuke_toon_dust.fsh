#version 150

#moj_import <sta:nuke_common.glsl>
#moj_import <sta:nuke_dust.glsl>

uniform sampler2D Sampler1;

uniform mat4 InvViewProj;
uniform vec2 ScreenSize;
uniform vec2 BurstScreen;
uniform vec3 CamForward;
uniform vec3 FirePos;
uniform vec3 FireRadiance;
uniform float FireRadius;
uniform float Layer;
uniform float ToonPixel;

out vec4 fragColor;

const float SOLID = 0.42;
const float SURFACE = 0.3;
const float SKIRT_W = 3.6;
const float SKIRT_TOP = 4.5;
const float SKIRT_REACH = 230.0;
const float BUBBLE = 8.0;

vec3 worldAt(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec3 srgb(vec3 c) {
    return pow(c, vec3(2.2));
}

float bayer2(vec2 a) {
    a = floor(a);
    return fract(a.x * 0.5 + a.y * a.y * 0.75);
}

float bayer(vec2 cell) {
    return bayer2(cell * 0.5) * 0.25 + bayer2(cell) + 1.0 / 32.0;
}

float skirtDensity(vec3 p) {
    float rho = length(p.xz);
    float behind = ShockR - rho;
    if (behind < -0.6 || behind > SKIRT_W) {
        return 0.0;
    }
    float life = smoothstep(6.0, 18.0, ShockR) * (1.0 - smoothstep(SKIRT_REACH * 0.35, SKIRT_REACH, ShockR));
    float n = textureLod(NoiseVol, (vec3(p.x, p.y * 1.5, p.z) * 0.9 + Seed * 4.1) / MEDIUM_TILE, 0.0).r;
    float big = textureLod(NoiseVol, (p * vec3(0.4, 0.6, 0.4) + Seed * 1.7) / BILLOW_TILE, 0.0).r;
    float young = 1.0 - smoothstep(12.0, 70.0, ShockR);
    float h = (0.7 + 3.4 * big * big + 1.3 * n) * (1.0 + 1.4 * young) * life
            * (1.0 - 0.75 * smoothstep(0.2, SKIRT_W, behind));
    float y = p.y - GroundQ;
    return smoothstep(h, h * 0.35, y) * smoothstep(-0.6, 0.4, behind) * life * 3.0;
}

float density(vec3 p, bool skirt) {
    return skirt ? skirtDensity(p) : dustDensity(p);
}

vec3 dustColour(vec3 s, vec3 fireUnits, float fireR, vec2 cell, bool skirt) {
    float here = max(density(s, skirt), 1e-3);
    float y = s.y - GroundQ;
    float reach = skirt ? 0.45 : 1.0;
    float top = 1.0 - 0.5 * saturate(density(s + vec3(0.0, 1.0 * reach, 0.0), skirt) / here)
            - 0.5 * saturate(density(s + vec3(0.0, 2.6 * reach, 0.0), skirt) / here);
    float sunOpen = 1.0 - saturate(density(s + LightDir * 2.2 * reach, skirt) / here);
    float rho = length(s.xz);
    float behind = ShockR - rho;
    float crest = 1.0 - smoothstep(1.0, 9.0, behind);

    vec2 dir = s.xz / max(rho, 1e-4);
    float passed = max(behind, 0.0) * Scale / 120.0;
    vec3 drift = vec3(dir.x, 0.0, dir.y) * min(passed * 1.6, 7.0);
    float grain = textureLod(NoiseVol, ((s - drift) * vec3(0.5, 0.9, 0.5) + Seed * 2.3) / MEDIUM_TILE, 1.0).r;
    float dither = bayer(cell) - 0.5;

    vec3 toFire = fireUnits - s;
    float fd = length(toFire);
    float fireOpen = 1.0 - saturate(density(s + toFire / max(fd, 1e-4) * 2.2 * reach, skirt) / here);
    float fireLum = saturate(dot(FireRadiance, vec3(0.2126, 0.7152, 0.0722)) / 20.0);
    float heat = fireLum * fireR * fireR / (fd * fd + fireR * fireR) * 2.2 * fireOpen + (grain - 0.5) * 0.3
            + dither * 0.12;
    if (heat > 0.62) {
        return srgb(vec3(1.0, 0.56, 0.05)) * 1.15;
    }
    if (heat > 0.42) {
        return srgb(vec3(0.92, 0.26, 0.03));
    }
    if (heat > 0.27) {
        return srgb(vec3(0.56, 0.11, 0.03));
    }

    float shade = 0.1 + 0.25 * smoothstep(0.0, 4.0, y) + 0.32 * top + 0.18 * sunOpen * smoothstep(-0.1, 0.3, LightDir.y)
            + 0.2 * crest + (grain - 0.5) * 0.4 + dither * 0.08;
    if (skirt) {
        float fine = textureLod(NoiseVol, (s * vec3(1.4, 2.0, 1.4) + Seed * 5.3) / MEDIUM_TILE, 0.0).r;
        shade = 0.08 + 0.42 * smoothstep(0.2, 3.0, y) + 0.16 * top + 0.12 * sunOpen + (fine - 0.5) * 0.55 + dither * 0.1;
    }
    vec3 dust = mix(vec3(0.55, 0.44, 0.32), vec3(0.64, 0.57, 0.5), smoothstep(30.0, 90.0, Seconds));
    vec3 c = shade > 0.7 ? dust * 1.3 : shade > 0.48 ? dust * 1.06 : shade > 0.28 ? dust * 0.82 : dust * 0.62;
    if (heat > 0.16) {
        c = mix(c, vec3(0.62, 0.3, 0.12), 0.45);
    }
    float day = saturate(dot(LightColor, vec3(0.3, 0.55, 0.15)) * 0.7 + dot(SkyColor, vec3(0.3, 0.55, 0.15)));
    float fireLight = fireLum * fireR * fireR / (fd * fd + fireR * fireR) * 9.0 * fireOpen + dither * 0.1;
    float warm = fireLight > 0.5 ? 0.7 : fireLight > 0.2 ? 0.35 : 0.0;
    return srgb(c) * (mix(0.2, 1.0, day) + srgb(vec3(1.0, 0.62, 0.34)) * warm * (1.0 - 0.6 * day));
}

bool cylinder(vec3 ro, vec3 rd, float r, out float a, out float b) {
    float aq = dot(rd.xz, rd.xz);
    float bq = dot(ro.xz, rd.xz);
    float disc = bq * bq - aq * (dot(ro.xz, ro.xz) - r * r);
    if (disc <= 0.0 || aq < 1e-8) {
        return false;
    }
    float sq = sqrt(disc);
    a = (-bq - sq) / aq;
    b = (-bq + sq) / aq;
    return true;
}

float firstSolid(vec3 ro, vec3 rd, float t0, float t1, float steps, bool skirt, out vec3 surface) {
    surface = vec3(0.0);
    if (t1 <= t0) {
        return -1.0;
    }
    float dt = (t1 - t0) / steps;
    float T = 1.0;
    float hit = -1.0;
    for (int i = 0; i < MAX_DUST_STEPS; i++) {
        if (float(i) >= steps) {
            break;
        }
        float t = t0 + (float(i) + 0.5) * dt;
        vec3 p = ro + rd * t;
        float sigma = skirt ? skirtDensity(p) : dustDensity(p) * 1.4;
        if (sigma < 1e-4) {
            continue;
        }
        T *= exp(-sigma * dt);
        if (hit < 0.0 && T < 1.0 - SURFACE) {
            surface = p;
            hit = t;
        }
        if (T < 1.0 - SOLID) {
            return hit;
        }
    }
    return -1.0;
}

void main() {
    fragColor = vec4(0.0, 0.0, 0.0, 1.0);
    float size = max(ToonPixel, 1.0);
    vec2 anchor = BurstScreen * ScreenSize;
    vec2 cell = floor(gl_FragCoord.xy) + floor(-anchor / size);
    vec2 cuv = (anchor + (cell + 0.5) * size) / ScreenSize;
    if (ShockR <= 0.0 || any(lessThan(cuv, vec2(-0.01))) || any(greaterThan(cuv, vec2(1.01)))) {
        return;
    }
    vec3 rd = normalize(worldAt(cuv, 1.0));
    float viewZ = texture(Sampler1, clamp(cuv, vec2(0.0), vec2(1.0))).r;
    float tMax = (viewZ <= 0.0 ? 4000.0 : viewZ / max(dot(rd, CamForward), 1e-4)) / Scale;
    vec3 ro = -Burst / Scale;
    bool back = Layer > 0.5;
    float split = -dot(ro.xz, rd.xz) / max(dot(rd.xz, rd.xz), 1e-8);
    float bubble = max(BUBBLE / Scale, 0.5);
    float lo = back ? max(split, bubble) : bubble;
    float hi = back ? tMax : min(split, tMax);

    float best = 1e9;
    vec3 surface = vec3(0.0);
    bool onSkirt = false;
    float t0;
    float t1;
    float wallSplit;
    if (dustSpan(ro, rd, tMax, t0, t1, wallSplit)) {
        vec3 s;
        float t = firstSolid(ro, rd, max(t0, lo), min(t1, hi), dustSteps(), false, s);
        if (t >= 0.0) {
            best = t;
            surface = s;
        }
    }

    float a;
    float b;
    if (ShockR < SKIRT_REACH && cylinder(ro, rd, ShockR + 0.6, a, b)) {
        float y0 = (GroundQ - ro.y) / rd.y;
        float y1 = (GroundQ + SKIRT_TOP - ro.y) / rd.y;
        float slabIn = abs(rd.y) > 1e-5 ? min(y0, y1) : -1e9;
        float slabOut = abs(rd.y) > 1e-5 ? max(y0, y1) : 1e9;
        float near = max(max(a, lo), slabIn);
        float far = min(min(b, hi), min(slabOut, best));
        float ia;
        float ib;
        bool hole = cylinder(ro, rd, max(ShockR - SKIRT_W, 0.01), ia, ib);
        for (int k = 0; k < 2; k++) {
            float s0 = near;
            float s1 = far;
            if (hole) {
                s0 = k == 0 ? near : max(near, ib);
                s1 = k == 0 ? min(far, ia) : far;
            } else if (k == 1) {
                break;
            }
            vec3 s;
            float t = firstSolid(ro, rd, s0, s1, 12.0, true, s);
            if (t >= 0.0 && t < best) {
                best = t;
                surface = s;
                onSkirt = true;
                break;
            }
        }
    }
    if (best >= 1e9) {
        return;
    }
    fragColor = vec4(dustColour(surface, (FirePos - Burst) / Scale, FireRadius / Scale, cell, onSkirt), 0.0);
}
